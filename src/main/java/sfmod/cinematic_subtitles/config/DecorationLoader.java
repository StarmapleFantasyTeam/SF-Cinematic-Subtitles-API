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
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * v1.0.1：独立装饰特效（{@code decorates}）的加载 / 解析 / 导出。
 *
 * <p>装饰放 {@code config/cinematic_subtitles/decorations/*.json}，与 styles / animations 分目录。
 * 文件形如：</p>
 * <pre>
 * {
 *   "id": "spin_runes",
 *   "extends": "base_deco",                 // 可选
 *   "resource": "textures/demo_badge.png",  // 也接受 path / image
 *   "source": "resource",                   // auto / file / resource
 *   "size": { "width": 32, "height": 32, "relative": false },
 *   "anchor": "center_left", "offset_x": -18, "offset_y": 0,
 *   "alpha": 1.0, "fps": 0, "front": true,
 *   "motion": {
 *     "move":    { "amplitude_x": 0, "amplitude_y": 6, "speed_x": 0, "speed_y": 0.6, "wave": "sine" },
 *     "rotate":  { "amplitude_deg": 360, "speed_deg": 0.15, "wave": "sine" },
 *     "scale":   { "amplitude": 0.15, "speed": 0.5, "wave": "sine" }
 *   },
 *   "custom": { "third_party_key": 123 }
 * }
 * </pre>
 */
public final class DecorationLoader {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/Decoration");
   private static final String[] DEFAULT_DECORATIONS = new String[]{"spin_runes", "float_sparkles", "pulse_halo"};

   private DecorationLoader() {
   }

   public static void bootstrap() {
      Path dir = StyleConfigLoader.decorationsDir();
      try {
         Files.createDirectories(dir);
      } catch (IOException e) {
         LOGGER.error("Failed to create decorations directory {}", dir, e);
         return;
      }
      for (String name : DEFAULT_DECORATIONS) {
         Path target = dir.resolve(name + ".json");
         if (Files.exists(target)) {
            continue;
         }
         String resource = "/assets/cinematic_subtitles/default_decorations/" + name + ".json";
         try (InputStream is = DecorationLoader.class.getResourceAsStream(resource)) {
            if (is != null) {
               Files.write(target, is.readAllBytes());
            } else {
               LOGGER.warn("Bundled decoration is missing: {}", resource);
            }
         } catch (IOException e) {
            LOGGER.warn("Failed to release decoration '{}'", resource, e);
         }
      }
   }

   public static int reload() {
      bootstrap();
      return loadAll();
   }

   /** 只解析 decorations/ 目录下全部文件，不释放默认文件。 */
   public static int loadAll() {
      DecorationRegistry.registerBuiltins();
      int count = 0;
      Path dir = StyleConfigLoader.decorationsDir();
      if (!Files.isDirectory(dir)) {
         return 0;
      }
      try (Stream<Path> files = Files.list(dir)) {
         for (Path file : files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")).toList()) {
            DecorationEffect effect = loadFile(file);
            if (effect != null) {
               count++;
            }
         }
      } catch (IOException e) {
         LOGGER.error("Failed to list decorations directory {}", dir, e);
      }
      return count;
   }

   public static DecorationEffect loadFile(Path file) {
      try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
         JsonElement root = JsonParser.parseReader(reader);
         if (root == null || !root.isJsonObject()) {
            LOGGER.warn("Decoration file is not a JSON object: {}", file);
            return null;
         }
         String fallback = StyleConfigLoader.stripDotJson(file.getFileName().toString());
         DecorationEffect effect = parse(root.getAsJsonObject(), fallback);
         effect.setSourceLabel("file");
         DecorationRegistry.register(effect);
         return effect;
      } catch (Exception e) {
         LOGGER.error("Failed to load decoration file {}", file, e);
         return null;
      }
   }

   /** 解析一个装饰 JSON。 */
   public static DecorationEffect parse(JsonObject o, String fallbackId) {
      DecorationEffect d = new DecorationEffect();
      d.setId(StyleConfigLoader.string(o, "id", fallbackId));
      d.setExtends(StyleConfigLoader.string(o, "extends", ""));
      d.setPath(StyleConfigLoader.string(o, "resource",
         StyleConfigLoader.string(o, "path", StyleConfigLoader.string(o, "image", ""))));
      d.setSource(InlineImage.Source.from(StyleConfigLoader.string(o, "source", "auto"), InlineImage.Source.AUTO));

      JsonObject size = StyleConfigLoader.object(o, "size");
      if (size != null) {
         d.setWidth((float)StyleConfigLoader.doubleOf(size, "width", 32.0));
         d.setHeight((float)StyleConfigLoader.doubleOf(size, "height", 32.0));
         d.setRelativeSize(StyleConfigLoader.bool(size, "relative", false));
      } else {
         d.setWidth((float)StyleConfigLoader.doubleOf(o, "width", 32.0));
         d.setHeight((float)StyleConfigLoader.doubleOf(o, "height", 32.0));
      }
      d.setAnchor(Anchor.from(StyleConfigLoader.string(o, "anchor", "center"), Anchor.CENTER));
      d.setOffsetX((float)StyleConfigLoader.doubleOf(o, "offset_x", 0.0));
      d.setOffsetY((float)StyleConfigLoader.doubleOf(o, "offset_y", 0.0));
      d.setAlpha((float)StyleConfigLoader.doubleOf(o, "alpha", 1.0));
      d.setFps(StyleConfigLoader.doubleOf(o, "fps", 0.0));
      d.setFront(StyleConfigLoader.bool(o, "front", true));

      JsonObject motion = StyleConfigLoader.object(o, "motion");
      if (motion != null) {
         JsonObject mv = StyleConfigLoader.object(motion, "move");
         if (mv != null) {
            d.withParam("amplitude_x", StyleConfigLoader.doubleOf(mv, "amplitude_x", d.getAmplitudeX()));
            d.withParam("amplitude_y", StyleConfigLoader.doubleOf(mv, "amplitude_y", d.getAmplitudeY()));
            d.withParam("speed_x", StyleConfigLoader.doubleOf(mv, "speed_x", d.getSpeedX()));
            d.withParam("speed_y", StyleConfigLoader.doubleOf(mv, "speed_y", d.getSpeedY()));
            d.setMoveAxis(DecorationEffect.MotionAxis.from(StyleConfigLoader.string(mv, "wave", "sine"), d.getMoveAxis()));
         }
         JsonObject rot = StyleConfigLoader.object(motion, "rotate");
         if (rot != null) {
            d.withParam("amplitude_deg", StyleConfigLoader.doubleOf(rot, "amplitude_deg", d.getAmplitudeDeg()));
            d.withParam("speed_deg", StyleConfigLoader.doubleOf(rot, "speed_deg", d.getSpeedDeg()));
            d.setRotateAxis(DecorationEffect.MotionAxis.from(StyleConfigLoader.string(rot, "wave", "sine"), d.getRotateAxis()));
         }
         JsonObject scl = StyleConfigLoader.object(motion, "scale");
         if (scl != null) {
            d.withParam("amplitude_scale", StyleConfigLoader.doubleOf(scl, "amplitude", d.getAmplitudeScale()));
            d.withParam("speed_scale", StyleConfigLoader.doubleOf(scl, "speed", d.getSpeedScale()));
            d.setScaleAxis(DecorationEffect.MotionAxis.from(StyleConfigLoader.string(scl, "wave", "sine"), d.getScaleAxis()));
         }
      }

      // 第三方自定义参数
      JsonObject custom = StyleConfigLoader.object(o, "custom");
      if (custom != null) {
         for (Map.Entry<String, JsonElement> e : custom.entrySet()) {
            Object value = StyleConfigLoader.toPlain(e.getValue());
            if (value != null) {
               d.setCustomParam(e.getKey(), value);
            }
         }
      }

      // 继承：基底先解析，再让本方案叠加
      if (!d.getExtends().isEmpty()) {
         DecorationEffect base = DecorationRegistry.get(d.getExtends());
         if (base != null) {
            d = d.overlay(base);
            d.setId(StyleConfigLoader.string(o, "id", fallbackId));
            d.setExtends(StyleConfigLoader.string(o, "extends", ""));
         }
      }
      return d;
   }

   /** 序列化为 JSON（含第三方自定义参数）。 */
   public static JsonObject toJson(DecorationEffect d) {
      JsonObject o = new JsonObject();
      o.addProperty("id", d.getId());
      if (!d.getExtends().isEmpty()) {
         o.addProperty("extends", d.getExtends());
      }
      o.addProperty("resource", d.getPath());
      o.addProperty("source", d.getSource().name().toLowerCase(Locale.ROOT));
      JsonObject size = new JsonObject();
      size.addProperty("width", d.getWidth());
      size.addProperty("height", d.getHeight());
      size.addProperty("relative", d.isRelativeSize());
      o.add("size", size);
      o.addProperty("anchor", d.getAnchor().name().toLowerCase(Locale.ROOT));
      o.addProperty("offset_x", d.getOffsetX());
      o.addProperty("offset_y", d.getOffsetY());
      o.addProperty("alpha", d.getAlpha());
      if (d.getFps() > 0.0) {
         o.addProperty("fps", d.getFps());
      }
      o.addProperty("front", d.isFront());

      JsonObject motion = new JsonObject();
      JsonObject mv = new JsonObject();
      mv.addProperty("amplitude_x", d.getAmplitudeX());
      mv.addProperty("amplitude_y", d.getAmplitudeY());
      mv.addProperty("speed_x", d.getSpeedX());
      mv.addProperty("speed_y", d.getSpeedY());
      mv.addProperty("wave", d.getMoveAxis().name().toLowerCase(Locale.ROOT));
      motion.add("move", mv);
      JsonObject rot = new JsonObject();
      rot.addProperty("amplitude_deg", d.getAmplitudeDeg());
      rot.addProperty("speed_deg", d.getSpeedDeg());
      rot.addProperty("wave", d.getRotateAxis().name().toLowerCase(Locale.ROOT));
      motion.add("rotate", rot);
      JsonObject scl = new JsonObject();
      scl.addProperty("amplitude", d.getAmplitudeScale());
      scl.addProperty("speed", d.getSpeedScale());
      scl.addProperty("wave", d.getScaleAxis().name().toLowerCase(Locale.ROOT));
      motion.add("scale", scl);
      o.add("motion", motion);

      if (!d.getCustomParams().isEmpty()) {
         JsonObject custom = new JsonObject();
         for (Map.Entry<String, Object> e : d.getCustomParams().entrySet()) {
            custom.add(e.getKey(), AnimationPresetLoader.plainToJson(e.getValue()));
         }
         o.add("custom", custom);
      }
      return o;
   }
}
