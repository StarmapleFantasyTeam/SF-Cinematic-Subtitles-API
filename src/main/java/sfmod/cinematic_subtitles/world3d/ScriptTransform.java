package sfmod.cinematic_subtitles.world3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;

/**
 * v1.1.0：字幕脚本变换工具 —— 标签匹配 + 多 style 合并引擎。
 *
 * <h3>标签匹配</h3>
 * <p>字幕行文本里可写 {@code {tag="字符串内容"}}（也兼容单引号 / 无引号）。宿主代码按标签
 * 批量提取持有该标签的字幕行，再用 {@link #replaceTagged(SubtitleTable, String, SubtitleTable)}
 * 把这些行替换为指定单条字幕文件的内容。</p>
 *
 * <h3>多 style 合并</h3>
 * <p>在单个字幕文件里合并多种不同字体：先核对每条的 style（typeOverride），再看时间轴是否重叠：</p>
 * <ul>
 *   <li><b>style 相同 + 时间轴重叠</b>：下一条的开始点直接替换上一条——<b>上一条整条作废（删除）</b>，
 *       切换到下一条（用户 1.1.0 明确语义，非截断保留前半段）。</li>
 *   <li><b>style 不同</b>：两条字幕轨同时保留、同时渲染（不互相覆盖）。</li>
 * </ul>
 *
 * <p>纯 Java，可脱离游戏独立自检。</p>
 */
public final class ScriptTransform {
   /** {tag="..."} / {tag='...'} / {tag=...} */
   private static final Pattern TAG_TOKEN = Pattern.compile("\\{tag\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^}\\s]+)}", Pattern.CASE_INSENSITIVE);

   private ScriptTransform() {
   }

   /** 从一段文本中提取全部 tag 值（去重、保序）。 */
   public static List<String> extractTags(String raw) {
      List<String> out = new ArrayList<>();
      if (raw == null) {
         return out;
      }
      Matcher m = TAG_TOKEN.matcher(raw);
      while (m.find()) {
         String v = m.group(1);
         if (v.length() >= 2 && (v.charAt(0) == '"' || v.charAt(0) == '\'')) {
            v = v.substring(1, v.length() - 1);
         }
         v = v.trim();
         if (!v.isEmpty() && !out.contains(v)) {
            out.add(v);
         }
      }
      return out;
   }

   /** 从字幕文本对象提取标签。 */
   public static List<String> tagsOf(SubtitleText text) {
      return extractTags(text == null ? null : text.raw());
   }

   /** 一条字幕是否持有指定标签。 */
   public static boolean hasTag(SubtitleEntry entry, String tag) {
      if (entry == null || tag == null) {
         return false;
      }
      for (String t : tagsOf(entry.getText())) {
         if (tag.equalsIgnoreCase(t)) {
            return true;
         }
      }
      return false;
   }

   /** 从字幕表里按标签批量提取持有的字幕行（所有语言轨）。 */
   public static List<SubtitleEntry> extractTagged(SubtitleTable table, String tag) {
      List<SubtitleEntry> out = new ArrayList<>();
      if (table == null) {
         return out;
      }
      for (List<SubtitleEntry> track : table.getTracks().values()) {
         for (SubtitleEntry e : track) {
            if (hasTag(e, tag)) {
               out.add(e);
            }
         }
      }
      return out;
   }

   /** 标签替换结果：新表 + 被替换掉的行数。 */
   public static final class ReplaceResult {
      public final SubtitleTable table;
      public final int replaced;

      ReplaceResult(SubtitleTable table, int replaced) {
         this.table = table;
         this.replaced = replaced;
      }
   }

   /**
    * 按标签批量替换：把表内所有持有 {@code tag} 的字幕行移除，插入替换表里对应轨的条目
    * （"根据模组代码替换这些字幕为指定的单条字幕文件"）。返回新表与被替换行数（原表不可变）。
    */
   public static ReplaceResult replaceTagged(SubtitleTable table, String tag, SubtitleTable replacement) {
      if (table == null) {
         return new ReplaceResult(null, 0);
      }
      int removed = 0;
      Map<String, List<SubtitleEntry>> rebuilt = new LinkedHashMap<>();
      for (Map.Entry<String, List<SubtitleEntry>> track : table.getTracks().entrySet()) {
         List<SubtitleEntry> src = track.getValue();
         List<SubtitleEntry> kept = new ArrayList<>();
         for (SubtitleEntry e : src) {
            if (hasTag(e, tag)) {
               removed++;
            } else {
               kept.add(e);
            }
         }
         if (replacement != null) {
            List<SubtitleEntry> rep = replacement.entriesFor(track.getKey());
            if (rep.isEmpty()) {
               rep = replacement.primaryEntries();
            }
            kept.addAll(rep);
         }
         rebuilt.put(track.getKey(), List.copyOf(kept));
      }
      SubtitleTable result = new SubtitleTable(
         table.getTableId(), table.getDefaultType(), rebuilt, table.getCredits(), table.getSource());
      return new ReplaceResult(result, removed);
   }

   /** 合并结果：按轨保留条目。 */
   public static final class MergeResult {
      public final Map<String, List<SubtitleEntry>> tracks;
      public final int removedBySameStyleOverlap;

      MergeResult(Map<String, List<SubtitleEntry>> tracks, int removed) {
         this.tracks = tracks;
         this.removedBySameStyleOverlap = removed;
      }
   }

   /**
    * 多 style 合并：对每条语言轨独立执行"同 style 重叠 → 上一条整条删除；异 style → 并行保留"。
    *
    * @param table       输入字幕表
    * @param styleNameOf 取一条字幕的 style 标识的函数（如 typeOverride，缺省时用表默认 type）
    */
   public static MergeResult mergeStyles(SubtitleTable table, java.util.function.Function<SubtitleEntry, String> styleNameOf) {
      Map<String, List<SubtitleEntry>> out = new LinkedHashMap<>();
      int removedTotal = 0;
      if (table == null) {
         return new MergeResult(out, 0);
      }
      java.util.function.Function<SubtitleEntry, String> styleOf = styleNameOf == null
         ? e -> e.getTypeOverride() == null || e.getTypeOverride().isBlank() ? table.getDefaultType() : e.getTypeOverride()
         : styleNameOf;

      for (Map.Entry<String, List<SubtitleEntry>> track : table.getTracks().entrySet()) {
         List<SubtitleEntry> sorted = new ArrayList<>(track.getValue());
         sorted.sort(Comparator.comparingDouble(SubtitleEntry::getStart).thenComparingDouble(SubtitleEntry::getEnd));
         List<SubtitleEntry> merged = new ArrayList<>();
         // 每个 style 单独跟踪"当前保留的最后一条"——不同 style 互不影响，可并行渲染
         Map<String, SubtitleEntry> lastByStyle = new LinkedHashMap<>();

         for (SubtitleEntry e : sorted) {
            String style = styleOf.apply(e);
            String key = styleKey(style);
            SubtitleEntry prev = lastByStyle.get(key);
            if (prev != null && overlaps(prev, e)) {
               // style 相同（已按 key 分组）且时间轴重叠 → 上一条整条删除，切换到下一条
               merged.remove(prev);
               removedTotal++;
            }
            merged.add(e);
            lastByStyle.put(key, e);
         }
         out.put(track.getKey(), List.copyOf(merged));
      }
      return new MergeResult(out, removedTotal);
   }

   private static String styleKey(String s) {
      return s == null ? "" : s.trim().toLowerCase();
   }

   /** 判断两条时间轴是否重叠（[a,b) 相交，且允许端点相等视为衔接不重叠）。 */
   public static boolean overlaps(SubtitleEntry a, SubtitleEntry b) {
      if (a == null || b == null) {
         return false;
      }
      return a.getStart() < b.getEnd() && b.getStart() < a.getEnd();
   }

   /** 保留的辅助（供自检/调用方复用）。 */
   public static SubtitleEntry copyPreserving(SubtitleEntry e, double start, double end) {
      return new SubtitleEntry(start, end, e.getText(), e.getTypeOverride(), e.getAnimationOverride(),
         e.getScreenBind(), e.getFontFxOverride(), e.isFxOnly(), e.getPos());
   }
}
