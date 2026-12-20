package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.FontSource;
import sfmod.cinematic_subtitles.world3d.WorldSurface;

import java.util.List;

/**
 * 模块 10：世界空间字幕 / 贴花（纯客户端）
 *
 * <p>演示：用 WorldSurface.builder() 把文字 / 图片 / GIF 贴到方块面、实体、世界坐标或场景元素上，
 * 支持画幅、裁剪模式、自动填充、擦除（遮挡）、标签、样式、厚度等。无需服务端同步。</p>
 */
public final class WorldSurfaceExample {

   public static void demo() {
      // ---- 1. 贴一段文字到世界坐标（面向玩家的公告牌）----
      WorldSurface billboard = WorldSurface.builder()
         .id("world_notice")
         .time(0.0, 10.0)
         .kind(WorldSurface.Kind.TEXT)
         .text("欢迎来到光明旅途")
         .style("my_dialogue")
         .bindWorld(100.5, 64.0, -200.5)
         .placement(WorldSurface.Placement.BILLBOARD)
         .frame(WorldSurface.fullFrame(WorldSurface.CropMode.FIT))
         .build();
      SubtitleAPI.addWorldSurface(billboard);

      // ---- 2. 贴在方块某个面上（如告示牌正面），带画幅 + 百分比缩放 ----
      WorldSurface onBlock = WorldSurface.builder()
         .id("block_sign")
         .time(0.0, 30.0)
         .kind(WorldSurface.Kind.IMAGE)
         .image("textures/decor/poster.png")
         .bindBlock(10, 70, -5, 2)   // 方块坐标 + 面索引（0..5）
         .placement(WorldSurface.Placement.FACE)
         .frame(WorldSurface.percentFrame(256, 256, WorldSurface.CropMode.CROP, 80.0))
         .rotation(0.0f, 90.0f)
         .build();
      SubtitleAPI.addWorldSurface(onBlock);

      // ---- 3. 跟随实体移动（贴在地物 / NPC 上方）----
      WorldSurface onEntity = WorldSurface.builder()
         .id("npc_label")
         .time(0.0, 60.0)
         .kind(WorldSurface.Kind.TEXT)
         .text("先驱者")
         .bindEntity("uuid-here")
         .placement(WorldSurface.Placement.BILLBOARD)
         .erasure(new WorldSurface.Erasure(true, true, 300, 300))  // 遮挡擦除，擦完即移除
         .tags("boss", "act3")
         .thickness(0.5)          // 立体厚度
         .extrudeColor(0xFF222222)
         .build();
      SubtitleAPI.addWorldSurface(onEntity);

      // ---- 4. GIF 贴花 + 相对坐标 + 自定义字体 ----
      FontConfig font = new FontConfig();
      font.setSource(FontSource.BUILTIN);
      WorldSurface gif = WorldSurface.builder()
         .id("portal_gif")
         .time(0.0, 20.0)
         .kind(WorldSurface.Kind.GIF)
         .gif("textures/decor/portal.gif")
         .bindWorld(0, 70, 0)
         .relative(true)
         .font(font)
         .build();
      SubtitleAPI.addWorldSurface(gif);

      // ---- 5. 查询 / 按标签筛选 ----
      WorldSurface got = SubtitleAPI.worldSurface("npc_label");
      List<WorldSurface> bosses = SubtitleAPI.worldSurfacesByTag("boss");
      System.out.println("全部: " + SubtitleAPI.worldSurfaces().size() + ", boss 标签: " + bosses.size());

      // ---- 6. 移除 / 清空 ----
      SubtitleAPI.removeWorldSurface("world_notice");
      // SubtitleAPI.clearWorldSurfaces();   // 清空全部 + 重置擦除状态
   }
}
