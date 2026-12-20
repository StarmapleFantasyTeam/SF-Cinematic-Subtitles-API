import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import sfmod.cinematic_subtitles.config.ConfigExporter;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.FontSource;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;

import java.util.List;

/**
 * v1.0.3 自检（第 13 段）：字体三项
 * （OTF 兼容通路确认 / oversample 高清化 / fallback_external 缺字回退链 / shift 精调）。
 *
 * <p>全部纯 Java 确定性断言。OTF 的 stb 光栅化实证见交付说明
 * （LWJGL 3.3.1 stb_truetype 对 OTTO/CFF 的 InitFont + 字形索引 + advance + 位图
 * 光栅化已在独立 JVM 测试中验证通过），本段覆盖配置层与导出层的纯逻辑。</p>
 */
public class V103SelfTest {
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

   public static void main(String[] args) throws Exception {
      // ============ 1. clampOversample ============
      System.out.println("=== 1. oversample 规范化（clamp 1..4）===");
      check("默认 2.0", FontConfig.DEFAULT_OVERSAMPLE, 2.0F);
      check("下限 1.0", FontConfig.MIN_OVERSAMPLE, 1.0F);
      check("上限 4.0", FontConfig.MAX_OVERSAMPLE, 4.0F);
      check("1.5 保留", FontConfig.clampOversample(1.5F), 1.5F);
      check("1.0 保留", FontConfig.clampOversample(1.0F), 1.0F);
      check("4.0 保留", FontConfig.clampOversample(4.0F), 4.0F);
      check("8 收敛到 4", FontConfig.clampOversample(8.0F), 4.0F);
      check("NaN 回默认", FontConfig.clampOversample(Float.NaN), 2.0F);
      check("负数回默认", FontConfig.clampOversample(-2.0F), 2.0F);
      check("0 回默认", FontConfig.clampOversample(0.0F), 2.0F);
      check("0.5 抬到 1", FontConfig.clampOversample(0.5F), 1.0F);

      // ============ 2. FontConfig 默认值 ============
      System.out.println();
      System.out.println("=== 2. FontConfig 新字段默认值 ===");
      FontConfig f = new FontConfig();
      checkTrue("默认 GAME_NATIVE", f.getSource() == FontSource.GAME_NATIVE);
      check("oversample 默认 2.0", f.getOversample(), 2.0F);
      check("fallback_external 默认空", f.getFallbackExternal().isEmpty(), true);
      check("shift_x 默认 0", f.getShiftX(), 0.0F);
      check("shift_y 默认 0", f.getShiftY(), 0.0F);

      f.setOversample(9.0F);
      check("setOversample 自动 clamp", f.getOversample(), 4.0F);
      f.setOversample(Float.NaN);
      check("setOversample(NaN) 回默认", f.getOversample(), 2.0F);
      f.setFallbackExternal(null);
      checkTrue("setFallbackExternal(null) 清空", f.getFallbackExternal().isEmpty());
      f.setFallbackExternal(java.util.Arrays.asList("  a.otf ", "", null, "b.ttf"));
      check("空白项过滤", f.getFallbackExternal(), List.of("a.otf", "b.ttf"));
      boolean immutableRejected = false;
      try {
         f.getFallbackExternal().clear();
      } catch (UnsupportedOperationException expected) {
         immutableRejected = true;
      }
      checkTrue("返回不可变快照（clear 被拒绝）", immutableRejected);
      checkTrue("不可变快照不影响内部", f.getFallbackExternal().size() == 2);
      f.setShiftX(Float.NaN);
      check("setShiftX(NaN) 回 0", f.getShiftX(), 0.0F);

      // ============ 3. parseStyle 解析 ============
      System.out.println();
      System.out.println("=== 3. StyleConfigLoader 解析新键 ===");
      String json = """
         {
           "type": "f103",
           "font": {
             "source": "external",
             "path": "fonts/main.ttf",
             "size": 20,
             "oversample": 3,
             "fallback_external": ["fonts/cjk.otf", "fonts/bold.ttf"],
             "shift_x": 0.5,
             "shift_y": -1.5
           }
         }
         """;
      JsonObject o = JsonParser.parseString(json).getAsJsonObject();
      var style = StyleConfigLoader.parseStyle(o, "f103");
      FontConfig fp = style.getFont();
      checkTrue("source=external", fp.getSource() == FontSource.EXTERNAL);
      check("path", fp.getPath(), "fonts/main.ttf");
      check("size=20", fp.getSize(), 20);
      check("oversample=3", fp.getOversample(), 3.0F);
      check("fallback_external 两级", fp.getFallbackExternal(), List.of("fonts/cjk.otf", "fonts/bold.ttf"));
      check("shift_x=0.5", fp.getShiftX(), 0.5F);
      check("shift_y=-1.5", fp.getShiftY(), -1.5F);

      // 非法 oversample 收敛
      JsonObject bad = JsonParser.parseString("""
         {"type":"f103b","font":{"oversample":999}}
         """).getAsJsonObject();
      var styleBad = StyleConfigLoader.parseStyle(bad, "f103b");
      check("oversample=999 收敛 4", styleBad.getFont().getOversample(), 4.0F);

      JsonObject neg = JsonParser.parseString("""
         {"type":"f103c","font":{"oversample":-2}}
         """).getAsJsonObject();
      var styleNeg = StyleConfigLoader.parseStyle(neg, "f103c");
      check("oversample=-2 回默认", styleNeg.getFont().getOversample(), 2.0F);

      // 字符串写法（分号分隔）
      JsonObject single = JsonParser.parseString("""
         {"type":"f103d","font":{"fallback_external":"a.otf；b.ttf, c.ttf"}}
         """).getAsJsonObject();
      var styleSingle = StyleConfigLoader.parseStyle(single, "f103d");
      check("fallback_external 字符串写法", styleSingle.getFont().getFallbackExternal(), List.of("a.otf", "b.ttf", "c.ttf"));

      // ============ 4. copy 保留新字段 ============
      System.out.println();
      System.out.println("=== 4. FontConfig.copy 保留新字段 ===");
      FontConfig copy = fp.copy();
      check("copy oversample", copy.getOversample(), 3.0F);
      check("copy fallback_external", copy.getFallbackExternal(), List.of("fonts/cjk.otf", "fonts/bold.ttf"));
      check("copy shift_x", copy.getShiftX(), 0.5F);
      check("copy shift_y", copy.getShiftY(), -1.5F);
      copy.setOversample(1.0F);
      check("copy 与原实例隔离", fp.getOversample(), 3.0F);

      // ============ 5. ConfigExporter 导出 ============
      System.out.println();
      System.out.println("=== 5. ConfigExporter 导出新键 ===");
      JsonObject exported = ConfigExporter.styleToJson(style);
      JsonObject fontOut = exported.getAsJsonObject("font");
      checkTrue("非默认 oversample 导出", fontOut.has("oversample"));
      check("导出 oversample 值", fontOut.get("oversample").getAsFloat(), 3.0F);
      checkTrue("fallback_external 导出为数组", fontOut.has("fallback_external") && fontOut.get("fallback_external").isJsonArray());
      check("fallback_external 数组长度", fontOut.getAsJsonArray("fallback_external").size(), 2);
      check("导出 shift_x", fontOut.get("shift_x").getAsFloat(), 0.5F);
      check("导出 shift_y", fontOut.get("shift_y").getAsFloat(), -1.5F);

      // 默认值不写出（保持导出文件干净）
      FontConfig plain = new FontConfig();
      plain.setSource(FontSource.EXTERNAL);
      plain.setPath("x.ttf");
      var plainStyle = new sfmod.cinematic_subtitles.config.SubtitleStyleConfig();
      plainStyle.setType("plain");
      plainStyle.setFont(plain);
      JsonObject plainOut = ConfigExporter.styleToJson(plainStyle).getAsJsonObject("font");
      checkTrue("默认 oversample 不导出", !plainOut.has("oversample"));
      checkTrue("空 fallback_external 不导出", !plainOut.has("fallback_external"));
      checkTrue("零 shift_x 不导出", !plainOut.has("shift_x"));
      checkTrue("零 shift_y 不导出", !plainOut.has("shift_y"));

      // 导出文件可被 parseStyle 无损读回（round-trip）
      var roundtrip = StyleConfigLoader.parseStyle(exported, "rt");
      check("round-trip oversample", roundtrip.getFont().getOversample(), 3.0F);
      check("round-trip fallback_external", roundtrip.getFont().getFallbackExternal(), List.of("fonts/cjk.otf", "fonts/bold.ttf"));
      check("round-trip shift_y", roundtrip.getFont().getShiftY(), -1.5F);

      System.out.println();
      System.out.println("v1.0.3 字体三项自检: " + passed + " 通过 / " + failed + " 失败");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
