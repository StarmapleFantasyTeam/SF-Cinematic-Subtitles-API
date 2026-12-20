package sfmod.cinematic_subtitles.fontfx;

import java.util.Map;

/**
 * v1.0.2：内置 {@code shooting_star} 流星字体特效（可参数化）。
 *
 * <p>整行字幕化作一颗流星，沿指定角度从屏幕外划入原位：入场段沿运动方向带
 * 「多段递减亮度的拖尾 + 头部强发光」，划入完成后拖尾在收尾窗内自然熄灭，
 * 转为轻微的发光呼吸（余辉）。与任意入场 / 出场动画叠加。</p>
 *
 * <p>参数（JSON {@code fontfx/*.json} 或第三方构造可调）：</p>
 * <pre>
 * angle_deg      运动方向角（屏幕坐标，0=右、90=下；-35 = 从右上向左下划入）
 * distance_px    入场总距离（默认 160）
 * duration       划入时长（秒，默认 0.6）
 * trail_px       拖尾总长（像素，默认 90）
 * trail_segments 拖尾段数（默认 6）
 * trail_alpha    第一段拖尾亮度（默认 0.6）
 * trail_falloff  拖尾逐段衰减（默认 0.55）
 * tail_fade      到位后拖尾熄灭时长（秒，默认 0.4）
 * glow           头部发光倍率（默认 1.8）
 * glow_pulse     余辉呼吸幅度（默认 0.15）
 * glow_pulse_speed 呼吸速度（周期/秒，默认 0.8）
 * </pre>
 *
 * <p>纯 Java，不依赖 MC / Forge / Gson。</p>
 */
public final class ShootingStarFx implements FontEffect {
   private final String id;
   private final double angleDeg;
   private final double distancePx;
   private final double duration;
   private final double trailPx;
   private final int trailSegments;
   private final double trailAlpha;
   private final double trailFalloff;
   private final double tailFade;
   private final double glow;
   private final double glowPulse;
   private final double glowPulseSpeed;
   private final Map<String, Object> customParams;

   public ShootingStarFx(
      String id, double angleDeg, double distancePx, double duration,
      double trailPx, int trailSegments, double trailAlpha, double trailFalloff, double tailFade,
      double glow, double glowPulse, double glowPulseSpeed, Map<String, Object> customParams
   ) {
      this.id = id;
      this.angleDeg = angleDeg;
      this.distancePx = Math.max(0.0, distancePx);
      this.duration = Math.max(0.05, duration);
      this.trailPx = Math.max(0.0, trailPx);
      this.trailSegments = Math.max(0, trailSegments);
      this.trailAlpha = Math.max(0.0, Math.min(1.0, trailAlpha));
      this.trailFalloff = Math.max(0.0, Math.min(1.0, trailFalloff));
      this.tailFade = Math.max(0.0, tailFade);
      this.glow = Math.max(0.0, glow);
      this.glowPulse = Math.max(0.0, glowPulse);
      this.glowPulseSpeed = Math.max(0.0, glowPulseSpeed);
      this.customParams = customParams == null ? Map.of() : Map.copyOf(customParams);
   }

   /** 预设：默认流星（右上 → 左下划入）。 */
   public static ShootingStarFx defaults() {
      return new ShootingStarFx("shooting_star", -35.0, 160.0, 0.6, 90.0, 6, 0.6, 0.55, 0.4, 1.8, 0.15, 0.8, null);
   }

   /** 预设：金色大流星（更长拖尾，适合章节标题卡）。 */
   public static ShootingStarFx golden() {
      return new ShootingStarFx("shooting_star_gold", -20.0, 240.0, 0.9, 150.0, 8, 0.7, 0.6, 0.6, 2.2, 0.2, 0.6, null);
   }

   /** 预设：垂直坠落（字像星雨一样砸下来）。 */
   public static ShootingStarFx vertical() {
      return new ShootingStarFx("star_rain", 90.0, 180.0, 0.7, 110.0, 7, 0.55, 0.5, 0.45, 1.6, 0.12, 1.0, null);
   }

   @Override
   public String id() {
      return this.id;
   }

   /** 参数读取（JSON extends 继承用）。 */
   public double angleDeg() {
      return this.angleDeg;
   }

   public double distancePx() {
      return this.distancePx;
   }

   public double duration() {
      return this.duration;
   }

   public double trailPx() {
      return this.trailPx;
   }

   public int trailSegments() {
      return this.trailSegments;
   }

   public double trailAlpha() {
      return this.trailAlpha;
   }

   public double trailFalloff() {
      return this.trailFalloff;
   }

   public double tailFade() {
      return this.tailFade;
   }

   public double glow() {
      return this.glow;
   }

   public double glowPulse() {
      return this.glowPulse;
   }

   public double glowPulseSpeed() {
      return this.glowPulseSpeed;
   }

   /**
    * 以本特效为基、按参数覆盖派生新特效（JSON {@code extends} 用）。
    * 未知键忽略；值为 Number 才生效。
    */
   public ShootingStarFx overlay(Map<String, Object> overrides) {
      if (overrides == null || overrides.isEmpty()) {
         return this;
      }
      return new ShootingStarFx(
         this.id,
         num(overrides, "angle_deg", this.angleDeg),
         num(overrides, "distance_px", this.distancePx),
         num(overrides, "duration", this.duration),
         num(overrides, "trail_px", this.trailPx),
         (int)num(overrides, "trail_segments", this.trailSegments),
         num(overrides, "trail_alpha", this.trailAlpha),
         num(overrides, "trail_falloff", this.trailFalloff),
         num(overrides, "tail_fade", this.tailFade),
         num(overrides, "glow", this.glow),
         num(overrides, "glow_pulse", this.glowPulse),
         num(overrides, "glow_pulse_speed", this.glowPulseSpeed),
         this.customParams
      );
   }

   private static double num(Map<String, Object> map, String key, double fallback) {
      Object value = map.get(key);
      return value instanceof Number number ? number.doubleValue() : fallback;
   }

   @Override
   public Map<String, Object> customParams() {
      return this.customParams;
   }

   @Override
   public State sample(Context context) {
      State state = new State();
      double age = Math.max(0.0, context.ageSeconds);
      double angle = Math.toRadians(this.angleDeg);
      double cos = Math.cos(angle);
      double sin = Math.sin(angle);

      // 入场：ease-out cubic 划入，残余位移随进度收敛到 0
      double progress = Math.min(1.0, age / this.duration);
      double ease = 1.0 - Math.pow(1.0 - progress, 3.0);
      double residual = this.distancePx * (1.0 - ease);
      state.dx = (float)(cos * residual);
      state.dy = (float)(sin * residual);

      // 拖尾：入场段最强（流星在飞），到位后按 tailFade 收尾窗熄灭
      double tail = age < this.duration
         ? 1.0
         : Math.max(0.0, 1.0 - (age - this.duration) / Math.max(0.01, this.tailFade));
      state.trailCount = tail > 0.004 ? this.trailSegments : 0;
      if (state.trailCount > 0) {
         double step = this.trailPx / Math.max(1, this.trailSegments);
         state.trailStepX = (float)(-cos * step);
         state.trailStepY = (float)(-sin * step);
         state.trailAlpha = (float)(this.trailAlpha * tail);
         state.trailFalloff = (float)this.trailFalloff;
         state.trailGlow = 0.6F;
      }

      // 发光：头部更亮 + 常驻余辉呼吸（飞行段呼吸更强）
      double pulse = this.glowPulse * (0.35 + 0.65 * (1.0 - progress));
      double breath = 1.0 + pulse * Math.sin(age * Math.PI * 2.0 * Math.max(0.01, this.glowPulseSpeed));
      state.glowMultiplier = (float)Math.max(0.0, this.glow * breath);
      return state;
   }
}
