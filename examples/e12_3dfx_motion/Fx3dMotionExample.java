package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.world3d.Command3dfxOptions;
import sfmod.cinematic_subtitles.world3d.WorldMotionTrack;
import sfmod.cinematic_subtitles.world3d.WorldSurface;

import java.util.function.DoubleUnaryOperator;

/**
 * 模块 12：3D 特效字幕与运动缓动
 *
 * <p>演示：一步添加世界内投影的 3D 字幕（时间轴坐标 / 旋转 / 厚度 / 特效 / 擦除）、
 * 解析选项串、构建关键帧运动轨道、以及运动模式（缓动曲线）分别应用到坐标与旋转。</p>
 */
public final class Fx3dMotionExample {

   public static void demo() {
      // ---- 1. 一步添加 3D 特效字幕（选项串 key=value）----
      // pos：世界坐标；thickness：立体厚度；fx：字体特效；spin：自转；erase：遮挡擦除
      WorldSurface s1 = SubtitleAPI.add3dfxSubtitle(
         "fx_title",
         "黑暗篇章的终点",
         "pos=100,70,-200 thickness=0.6 extrude=0xFF111111 "
            + "fx=shooting_star spin=Y,30 ease=ease_in_out erase=true",
         null);

      // ---- 2. 相对坐标（以 base 点为基准叠加）----
      WorldSurface s2 = SubtitleAPI.add3dfxSubtitle(
         "fx_relative",
         "也是光明旅途的起点",
         "relative=true pos=0,2,0 face=west thickness=0.4 ease=linear",
         new double[]{100, 70, -200});   // base 基准点

      // ---- 3. 解析选项串自行处理（高级）----
      Command3dfxOptions opts = SubtitleAPI.parse3dfxOptions("start=1 end=6 pos=0,3,0 ease=bounce_out");
      System.out.println("起点: " + opts.start + ", 终点: " + opts.end);
      System.out.println("是否擦除: " + opts.erase);

      // ---- 4. 关键帧运动轨道（紧凑串）----
      // 格式：time@x,y,z,yaw,pitch,roll[^posEase|rotEase];...
      WorldMotionTrack track = SubtitleAPI.parseWorldMotion(
         "0@0,0,0^linear|smooth;2@5,1,-3,90,0,0^bounce_out;4@10,2,0,180,0,0");
      System.out.println("关键帧数: " + track.frames().size());

      // 采样某时刻的运动状态
      WorldMotionTrack.MotionState st = track.sample(2.0);
      System.out.println("t=2 位置: " + st.x + "," + st.y + "," + st.z);

      // ---- 5. 运动模式（缓动曲线）----
      DoubleUnaryOperator ease = SubtitleAPI.motionEase("bounce_out");
      System.out.println("bounce_out(0.5)=" + ease.applyAsDouble(0.5));

      // 给轨道统一套用模式：坐标用 linear，旋转用 elastic_out（null 表示沿用原值）
      WorldMotionTrack eased = SubtitleAPI.applyMotionEase(track, "linear", "elastic_out");

      // 把轨道挂到一条世界字幕
      WorldSurface moving = WorldSurface.builder()
         .id("fx_moving")
         .time(0.0, 5.0)
         .kind(WorldSurface.Kind.TEXT)
         .text("运动的台词")
         .bindWorld(0, 70, 0)
         .motion(eased)
         .spin("Y", 45.0)
         .spinEase("ease_in_out")
         .build();
      SubtitleAPI.addWorldSurface(moving);
   }
}
