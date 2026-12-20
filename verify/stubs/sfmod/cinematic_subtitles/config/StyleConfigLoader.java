package sfmod.cinematic_subtitles.config;

import java.nio.file.Path;

/**
 * 仅用于 verify 集成自检的最小替身：SubtitleTable.exportSrt() 只用到 exportsDir()。
 * 不参与工程编译。
 */
public final class StyleConfigLoader {
   private StyleConfigLoader() {
   }

   public static Path exportsDir() {
      return Path.of(".");
   }
}
