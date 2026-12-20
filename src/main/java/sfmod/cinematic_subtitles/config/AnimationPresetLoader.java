package sfmod.cinematic_subtitles.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * v1.0.0：独立动画方案文件的加载 / 解析 / 导出。
 *
 * <p>动画方案放在 {@code config/cinematic_subtitles/animations/*.json}，与字形样式文件
 * （{@code styles/}）彻底分离。文件形如：</p>
 *
 * <pre>
 * {
 *   "id": "neon_intro",
 *   "extends": "base_preset",              // 可选：继承另一个方案
 *   "entry": { "preset": "neon_flicker", "duration": 900, "params": { "flicker_count": 3 } },
 *   "exit":  { "preset": "fade_out", "duration": 400 },
 *   "idle":  { "preset": "shimmer", "band_width": 3, "speed_tick": 0.3 },
 *   "custom": { "any_third_party_key": 123 }  // 第三方自定义参数，导出原样写回
 * }
 * </pre>
 */
public final class AnimationPresetLoader {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/Animation");
   /** 随模组附带的默认动画方案（释放到 animations/ 目录）。 */
   private static final String[] DEFAULT_ANIMATIONS = new String[]{
      "neon_intro", "typewriter_reveal", "pop_shake", "glitch_cut", "soft_blink"
   };

   private AnimationPresetLoader() {
   }

   public static void bootstrap() {
      Path dir = StyleConfigLoader.animationDir();
      try {
         Files.createDirectories(dir);
      } catch (IOException e) {
         LOGGER.error("Failed to create animation directory {}", dir, e);
         return;
      }
      for (String name : DEFAULT_ANIMATIONS) {
         Path target = dir.resolve(name + ".json");
         if (!Files.exists(target)) {
            String resource = "/assets/cinematic_subtitles/default_animations/" + name + ".json";
            try (InputStream is = AnimationPresetLoader.class.getResourceAsStream(resource)) {
               if (is != null) {
                  Files.write(target, is.readAllBytes());
               } else {
                  LOGGER.warn("Bundled animation preset is missing: {}", resource);
               }
            } catch (IOException e) {
               LOGGER.warn("Failed to release animation preset '{}'", resource, e);
            }
         }
      }
   }

   /** 重新加载全部动画方案（先释放默认文件，再解析）。返回从文件加载的数量。 */
   public static int reload() {
      bootstrap();
      return loadAll();
   }

   /** 只解析 animations/ 目录下全部方案文件，不做目录释放。返回加载数量。 */
   public static int loadAll() {
      AnimationPresetRegistry.registerBuiltins();
      int count = 0;
      Path dir = StyleConfigLoader.animationDir();
      if (!Files.isDirectory(dir)) {
         return 0;
      }
      try (Stream<Path> files = Files.list(dir)) {
         for (Path file : files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")).toList()) {
            AnimationPreset preset = loadFile(file);
            if (preset != null) {
               count++;
            }
         }
      } catch (IOException e) {
         LOGGER.error("Failed to list animation directory {}", dir, e);
      }
      return count;
   }

   public static AnimationPreset loadFile(Path file) {
      try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
         JsonElement root = JsonParser.parseReader(reader);
         if (root == null || !root.isJsonObject()) {
            LOGGER.warn("Animation file is not a JSON object: {}", file);
            return null;
         }
         String fallback = StyleConfigLoader.stripDotJson(file.getFileName().toString());
         AnimationPreset preset = parse(root.getAsJsonObject(), fallback);
         preset.setSource("file");
         AnimationPresetRegistry.register(preset);
         return preset;
      } catch (Exception e) {
         LOGGER.error("Failed to load animation file {}", file, e);
         return null;
      }
   }

   /** 解析一个动画方案 JSON 对象。 */
   public static AnimationPreset parse(JsonObject o, String fallbackId) {
      AnimationPreset preset = new AnimationPreset(StyleConfigLoader.string(o, "id", fallbackId));
      preset.setExtendsPreset(StyleConfigLoader.string(o, "extends", StyleConfigLoader.string(o, "extends_preset", "")));

      JsonObject entry = StyleConfigLoader.object(o, "entry");
      if (entry != null) {
         preset.setEntry(parseAnimation(entry));
      }
      JsonObject exit = StyleConfigLoader.object(o, "exit");
      if (exit != null) {
         preset.setExit(parseAnimation(exit));
      }
      JsonObject idle = StyleConfigLoader.object(o, "idle");
      if (idle != null) {
         preset.setIdle(StyleConfigLoader.parseIdleAnimation(idle));
      }

      // 第三方自定义参数：custom 段 + 顶层未识别字段
      JsonObject custom = StyleConfigLoader.object(o, "custom");
      if (custom != null) {
         for (Map.Entry<String, JsonElement> e : custom.entrySet()) {
            Object value = StyleConfigLoader.toPlain(e.getValue());
            if (value != null) {
               preset.setCustomParam(e.getKey(), value);
            }
         }
      }
      return preset;
   }

   private static AnimationConfig parseAnimation(JsonObject o) {
      AnimationConfig cfg = new AnimationConfig(
         StyleConfigLoader.string(o, "preset", "fade_in"),
         StyleConfigLoader.integer(o, "duration", 500)
      );
      JsonObject params = StyleConfigLoader.object(o, "params");
      if (params != null) {
         for (Map.Entry<String, JsonElement> e : params.entrySet()) {
            JsonElement v = e.getValue();
            if (v != null && v.isJsonPrimitive()) {
               com.google.gson.JsonPrimitive p = v.getAsJsonPrimitive();
               if (p.isNumber()) {
                  cfg.withParam(e.getKey(), p.getAsDouble());
               } else if (p.isBoolean()) {
                  cfg.withParam(e.getKey(), p.getAsBoolean() ? 1.0 : 0.0);
               }
            }
         }
      }
      return cfg;
   }

   /** 把一个动画方案序列化成 JSON 对象（第三方自定义参数一并写回）。 */
   public static JsonObject toJson(AnimationPreset preset) {
      JsonObject o = new JsonObject();
      o.addProperty("id", preset.getId());
      if (!preset.getExtendsPreset().isEmpty()) {
         o.addProperty("extends", preset.getExtendsPreset());
      }
      o.add("entry", animationToJson(preset.getEntry()));
      o.add("exit", animationToJson(preset.getExit()));
      o.add("idle", idleToJson(preset.getIdle()));
      if (!preset.getCustomParams().isEmpty()) {
         JsonObject custom = new JsonObject();
         for (Map.Entry<String, Object> e : preset.getCustomParams().entrySet()) {
            custom.add(e.getKey(), plainToJson(e.getValue()));
         }
         o.add("custom", custom);
      }
      return o;
   }

   private static JsonObject animationToJson(AnimationConfig cfg) {
      JsonObject o = new JsonObject();
      o.addProperty("preset", cfg.getPreset());
      o.addProperty("duration", cfg.getDuration());
      if (!cfg.getParams().isEmpty()) {
         JsonObject params = new JsonObject();
         for (Map.Entry<String, Double> e : cfg.getParams().entrySet()) {
            params.addProperty(e.getKey(), e.getValue());
         }
         o.add("params", params);
      }
      return o;
   }

   private static JsonObject idleToJson(IdleAnimationConfig idle) {
      JsonObject o = new JsonObject();
      o.addProperty("preset", idle.getPreset().name().toLowerCase(Locale.ROOT));
      // 把全部参数都写进 params，保证 round-trip 完整
      JsonObject params = new JsonObject();
      params.addProperty("amplitude_x", idle.getAmplitudeX());
      params.addProperty("amplitude_y", idle.getAmplitudeY());
      params.addProperty("speed", idle.getSpeed());
      params.addProperty("period", idle.getPeriod());
      params.addProperty("min_alpha", idle.getMinAlpha());
      params.addProperty("band_width", idle.getBandWidth());
      params.addProperty("gap", idle.getGap());
      params.addProperty("speed_tick", idle.getSpeedTick());
      o.add("params", params);
      o.addProperty("color", idle.getColor());
      return o;
   }

   /** 标准 Java 值 -> Gson JsonElement（导出第三方自定义参数用）。 */
   static JsonElement plainToJson(Object value) {
      if (value == null) {
         return com.google.gson.JsonNull.INSTANCE;
      }
      if (value instanceof Boolean) {
         return new com.google.gson.JsonPrimitive((Boolean)value);
      }
      if (value instanceof Number) {
         return new com.google.gson.JsonPrimitive(((Number)value).doubleValue());
      }
      if (value instanceof String) {
         return new com.google.gson.JsonPrimitive((String)value);
      }
      if (value instanceof Map) {
         JsonObject o = new JsonObject();
         for (Map.Entry<?, ?> e : ((Map<?, ?>)value).entrySet()) {
            o.add(String.valueOf(e.getKey()), plainToJson(e.getValue()));
         }
         return o;
      }
      if (value instanceof Iterable) {
         JsonArray a = new JsonArray();
         for (Object child : (Iterable<?>)value) {
            a.add(plainToJson(child));
         }
         return a;
      }
      return new com.google.gson.JsonPrimitive(String.valueOf(value));
   }
}
