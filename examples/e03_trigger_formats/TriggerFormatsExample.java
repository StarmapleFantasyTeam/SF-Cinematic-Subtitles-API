package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * 模块 03：多格式字幕触发
 *
 * <p>演示所有触发字幕的方式：SRT / LRC / JSON / .sfst 字符串、本地化键、文件、
 * 以及用 SubtitleTable.builder() 在代码里直接构建时间轴。触发后字幕开始按时间轴播放。</p>
 */
public final class TriggerFormatsExample {

   private static final String SRT =
      "1\n00:00:00,000 --> 00:00:03,000\n你好，世界\n\n"
      + "2\n00:00:03,000 --> 00:00:06,000\n这是我第一行\n这是我第二行\n";

   private static final String LRC =
      "[00:00.00]第一段歌词\n[00:02.50]第二段歌词\n[00:05.00]第三段歌词\n";

   private static final String SFST =
      "[dialogue]\n0.0-3.0 这是黑暗篇章的终点\n3.0-6.0 也是光明旅途{segmentation:1.5}的起点\n";

   public static void demo() throws Exception {
      // ---- 1. 触发 SRT 字符串 ----
      SubtitleAPI.triggerFromSrtString("my_dialogue", "srt_demo", SRT);

      // ---- 2. 触发 LRC（输入流 / 字符串）----
      SubtitleAPI.triggerFromLrcString("my_lyric", "lrc_demo", LRC);
      SubtitleAPI.triggerFromLrc(
         "my_lyric", "lrc_demo2",
         new ByteArrayInputStream(LRC.getBytes(StandardCharsets.UTF_8)));

      // ---- 3. 触发 .sfst（支持分段 / 样式覆盖 / 世界字段）----
      SubtitleAPI.triggerFromSfstString("my_dialogue", "sfst_demo", SFST);

      // ---- 4. 从本地化键触发（按当前语言逐行取翻译）----
      SubtitleAPI.triggerFromLocalization("my_dialogue", "subtitle.demo.line1", "subtitle.demo.line2");

      // ---- 5. 从 JSON 触发 ----
      String json = "{\"entries\":[{\"t\":0,\"dur\":3,\"text\":\"JSON 台词\"}]}";
      SubtitleAPI.triggerFromJson("my_dialogue", json);

      // ---- 6. 从文件触发（按扩展名自动选解析器：.srt/.lrc/.sfst/.json）----
      // SubtitleAPI.triggerFromFile("my_dialogue", Path.of(".../dialogue.srt"));

      // ---- 7. 用 builder 在代码里直接构建时间轴 ----
      SubtitleTable table = SubtitleTable.builder()
         .id("inline_demo")
         .type("my_dialogue")
         .add(0.0, 2.0, "第一行")
         .add(2.0, 5.0, "第二行{segmentation:1.0}追加的第三行")
         .build();
      SubtitleAPI.trigger("my_dialogue", table);

      // ---- 8. 单行快捷表 ----
      SubtitleTable simple = SubtitleTable.createSimple("一闪而过的提示", 1.5, "my_system");
      SubtitleAPI.trigger("my_system", simple);

      // ---- 9. 查询正在播放的实例 / 时间轴 ----
      List<SubtitleEntry> entries = table.primaryEntries();
      System.out.println("行数: " + entries.size() + ", 总时长: " + table.getDuration());
   }
}
