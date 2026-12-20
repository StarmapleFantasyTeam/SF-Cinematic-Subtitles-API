package sfmod.cinematic_subtitles.client;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraftforge.fml.loading.FMLPaths;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.parser.JsonTableParser;
import sfmod.cinematic_subtitles.parser.LrcParser;
import sfmod.cinematic_subtitles.parser.SfstParser;
import sfmod.cinematic_subtitles.parser.SrtParser;
import sfmod.cinematic_subtitles.render.ClientText;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;

public final class SubtitleSourceLoader {
   private SubtitleSourceLoader() {
   }

   public static SubtitleTable load(String reference, String typeOverride) throws Exception {
      String extension = extension(reference);
      String language = ClientText.currentLanguage();

      // v0.2.6：不带扩展名 = 按「已注册字幕 id」播放，走多格式共存 + 首选格式选择。
      // 带扩展名 = 明确指定某个文件，保持旧行为（/subtitles play demo_cg.sfst 仍可用）。
      if (extension.isEmpty()) {
         SubtitleLibraryLoader.refreshResourcePackOverrides();
         SubtitleTable resolved = SubtitleLibraryLoader.load(reference, typeOverride, language);
         if (resolved != null) {
            return resolved;
         }
         throw new IllegalArgumentException(
            "Subtitle id not registered: " + reference
               + " (put .srt/.sfst/.lrc/.json files under config/cinematic_subtitles/subtitles/, see /subtitles formats)"
         );
      }

      String content = read(reference);
      String id = fileName(reference);
      String type = typeOverride != null && !typeOverride.isBlank() ? typeOverride : null;
      switch (extension) {
         case "lrc":
            return LrcParser.parse(id, type == null ? "normal" : type, language, content);
         case "srt":
            return SrtParser.parse(id, type == null ? "normal" : type, language, content);
         case "sfst":
            return SfstParser.parse(id, type == null ? "normal" : type, language, content);
         case "json":
            return JsonTableParser.parse(content, id);
         default:
            throw new IllegalArgumentException("Unsupported subtitle format: " + extension);
      }
   }

   public static String read(String reference) throws Exception {
      String cleaned = reference.replace('\\', '/');
      if (cleaned.startsWith("assets/") || cleaned.matches("^[a-z0-9_.-]+:.*")) {
         String resource = cleaned.startsWith("assets/") ? cleaned.substring("assets/".length()) : cleaned;
         String[] parts = resource.split(":", 2);
         ResourceLocation location = parts.length == 2 ? new ResourceLocation(parts[0], parts[1]) : new ResourceLocation("cinematic_subtitles", parts[0]);
         Optional<Resource> found = Minecraft.getInstance().getResourceManager().getResource(location);
         if (found.isPresent()) {
            String var7;
            try (InputStream is = found.get().open()) {
               var7 = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }

            return var7;
         }
      }

      Path path = Path.of(reference);
      if (!path.isAbsolute()) {
         Path inSubtitles = StyleConfigLoader.subtitlesDir().resolve(reference);
         if (Files.exists(inSubtitles)) {
            path = inSubtitles;
         } else {
            path = FMLPaths.GAMEDIR.get().resolve(reference);
         }
      }

      if (!Files.exists(path)) {
         throw new IllegalArgumentException("Subtitle file not found: " + reference);
      } else {
         return Files.readString(path, StandardCharsets.UTF_8);
      }
   }

   public static String extension(String reference) {
      int dot = reference.lastIndexOf(46);
      return dot >= 0 ? reference.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
   }

   public static String fileName(String reference) {
      String cleaned = reference.replace('\\', '/');
      int slash = cleaned.lastIndexOf(47);
      String name = slash >= 0 ? cleaned.substring(slash + 1) : cleaned;
      int dot = name.lastIndexOf(46);
      return dot > 0 ? name.substring(0, dot) : name;
   }
}
