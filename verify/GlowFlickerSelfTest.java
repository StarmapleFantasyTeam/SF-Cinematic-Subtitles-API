import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import sfmod.cinematic_subtitles.animation.AnimationEnvelope;
import sfmod.cinematic_subtitles.animation.AnimationPhase;
import sfmod.cinematic_subtitles.animation.AnimationRegistry;
import sfmod.cinematic_subtitles.animation.RenderParams;
import sfmod.cinematic_subtitles.animation.SubtitleAnimation;
import sfmod.cinematic_subtitles.config.AnimationConfig;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.GlowConfig;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.render.GlowLayers;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;

/**
 * v0.2.7 自检：描边渐变发光（GlowLayers）、隐藏 old_glow 开关、动画窗口连续性包络
 * （AnimationEnvelope）、compose 逐帧「无闪烁尖峰」，并与旧版逻辑内联对照证明修复有效。
 *
 * 纯 Java + 最小 stub（Gson / slf4j / FMLPaths / LOGGER），可脱离 Minecraft 运行。
 */
public class GlowFlickerSelfTest {
   private static int passed = 0;
   private static int failed = 0;

   /**
    * 注册一个「末端不收敛、但不阶跃」的测试动画：整个入场窗口 alpha 恒为 0.3。
    * 它没有 neon_flicker 那种固有明暗阶跃，因此「逐帧最大跳变」能干净地只反映
    * 窗口关闭点的不连续（旧版 0.3→1.0），便于精确证明收敛修复。
    */
   static {
      AnimationRegistry.register("dim_hold", DimHold::new);
   }

   static final class DimHold implements SubtitleAnimation {
      private final int duration;

      DimHold(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "dim_hold";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         out.alpha = out.alpha * 0.3F;
         return out;
      }
   }

   private static void check(String name, Object actual, Object expected) {
      boolean ok = actual == null ? expected == null : actual.equals(expected);
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " -> 实际=" + actual + " 期望=" + expected);
      }
   }

   private static void check(String name, boolean condition) {
      check(name, condition, true);
   }

   private static void checkNear(String name, double actual, double expected, double eps) {
      check(name + " (≈" + expected + ")", Math.abs(actual - expected) < eps, true);
   }

   public static void main(String[] args) {
      glowLayers();
      oldGlowConfig();
      envelope();
      composeContinuity();
      System.out.println();
      System.out.println("结果: " + passed + " 通过 / " + failed + " 失败");
      if (failed > 0) {
         System.exit(1);
      }
   }

   // ==================== A. 描边渐变发光层 ====================
   private static void glowLayers() {
      // 空 / 边界输入
      check("radius<=0 空", GlowLayers.plan(0, 1.0F, 1.0F).isEmpty(), true);
      check("负 radius 空", GlowLayers.plan(-3, 1.0F, 1.0F).isEmpty(), true);
      check("baseAlpha<=0 空", GlowLayers.plan(6, 0.0F, 1.0F).isEmpty(), true);
      check("multiplier<=0 空", GlowLayers.plan(6, 1.0F, 0.0F).isEmpty(), true);

      List<GlowLayers.Ring> rings = GlowLayers.plan(6, 1.0F, 1.0F);
      check("plan(6) 非空", !rings.isEmpty(), true);
      check("默认层数 = autoLayers(6)", rings.size(), GlowLayers.autoLayers(6));

      // 半径严格单调递增
      boolean radiusMono = true;
      for (int i = 1; i < rings.size(); i++) {
         if (!(rings.get(i).radius > rings.get(i - 1).radius)) {
            radiusMono = false;
         }
      }
      check("半径严格递增", radiusMono, true);
      checkNear("最外环半径 = radius", rings.get(rings.size() - 1).radius, 6.0, 1e-4);

      // alpha 严格单调递减（内亮外淡 = 渐变，而非等亮重影）
      boolean alphaMono = true;
      boolean alphaInRange = true;
      boolean notFlat = false;
      for (int i = 0; i < rings.size(); i++) {
         float a = rings.get(i).alpha;
         if (a < 0.0F || a > 1.0F) {
            alphaInRange = false;
         }
         if (i > 0) {
            if (!(a < rings.get(i - 1).alpha)) {
               alphaMono = false;
            }
            if (Math.abs(a - rings.get(i - 1).alpha) > 1e-6) {
               notFlat = true;
            }
         }
      }
      check("alpha 全在 [0,1]", alphaInRange, true);
      check("alpha 严格递减", alphaMono, true);
      check("各层 alpha 不全相等（确实是渐变）", notFlat, true);

      // 每层采样：数量、dx/dy 长度一致、点落在半径 r 的圆上
      boolean samplesOk = true;
      boolean onCircle = true;
      boolean minSamples = true;
      for (GlowLayers.Ring r : rings) {
         if (r.dx.length != r.dy.length || r.dx.length != r.samples()) {
            samplesOk = false;
         }
         if (r.samples() < 2) {
            minSamples = false;
         }
         for (int s = 0; s < r.samples(); s++) {
            double dist = Math.sqrt((double)r.dx[s] * r.dx[s] + (double)r.dy[s] * r.dy[s]);
            if (Math.abs(dist - r.radius) > 1e-2) {
               onCircle = false;
            }
         }
      }
      check("dx/dy 长度一致", samplesOk, true);
      check("每层采样点 >= 2", minSamples, true);
      check("采样点落在半径 r 圆上", onCircle, true);
      check("totalSamples 计算一致", GlowLayers.totalSamples(rings), countSamples(rings));

      // 采样预算：大半径也不失控
      List<GlowLayers.Ring> big = GlowLayers.plan(24, 1.0F, 1.0F);
      check("大半径总采样受预算约束", GlowLayers.totalSamples(big) <= GlowLayers.SAMPLE_BUDGET + 8, true);

      // multiplier 提亮：intensity>1 时各层 alpha 增大（未 clamp 的前提）
      List<GlowLayers.Ring> dim = GlowLayers.plan(4, 0.5F, 0.5F);
      List<GlowLayers.Ring> bright = GlowLayers.plan(4, 0.5F, 1.2F);
      check("倍率提亮内层", bright.get(0).alpha > dim.get(0).alpha, true);

      // 指定层数与 clamp
      check("指定 layers=3", GlowLayers.plan(8, 1.0F, 1.0F, 3).size(), 3);
      check("layers>8 被 clamp", GlowLayers.plan(8, 1.0F, 1.0F, 99).size() <= 8, true);
      check("layers<=0 走自动", GlowLayers.plan(8, 1.0F, 1.0F, 0).size(), GlowLayers.autoLayers(8));

      // autoLayers 分档
      check("autoLayers(1)=2", GlowLayers.autoLayers(1), 2);
      check("autoLayers(3)=3", GlowLayers.autoLayers(3), 3);
      check("autoLayers(6)=4", GlowLayers.autoLayers(6), 4);
      check("autoLayers(9)=5", GlowLayers.autoLayers(9), 5);
      check("autoLayers(20)=6", GlowLayers.autoLayers(20), 6);
   }

   private static int countSamples(List<GlowLayers.Ring> rings) {
      int n = 0;
      for (GlowLayers.Ring r : rings) {
         n += r.samples();
      }
      return n;
   }

   // ==================== B. 隐藏 old_glow 开关 ====================
   private static void oldGlowConfig() {
      FontConfig f = new FontConfig();
      check("FontConfig.oldGlow 默认 false", f.isOldGlow(), false);
      f.setOldGlow(true);
      check("FontConfig oldGlow 读写", f.isOldGlow(), true);
      check("FontConfig.copy 保留 oldGlow", f.copy().isOldGlow(), true);

      GlowConfig g = new GlowConfig();
      check("GlowConfig.oldGlow 默认 false", g.isOldGlow(), false);
      g.setOldGlow(true);
      check("GlowConfig oldGlow 读写", g.isOldGlow(), true);

      // oldGlowFlag 三种等价写法
      check("old_glow:true", StyleConfigLoader.oldGlowFlag(obj("{\"old_glow\":true}")), true);
      check("old_glow:false", StyleConfigLoader.oldGlowFlag(obj("{\"old_glow\":false}")), false);
      check("glow_mode:old", StyleConfigLoader.oldGlowFlag(obj("{\"glow_mode\":\"old\"}")), true);
      check("glow_mode:LEGACY 大写兼容", StyleConfigLoader.oldGlowFlag(obj("{\"glow_mode\":\"LEGACY\"}")), true);
      check("glow_mode:classic", StyleConfigLoader.oldGlowFlag(obj("{\"glow_mode\":\"classic\"}")), true);
      check("glow_mode:gradient 不启用", StyleConfigLoader.oldGlowFlag(obj("{\"glow_mode\":\"gradient\"}")), false);
      check("空对象不启用", StyleConfigLoader.oldGlowFlag(obj("{}")), false);
      check("null 不启用", StyleConfigLoader.oldGlowFlag(null), false);

      // parseStyle 读取 font.old_glow / font.glow_mode
      SubtitleStyleConfig s1 = StyleConfigLoader.parseStyle(obj("{\"font\":{\"glow\":true,\"old_glow\":true}}"), "t");
      check("parseStyle font.old_glow", s1.getFont().isOldGlow(), true);
      SubtitleStyleConfig s2 = StyleConfigLoader.parseStyle(obj("{\"font\":{\"glow\":true,\"glow_mode\":\"old\"}}"), "t");
      check("parseStyle font.glow_mode:old", s2.getFont().isOldGlow(), true);
      SubtitleStyleConfig s3 = StyleConfigLoader.parseStyle(obj("{\"font\":{\"glow\":true}}"), "t");
      check("parseStyle 默认渐变（不启用旧版）", s3.getFont().isOldGlow(), false);

      // parseGlowEffect 读取 old_glow
      GlowConfig ge1 = StyleConfigLoader.parseGlowEffect(obj("{\"radius\":6,\"old_glow\":true}"));
      check("parseGlowEffect old_glow", ge1.isOldGlow(), true);
      GlowConfig ge2 = StyleConfigLoader.parseGlowEffect(obj("{\"radius\":6,\"glow_mode\":\"old\"}"));
      check("parseGlowEffect glow_mode:old", ge2.isOldGlow(), true);
      GlowConfig ge3 = StyleConfigLoader.parseGlowEffect(obj("{\"radius\":6}"));
      check("parseGlowEffect 默认渐变", ge3.isOldGlow(), false);
   }

   private static JsonObject obj(String json) {
      return JsonParser.parseString(json).getAsJsonObject();
   }

   // ==================== C. AnimationEnvelope 连续性 ====================
   private static void envelope() {
      // entryProgress
      checkNear("entryProgress(t=start)=0", AnimationEnvelope.entryProgress(2.0, 2.0, 0.8), 0.0, 1e-6);
      checkNear("entryProgress(中点)=0.5", AnimationEnvelope.entryProgress(2.4, 2.0, 0.8), 0.5, 1e-6);
      checkNear("entryProgress(窗口末)=1", AnimationEnvelope.entryProgress(2.8, 2.0, 0.8), 1.0, 1e-6);
      checkNear("entryProgress(窗口外)=1", AnimationEnvelope.entryProgress(5.0, 2.0, 0.8), 1.0, 1e-6);
      checkNear("entryProgress(seconds<=0)=1", AnimationEnvelope.entryProgress(2.1, 2.0, 0.0), 1.0, 1e-6);

      // entryConvergence 单调不减、端点
      checkNear("收敛权重: 进度 0.5 → 0", AnimationEnvelope.entryConvergence(0.5F), 0.0, 1e-6);
      checkNear("收敛权重: 进度 1 → 1", AnimationEnvelope.entryConvergence(1.0F), 1.0, 1e-6);
      float prev = -1.0F;
      boolean convMono = true;
      for (int i = 0; i <= 100; i++) {
         float w = AnimationEnvelope.entryConvergence(i / 100.0F);
         if (w + 1e-6 < prev) {
            convMono = false;
         }
         prev = w;
      }
      check("收敛权重全程单调不减", convMono, true);

      // smoothstep 端点 / 中点
      checkNear("smoothstep(0)=0", AnimationEnvelope.smoothstep(0.0F), 0.0, 1e-6);
      checkNear("smoothstep(1)=1", AnimationEnvelope.smoothstep(1.0F), 1.0, 1e-6);
      checkNear("smoothstep(0.5)=0.5", AnimationEnvelope.smoothstep(0.5F), 0.5, 1e-6);
      checkNear("smoothstep 越界 clamp", AnimationEnvelope.smoothstep(2.0F), 1.0, 1e-6);

      // converge：w=0 不变，w=1 完全中性，离散通道不动
      RenderParams p0 = new RenderParams();
      p0.alpha = 0.2F;
      p0.offsetX = 9.0F;
      p0.scale = 0.5F;
      AnimationEnvelope.converge(p0, 0.0F);
      checkNear("converge(w=0) alpha 不变", p0.alpha, 0.2, 1e-6);

      RenderParams p1 = new RenderParams();
      p1.alpha = 0.2F;
      p1.offsetX = 9.0F;
      p1.offsetY = -7.0F;
      p1.scale = 0.5F;
      p1.rotationDeg = 30.0F;
      p1.dissolve = 0.4F;
      p1.glowMultiplier = 2.0F;
      p1.visibleChars = 3;
      p1.colorOverride = 0xFF112233;
      AnimationEnvelope.converge(p1, 1.0F);
      checkNear("converge(w=1) alpha→1", p1.alpha, 1.0, 1e-6);
      checkNear("converge(w=1) offsetX→0", p1.offsetX, 0.0, 1e-6);
      checkNear("converge(w=1) offsetY→0", p1.offsetY, 0.0, 1e-6);
      checkNear("converge(w=1) scale→1", p1.scale, 1.0, 1e-6);
      checkNear("converge(w=1) rotation→0", p1.rotationDeg, 0.0, 1e-6);
      checkNear("converge(w=1) dissolve→0", p1.dissolve, 0.0, 1e-6);
      checkNear("converge(w=1) glowMult→1", p1.glowMultiplier, 1.0, 1e-6);
      check("converge 不动 visibleChars", p1.visibleChars, 3);
      check("converge 不动 colorOverride", p1.colorOverride, 0xFF112233);

      // exitStart / exitProgress
      checkNear("exitStart 正常 = end", AnimationEnvelope.exitStart(3.0, 3.5, 0.5), 3.0, 1e-6);
      checkNear("exitStart 被截断提前", AnimationEnvelope.exitStart(3.0, 3.2, 0.5), 3.0, 1e-6);
      checkNear("exitProgress 起点 = 0", AnimationEnvelope.exitProgress(3.0, 3.0, 3.5), 0.0, 1e-6);
      checkNear("exitProgress 中点 = 0.5", AnimationEnvelope.exitProgress(3.25, 3.0, 3.5), 0.5, 1e-6);
      checkNear("exitProgress 终点 = 1", AnimationEnvelope.exitProgress(3.5, 3.0, 3.5), 1.0, 1e-6);
      checkNear("exitProgress 越过终点仍 = 1", AnimationEnvelope.exitProgress(9.0, 3.0, 3.5), 1.0, 1e-6);
      checkNear("exitProgress span<=0 → 1", AnimationEnvelope.exitProgress(3.1, 3.2, 3.2), 1.0, 1e-6);
   }

   // ==================== D. compose 逐帧连续性（核心） ====================
   private static void composeContinuity() {
      // 场景 1：neon_flicker 入场（会在进度末端落到暗帧）+ fade_out 出场
      SubtitleStyleConfig style = flickerStyle();
      SubtitleStyleConfig hold = dimHoldStyle();
      SubtitleEntry entry = new SubtitleEntry(0.0, 3.0, "测试字幕内容");
      double entrySec = 0.8;   // 入场窗口 [0, 0.8)
      double exitSec = 0.5;    // 出场 duration
      double visibleEnd = 3.0 + exitSec;
      double dt = 1.0 / 240.0;

      // 用「末端恒定暗、无固有阶跃」的 dim_hold 精确度量窗口关闭点的不连续：
      // 旧版 0.3→1.0（跳 0.7），新版收敛段平滑归中性（跳变极小）。
      double maxNew = maxJump(hold, entry, visibleEnd, false, 0.0, 0.95, dt);
      double maxOld = maxJump(hold, entry, visibleEnd, true, 0.0, 0.95, dt);
      check("旧版窗口关闭存在跳变(>0.35)", maxOld > 0.35, true);
      check("新版窗口关闭无跳变(<0.1)", maxNew < 0.1, true);
      check("新版跳变严格小于旧版", maxNew < maxOld, true);

      // neon_flicker 真实样式：窗口边界两侧 alpha 都应收敛到 ~1（不再有暗帧回弹）
      double fBefore = AnimationRegistry.compose(style, entry, entrySec - dt, visibleEnd, "测试字幕内容").alpha;
      double fAfter = AnimationRegistry.compose(style, entry, entrySec + dt, visibleEnd, "测试字幕内容").alpha;
      checkNear("flicker 窗口内末帧 alpha≈1", fBefore, 1.0, 0.1);
      checkNear("flicker 窗口外首帧 alpha≈1", fAfter, 1.0, 0.02);
      check("flicker 窗口边界连续", Math.abs(fBefore - fAfter) < 0.12, true);

      // 窗口关闭点两侧连续：alpha(start+entrySec - dt) ≈ alpha(start+entrySec + dt) ≈ 1.0
      double justBefore = AnimationRegistry.compose(style, entry, entrySec - dt, visibleEnd, "测试字幕内容").alpha;
      double justAfter = AnimationRegistry.compose(style, entry, entrySec + dt, visibleEnd, "测试字幕内容").alpha;
      checkNear("窗口内最后一帧 alpha≈1", justBefore, 1.0, 0.08);
      checkNear("窗口外第一帧 alpha≈1", justAfter, 1.0, 0.02);
      check("窗口边界两侧连续", Math.abs(justBefore - justAfter) < 0.1, true);

      // 越过 visibleEnd 后保持终态 0，不回弹到 1.0
      double atEnd = AnimationRegistry.compose(style, entry, visibleEnd, visibleEnd, "测试字幕内容").alpha;
      double afterEnd = AnimationRegistry.compose(style, entry, visibleEnd + 0.4, visibleEnd, "测试字幕内容").alpha;
      checkNear("visibleEnd 处 alpha=0", atEnd, 0.0, 0.02);
      checkNear("越过 visibleEnd 不回弹", afterEnd, 0.0, 0.02);

      // 场景 2：短句，入场窗口与出场窗口重叠 —— 「渐隐后突然闪一下然后消失」。
      // end=0.7 让入场窗口 [0,0.8) 恰好在出场渐隐刚启动（fade_out alpha 仍 ≈0.8）时关闭：
      // 旧版此时 params.alpha 从 0.3 突跳到 1.0 → 明显「闪一下」。
      // 同样用 dim_hold 排除 flicker 固有阶跃，只度量窗口关闭这一处不连续。
      SubtitleEntry shortEntry = new SubtitleEntry(0.0, 0.7, "短句");
      double shortVisibleEnd = 0.7 + exitSec;
      double maxNewOverlap = maxJump(hold, shortEntry, shortVisibleEnd, false, 0.0, shortVisibleEnd + 0.1, dt);
      double maxOldOverlap = maxJump(hold, shortEntry, shortVisibleEnd, true, 0.0, shortVisibleEnd + 0.1, dt);
      check("重叠场景：旧版存在跳变", maxOldOverlap > 0.2, true);
      check("重叠场景：新版无跳变(<0.1)", maxNewOverlap < 0.1, true);
      check("重叠场景：新版跳变严格小于旧版", maxNewOverlap < maxOldOverlap, true);

      // 场景 3：visibleEnd 被下一句 nextStart 截断（早于 end+exitSec）
      // 渐隐应在可见终点归零，旧版忽略 visibleEnd 会「渐隐没走完就消失」
      double truncatedVisibleEnd = 3.2;   // < 3.0 + 0.5
      double newAtTrunc = AnimationRegistry.compose(style, entry, truncatedVisibleEnd, truncatedVisibleEnd, "测试字幕内容").alpha;
      double oldAtTrunc = legacyCompose(style, entry, truncatedVisibleEnd, "测试字幕内容").alpha;
      checkNear("截断场景：新版在可见终点 alpha≈0", newAtTrunc, 0.0, 0.03);
      check("截断场景：旧版此时仍有可见 alpha(>0.05)", oldAtTrunc > 0.05, true);

      // 场景 4：平滑 fade_in/fade_out 全程「先升后降、无孤立尖峰」
      SubtitleStyleConfig smooth = smoothStyle();
      double smoothVisibleEnd = 3.0 + 0.5;
      double maxSmooth = maxJump(smooth, entry, smoothVisibleEnd, false, 0.0, smoothVisibleEnd + 0.1, dt);
      check("平滑样式全程无大跳变(<0.05)", maxSmooth < 0.05, true);
      double s0 = AnimationRegistry.compose(smooth, entry, 0.0, smoothVisibleEnd, "测试字幕内容").alpha;
      double sMid = AnimationRegistry.compose(smooth, entry, 1.5, smoothVisibleEnd, "测试字幕内容").alpha;
      check("平滑样式入场起点淡", s0 < 0.05, true);
      checkNear("平滑样式驻留期 alpha=1", sMid, 1.0, 1e-6);
   }

   private static SubtitleStyleConfig flickerStyle() {
      SubtitleStyleConfig s = new SubtitleStyleConfig();
      AnimationConfig in = new AnimationConfig("neon_flicker", 800);
      in.withParam("flicker_count", 3.0).withParam("stable_brightness", 1.0);
      s.setEntryAnimation(in);
      s.setExitAnimation(new AnimationConfig("fade_out", 500));
      return s;
   }

   private static SubtitleStyleConfig smoothStyle() {
      SubtitleStyleConfig s = new SubtitleStyleConfig();
      s.setEntryAnimation(new AnimationConfig("fade_in", 500));
      s.setExitAnimation(new AnimationConfig("fade_out", 500));
      return s;
   }

   private static SubtitleStyleConfig dimHoldStyle() {
      SubtitleStyleConfig s = new SubtitleStyleConfig();
      s.setEntryAnimation(new AnimationConfig("dim_hold", 800));
      s.setExitAnimation(new AnimationConfig("fade_out", 500));
      return s;
   }

   /** 在 [from,to] 上按 dt 逐帧采样 alpha，返回相邻帧最大跳变绝对值。legacy=true 用旧版逻辑。 */
   private static double maxJump(SubtitleStyleConfig style, SubtitleEntry entry, double visibleEnd,
                                 boolean legacy, double from, double to, double dt) {
      double prev = sample(style, entry, visibleEnd, legacy, from);
      double max = 0.0;
      for (double t = from + dt; t <= to + 1e-9; t += dt) {
         double cur = sample(style, entry, visibleEnd, legacy, t);
         max = Math.max(max, Math.abs(cur - prev));
         prev = cur;
      }
      return max;
   }

   private static double sample(SubtitleStyleConfig style, SubtitleEntry entry, double visibleEnd,
                                boolean legacy, double t) {
      return legacy
         ? legacyCompose(style, entry, t, "测试字幕内容").alpha
         : AnimationRegistry.compose(style, entry, t, visibleEnd, "测试字幕内容").alpha;
   }

   /** 复刻 v0.2.6 及以前的 compose：入场开区间不收敛、出场忽略 visibleEnd。仅用于对照。 */
   private static RenderParams legacyCompose(SubtitleStyleConfig style, SubtitleEntry entry, double time, String text) {
      RenderParams params = new RenderParams();
      AnimationConfig entryCfg = style.getEntryAnimation();
      int entryMs = entryCfg == null ? 0 : entryCfg.getDuration();
      if (entryMs > 0) {
         double entrySeconds = (double)entryMs / 1000.0;
         if (time < entry.getStart() + entrySeconds) {
            float progress = clamp((float)((time - entry.getStart()) / entrySeconds));
            SubtitleAnimation animation = AnimationRegistry.get(entryCfg, AnimationPhase.ENTRY);
            if (animation != null) {
               animation.apply(progress, entry, text, params);
            }
         }
      }
      AnimationConfig exitCfg = style.getExitAnimation();
      int exitMs = exitCfg == null ? 0 : exitCfg.getDuration();
      if (exitMs > 0 && time > entry.getEnd()) {
         double exitSeconds = (double)exitMs / 1000.0;
         float progress = (float)((time - entry.getEnd()) / exitSeconds);
         if (progress > 0.0F) {
            SubtitleAnimation animation = AnimationRegistry.get(exitCfg, AnimationPhase.EXIT);
            if (animation != null) {
               RenderParams exitParams = new RenderParams();
               animation.apply(clamp(progress), entry, text, exitParams);
               params.merge(exitParams);
            }
         }
      }
      return params;
   }

   private static float clamp(float p) {
      return p < 0.0F ? 0.0F : Math.min(p, 1.0F);
   }
}
