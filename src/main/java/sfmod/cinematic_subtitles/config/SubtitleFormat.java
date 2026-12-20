package sfmod.cinematic_subtitles.config;

import java.util.Locale;

/**
 * v0.2.6：一条字幕可以共存的字幕文件格式。
 *
 * <p>同一个逻辑字幕 id 下可以同时存在 {@code .srt} / {@code .sfst} / {@code .lrc} /
 * {@code .json} 四份文件，外加一份「代码内嵌」表（{@link #INLINE}）；播放时由
 * {@code SubtitleLibrary} 按首选格式挑一份。</p>
 */
public enum SubtitleFormat {
   SRT("srt"),
   SFST("sfst"),
   LRC("lrc"),
   JSON("json"),
   /** 第三方模组通过 API 在代码里内嵌的 {@code SubtitleTable}。 */
   INLINE("inline");

   private final String key;

   SubtitleFormat(String key) {
      this.key = key;
   }

   public String key() {
      return this.key;
   }

   /** 文件扩展名；INLINE 没有文件，返回空串。 */
   public String extension() {
      return this == INLINE ? "" : this.key;
   }

   public boolean isFileFormat() {
      return this != INLINE;
   }

   /**
    * 宽松解析格式名：接受扩展名、带点前缀、常见别名。
    * 无法识别时返回 {@code null}（不抛异常，便于配置容错）。
    */
   public static SubtitleFormat from(String raw) {
      if (raw == null) {
         return null;
      }
      String s = raw.trim().toLowerCase(Locale.ROOT);
      if (s.startsWith(".")) {
         s = s.substring(1);
      }
      switch (s) {
         case "srt":
         case "subrip":
         case "sub":
            return SRT;
         case "sfst":
         case "st":
            return SFST;
         case "lrc":
         case "lyric":
         case "lyrics":
            return LRC;
         case "json":
         case "kv":
         case "keyvalue":
         case "key_value":
         case "key-value":
         case "map":
            return JSON;
         case "inline":
         case "code":
         case "embedded":
         case "embed":
         case "api":
            return INLINE;
         default:
            return null;
      }
   }

   /** 按文件扩展名解析；未知扩展名返回 null。 */
   public static SubtitleFormat fromExtension(String extension) {
      return from(extension);
   }

   /** 从文件名尾部取扩展名并解析；没有扩展名返回 null。 */
   public static SubtitleFormat fromFileName(String fileName) {
      if (fileName == null) {
         return null;
      }
      int dot = fileName.lastIndexOf('.');
      return dot >= 0 ? from(fileName.substring(dot + 1)) : null;
   }

   /** 与 {@link #from(String)} 相同，但无法识别时回落到指定默认值。 */
   public static SubtitleFormat fromOrDefault(String raw, SubtitleFormat fallback) {
      SubtitleFormat parsed = from(raw);
      return parsed != null ? parsed : fallback;
   }

   /** 首选格式缺失时，按此顺序寻找第一个实际存在的变体。SRT 为通用兜底格式。 */
   public static final SubtitleFormat[] FALLBACK_ORDER = new SubtitleFormat[]{
      SRT, SFST, LRC, JSON, INLINE
   };
}
