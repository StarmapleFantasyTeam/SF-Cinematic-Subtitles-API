package sfmod.cinematic_subtitles.config;

/**
 * v0.2.5：自定义发光特效 —— 在样式基础 glow（{@code font.glow_*}）之上，
 * 每个字幕 type 可再挂一套可调「颜色 / 半径 / 强度 / 呼吸脉冲」的发光。
 *
 * <p>开启后渲染层会用本配置覆盖绘制时的光晕颜色与半径，并把
 * {@code intensity × 呼吸波形} 作为发光倍率传入；呼吸脉冲按毫秒周期正弦波动，
 * {@code pulse_period} 为 0 表示恒定强度。</p>
 *
 * <pre>
 * "glow_effect": {
 *   "color": "#FFC107", "radius": 7, "intensity": 1.2,
 *   "pulse_period": 1800, "pulse_min": 0.5, "pulse_max": 1.0
 * }
 * </pre>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public class GlowConfig {
   private String color = "#FFFFFF";
   private int radius = 6;
   private double intensity = 1.0;
   /** 呼吸脉冲周期（毫秒）；0 = 不脉冲。 */
   private int pulsePeriod = 0;
   private double pulseMin = 0.4;
   private double pulseMax = 1.0;
   /**
    * v0.2.7 隐藏开关：true 时用旧版「单半径 8 方向等亮重影」，
    * false（默认）用多层描边渐变发光。配置键 {@code glow_effect.old_glow}
    * 或 {@code glow_effect.glow_mode: "old"}。保留旧实现供回归测试。
    */
   private boolean oldGlow = false;

   /** v0.2.7：是否启用旧版重影 glow（隐藏开关，默认 false）。 */
   public boolean isOldGlow() {
      return this.oldGlow;
   }

   public void setOldGlow(boolean oldGlow) {
      this.oldGlow = oldGlow;
   }

   public boolean isEnabled() {
      return this.radius > 0 && this.intensity > 0.0;
   }

   /** 求出 elapsedMillis 时刻的发光倍率（intensity × 呼吸波形）。 */
   public double evaluate(double elapsedMillis) {
      if (this.pulsePeriod <= 0) {
         return this.intensity;
      }
      double phase = (elapsedMillis % (double)this.pulsePeriod) / (double)this.pulsePeriod;
      double wave = 0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0);
      return this.intensity * (this.pulseMin + (this.pulseMax - this.pulseMin) * wave);
   }

   /** 发光颜色解析成带 0xFF alpha 的 ARGB。 */
   public int getColorArgb() {
      return FontConfig.normalizeArgb(FontConfig.parseColor(this.color));
   }

   public String getColor() {
      return this.color;
   }

   public void setColor(String color) {
      this.color = color == null || color.isBlank() ? "#FFFFFF" : color;
   }

   public int getRadius() {
      return this.radius;
   }

   public void setRadius(int radius) {
      this.radius = Math.max(0, radius);
   }

   public double getIntensity() {
      return this.intensity;
   }

   public void setIntensity(double intensity) {
      this.intensity = Math.max(0.0, intensity);
   }

   public int getPulsePeriod() {
      return this.pulsePeriod;
   }

   public void setPulsePeriod(int pulsePeriod) {
      this.pulsePeriod = Math.max(0, pulsePeriod);
   }

   public double getPulseMin() {
      return this.pulseMin;
   }

   public void setPulseMin(double pulseMin) {
      this.pulseMin = Math.max(0.0, Math.min(1.0, pulseMin));
   }

   public double getPulseMax() {
      return this.pulseMax;
   }

   public void setPulseMax(double pulseMax) {
      this.pulseMax = Math.max(0.0, Math.min(1.0, pulseMax));
   }
}
