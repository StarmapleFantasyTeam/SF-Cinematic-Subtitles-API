package sfmod.cinematic_subtitles.world3d;

import java.util.Locale;
import java.util.function.DoubleUnaryOperator;

/**
 * v1.1.1：运动模式（缓动函数）库 —— 供 3D 字体的坐标移动与旋转分别指定速度曲线。
 *
 * <p>标准 Penner 缓动集合：匀速线性、平滑淡入淡出，以及各类常用加速 / 减速 / 弹性 / 回弹模式。
 * 每个模式把归一化进度 {@code t∈[0,1]} 映射成插值进度（可略微越界，如 back / elastic）。</p>
 *
 * <p>实现 {@link DoubleUnaryOperator}，可直接作为 {@code WorldMotionTrack.Frame} 的缓动算子。
 * 纯 Java，不依赖 Minecraft / Forge / Gson，可脱离游戏独立自检。</p>
 */
public enum MotionEase implements DoubleUnaryOperator {
   /** 匀速线性。 */
   LINEAR,
   /** 缓入（二次加速）。 */
   EASE_IN,
   /** 缓出（二次减速）。 */
   EASE_OUT,
   /** 平滑淡入淡出（二次，默认）。 */
   EASE_IN_OUT,
   SINE_IN, SINE_OUT, SINE_IN_OUT,
   QUAD_IN, QUAD_OUT, QUAD_IN_OUT,
   CUBIC_IN, CUBIC_OUT, CUBIC_IN_OUT,
   QUART_IN, QUART_OUT, QUART_IN_OUT,
   QUINT_IN, QUINT_OUT, QUINT_IN_OUT,
   EXPO_IN, EXPO_OUT, EXPO_IN_OUT,
   CIRC_IN, CIRC_OUT, CIRC_IN_OUT,
   BACK_IN, BACK_OUT, BACK_IN_OUT,
   ELASTIC_IN, ELASTIC_OUT, ELASTIC_IN_OUT,
   BOUNCE_IN, BOUNCE_OUT, BOUNCE_IN_OUT,
   /** 阶跃：直到终点才跳变。 */
   STEP;

   private static final double C1 = 1.70158;
   private static final double C2 = C1 * 1.525;
   private static final double C3 = C1 + 1.0;
   private static final double C4 = (2.0 * Math.PI) / 3.0;
   private static final double C5 = (2.0 * Math.PI) / 4.5;

   @Override
   public double applyAsDouble(double operand) {
      return apply(operand);
   }

   /** 把 0..1 的进度映射成缓动后的进度。 */
   public double apply(double t) {
      double v = t <= 0.0 ? 0.0 : t >= 1.0 ? 1.0 : t;
      switch (this) {
         case EASE_IN:
         case QUAD_IN:
            return v * v;
         case EASE_OUT:
         case QUAD_OUT:
            return 1.0 - (1.0 - v) * (1.0 - v);
         case EASE_IN_OUT:
         case QUAD_IN_OUT:
            return v < 0.5 ? 2.0 * v * v : 1.0 - Math.pow(-2.0 * v + 2.0, 2) / 2.0;
         case SINE_IN:
            return 1.0 - Math.cos((v * Math.PI) / 2.0);
         case SINE_OUT:
            return Math.sin((v * Math.PI) / 2.0);
         case SINE_IN_OUT:
            return -(Math.cos(Math.PI * v) - 1.0) / 2.0;
         case CUBIC_IN:
            return v * v * v;
         case CUBIC_OUT:
            return 1.0 - Math.pow(1.0 - v, 3);
         case CUBIC_IN_OUT:
            return v < 0.5 ? 4.0 * v * v * v : 1.0 - Math.pow(-2.0 * v + 2.0, 3) / 2.0;
         case QUART_IN:
            return v * v * v * v;
         case QUART_OUT:
            return 1.0 - Math.pow(1.0 - v, 4);
         case QUART_IN_OUT:
            return v < 0.5 ? 8.0 * v * v * v * v : 1.0 - Math.pow(-2.0 * v + 2.0, 4) / 2.0;
         case QUINT_IN:
            return v * v * v * v * v;
         case QUINT_OUT:
            return 1.0 - Math.pow(1.0 - v, 5);
         case QUINT_IN_OUT:
            return v < 0.5 ? 16.0 * Math.pow(v, 5) : 1.0 - Math.pow(-2.0 * v + 2.0, 5) / 2.0;
         case EXPO_IN:
            return v == 0.0 ? 0.0 : Math.pow(2.0, 10.0 * v - 10.0);
         case EXPO_OUT:
            return v == 1.0 ? 1.0 : 1.0 - Math.pow(2.0, -10.0 * v);
         case EXPO_IN_OUT:
            return v == 0.0 ? 0.0 : v == 1.0 ? 1.0
               : v < 0.5 ? Math.pow(2.0, 20.0 * v - 10.0) / 2.0
               : (2.0 - Math.pow(2.0, -20.0 * v + 10.0)) / 2.0;
         case CIRC_IN:
            return 1.0 - Math.sqrt(1.0 - v * v);
         case CIRC_OUT:
            return Math.sqrt(1.0 - (v - 1.0) * (v - 1.0));
         case CIRC_IN_OUT:
            return v < 0.5 ? (1.0 - Math.sqrt(1.0 - Math.pow(2.0 * v, 2))) / 2.0
               : (Math.sqrt(1.0 - Math.pow(-2.0 * v + 2.0, 2)) + 1.0) / 2.0;
         case BACK_IN:
            return C3 * v * v * v - C1 * v * v;
         case BACK_OUT:
            return 1.0 + C3 * Math.pow(v - 1.0, 3) + C1 * Math.pow(v - 1.0, 2);
         case BACK_IN_OUT:
            return v < 0.5
               ? (Math.pow(2.0 * v, 2) * ((C2 + 1.0) * 2.0 * v - C2)) / 2.0
               : (Math.pow(2.0 * v - 2.0, 2) * ((C2 + 1.0) * (v * 2.0 - 2.0) + C2) + 2.0) / 2.0;
         case ELASTIC_IN:
            return v == 0.0 ? 0.0 : v == 1.0 ? 1.0
               : -Math.pow(2.0, 10.0 * v - 10.0) * Math.sin((v * 10.0 - 10.75) * C4);
         case ELASTIC_OUT:
            return v == 0.0 ? 0.0 : v == 1.0 ? 1.0
               : Math.pow(2.0, -10.0 * v) * Math.sin((v * 10.0 - 0.75) * C4) + 1.0;
         case ELASTIC_IN_OUT:
            return v == 0.0 ? 0.0 : v == 1.0 ? 1.0
               : v < 0.5 ? -(Math.pow(2.0, 20.0 * v - 10.0) * Math.sin((20.0 * v - 11.125) * C5)) / 2.0
               : (Math.pow(2.0, -20.0 * v + 10.0) * Math.sin((20.0 * v - 11.125) * C5)) / 2.0 + 1.0;
         case BOUNCE_OUT:
            return bounceOut(v);
         case BOUNCE_IN:
            return 1.0 - bounceOut(1.0 - v);
         case BOUNCE_IN_OUT:
            return v < 0.5 ? (1.0 - bounceOut(1.0 - 2.0 * v)) / 2.0
               : (1.0 + bounceOut(2.0 * v - 1.0)) / 2.0;
         case STEP:
            return v >= 1.0 ? 1.0 : 0.0;
         case LINEAR:
         default:
            return v;
      }
   }

   private static double bounceOut(double v) {
      double n1 = 7.5625;
      double d1 = 2.75;
      if (v < 1.0 / d1) {
         return n1 * v * v;
      } else if (v < 2.0 / d1) {
         double x = v - 1.5 / d1;
         return n1 * x * x + 0.75;
      } else if (v < 2.5 / d1) {
         double x = v - 2.25 / d1;
         return n1 * x * x + 0.9375;
      } else {
         double x = v - 2.625 / d1;
         return n1 * x * x + 0.984375;
      }
   }

   /** 按名称解析运动模式，找不到时返回 {@code fallback}（可为 null）。 */
   public static MotionEase from(String raw, MotionEase fallback) {
      if (raw == null) {
         return fallback;
      }
      String n = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
      if (n.isEmpty()) {
         return fallback;
      }
      switch (n) {
         case "匀速": case "linear": case "line": case "uniform": case "constant":
            return LINEAR;
         case "平滑": case "淡入淡出": case "ease": case "smooth": case "smoothstep":
         case "ease_in_out": case "in_out": case "inout": case "quad_in_out":
            return EASE_IN_OUT;
         case "in": case "ease_in": case "easein": case "quad_in": case "accelerate":
            return EASE_IN;
         case "out": case "ease_out": case "easeout": case "quad_out": case "decelerate":
            return EASE_OUT;
         case "step": case "hold": case "instant": case "jump": case "阶跃":
            return STEP;
         case "弹跳": case "bounce": case "bounce_in_out":
            return BOUNCE_IN_OUT;
         case "回弹": case "back": case "back_in_out":
            return BACK_IN_OUT;
         case "弹性": case "elastic": case "elastic_in_out":
            return ELASTIC_IN_OUT;
         default:
            break;
      }
      try {
         return MotionEase.valueOf(n.toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException ignored) {
         return fallback;
      }
   }

   /** 按名称解析为缓动算子；未知名回退 LINEAR。 */
   public static DoubleUnaryOperator ease(String name) {
      return from(name, MotionEase.LINEAR);
   }
}
