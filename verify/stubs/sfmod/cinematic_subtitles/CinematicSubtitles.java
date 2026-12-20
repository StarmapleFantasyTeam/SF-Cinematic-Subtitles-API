package sfmod.cinematic_subtitles;

/**
 * 仅用于 verify 集成自检的最小替身：让 SfstParser 的日志调用在没有 Forge/slf4j 的环境下也能编译。
 * 不参与工程编译（Gradle 只编译 src/main/java）。
 */
public final class CinematicSubtitles {
   public static final SimpleLogger LOGGER = new SimpleLogger();

   private CinematicSubtitles() {
   }

   public static final class SimpleLogger {
      public void warn(String message, Object... args) {
      }

      public void debug(String message, Object... args) {
      }

      public void info(String message, Object... args) {
      }
   }
}
