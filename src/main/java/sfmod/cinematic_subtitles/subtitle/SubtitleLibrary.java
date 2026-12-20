package sfmod.cinematic_subtitles.subtitle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import sfmod.cinematic_subtitles.config.SubtitleFormat;

/**
 * v0.2.6：字幕资源库 —— 让「一条字幕」可以同时共存多种格式，并按首选格式挑一份播放。
 *
 * <p>本类是<b>纯 Java</b>实现（不引用 Minecraft / Forge / Gson），便于脱离游戏自检。
 * 文件读取、{@code root.json} 解析、资源包覆盖都在 client 层完成，再把结果喂进来：
 * {@link #registerContent} / {@link #registerEmbedded} / {@link #setPreferred} /
 * {@link #setDefaultFormat}。</p>
 *
 * <h3>首选格式的优先级（高 → 低）</h3>
 * <ol>
 *   <li>每条字幕的显式偏好：{@code PLAYER} &gt; {@code RESOURCE_PACK} &gt; {@code GROUP_ROOT}</li>
 *   <li>默认格式：{@code PLAYER} &gt; {@code RESOURCE_PACK} &gt; {@code GROUP_ROOT}（分组 root.json）
 *       &gt; {@code API_GLOBAL}（第三方模组代码指定） &gt; 内置 {@code SRT}</li>
 * </ol>
 * 显式偏好始终优先于任何「默认格式」。若首选格式在该 id 下没有对应变体，则按
 * {@link SubtitleFormat#FALLBACK_ORDER}（srt → sfst → lrc → json → inline）回落到第一个存在的格式。
 */
public final class SubtitleLibrary {
   private SubtitleLibrary() {
   }

   /** 偏好来源；ordinal 越大优先级越高。 */
   public enum PreferenceSource {
      BUILTIN,
      API_GLOBAL,
      GROUP_ROOT,
      RESOURCE_PACK,
      PLAYER
   }

   private static final PreferenceSource[] SOURCES_HIGH_TO_LOW = new PreferenceSource[]{
      PreferenceSource.PLAYER,
      PreferenceSource.RESOURCE_PACK,
      PreferenceSource.GROUP_ROOT,
      PreferenceSource.API_GLOBAL,
      PreferenceSource.BUILTIN
   };

   /** id(规范化) -> format -> 文件内容原文。 */
   private static final Map<String, Map<SubtitleFormat, String>> CONTENTS = new ConcurrentHashMap<>();
   /** id(规范化) -> 代码内嵌的 SubtitleTable 实例（用 Object 避免本类依赖表模型）。 */
   private static final Map<String, Object> EMBEDDED = new ConcurrentHashMap<>();
   /** id(规范化) -> 首次注册时的显示用 id。 */
   private static final Map<String, String> DISPLAY_IDS = new ConcurrentHashMap<>();
   private static final Map<PreferenceSource, Map<String, SubtitleFormat>> PER_ID = new EnumMap<>(PreferenceSource.class);
   private static final Map<PreferenceSource, SubtitleFormat> DEFAULTS = new EnumMap<>(PreferenceSource.class);

   static {
      for (PreferenceSource src : PreferenceSource.values()) {
         PER_ID.put(src, new ConcurrentHashMap<>());
      }
      DEFAULTS.put(PreferenceSource.BUILTIN, SubtitleFormat.SRT);
   }

   // ---------- 变体注册 ----------

   /** 注册一份文件内容变体；content 为 null 表示移除该格式。 */
   public static void registerContent(String id, SubtitleFormat format, String content) {
      if (id == null || id.isBlank() || format == null || !format.isFileFormat()) {
         return;
      }
      String key = normalize(id);
      DISPLAY_IDS.computeIfAbsent(key, k -> id.trim());
      Map<SubtitleFormat, String> variants = CONTENTS.computeIfAbsent(key, k -> new ConcurrentHashMap<>());
      if (content == null) {
         variants.remove(format);
      } else {
         variants.put(format, content);
      }
   }

   /**
    * 注册一份「代码内嵌」变体。典型用法是第三方模组在 {@code FMLClientSetupEvent} 里
    * 用 {@code SubtitleTable.builder()...build()} 构造一张表直接注册。
    */
   public static void registerEmbedded(String id, Object table) {
      if (id == null || id.isBlank() || table == null) {
         return;
      }
      String key = normalize(id);
      DISPLAY_IDS.computeIfAbsent(key, k -> id.trim());
      EMBEDDED.put(key, table);
   }

   public static void removeEmbedded(String id) {
      if (id != null) {
         EMBEDDED.remove(normalize(id));
      }
   }

   /** 该 id 下实际存在哪些格式（含内嵌）。 */
   public static Set<SubtitleFormat> availableFormats(String id) {
      String key = findKey(id);
      Set<SubtitleFormat> out = new LinkedHashSet<>();
      if (key != null) {
         Map<SubtitleFormat, String> variants = CONTENTS.get(key);
         if (variants != null) {
            for (SubtitleFormat f : SubtitleFormat.FALLBACK_ORDER) {
               if (variants.containsKey(f)) {
                  out.add(f);
               }
            }
         }
         if (EMBEDDED.containsKey(key)) {
            out.add(SubtitleFormat.INLINE);
         }
      }
      return out;
   }

   public static boolean has(String id) {
      return findKey(id) != null;
   }

   // ---------- 偏好设置 ----------

   /** 给某一条字幕设置显式首选格式（覆盖该来源下旧值）。 */
   public static void setPreferred(String id, PreferenceSource source, SubtitleFormat format) {
      if (id == null || id.isBlank() || source == null) {
         return;
      }
      String key = normalize(id);
      DISPLAY_IDS.computeIfAbsent(key, k -> id.trim());
      if (format == null) {
         PER_ID.get(source).remove(key);
      } else {
         PER_ID.get(source).put(key, format);
      }
   }

   /** 设置某个来源的全局默认格式；不设置任何来源时内置默认即 SRT。 */
   public static void setDefaultFormat(PreferenceSource source, SubtitleFormat format) {
      if (source == null || source == PreferenceSource.BUILTIN) {
         return;
      }
      if (format == null) {
         DEFAULTS.remove(source);
      } else {
         DEFAULTS.put(source, format);
      }
   }

   public static SubtitleFormat defaultFormat(PreferenceSource source) {
      return source == null ? null : DEFAULTS.get(source);
   }

   /** 清空某个来源的全部偏好（reload 时用于 GroupRoot / ResourcePack / Player 层）。 */
   public static void clearSource(PreferenceSource source) {
      if (source == null || source == PreferenceSource.BUILTIN) {
         return;
      }
      PER_ID.get(source).clear();
      DEFAULTS.remove(source);
   }

   /** 清空扫描得到的文件变体；保留代码内嵌表与第三方模组设置的全局默认。 */
   public static void clearFileVariants() {
      CONTENTS.clear();
      DISPLAY_IDS.keySet().removeIf(k -> !EMBEDDED.containsKey(k));
   }

   /** 完全清空（含内嵌与全部偏好），仅用于测试。 */
   public static void clear() {
      CONTENTS.clear();
      EMBEDDED.clear();
      DISPLAY_IDS.clear();
      for (PreferenceSource src : PreferenceSource.values()) {
         PER_ID.get(src).clear();
      }
      DEFAULTS.clear();
      DEFAULTS.put(PreferenceSource.BUILTIN, SubtitleFormat.SRT);
   }

   // ---------- 解析 ----------

   /**
    * 计算某条字幕最终生效的首选格式（不含回落）。永远返回非 null，兜底为 SRT。
    */
   public static SubtitleFormat preferredFormat(String id) {
      String key = id == null ? null : normalize(id);
      if (key != null) {
         // 1) 每条字幕的显式偏好，来源从高到低
         for (PreferenceSource src : SOURCES_HIGH_TO_LOW) {
            SubtitleFormat f = PER_ID.get(src).get(key);
            if (f != null) {
               return f;
            }
         }
      }
      // 2) 默认格式，来源从高到低
      for (PreferenceSource src : SOURCES_HIGH_TO_LOW) {
         SubtitleFormat f = DEFAULTS.get(src);
         if (f != null) {
            return f;
         }
      }
      return SubtitleFormat.SRT;
   }

   /** 返回某条字幕显式偏好的来源；没有显式偏好返回 null。 */
   public static PreferenceSource explicitSource(String id) {
      String key = id == null ? null : normalize(id);
      if (key == null) {
         return null;
      }
      for (PreferenceSource src : SOURCES_HIGH_TO_LOW) {
         if (PER_ID.get(src).containsKey(key)) {
            return src;
         }
      }
      return null;
   }

   /**
    * 选出实际要播放的那一份变体。若首选格式不存在，按 FALLBACK_ORDER 回落。
    * 返回 null 表示该 id 未注册任何可用变体。
    */
   public static Resolution resolve(String id) {
      String key = findKey(id);
      if (key == null) {
         return null;
      }
      SubtitleFormat preferred = preferredFormat(key);
      Map<SubtitleFormat, String> variants = CONTENTS.getOrDefault(key, Map.of());
      Object embedded = EMBEDDED.get(key);

      SubtitleFormat chosen = variantExists(preferred, variants, embedded) ? preferred : null;
      boolean fromFallback = false;
      if (chosen == null) {
         for (SubtitleFormat f : SubtitleFormat.FALLBACK_ORDER) {
            if (variantExists(f, variants, embedded)) {
               chosen = f;
               fromFallback = true;
               break;
            }
         }
      }
      if (chosen == null) {
         return null;
      }
      String content = variants.get(chosen);
      return new Resolution(DISPLAY_IDS.getOrDefault(key, key), chosen, content,
         chosen == SubtitleFormat.INLINE ? embedded : null, fromFallback);
   }

   private static boolean variantExists(SubtitleFormat format, Map<SubtitleFormat, String> variants, Object embedded) {
      return format == SubtitleFormat.INLINE ? embedded != null : variants.containsKey(format);
   }

   /** 已注册字幕的快照，供命令列出。 */
   public static List<Entry> snapshot() {
      Set<String> keys = new LinkedHashSet<>(CONTENTS.keySet());
      keys.addAll(EMBEDDED.keySet());
      List<Entry> out = new ArrayList<>();
      for (String key : keys) {
         String display = DISPLAY_IDS.getOrDefault(key, key);
         out.add(new Entry(display, Set.copyOf(availableFormats(key)), preferredFormat(key), explicitSource(key)));
      }
      out.sort((a, b) -> a.id.compareToIgnoreCase(b.id));
      return out;
   }

   public static int size() {
      Set<String> keys = new LinkedHashSet<>(CONTENTS.keySet());
      keys.addAll(EMBEDDED.keySet());
      return keys.size();
   }

   // ---------- id 规范化 / 短名查找 ----------

   /**
    * 支持三种引用写法：完整 {@code group/id}、短名 {@code id}（唯一时命中）、
    * 以及带扩展名的 {@code id.srt}（会自动去掉扩展名）。
    */
   private static String findKey(String reference) {
      if (reference == null || reference.isBlank()) {
         return null;
      }
      String raw = normalize(reference);
      int dot = raw.lastIndexOf('.');
      if (dot > raw.lastIndexOf('/')) {
         raw = raw.substring(0, dot);
      }
      if (CONTENTS.containsKey(raw) || EMBEDDED.containsKey(raw)) {
         return raw;
      }
      // 短名匹配：所有以 "/短名" 结尾的 key，唯一时命中
      String suffix = "/" + raw;
      String match = null;
      Set<String> keys = new LinkedHashSet<>(CONTENTS.keySet());
      keys.addAll(EMBEDDED.keySet());
      for (String key : keys) {
         if (key.equals(raw)) {
            return key;
         }
         if (key.endsWith(suffix)) {
            if (match != null) {
               return null; // 多个分组下同名，要求写完整 id
            }
            match = key;
         }
      }
      return match;
   }

   public static String normalize(String id) {
      if (id == null) {
         return "";
      }
      String s = id.trim().replace('\\', '/').toLowerCase(Locale.ROOT);
      while (s.startsWith("/")) {
         s = s.substring(1);
      }
      while (s.endsWith("/")) {
         s = s.substring(0, s.length() - 1);
      }
      return s;
   }

   /** 解析结果：选中的格式 + 内容 / 内嵌表 + 是否发生了回落。 */
   public static final class Resolution {
      public final String id;
      public final SubtitleFormat format;
      /** 文件内容原文；format == INLINE 时为 null。 */
      public final String content;
      /** 代码内嵌表；format != INLINE 时为 null。调用方 cast 成 SubtitleTable。 */
      public final Object embeddedTable;
      public final boolean fromFallback;

      Resolution(String id, SubtitleFormat format, String content, Object embeddedTable, boolean fromFallback) {
         this.id = id;
         this.format = format;
         this.content = content;
         this.embeddedTable = embeddedTable;
         this.fromFallback = fromFallback;
      }
   }

   /** 快照条目。 */
   public static final class Entry {
      public final String id;
      public final Set<SubtitleFormat> formats;
      public final SubtitleFormat preferred;
      /** null 表示没有显式偏好，用的是默认格式。 */
      public final PreferenceSource source;

      Entry(String id, Set<SubtitleFormat> formats, SubtitleFormat preferred, PreferenceSource source) {
         this.id = id;
         this.formats = formats;
         this.preferred = preferred;
         this.source = source;
      }
   }
}
