package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.world3d.ScriptTransform;

import java.util.List;

/**
 * 模块 11：遮挡擦除 / 标签 / 多段合并
 *
 * <p>演示：给场景元素打 text_mask 遮挡标记（配合模块 10 的擦除字幕）、从台词提取 {tag="..."} 标签、
 * 按标签批量替换字幕行、以及多 style 合并（同 style 重叠删上一条，异 style 并行）。</p>
 */
public final class MaskingAndTagsExample {

   public static void demo() {
      // ---- 1. text_mask 遮挡标记 ----
      // 只有被标记的元素才会遮挡开启擦除的世界字幕（见模块 10 的 Erasure）
      SubtitleAPI.markTextMask("entity:uuid-of-rock");
      SubtitleAPI.markTextMask("element:door_01");
      System.out.println("石头是否遮挡? " + SubtitleAPI.hasTextMask("entity:uuid-of-rock"));
      // 取消标记：SubtitleAPI.unmarkTextMask("entity:uuid-of-rock");

      // ---- 2. 从台词提取 {tag="..."} 标签 ----
      String line = "{tag=\"boss\"}这是黑暗篇章的终点";
      List<String> tags = SubtitleAPI.extractTags(line);
      System.out.println("提取标签: " + tags);   // [boss]

      // ---- 3. 按标签批量替换字幕行 ----
      SubtitleTable table = SubtitleTable.builder()
         .id("act3")
         .type("my_dialogue")
         .add(0.0, 3.0, "{tag=\"boss\"}旧台词")
         .add(3.0, 6.0, "普通台词")
         .build();
      SubtitleTable replacement = SubtitleTable.builder()
         .id("boss_override")
         .type("my_system")
         .add(0.0, 3.0, "新台词：先驱者登场")
         .build();
      ScriptTransform.ReplaceResult replaced = SubtitleAPI.replaceTaggedSubtitles(table, "boss", replacement);
      System.out.println("替换了 " + replaced.replaced + " 行");

      // ---- 4. 多 style 合并 ----
      // 同 style 时间轴重叠 → 下一条整条替换上一条；异 style 并行保留
      ScriptTransform.MergeResult merged = SubtitleAPI.mergeStyles(table);
      System.out.println("同 style 重叠删除数: " + merged.removedBySameStyleOverlap);
      System.out.println("合并后轨道: " + merged.tracks.keySet());

      // ---- 5. 按标签批量替换世界字幕（模块 10）----
      // SubtitleAPI.replaceWorldSurfacesByTag("boss", newSurface);
   }
}
