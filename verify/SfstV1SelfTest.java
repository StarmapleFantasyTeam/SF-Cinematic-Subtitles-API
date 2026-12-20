import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;
import sfmod.cinematic_subtitles.parser.SfstBlocks;

/**
 * v1.0.0 自检：全新 .sfst 对象块格式。
 * 只依赖纯 Java 的 SfstBlocks，验证字段乱序、可选 animation、缺省结束时间、
 * 兼容旧三行块、以及 {#标签}/\n 等参数转义原样保留。
 */
public class SfstV1SelfTest {
   private static int passed = 0;
   private static int failed = 0;

   private static void check(String name, Object actual, Object expected) {
      boolean ok = expected == null ? actual == null : expected.equals(actual);
      if (ok) {
         passed++;
         System.out.println("  [OK]   " + name);
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " (expected=" + expected + ", actual=" + actual + ")");
      }
   }

   public static void main(String[] args) {
      System.out.println("=== 1. 新对象块格式：基础解析 ===");
      String v1 = String.join("\n",
         "# 注释行",
         "{",
         "  style:\"dialogue\"",
         "  timeline:[00:00:01 - 00:00:04]",
         "  text:\"{time}你好{-end}\\n世界\"",
         "  animation:\"neon_intro\"",
         "}",
         "",
         "{",
         "  timeline:[00:00:05.5 - 00:00:09]",
         "  text:\"第二句\"",
         "  style:\"narrator\"",
         "}");
      List<SfstBlocks.Block> blocks = SfstBlocks.parse(v1);
      check("对象块数", blocks.size(), 2);
      check("第1块 style", blocks.get(0).type, "dialogue");
      check("第1块 start", blocks.get(0).startSeconds, 1.0);
      check("第1块 end", blocks.get(0).endSeconds, 4.0);
      check("第1块 animation", blocks.get(0).animation, "neon_intro");
      check("第1块 text 保留 {标签} 与字面 \\n", blocks.get(0).text, "{time}你好{-end}\\n世界");
      check("第2块 style（字段乱序）", blocks.get(1).type, "narrator");
      check("第2块 start 小数", blocks.get(1).startSeconds, 5.5);
      check("第2块 animation 缺省", blocks.get(1).animation, null);

      System.out.println();
      System.out.println("=== 2. 可选字段：无 style / 无 animation / 缺省结束时间 ===");
      String partial = String.join("\n",
         "{", "text:\"只有正文\"", "timeline:[10 -]", "}");
      List<SfstBlocks.Block> p = SfstBlocks.parse(partial);
      check("单块数", p.size(), 1);
      check("无 style → null", p.get(0).type, null);
      check("无 animation → null", p.get(0).animation, null);
      check("纯秒数 start", p.get(0).startSeconds, 10.0);
      check("缺省结束 → -1", p.get(0).endSeconds, -1.0);
      check("text 原样", p.get(0).text, "只有正文");

      System.out.println();
      System.out.println("=== 3. 花括号不误判：{#色值} / {img:} 与对象块边界共存 ===");
      String braces = String.join("\n",
         "{",
         "style:\"lyric_cn\"",
         "timeline:[0 - 3]",
         "text:\"{#5c668e}星海{time}11:45{-end} {img:resource:x:y.png|w=20%}\"",
         "}");
      List<SfstBlocks.Block> b = SfstBlocks.parse(braces);
      check("含行内花括号的块数", b.size(), 1);
      check("行内 {标签}/{img:} 原样保留", b.get(0).text,
         "{#5c668e}星海{time}11:45{-end} {img:resource:x:y.png|w=20%}");

      System.out.println();
      System.out.println("=== 4. 时间轴写法兼容：括号 / 逗号毫秒 / 时分秒 ===");
      String times = String.join("\n",
         "{", "text:\"A\"", "timeline:[01:23.45 - 01:27.00]", "}",
         "{", "text:\"B\"", "timeline:[00:00:04,500 - ?]", "}");
      List<SfstBlocks.Block> t = SfstBlocks.parse(times);
      check("时间块数", t.size(), 2);
      check("MM:SS.xx 开始", t.get(0).startSeconds, 83.45);
      check("MM:SS.xx 结束", t.get(0).endSeconds, 87.0);
      check("逗号毫秒开始", t.get(1).startSeconds, 4.5);
      check("? 缺省结束 → -1", t.get(1).endSeconds, -1.0);

      System.out.println();
      System.out.println("=== 5. 旧三行块仍兼容（回落解析）===");
      String legacy = String.join("\n",
         "dialogue", "00:00:01 - 00:00:03", "旧格式台词",
         "narrator", "00:00:04 - 00:00:06", "第二句旧台词");
      List<SfstBlocks.Block> l = SfstBlocks.parse(legacy);
      check("旧格式块数", l.size(), 2);
      check("旧格式第1块 style", l.get(0).type, "dialogue");
      check("旧格式第1块 text", l.get(0).text, "旧格式台词");
      check("旧格式第2块 text", l.get(1).text, "第二句旧台词");

      System.out.println();
      System.out.println("=== 6. 字段分隔符 > / = （与 : 混用）===");
      String seps = String.join("\n",
         "{",
         "style>\"dialogue\"",
         "timeline>[00:00:01 - 00:00:03]",
         "text>\"大于号分隔\"",
         "animation>\"neon_intro\"",
         "}",
         "{",
         "style=\"narrator\"",
         "timeline=[00:00:04 - 00:00:06]",
         "text=\"等号分隔\"",
         "animation=\"pop_shake\"",
         "}",
         "{",
         "style:\"system\"",
         "timeline:[00:00:07 - 00:00:09]",
         "text:\"三种混用\"",
         "}");
      List<SfstBlocks.Block> s = SfstBlocks.parse(seps);
      check("三种分隔符块数", s.size(), 3);
      check("> 分隔 style", s.get(0).type, "dialogue");
      check("> 分隔 text", s.get(0).text, "大于号分隔");
      check("> 分隔 animation", s.get(0).animation, "neon_intro");
      check("> 分隔 timeline start", s.get(0).startSeconds, 1.0);
      check("= 分隔 style", s.get(1).type, "narrator");
      check("= 分隔 text", s.get(1).text, "等号分隔");
      check("= 分隔 animation", s.get(1).animation, "pop_shake");
      check("= 分隔 timeline end", s.get(1).endSeconds, 6.0);
      check(": 分隔仍正常", s.get(2).type, "system");

      System.out.println();
      System.out.println("=== 6b. 键值分隔符两侧空格可忽略 ===");
      String spaced = String.join("\n",
         "{",
         "  style   :   \"dialogue\"",
         "  timeline  :  [ 00:00:01 - 00:00:03 ]",
         "  text   >   \"空格分隔一\"",
         "  animation  =  \"neon_intro\"",
         "}",
         "{",
         "  style\t=\t\"narrator\"",
         "  timeline\t:\t00:00:04 - 00:00:06",
         "  text\t:\t\"空格分隔二\"",
         "}");
      List<SfstBlocks.Block> sp = SfstBlocks.parse(spaced);
      check("带空格块数", sp.size(), 2);
      check("键:值 两侧空格忽略 → style", sp.get(0).type, "dialogue");
      check("键:值 两侧空格忽略 → text", sp.get(0).text, "空格分隔一");
      check("键>值 两侧空格忽略 → animation", sp.get(0).animation, "neon_intro");
      check("键=值 两侧空格忽略 → timeline start", sp.get(0).startSeconds, 1.0);
      check("tab 分隔 style", sp.get(1).type, "narrator");
      check("tab 分隔 text", sp.get(1).text, "空格分隔二");

      System.out.println();
      System.out.println("=== 7. 值内部含 : / = / > 不被分隔符误切 ===");
      String inner = String.join("\n",
         "{",
         "style:\"dialogue\"",
         "timeline:[00:00:01 - 00:00:03]",
         "text:\"取最先分隔符：a=b>c 与 {img:x|w=20%|fit=cover} 都原样\"",
         "}");
      List<SfstBlocks.Block> inr = SfstBlocks.parse(inner);
      check("值内含符号块数", inr.size(), 1);
      check("值内 = > : 原样保留", inr.get(0).text,
         "取最先分隔符：a=b>c 与 {img:x|w=20%|fit=cover} 都原样");
      check("值内含符号不影响 style", inr.get(0).type, "dialogue");

      System.out.println();
      System.out.println("=== 8. 时间轴分隔符 - / ~ / --> / 半角逗号 ===");
      String tl = String.join("\n",
         "{", "text:\"A\"", "timeline:[00:00:01 - 00:00:03]", "}",
         "{", "text:\"B\"", "timeline:[00:00:04 ~ 00:00:06]", "}",
         "{", "text:\"C\"", "timeline:[00:00:07 --> 00:00:09]", "}",
         "{", "text:\"D\"", "timeline:[00:00:10,00:00:12]", "}");
      List<SfstBlocks.Block> tbl = SfstBlocks.parse(tl);
      check("时间轴分隔符块数", tbl.size(), 4);
      check("- 时间轴 start", tbl.get(0).startSeconds, 1.0);
      check("- 时间轴 end", tbl.get(0).endSeconds, 3.0);
      check("~ 时间轴 start", tbl.get(1).startSeconds, 4.0);
      check("~ 时间轴 end", tbl.get(1).endSeconds, 6.0);
      check("--> 时间轴 start", tbl.get(2).startSeconds, 7.0);
      check("--> 时间轴 end", tbl.get(2).endSeconds, 9.0);
      check(", 时间轴 start", tbl.get(3).startSeconds, 10.0);
      check(", 时间轴 end", tbl.get(3).endSeconds, 12.0);

      System.out.println();
      System.out.println("=== 9. 随包资源 .sfst 全部按新格式解析（无残留旧格式）===");
      if (args.length > 0) {
         Path resDir = Paths.get(args[0]);
         try (Stream<Path> stream = Files.walk(resDir)) {
            List<Path> resFiles = stream.filter(fp -> fp.toString().toLowerCase().endsWith(".sfst")).sorted().toList();
            check("资源 .sfst 文件数", resFiles.size(), 8);
            int totalBlocks = 0;
            boolean allOk = true;
            for (Path rf : resFiles) {
               List<SfstBlocks.Block> resBlocks = SfstBlocks.parse(Files.readString(rf));
               totalBlocks += resBlocks.size();
               if (resBlocks.isEmpty()) {
                  allOk = false;
                  System.out.println("    [异常] 解析为空: " + resDir.relativize(rf));
                  continue;
               }
               for (SfstBlocks.Block rb : resBlocks) {
                  if (rb.text == null || rb.text.isEmpty() || rb.startSeconds < 0.0) {
                     allOk = false;
                     System.out.println("    [异常] 字段非法: " + resDir.relativize(rf));
                  }
               }
            }
            check("全部资源字幕条数", totalBlocks, 37);
            check("全部资源文件解析无误", allOk, true);
         } catch (Exception ex) {
            check("资源目录读取", false, true);
            System.out.println("    " + ex);
         }
      } else {
         System.out.println("  (未提供资源目录参数，跳过)");
      }

      System.out.println();
      System.out.printf("结果：%d 通过，%d 失败%n", passed, failed);
      if (failed > 0) {
         System.exit(1);
      }
   }
}
