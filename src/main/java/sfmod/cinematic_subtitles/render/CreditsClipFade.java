package sfmod.cinematic_subtitles.render;

/**
 * v1.2.0：致谢名单（Credits）裁剪区域的边界渐显 / 渐隐系数。
 *
 * <p>与 {@code clip} 的 scissor 硬裁剪配合：范围外被裁断，边界附近按滚动时间做对称渐变。
 * 设渐变时长为 {@code D} 秒、滚动速度为 {@code v} 像素/秒，令 {@code W = v * D}：</p>
 * <ul>
 *   <li>进入边界：元素中心距边界 {@code -W}（提前 D 秒）时 alpha = 0，正好在边界时 alpha = 0.5，
 *       越过边界 {@code +W}（再过 D 秒）时 alpha = 1；</li>
 *   <li>退出边界：元素中心距边界 {@code -W}（提前 D 秒）时 alpha = 1，正好在边界时 alpha = 0.5，
 *       越过边界 {@code +W}（再过 D 秒，滚出区域）时 alpha = 0。</li>
 * </ul>
 * <p>两段计算逻辑一致，只是进入为淡入、退出为淡出；两者取较小值。边界交界处恒为 0.5。
 * 元素中心沿滚动轴单调减小（横排从下往上、竖排从右往左），因此进入边界为 {@code clipStart + clipSize}，
 * 退出边界为 {@code clipStart}。</p>
 */
public final class CreditsClipFade {
   private CreditsClipFade() {
   }

   /**
    * 计算某元素中心的边界渐变系数。
    *
    * @param center      元素中心沿滚动轴的坐标（横排为 y，竖排为 x）
    * @param clipStart   裁剪区域沿滚动轴的起点（横排为上边界 y，竖排为左边界 x）
    * @param clipSize    裁剪区域沿滚动轴的长度（横排为 h，竖排为 w）
    * @param speed       滚动速度（像素/秒，恒为正）
    * @param fadeSeconds 边界渐变时长（秒，&le;0 表示关闭）
    * @return [0,1] 的 alpha 系数
    */
   public static float factor(float center, float clipStart, float clipSize,
                              float speed, double fadeSeconds) {
      if (fadeSeconds <= 0.0 || speed <= 0.0F || clipSize <= 0.0F) {
         return 1.0F;
      }
      float window = (float)(fadeSeconds * speed);
      if (window <= 0.0F) {
         return 1.0F;
      }
      float enterEdge = clipStart + clipSize;
      float exitEdge = clipStart;
      // 沿运动方向越过边界的距离（正 = 已越过边界继续前进）
      float enterPast = enterEdge - center;
      float exitPast = exitEdge - center;
      // 提前 D 秒（距离 -W）到边界（0）变化 0.5，再过 D 秒（+W）变化剩余 0.5
      float enterAlpha = clamp(0.5F + enterPast / (2.0F * window));
      float exitAlpha = clamp(0.5F - exitPast / (2.0F * window));
      return Math.min(enterAlpha, exitAlpha);
   }

   private static float clamp(float v) {
      return v < 0.0F ? 0.0F : Math.min(1.0F, v);
   }
}
