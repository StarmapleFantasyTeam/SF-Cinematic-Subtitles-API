package sfmod.cinematic_subtitles.fontfx;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;

/**
 * v1.0.2：字体特效 JSON 加载 / 解析 / 导出（{@code fontfx/*.json}，复数目录，
 * 与 styles / animations / decorations 并列）。
 *
 * <p>文件形如：</p>
 * <pre>
 * {
 *   "id": "my_star",
 *   "kind": "shooting_star",      // 目前内置唯一 kind；第三方 Java 注册不受此限
 *   "extends": "shooting_star",   // 可选：以内置流星为基派生
 *   "angle_deg": -35, "distance_px": 160, "duration": 0.6,
 *   "trail_px": 90, "trail_segments": 6, "trail_alpha": 0.6,
 *   "trail_falloff": 0.55, "tail_fade": 0.4,
 *   "glow": 1.8, "glow_pulse": 0.15, "glow_pulse_speed": 0.8,
 *   "custom": { "third_party_key": 123 }
 * }
 * </pre>
 */
public final class FontFxLoader {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/FontFx");
   private static final String[] DEFAULT_FX = new String[]{
      "shooting_star", "shooting_star_gold", "star_rain",
      "glitch_shift", "glitch_shift_heavy", "glitch_shift_mild", "glitch_shift_shader",
      "typewriter_slam", "glyph_wave", "char_scatter",
      "extrude", "extrude_boss",
      "bloom_pulse", "bloom_intense"
   };

   private FontFxLoader() {
   }

   /** 把随包默认字体特效释放到 fontfx/ 目录（已存在则跳过，供用户修改派生）。 */
   public static void bootstrap() {
      Path dir = StyleConfigLoader.fontfxDir();
      try {
         Files.createDirectories(dir);
      } catch (IOException e) {
         LOGGER.error("Failed to create fontfx directory {}", dir, e);
         return;
      }
      for (String name : DEFAULT_FX) {
         Path target = dir.resolve(name + ".json");
         if (Files.exists(target)) {
            continue;
         }
         String resource = "/assets/cinematic_subtitles/default_fontfx/" + name + ".json";
         try (java.io.InputStream is = FontFxLoader.class.getResourceAsStream(resource)) {
            if (is != null) {
               Files.write(target, is.readAllBytes());
            } else {
               LOGGER.warn("Bundled font effect is missing: {}", resource);
            }
         } catch (IOException e) {
            LOGGER.warn("Failed to release font effect '{}'", resource, e);
         }
      }
   }

   public static int reload() {
      bootstrap();
      FontEffectRegistry.registerBuiltins();
      Path dir = StyleConfigLoader.fontfxDir();
      int count = 0;
      if (!Files.isDirectory(dir)) {
         return 0;
      }
      try (Stream<Path> files = Files.list(dir)) {
         for (Path file : files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")).toList()) {
            if (loadFile(file) != null) {
               count++;
            }
         }
      } catch (IOException e) {
         LOGGER.error("Failed to list fontfx directory {}", dir, e);
      }
      return count;
   }

   public static FontEffect loadFile(Path file) {
      try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
         JsonElement root = JsonParser.parseReader(reader);
         if (root == null || !root.isJsonObject()) {
            LOGGER.warn("Font effect file is not a JSON object: {}", file);
            return null;
         }
         String fallback = StyleConfigLoader.stripDotJson(file.getFileName().toString());
         FontEffect effect = parse(root.getAsJsonObject(), fallback);
         if (effect != null) {
            FontEffectRegistry.register(effect);
         }
         return effect;
      } catch (Exception e) {
         LOGGER.error("Failed to load font effect file {}", file, e);
         return null;
      }
   }

   /** 解析一个字体特效 JSON（含 extends 继承）。 */
   public static FontEffect parse(JsonObject json, String fallbackId) {
      String id = optString(json, "id", fallbackId);
      if (id == null || id.isBlank()) {
         LOGGER.warn("Font effect id is missing");
         return null;
      }
      String kind = optString(json, "kind", "shooting_star");
      String extendsId = optString(json, "extends", null);
      Map<String, Object> custom = readCustom(json);
      // v1.0.4：fx 独立样式（style 块；fx_font 条目只走特效字时的字形来源）
      sfmod.cinematic_subtitles.config.FontConfig fxStyle = parseFxStyle(json.get("style"));
      boolean hasStyle = fxStyle != null;

      // v1.0.2：glitch_shift / per_char / extrude / bloom 系 JSON 工厂
      String normalized = kind.toLowerCase(Locale.ROOT);
      Map<String, Object> params = new LinkedHashMap<>();
      collectDoubles(json, params,
         "period", "burst", "chroma", "tear_px", "tear_count", "tear_window",
         "jitter", "flicker", "glow", "chroma_alpha",
         "stagger", "duration", "drop_px", "overshoot", "wave_amplitude_px", "wave_speed",
         "wave_char_phase", "hold", "scatter_px", "spin_deg",
         "depth", "step_x", "step_y", "tilt_wave", "glow_pulse", "glow_pulse_speed",
         "strength", "radius", "pulse", "pulse_speed");
      collectStrings(json, params, "mode");
      // extrude_color 支持 "#RRGGBB" / 十六进制字符串
      if (json.has("extrude_color") && json.get("extrude_color").isJsonPrimitive()) {
         params.put("extrude_color", json.get("extrude_color").getAsString());
      } else if (json.has("extrude_color") && json.get("extrude_color").isJsonPrimitive()
         && json.get("extrude_color").getAsJsonPrimitive().isNumber()) {
         params.put("extrude_color", json.get("extrude_color").getAsNumber());
      }

      // extends 继承：按目标 kind 找同类型父预设；不同类型则回落默认
      FontEffect parent = extendsId == null || extendsId.isBlank() ? null : FontEffectRegistry.get(extendsId);

      switch (normalized) {
         case "glitch_shift" -> {
            GlitchShiftFx base = parent instanceof GlitchShiftFx g ? g : GlitchShiftFx.defaults();
            params.putIfAbsent("mode", "cpu");
            return styled(base.overlay(params), fxStyle, hasStyle, id);
         }
         case "per_char", "slam_chars", "wave_chars", "scatter_chars" -> {
            PerCharFx base = parent instanceof PerCharFx p ? p : PerCharFx.slam();
            if (normalized.equals("wave_chars")) {
               params.putIfAbsent("mode", "wave");
            } else if (normalized.equals("scatter_chars")) {
               params.putIfAbsent("mode", "scatter");
            }
            return styled(base.overlay(params), fxStyle, hasStyle, id);
         }
         case "extrude" -> {
            ExtrudeFx base = parent instanceof ExtrudeFx e ? e : ExtrudeFx.defaults();
            return styled(base.overlay(params), fxStyle, hasStyle, id);
         }
         case "bloom" -> {
            BloomFx base = parent instanceof BloomFx b ? b : BloomFx.defaults();
            params.putIfAbsent("mode", "shader");
            return styled(base.overlay(params), fxStyle, hasStyle, id);
         }
         default -> { /* 继续走 shooting_star */ }
      }

      ShootingStarFx base = null;
      if (parent instanceof ShootingStarFx shootingStar) {
         base = shootingStar;
      } else if (parent != null) {
         LOGGER.warn("Font effect '{}' extends '{}', which is not a shooting_star JSON preset; extends ignored", id, extendsId);
      }

      if ("shooting_star".equalsIgnoreCase(kind) || base != null) {
         ShootingStarFx defaults = base == null ? ShootingStarFx.defaults() : base;
         readDouble(json, "angle_deg", params);
         readDouble(json, "distance_px", params);
         readDouble(json, "duration", params);
         readDouble(json, "trail_px", params);
         readDouble(json, "trail_segments", params);
         readDouble(json, "trail_alpha", params);
         readDouble(json, "trail_falloff", params);
         readDouble(json, "tail_fade", params);
         readDouble(json, "glow", params);
         readDouble(json, "glow_pulse", params);
         readDouble(json, "glow_pulse_speed", params);
         return styled(defaults.overlay(params), fxStyle, hasStyle, id);
      }

      LOGGER.warn("Unknown font effect kind '{}' for '{}'; only 'shooting_star' JSON presets are supported "
         + "(register third-party effects via SubtitleAPI.registerFontEffect)", kind, id);
      return null;
   }

   /** 导出为 JSON 文本（第三方导出 / /subtitles export fontfx）。v1.0.2：多态支持全部内置 kind。 */
   /** v1.0.4：解包 Styled（fx 样式 / id 覆盖包装），返回特效本体；非包装原样返回。 */
   public static FontEffect unwrap(FontEffect fx) {
      return fx instanceof Styled styled ? styled.inner : fx;
   }

   public static String toJson(FontEffect fx) {
      String overrideId = null;
      if (fx instanceof Styled styled) {
         if (styled.idOverride != null && !styled.idOverride.equals(styled.inner.id())) {
            overrideId = styled.idOverride;
         }
         fx = styled.inner;
      }
      String json;
      if (fx instanceof ShootingStarFx star) {
         json = toJson(star);
      } else if (fx instanceof GlitchShiftFx glitch) {
         json = toJson(glitch);
      } else if (fx instanceof PerCharFx perChar) {
         json = toJson(perChar);
      } else if (fx instanceof ExtrudeFx extrude) {
         json = toJson(extrude);
      } else if (fx instanceof BloomFx bloom) {
         json = toJson(bloom);
      } else {
         throw new IllegalArgumentException("Only built-in font effects support JSON export: " + fx.id());
      }
      if (overrideId != null) {
         json = json.replace("\"id\": \"" + fx.id() + "\"", "\"id\": \"" + overrideId + "\"");
      }
      return json;
   }

   public static String toJson(GlitchShiftFx fx) {
      StringBuilder sb = new StringBuilder();
      sb.append("{\n");
      sb.append("  \"id\": \"").append(fx.id()).append("\",\n");
      sb.append("  \"kind\": \"glitch_shift\",\n");
      sb.append("  \"mode\": \"").append(fx.shaderMode() ? "shader" : "cpu").append("\",\n");
      sb.append("  \"period\": ").append(fx.period()).append(",\n");
      sb.append("  \"burst\": ").append(fx.burst()).append(",\n");
      sb.append("  \"chroma\": ").append(fx.chroma()).append(",\n");
      sb.append("  \"tear_px\": ").append(fx.tearPx()).append(",\n");
      sb.append("  \"tear_count\": ").append(fx.tearCount()).append(",\n");
      sb.append("  \"tear_window\": ").append(fx.tearWindow()).append(",\n");
      sb.append("  \"jitter\": ").append(fx.jitter()).append(",\n");
      sb.append("  \"flicker\": ").append(fx.flicker()).append(",\n");
      sb.append("  \"glow\": ").append(fx.glow()).append(",\n");
      sb.append("  \"chroma_alpha\": ").append(fx.chromaAlpha()).append("\n");
      sb.append("}");
      return sb.toString();
   }

   public static String toJson(PerCharFx fx) {
      StringBuilder sb = new StringBuilder();
      sb.append("{\n");
      sb.append("  \"id\": \"").append(fx.id()).append("\",\n");
      sb.append("  \"kind\": \"per_char\",\n");
      sb.append("  \"mode\": \"").append(fx.mode().name().toLowerCase(Locale.ROOT)).append("\",\n");
      sb.append("  \"stagger\": ").append(fx.stagger()).append(",\n");
      sb.append("  \"duration\": ").append(fx.duration()).append(",\n");
      sb.append("  \"drop_px\": ").append(fx.dropPx()).append(",\n");
      sb.append("  \"overshoot\": ").append(fx.overshoot()).append(",\n");
      sb.append("  \"wave_amplitude_px\": ").append(fx.waveAmplitudePx()).append(",\n");
      sb.append("  \"wave_speed\": ").append(fx.waveSpeed()).append(",\n");
      sb.append("  \"wave_char_phase\": ").append(fx.waveCharPhase()).append(",\n");
      sb.append("  \"hold\": ").append(fx.hold()).append(",\n");
      sb.append("  \"scatter_px\": ").append(fx.scatterPx()).append(",\n");
      sb.append("  \"spin_deg\": ").append(fx.spinDeg()).append("\n");
      sb.append("}");
      return sb.toString();
   }

   public static String toJson(ExtrudeFx fx) {
      StringBuilder sb = new StringBuilder();
      sb.append("{\n");
      sb.append("  \"id\": \"").append(fx.id()).append("\",\n");
      sb.append("  \"kind\": \"extrude\",\n");
      sb.append("  \"depth\": ").append(fx.depth()).append(",\n");
      sb.append("  \"step_x\": ").append(fx.stepX()).append(",\n");
      sb.append("  \"step_y\": ").append(fx.stepY()).append(",\n");
      sb.append("  \"extrude_color\": \"").append(String.format("%08X", fx.extrudeColor())).append("\",\n");
      sb.append("  \"tilt_wave\": ").append(fx.tiltWave()).append(",\n");
      sb.append("  \"glow_pulse\": ").append(fx.glowPulse()).append(",\n");
      sb.append("  \"glow_pulse_speed\": ").append(fx.glowPulseSpeed()).append("\n");
      sb.append("}");
      return sb.toString();
   }

   public static String toJson(BloomFx fx) {
      StringBuilder sb = new StringBuilder();
      sb.append("{\n");
      sb.append("  \"id\": \"").append(fx.id()).append("\",\n");
      sb.append("  \"kind\": \"bloom\",\n");
      sb.append("  \"mode\": \"").append(fx.shaderMode() ? "shader" : "cpu").append("\",\n");
      sb.append("  \"strength\": ").append(fx.strength()).append(",\n");
      sb.append("  \"radius\": ").append(fx.radius()).append(",\n");
      sb.append("  \"pulse\": ").append(fx.pulse()).append(",\n");
      sb.append("  \"pulse_speed\": ").append(fx.pulseSpeed()).append(",\n");
      sb.append("  \"chroma\": ").append(fx.chroma()).append("\n");
      sb.append("}");
      return sb.toString();
   }

   /** v1.0.1：导出 shooting_star 系字体特效。 */
   public static String toJson(ShootingStarFx fx) {
      StringBuilder sb = new StringBuilder();
      sb.append("{\n");
      sb.append("  \"id\": \"").append(fx.id()).append("\",\n");
      sb.append("  \"kind\": \"shooting_star\",\n");
      sb.append("  \"angle_deg\": ").append(fx.angleDeg()).append(",\n");
      sb.append("  \"distance_px\": ").append(fx.distancePx()).append(",\n");
      sb.append("  \"duration\": ").append(fx.duration()).append(",\n");
      sb.append("  \"trail_px\": ").append(fx.trailPx()).append(",\n");
      sb.append("  \"trail_segments\": ").append(fx.trailSegments()).append(",\n");
      sb.append("  \"trail_alpha\": ").append(fx.trailAlpha()).append(",\n");
      sb.append("  \"trail_falloff\": ").append(fx.trailFalloff()).append(",\n");
      sb.append("  \"tail_fade\": ").append(fx.tailFade()).append(",\n");
      sb.append("  \"glow\": ").append(fx.glow()).append(",\n");
      sb.append("  \"glow_pulse\": ").append(fx.glowPulse()).append(",\n");
      sb.append("  \"glow_pulse_speed\": ").append(fx.glowPulseSpeed()).append("\n");
      sb.append("}");
      return sb.toString();
   }

   /**
    * v1.0.4：fx 独立样式包装——特效本体 + {@code style} 块解析出的 FontConfig。
    * {@code fx_font} 条目（只走特效字）用它的 size / color / source / path 构建字形，
    * 2D 样式的装饰层（outline / glow / 装饰框 / 粒子 / 常驻动画）全部跳过。
    */
   public static final class Styled implements FontEffect {
      private final FontEffect inner;
      private final sfmod.cinematic_subtitles.config.FontConfig style;
      /** v1.0.4：JSON id 与工厂产物不一致时的覆盖 id（修复 1.0.2 起工厂保留父 id 的问题）。 */
      private final String idOverride;

      Styled(FontEffect inner, sfmod.cinematic_subtitles.config.FontConfig style) {
         this(inner, style, null);
      }

      Styled(FontEffect inner, sfmod.cinematic_subtitles.config.FontConfig style, String idOverride) {
         this.inner = inner;
         this.style = style;
         this.idOverride = idOverride;
      }

      public FontEffect inner() {
         return this.inner;
      }

      @Override
      public String id() {
         return this.idOverride != null ? this.idOverride : this.inner.id();
      }

      @Override
      public Map<String, Object> customParams() {
         return this.inner.customParams();
      }

      @Override
      public String shaderProgram() {
         return this.inner.shaderProgram();
      }

      @Override
      public State sample(Context context) {
         return this.inner.sample(context);
      }

      @Override
      public sfmod.cinematic_subtitles.config.FontConfig fxStyle() {
         return this.style;
      }
   }

   private static FontEffect styled(FontEffect effect, sfmod.cinematic_subtitles.config.FontConfig fxStyle, boolean has, String id) {
      if (effect == null) {
         return null;
      }
      boolean needStyle = has && fxStyle != null;
      boolean needId = id != null && !id.equals(effect.id());
      if (!needStyle && !needId) {
         return effect;
      }
      return new Styled(effect, needStyle ? fxStyle : null, needId ? id : null);
   }

   /**
    * v1.0.4：解析 fontfx JSON 的 {@code "style"} 块为 FontConfig（fx 独立样式）。
    * 可用键：{@code size} / {@code color} / {@code source}（external/resource/builtin）/
    * {@code path} / {@code oversample} / {@code shift_x} / {@code shift_y} /
    * {@code fallback_builtin} / {@code fallback_external}（吃上 1.0.3 字体三项全部能力）。
    */
   public static sfmod.cinematic_subtitles.config.FontConfig parseFxStyle(JsonElement element) {
      if (element == null || !element.isJsonObject()) {
         return null;
      }
      JsonObject o = element.getAsJsonObject();
      sfmod.cinematic_subtitles.config.FontConfig f = new sfmod.cinematic_subtitles.config.FontConfig();
      int size = (int)StyleConfigLoader.doubleOf(o, "size", f.getSize());
      f.setSize(Math.max(1, size));
      String color = StyleConfigLoader.string(o, "color", null);
      if (color != null && !color.isBlank()) {
         f.setColor(color.trim());
      }
      String source = StyleConfigLoader.string(o, "source", null);
      if (source != null && !source.isBlank()) {
         try {
            f.setSource(sfmod.cinematic_subtitles.config.FontSource.valueOf(source.trim().toUpperCase(Locale.ROOT)));
         } catch (IllegalArgumentException ignored) {
            LOGGER.warn("fx style has unknown font source '{}'; builtin kept", source);
         }
      }
      String path = StyleConfigLoader.string(o, "path", null);
      if (path != null) {
         f.setPath(path.trim());
      }
      f.setOversample((float)StyleConfigLoader.doubleOf(o, "oversample", f.getOversample()));
      f.setShiftX((float)StyleConfigLoader.doubleOf(o, "shift_x", f.getShiftX()));
      f.setShiftY((float)StyleConfigLoader.doubleOf(o, "shift_y", f.getShiftY()));
      f.setFallbackBuiltin(StyleConfigLoader.string(o, "fallback_builtin", f.getFallbackBuiltin()));
      JsonElement fb = o.get("fallback_external");
      if (fb != null) {
         java.util.List<String> list = new java.util.ArrayList<>();
         if (fb.isJsonArray()) {
            for (JsonElement e : fb.getAsJsonArray()) {
               if (e.isJsonPrimitive() && !e.getAsString().isBlank()) {
                  list.add(e.getAsString().trim());
               }
            }
         } else if (fb.isJsonPrimitive() && !fb.getAsString().isBlank()) {
            for (String token : fb.getAsString().split("[,;，；]")) {
               if (!token.isBlank()) {
                  list.add(token.trim());
               }
            }
         }
         if (!list.isEmpty()) {
            f.setFallbackExternal(list);
         }
      }
      return f;
   }

   private static Map<String, Object> readCustom(JsonObject json) {
      Map<String, Object> custom = new LinkedHashMap<>();
      JsonElement element = json.get("custom");
      if (element != null && element.isJsonObject()) {
         for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            JsonElement value = entry.getValue();
            if (value.isJsonNull()) {
               custom.put(entry.getKey(), null);
            } else if (value.isJsonPrimitive()) {
               custom.put(entry.getKey(), value.getAsString());
            } else {
               custom.put(entry.getKey(), value.toString());
            }
         }
      }
      return custom;
   }

   private static void readDouble(JsonObject json, String key, Map<String, Object> params) {
      JsonElement element = json.get(key);
      if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
         params.put(key, element.getAsDouble());
      }
   }

   /** v1.0.2：批量收集数值参数。 */
   private static void collectDoubles(JsonObject json, Map<String, Object> params, String... keys) {
      for (String key : keys) {
         readDouble(json, key, params);
      }
   }

   /** v1.0.2：批量收集字符串参数（mode 等）。 */
   private static void collectStrings(JsonObject json, Map<String, Object> params, String... keys) {
      for (String key : keys) {
         String value = optString(json, key, null);
         if (value != null) {
            params.put(key, value);
         }
      }
   }

   private static String optString(JsonObject json, String key, String fallback) {
      JsonElement element = json.get(key);
      return element != null && element.isJsonPrimitive() ? element.getAsString() : fallback;
   }
}
