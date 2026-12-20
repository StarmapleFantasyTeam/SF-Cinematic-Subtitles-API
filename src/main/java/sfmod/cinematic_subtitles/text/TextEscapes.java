package sfmod.cinematic_subtitles.text;

/**
 * 台词文本的换行转义解码。
 *
 * <p>v0.2.2 新增：任意来源的台词里都可以用字面的 {@code \n}（反斜杠 + n）手动换行。
 * 解码在<b>渲染层统一做一次</b>（见 {@code SubtitleRenderer} / {@code CreditsRenderer}），
 * 因此 LRC / SRT / JSON / SFST / 本地化键 / 命令 / API 传参全部自动支持，不需要改各解析器。</p>
 *
 * <p>规则：</p>
 * <ul>
 *   <li>{@code \n} {@code \N} {@code \r} {@code \R} —— 一个反斜杠 + 字母 → 真实换行；</li>
 *   <li>{@code \\n} 等（两个反斜杠 + 字母）→ 原样输出字面的 {@code \n}，用于想显示 "\n" 这两个字符；</li>
 *   <li>{@code \\} → 单个反斜杠；其它反斜杠组合（如 {@code C:\path}）原样保留；</li>
 *   <li>真实存在的 {@code \r\n} / {@code \r} 统一归一为 {@code \n}，真实 {@code \n} 原样保留。</li>
 * </ul>
 *
 * <p>解码后的真实换行由 {@link RichText#splitLines()} 拆成多行绘制，
 * 打字机动画按包含换行符的纯文本计算进度（换行占 1 个字符）。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public final class TextEscapes {
   private TextEscapes() {
   }

   /** 把字面换行转义解码为真实换行。传入 null 返回空串。 */
   public static String decodeNewlines(String raw) {
      if (raw == null || raw.isEmpty()) {
         return "";
      }

      StringBuilder out = new StringBuilder(raw.length());
      int i = 0;
      int len = raw.length();

      while (i < len) {
         char c = raw.charAt(i);

         // 真实 CR / CRLF 统一成 LF
         if (c == '\r') {
            out.append('\n');
            i += i + 1 < len && raw.charAt(i + 1) == '\n' ? 2 : 1;
            continue;
         }

         if (c == '\\' && i + 1 < len) {
            char next = raw.charAt(i + 1);

            // \n \N \r \R -> 换行
            if (next == 'n' || next == 'N' || next == 'r' || next == 'R') {
               out.append('\n');
               i += 2;
               continue;
            }

            // \\n -> 字面 \n ；\\ -> 单个反斜杠
            if (next == '\\') {
               if (i + 2 < len) {
                  char after = raw.charAt(i + 2);
                  if (after == 'n' || after == 'N' || after == 'r' || after == 'R') {
                     out.append('\\').append(after);
                     i += 3;
                     continue;
                  }
               }
               out.append('\\');
               i += 2;
               continue;
            }
         }

         out.append(c);
         i++;
      }

      return out.toString();
   }

   /**
    * 把真实换行还原成指定的字面写法，用于导出（SRT 用 {@code \N}，其它场景可用 {@code \n}）。
    * token 传 null 时默认写成 {@code \n}。
    */
   public static String encodeNewlines(String raw, String token) {
      if (raw == null || raw.isEmpty()) {
         return "";
      }
      String replacement = token == null ? "\\n" : token;
      return raw.replace("\n", replacement);
   }
}
