package sfmod.cinematic_subtitles.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * v0.2.7：描边渐变发光（outline gradient glow）的层规划器 —— 纯 Java，不依赖 MC。
 *
 * <p>旧版 {@code TextPainter} 的 glow 是把整段文字在<b>单一半径的 8 个方向</b>各画一遍、
 * 全部用同一个低 alpha。叠加出来是 8 个离散的「鬼影 / 重影」，边缘生硬、能看到字形被复制，
 * 根本不像发光。用户反馈「glow 效果直接是字体重影」即指此。</p>
 *
 * <p>本类把它改成<b>多层同心描边环</b>：从紧贴字形的内环到外环，半径逐层递增，
 * 每层 alpha 逐层递减（内亮外淡），且每环的采样点随周长增多以保证环连续、不出现缺口。
 * 每一层其实是一次「描边式偏移绘制」，多层叠加后就是一条从文字边缘向外平滑淡出的
 * 渐变光带（近似高斯辉光），而不再是几个等亮度的字形副本。</p>
 *
 * <p>规划结果是一个 {@link Ring} 列表，每个 Ring 携带该层的半径、透明度和圆周采样偏移；
 * 渲染层（{@code TextPainter}）只需按 Ring 逐个 {@code drawString} 即可。
 * 全部计算为纯函数，可在自检里断言「半径单调递增 / alpha 单调递减 / 采样点非负 /
 * 总采样数受预算约束」等性质。</p>
 *
 * <pre>
 *   GlowLayers.plan(radius=6, baseAlpha=0.9, multiplier=1.0, layers=4)
 *   -> Ring{r=1.5, alpha=0.36, samples=12}, Ring{r=3.0, alpha=0.22, samples=16}, ...
 * </pre>
 */
public final class GlowLayers {
   /** 单次发光的采样点总预算：超过后按比例收敛，避免一行文字被复制上百次拖垮帧率。 */
   public static final int SAMPLE_BUDGET = 96;
   /** 每环最少 / 最多采样点。 */
   public static final int MIN_SAMPLES = 8;
   public static final int MAX_SAMPLES = 28;
   /** 相邻采样点之间的目标弧长（字体单位），用于按半径推算采样数。 */
   private static final double ARC_STEP = 2.2;

   private GlowLayers() {
   }

   /** 一层描边环。 */
   public static final class Ring {
      public final float radius;
      public final float alpha;
      public final float[] dx;
      public final float[] dy;

      Ring(float radius, float alpha, float[] dx, float[] dy) {
         this.radius = radius;
         this.alpha = alpha;
         this.dx = dx;
         this.dy = dy;
      }

      public int samples() {
         return this.dx.length;
      }
   }

   /**
    * 规划一组描边渐变环。
    *
    * @param radius      发光半径（字体像素单位），&le; 0 表示不发光
    * @param baseAlpha   起始不透明度（通常取主文字的 alpha，0..1）
    * @param multiplier  发光倍率（呼吸脉冲 / 动画调制），&lt; 0 会被 clamp 到 0
    * @param layers      层数（&le; 0 时按半径自动决定），越大越细腻
    * @return 按「内 → 外」排列的 Ring 列表；不发光时返回空列表
    */
   public static List<Ring> plan(int radius, float baseAlpha, float multiplier, int layers) {
      if (radius <= 0 || baseAlpha <= 0.0F || multiplier <= 0.0F) {
         return Collections.emptyList();
      }
      int count = layers > 0 ? Math.min(8, layers) : autoLayers(radius);
      // multiplier 允许 > 1（呼吸脉冲 / 强度），只在最终 alpha 上 clamp01，
      // 这样 intensity>1 能真正提亮，而不是被提前截平。
      float strength = clamp01(baseAlpha) * multiplier;
      if (strength <= 0.0F) {
         return Collections.emptyList();
      }

      // 每层采样数按周长推算（clamp 到 [MIN,MAX]），再按总预算统一收缩，下限 MIN_SAMPLES。
      int[] samples = new int[count];
      int total = 0;
      for (int i = 0; i < count; i++) {
         float r = (float)radius * (float)(i + 1) / (float)count;
         int n = (int)Math.round(2.0 * Math.PI * (double)r / ARC_STEP);
         samples[i] = Math.max(MIN_SAMPLES, Math.min(MAX_SAMPLES, n));
         total += samples[i];
      }
      double shrink = total > SAMPLE_BUDGET ? (double)SAMPLE_BUDGET / (double)total : 1.0;

      List<Ring> rings = new ArrayList<>(count);
      for (int i = 0; i < count; i++) {
         float r = (float)radius * (float)(i + 1) / (float)count;
         // alpha 随半径平方衰减：内环最亮，最外环接近 0，严格单调递减 → 渐变光带
         float t = (float)(i + 1) / (float)count;
         float falloff = (1.0F - t) * (1.0F - t) + 0.06F;
         float a = clamp01(strength * 0.42F * falloff);
         int n = Math.max(MIN_SAMPLES, (int)Math.round((double)samples[i] * shrink));
         float[] dx = new float[n];
         float[] dy = new float[n];
         for (int s = 0; s < n; s++) {
            double angle = 2.0 * Math.PI * (double)s / (double)n;
            dx[s] = (float)(Math.cos(angle) * (double)r);
            dy[s] = (float)(Math.sin(angle) * (double)r);
         }
         rings.add(new Ring(r, a, dx, dy));
      }
      return rings;
   }

   /** 便捷重载：层数按半径自动决定。 */
   public static List<Ring> plan(int radius, float baseAlpha, float multiplier) {
      return plan(radius, baseAlpha, multiplier, 0);
   }

   /** 半径越大层数越多（更细腻），但封顶 6 层控制开销。 */
   public static int autoLayers(int radius) {
      if (radius <= 2) {
         return 2;
      } else if (radius <= 4) {
         return 3;
      } else if (radius <= 7) {
         return 4;
      } else if (radius <= 11) {
         return 5;
      } else {
         return 6;
      }
   }

   /** 所有环的采样点总数。 */
   public static int totalSamples(List<Ring> rings) {
      int n = 0;
      if (rings != null) {
         for (Ring r : rings) {
            n += r.samples();
         }
      }
      return n;
   }

   /**
    * v1.1.2 全局修复：把描边环的浮点采样点<b>栅格化到整数像素并去重</b>。
    *
    * <p>问题根源：每个环按浮点角度取 n 个采样点，渲染层用整数像素绘制字形副本；
    * 取整后多个采样点会落到<b>同一个像素</b>被重复绘制，alpha 反复叠加 → 过曝，
    * 在屏幕上呈现为规则的<b>水平条纹 / 网格伪影</b>（小半径环尤其明显）。</p>
    *
    * <p>本方法把所有环的采样点量化到整数像素网格，同一像素只保留一个副本，
    * alpha 用标准合成 {@code 1-(1-a)(1-b)} 合并，既保留亮度又杜绝重复绘制。
    * 输出按「到中心的曼哈顿距离」升序（内亮外淡的绘制顺序），可纯 Java 自检。</p>
    */
   public static final class Pixel {
      public final int dx;
      public final int dy;
      public final float alpha;

      Pixel(int dx, int dy, float alpha) {
         this.dx = dx;
         this.dy = dy;
         this.alpha = alpha;
      }
   }

   public static List<Pixel> rasterize(List<Ring> rings) {
      if (rings == null || rings.isEmpty()) {
         return Collections.emptyList();
      }
      // key = (dx << 32) | (dy & 0xffffffff)；value = 合成后的 alpha
      java.util.Map<Long, Float> acc = new java.util.LinkedHashMap<>();
      for (Ring ring : rings) {
         for (int s = 0; s < ring.dx.length; s++) {
            int ix = Math.round(ring.dx[s]);
            int iy = Math.round(ring.dy[s]);
            if (ix == 0 && iy == 0) {
               continue; // 中心由主文字绘制，跳过避免叠亮
            }
            long key = ((long)ix << 32) ^ ((long)iy & 0xFFFFFFFFL);
            float a = clamp01(ring.alpha);
            Float prev = acc.get(key);
            if (prev == null) {
               acc.put(key, a);
            } else {
               acc.put(key, 1.0F - (1.0F - prev) * (1.0F - a));
            }
         }
      }
      List<Pixel> out = new ArrayList<>(acc.size());
      for (java.util.Map.Entry<Long, Float> e : acc.entrySet()) {
         int ix = (int)(e.getKey() >> 32);
         int iy = (int)(e.getKey() & 0xFFFFFFFFL);
         out.add(new Pixel(ix, iy, clamp01(e.getValue())));
      }
      // 内圈先画、外圈后画：距离中心近的在前，保证渐变顺序稳定
      out.sort((a, b) -> {
         int da = Math.abs(a.dx) + Math.abs(a.dy);
         int db = Math.abs(b.dx) + Math.abs(b.dy);
         return da != db ? Integer.compare(da, db) : (a.dx != b.dx ? Integer.compare(a.dx, b.dx) : Integer.compare(a.dy, b.dy));
      });
      return out;
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(1.0F, v);
   }
}
