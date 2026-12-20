import sfmod.cinematic_subtitles.fontfx.ExtrudeFx;
import sfmod.cinematic_subtitles.fontfx.FontEffect;
import sfmod.cinematic_subtitles.fontfx.ShootingStarFx;
import sfmod.cinematic_subtitles.parser.SfstParser;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.WorldHint;
import sfmod.cinematic_subtitles.world3d.Command3dfxOptions;
import sfmod.cinematic_subtitles.world3d.MotionEase;
import sfmod.cinematic_subtitles.world3d.WorldMotionTrack;
import sfmod.cinematic_subtitles.world3d.WorldSurface;
import sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry;
import sfmod.cinematic_subtitles.world3d.WorldTextFxAdapter;

import java.util.List;

/**
 * v1.1.1 自检（第 16 段）：3D 字体运动轨道 / 旋转轴 / 厚度 / shooting star 特效适配 /
 * 3dfx_subtitle 命令选项解析 / script world 新字段。全部纯 Java，确定性断言。
 */
public class V111SelfTest {
   static int passed = 0;
   static int failed = 0;

   static void check(String name, Object actual, Object expected) {
      boolean ok = actual == null ? expected == null : actual.equals(expected);
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " 期望=" + expected + " 实际=" + actual);
      }
   }

   static void checkTrue(String name, boolean cond) {
      check(name, cond, true);
   }

   static void checkNear(String name, double actual, double expected, double tol) {
      check(name, Math.abs(actual - expected) <= tol, true);
   }

   public static void main(String[] args) throws Exception {
      // ============ 1. WorldMotionTrack 解析与采样 ============
      System.out.println("=== 1. WorldMotionTrack：时间轴世界坐标 + 三轴旋转 ===");
      WorldMotionTrack track = WorldMotionTrack.parseCompact("0@0,2,-5,0,0,0;2@4,3,-5,90,0,0;4@8,4,-5,180,0,45");
      checkTrue("轨道非空", track != null && !track.isEmpty());
      check("轨道帧数", track.frames().size(), 3);
      WorldMotionTrack.MotionState s0 = track.sample(0.0);
      checkNear("t0 x", s0.x, 0.0, 1e-9);
      checkNear("t0 y", s0.y, 2.0, 1e-9);
      checkNear("t0 yaw", s0.yawDeg, 0.0, 1e-9);
      WorldMotionTrack.MotionState s1 = track.sample(1.0);
      checkNear("t1 x 插值", s1.x, 2.0, 1e-9);
      checkNear("t1 y 插值", s1.y, 2.5, 1e-9);
      checkNear("t1 yaw 插值", s1.yawDeg, 45.0, 1e-9);
      checkNear("t1 roll 沿用", s1.rollDeg, 0.0, 1e-9);
      WorldMotionTrack.MotionState s2 = track.sample(3.0);
      checkNear("t3 x 插值", s2.x, 6.0, 1e-9);
      checkNear("t3 roll 插值", s2.rollDeg, 22.5, 1e-9);
      WorldMotionTrack.MotionState sEnd = track.sample(10.0);
      checkNear("末帧后保持 x", sEnd.x, 8.0, 1e-9);
      checkNear("末帧后保持 roll", sEnd.rollDeg, 45.0, 1e-9);

      // 未定义通道沿用前值 + easing（帧间插值进度由「起始帧」的缓动决定）
      WorldMotionTrack track2 = WorldMotionTrack.parseCompact("0@0,0,0;1@10^in;2@20^out");
      WorldMotionTrack.MotionState a = track2.sample(0.5); // 帧0(LINEAR)→帧1
      checkNear("首段线性半程 x", a.x, 5.0, 1e-9);
      WorldMotionTrack.MotionState b = track2.sample(1.5); // 帧1(EASE_IN)→帧2
      checkNear("ease-in 半程 x", b.x, 10.0 + 10.0 * 0.25, 1e-9);
      checkTrue("空轨道解析为 null", WorldMotionTrack.parseCompact("") == null);
      check("空轨道对象采样原点", new WorldMotionTrack(java.util.List.of()).sample(3).x, 0.0);

      // ============ 2. WorldSurface v1.1.1 新字段 ============
      System.out.println("=== 2. WorldSurface：厚度 / 特效 / 运动轨道 / 旋转轴 / 相对坐标 ===");
      WorldSurface ws = WorldSurface.builder()
         .id("boss3d")
         .time(2.0, 6.0)
         .text("系统台词")
         .bindWorld(10, 64, -8)
         .thickness(0.12)
         .extrudeColor(0xFF1A0508)
         .fx("extrude_boss")
         .motion(track)
         .spin("y", 30.0)
         .relative(true)
         .build();
      checkNear("厚度", ws.getThickness(), 0.12, 1e-9);
      check("侧面色", ws.getExtrudeColor(), 0xFF1A0508);
      check("特效 id", ws.getFxId(), "extrude_boss");
      checkTrue("运动轨道存在", ws.getMotion() != null);
      check("自转轴", ws.getSpinAxis(), "y");
      checkNear("自转速度", ws.getSpinDeg(), 30.0, 1e-9);
      checkTrue("相对坐标", ws.isRelative());
      WorldMotionTrack.MotionState at3 = ws.motionAt(3.0); // t-start = 1.0
      checkNear("motionAt(3) x", at3.x, 2.0, 1e-9);
      WorldSurface plain = WorldSurface.builder().id("p").text("x").build();
      checkNear("默认厚度 0", plain.getThickness(), 0.0, 1e-9);
      check("默认自转轴 none", plain.getSpinAxis(), "none");
      checkTrue("无轨道 motionAt null", plain.motionAt(1.0) == null);

      // ============ 3. Command3dfxOptions 解析 ============
      System.out.println("=== 3. 3dfx_subtitle 选项解析 ===");
      Command3dfxOptions o = Command3dfxOptions.parse(
         "pos=10,64,-8 relative=false face=north thickness=0.08 extrude=#1A0508 "
         + "fx=extrude_boss spin=y,30 start=2 end=6 erase=true remove=true "
         + "erase_enter=200 erase_exit=400 motion=0@0,0,0,0,0,0;2@5,1,-3,90,0,0");
      check("pos x", o.pos[0], 10.0);
      check("pos y", o.pos[1], 64.0);
      check("pos z", o.pos[2], -8.0);
      checkTrue("非相对", !o.relative);
      check("face", o.face, "north");
      checkNear("thickness", o.thickness, 0.08, 1e-9);
      check("extrude 颜色", o.extrudeColor, 0xFF1A0508);
      check("fx", o.fxId, "extrude_boss");
      check("spin 轴", o.spinAxis, "y");
      checkNear("spin 速度", o.spinDegPerSec, 30.0, 1e-9);
      checkNear("start", o.start, 2.0, 1e-9);
      checkNear("end", o.end, 6.0, 1e-9);
      checkTrue("擦除开", o.erase);
      checkTrue("全遮挡删除", o.removeWhenFullyMasked);
      check("擦除入场", o.eraseEnterMs, 200);
      check("擦除退场", o.eraseExitMs, 400);
      checkTrue("motion 解析", o.motion != null && o.motion.frames().size() == 2);

      // has() / unknown
      checkTrue("has thickness", o.has("thickness"));
      checkTrue("无 has nope", !o.has("nope"));

      // 格式：dur / x单独 / rel / relative=true 默认
      Command3dfxOptions o2 = Command3dfxOptions.parse("x=1 y=2 z=3 dur=5 thickness=0.1");
      check("x 单独赋值", o2.pos[0], 1.0);
      check("y 单独赋值", o2.pos[1], 2.0);
      check("z 单独赋值", o2.pos[2], 3.0);
      checkNear("dur 换算 end", o2.end, 5.0, 1e-9);
      Command3dfxOptions o3 = Command3dfxOptions.parse("relative=1 spin=45");
      checkTrue("relative=1 解析", o3.relative);
      check("spin 默认 y 轴", o3.spinAxis, "y");
      checkNear("spin 默认速度", o3.spinDegPerSec, 45.0, 1e-9);

      // face 面编号
      check("face north", Command3dfxOptions.faceIndex("north"), 2);
      check("face east", Command3dfxOptions.faceIndex("east"), 5);
      check("face billboard 默认南", Command3dfxOptions.faceIndex("billboard"), 3);

      // ============ 4. toSurface 相对坐标叠加 + 命令默认 ============
      System.out.println("=== 4. toSurface：相对坐标 / 绝对坐标 ===");
      Command3dfxOptions rel = Command3dfxOptions.parse("pos=1,2,3 relative=true thickness=0.05 fx=shooting_star");
      WorldSurface relSurface = rel.toSurface("cmd_1", "相对字幕", new double[]{100, 60, -20});
      checkNear("相对坐标 x 叠加", relSurface.getBindCoord()[0], 101.0, 1e-9);
      checkNear("相对坐标 y 叠加", relSurface.getBindCoord()[1], 62.0, 1e-9);
      checkNear("相对坐标 z 叠加", relSurface.getBindCoord()[2], -17.0, 1e-9);
      checkTrue("相对标志透传", relSurface.isRelative());
      check("命令 fx", relSurface.getFxId(), "shooting_star");
      Command3dfxOptions abs = Command3dfxOptions.parse("pos=5,5,5 relative=false");
      WorldSurface absSurface = abs.toSurface("cmd_2", "绝对字幕", new double[]{100, 60, -20});
      checkNear("绝对坐标 x", absSurface.getBindCoord()[0], 5.0, 1e-9);

      // ============ 5. WorldTextFxAdapter：shooting star / extrude 厚度适配 ============
      System.out.println("=== 5. 3D 特效适配：厚度 / 划入位移 / 拖尾 / 发光 ===");
      // 纯厚度（无特效）
      WorldSurface thickOnly = WorldSurface.builder().id("t").text("厚").thickness(0.2).build();
      WorldTextFxAdapter.Adapted a1 = WorldTextFxAdapter.adapt(thickOnly, null);
      checkTrue("厚度激活", a1.active);
      checkNear("厚度透传", a1.thickness, 0.2, 1e-9);
      checkNear("无特效位移 0", a1.offsetX, 0.0, 1e-9);

      // shooting_star 划入
      ShootingStarFx star = ShootingStarFx.defaults();
      FontEffect.State starState = star.sample(new FontEffect.Context(0.0, 0.0, 1L, star.customParams(), 4, 0xFFFFFFFF));
      WorldSurface starSurface = WorldSurface.builder().id("s").text("流星").fx("shooting_star").build();
      WorldTextFxAdapter.Adapted sa = WorldTextFxAdapter.adapt(starSurface, starState);
      checkTrue("shooting star 激活", sa.active);
      checkTrue("划入位移非零", sa.offsetX != 0.0 || sa.offsetY != 0.0);
      checkTrue("拖尾段数>0", sa.trailCount > 0);
      checkTrue("发光倍率>0", sa.glow > 0.0f);

      // extrude → 3D 厚度映射（shooting star 01 ex 立体感）
      ExtrudeFx ex = ExtrudeFx.boss();
      FontEffect.State exState = ex.sample(new FontEffect.Context(1.0, 1.0, 1L, ex.customParams(), 4, 0xFFFFFFFF));
      WorldSurface exSurface = WorldSurface.builder().id("e").text("立体").thickness(0.0).build();
      WorldTextFxAdapter.Adapted ea = WorldTextFxAdapter.adapt(exSurface, exState);
      checkTrue("extrude 产生厚度", ea.thickness > 0.0);
      check("extrude 侧面色透传", ea.extrudeColor, exState.extrudeColor);

      // 平面无特效 → 非激活
      WorldSurface flat = WorldSurface.builder().id("f").text("平").build();
      WorldTextFxAdapter.Adapted fa = WorldTextFxAdapter.adapt(flat, null);
      checkTrue("平面无特效非激活", !fa.active);
      checkNear("平面无特效厚度 0", fa.thickness, 0.0, 1e-9);

      // ============ 6. .sfst world 新字段解析 ============
      System.out.println("=== 6. .sfst world 字段：thickness / fx / motion / spin ===");
      String sfst = "{ style:\"system\"\n timeline:[00:00:02 - 00:00:06]\n text:\"BOSS台词\"\n"
         + " world:true\n"
         + " bind:\"world\"\n"
         + " target:\"10,64,-8\"\n"
         + " world_thickness:0.1\n"
         + " world_fx:\"extrude_boss\"\n"
         + " world_motion:\"0@0,0,0,0,0,0;2@5,1,-3,90,0,0\"\n"
         + " world_spin:\"y,20\"\n }\n";
      SubtitleTable table = SfstParser.parse("t3d", "system", "zh", sfst);
      check("脚本条目数", table.getLineCount(), 1);
      WorldHint hint = table.entriesFor("default").get(0).getWorldHint();
      checkTrue("脚本 world 提示存在", hint != null);
      checkTrue("脚本启用 world", hint.enabled);
      checkNear("脚本厚度", hint.thickness, 0.1, 1e-9);
      check("脚本 fx", hint.fxId, "extrude_boss");
      check("脚本 motion 串", hint.motionRaw, "0@0,0,0,0,0,0;2@5,1,-3,90,0,0");
      check("脚本 spin 轴", hint.spinAxis, "y");
      checkNear("脚本 spin 速度", hint.spinDeg, 20.0, 1e-9);

      // WorldHint setter 链式
      WorldHint h2 = new WorldHint(true, null, null, null, null, 1.0, false, false, 0, 0, List.of());
      h2.thickness(0.3).fx("shooting_star").spin("z", 15).coord(new double[]{1, 2, 3});
      checkNear("setter 厚度", h2.thickness, 0.3, 1e-9);
      check("setter fx", h2.fxId, "shooting_star");
      check("setter spin 轴", h2.spinAxis, "z");
      checkNear("setter coord", h2.coord[1], 2.0, 1e-9);

      // ============ 7. 运动模式（缓动库） ============
      System.out.println("=== 7. 运动模式：匀速 / 平滑淡入淡出 / 各类加速 / 坐标与旋转分离 ===");
      // 匀速线性：半程 0.5
      checkNear("linear 半程", MotionEase.LINEAR.apply(0.5), 0.5, 1e-9);
      // ease-in 二次加速：半程 0.25
      checkNear("ease_in 半程", MotionEase.EASE_IN.apply(0.5), 0.25, 1e-9);
      // ease-out 二次减速：半程 0.75
      checkNear("ease_out 半程", MotionEase.EASE_OUT.apply(0.5), 0.75, 1e-9);
      // 平滑淡入淡出（ease_in_out）：半程恰 0.5，两端对称
      checkNear("ease_in_out 半程", MotionEase.EASE_IN_OUT.apply(0.5), 0.5, 1e-9);
      checkNear("ease_in_out 0.25", MotionEase.EASE_IN_OUT.apply(0.25), 0.125, 1e-9);
      checkNear("ease_in_out 0.75", MotionEase.EASE_IN_OUT.apply(0.75), 0.875, 1e-9);
      // 端点对齐（0 -> 0, 1 -> 1）
      checkNear("expo_in 起点", MotionEase.EXPO_IN.apply(0.0), 0.0, 1e-9);
      checkNear("expo_in 终点", MotionEase.EXPO_IN.apply(1.0), 1.0, 1e-9);
      checkNear("bounce_out 终点", MotionEase.BOUNCE_OUT.apply(1.0), 1.0, 1e-9);
      // back_out 半程越过线性值（回弹超调）
      checkTrue("back_out 半程有回弹", MotionEase.BACK_OUT.apply(0.5) > 0.5);
      checkTrue("elastic 有弹性越界", MotionEase.ELASTIC_OUT.apply(0.7) > 1.0);
      checkNear("线性匀速 0.3", MotionEase.LINEAR.apply(0.3), 0.3, 1e-9);
      // 名称解析（含别名 / 中文）
      check("from linear", MotionEase.from("linear", null), MotionEase.LINEAR);
      check("from 匀速", MotionEase.from("匀速", null), MotionEase.LINEAR);
      check("from 平滑", MotionEase.from("平滑", null), MotionEase.EASE_IN_OUT);
      check("from smooth 别名", MotionEase.from("smooth", null), MotionEase.EASE_IN_OUT);
      check("from bounce_in_out", MotionEase.from("bounce_in_out", null), MotionEase.BOUNCE_IN_OUT);
      check("from 未知回退", MotionEase.from("???", MotionEase.STEP), MotionEase.STEP);
      check("ease 别名 out", MotionEase.ease("out"), MotionEase.EASE_OUT);

      // 坐标与旋转分别指定模式：^linear|bounce_out
      System.out.println("=== 7. 运动模式：坐标/旋转分别指定 + 命令 + 脚本 ===");
      WorldMotionTrack sep = WorldMotionTrack.parseCompact("0@0,0,0,0,0,0^linear|bounce_out;1@10,0,0,90,0,0");
      WorldMotionTrack.MotionState sepMid = sep.sample(0.5);
      checkNear("pos 线性半程 x", sepMid.x, 5.0, 1e-9);
      // rot 用 bounce_out(0.5) → 90*值
      checkNear("rot bounce_out 半程 yaw", sepMid.yawDeg, 90.0 * MotionEase.BOUNCE_OUT.apply(0.5), 1e-6);
      checkTrue("pos 与 rot 模式不同", sep.frames().get(0).posEase != sep.frames().get(0).rotEase);
      // ^smooth 单模式共用
      WorldMotionTrack both = WorldMotionTrack.parseCompact("0@0,0,0^ease_in_out;2@10,0,0,180");
      WorldMotionTrack.MotionState bothMid = both.sample(1.0);
      checkNear("单模式坐标 ease_in_out 半程", bothMid.x, 5.0, 1e-9);
      checkNear("单模式旋转 ease_in_out 半程", bothMid.yawDeg, 90.0, 1e-9);
      // 旧 ^in / ^out 兼容（原第1段断言保持成立）
      check("in 模式解析", WorldMotionTrack.Frame.easeOf("in"), WorldMotionTrack.EASE_IN);

      // withEase 覆盖
      WorldMotionTrack overridden = both.withEase("bounce_in", "expo_out");
      check("withEase pos", overridden.frames().get(0).posEase, MotionEase.BOUNCE_IN);
      check("withEase rot", overridden.frames().get(0).rotEase, MotionEase.EXPO_OUT);
      WorldMotionTrack partial = both.withEase(null, "back_out");
      check("withEase null 沿用 pos", partial.frames().get(0).posEase, both.frames().get(0).posEase);
      check("withEase rot 覆盖", partial.frames().get(0).rotEase, MotionEase.BACK_OUT);

      // 命令选项 ease / pos_ease / rot_ease / spin_ease
      Command3dfxOptions ce = Command3dfxOptions.parse(
         "pos=0,0,0 motion=0@0,0,0;1@10,0,0,90 ease=smooth pos_ease=linear rot_ease=bounce_in spin=y,30 spin_ease=ease_out");
      check("命令 ease", ce.ease, "smooth");
      check("命令 pos_ease", ce.posEase, "linear");
      check("命令 rot_ease", ce.rotEase, "bounce_in");
      check("命令 spin_ease", ce.spinEase, "ease_out");
      WorldSurface ceSurface = ce.toSurface("ce", "模式", null);
      check("命令 surface pos 模式", ceSurface.getMotion().frames().get(0).posEase, MotionEase.LINEAR);
      check("命令 surface rot 模式", ceSurface.getMotion().frames().get(0).rotEase, MotionEase.BOUNCE_IN);
      check("命令 surface spinEase", ceSurface.getSpinEase(), "ease_out");
      // 仅 ease 全局：pos/rot 都套用
      Command3dfxOptions cg = Command3dfxOptions.parse("motion=0@0,0,0;1@10,0,0,90 ease=elastic_in_out");
      WorldSurface cgSurface = cg.toSurface("cg", "全局", null);
      check("全局 ease pos", cgSurface.getMotion().frames().get(0).posEase, MotionEase.ELASTIC_IN_OUT);
      check("全局 ease rot", cgSurface.getMotion().frames().get(0).rotEase, MotionEase.ELASTIC_IN_OUT);

      // .sfst 脚本世界字段：world_ease / world_pos_ease / world_rot_ease / world_spin_ease
      String sfst2 = "{ style:\"system\"\n timeline:[00:00:01 - 00:00:03]\n text:\"模式台词\"\n"
         + " world:true\n"
         + " world_ease:\"linear\"\n"
         + " world_pos_ease:\"bounce_in_out\"\n"
         + " world_rot_ease:\"elastic_out\"\n"
         + " world_spin:\"y,20\"\n"
         + " world_spin_ease:\"sine_in_out\"\n }\n";
      SubtitleTable table2 = SfstParser.parse("tMode", "system", "zh", sfst2);
      WorldHint hm = table2.entriesFor("default").get(0).getWorldHint();
      check("脚本 ease", hm.ease, "linear");
      check("脚本 pos_ease", hm.posEase, "bounce_in_out");
      check("脚本 rot_ease", hm.rotEase, "elastic_out");
      check("脚本 spin_ease", hm.spinEase, "sine_in_out");
      // WorldHint setter
      WorldHint h3 = new WorldHint(true, null, null, null, null, 1.0, false, false, 0, 0, List.of());
      h3.ease("smooth").posEase("expo_in").rotEase("cubic_out").spinEase("quad_in_out");
      check("setter ease", h3.ease, "smooth");
      check("setter posEase", h3.posEase, "expo_in");
      check("setter rotEase", h3.rotEase, "cubic_out");
      check("setter spinEase", h3.spinEase, "quad_in_out");

      System.out.println("=== 结果：V111 " + passed + " 通过，" + failed + " 失败 ===");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
