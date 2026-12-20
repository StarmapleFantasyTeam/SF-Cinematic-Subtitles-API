package sfmod.cinematic_subtitles.config;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v0.2.6：字幕分组目录里的 {@code root.json} 模型。
 *
 * <pre>
 * {
 *   "default_format": "srt",              // 该分组的首选格式；不写则不设置本层
 *   "type": "dialogue",                   // 可选：该分组默认字幕样式
 *   "preferred": {                        // 可选：分组内逐条覆盖
 *     "intro": "sfst",
 *     "ending": "lrc"
 *   }
 * }
 * </pre>
 *
 * <p>纯 Java POJO，JSON 解析在 {@code SubtitleLibraryScanner} 完成，便于自检。</p>
 */
public final class GroupRoot {
   private SubtitleFormat defaultFormat = null;
   private String type = "";
   private final Map<String, SubtitleFormat> preferred = new LinkedHashMap<>();

   public GroupRoot() {
   }

   /** null 表示 root.json 里没写 default_format（此时不占用 GROUP_ROOT 层，交给全局默认）。 */
   public SubtitleFormat getDefaultFormat() {
      return this.defaultFormat;
   }

   public void setDefaultFormat(SubtitleFormat defaultFormat) {
      this.defaultFormat = defaultFormat;
   }

   public String getType() {
      return this.type;
   }

   public void setType(String type) {
      this.type = type == null ? "" : type;
   }

   public Map<String, SubtitleFormat> getPreferred() {
      return this.preferred;
   }

   public void putPreferred(String id, SubtitleFormat format) {
      if (id != null && !id.isBlank() && format != null) {
         this.preferred.put(id.trim(), format);
      }
   }
}
