import com.google.gson.JsonObject;
import java.util.List;
import sfmod.cinematic_subtitles.animation.AnimationEnvelope;
import sfmod.cinematic_subtitles.animation.AnimationPhase;
import sfmod.cinematic_subtitles.animation.DecorationMotion;
import sfmod.cinematic_subtitles.animation.PresetAnimations;
import sfmod.cinematic_subtitles.animation.RenderParams;
import sfmod.cinematic_subtitles.config.Anchor;
import sfmod.cinematic_subtitles.config.AnimationConfig;
import sfmod.cinematic_subtitles.config.DecorationEffect;
import sfmod.cinematic_subtitles.config.DecorationLoader;
import sfmod.cinematic_subtitles.config.DecorationRegistry;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.render.BlurField;

/**
 * v1.0.1 自检：模糊渐显/渐隐动画 + 独立装饰特效（decorates）+ 配置函数 + JSON round-trip。
 * 纯逻辑，不触碰 MC 渲染。
 */
public class V101SelfTest {
   private static int passed = 0;
   private static int failed = 0;

   private static void check(String name, Object actual, Object expected) {
      boolean ok = expected == null ? actual == null : expected.equals(actual);
      if (ok) {
         passed++;
         System.out.println("  [OK]   " + name);
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " (expected=" + expected + ", actual=" + actual + ")");
      }
   }

   private static void checkGT(String name, double actual, double expected) {
      if (actual > expected) {
         passed++;
         System.out.println("  [OK]   " + name);
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " (expected > " + expected + ", actual=" + actual + ")");
      }
   }

   public static void main(String[] args) {
      System.out.println("=== 1. blur_in 渐显模糊入场 ===");
      AnimationConfig cfg = new AnimationConfig("blur_in", 800).withParam("radius", 6.0);
      PresetAnimations.BlurReveal reveal = new PresetAnimations.BlurReveal(cfg);
      check("phase=ENTRY", reveal.getPhase(), AnimationPhase.ENTRY);
      check("name=blur_in", reveal.getName(), "blur_in");
      RenderParams start = reveal.update(0.0F, null, "abc");
      RenderParams mid = reveal.update(0.5F, null, "abc");
      RenderParams end = reveal.update(1.0F, null, "abc");
      check("入场起点 alpha≈0", Math.abs(start.alpha) < 1e-4, true);
      check("入场起点 blur≈1", Math.abs(start.blur - 1.0F) < 1e-4, true);
      check("入场终点 alpha=1", Math.abs(end.alpha - 1.0F) < 1e-4, true);
      check("入场终点 blur=0（清晰）", Math.abs(end.blur) < 1e-4, true);
      check("入场 radius 写入", Math.abs(end.blurRadius - 6.0F) < 1e-4, true);
      checkGT("入场中点 alpha 递增", mid.alpha, start.alpha);
      checkGT("入场中点 blur 递减", start.blur, mid.blur);

      System.out.println();
      System.out.println("=== 2. blur_fade_out 模糊渐隐出场 ===");
      AnimationConfig cfg2 = new AnimationConfig("blur_fade_out", 600).withParam("radius", 5.0);
      PresetAnimations.BlurFadeOut fade = new PresetAnimations.BlurFadeOut(cfg2);
      check("phase=EXIT", fade.getPhase(), AnimationPhase.EXIT);
      RenderParams fStart = fade.update(0.0F, null, "abc");
      RenderParams fEnd = fade.update(1.0F, null, "abc");
      check("出场起点 alpha=1", Math.abs(fStart.alpha - 1.0F) < 1e-4, true);
      check("出场起点 blur=0（清晰）", Math.abs(fStart.blur) < 1e-4, true);
      check("出场终点 alpha=0（归零不回弹）", Math.abs(fEnd.alpha) < 1e-4, true);
      check("出场终点 blur=1（最模糊）", Math.abs(fEnd.blur - 1.0F) < 1e-4, true);

      System.out.println();
      System.out.println("=== 3. 模糊通道参与包络收敛与 merge/copy ===");
      RenderParams converging = new RenderParams();
      converging.blur = 0.8F;
      converging.blurRadius = 4.0F;
      AnimationEnvelope.converge(converging, 1.0F); // 完全收敛到中性
      check("包络收敛 blur→0", Math.abs(converging.blur) < 1e-4, true);
      check("包络收敛 blurRadius→0", Math.abs(converging.blurRadius) < 1e-4, true);
      RenderParams a = new RenderParams();
      a.blur = 0.3F;
      a.blurRadius = 2.0F;
      RenderParams b = new RenderParams();
      b.blur = 0.7F;
      b.blurRadius = 5.0F;
      a.merge(b);
      check("merge blur 取大", Math.abs(a.blur - 0.7F) < 1e-4, true);
      check("merge blurRadius 取大", Math.abs(a.blurRadius - 5.0F) < 1e-4, true);
      check("copy 保留 blur", Math.abs(a.copy().blur - 0.7F) < 1e-4, true);

      System.out.println();
      System.out.println("=== 4. BlurField 确定性模糊采样 ===");
      List<BlurField.Sample> sharp = BlurField.plan(0.0F, 4.0F);
      check("零强度单点", sharp.size(), 1);
      check("零强度核心 alpha=1", Math.abs(sharp.get(0).alpha - 1.0F) < 1e-4, true);
      check("零强度无偏移", sharp.get(0).dx == 0.0F && sharp.get(0).dy == 0.0F, true);
      List<BlurField.Sample> strong = BlurField.plan(1.0F, 6.0F);
      checkGT("强模糊多点", strong.size(), 1);
      check("强模糊点数不超预算", strong.size() <= BlurField.SAMPLE_BUDGET, true);
      check("强模糊核心 alpha 下降", strong.get(0).alpha < 1.0F, true);
      boolean anyOffset = strong.stream().anyMatch(s -> s.dx != 0.0F || s.dy != 0.0F);
      check("强模糊含偏移副本", anyOffset, true);
      check("同参数采样确定性", BlurField.plan(0.6F, 5.0F).get(0).alpha == BlurField.plan(0.6F, 5.0F).get(0).alpha, true);
      System.out.println("  采样统计：strong=" + strong.size() + " samples, coreAlpha=" + String.format("%.3f", strong.get(0).alpha));

      System.out.println();
      System.out.println("=== 5. 装饰运动配置：速度与幅度（move / rotate / scale）===");
      DecorationEffect d = new DecorationEffect();
      d.setId("test_deco");
      d.setPath("textures/x.png");
      d.setAmplitudeY(10.0F);
      d.setSpeedY(0.5F);
      d.setAmplitudeDeg(360.0F);
      d.setSpeedDeg(0.25F);
      d.setAmplitudeScale(0.2F);
      d.setSpeedScale(1.0F);
      d.setAlpha(0.8F);
      DecorationMotion.State s0 = DecorationMotion.evaluate(d, 0.0);
      check("装饰 alpha 应用", Math.abs(s0.alpha - 0.8F) < 1e-4, true);
      check("t=0 位移=0（sine）", Math.abs(s0.offsetX) < 1e-4 && Math.abs(s0.offsetY) < 1e-4, true);
      check("t=0 缩放=1（sine）", Math.abs(s0.scale - 1.0F) < 1e-4, true);
      // amplitudeDeg=360 + speedDeg=0.25 → 走「幅度非0」分支，wave 输出 * 360
      DecorationMotion.State sQ = DecorationMotion.evaluate(d, 0.25); // phaseDeg=0.0625, scale phase=0.25
      check("scale 幅度生效（phase 0.25 sine=1 → 1+0.2）", Math.abs(sQ.scale - 1.2F) < 1e-3, true);
      // 确定性
      check("运动确定性", DecorationMotion.evaluate(d, 1.3).offsetY == DecorationMotion.evaluate(d, 1.3).offsetY, true);
      // 匀速旋转分支：amplitudeDeg=0, speedDeg!=0
      DecorationEffect spin = new DecorationEffect();
      spin.setId("spin");
      spin.setPath("x.png");
      spin.setAmplitudeDeg(0.0F);
      spin.setSpeedDeg(1.0F);
      DecorationMotion.State sp = DecorationMotion.evaluate(spin, 1.0);
      check("匀速旋转 1s=360°→归 0", Math.abs(sp.rotationDeg) < 1e-3, true);
      DecorationMotion.State spq = DecorationMotion.evaluate(spin, 0.25);
      check("匀速旋转 0.25s=90°", Math.abs(spq.rotationDeg - 90.0F) < 1e-3, true);
      // 波形
      check("sine wave(0.25)=1", Math.abs(DecorationEffect.MotionAxis.SINE.wave(0.25F) - 1.0F) < 1e-4, true);
      check("triangle wave(0.25)=1（与 sine 同相位）", Math.abs(DecorationEffect.MotionAxis.TRIANGLE.wave(0.25F) - 1.0F) < 1e-4, true);
      check("triangle wave(0.75)=-1", Math.abs(DecorationEffect.MotionAxis.TRIANGLE.wave(0.75F) + 1.0F) < 1e-4, true);

      System.out.println();
      System.out.println("=== 6. 装饰注册表 / 内置预设 / extends 继承 ===");
      DecorationRegistry.registerBuiltins();
      check("内置装饰数量", DecorationRegistry.ids().size(), 3);
      check("含 spin_runes", DecorationRegistry.contains("spin_runes"), true);
      DecorationEffect builtin = DecorationRegistry.get("spin_runes");
      check("内置 spin_runes 资源", builtin.getPath(), "textures/demo_badge.png");
      check("内置 spin_runes 自转幅度", Math.abs(builtin.getAmplitudeDeg() - 360.0F) < 1e-4, true);
      // extends：基于 spin_runes 派生只改 alpha
      DecorationEffect derived = new DecorationEffect();
      derived.setId("derived");
      derived.setExtends("spin_runes");
      derived.setAlpha(0.5F);
      DecorationRegistry.register(derived);
      DecorationEffect resolved = DecorationRegistry.get("derived");
      check("extends 继承资源", resolved.getPath(), "textures/demo_badge.png");
      check("extends 覆盖 alpha", Math.abs(resolved.getAlpha() - 0.5F) < 1e-4, true);

      System.out.println();
      System.out.println("=== 7. 装饰 JSON parse / toJson round-trip ===");
      JsonObject json = DecorationLoader.toJson(builtin);
      check("toJson 含 resource", json.get("resource").getAsString(), "textures/demo_badge.png");
      check("toJson 含 motion", json.has("motion"), true);
      DecorationEffect parsed = DecorationLoader.parse(json, "fallback");
      check("round-trip id", parsed.getId(), builtin.getId());
      check("round-trip 资源", parsed.getPath(), builtin.getPath());
      check("round-trip 自转幅度", Math.abs(parsed.getAmplitudeDeg() - builtin.getAmplitudeDeg()) < 1e-4, true);
      check("round-trip alpha", Math.abs(parsed.getAlpha() - builtin.getAlpha()) < 1e-4, true);
      check("round-trip 锚点", parsed.getAnchor(), builtin.getAnchor());
      // 第三方自定义参数透传
      parsed.setCustomParam("third_party", 42);
      JsonObject withCustom = DecorationLoader.toJson(parsed);
      DecorationEffect reparsed = DecorationLoader.parse(withCustom, "x");
      Object tp = reparsed.getCustomParams().get("third_party");
      check("自定义参数透传", tp != null && ((Number)tp).intValue() == 42, true);

      System.out.println();
      System.out.println("=== 8. 配置函数（registerOverride）覆盖内置运动 ===");
      DecorationMotion.clearOverrides();
      DecorationMotion.registerOverride("spin_runes", (id, t) -> new DecorationMotion.State(99.0F, 88.0F, 77.0F, 2.0F, 0.1F));
      DecorationMotion.State overridden = DecorationMotion.evaluate(builtin, 1.0);
      check("配置函数覆盖 offsetX", Math.abs(overridden.offsetX - 99.0F) < 1e-4, true);
      check("配置函数覆盖 scale", Math.abs(overridden.scale - 2.0F) < 1e-4, true);
      DecorationMotion.unregisterOverride("spin_runes");
      DecorationMotion.State restored = DecorationMotion.evaluate(builtin, 1.0);
      check("取消覆盖后恢复内置", restored.offsetX != 99.0F, true);

      System.out.println();
      System.out.printf("结果：%d 通过，%d 失败%n", passed, failed);
      if (failed > 0) {
         System.exit(1);
      }
   }
}
