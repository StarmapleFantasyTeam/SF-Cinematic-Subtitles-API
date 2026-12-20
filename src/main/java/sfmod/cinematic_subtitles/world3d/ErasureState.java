package sfmod.cinematic_subtitles.world3d;

/**
 * v1.1.0：逐字形擦除状态机 —— 一条 3D 字幕的擦除运行时。
 *
 * <h3>语义</h3>
 * <ul>
 *   <li>一条字幕被切成 N 个"字形单元"（渲染层按字/按像素块细分），每个单元独立记录遮挡状态。</li>
 *   <li>只有持有 {@code text_mask} 标记的元素（由宿主通过 {@link TextMaskRegistry} 声明）
 *       覆盖到某单元时，该单元才进入被遮挡状态；未标记元素不产生任何影响。</li>
 *   <li><b>enterMs / exitMs 出入场动画</b>：单元被遮挡/解除时按配置时长线性过渡 alpha，
 *       实现"渐隐擦掉 / 渐显露出"的动画感；时长 0 则瞬间切换。</li>
 *   <li><b>removeWhenFullyMasked（完全遮挡后删除）</b>：
 *       <ul>
 *         <li>true：单元一旦被擦到 alpha=0 即"永久擦除"，不再恢复；
 *             全部单元都永久擦除后整条字幕 {@link #isFullyErased()} = true，
 *             渲染层应立即停止绘制并停止更新掩码——避免持续累加开销。</li>
 *         <li>false：遮挡只是暂态（alpha=0），元素离开后 alpha 按 enterMs 渐显回 1，
 *             即便某一帧全部被遮挡也不会删除，字幕始终留在原位置。</li>
 *       </ul>
 *   </li>
 * </ul>
 *
 * <p>纯 Java、确定性（除时间推进外无外部状态），可脱离游戏独立自检。
 * 渲染层每帧把"哪些单元此刻被带标记元素覆盖"以 {@code covered[]} 传入
 * {@link #advance(double, boolean[], long)}。</p>
 */
public final class ErasureState {
   private final int unitCount;
   private final float[] alpha;
   private final boolean[] permanentlyErased;
   private final WorldSurface.Erasure config;
   private boolean finished = false;

   public ErasureState(int unitCount, WorldSurface.Erasure config) {
      this.unitCount = Math.max(1, unitCount);
      this.alpha = new float[this.unitCount];
      this.permanentlyErased = new boolean[this.unitCount];
      this.config = config == null ? WorldSurface.Erasure.none() : config;
      java.util.Arrays.fill(this.alpha, 1.0F);
   }

   /**
    * 推进一帧。
    *
    * @param elapsedMs   距上次推进的毫秒数（&gt;=0）
    * @param covered     长度 >= unitCount 的数组，true = 该单元此刻被带 text_mask 标记的元素覆盖
    * @param maskActive  当前是否被激活擦除：false 时本帧视为全部未覆盖（便于宿主临时关闭擦除）
    */
   public void advance(double elapsedMs, boolean[] covered, boolean maskActive) {
      if (!config.enabled || finished) {
         return;
      }
      double dt = Math.max(0.0, elapsedMs);
      int exitMs = config.exitMs;
      int enterMs = config.enterMs;
      int erased = 0;

      for (int i = 0; i < unitCount; i++) {
         if (permanentlyErased[i]) {
            erased++;
            continue;
         }
         boolean isCovered = maskActive && covered != null && i < covered.length && covered[i];
         float target = isCovered ? 0.0F : 1.0F;
         int duration = isCovered ? exitMs : enterMs;
         this.alpha[i] = step(this.alpha[i], target, duration, dt);

         if (config.removeWhenFullyMasked && this.alpha[i] <= 0.0F) {
            permanentlyErased[i] = true;
            erased++;
         }
      }

      if (config.removeWhenFullyMasked && erased >= unitCount) {
         finished = true;
      }
   }

   /** 线性过渡；duration<=0 时瞬间到位。 */
   private static float step(float cur, float target, int duration, double dtMs) {
      if (duration <= 0) {
         return target;
      }
      double maxStep = dtMs / (double) duration;
      if (cur < target) {
         return (float) Math.min(target, cur + maxStep);
      }
      return (float) Math.max(target, cur - maxStep);
   }

   /** 该单元当前 alpha（0=完全遮挡/已擦除，1=完全显示）。 */
   public float alphaAt(int index) {
      if (index < 0 || index >= unitCount) {
         return 0.0F;
      }
      return permanentlyErased[index] ? 0.0F : alpha[index];
   }

   /** 该单元是否已被永久擦除。 */
   public boolean isErased(int index) {
      return index >= 0 && index < unitCount && permanentlyErased[index];
   }

   /** 是否完全擦除完毕（渲染层应立即停止渲染 & 不再更新掩码）。 */
   public boolean isFullyErased() {
      return finished;
   }

   /** 已永久擦除的单元数。 */
   public int erasedCount() {
      int n = 0;
      for (boolean b : permanentlyErased) {
         if (b) {
            n++;
         }
      }
      return n;
   }

   public int unitCount() {
      return unitCount;
   }

   /** 是否仍有可见单元（供渲染层快速跳过整条）。 */
   public boolean hasVisibleUnit() {
      if (finished) {
         return false;
      }
      for (int i = 0; i < unitCount; i++) {
         if (!permanentlyErased[i] && alpha[i] > 0.0F) {
            return true;
         }
      }
      return false;
   }
}
