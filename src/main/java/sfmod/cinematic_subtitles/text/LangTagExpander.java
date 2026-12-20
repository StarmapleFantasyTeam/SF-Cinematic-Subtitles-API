package sfmod.cinematic_subtitles.text;

import java.util.Locale;
import java.util.function.Function;

/**
 * v0.2.6：{@code {lang:键名}} 本地化标记展开器（纯 Java，零 MC 依赖）。
 *
 * <p>任意来源（.sfst / .srt / .lrc / .json / 命令 / API / credits）的正文里都可以直接写
 * {@code {lang:cinematic_subtitles.demo.greeting}}，渲染前会用<b>原版语言文件</b>
 * （{@code I18n} / {@code Language}）展开成当前语言的文本。</p>
 *
 * <p>展开发生在「换行解码」与「行内着色 / 图片标记解析」<b>之前</b>，所以翻译出来的文本里
 * 依然可以写 {@code {#色值}}、{@code {mc:}}、裸 {@code §}、{@code {img:}}、{@code \n} 等标记，
 * 它们会照常生效；展开后的文字也正常参与打字机动画（标记本身不显示、不占预算）。</p>
 *
 * <p>只扫描一轮，翻译结果不会再次展开 {@code {lang:}}，因此语言文件里不小心写了自引用也不会死循环。
 * 未注入翻译器（或翻译器返回 null）时，标记会退化成键名文本，便于排查配置错误。</p>
 */
public final class LangTagExpander {
   /** 兼容写法：{lang:key} / {lang=key} / {translate:key} / {i18n:key} / {tr:key}。 */
   private static final String[] PREFIXES = new String[]{"lang:", "lang=", "translate:", "translate=", "i18n:", "tr:"};

   private static volatile Function<String, String> defaultTranslator = null;

   private LangTagExpander() {
   }

   /** 由客户端启动流程注入原版语言查询（{@code I18n::get} 或 {@code Language::getOrDefault}）。 */
   public static void setDefaultTranslator(Function<String, String> translator) {
      defaultTranslator = translator;
   }

   public static Function<String, String> defaultTranslator() {
      return defaultTranslator;
   }

   /** 使用默认翻译器展开；未注入时标记退化为键名文本。 */
   public static String expand(String raw) {
      return expand(raw, defaultTranslator);
   }

   /**
    * 用给定的翻译器展开全部 {@code {lang:...}} 标记。
    *
    * @param translator 键 -&gt; 当前语言文本；返回 null 表示查不到（此时保留键名）
    */
   public static String expand(String raw, Function<String, String> translator) {
      if (raw == null || raw.isEmpty() || raw.indexOf('{') < 0) {
         return raw;
      }
      StringBuilder out = new StringBuilder(raw.length());
      int i = 0;
      int len = raw.length();
      while (i < len) {
         char c = raw.charAt(i);
         // 转义花括号：{{ / }} 原样推进，避免把 {{lang:x}} 当标记
         if (c == '{' && i + 1 < len && raw.charAt(i + 1) == '{') {
            out.append("{{");
            i += 2;
            continue;
         }
         if (c == '}' && i + 1 < len && raw.charAt(i + 1) == '}') {
            out.append("}}");
            i += 2;
            continue;
         }
         if (c == '{') {
            int close = raw.indexOf('}', i + 1);
            if (close > i + 1) {
               String key = keyOf(raw.substring(i + 1, close));
               if (key != null) {
                  String translated = translator == null ? null : translator.apply(key);
                  // 只替换一次：翻译结果里的 {lang:} 不再递归展开
                  out.append(translated == null ? key : translated);
                  i = close + 1;
                  continue;
               }
            }
         }
         out.append(c);
         i++;
      }
      return out.toString();
   }

   /** 判断一个 {} 内的 token 是否是 lang 标记，是则抽出键名，否则返回 null。 */
   private static String keyOf(String token) {
      if (token == null) {
         return null;
      }
      String t = token.trim();
      String lower = t.toLowerCase(Locale.ROOT);
      for (String prefix : PREFIXES) {
         if (lower.startsWith(prefix)) {
            String key = t.substring(prefix.length()).trim();
            return key.isEmpty() ? null : key;
         }
      }
      return null;
   }

   /** 原文里是否含有 {lang:...} 标记。 */
   public static boolean hasLangTags(String raw) {
      if (raw == null || raw.indexOf('{') < 0) {
         return false;
      }
      int i = 0;
      while (i < raw.length()) {
         if (raw.charAt(i) == '{' && i + 1 < raw.length() && raw.charAt(i + 1) == '{') {
            i += 2;
            continue;
         }
         int open = raw.indexOf('{', i);
         if (open < 0) {
            break;
         }
         int close = raw.indexOf('}', open + 1);
         if (close < 0) {
            break;
         }
         if (keyOf(raw.substring(open + 1, close)) != null) {
            return true;
         }
         i = close + 1;
      }
      return false;
   }

   /** 显式判断 token 是否为 lang 标记（供其它解析器复用）。 */
   public static boolean isLangToken(String token) {
      return keyOf(token) != null;
   }

   /** 抽出键名；非 lang 标记返回 null。 */
   public static String langKey(String token) {
      return keyOf(token);
   }
}
