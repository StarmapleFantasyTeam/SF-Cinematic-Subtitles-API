package sfmod.cinematic_subtitles.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import sfmod.cinematic_subtitles.config.ColorTagRegistry;
import sfmod.cinematic_subtitles.config.FontConfig;

/**
 * 行内颜色 / 字体样式 / 图片标记解析器。
 *
 * <p>支持在任意台词脚本（LRC / SRT / JSON / SFST / 本地化文本 / API 传入的字符串）中写：</p>
 *
 * <pre>
 *   {#5c668e}星辰大海{time}11:45:14{-end}你好世界
 *   {mc:c}红字{mc:§l}粗体红字{-end}还原
 *   §c红字§l粗体§r还原                       // 裸原版格式码
 *   前方{img:resource:cinematic_subtitles:textures/badge.gif|w=64}发现目标{-end}
 * </pre>
 *
 * <p>标记种类：</p>
 * <ul>
 *   <li>{@code {#RRGGBB}}、{@code {0xRRGGBB}}、{@code {16777215}} —— 直接切换字色，
 *       十六进制先换算成十进制数值再补足 alpha（见 {@link FontConfig#parseColor}）；</li>
 *   <li>{@code {标签名}} —— 查标签表（样式内 color_tags 优先，其次全局 color_tags.json）；</li>
 *   <li>{@code {mc:原版预设颜色值/§字体}} —— 兼容原版 16 色与字体样式，写法见
 *       {@link LegacyFormat}；<b>处理逻辑与普通标签完全一致</b>；</li>
 *   <li>裸 {@code §} —— {@code §0}-{@code §f} / {@code §k}-{@code §o} / {@code §r} /
 *       {@code §x§R§R§G§G§B§B}，与 {@code {mc:...}} 解析到同一套颜色与样式；</li>
 *   <li>{@code {img:file:...}} / {@code {img:resource:...}} —— v0.2.4 新增，
 *       见 {@link InlineImageParser}；<b>零宽</b>，只挂一个 {@link ImageAnchor}，
 *       不产生可见字符、不占打字机预算，渲染层在锚点位置插入图片并顶开后续文字；</li>
 *   <li>{@code {-end}} —— 还原为整句基础颜色并清除字体样式（兼容 {@code {reset}} 等别名）；</li>
 *   <li>{@code {{} 与 {@code }}} —— 转义出字面花括号；</li>
 *   <li>未知标签 / 非法 § 码 / 无效 img —— 标记吞掉或按 MC 行为保留可见字符，颜色不变。</li>
 * </ul>
 *
 * <p><b>格式码零宽</b>：{@code {mc:...}}、{@code §...}、{@code {img:...}} 在解析阶段被整体
 * 消费，不产生可见字符、不出现在 {@link RichText#plain()}、不计入打字机字符预算。因此
 * 打字动画不会把 {@code §c} 拆成 {@code §} 与 {@code c} 两半分别渲染，也不会把图片标记
 * 当成一个字显示；解析结果只是给整段文字附带颜色、字体样式与图片锚点。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public final class InlineColorParser {
   private static final Set<String> END_TOKENS = Set.of(
      "-end", "-", "end", "reset", "-reset", "/", "/end", "default", "base"
   );

   private InlineColorParser() {
   }

   public static RichText parse(String raw, int baseArgb) {
      return parse(raw, baseArgb, null);
   }

   /**
    * @param raw        含标记的原文
    * @param baseArgb   整句基础颜色（{-end} 会还原到它）
    * @param localTags  当前字幕样式的局部标签表，优先级高于全局表；可为 null
    */
   public static RichText parse(String raw, int baseArgb, Map<String, Integer> localTags) {
      int base = FontConfig.normalizeArgb(baseArgb);
      if (raw == null || raw.isEmpty()) {
         return RichText.empty();
      }
      List<RichText.Run> runs = new ArrayList<>();
      List<ImageAnchor> anchors = new ArrayList<>();
      StringBuilder buf = new StringBuilder();
      // 已 flush 成 run 的可见字符数（code point 计），用于计算图片锚点的全局坐标
      int[] produced = {0};

      // {} 标签层设定的颜色 / 样式；{-end} 会还原到 base
      int tagColor = base;
      int tagFlags = 0;
      // 裸 § 设定的颜色 / 样式；§r 只清除这一层，回到 {} 标签层
      int sectionColor = 0; // 0 表示未设定（所有合法 ARGB 都带 0xFF alpha，必非 0）
      int sectionFlags = 0;

      int i = 0;
      int len = raw.length();

      while (i < len) {
         char c = raw.charAt(i);

         // 转义：{{ -> {，}} -> }
         if (c == '{' && i + 1 < len && raw.charAt(i + 1) == '{') {
            buf.append('{');
            i += 2;
            continue;
         }
         if (c == '}' && i + 1 < len && raw.charAt(i + 1) == '}') {
            buf.append('}');
            i += 2;
            continue;
         }

         // 裸 § 原版格式码：整体消费，零宽
         if (c == LegacyFormat.PREFIX && i + 1 < len) {
            char code = raw.charAt(i + 1);
            int consumed = 0;
            if (LegacyFormat.isHexStart(code)) {
               int[] seq = LegacyFormat.hexSequence(raw, i + 1);
               if (seq != null) {
                  flush(runs, buf, produced, effectiveColor(tagColor, sectionColor), effectiveFlags(tagFlags, sectionFlags));
                  sectionColor = seq[1];
                  consumed = 1 + seq[0];
               }
            } else {
               int col = LegacyFormat.colorOf(code);
               int bit = LegacyFormat.styleBitOf(code);
               if (col != LegacyFormat.NONE || bit != 0 || LegacyFormat.isReset(code)) {
                  flush(runs, buf, produced, effectiveColor(tagColor, sectionColor), effectiveFlags(tagFlags, sectionFlags));
                  if (col != LegacyFormat.NONE) {
                     sectionColor = col;      // 颜色码不清除已有字体样式（1.13+ 行为）
                  } else if (bit != 0) {
                     sectionFlags |= bit;
                  } else {
                     sectionColor = 0;
                     sectionFlags = 0;
                  }
                  consumed = 2;
               }
            }
            if (consumed > 0) {
               i += consumed;
               continue;
            }
            // 非法 § 码：按 MC 行为保留 § 为可见字符，其后的码字符下一轮按普通字符处理
         }

         if (c == '{') {
            int close = raw.indexOf('}', i + 1);
            if (close > i + 1) {
               String token = raw.substring(i + 1, close).trim();
               flush(runs, buf, produced, effectiveColor(tagColor, sectionColor), effectiveFlags(tagFlags, sectionFlags));

               if (isEndToken(token)) {
                  tagColor = base;
                  tagFlags = 0;
                  sectionColor = 0;
                  sectionFlags = 0;
               } else if (InlineImageParser.isImageToken(token)) {
                  // v0.2.4：零宽图片锚点。flush 已把 buf 清空并计入 produced，
                  // 因此锚点坐标就是「标记出现前的纯文本长度」。
                  InlineImageParser.Parsed img = InlineImageParser.parse(token.substring(4));
                  if (img != null) {
                     int at = produced[0] + buf.codePointCount(0, buf.length());
                     anchors.add(new ImageAnchor(at, img.image, img.gap));
                  }
               } else if (token.regionMatches(true, 0, "mc:", 0, 3)) {
                  int[] mc = LegacyFormat.mcToken(token.substring(3));
                  if (mc != null) {
                     if (mc[2] != 0) {
                        tagColor = base;
                        tagFlags = 0;
                        sectionColor = 0;
                        sectionFlags = 0;
                     } else {
                        if (mc[0] != LegacyFormat.NONE) {
                           tagColor = mc[0];
                           // 新标签重置裸 § 层，避免两种语法互相污染
                           sectionColor = 0;
                           sectionFlags = 0;
                        }
                        tagFlags |= mc[1];
                     }
                  }
                  // 未识别的 mc 标记：与普通未知标签一样静默吞掉
               } else {
                  Integer resolved = resolveToken(token, localTags);
                  if (resolved != null) {
                     tagColor = resolved;
                     sectionColor = 0;
                     sectionFlags = 0;
                  }
               }
               i = close + 1;
               continue;
            }
         }

         buf.append(c);
         i++;
      }

      flush(runs, buf, produced, effectiveColor(tagColor, sectionColor), effectiveFlags(tagFlags, sectionFlags));
      return RichText.of(runs, anchors);
   }

   private static int effectiveColor(int tagColor, int sectionColor) {
      return sectionColor == 0 ? tagColor : sectionColor;
   }

   private static int effectiveFlags(int tagFlags, int sectionFlags) {
      return tagFlags | sectionFlags;
   }

   private static void flush(List<RichText.Run> runs, StringBuilder buf, int[] produced, int argb, int flags) {
      if (buf.length() > 0) {
         runs.add(new RichText.Run(buf.toString(), argb, flags));
         produced[0] += buf.codePointCount(0, buf.length());
         buf.setLength(0);
      }
   }

   private static boolean isEndToken(String token) {
      return END_TOKENS.contains(token.toLowerCase(Locale.ROOT));
   }

   private static Integer resolveToken(String token, Map<String, Integer> localTags) {
      // 1) 明确的色值写法优先：#... / 0x... / 十进制整数（含负数）
      if (looksLikeColor(token)) {
         return FontConfig.normalizeArgb(FontConfig.parseColor(token));
      }
      // 2) 样式局部标签
      if (localTags != null && !localTags.isEmpty()) {
         Integer local = localTags.get(ColorTagRegistry.normalize(token));
         if (local != null) {
            return FontConfig.normalizeArgb(local);
         }
      }
      // 3) 全局标签
      Integer global = ColorTagRegistry.resolve(token);
      if (global != null) {
         return FontConfig.normalizeArgb(global);
      }
      // 4) 纯 hex 且长度为 3/6/8 的未知标签，兜底按色值处理（例如 {5c668e}）
      if (isHexDigits(token) && (token.length() == 3 || token.length() == 6 || token.length() == 8)) {
         return FontConfig.normalizeArgb(FontConfig.parseColor(token));
      }
      return null;
   }

   private static boolean looksLikeColor(String t) {
      if (t.isEmpty()) {
         return false;
      }
      if (t.startsWith("#") || t.startsWith("0x") || t.startsWith("0X")) {
         return true;
      }
      int start = t.startsWith("-") || t.startsWith("+") ? 1 : 0;
      if (start >= t.length()) {
         return false;
      }
      for (int i = start; i < t.length(); i++) {
         char c = t.charAt(i);
         if (c < '0' || c > '9') {
            return false;
         }
      }
      return true;
   }

   private static boolean isHexDigits(String t) {
      if (t.isEmpty()) {
         return false;
      }
      for (int i = 0; i < t.length(); i++) {
         if (Character.digit(t.charAt(i), 16) < 0) {
            return false;
         }
      }
      return true;
   }

   /** 判断原文里是否含有可能被解析的标记（含裸 §）。 */
   public static boolean containsMarkers(String raw) {
      if (raw == null) {
         return false;
      }
      if (raw.indexOf(LegacyFormat.PREFIX) >= 0) {
         return true;
      }
      int open = raw.indexOf('{');
      return open >= 0 && raw.indexOf('}', open + 1) > open + 1;
   }

   /** 去掉所有标记（含 {img:...}、{mc:...} 与裸 §），返回纯文本（用于导出 SRT、搜索等）。 */
   public static String stripMarkers(String raw) {
      return parse(raw, 0xFFFFFFFF).plain();
   }
}
