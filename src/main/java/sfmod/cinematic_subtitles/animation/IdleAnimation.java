package sfmod.cinematic_subtitles.animation;

import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.text.RichText;

/**
 * 「显示时常驻动画」求值器：字幕停留在屏幕上的整个期间持续生效。
 *
 * <p>v0.2.3 新增。所有计算都是<b>纯函数、确定性</b>的（只依赖 {@code elapsedSeconds}），
 * 不读取随机数、不读取系统时间，因此可以直接脱离 Minecraft 独立自检，
 * 也保证暂停 / 恢复 / 网络同步时画面不会跳变。</p>
 *
 * <ul>
 *   <li>{@code shake} —— 两组不同频率的正弦叠加出 X/Y 抖动，幅度与速度可配；</li>
 *   <li>{@code blink} —— 三角波在 1.0 与 {@code min_alpha} 之间循环；</li>
 *   <li>{@code shimmer} —— 一道按「可见字格」推进的高亮带扫过文字，
 *       落在带内的字符在自身颜色与炫光色之间插值。</li>
 * </ul>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public final class IdleAnimation {
   /** 1 秒 = 20 游戏 tick。 */
   public static final double TICKS_PER_SECOND = 20.0;

   private IdleAnimation() {
   }

   /** 每帧计算出的效果：在原有绘制参数上叠加（偏移相加、alpha 相乘）。 */
   public static final class Effect {
      public final float offsetX;
      public final float offsetY;
      public final float alpha;

      Effect(float offsetX, float offsetY, float alpha) {
         this.offsetX = offsetX;
         this.offsetY = offsetY;
         this.alpha = alpha;
      }
   }

   private static final Effect NEUTRAL = new Effect(0.0F, 0.0F, 1.0F);

   /** 计算抖动偏移与闪烁 alpha；炫光由 {@link #applyShimmer} 单独处理。 */
   public static Effect evaluate(IdleAnimationConfig cfg, double elapsedSeconds) {
      if (cfg == null || !cfg.isEnabled()) {
         return NEUTRAL;
      }
      double t = Math.max(0.0, elapsedSeconds);
      switch (cfg.getPreset()) {
         case SHAKE: {
            double w = 2.0 * Math.PI * Math.max(0.0, (double)cfg.getSpeed());
            // 两个不可通约的频率叠加，避免机械感的匀速正弦
            double x = Math.sin(t * w) * 0.65 + Math.sin(t * w * 2.7 + 0.9) * 0.35;
            double y = Math.sin(t * w * 1.3 + 1.7) * 0.65 + Math.sin(t * w * 3.1 + 0.4) * 0.35;
            return new Effect((float)(x * (double)cfg.getAmplitudeX()), (float)(y * (double)cfg.getAmplitudeY()), 1.0F);
         }
         case BLINK: {
            int period = Math.max(1, cfg.getPeriod());
            double phase = t * 1000.0 % (double)period / (double)period; // 0..1
            double tri = 1.0 - 2.0 * Math.abs(phase - 0.5);              // 0..1..0
            float min = clamp01(cfg.getMinAlpha());
            return new Effect(0.0F, 0.0F, min + (1.0F - min) * (float)tri);
         }
         default:
            return NEUTRAL;
      }
   }

   /**
    * 给 {@link RichText} 套用炫光。非 shimmer 预设时原样返回同一对象（零开销）。
    * 应在打字机 {@code limit()} 之后调用，这样炫光只作用于当前可见字符。
    */
   public static RichText applyShimmer(RichText rich, IdleAnimationConfig cfg, double elapsedSeconds) {
      if (rich == null || rich.isEmpty() || cfg == null || cfg.getPreset() != IdleAnimationConfig.Preset.SHIMMER) {
         return rich;
      }
      int band = Math.max(1, cfg.getBandWidth());
      int cycle = Math.max(1, band + Math.max(0, cfg.getGap()));
      int shine = cfg.getColorArgb();
      double t = Math.max(0.0, elapsedSeconds);
      double head = t * TICKS_PER_SECOND * (double)cfg.getSpeedTick();
      double center = (double)band / 2.0;
      double reach = center + 0.75; // 带边缘留一点柔和过渡

      return rich.withCharTint(index -> {
         double rel = (index - head) % cycle;
         if (rel < 0.0) {
            rel += cycle;
         }
         double dist = Math.abs(rel - center) / reach;
         if (dist >= 1.0) {
            return 0; // 0 = 保持原色
         }
         double intensity = (1.0 - dist) * (1.0 - dist);
         if (intensity <= 0.002) {
            return 0;
         }
         return mix(rich.colorAt(index), shine, (float)intensity);
      });
   }

   /** 一组炫光扫过完整周期所需的时间（秒），供文档 / 调试使用。 */
   public static double shimmerCycleSeconds(IdleAnimationConfig cfg) {
      if (cfg == null || cfg.getPreset() != IdleAnimationConfig.Preset.SHIMMER) {
         return 0.0;
      }
      int band = Math.max(1, cfg.getBandWidth());
      int cycle = Math.max(1, band + Math.max(0, cfg.getGap()));
      double speed = cfg.getSpeedTick();
      if (Math.abs(speed) < 1e-6) {
         return 0.0;
      }
      return (double)cycle / (Math.abs(speed) * TICKS_PER_SECOND);
   }

   private static int mix(int base, int shine, float t) {
      float k = Math.max(0.0F, Math.min(1.0F, t));
      int a = base >>> 24 & 0xFF;
      int r = lerp(base >>> 16 & 0xFF, shine >>> 16 & 0xFF, k);
      int g = lerp(base >>> 8 & 0xFF, shine >>> 8 & 0xFF, k);
      int b = lerp(base & 0xFF, shine & 0xFF, k);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private static int lerp(int from, int to, float k) {
      return Math.max(0, Math.min(255, Math.round((float)from + ((float)to - (float)from) * k)));
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(1.0F, v);
   }
}
