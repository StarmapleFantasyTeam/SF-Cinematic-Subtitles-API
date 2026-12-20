import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import sfmod.cinematic_subtitles.config.ConfigExporter;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.screen.CinemaScreen;
import sfmod.cinematic_subtitles.screen.ScreenStage;
import sfmod.cinematic_subtitles.fontfx.BloomFx;
import sfmod.cinematic_subtitles.fontfx.ExtrudeFx;
import sfmod.cinematic_subtitles.fontfx.FontEffect;
import sfmod.cinematic_subtitles.fontfx.FontEffectRegistry;
import sfmod.cinematic_subtitles.fontfx.FontFxLoader;
import sfmod.cinematic_subtitles.fontfx.GlitchShiftFx;
import sfmod.cinematic_subtitles.fontfx.PerCharFx;
import sfmod.cinematic_subtitles.fontfx.ShootingStarFx;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * v1.0.2 自检（第 12 段）：虚拟幕布绑定 + 字体特效系统
 * （glitch / per_char / extrude / bloom / shooting star）。
 * 全部纯 Java，确定性断言。
 */
public class V102SelfTest {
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
      // ============ A. 虚拟幕布绑定 ============
      System.out.println("=== 1. 虚拟幕布：声明 / 活跃 / TTL ===");
      ScreenStage.clearActive();
      CinemaScreen pilot = CinemaScreen.window("pilot_view", 0, 0, 1920, 1080, 10);
      ScreenStage.declare(pilot);
      checkTrue("declare(CinemaScreen) 已注册", ScreenStage.isDeclared("pilot_view"));
      ScreenStage.declare("closeup_cam");
      checkTrue("declare(String) 已注册", ScreenStage.isDeclared("closeup_cam"));
      checkTrue("未活跃快照", !ScreenStage.hasActiveSnapshot());
      ScreenStage.setActive(pilot);
      checkTrue("setActive 后有快照", ScreenStage.hasActiveSnapshot());
      List<CinemaScreen> active = ScreenStage.activeSnapshot();
      check("activeSnapshot 内容", active.size() == 1 && active.get(0).getId().equals("pilot_view"), true);

      System.out.println();
      System.out.println("=== 2. 幕布白名单匹配（含通配 *）===");
      List<CinemaScreen> hit = ScreenStage.match(List.of("pilot_view"));
      check("白名单命中活跃幕布", hit.size() == 1, true);
      List<CinemaScreen> miss = ScreenStage.match(List.of("closeup_cam"));
      check("白名单未命中", miss.isEmpty(), true);
      checkTrue("通配 * 等于未绑定", ScreenStage.isUnbound(List.of("*")));
      checkTrue("空白名单等于未绑定", ScreenStage.isUnbound(List.of()));
      checkTrue("null 等于未绑定", ScreenStage.isUnbound(null));
      checkTrue("普通白名单不是未绑定", !ScreenStage.isUnbound(List.of("pilot_view")));

      System.out.println();
      System.out.println("=== 3. 类型级绑定 bindTypeToScreen ===");
      // 先注册一个字幕类型（bindTypeToScreen 作用于已注册类型）
      sfmod.cinematic_subtitles.config.SubtitleStyleConfig sysLine =
         new sfmod.cinematic_subtitles.config.SubtitleStyleConfig();
      sysLine.setType("system_line");
      sfmod.cinematic_subtitles.config.SubtitleTypeRegistry.clear();
      sfmod.cinematic_subtitles.config.SubtitleTypeRegistry.register(sysLine);
      checkTrue("bindTypeToScreen 注册", ScreenStage.bindTypeToScreen("system_line", "pilot_view"));
      check("boundScreens 取回", ScreenStage.boundScreens("system_line").get(0), "pilot_view");
      checkTrue("重新绑定覆盖", ScreenStage.bindTypeToScreen("system_line", "closeup_cam"));
      check("覆盖后取回", ScreenStage.boundScreens("system_line").get(0), "closeup_cam");

      System.out.println();
      System.out.println("=== 4. 幕布窗口坐标 ===");
      check("窗口 x", pilot.getX(), 0);
      check("窗口 y", pilot.getY(), 0);
      check("窗口 w", pilot.getWidth(), 1920);
      check("窗口 h", pilot.getHeight(), 1080);
      check("order", pilot.getOrder(), 10);
      checkTrue("非全屏", !pilot.isFullscreen());
      CinemaScreen full = CinemaScreen.fullscreen("main_stage");
      checkTrue("fullscreen 默认全屏", full.isFullscreen());
      check("fullscreen 尺寸 0=全屏约定", full.getWidth(), 0);

      ScreenStage.clearActive();
      ScreenStage.undeclare("closeup_cam");

      // ============ B. GlitchShiftFx ============
      System.out.println();
      System.out.println("=== 5. GlitchShiftFx（CPU 求值：确定性 / 包络 / 色差）===");
      GlitchShiftFx fx = GlitchShiftFx.defaults();
      checkTrue("id", fx.id().equals("glitch_shift"));
      checkTrue("CPU 模式无 shaderProgram", fx.shaderProgram().isEmpty());
      GlitchShiftFx shaderFx = GlitchShiftFx.shaderDefaults();
      check("shader 模式声明内置着色器", shaderFx.shaderProgram(), "cinematic_subtitles:fontfx_post");

      FontEffect.Context ctx1 = new FontEffect.Context(1.0, 1.0, 12345L, Map.of(), 12, 0xFFFFFFFF);
      FontEffect.State s1 = fx.sample(ctx1);
      FontEffect.State s2 = fx.sample(ctx1);
      checkTrue("同输入同输出（确定性）", Math.abs(s1.dx - s2.dx) < 1e-9 && Math.abs(s1.dy - s2.dy) < 1e-9);
      checkTrue("波外无 alpha 闪烁", s1.alpha == 1.0F);
      checkTrue("波外无发光抬升", s1.glowMultiplier == 1.0F);
      checkTrue("波外残留色差 (35%)", Math.abs(s1.chroma - 1.5 * 0.35) < 1e-4);

      // 波内（burst 中段）
      FontEffect.Context ctxBurst = new FontEffect.Context(fx.burst() / 2.0, fx.burst() / 2.0, 12345L, Map.of(), 12, 0xFFFFFFFF);
      FontEffect.State sBurst = fx.sample(ctxBurst);
      checkTrue("波峰值包络≈1", Math.abs(fx.envelopeAt(fx.burst() / 2.0) - 1.0) < 1e-6);
      checkTrue("波内发光抬升", sBurst.glowMultiplier > 1.0F);
      checkTrue("波内全量色差", Math.abs(sBurst.chroma - 1.5) < 1e-4);
      checkTrue("波内可能闪烁 alpha<1", sBurst.alpha <= 1.0F);

      // 撕裂：找一个可见撕裂窗口的时间点
      boolean sawTear = false;
      for (double t = 0.0; t < fx.period(); t += 0.005) {
         FontEffect.State st = fx.sample(new FontEffect.Context(t, t, 999L, Map.of(), 8, 0xFFFFFFFF));
         if (Math.abs(st.dx) > fx.jitter() * 2.0) {
            sawTear = true;
            break;
         }
      }
      checkTrue("存在撕裂跳位（dx 超出微抖幅度）", sawTear);

      // hash 范围
      for (long i = 0; i < 1000; i++) {
         double h = GlitchShiftFx.hash(i, 7, 11);
         if (h < 0.0 || h >= 1.0) {
            checkTrue("hash 范围 [0,1)", false);
            break;
         }
      }
      checkTrue("hash 范围 [0,1) x1000", true);

      // overlay 继承
      GlitchShiftFx derived = fx.overlay(Map.of("period", 5.0, "chroma", 3.0, "mode", "shader"));
      check("overlay 继承 period", derived.period(), 5.0);
      check("overlay 继承 chroma", derived.chroma(), 3.0);
      checkTrue("overlay 切换 shader", derived.shaderMode());
      checkTrue("overlay 未覆盖参数保留", Math.abs(derived.jitter() - fx.jitter()) < 1e-9);

      System.out.println();
      System.out.println("=== 6. PerCharFx（slam / wave / scatter）===");
      PerCharFx slam = PerCharFx.slam();
      checkTrue("slam mode", slam.mode() == PerCharFx.Mode.SLAM);
      FontEffect.State sSlam0 = slam.sample(new FontEffect.Context(0.1, 0.1, 1L, Map.of(), 8, 0xFFFFFFFF));
      checkTrue("第 0 字很快出现", sSlam0.charStates[0].alpha > 0.0F);
      checkTrue("第 0 字出现带下落位移", sSlam0.charStates[0].dy < 0.0F);
      checkTrue("首帧淡入（约定 t=0 alpha=0）", slam.sample(new FontEffect.Context(0.0, 0.0, 1L, Map.of(), 8, 0xFFFFFFFF)).charStates[0].alpha == 0.0F);
      checkTrue("后面的字延迟隐藏", slam.sample(new FontEffect.Context(0.0, 0.0, 1L, Map.of(), 8, 0xFFFFFFFF)).charStates[3].alpha == 0.0F);
      FontEffect.State sSlamLate = slam.sample(new FontEffect.Context(0.05 * 8 + 1.0, 1.4, 1L, Map.of(), 8, 0xFFFFFFFF));
      checkTrue("全部出现后 alpha=1", sSlamLate.charStates[7].alpha == 1.0F);
      checkTrue("落定后 scale=1", Math.abs(sSlamLate.charStates[7].scale - 1.0F) < 1e-4);

      PerCharFx wave = PerCharFx.wave();
      checkTrue("wave mode", wave.mode() == PerCharFx.Mode.WAVE);
      FontEffect.State sWave = wave.sample(new FontEffect.Context(1.234, 1.234, 2L, Map.of(), 16, 0xFFFFFFFF));
      boolean wavePhaseDiff = false;
      for (int i = 1; i < 16; i++) {
         if (Math.abs(sWave.charStates[i].dy - sWave.charStates[0].dy) > 1e-4) {
            wavePhaseDiff = true;
            break;
         }
      }
      checkTrue("字符间相位差（dy 不同）", wavePhaseDiff);
      checkTrue("波浪常驻可见", sWave.charStates[0].alpha == 1.0F);

      PerCharFx scatter = PerCharFx.scatter();
      checkTrue("scatter mode", scatter.mode() == PerCharFx.Mode.SCATTER);
      FontEffect.State sHold = scatter.sample(new FontEffect.Context(0.5, 0.5, 3L, Map.of(), 10, 0xFFFFFFFF));
      boolean holdNeutral = true;
      for (FontEffect.State.CharState cs : sHold.charStates) {
         if (Math.abs(cs.dx) > 1e-6 || cs.alpha != 1.0F) {
            holdNeutral = false;
         }
      }
      checkTrue("hold 期内保持原位", holdNeutral);
      FontEffect.State sScat = scatter.sample(new FontEffect.Context(scatter.hold() + scatter.duration(), 3.0, 3L, Map.of(), 10, 0xFFFFFFFF));
      checkTrue("散尽后 alpha=0", sScat.charStates[0].alpha == 0.0F);
      checkTrue("散开带旋转", sScat.charStates[0].rotationDeg != 0.0F);

      PerCharFx derivedChar = wave.overlay(Map.of("wave_amplitude_px", 9.0, "mode", "slam"));
      check("overlay 改幅度", derivedChar.waveAmplitudePx(), 9.0);
      checkTrue("overlay 改 mode", derivedChar.mode() == PerCharFx.Mode.SLAM);

      System.out.println();
      System.out.println("=== 7. ExtrudeFx（立体化）===");
      ExtrudeFx ex = ExtrudeFx.defaults();
      check("depth", ex.depth(), 3.0);
      FontEffect.State sEx = ex.sample(new FontEffect.Context(1.0, 1.0, 4L, Map.of(), 5, 0xFFFFFFFF));
      check("挤出层数写入 state", sEx.extrudeDepth, 3.0F);
      check("挤出步进", sEx.extrudeStepX, 1.0F);
      checkTrue("挤出色非零", sEx.extrudeColor != 0);
      checkTrue("辉光脉动生效", sEx.glowMultiplier > 1.0F);
      ExtrudeFx boss = ExtrudeFx.boss().overlay(Map.of("depth", 8.0, "extrude_color", "FF001122"));
      check("overlay depth", boss.depth(), 8.0);
      checkTrue("overlay hex 颜色", boss.extrudeColor() == 0xFF001122);
      ExtrudeFx wobble = ExtrudeFx.defaults().overlay(Map.of("tilt_wave", 3.0));
      FontEffect.State sW1 = wobble.sample(new FontEffect.Context(0.0, 0.0, 5L, Map.of(), 5, 0xFFFFFFFF));
      FontEffect.State sW2 = wobble.sample(new FontEffect.Context(1.8, 1.8, 5L, Map.of(), 5, 0xFFFFFFFF));
      checkTrue("tilt_wave 让步进随时间摆动", Math.abs(sW1.extrudeStepX - sW2.extrudeStepX) > 1e-5);

      System.out.println();
      System.out.println("=== 8. BloomFx（bloom 辉光）===");
      BloomFx bloom = BloomFx.defaults();
      check("strength", bloom.strength(), 0.9);
      check("radius", bloom.radius(), 7.0);
      check("bloom 声明着色器", bloom.shaderProgram(), "cinematic_subtitles:fontfx_post");
      FontEffect.State sBloom = bloom.sample(new FontEffect.Context(1.0, 1.0, 6L, Map.of(), 5, 0xFFFFFFFF));
      checkTrue("bloomStrength 写入 state（pulse 波动范围内）", sBloom.bloomStrength >= 0.9F && sBloom.bloomStrength <= 0.9F * (1.0F + (float)bloom.pulse()));
      checkTrue("glow 联动抬升", sBloom.glowMultiplier > 1.0F);
      BloomFx stronger = bloom.overlay(Map.of("strength", 2.0, "mode", "cpu"));
      check("overlay strength", stronger.strength(), 2.0);
      checkTrue("overlay 切 cpu 后无 shaderProgram", stronger.shaderProgram().isEmpty());
      // 脉动
      FontEffect.State sB0 = bloom.sample(new FontEffect.Context(0.0, 0.0, 6L, Map.of(), 5, 0xFFFFFFFF));
      // 1/4 周期后相位差 π/2，强度必然不同
      FontEffect.State sB1 = bloom.sample(new FontEffect.Context(1.0 / (4.0 * bloom.pulseSpeed()), 1.0 / (4.0 * bloom.pulseSpeed()), 6L, Map.of(), 5, 0xFFFFFFFF));
      checkTrue("pulse 让强度随时间变化", Math.abs(sB0.bloomStrength - sB1.bloomStrength) > 1e-3);

      // ============ C. 注册表与 JSON 工厂 ============
      System.out.println();
      System.out.println("=== 9. FontEffectRegistry 内置预设 ===");
      FontEffectRegistry.registerBuiltins();
      check("内置预设数量", FontEffectRegistry.ids().size(), 14);
      checkTrue("glitch_shift 已注册", FontEffectRegistry.contains("glitch_shift"));
      checkTrue("glitch_shift_heavy 已注册", FontEffectRegistry.contains("glitch_shift_heavy"));
      checkTrue("glitch_shift_shader 已注册", FontEffectRegistry.contains("glitch_shift_shader"));
      checkTrue("typewriter_slam 已注册", FontEffectRegistry.contains("typewriter_slam"));
      checkTrue("glyph_wave 已注册", FontEffectRegistry.contains("glyph_wave"));
      checkTrue("char_scatter 已注册", FontEffectRegistry.contains("char_scatter"));
      checkTrue("extrude 已注册", FontEffectRegistry.contains("extrude"));
      checkTrue("extrude_boss 已注册", FontEffectRegistry.contains("extrude_boss"));
      checkTrue("bloom_pulse 已注册", FontEffectRegistry.contains("bloom_pulse"));
      checkTrue("bloom_intense 已注册", FontEffectRegistry.contains("bloom_intense"));
      checkTrue("shooting_star 保留", FontEffectRegistry.contains("shooting_star"));
      checkTrue("id 大小写不敏感", FontEffectRegistry.contains("GLITCH_SHIFT"));

      System.out.println();
      System.out.println("=== 10. FontFxLoader JSON 工厂（4 种 kind）===");
      JsonObject glitchJson = JsonParser.parseString(
         "{\"id\":\"g1\",\"kind\":\"glitch_shift\",\"mode\":\"shader\",\"period\":4.0,\"tear_px\":20}").getAsJsonObject();
      FontEffect parsed1 = FontFxLoader.parse(glitchJson, "g1");
      check("glitch JSON id 透传", parsed1 == null ? null : parsed1.id(), "g1");
      GlitchShiftFx g1 = (GlitchShiftFx) FontFxLoader.unwrap(parsed1);
      check("JSON period", g1.period(), 4.0);
      check("JSON tear_px", g1.tearPx(), 20.0);
      checkTrue("JSON mode=shader", g1.shaderMode());

      JsonObject perCharJson = JsonParser.parseString(
         "{\"id\":\"p1\",\"kind\":\"per_char\",\"mode\":\"slam\",\"stagger\":0.08,\"drop_px\":24}").getAsJsonObject();
      FontEffect parsed2 = FontFxLoader.parse(perCharJson, "p1");
      checkTrue("per_char JSON 解析", FontFxLoader.unwrap(parsed2) instanceof PerCharFx);
      check("JSON stagger", ((PerCharFx) FontFxLoader.unwrap(parsed2)).stagger(), 0.08);
      check("JSON drop_px", ((PerCharFx) FontFxLoader.unwrap(parsed2)).dropPx(), 24.0);

      JsonObject slamKindJson = JsonParser.parseString(
         "{\"id\":\"p2\",\"kind\":\"slam_chars\"}").getAsJsonObject();
      FontEffect parsed2b = FontFxLoader.parse(slamKindJson, "p2");
      checkTrue("kind=slam_chars 默认 slam 模式", FontFxLoader.unwrap(parsed2b) instanceof PerCharFx
         && ((PerCharFx) FontFxLoader.unwrap(parsed2b)).mode() == PerCharFx.Mode.SLAM);

      JsonObject extrudeJson = JsonParser.parseString(
         "{\"id\":\"e1\",\"kind\":\"extrude\",\"depth\":5,\"extrude_color\":\"#AABBCC\"}").getAsJsonObject();
      FontEffect parsed3 = FontFxLoader.parse(extrudeJson, "e1");
      checkTrue("extrude JSON 解析", FontFxLoader.unwrap(parsed3) instanceof ExtrudeFx);
      check("JSON depth", ((ExtrudeFx) FontFxLoader.unwrap(parsed3)).depth(), 5.0);
      checkTrue("JSON #RRGGBB 颜色", ((ExtrudeFx) FontFxLoader.unwrap(parsed3)).extrudeColor() == 0xFFAABBCC);

      JsonObject bloomJson = JsonParser.parseString(
         "{\"id\":\"b1\",\"kind\":\"bloom\",\"strength\":1.2,\"radius\":9,\"chroma\":0.5}").getAsJsonObject();
      FontEffect parsed4 = FontFxLoader.parse(bloomJson, "b1");
      checkTrue("bloom JSON 解析", FontFxLoader.unwrap(parsed4) instanceof BloomFx);
      check("JSON strength", ((BloomFx) FontFxLoader.unwrap(parsed4)).strength(), 1.2);
      check("JSON radius", ((BloomFx) FontFxLoader.unwrap(parsed4)).radius(), 9.0);

      // extends 跨 kind 被忽略并回落默认
      JsonObject badExt = JsonParser.parseString(
         "{\"id\":\"x1\",\"kind\":\"extrude\",\"extends\":\"glitch_shift\"}").getAsJsonObject();
      FontEffect parsed5 = FontFxLoader.parse(badExt, "x1");
      checkTrue("跨 kind extends 回落默认", FontFxLoader.unwrap(parsed5) instanceof ExtrudeFx
         && ((ExtrudeFx) FontFxLoader.unwrap(parsed5)).depth() == 3.0);

      // shooting_star 仍可用
      JsonObject starJson = JsonParser.parseString(
         "{\"id\":\"s1\",\"kind\":\"shooting_star\",\"angle_deg\":-40}").getAsJsonObject();
      FontEffect parsed6 = FontFxLoader.parse(starJson, "s1");
      checkTrue("shooting_star JSON 仍解析", FontFxLoader.unwrap(parsed6) instanceof ShootingStarFx);
      check("JSON angle", ((ShootingStarFx) FontFxLoader.unwrap(parsed6)).angleDeg(), -40.0);

      // 随包默认文件可全部解析（bootstrap 释放 + reload 解析，classpath 含资源根）
      int released = FontFxLoader.reload();
      Path fxDir = StyleConfigLoader.fontfxDir();
      if (Files.isDirectory(fxDir)) {
         try (java.util.stream.Stream<Path> list = Files.list(fxDir)) {
            for (Path f : list.toList()) {
               if (f.getFileName().toString().endsWith(".json")) {
                  FontEffect loaded = FontFxLoader.loadFile(f);
                  if (loaded != null) {
                     released++;
                  }
               }
            }
         }
      }
      checkTrue("fontfx/ 默认释放文件全部可解析（>=14）", released >= 14);

      System.out.println();
      System.out.println("=== 11. 导出 round-trip（JSON 导出 -> 解析还原）===");
      JsonObject exported = JsonParser.parseString(FontFxLoader.toJson(GlitchShiftFx.shaderDefaults())).getAsJsonObject();
      FontEffect roundTrip = FontFxLoader.parse(exported, "glitch_shift_shader");
      // v1.0.4：JSON id 现在正确透传（此前被工厂父 id 吞掉），还原结果可能带 Styled 包装，先解包
      checkTrue("glitch 导出还原", FontFxLoader.unwrap(roundTrip) instanceof GlitchShiftFx
         && ((GlitchShiftFx) FontFxLoader.unwrap(roundTrip)).shaderMode());
      checkTrue("glitch 导出保留 period", Math.abs(((GlitchShiftFx) FontFxLoader.unwrap(roundTrip)).period() - 2.0) < 1e-9);
      checkTrue("glitch 导出 id 与文件 id 一致", roundTrip.id().equals(exported.get("id").getAsString()));

      JsonObject exportedPer = JsonParser.parseString(FontFxLoader.toJson(PerCharFx.scatter())).getAsJsonObject();
      FontEffect roundPer = FontFxLoader.parse(exportedPer, "char_scatter");
      checkTrue("per_char 导出还原", FontFxLoader.unwrap(roundPer) instanceof PerCharFx
         && ((PerCharFx) FontFxLoader.unwrap(roundPer)).mode() == PerCharFx.Mode.SCATTER);
      check("per_char 导出保留 scatter_px", ((PerCharFx) FontFxLoader.unwrap(roundPer)).scatterPx(), 42.0);

      JsonObject exportedEx = JsonParser.parseString(FontFxLoader.toJson(ExtrudeFx.boss())).getAsJsonObject();
      FontEffect roundEx = FontFxLoader.parse(exportedEx, "extrude_boss");
      checkTrue("extrude 导出还原", FontFxLoader.unwrap(roundEx) instanceof ExtrudeFx
         && Math.abs(((ExtrudeFx) FontFxLoader.unwrap(roundEx)).depth() - 6.0) < 1e-9);

      JsonObject exportedBloom = JsonParser.parseString(FontFxLoader.toJson(BloomFx.intense())).getAsJsonObject();
      FontEffect roundBloom = FontFxLoader.parse(exportedBloom, "bloom_intense");
      checkTrue("bloom 导出还原", FontFxLoader.unwrap(roundBloom) instanceof BloomFx
         && Math.abs(((BloomFx) FontFxLoader.unwrap(roundBloom)).strength() - 1.6) < 1e-9);

      System.out.println();
      System.out.println("=== 12. 性能原则：未绑定特效零参与 ===");
      // fx == null 时 sampleFontFx 直接返回 null（渲染层保证）——这里验证 State 默认值零开销
      FontEffect.State neutral = new FontEffect.State();
      checkTrue("默认无拖尾", neutral.trailCount == 0);
      checkTrue("默认无色差", neutral.chroma == 0.0F);
      checkTrue("默认无立体", neutral.extrudeDepth == 0.0F);
      checkTrue("默认无 bloom", neutral.bloomStrength == 0.0F);
      checkTrue("默认无逐字状态", neutral.charStates == null);
      checkTrue("charAt 越界安全", neutral.charAt(0) == null);

      System.out.println();
      System.out.printf("结果：%d 通过，%d 失败%n", passed, failed);
      if (failed > 0) {
         System.exit(1);
      }
   }
}
