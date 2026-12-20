import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;
import sfmod.cinematic_subtitles.animation.StyleComposer;
import sfmod.cinematic_subtitles.config.AnimationConfig;
import sfmod.cinematic_subtitles.config.AnimationPreset;
import sfmod.cinematic_subtitles.config.AnimationPresetLoader;
import sfmod.cinematic_subtitles.config.AnimationPresetRegistry;
import sfmod.cinematic_subtitles.config.ConfigExporter;
import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;

/**
 * v1.0.0 自检：样式/动画分离、动画方案继承、第三方自定义参数导出、渲染期合成。
 * 依赖 Gson（parse / toJson）与最小 FMLPaths stub（导出仅测内存序列化，不写盘）。
 */
public class StyleAnimationSelfTest {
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

   private static void checkD(String name, double actual, double expected) {
      check(name, Math.abs(actual - expected) < 1e-6, true);
   }

   public static void main(String[] args) {
      System.out.println("=== 1. 内置动画方案（开箱即用）===");
      check("内置方案数≥5", AnimationPresetRegistry.size() >= 5, true);
      AnimationPreset neon = AnimationPresetRegistry.get("neon_intro");
      check("neon_intro 存在", neon != null, true);
      check("neon entry preset", neon.getEntry().getPreset(), "neon_flicker");
      check("neon exit preset", neon.getExit().getPreset(), "fade_out");
      check("neon idle preset", neon.getIdle().getPreset(), IdleAnimationConfig.Preset.SHIMMER);

      System.out.println();
      System.out.println("=== 2. 第三方注册全新动画方案 + 自定义参数 ===");
      AnimationPreset custom = new AnimationPreset("third_party_anim");
      custom.setEntry(new AnimationConfig("glitch", 700).withParam("amplitude", 9.0));
      custom.setExit(new AnimationConfig("fade_out", 200));
      IdleAnimationConfig idle = new IdleAnimationConfig();
      idle.setPreset("blink");
      idle.setPeriod(800);
      custom.setIdle(idle);
      custom.setCustomParam("my_mod_glow", 42.0);
      custom.setCustomParam("my_mod_flag", true);
      custom.setCustomParam("my_mod_name", "starlight");
      AnimationPresetRegistry.register(custom);
      check("第三方方案已注册", AnimationPresetRegistry.contains("third_party_anim"), true);
      AnimationPreset got = AnimationPresetRegistry.get("third_party_anim");
      check("自定义参数（数值）", got.getCustomParams().get("my_mod_glow"), 42.0);
      check("自定义参数（布尔）", got.getCustomParams().get("my_mod_flag"), true);
      check("自定义参数（字符串）", got.getCustomParams().get("my_mod_name"), "starlight");
      check("entry 时长", got.getEntry().getDuration(), 700);
      checkD("entry amplitude", got.getEntry().param("amplitude", 0), 9.0);

      System.out.println();
      System.out.println("=== 3. 继承：基于内置预设派生新风格，只覆盖少量字段 ===");
      AnimationPreset derived = new AnimationPreset("my_neon");
      derived.setExtendsPreset("neon_intro");
      derived.setEntry(new AnimationConfig("neon_flicker", 1500).withParam("flicker_count", 6));
      AnimationPresetRegistry.register(derived);
      AnimationPreset resolved = AnimationPresetRegistry.get("my_neon");
      check("继承后 exit 来自基底", resolved.getExit().getPreset(), "fade_out");
      check("继承后 idle 来自基底", resolved.getIdle().getPreset(), IdleAnimationConfig.Preset.SHIMMER);
      check("覆盖后 entry 时长", resolved.getEntry().getDuration(), 1500);
      checkD("覆盖后 flicker_count", resolved.getEntry().param("flicker_count", 0), 6.0);
      checkD("继承保留 stable_brightness", resolved.getEntry().param("stable_brightness", 0), 1.0);

      System.out.println();
      System.out.println("=== 4. JSON 解析与导出 round-trip（自定义参数不丢）===");
      String json = "{"
         + "\"id\":\"json_anim\","
         + "\"entry\":{\"preset\":\"scale_pop\",\"duration\":800},"
         + "\"exit\":{\"preset\":\"fade_out\",\"duration\":300},"
         + "\"idle\":{\"preset\":\"shake\",\"amplitude_x\":3.0},"
         + "\"custom\":{\"vendor_key\":7.0,\"vendor_text\":\"ok\"}"
         + "}";
      AnimationPreset parsed = AnimationPresetLoader.parse(
         com.google.gson.JsonParser.parseString(json).getAsJsonObject(), "fallback");
      check("parse id", parsed.getId(), "json_anim");
      check("parse entry", parsed.getEntry().getPreset(), "scale_pop");
      check("parse custom 数值", parsed.getCustomParams().get("vendor_key"), 7.0);
      check("parse custom 字符串", parsed.getCustomParams().get("vendor_text"), "ok");
      JsonObject out = AnimationPresetLoader.toJson(parsed);
      check("toJson id", out.get("id").getAsString(), "json_anim");
      check("toJson 保留 custom", out.getAsJsonObject("custom").get("vendor_text").getAsString(), "ok");
      // 再解析一次，验证稳定
      AnimationPreset reparsed = AnimationPresetLoader.parse(out, "x");
      check("round-trip entry", reparsed.getEntry().getPreset(), "scale_pop");
      check("round-trip custom", reparsed.getCustomParams().get("vendor_text"), "ok");

      System.out.println();
      System.out.println("=== 5. 样式序列化：动画只写引用、字形字段完整、自定义参数保留 ===");
      SubtitleStyleConfig style = new SubtitleStyleConfig();
      style.setType("my_dialogue");
      style.getFont().setSize(30);
      style.getFont().setColor("#FF0000");
      style.getLayout().setMode(sfmod.cinematic_subtitles.config.LayoutMode.VERTICAL_LEFT);
      style.setAnimationRef("neon_intro");
      style.setCustomParam("vendor_style_key", 99.0);
      JsonObject styleJson = ConfigExporter.styleToJson(style);
      check("样式 type", styleJson.get("type").getAsString(), "my_dialogue");
      check("样式 font.size", styleJson.getAsJsonObject("font").get("size").getAsInt(), 30);
      check("样式 font.color", styleJson.getAsJsonObject("font").get("color").getAsString(), "#FF0000");
      check("样式 layout.mode", styleJson.getAsJsonObject("layout").get("mode").getAsString(), "vertical_left");
      check("样式 animation_ref", styleJson.get("animation_ref").getAsString(), "neon_intro");
      check("样式不内嵌 entry_animation", styleJson.has("entry_animation"), false);
      check("样式自定义参数", styleJson.getAsJsonObject("custom").get("vendor_style_key").getAsDouble(), 99.0);

      System.out.println();
      System.out.println("=== 6. 渲染期合成：台词 animation 覆盖样式动画，未注册安全回落 ===");
      SubtitleStyleConfig base = new SubtitleStyleConfig();
      base.setType("dialogue");
      base.getEntryAnimation().setPreset("fade_in");
      SubtitleStyleConfig composed = StyleComposer.compose(base, "neon_intro");
      check("合成后 entry 被覆盖", composed.getEntryAnimation().getPreset(), "neon_flicker");
      check("合成后 idle 来自方案", composed.getIdleAnimation().getPreset(), IdleAnimationConfig.Preset.SHIMMER);
      check("合成不改原样式", base.getEntryAnimation().getPreset(), "fade_in");
      SubtitleStyleConfig fallback = StyleComposer.compose(base, "not_registered");
      check("未注册回落到底样式", fallback.getEntryAnimation().getPreset(), "fade_in");
      // 样式引用的 animation_ref 也应生效
      base.setAnimationRef("pop_shake");
      SubtitleStyleConfig byRef = StyleComposer.compose(base, null);
      check("animation_ref 生效", byRef.getEntryAnimation().getPreset(), "scale_pop");
      // 台词覆盖优先于引用
      SubtitleStyleConfig byOverride = StyleComposer.compose(base, "neon_intro");
      check("台词覆盖优先于引用", byOverride.getEntryAnimation().getPreset(), "neon_flicker");

      System.out.println();
      System.out.printf("结果：%d 通过，%d 失败%n", passed, failed);
      if (failed > 0) {
         System.exit(1);
      }
   }
}
