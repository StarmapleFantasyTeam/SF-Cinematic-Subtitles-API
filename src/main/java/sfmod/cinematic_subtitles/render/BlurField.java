package sfmod.cinematic_subtitles.render;

import java.util.ArrayList;
import java.util.List;

/**
 * v1.0.1：模糊采样的<b>纯 Java</b>计算层——把「模糊强度」转成一组带 alpha 权重的错位副本，
 * 供渲染层多次绘制叠加出「失焦 → 清晰」的观感。零外部依赖，可脱离 Minecraft 独立自检。
 *
 * <p>实现思路：与 0.2.7 的 {@link GlowLayers} 同源—— concentric rings（同心环），
 * 但 alpha 分布相反： glow 中心亮外圈淡；blur 则是<b>中心最弱、外围渐强后回落</b>，
 * 且副本数随强度增多、偏移随半径增大。当 {@code strength→0} 时收敛到单个 alpha=1 的锐利中心副本，
 * 保证动画末端无跳变。当 {@code strength→1} 时中心 alpha 最低、外圈副本多且散，形成失焦效果。</p>
 *
 * <p>采样点数量有预算上限（{@link #SAMPLE_BUDGET}），高强度时宁可增加环密度也不无限增点，
 * 兼顾观感与性能。</p>
 */
public final class BlurField {
   /** 单次模糊最多绘制的副本数（含锐利中心）。 */
   public static final int SAMPLE_BUDGET = 25;
   /** strength=0 时使用的默认半径；调用方也可传入自己的半径。 */
   public static final float DEFAULT_RADIUS = 4.0F;

   private BlurField() {
   }

   /** 一个错位副本：相对文字基准点的像素偏移与 alpha 权重（0..1）。 */
   public static final class Sample {
      public final float dx;
      public final float dy;
      /** 该副本的 alpha 权重，渲染时 = 基础 alpha × 此值。 */
      public final float alpha;
      /** true = 锐利中心副本（无偏移、权重最高），false = 模糊环副本。 */
      public final boolean core;

      public Sample(float dx, float dy, float alpha, boolean core) {
         this.dx = dx;
         this.dy = dy;
         this.alpha = alpha;
         this.core = core;
      }
   }

   /**
    * 生成模糊采样。
    *
    * @param strength 模糊强度 0..1，&le;0 时只返回单个锐利中心；&ge;1 时最强
    * @param radius   模糊半径（像素），&le;0 时用 {@link #DEFAULT_RADIUS}
    * @return 采样列表（永非空，第一个恒为锐利中心副本）
    */
   public static List<Sample> plan(float strength, float radius) {
      List<Sample> out = new ArrayList<>();
      float s = clamp01(strength);
      float r = radius > 0.0F ? radius : DEFAULT_RADIUS;
      float effective = r * s;

      // 锐利中心：强度越高权重越低（0 强度时权重 1 = 完全清晰）
      float coreAlpha = 1.0F - 0.72F * s;
      out.add(new Sample(0.0F, 0.0F, coreAlpha, true));
      if (s <= 0.0F || effective <= 0.0F) {
         return out;
      }

      // 环数随强度增多，每环采样点 8 / 12 交替；总点数受预算约束
      int rings = 1 + (int)Math.floor(s * 3.0F); // 1..4 环
      for (int ring = 1; ring <= rings && out.size() < SAMPLE_BUDGET; ring++) {
         float t = (float)ring / (float)rings;           // 0..1 该环相对半径
         float ringRadius = effective * t;
         int points = ring % 2 == 0 ? 12 : 8;
         // 外环淡、内环稍亮；整体再乘强度，保证 s→0 时全部权重→0
         float ringAlpha = (0.42F - 0.26F * t) * s;
         if (ringAlpha <= 0.002F) {
            continue;
         }
         for (int i = 0; i < points && out.size() < SAMPLE_BUDGET; i++) {
            double angle = Math.PI * 2.0 * (double)i / (double)points + ring * 0.35;
            float dx = (float)(Math.cos(angle) * (double)ringRadius);
            float dy = (float)(Math.sin(angle) * (double)ringRadius);
            out.add(new Sample(dx, dy, ringAlpha, false));
         }
      }
      return out;
   }

   /** 采样列表的 alpha 权重之和（供自检断言：弱强度时接近 1、随强度平滑变化）。 */
   public static float totalAlpha(List<Sample> samples) {
      float sum = 0.0F;
      for (Sample sample : samples) {
         sum += sample.alpha;
      }
      return sum;
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
   }
}
