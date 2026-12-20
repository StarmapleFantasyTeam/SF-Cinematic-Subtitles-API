import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import sfmod.cinematic_subtitles.parser.SfstBlocks;
import sfmod.cinematic_subtitles.parser.SfstParser;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;

/**
 * 集成自检：编译真实的 SfstParser / SubtitleTable / SubtitleEntry，
 * 验证 .sfst 组装成字幕表后的样式覆盖、结束时间自动补齐与 SRT 导出。
 *
 * <p>verify/stubs 下的 3 个替身类只用于替代 Forge/日志依赖，不参与工程编译。</p>
 */
public class IntegrationSelfTest {
   private static int passed = 0;
   private static int failed = 0;

   public static void main(String[] args) throws Exception {
      System.out.println("=== 集成：.sfst -> SubtitleTable -> toSrt ===");

      String sfstA = String.join("\n",
         "dialogue", "00:00:01 - 00:00:04", "你好",
         "", "lyric_cn", "00:00:06 - ", "第二句",
         "", "narrator", "00:00:10 - 00:00:12", "{#F00}红\\n蓝");
      SubtitleTable a = SfstParser.parse("demoA", "normal", "default", sfstA);
      List<SubtitleEntry> ea = a.primaryEntries();

      check("A 表 id", a.getTableId(), "demoA");
      check("A 默认 type", a.getDefaultType(), "normal");
      check("A 轨道数", a.getTracks().size(), 1);
      check("A 条目数", ea.size(), 3);
      check("A 第1条 start", ea.get(0).getStart(), 1.0);
      check("A 第1条 end", ea.get(0).getEnd(), 4.0);
      check("A 第1条样式覆盖", ea.get(0).getTypeOverride(), "dialogue");
      check("A 第1条文本", ea.get(0).getText().raw(), "你好");
      check("A 第2条 start", ea.get(1).getStart(), 6.0);
      check("A 第2条 end 补到下一条开始", ea.get(1).getEnd(), 10.0);
      check("A 第2条样式覆盖", ea.get(1).getTypeOverride(), "lyric_cn");
      check("A 第3条样式覆盖", ea.get(2).getTypeOverride(), "narrator");
      check("A 第3条文本保留字面 \\n", ea.get(2).getText().raw(), "{#F00}红\\n蓝");

      String srt = a.toSrt();
      check("导出 SRT 时间格式", srt.contains("00:00:01,000 --> 00:00:04,000"), true);
      check("导出保留 \\N 手动换行", srt.contains("红\\N蓝"), true);
      check("导出不含颜色标记", srt.contains("{#F00}"), false);
      check("导出 3 个序号", srt.contains("3\n00:00:10,000"), true);

      // 末条无结束时间 -> 自动补 3 秒；language=null 落到 default 轨
      String sfstB = String.join("\n", "system", "5 - ", "只有一句");
      SubtitleTable b = SfstParser.parse("demoB", "system", null, sfstB);
      check("B 默认 type", b.getDefaultType(), "system");
      check("B 条目数", b.primaryEntries().size(), 1);
      check("B 末条 end 自动 +3", b.primaryEntries().get(0).getEnd(), 8.0);
      check("B null 语言落到 default 轨", b.getTracks().containsKey("default"), true);

      // 用真实解析器读取随模组释放的示例字幕，确认示例格式本身有效
      if (args.length > 0) {
         String demo = Files.readString(Path.of(args[0]));
         List<SfstBlocks.Block> db = SfstBlocks.parse(demo);
         check("demo_styles.sfst 块数", db.size(), 6);
         check("demo 第2块样式 lyric_cn", db.get(1).type, "lyric_cn");
         check("demo 第2块开始 5.5s", db.get(1).startSeconds, 5.5);
         check("demo 第3块含字面 \\n", db.get(2).text, "第一行\\n第二行\\n第三行");
         check("demo 第4块多行内容", db.get(3).text, "Never gonna give you up\\nNever gonna let you down");
         check("demo 第5块纯秒数 15s", db.get(4).startSeconds, 15.0);
         check("demo 第6块 LRC 时间 83.45s", db.get(5).startSeconds, 83.45);
      }

      // 验证 {mc:...} / 裸 § / 常驻动画示例字幕能被真实 .sfst 解析器读取
      if (args.length > 1) {
         String mcDemo = Files.readString(Path.of(args[1]));
         List<SfstBlocks.Block> mb = SfstBlocks.parse(mcDemo);
         check("demo_mc_format.sfst 块数", mb.size(), 4);
         check("mc 示例第1块样式", mb.get(0).type, "idle_shake");
         check("mc 示例含裸 §", mb.get(0).text.contains("§c"), true);
         check("mc 示例含 {mc:}", mb.get(0).text.contains("{mc:gold}"), true);
         check("mc 示例含 {-end}", mb.get(0).text.contains("{-end}"), true);
         check("mc 示例含行内色值与换行", mb.get(1).text.contains("{#5c668e}") && mb.get(1).text.contains("\\n"), true);
         check("mc 示例含 §x 自定义 RGB", mb.get(2).text.contains("§x§F§F§5§5§A§A"), true);
         check("mc 示例第3块样式", mb.get(2).type, "idle_blink");
         check("mc 示例含下划线/斜体/混淆字", mb.get(3).text.contains("§n") && mb.get(3).text.contains("§k"), true);
      }

      // v0.2.4：{img:...} 行内图片示例能被真实解析器读取，且导出 SRT 会剥掉图片标记
      if (args.length > 2) {
         String imgDemo = Files.readString(Path.of(args[2]));
         List<SfstBlocks.Block> ib = SfstBlocks.parse(imgDemo);
         check("demo_inline_images.sfst 块数", ib.size(), 7);
         boolean hasFile = false;
         boolean hasResource = false;
         boolean hasGif = false;
         boolean hasPureImage = false;
         for (SfstBlocks.Block blk : ib) {
            hasFile |= blk.text.contains("{img:file:");
            hasResource |= blk.text.contains("{img:resource:");
            hasGif |= blk.text.contains(".gif");
            hasPureImage |= blk.text.trim().startsWith("{img:") && blk.text.trim().endsWith("}");
         }
         check("图片示例含 file: 定位", hasFile, true);
         check("图片示例含 resource: 定位", hasResource, true);
         check("图片示例含 GIF", hasGif, true);
         check("图片示例含纯图片行", hasPureImage, true);
         SubtitleTable imgTable = SfstParser.parse("imgDemo", "dialogue", imgDemo);
         check("图片示例组装出 7 条", imgTable.primaryEntries().size(), 7);
         check("导出 SRT 剥离 {img: 标记", imgTable.toSrt().contains("{img:"), false);
      }

      // v0.2.4：一个 .sfst 文件 = 一段 CG，同一张表 / 同一条时间轴里混用多套字幕样式
      if (args.length > 3) {
         String cg = Files.readString(Path.of(args[3]));
         List<SfstBlocks.Block> cb = SfstBlocks.parse(cg);
         check("demo_cg.sfst 块数", cb.size(), 7);
         Set<String> types = new HashSet<>();
         boolean ascending = true;
         double previous = -1.0;
         for (SfstBlocks.Block blk : cb) {
            if (blk.type != null) {
               types.add(blk.type);
            }
            if (blk.startSeconds < previous) {
               ascending = false;
            }
            previous = blk.startSeconds;
         }
         check("一个 CG 内混用的样式数", types.size(), 4);
         check("CG 内包含竖排歌词样式", types.contains("lyric_cn"), true);
         check("CG 内包含顶部旁白样式", types.contains("narrator"), true);
         check("CG 内包含底部对白样式", types.contains("dialogue"), true);
         check("CG 时间轴按序递增", ascending, true);
         check("CG 含行内图片", cg.contains("{img:"), true);

         // 关键点：所有块落在同一张 SubtitleTable（= 同一个 SubtitleInstance / 同一条时间轴），
         // 样式只是每句的 typeOverride，不会被拆成多个互相打断的实例。
         SubtitleTable cgTable = SfstParser.parse("cgDemo", "dialogue", cg);
         check("CG 全部条目在同一张表", cgTable.primaryEntries().size(), 7);
         check("CG 只有一条语言轨", cgTable.getTracks().size(), 1);
         check("CG 第1句样式 narrator", cgTable.primaryEntries().get(0).getTypeOverride(), "narrator");
         check("CG 第4句样式 lyric_cn", cgTable.primaryEntries().get(3).getTypeOverride(), "lyric_cn");
      }

      System.out.println();
      System.out.printf("集成结果：%d 通过，%d 失败%n", passed, failed);
      if (failed > 0) {
         System.exit(1);
      }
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
