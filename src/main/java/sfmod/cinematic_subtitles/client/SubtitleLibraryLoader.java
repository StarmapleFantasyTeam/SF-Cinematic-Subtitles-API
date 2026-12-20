package sfmod.cinematic_subtitles.client;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.config.SubtitleFormat;
import sfmod.cinematic_subtitles.config.SubtitleLibraryScanner;
import sfmod.cinematic_subtitles.parser.JsonTableParser;
import sfmod.cinematic_subtitles.parser.LrcParser;
import sfmod.cinematic_subtitles.parser.SfstParser;
import sfmod.cinematic_subtitles.parser.SrtParser;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary.PreferenceSource;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;

/**
 * v0.2.6：客户端侧的字幕库装载器 —— 把「按 id 选格式」与「解析成 SubtitleTable」串起来。
 *
 * <p>负责三件事：</p>
 * <ol>
 *   <li>{@link #reload()}：扫描 config 目录（{@link SubtitleLibraryScanner}）+ 读资源包覆盖；</li>
 *   <li>{@link #refreshResourcePackOverrides()}：读资源包里的
 *       {@code assets/cinematic_subtitles/subtitle_formats.json}，覆盖每条已注册字幕的首选格式；</li>
 *   <li>{@link #load(String, String, String)}：按首选格式（缺失则回落）解析出可播放的表。</li>
 * </ol>
 */
public final class SubtitleLibraryLoader {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/Library");

   private SubtitleLibraryLoader() {
   }

   /** 全量重载：config 分组 / root.json / 玩家偏好 / 资源包覆盖。 */
   public static void reload() {
      SubtitleLibraryScanner.scan(StyleConfigLoader.subtitlesDir(), StyleConfigLoader.configRoot());
      refreshResourcePackOverrides();
   }

   /**
    * 读取资源包覆盖文件。每次播放也会调用一次，因此玩家在游戏里按 F3+T 重载资源包后
    * 覆盖立即生效，不需要额外命令。
    */
   public static void refreshResourcePackOverrides() {
      SubtitleLibrary.clearSource(PreferenceSource.RESOURCE_PACK);
      try {
         ResourceLocation location = new ResourceLocation("cinematic_subtitles", SubtitleLibraryScanner.RESOURCE_PACK_FILE);
         Optional<Resource> found = Minecraft.getInstance().getResourceManager().getResource(location);
         if (found.isEmpty()) {
            return;
         }
         String json;
         try (InputStream is = found.get().open()) {
            json = new String(is.readAllBytes(), StandardCharsets.UTF_8);
         }
         int applied = SubtitleLibraryScanner.applyPreferenceFile(json, PreferenceSource.RESOURCE_PACK);
         LOGGER.info("Applied {} resource-pack subtitle format override(s)", applied);
      } catch (Exception e) {
         LOGGER.debug("No resource-pack subtitle format overrides: {}", e.toString());
      }
   }

   /**
    * 按 id（可写 {@code group/id}、短名 {@code id}、或带扩展名的 {@code id.srt}）解析出表。
    *
    * @return 未注册该 id 或没有可用格式时返回 {@code null}
    */
   public static SubtitleTable load(String reference, String typeOverride, String language) {
      SubtitleLibrary.Resolution resolved = SubtitleLibrary.resolve(reference);
      if (resolved == null) {
         return null;
      }
      String type = typeOverride != null && !typeOverride.isBlank() ? typeOverride : null;
      if (type == null) {
         String groupType = SubtitleLibraryScanner.typeFor(resolved.id);
         if (!groupType.isEmpty()) {
            type = groupType;
         }
      }
      if (type == null) {
         type = "normal";
      }

      if (resolved.format == SubtitleFormat.INLINE) {
         return resolved.embeddedTable instanceof SubtitleTable ? (SubtitleTable)resolved.embeddedTable : null;
      }
      if (resolved.content == null) {
         return null;
      }
      return parse(resolved.id, resolved.format, resolved.content, type, language);
   }

   /** 把某一份格式的原文交给对应解析器。 */
   public static SubtitleTable parse(String id, SubtitleFormat format, String content, String type, String language) {
      switch (format) {
         case SRT:
            return SrtParser.parse(id, type, language, content);
         case SFST:
            return SfstParser.parse(id, type, language, content);
         case LRC:
            return LrcParser.parse(id, type, language, content);
         case JSON:
            return JsonTableParser.parse(content, id);
         default:
            throw new IllegalArgumentException("No parser for subtitle format: " + format);
      }
   }
}
