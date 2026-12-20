package sfmod.cinematic_subtitles.fontfx;

import java.util.Map;

/**
 * v1.0.2：内置 {@code extrude} 字体立体化特效——shooting star / 电影字幕那种
 * "厚重的立体字" 观感：主体文字后方沿 {@code step_x / step_y} 方向挤出
 * {@code depth} 层颜色副本（由主体色向 {@code extrude_color} 渐暗），营造 3D 厚度。
 *
 * <p>可选 {@code tilt_wave}: 挤出方向随时间轻微摆动（微倾角呼吸，增强立体感）；
 * {@code glow_pulse}: 顶面辉光随时间脉动（配合 glow 样式更像 metal/edge 光）。</p>
 *
 * <p>参数：{@code depth / step_x / step_y / extrude_color / tilt_wave / glow_pulse}</p>
 */
public final class ExtrudeFx implements FontEffect {
   private final String id;
   private final double depth;
   private final double stepX;
   private final double stepY;
   private final int extrudeColor;
   private final double tiltWave;
   private final double glowPulse;
   private final double glowPulseSpeed;
   private final Map<String, Object> customParams;

   public ExtrudeFx(
      String id, double depth, double stepX, double stepY, int extrudeColor,
      double tiltWave, double glowPulse, double glowPulseSpeed, Map<String, Object> customParams
   ) {
      this.id = id;
      this.depth = Math.max(0.0, Math.min(12.0, depth));
      this.stepX = stepX;
      this.stepY = stepY;
      this.extrudeColor = extrudeColor;
      this.tiltWave = Math.max(0.0, tiltWave);
      this.glowPulse = Math.max(0.0, glowPulse);
      this.glowPulseSpeed = Math.max(0.0, glowPulseSpeed);
      this.customParams = customParams == null ? Map.of() : Map.copyOf(customParams);
   }

   /** 预设：经典立体字（右下挤出，暗角）。 */
   public static ExtrudeFx defaults() {
      return new ExtrudeFx("extrude", 3.0, 1.0, 1.0, 0xFF14080C, 0.0, 0.15, 1.2, null);
   }

   /** 预设：BOSS 台词重立体（更深 + 微倾摆 + 辉光脉动）。 */
   public static ExtrudeFx boss() {
      return new ExtrudeFx("extrude_boss", 6.0, 1.2, 1.2, 0xFF1A0508, 2.5, 0.35, 0.8, null);
   }

   @Override
   public String id() {
      return this.id;
   }

   @Override
   public Map<String, Object> customParams() {
      return this.customParams;
   }

   public double depth() {
      return this.depth;
   }

   public double stepX() {
      return this.stepX;
   }

   public double stepY() {
      return this.stepY;
   }

   public int extrudeColor() {
      return this.extrudeColor;
   }

   public double tiltWave() {
      return this.tiltWave;
   }

   public double glowPulse() {
      return this.glowPulse;
   }

   public double glowPulseSpeed() {
      return this.glowPulseSpeed;
   }

   /** 以本特效为基、按参数覆盖派生（JSON {@code extends}）。 */
   public ExtrudeFx overlay(Map<String, Object> overrides) {
      if (overrides == null || overrides.isEmpty()) {
         return this;
      }
      int color = this.extrudeColor;
      Object c = overrides.get("extrude_color");
      if (c != null) {
         color = parseColor(c, this.extrudeColor);
      }
      return new ExtrudeFx(
         this.id,
         GlitchShiftFx.num(overrides, "depth", this.depth),
         GlitchShiftFx.num(overrides, "step_x", this.stepX),
         GlitchShiftFx.num(overrides, "step_y", this.stepY),
         color,
         GlitchShiftFx.num(overrides, "tilt_wave", this.tiltWave),
         GlitchShiftFx.num(overrides, "glow_pulse", this.glowPulse),
         GlitchShiftFx.num(overrides, "glow_pulse_speed", this.glowPulseSpeed),
         this.customParams
      );
   }

   private static int parseColor(Object value, int fallback) {
      if (value instanceof Number n) {
         return (int)n.longValue();
      }
      if (value instanceof String s) {
         String v = s.trim();
         try {
            if (v.startsWith("#")) {
               return 0xFF000000 | (int)(Long.parseLong(v.substring(1), 16) & 0xFFFFFFL);
            }
            return (int)Long.parseLong(v, 16);
         } catch (NumberFormatException ignored) {
            return fallback;
         }
      }
      return fallback;
   }

   @Override
   public State sample(Context context) {
      State state = new State();
      double age = Math.max(0.0, context.ageSeconds);
      state.extrudeDepth = (float)this.depth;
      // 挤出方向随时间轻微摆动（微倾角呼吸）
      if (this.tiltWave > 0.0) {
         double wobble = Math.sin(age * 0.9) * this.tiltWave;
         state.extrudeStepX = (float)(this.stepX + wobble * 0.08);
         state.extrudeStepY = (float)(this.stepY - wobble * 0.08);
      } else {
         state.extrudeStepX = (float)this.stepX;
         state.extrudeStepY = (float)this.stepY;
      }
      state.extrudeColor = this.extrudeColor;
      if (this.glowPulse > 0.0) {
         state.glowMultiplier = (float)(1.0 + this.glowPulse * (0.5 + 0.5 * Math.sin(age * this.glowPulseSpeed * Math.PI * 2.0)));
      }
      return state;
   }
}
