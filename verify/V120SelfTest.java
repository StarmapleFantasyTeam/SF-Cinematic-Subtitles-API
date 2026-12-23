import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import sfmod.cinematic_subtitles.config.ConfigExporter;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.render.CreditsClipFade;

/**
 * v1.2.0 自检（第 18 段）：致谢名单裁剪区域边界渐显 / 渐隐。
 *
 * <p>验证边界处 alpha 恒为 0.5、前后各 D 秒线性过渡、进入与退出计算同构、
 * 关闭开关与配置解析 / 导出 round-trip。全部纯 Java，确定性断言。</p>
 */
public class V120SelfTest {
   static int passed = 0;
   static int failed = 0;

   static void check(String name, Object actual, Object expected) {
      boolean ok = actual == null ? expected == null : actual.equals(expected);
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " 期望=" + expected + " 实际=" + actual);
      }
   }

   static void checkTrue(String name, boolean cond) {
      check(name, cond, true);
   }

   static void checkNear(String name, double actual, double expected, double tol) {
      check(name, Math.abs(actual - expected) <= tol, true);
   }

   public static void main(String[] args) {
      // 裁剪区 [100, 300]，滚动速度 40px/s，D=0.7s => W = 28px
      float start = 100.0F;
      float size = 200.0F;
      float speed = 40.0F;
      double seconds = 0.7;
      float w = (float)(speed * seconds);

      System.out.println("=== 1. 进入边界（enterEdge = 300）===");
      checkNear("提前 D 秒（center=328）为 0", CreditsClipFade.factor(start + size + w, start, size, speed, seconds), 0.0, 1e-6);
      checkNear("提前半 D 秒（center=314）为 0.25", CreditsClipFade.factor(start + size + w / 2, start, size, speed, seconds), 0.25, 1e-6);
      checkNear("正好边界（center=300）为 0.5", CreditsClipFade.factor(start + size, start, size, speed, seconds), 0.5, 1e-6);
      checkNear("延后半 D 秒（center=286）为 0.75", CreditsClipFade.factor(start + size - w / 2, start, size, speed, seconds), 0.75, 1e-6);
      checkNear("延后 D 秒（center=272）为 1", CreditsClipFade.factor(start + size - w, start, size, speed, seconds), 1.0, 1e-6);

      System.out.println("=== 2. 退出边界（exitEdge = 100）===");
      checkNear("提前 D 秒（center=128）为 1", CreditsClipFade.factor(start + w, start, size, speed, seconds), 1.0, 1e-6);
      checkNear("提前半 D 秒（center=114）为 0.75", CreditsClipFade.factor(start + w / 2, start, size, speed, seconds), 0.75, 1e-6);
      checkNear("正好边界（center=100）为 0.5", CreditsClipFade.factor(start, start, size, speed, seconds), 0.5, 1e-6);
      checkNear("延后半 D 秒（center=86）为 0.25", CreditsClipFade.factor(start - w / 2, start, size, speed, seconds), 0.25, 1e-6);
      checkNear("延后 D 秒（center=72，滚出）为 0", CreditsClipFade.factor(start - w, start, size, speed, seconds), 0.0, 1e-6);

      System.out.println("=== 3. 区域中部与远外 ===");
      checkNear("中部（center=200）为 1", CreditsClipFade.factor(200.0F, start, size, speed, seconds), 1.0, 1e-6);
      checkNear("远在进入边之外为 0", CreditsClipFade.factor(400.0F, start, size, speed, seconds), 0.0, 1e-6);
      checkNear("远在退出边之外为 0", CreditsClipFade.factor(0.0F, start, size, speed, seconds), 0.0, 1e-6);

      System.out.println("=== 4. 单调性与对称性 ===");
      // 进入窗口：center 从 enterEdge+W 递减到 enterEdge-W，alpha 从 0 单调升到 1
      float prevEnter = -1.0F;
      boolean enterMono = true;
      for (int px = (int)(start + size + w); px >= (int)(start + size - w); px -= 2) {
         float f = CreditsClipFade.factor(px, start, size, speed, seconds);
         if (f < prevEnter - 1e-6 || f > 1.0F + 1e-6 || f < -1e-6) {
            enterMono = false;
         }
         prevEnter = f;
      }
      // 退出窗口：center 从 exitEdge+W 递减到 exitEdge-W，alpha 从 1 单调降到 0
      float prevExit = 2.0F;
      boolean exitMono = true;
      for (int px = (int)(start + w); px >= (int)(start - w); px -= 2) {
         float f = CreditsClipFade.factor(px, start, size, speed, seconds);
         if (f > prevExit + 1e-6 || f > 1.0F + 1e-6 || f < -1e-6) {
            exitMono = false;
         }
         prevExit = f;
      }
      checkTrue("进入窗口沿滚入方向单调不减", enterMono);
      checkTrue("退出窗口沿滚出方向单调不增", exitMono);
      checkNear("进入边界与退出边界对称",
         CreditsClipFade.factor(start + size, start, size, speed, seconds),
         CreditsClipFade.factor(start, start, size, speed, seconds), 1e-6);

      System.out.println("=== 5. 不同渐变时长与速度 ===");
      double d2 = 1.2;
      float v2 = 60.0F;
      float w2 = (float)(v2 * d2);
      checkNear("D=1.2, v=60 进入提前 D 秒为 0",
         CreditsClipFade.factor(start + size + w2, start, size, v2, d2), 0.0, 1e-5);
      checkNear("D=1.2, v=60 退出边界为 0.5",
         CreditsClipFade.factor(start, start, size, v2, d2), 0.5, 1e-5);
      checkNear("D=1.2, v=60 退出延后 D 秒为 0",
         CreditsClipFade.factor(start - w2, start, size, v2, d2), 0.0, 1e-5);

      System.out.println("=== 6. 关闭 / 退化 ===");
      checkNear("D=0 关闭渐变", CreditsClipFade.factor(start, start, size, speed, 0.0), 1.0, 1e-6);
      checkNear("D<0 关闭渐变", CreditsClipFade.factor(start, start, size, speed, -1.0), 1.0, 1e-6);
      checkNear("speed=0 恒为 1", CreditsClipFade.factor(start, start, size, 0.0F, seconds), 1.0, 1e-6);
      checkNear("clipSize=0 恒为 1", CreditsClipFade.factor(start, start, 0.0F, speed, seconds), 1.0, 1e-6);

      System.out.println("=== 7. 裁剪区窄于渐变带 ===");
      float narrowSize = 20.0F;
      checkNear("窄区中部最高不足 1（对称渐变）",
         CreditsClipFade.factor(start + narrowSize / 2, start, narrowSize, speed, seconds),
         0.5F + (narrowSize / 2) / (2.0F * w), 1e-6);

      System.out.println("=== 8. 配置解析与导出 round-trip ===");
      CreditsConfig cfg = new CreditsConfig();
      checkNear("默认 clipFade=0", cfg.getClipFade(), 0.0, 1e-9);
      cfg.setClipFade(-2.0);
      checkNear("负数 clamp 到 0", cfg.getClipFade(), 0.0, 1e-9);
      cfg.setClipFade(0.7);
      checkNear("setClipFade(0.7)", cfg.getClipFade(), 0.7, 1e-9);

      JsonObject j1 = JsonParser.parseString("""
         { "clip": { "x": 100, "y": 80, "w": 960, "h": 540, "fade": 0.7 } }
         """).getAsJsonObject();
      CreditsConfig c1 = StyleConfigLoader.parseCredits(j1);
      checkNear("clip.fade 解析 0.7", c1.getClipFade(), 0.7, 1e-9);
      checkTrue("clip 仍启用", c1.isClipEnabled());

      JsonObject j2 = JsonParser.parseString("{\"clip_fade\": 0.4}").getAsJsonObject();
      checkNear("顶层 clip_fade 解析 0.4", StyleConfigLoader.parseCredits(j2).getClipFade(), 0.4, 1e-9);

      JsonObject j3 = JsonParser.parseString("""
         { "clip_fade": 0.4, "clip": { "w": 800, "h": 600, "fade_seconds": 1.25 } }
         """).getAsJsonObject();
      checkNear("clip.fade_seconds 覆盖顶层 clip_fade", StyleConfigLoader.parseCredits(j3).getClipFade(), 1.25, 1e-9);

      SubtitleStyleConfig style = new SubtitleStyleConfig();
      style.setType("credits");
      style.setCredits(c1);
      JsonObject exported = ConfigExporter.styleToJson(style).getAsJsonObject("credits");
      checkTrue("导出含 clip.fade", exported.has("clip")
         && exported.getAsJsonObject("clip").has("fade"));
      checkNear("导出 fade 值", exported.getAsJsonObject("clip").get("fade").getAsDouble(), 0.7, 1e-9);
      CreditsConfig round = StyleConfigLoader.parseCredits(exported);
      checkNear("round-trip clipFade 无损", round.getClipFade(), 0.7, 1e-9);

      SubtitleStyleConfig defaultStyle = new SubtitleStyleConfig();
      defaultStyle.setType("credits");
      defaultStyle.setCredits(new CreditsConfig());
      JsonObject exportedDefault = ConfigExporter.styleToJson(defaultStyle);
      checkTrue("默认不导出 clip / clip_fade",
         !exportedDefault.has("clip") && !exportedDefault.has("clip_fade"));

      System.out.println("V1.2.0 自检：" + passed + " 通过 / " + failed + " 失败");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
