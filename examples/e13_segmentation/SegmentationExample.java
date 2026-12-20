package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.text.SegmentationSplit;

import java.util.List;

/**
 * 模块 13：字幕分段呈现（v1.1.2）
 *
 * <p>台词里的 {segmentation:间隔秒} 会被转义为分段符：前段先显示并保持当前 style 不替换，
 * 等待 N 秒（支持小数）后后段逐字追加到同一句末尾，最终呈现拼接后的完整台词。
 * 左侧竖排歌词与中间横排旁白共用同一机制，对所有字幕来源通用。</p>
 */
public final class SegmentationExample {

   public static void demo() {
      String line = "我的世界{segmentation:2.5}探索光明的世界";

      // ---- 1. 检测是否含分段标记 ----
      boolean has = SubtitleAPI.hasSegmentation(line);
      System.out.println("含分段? " + has);   // true

      // ---- 2. 拆成各段（文本 + 相对上一段的间隔秒）----
      List<SegmentationSplit.Segment> segs = SubtitleAPI.splitSegmentation(line);
      for (SegmentationSplit.Segment seg : segs) {
         System.out.println("段: " + seg.text + " / +" + seg.delay + "s");
      }
      // 段: 我的世界 / +0.0s
      // 段: 探索光明的世界 / +2.5s

      // ---- 3. 去掉标记取连续文本（导出 / 纯文本显示）----
      String plain = SubtitleAPI.stripSegmentation(line);
      System.out.println("纯文本: " + plain);   // 我的世界探索光明的世界

      // ---- 4. 门控：计算某时刻应显示的文本 ----
      // typeSeconds <= 0 表示后段到点后整段立即出现；>0 表示逐字追加
      System.out.println("t=0.0 -> " + SubtitleAPI.revealSegmentation(line, 0.0, 0.0));
      // 我的世界
      System.out.println("t=2.4 -> " + SubtitleAPI.revealSegmentation(line, 2.4, 0.0));
      // 我的世界
      System.out.println("t=2.5 -> " + SubtitleAPI.revealSegmentation(line, 2.5, 0.0));
      // 我的世界探索光明的世界
      System.out.println("t=2.7 (逐字) -> " + SubtitleAPI.revealSegmentation(line, 2.7, 1.0));
      // 我的世界探索...（按进度逐字）

      // ---- 5. 实际使用：直接把标记写进台词，渲染层自动处理 ----
      // 竖排歌词多段累积：先出第一段，t=3 追加第二段，t=5 再把尾段接到末尾
      String lyric = "这是黑暗篇章的终点{segmentation:3}也是光明旅途{segmentation:2}的起点";
      SubtitleAPI.triggerFromSrtString("my_lyric", "seg_demo",
         "1\n00:00:00,000 --> 00:00:08,000\n" + lyric + "\n");
   }
}
