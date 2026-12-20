package sfmod.cinematic_subtitles.fontfx;

import java.util.Map;

/**
 * v1.0.2：内置 {@code bloom_pulse} 辉光字体特效——shooting star 那套
 * "字体 bloom 发光" 的可参数化实现。
 *
 * <p><b>shader 模式</b>（推荐）：声明核心着色器 {@code cinematic_subtitles:fontfx_post}，
 * 渲染层把该行文字画进离屏帧缓冲后，GLSL 采样环取 8 方向邻域亮度做<b>真 bloom 加色</b>
 * （光晕外扩 + 亮度叠加），亮度/半径由 uniforms 控制；着色器未加载 / GL 失败时自动回落
 * CPU 路径（仅发光倍率脉动，观感降级但不出错）。</p>
 *
 * <p><b>性能</b>：只对绑定的行生效；FBO 仅在特效激活帧创建/复用，无绑定零开销。</p>
 *
 * <p>参数：{@code strength / radius / pulse / pulse_speed / chroma}</p>
 */
public final class BloomFx implements FontEffect {
   private final String id;
   private final boolean shaderMode;
   private final double strength;
   private final double radius;
   private final double pulse;
   private final double pulseSpeed;
   private final double chroma;
   private final Map<String, Object> customParams;

   public BloomFx(
      String id, boolean shaderMode, double strength, double radius,
      double pulse, double pulseSpeed, double chroma, Map<String, Object> customParams
   ) {
      this.id = id;
      this.shaderMode = shaderMode;
      this.strength = Math.max(0.0, Math.min(3.0, strength));
      this.radius = Math.max(1.0, Math.min(24.0, radius));
      this.pulse = Math.max(0.0, Math.min(1.0, pulse));
      this.pulseSpeed = Math.max(0.0, pulseSpeed);
      this.chroma = Math.max(0.0, chroma);
      this.customParams = customParams == null ? Map.of() : Map.copyOf(customParams);
   }

   /** 预设：标准 bloom 脉动（shader 模式）。 */
   public static BloomFx defaults() {
      return new BloomFx("bloom_pulse", true, 0.9, 7.0, 0.25, 0.8, 0.0, null);
   }

   /** 预设：强 bloom（BOSS 台词 / 标题杀）。 */
   public static BloomFx intense() {
      return new BloomFx("bloom_intense", true, 1.6, 12.0, 0.35, 0.5, 0.8, null);
   }

   @Override
   public String id() {
      return this.id;
   }

   @Override
   public Map<String, Object> customParams() {
      return this.customParams;
   }

   @Override
   public String shaderProgram() {
      return this.shaderMode ? GlitchShiftFx.SHADER_PROGRAM : "";
   }

   public boolean shaderMode() {
      return this.shaderMode;
   }

   public double strength() {
      return this.strength;
   }

   public double radius() {
      return this.radius;
   }

   public double pulse() {
      return this.pulse;
   }

   public double pulseSpeed() {
      return this.pulseSpeed;
   }

   public double chroma() {
      return this.chroma;
   }

   /** 以本特效为基、按参数覆盖派生（JSON {@code extends}）。 */
   public BloomFx overlay(Map<String, Object> overrides) {
      if (overrides == null || overrides.isEmpty()) {
         return this;
      }
      Object mode = overrides.get("mode");
      boolean shader = mode instanceof String s && "shader".equalsIgnoreCase(s);
      return new BloomFx(
         this.id,
         overrides.containsKey("mode") ? shader : this.shaderMode,
         GlitchShiftFx.num(overrides, "strength", this.strength),
         GlitchShiftFx.num(overrides, "radius", this.radius),
         GlitchShiftFx.num(overrides, "pulse", this.pulse),
         GlitchShiftFx.num(overrides, "pulse_speed", this.pulseSpeed),
         GlitchShiftFx.num(overrides, "chroma", this.chroma),
         this.customParams
      );
   }

   @Override
   public State sample(Context context) {
      State state = new State();
      double age = Math.max(0.0, context.ageSeconds);
      double wave = this.pulse > 0.0
         ? 1.0 + this.pulse * (0.5 + 0.5 * Math.sin(age * this.pulseSpeed * Math.PI * 2.0))
         : 1.0;
      state.bloomStrength = (float)(this.strength * wave);
      state.bloomRadius = (float)this.radius;
      state.glowMultiplier = (float)(1.0 + 0.5 * (wave - 1.0) * this.strength);
      if (this.chroma > 0.0) {
         state.chroma = (float)this.chroma;
      }
      return state;
   }
}
