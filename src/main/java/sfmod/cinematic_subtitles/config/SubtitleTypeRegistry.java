package sfmod.cinematic_subtitles.config;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class SubtitleTypeRegistry {
   private static final Map<String, SubtitleStyleConfig> REGISTRY = new ConcurrentHashMap<>();

   private SubtitleTypeRegistry() {
   }

   public static void register(SubtitleStyleConfig config) {
      if (config != null && config.getType() != null && !config.getType().isBlank()) {
         REGISTRY.put(config.getType(), config);
      } else {
         throw new IllegalArgumentException("Subtitle type name must not be empty");
      }
   }

   public static SubtitleStyleConfig get(String typeName) {
      return typeName == null ? null : REGISTRY.get(typeName);
   }

   public static boolean contains(String typeName) {
      return typeName != null && REGISTRY.containsKey(typeName);
   }

   public static Map<String, SubtitleStyleConfig> all() {
      return Collections.unmodifiableMap(REGISTRY);
   }

   public static void clear() {
      REGISTRY.clear();
   }

   public static SubtitleStyleConfig getOrDefault(String typeName) {
      SubtitleStyleConfig config = get(typeName);
      if (config != null) {
         return config;
      } else {
         SubtitleStyleConfig fallback = new SubtitleStyleConfig();
         fallback.setType(typeName == null ? "normal" : typeName);
         fallback.getFont().setSize(20);
         fallback.getLayout().setAnchor(Anchor.BOTTOM_CENTER);
         fallback.getLayout().setOffsetY(-48);
         fallback.getEntryAnimation().setPreset("fade_in");
         fallback.getEntryAnimation().setDuration(400);
         fallback.getExitAnimation().setPreset("fade_out");
         fallback.getExitAnimation().setDuration(400);
         return fallback;
      }
   }
}
