package sfmod.cinematic_subtitles.animation;

/**
 * v0.2.7：动画窗口的「连续性包络」—— 纯 Java，不依赖 MC。
 *
 * <p>修复用户反馈的「字体有时候会闪一下然后再出现 / 渐隐后突然闪一下然后消失」。
 * 根因在旧版 {@link AnimationRegistry#compose}：</p>
 * <ul>
 *   <li><b>入场窗口末端不收敛</b>：入场动画只在 {@code time < start + entrySeconds}
 *       这个<b>开区间</b>内应用。像 {@code neon_flicker} 这种在进度末端 alpha 仍会落到
 *       暗帧（0.22）的动画，窗口内最后一帧是暗的，窗口一关闭就<b>不再 apply</b>、
 *       {@code RenderParams.alpha} 直接回到默认 1.0 → 单帧「闪一下再出现」。
 *       最后一帧落在亮帧还是暗帧取决于帧率，所以表现为「有时候」。</li>
 *   <li><b>入场 / 出场窗口重叠时同样会闪</b>：短句（句长 &lt; 入场时长）时两个窗口重叠，
 *       入场窗口在出场渐隐期间关闭，同样把 alpha 从暗帧拉回 1.0 →
 *       「渐隐后突然闪一下然后消失」。</li>
 *   <li><b>{@code visibleEnd} 参数被完全忽略</b>：出场动画以
 *       {@code entry.getEnd() + 固定 duration} 归一化，而字幕实际在
 *       {@code visibleEnd}（会被下一句 {@code nextStart} 截断）消失 →
 *       渐隐没走完字幕就没了 / 边界回弹。</li>
 * </ul>
 *
 * <p>本类提供三条纯函数规则，由 {@code compose} 调用：</p>
 * <ol>
 *   <li><b>入场末端收敛</b>：入场窗口最后 {@link #ENTRY_TAIL} 比例内，把动画输出按
 *       smoothstep 平滑插值回中性（alpha→1、偏移→0、缩放→1…），
 *       窗口关闭时已经是中性 → 与窗口外的中性值无缝衔接，不再有阶跃。</li>
 *   <li><b>出场以 visibleEnd 为终点</b>：出场窗口 {@code [max(end, visibleEnd-exitSeconds), visibleEnd]}，
 *       渐隐在字幕消失那一刻恰好降到 0，无论 {@code nextStart} 怎么截断都完整走完。</li>
 *   <li><b>窗口外保持终态</b>：入场窗口外恒为中性 1.0；越过 {@code visibleEnd} 后
 *       出场 progress 恒为 1（fade_out alpha=0），不回弹到 1.0。</li>
 * </ol>
 *
 * <p>全部为确定性纯函数，可脱离 Minecraft 逐帧自检（断言 alpha 序列无孤立尖峰、
 * 窗口边界连续、可见终点归零）。</p>
 */
public final class AnimationEnvelope {
   /** 入场窗口末端用于「收敛到中性」的比例（占整个入场时长）。 */
   public static final float ENTRY_TAIL = 0.22F;

   private AnimationEnvelope() {
   }

   /**
    * 入场进度：窗口 {@code [start, start+seconds]} 内线性 0→1，窗口外恒为 1（终态 / 中性）。
    * {@code seconds <= 0} 时直接返回 1（无入场动画）。
    */
   public static float entryProgress(double time, double start, double seconds) {
      if (seconds <= 0.0) {
         return 1.0F;
      }
      double p = (time - start) / seconds;
      return clamp01((float)p);
   }

   /**
    * 入场末端收敛权重：进度 &le; {@code 1-ENTRY_TAIL} 时为 0（完全保留动画），
    * 进度 →1 时平滑升到 1（完全中性）。用 smoothstep 保证一阶连续，不引入新的跳变。
    */
   public static float entryConvergence(float progress) {
      float start = 1.0F - ENTRY_TAIL;
      float t = clamp01((progress - start) / ENTRY_TAIL);
      return smoothstep(t);
   }

   /** 3t²-2t³ 平滑阶跃，端点导数为 0。 */
   public static float smoothstep(float t) {
      float x = clamp01(t);
      return x * x * (3.0F - 2.0F * x);
   }

   /**
    * 把动画输出按权重 {@code w} 平滑插值回中性。只处理连续数值通道（alpha / 偏移 /
    * 缩放 / 旋转 / 溶解 / 发光倍率）；离散通道（visibleChars / colorOverride / seed）
    * 保持动画值，避免打字机在收敛段倒退字数。
    */
   public static void converge(RenderParams p, float w) {
      if (p == null || w <= 0.0F) {
         return;
      }
      float k = clamp01(w);
      float inv = 1.0F - k;
      p.alpha = p.alpha * inv + 1.0F * k;
      p.offsetX = p.offsetX * inv;
      p.offsetY = p.offsetY * inv;
      p.scale = p.scale * inv + 1.0F * k;
      p.rotationDeg = p.rotationDeg * inv;
      p.dissolve = p.dissolve * inv;
      p.glowMultiplier = p.glowMultiplier * inv + 1.0F * k;
      // v1.0.1：模糊属于连续通道，末端收敛到 0（清晰），避免窗口关闭时从模糊帧突变
      p.blur = p.blur * inv;
      p.blurRadius = p.blurRadius * inv;
   }

   /**
    * 出场窗口起点：不早于 {@code end}，且尽量让整个 {@code exitSeconds} 都落在
    * 「消失前」——当 {@code visibleEnd} 被下一句截断时，窗口自动缩短，
    * 保证渐隐总能在 {@code visibleEnd} 归零。
    */
   public static double exitStart(double end, double visibleEnd, double exitSeconds) {
      double candidate = visibleEnd - Math.max(0.0, exitSeconds);
      return Math.max(end, candidate);
   }

   /**
    * 出场进度：窗口 {@code [exitStart, visibleEnd]} 内线性 0→1，
    * 越过 {@code visibleEnd} 后恒为 1（终态，fade_out alpha=0，不回弹）。
    * {@code visibleEnd <= exitStart}（窗口被压没了）时返回 1。
    */
   public static float exitProgress(double time, double exitStart, double visibleEnd) {
      double span = visibleEnd - exitStart;
      if (span <= 0.0) {
         return 1.0F;
      }
      return clamp01((float)((time - exitStart) / span));
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(1.0F, v);
   }
}
