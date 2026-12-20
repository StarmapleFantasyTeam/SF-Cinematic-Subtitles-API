import java.util.List;
import java.util.Objects;
import sfmod.cinematic_subtitles.config.ColorTagRegistry;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.parser.SfstBlocks;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.RichText;
import sfmod.cinematic_subtitles.text.TextEscapes;

/**
 * 四项功能的独立自检。只依赖纯 Java 核心类，不需要 Minecraft / Forge。
 * 运行方式：./verify/run.sh
 *
 * <p>覆盖：① 色值换算 ② 行内着色 ③ \n 手动换行 ④ .sfst 格式解析。</p>
 */
public class ColorFeatureSelfTest {
   private static int passed = 0;
   private static int failed = 0;

   public static void main(String[] args) {
      System.out.println("=== 功能一：十六进制 / 十进制色值自动换算 ===");
      color("#FFFFFF", 0xFFFFFFFF);
      color("0xffffff", 0xFFFFFFFF);
      color("16777215", 0xFFFFFFFF);
      color("-1", 0xFFFFFFFF);
      color("#000000", 0xFF000000);
      color("0", 0xFF000000);
      color("#5c668e", 0xFF5C668E);
      color("0x5c668e", 0xFF5C668E);
      color(Integer.toString(Integer.parseInt("5c668e", 16)), 0xFF5C668E);
      color("#F0F", 0xFFFF00FF);
      color("FF5C668E", 0xFF5C668E);
      color("#00662c", 0xFF00662C);
      check("normalizeArgb(0x00FFFFFF)", FontConfig.normalizeArgb(0x00FFFFFF), 0xFFFFFFFF);
      check("normalizeArgb(-1)", FontConfig.normalizeArgb(-1), 0xFFFFFFFF);
      check("normalizeArgb(0)", FontConfig.normalizeArgb(0), 0xFF000000);

      System.out.println();
      System.out.println("=== 功能二：{标签或色值}...{-end} 行内着色 ===");
      ColorTagRegistry.clear();
      ColorTagRegistry.register("time", "#00662c");
      check("全局标签 time", ColorTagRegistry.resolve("time"), 0xFF00662C);

      String sample = "{#5c668e}星辰大海{time}11:45:14{-end}你好世界";
      RichText rich = InlineColorParser.parse(sample, 0xFFFFFFFF);
      check("纯文本", rich.plain(), "星辰大海11:45:14你好世界");
      check("分段数", rich.runs().size(), 3);
      check("第1段文字", rich.runs().get(0).text, "星辰大海");
      check("第1段颜色", rich.runs().get(0).argb, 0xFF5C668E);
      check("第2段文字", rich.runs().get(1).text, "11:45:14");
      check("第2段颜色", rich.runs().get(1).argb, 0xFF00662C);
      check("第3段文字", rich.runs().get(2).text, "你好世界");
      check("第3段颜色(回落基础色)", rich.runs().get(2).argb, 0xFFFFFFFF);

      RichText customBase = InlineColorParser.parse(sample, 0xFFE0D4FF);
      check("{-end} 回落到自定义基础色", customBase.runs().get(2).argb, 0xFFE0D4FF);

      check("stripMarkers", InlineColorParser.stripMarkers(sample), "星辰大海11:45:14你好世界");
      check("转义花括号", InlineColorParser.parse("{{这不是标记}}普通文字", 0xFFFFFFFF).plain(), "{这不是标记}普通文字");
      check("未知标签被吞掉", InlineColorParser.parse("A{unknown}B", 0xFFFFFFFF).plain(), "AB");
      check("未知标签不改变颜色", InlineColorParser.parse("A{unknown}B", 0xFF112233).runs().get(0).argb, 0xFF112233);
      check("十进制色值标记", InlineColorParser.parse("{16777215}白{-end}黑", 0xFF000000).runs().get(0).argb, 0xFFFFFFFF);
      check("十六进制色值标记", InlineColorParser.parse("{0xFFD700}金", 0xFFFFFFFF).runs().get(0).argb, 0xFFFFD700);

      ColorTagRegistry.register("time", "#FF0000");
      RichText local = InlineColorParser.parse("X{time}Y", 0xFFFFFFFF,
         java.util.Map.of("time", 0xFF00662C));
      check("局部标签优先于全局", local.runs().get(1).argb, 0xFF00662C);

      System.out.println();
      System.out.println("=== 与渲染链路相关的边界 ===");
      RichText clipped = rich.limit(6);
      check("打字机截断后纯文本", clipped.plain(), "星辰大海11");
      check("打字机截断保留颜色", clipped.runs().get(0).argb, 0xFF5C668E);
      check("截断后字符数", clipped.charCount(), 6);

      List<RichText> lines = InlineColorParser.parse("{#F00}甲\n乙{-end}\n丙", 0xFFFFFFFF).splitLines();
      check("splitLines 行数", lines.size(), 3);
      check("splitLines 第2行", lines.get(1).plain(), "乙");
      check("splitLines 第2行颜色", lines.get(1).runs().get(0).argb, 0xFFFF0000);
      check("splitLines 第3行回落", lines.get(2).runs().get(0).argb, 0xFFFFFFFF);
      check("colorAt(0)", rich.colorAt(0), 0xFF5C668E);
      check("colorAt(4)", rich.colorAt(4), 0xFF00662C);

      System.out.println();
      System.out.println("=== 功能三：\\n 手动换行解码 ===");
      check("字面 \\n", TextEscapes.decodeNewlines("甲\\n乙"), "甲\n乙");
      check("\\N 大写", TextEscapes.decodeNewlines("甲\\N乙"), "甲\n乙");
      check("\\r 视为换行", TextEscapes.decodeNewlines("甲\\r乙"), "甲\n乙");
      check("真实 CRLF 归一", TextEscapes.decodeNewlines("甲\r\n乙"), "甲\n乙");
      check("真实换行原样保留", TextEscapes.decodeNewlines("甲\n乙"), "甲\n乙");
      check("多个手动换行", TextEscapes.decodeNewlines("A\\nB\\nC"), "A\nB\nC");
      check("\\\\n 转义为字面 \\n", TextEscapes.decodeNewlines("甲\\\\n乙"), "甲\\n乙");
      check("普通反斜杠不受影响", TextEscapes.decodeNewlines("C:\\path"), "C:\\path");
      check("null 返回空串", TextEscapes.decodeNewlines(null), "");
      check("encodeNewlines 导出为 \\N", TextEscapes.encodeNewlines("A\nB", "\\N"), "A\\NB");

      // 解码后进入渲染链路：换行拆行、颜色分段与打字机进度都正确
      RichText nl = InlineColorParser.parse(TextEscapes.decodeNewlines("{#F00}红{-end}\\n蓝"), 0xFFFFFFFF);
      List<RichText> nlLines = nl.splitLines();
      check("换行后行数", nlLines.size(), 2);
      check("换行后第1行文字", nlLines.get(0).plain(), "红");
      check("换行后第1行颜色", nlLines.get(0).runs().get(0).argb, 0xFFFF0000);
      check("换行后第2行文字", nlLines.get(1).plain(), "蓝");
      check("换行后第2行回落基础色", nlLines.get(1).runs().get(0).argb, 0xFFFFFFFF);
      check("换行符计入打字进度(3字符)", nl.charCount(), 3);

      System.out.println();
      System.out.println("=== 功能四：.sfst 自定义格式解析 ===");
      check("parseTime HH:MM:SS", SfstBlocks.parseTime("01:02:03"), 3723.0);
      check("parseTime MM:SS.xx", SfstBlocks.parseTime("02:03.5"), 123.5);
      check("parseTime 逗号毫秒", SfstBlocks.parseTime("00:00:04,500"), 4.5);
      check("parseTime LRC 括号", SfstBlocks.parseTime("[01:23.45]"), 83.45);
      check("parseTime 纯秒数", SfstBlocks.parseTime("12.25"), 12.25);
      check("parseTime 无效返回 -1", SfstBlocks.parseTime("abc"), -1.0);

      String sfst = String.join("\n",
         "# 注释行（不进入台词）",
         "dialogue",
         "00:00:01 - 00:00:04",
         "你好，世界",
         "",
         "lyric_cn",
         "00:00:05.500 - 00:00:09",
         "{#5c668e}星辰大海{time}11:45:14{-end}\\n你好世界",
         "",
         "narrator",
         "10 - 14",
         "第一行",
         "第二行");
      List<SfstBlocks.Block> blocks = SfstBlocks.parse(sfst);
      check("sfst 块数", blocks.size(), 3);
      check("sfst 第1块样式", blocks.get(0).type, "dialogue");
      check("sfst 第1块开始", blocks.get(0).startSeconds, 1.0);
      check("sfst 第1块结束", blocks.get(0).endSeconds, 4.0);
      check("sfst 第1块文本", blocks.get(0).text, "你好，世界");
      check("sfst 第2块样式", blocks.get(1).type, "lyric_cn");
      check("sfst 第2块小数秒开始", blocks.get(1).startSeconds, 5.5);
      check("sfst 第2块保留字面 \\n", blocks.get(1).text,
         "{#5c668e}星辰大海{time}11:45:14{-end}\\n你好世界");
      check("sfst 第3块纯秒数开始", blocks.get(2).startSeconds, 10.0);
      check("sfst 第3块多行内容", blocks.get(2).text, "第一行\n第二行");

      // .sfst 内容里的 \n 经渲染层解码后应与功能三一致
      RichText sfstRich = InlineColorParser.parse(TextEscapes.decodeNewlines(blocks.get(1).text), 0xFFFFFFFF);
      List<RichText> sfstLines = sfstRich.splitLines();
      check("sfst 内容换行后行数", sfstLines.size(), 2);
      check("sfst 内容换行后第2行", sfstLines.get(1).plain(), "你好世界");
      check("sfst 内容换行后回落基础色", sfstLines.get(1).runs().get(0).argb, 0xFFFFFFFF);

      // 条目之间不写空行也能正确切分
      String tight = String.join("\n",
         "system", "01:00 - 01:03", "甲",
         "dialogue", "01:04 - 01:08", "乙");
      List<SfstBlocks.Block> tightBlocks = SfstBlocks.parse(tight);
      check("sfst 紧连块数", tightBlocks.size(), 2);
      check("sfst 紧连第1块文本", tightBlocks.get(0).text, "甲");
      check("sfst 紧连第2块样式", tightBlocks.get(1).type, "dialogue");
      check("sfst 紧连第2块文本", tightBlocks.get(1).text, "乙");

      // 样式行前缀与省略样式行
      String prefixed = String.join("\n", "type: narrator", "00:00:03 - 00:00:06", "文字");
      check("sfst type: 前缀", SfstBlocks.parse(prefixed).get(0).type, "narrator");
      String noType = String.join("\n", "00:00:07 - 00:00:09", "只有内容");
      check("sfst 省略样式行", SfstBlocks.parse(noType).get(0).type, null);

      // 省略结束时间交给 Builder 自动补
      String noEnd = String.join("\n", "dialogue", "00:00:02 - ", "内容");
      check("sfst 缺省结束时间", SfstBlocks.parse(noEnd).get(0).endSeconds, -1.0);

      // 块间注释不会混进台词
      String commented = String.join("\n",
         "dialogue", "00:00:01 - 00:00:02", "甲",
         "# 下一条说明",
         "narrator", "00:00:03 - 00:00:04", "乙");
      check("sfst 块间注释被忽略", SfstBlocks.parse(commented).get(0).text, "甲");

      System.out.println();
      System.out.printf("结果：%d 通过，%d 失败%n", passed, failed);
      if (failed > 0) {
         System.exit(1);
      }
   }

   private static void color(String raw, int expected) {
      int actual = FontConfig.parseColor(raw);
      check(String.format("parseColor(%-12s) -> %s", raw, hex(actual)), actual, expected);
   }

   private static String hex(int argb) {
      return String.format("0x%08X", argb);
   }

   private static void check(String name, Object actual, Object expected) {
      if (Objects.equals(expected, actual)) {
         passed++;
         System.out.println("  [OK]   " + name);
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " : 期望 " + expected + "，实际 " + actual);
      }
   }
}
