package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.config.SubtitleFormat;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;

import java.util.List;
import java.util.Set;

/**
 * 模块 04：字幕库与内嵌字幕
 *
 * <p>演示：把字幕表内嵌进代码（与文件变体共存）、按 id 播放（自动选首选格式）、
 * 设置默认 / 玩家首选格式、查询已注册字幕。适合不想外挂资源文件、直接把台词写进 jar 的模组。</p>
 */
public final class SubtitleLibraryExample {

   public static void demo() {
      // ---- 1. 代码内嵌一张字幕表（INLINE 变体，不受 reload 清理）----
      SubtitleTable table = SubtitleTable.builder()
         .id("boss_intro")
         .type("my_dialogue")
         .add(0.0, 4.0, "先驱者：你终于来了。")
         .add(4.0, 8.0, "先驱者：这场旅途，由我终结。")
         .build();
      SubtitleAPI.registerEmbeddedSubtitle("boss_intro", table);

      // ---- 2. 直接内嵌一段脚本文本（自动解析为表）----
      String srt = "1\n00:00:00,000 --> 00:00:02,000\n内嵌 SRT 台词\n";
      SubtitleAPI.registerEmbeddedSubtitle("inline_srt", SubtitleFormat.SRT, srt);

      // ---- 3. 按 id 播放（自动按首选格式选一份，缺失则回落）----
      SubtitleAPI.playSubtitle("boss_intro");   // 无返回值版本

      // 覆盖类型并返回实际播放的表（不改表本身，只改这次播放用的样式）
      SubtitleTable played = SubtitleAPI.playSubtitle("boss_intro", "my_system");
      System.out.println("播放类型: " + played.getDefaultType());

      // ---- 4. 默认格式（全局，优先级低于分组 root.json / 资源包 / 玩家偏好）----
      SubtitleAPI.setDefaultSubtitleFormat(SubtitleFormat.SFST);
      System.out.println("当前默认: " + SubtitleAPI.defaultSubtitleFormat());

      // ---- 5. 玩家 / 逐条首选格式（写入 config 目录持久化）----
      SubtitleAPI.setPreferredSubtitleFormat("boss_intro", SubtitleFormat.SRT);
      System.out.println("boss_intro 首选: " + SubtitleAPI.preferredSubtitleFormat("boss_intro"));

      // ---- 6. 查询某条字幕的可用格式 / 全部已注册字幕 ----
      Set<SubtitleFormat> formats = SubtitleAPI.subtitleFormats("boss_intro");
      System.out.println("可用格式: " + formats);
      List<SubtitleLibrary.Entry> all = SubtitleAPI.registeredSubtitles();
      for (SubtitleLibrary.Entry e : all) {
         System.out.println("  " + e.id);
      }

      // ---- 7. 移除内嵌字幕 / 重载库 ----
      SubtitleAPI.removeEmbeddedSubtitle("inline_srt");
      SubtitleAPI.reloadSubtitleLibrary();
   }
}
