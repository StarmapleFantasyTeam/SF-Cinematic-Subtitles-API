package sfmod.cinematic_subtitles.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * v1.0.0：把「代码里注册的样式 / 动画方案」导出为 JSON 文件。
 *
 * <p>导出目标：</p>
 * <ul>
 *   <li>样式 → {@code config/cinematic_subtitles/styles/<id>.json}</li>
 *   <li>动画 → {@code config/cinematic_subtitles/animations/<id>.json}</li>
 * </ul>
 *
 * <p>第三方注册的自定义参数（{@code customParams}）会原样写回，因此"兼容自研样式/动画的参数导出"。</p>
 */
public final class ConfigExporter {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

   private ConfigExporter() {
   }

   /** 导出样式；返回写入的文件路径。 */
   public static Path exportStyle(SubtitleStyleConfig style) throws IOException {
      if (style == null || style.getType() == null || style.getType().isBlank()) {
         throw new IllegalArgumentException("Style id is empty");
      }
      Path dir = StyleConfigLoader.stylesDir();
      Files.createDirectories(dir);
      Path target = dir.resolve(safeName(style.getType()) + ".json");
      Files.writeString(target, GSON.toJson(styleToJson(style)) + System.lineSeparator(), StandardCharsets.UTF_8);
      return target;
   }

   /** 导出动画方案；返回写入的文件路径。 */
   public static Path exportAnimation(AnimationPreset preset) throws IOException {
      if (preset == null || preset.getId() == null || preset.getId().isBlank()) {
         throw new IllegalArgumentException("Animation preset id is empty");
      }
      Path dir = StyleConfigLoader.animationDir();
      Files.createDirectories(dir);
      Path target = dir.resolve(safeName(preset.getId()) + ".json");
      Files.writeString(target, GSON.toJson(AnimationPresetLoader.toJson(preset)) + System.lineSeparator(), StandardCharsets.UTF_8);
      return target;
   }

   /** 同时导出样式与动画；返回 [样式文件, 动画文件]。 */
   public static Path[] exportBoth(SubtitleStyleConfig style, AnimationPreset preset) throws IOException {
      return new Path[]{exportStyle(style), exportAnimation(preset)};
   }

   /** v1.0.1：导出独立装饰特效到 decorations/ 目录；返回写入的文件路径。 */
   public static Path exportDecoration(DecorationEffect effect) throws IOException {
      if (effect == null || effect.getId() == null || effect.getId().isBlank()) {
         throw new IllegalArgumentException("Decoration id is empty");
      }
      Path dir = StyleConfigLoader.decorationsDir();
      Files.createDirectories(dir);
      Path target = dir.resolve(safeName(effect.getId()) + ".json");
      Files.writeString(target, GSON.toJson(DecorationLoader.toJson(effect)) + System.lineSeparator(), StandardCharsets.UTF_8);
      return target;
   }

   /** v1.0.2：导出 shooting_star 系字体特效到 fontfx/ 目录；返回写入的文件路径。 */
   /** v1.0.1：导出 shooting_star 系字体特效。v1.0.2：支持全部内置 kind（多态分发）。 */
   public static Path exportFontFx(sfmod.cinematic_subtitles.fontfx.FontEffect fx) throws IOException {
      if (fx == null || fx.id() == null || fx.id().isBlank()) {
         throw new IllegalArgumentException("Font effect id is empty");
      }
      Path dir = StyleConfigLoader.fontfxDir();
      Files.createDirectories(dir);
      Path target = dir.resolve(safeName(fx.id()) + ".json");
      Files.writeString(target,
         GSON.toJson(sfmod.cinematic_subtitles.fontfx.FontFxLoader.toJson(fx)) + System.lineSeparator(),
         StandardCharsets.UTF_8);
      return target;
   }

   public static Path exportFontFx(sfmod.cinematic_subtitles.fontfx.ShootingStarFx fx) throws IOException {
      return exportFontFx((sfmod.cinematic_subtitles.fontfx.FontEffect) fx);
   }

   /** 把样式对象序列化为 JSON（字形层 + 动画引用 + 第三方自定义参数）。 */
   public static JsonObject styleToJson(SubtitleStyleConfig style) {
      JsonObject o = new JsonObject();
      o.addProperty("type", style.getType());

      FontConfig f = style.getFont();
      JsonObject font = new JsonObject();
      font.addProperty("source", f.getSource().name().toLowerCase(Locale.ROOT));
      if (!f.getPath().isEmpty()) {
         font.addProperty("path", f.getPath());
      }
      if (!f.getFallbackBuiltin().isEmpty()) {
         font.addProperty("fallback_builtin", f.getFallbackBuiltin());
      }
      font.addProperty("size", f.getSize());
      font.addProperty("color", f.getColor());
      font.addProperty("outline_color", f.getOutlineColor());
      font.addProperty("outline_width", f.getOutlineWidth());
      font.addProperty("glow", f.isGlow());
      font.addProperty("glow_color", f.getGlowColor());
      font.addProperty("glow_radius", f.getGlowRadius());
      font.addProperty("shadow", f.isShadow());
      if (f.isOldGlow()) {
         font.addProperty("old_glow", true);
      }
      // v1.0.3 字体三项：oversample 高清化 / fallback_external 缺字回退链 / shift 精调（非默认值才写出）
      if (Math.abs(f.getOversample() - FontConfig.DEFAULT_OVERSAMPLE) > 1.0E-4F) {
         font.addProperty("oversample", f.getOversample());
      }
      if (!f.getFallbackExternal().isEmpty()) {
         com.google.gson.JsonArray fb = new com.google.gson.JsonArray();
         for (String path : f.getFallbackExternal()) {
            fb.add(path);
         }
         font.add("fallback_external", fb);
      }
      if (Math.abs(f.getShiftX()) > 1.0E-4F) {
         font.addProperty("shift_x", f.getShiftX());
      }
      if (Math.abs(f.getShiftY()) > 1.0E-4F) {
         font.addProperty("shift_y", f.getShiftY());
      }
      o.add("font", font);

      LayoutConfig l = style.getLayout();
      JsonObject layout = new JsonObject();
      layout.addProperty("mode", l.getMode().name().toLowerCase(Locale.ROOT));
      layout.addProperty("anchor", l.getAnchor().name().toLowerCase(Locale.ROOT));
      layout.addProperty("offset_x", l.getOffsetX());
      layout.addProperty("offset_y", l.getOffsetY());
      layout.addProperty("line_spacing", l.getLineSpacing());
      layout.addProperty("char_spacing", l.getCharSpacing());
      o.add("layout", layout);

      // v1.0.0：动画只写"引用"，字形样式文件不再内嵌入场/出场/常驻动画。
      if (!style.getAnimationRef().isEmpty()) {
         o.addProperty("animation_ref", style.getAnimationRef());
      }
      if (!style.getDecorateRef().isEmpty()) {
         o.addProperty("decorate_ref", style.getDecorateRef());
      }
      // v1.0.2：虚拟幕布白名单与字体特效 id。
      if (!style.getScreenBind().isEmpty()) {
         com.google.gson.JsonArray screens = new com.google.gson.JsonArray();
         for (String screenId : style.getScreenBind()) {
            screens.add(screenId);
         }
         o.add("screen_bind", screens);
      }
      if (!style.getFontFx().isEmpty()) {
         o.addProperty("font_fx", style.getFontFx());
      }
      if (!style.getExtendsStyle().isEmpty()) {
         o.addProperty("extends", style.getExtendsStyle());
      }

      if (style.getPerLineDuration() != 0) {
         o.addProperty("per_line_duration", style.getPerLineDuration());
      }
      if (!style.getLanguage().isEmpty()) {
         o.addProperty("language", style.getLanguage());
      }

      if (!style.getColorTags().isEmpty()) {
         JsonObject tags = new JsonObject();
         for (java.util.Map.Entry<String, Integer> e : style.getColorTags().entrySet()) {
            tags.addProperty(e.getKey(), String.format("#%08X", e.getValue()));
         }
         o.add("color_tags", tags);
      }

      // 第三方自定义参数原样写回
      if (!style.getCustomParams().isEmpty()) {
         JsonObject custom = new JsonObject();
         for (java.util.Map.Entry<String, Object> e : style.getCustomParams().entrySet()) {
            custom.add(e.getKey(), AnimationPresetLoader.plainToJson(e.getValue()));
         }
         o.add("custom", custom);
      }

      // credits 样式：保留 credits 段（简化导出关键字段），保证 credits type 导出不丢内容
      if (style.getCredits() != null) {
         CreditsConfig c = style.getCredits();
         JsonObject credits = new JsonObject();
         credits.addProperty("scroll_speed", c.getScrollSpeed());
         // v1.1.0：总时长（>0 才导出）/ 方向（非默认横排才导出）
         if (c.getTotalDuration() > 0.0) {
            credits.addProperty("total_duration", c.getTotalDuration());
         }
         if (c.isVertical()) {
            credits.addProperty("orientation", "vertical");
         }
         credits.addProperty("line_spacing", c.getLineSpacing());
         credits.addProperty("group_spacing", c.getGroupSpacing());
         credits.addProperty("padding_top", c.getPaddingTop());
         credits.addProperty("padding_bottom", c.getPaddingBottom());
      credits.addProperty("end_behavior", c.getEndBehavior().name().toLowerCase(Locale.ROOT));
      // v1.0.4：scale / title_decor / clip（仅非默认值写出）
      if (Math.abs(c.getScale() - 1.0) > 1.0E-6) {
         credits.addProperty("scale", c.getScale());
      }
      if (c.isTitleDecorEnabled()) {
         JsonObject decor = new JsonObject();
         decor.addProperty("enabled", true);
         if (!"-".equals(c.getTitleDecorChar())) {
            decor.addProperty("char", c.getTitleDecorChar());
         }
         if (c.getTitleDecorCount() != 10) {
            decor.addProperty("count", c.getTitleDecorCount());
         }
         if (!" ".equals(c.getTitleDecorGap())) {
            decor.addProperty("gap", c.getTitleDecorGap());
         }
         credits.add("title_decor", decor);
      }
      if (c.isClipEnabled()) {
         JsonObject clip = new JsonObject();
         clip.addProperty("x", c.getClipX());
         clip.addProperty("y", c.getClipY());
         clip.addProperty("w", c.getClipW());
         clip.addProperty("h", c.getClipH());
         if (c.getClipFade() > 0.0) {
            clip.addProperty("fade", c.getClipFade());
         }
         credits.add("clip", clip);
      }
      o.add("credits", credits);
      }

      return o;
   }

   private static String safeName(String id) {
      return id.trim().replaceAll("[^A-Za-z0-9_.-]", "_");
   }
}
