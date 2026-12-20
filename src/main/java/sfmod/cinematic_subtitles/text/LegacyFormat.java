package sfmod.cinematic_subtitles.text;

import java.util.Locale;
import sfmod.cinematic_subtitles.config.FontConfig;

/**
 * Minecraft 原版 {@code §} 格式化代码的查表工具。
 *
 * <p>v0.2.3 新增。供 {@link InlineColorParser} 同时解析两种写法：</p>
 * <ul>
 *   <li>裸写法：{@code §c红字§l粗体§r还原}、{@code §x§F§F§5§5§A§A}（1.16+ 自定义 RGB）；</li>
 *   <li>标签写法：{@code {mc:c}} / {@code {mc:§c}} / {@code {mc:red}} /
 *       {@code {mc:§l}} / {@code {mc:bold}}，与 {@code {#色值}} / {@code {标签}} 共用同一套
 *       「切换 + {@code {-end}} 还原」逻辑。</li>
 * </ul>
 *
 * <p>格式码在解析层被<b>整体消费</b>：不产生可见字符、不计入 {@link RichText#plain()}、
 * 不占用打字机字符预算，也不会被打字动画拆成 {@code §} 与码字符两半单独渲染。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge（也刻意不引用 {@code ChatFormatting}，
 * 这样这部分逻辑可以脱离 MC 独立自检）。</p>
 */
public final class LegacyFormat {
   /** 原版格式码前缀。 */
   public static final char PREFIX = '\u00A7'; // §
   /** {@code colorOf} / {@code colorByName} 未命中时返回。 */
   public static final int NONE = -1;

   // 样式位，与 RichText 中的常量一致
   public static final int OBFUSCATED = 1;   // §k
   public static final int BOLD = 2;         // §l
   public static final int STRIKETHROUGH = 4;// §m
   public static final int UNDERLINE = 8;    // §n
   public static final int ITALIC = 16;      // §o

   /** 0-9 / a-f 对应的 16 种原版预设颜色（已带 0xFF alpha）。 */
   private static final int[] COLORS = {
      0xFF000000, // §0 black
      0xFF0000AA, // §1 dark_blue
      0xFF00AA00, // §2 dark_green
      0xFF00AAAA, // §3 dark_aqua
      0xFFAA0000, // §4 dark_red
      0xFFAA00AA, // §5 dark_purple
      0xFFFFAA00, // §6 gold
      0xFFAAAAAA, // §7 gray
      0xFF555555, // §8 dark_gray
      0xFF5555FF, // §9 blue
      0xFF55FF55, // §a green
      0xFF55FFFF, // §b aqua
      0xFFFF5555, // §c red
      0xFFFF55FF, // §d light_purple
      0xFFFFFF55, // §e yellow
      0xFFFFFFFF  // §f white
   };

   private static final String[] COLOR_NAMES = {
      "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
      "gold", "gray", "dark_gray", "blue", "green", "aqua", "red",
      "light_purple", "yellow", "white"
   };

   private LegacyFormat() {
   }

   /** 取 0-9 / a-f 的原版颜色；不是颜色码返回 {@link #NONE}。大小写不敏感。 */
   public static int colorOf(char code) {
      char c = Character.toLowerCase(code);
      if (c >= '0' && c <= '9') {
         return COLORS[c - '0'];
      }
      if (c >= 'a' && c <= 'f') {
         return COLORS[10 + c - 'a'];
      }
      return NONE;
   }

   /** 取 k/l/m/n/o 的样式位；不是样式码返回 0。 */
   public static int styleBitOf(char code) {
      switch (Character.toLowerCase(code)) {
         case 'k': return OBFUSCATED;
         case 'l': return BOLD;
         case 'm': return STRIKETHROUGH;
         case 'n': return UNDERLINE;
         case 'o': return ITALIC;
         default: return 0;
      }
   }

   /** §r 重置。 */
   public static boolean isReset(char code) {
      return Character.toLowerCase(code) == 'r';
   }

   /** §x 自定义 RGB 起始码。 */
   public static boolean isHexStart(char code) {
      return Character.toLowerCase(code) == 'x';
   }

   /**
    * 尝试从 {@code at} 处解析 {@code §x§R§R§G§G§B§B}。
    *
    * @param s   完整字符串
    * @param at  'x' 所在下标（前一个字符必须已经是 §）
    * @return {@code int[]{消费的总字符数, 0xFFRRGGBB}}；格式不合法返回 null。
    *         消费长度含 'x' 本身与其后的 12 个字符（6 组 §+hex）。
    */
   public static int[] hexSequence(String s, int at) {
      if (at < 0 || at >= s.length() || !isHexStart(s.charAt(at))) {
         return null;
      }
      int need = 1 + 12; // 'x' + 6 * (§ + hex digit)
      if (at + need > s.length()) {
         return null;
      }
      StringBuilder hex = new StringBuilder(6);
      int p = at + 1;
      for (int i = 0; i < 6; i++) {
         if (s.charAt(p) != PREFIX) {
            return null;
         }
         char digit = s.charAt(p + 1);
         if (Character.digit(digit, 16) < 0) {
            return null;
         }
         hex.append(digit);
         p += 2;
      }
      int rgb;
      try {
         rgb = Integer.parseInt(hex.toString(), 16);
      } catch (NumberFormatException e) {
         return null;
      }
      return new int[]{need, 0xFF000000 | rgb};
   }

   /**
    * 解析 {@code {mc:...}} 里的名字 / 色值 / 码字符。
    *
    * @return {@code int[]{颜色或 NONE, 新增样式位, 是否 reset(1/0)}}；未识别返回 null。
    */
   public static int[] mcToken(String raw) {
      if (raw == null) {
         return null;
      }
      String s = raw.trim();
      if (s.isEmpty()) {
         return null;
      }
      // 含 § 时按一串原版格式码解析（可组合颜色与多个样式）
      if (s.indexOf(PREFIX) >= 0 || (s.length() == 2 && s.charAt(0) == '\\')) {
         return parseCodeString(s);
      }
      String lower = s.toLowerCase(Locale.ROOT);

      if (lower.equals("reset") || lower.equals("r") || lower.equals("-end")) {
         return new int[]{NONE, 0, 1};
      }
      // 单字符原版码：c / §c 已在上面处理，这里处理无前缀的 c、l 等
      if (s.length() == 1) {
         int color = colorOf(s.charAt(0));
         if (color != NONE) {
            return new int[]{color, 0, 0};
         }
         int bit = styleBitOf(s.charAt(0));
         if (bit != 0) {
            return new int[]{NONE, bit, 0};
         }
         return null;
      }
      // 颜色名 / 样式名
      for (int i = 0; i < COLOR_NAMES.length; i++) {
         if (lower.equals(COLOR_NAMES[i])) {
            return new int[]{COLORS[i], 0, 0};
         }
      }
      int namedBit = styleBitByName(lower);
      if (namedBit != 0) {
         return new int[]{NONE, namedBit, 0};
      }
      // 直接色值：#RRGGBB / 0xRRGGBB / 十进制
      if (looksLikeColor(s)) {
         int parsed = FontConfig.parseColor(s);
         if (parsed != 0) {
            return new int[]{FontConfig.normalizeArgb(parsed), 0, 0};
         }
      }
      return null;
   }

   /** 解析一串形如 {@code §c§l} 或 {@code c l} 的码序列。 */
   private static int[] parseCodeString(String s) {
      int color = NONE;
      int bits = 0;
      boolean reset = false;
      int i = 0;
      while (i < s.length()) {
         char c = s.charAt(i);
         if (c == PREFIX) {
            if (i + 1 >= s.length()) {
               break;
            }
            char code = s.charAt(i + 1);
            if (isHexStart(code)) {
               int[] seq = hexSequence(s, i + 1);
               if (seq != null) {
                  color = seq[1];
                  i += 1 + seq[0]; // 跳过 § + (x + 12)
                  continue;
               }
            }
            int col = colorOf(code);
            if (col != NONE) {
               color = col;
            } else {
               int bit = styleBitOf(code);
               if (bit != 0) {
                  bits |= bit;
               } else if (isReset(code)) {
                  reset = true;
                  color = NONE;
                  bits = 0;
               }
            }
            i += 2;
         } else if (c == ' ' || c == ',' || c == '|' || c == '+') {
            i++;
         } else {
            // 无前缀的裸码字符（例如 "cl"）
            int col = colorOf(c);
            if (col != NONE) {
               color = col;
            } else {
               int bit = styleBitOf(c);
               if (bit != 0) {
                  bits |= bit;
               }
            }
            i++;
         }
      }
      if (color == NONE && bits == 0 && !reset) {
         return null;
      }
      return new int[]{color, bits, reset ? 1 : 0};
   }

   private static int styleBitByName(String name) {
      switch (name) {
         case "bold": case "b": return BOLD;
         case "italic": case "i": case "oblique": return ITALIC;
         case "underline": case "underlined": case "u": return UNDERLINE;
         case "strikethrough": case "strike": case "s": return STRIKETHROUGH;
         case "obfuscated": case "obfuscate": case "magic": return OBFUSCATED;
         default: return 0;
      }
   }

   private static boolean looksLikeColor(String t) {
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

   /** 去掉一段文本里的所有原版格式码，返回纯文本（未知码按 MC 行为保留为可见字符）。 */
   public static String strip(String raw) {
      if (raw == null || raw.isEmpty()) {
         return "";
      }
      StringBuilder sb = new StringBuilder();
      int i = 0;
      while (i < raw.length()) {
         if (raw.charAt(i) == PREFIX && i + 1 < raw.length()) {
            char code = raw.charAt(i + 1);
            if (isHexStart(code)) {
               int[] seq = hexSequence(raw, i + 1);
               if (seq != null) {
                  i += 1 + seq[0];
                  continue;
               }
            }
            if (colorOf(code) != NONE || styleBitOf(code) != 0 || isReset(code)) {
               i += 2;
               continue;
            }
         }
         sb.append(raw.charAt(i));
         i++;
      }
      return sb.toString();
   }
}
