package sfmod.cinematic_subtitles.config;

import java.util.Locale;

/**
 * v0.2.5：关键帧之间的插值曲线，语义与剪辑软件的关键帧缓动一致。
 *
 * <p>每个关键帧携带一个「离开本帧、前往下一帧」的曲线；最后一个关键帧的曲线不参与计算
 * （之后直接保持末帧状态）。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public enum Easing {
   /** 线性。 */
   LINEAR,
   /** 缓入：起步慢、结束快。 */
   EASE_IN,
   /** 缓出：起步快、结束慢。 */
   EASE_OUT,
   /** 缓入缓出：两端慢、中间快（默认）。 */
   EASE_IN_OUT,
   /** 阶跃：保持本帧的值直到下一关键帧时刻才跳变。 */
   STEP;

   public static Easing from(String raw, Easing fallback) {
      if (raw == null) {
         return fallback;
      }
      switch (raw.trim().toLowerCase(Locale.ROOT)) {
         case "linear": case "": return LINEAR;
         case "ease_in": case "in": return EASE_IN;
         case "ease_out": case "out": return EASE_OUT;
         case "ease_in_out": case "in_out": case "ease": case "smooth": return EASE_IN_OUT;
         case "step": case "hold": case "instant": case "jump": return STEP;
         default: return fallback;
      }
   }

   /**
    * 把归一化进度 {@code t}（约定 0..1，越界会被夹紧）映射成插值进度。
    */
   public double apply(double t) {
      double v = Math.max(0.0, Math.min(1.0, t));
      switch (this) {
         case EASE_IN:
            return v * v;
         case EASE_OUT:
            return 1.0 - (1.0 - v) * (1.0 - v);
         case EASE_IN_OUT:
            return v < 0.5 ? 2.0 * v * v : 1.0 - 2.0 * (1.0 - v) * (1.0 - v);
         case STEP:
            return v >= 1.0 ? 1.0 : 0.0;
         default:
            return v;
      }
   }
}
