package sfmod.cinematic_subtitles.fontfx;

import java.util.Map;

/**
 * v1.0.2：内置 {@code glitch_shift} 故障错位字体特效（可参数化）——
 * 为「先驱者 BOSS 系统台词」这类"系统层 / 终端输出"字幕设计。
 *
 * <p>效果 = <b>RGB 色差错位重影</b>（CPU 路径在主体两侧叠加红 / 青分离副本）+
 * <b>周期性故障波</b>：每隔 {@code period} 秒爆发一波 {@code burst} 秒的故障，波内按
 * 确定性哈希触发 {@code tear_count} 次横向撕裂跳位，并叠加持续微抖、alpha 闪烁与发光抬升；
 * 波外只留低强度色差与微抖（可辨识、不糊死）。</p>
 *
 * <p><b>两种模式</b>：</p>
 * <ul>
 *   <li>{@code mode:"cpu"}（默认）：全部由 CPU 求值 + 渲染层叠加副本实现，所有机器可用；</li>
 *   <li>{@code mode:"shader"}：声明核心着色器 {@code cinematic_subtitles:fontfx_post}，
 *       渲染层把该行文字画进离屏帧缓冲，再用 GLSL 逐像素做色差 / 撕裂 / 微抖 / 闪烁，
 *       撕裂可以按<b>横带</b>错位（CPU 做不到的"逐行撕裂"观感）。着色器未加载 / GL 失败时
 *       自动回落 CPU 路径并记一次日志。</li>
 * </ul>
 *
 * <p><b>性能</b>：只对绑定本特效的字幕行求值；无绑定时本类零参与（不建对象、不进渲染）。
 * CPU 求值为确定性哈希（seed + 时间），跨帧稳定、可自检，无真实随机。</p>
 *
 * <p>参数（JSON，均可省略）：{@code period / burst / chroma / tear_px / tear_count /
 * tear_window / jitter / flicker / glow / chroma_alpha / mode}</p>
 */
public final class GlitchShiftFx implements FontEffect {
   /** v1.0.2：内置后处理着色器（同时承载 glitch 与 bloom 参数）。 */
   public static final String SHADER_PROGRAM = "cinematic_subtitles:fontfx_post";

   private final String id;
   private final boolean shaderMode;
   private final double period;
   private final double burst;
   private final double chroma;
   private final double tearPx;
   private final int tearCount;
   private final double tearWindow;
   private final double jitter;
   private final double flicker;
   private final double glow;
   private final double chromaAlpha;
   private final Map<String, Object> customParams;

   public GlitchShiftFx(
      String id, boolean shaderMode, double period, double burst, double chroma,
      double tearPx, int tearCount, double tearWindow, double jitter,
      double flicker, double glow, double chromaAlpha, Map<String, Object> customParams
   ) {
      this.id = id;
      this.shaderMode = shaderMode;
      this.period = Math.max(0.2, period);
      this.burst = Math.max(0.0, Math.min(this.period, burst));
      this.chroma = Math.max(0.0, chroma);
      this.tearPx = Math.max(0.0, tearPx);
      this.tearCount = Math.max(0, Math.min(12, tearCount));
      this.tearWindow = Math.max(0.01, tearWindow);
      this.jitter = Math.max(0.0, jitter);
      this.flicker = Math.max(0.0, Math.min(1.0, flicker));
      this.glow = Math.max(0.0, glow);
      this.chromaAlpha = Math.max(0.0, Math.min(1.0, chromaAlpha));
      this.customParams = customParams == null ? Map.of() : Map.copyOf(customParams);
   }

   /** 预设：标准故障错位（系统行常驻档，CPU）。 */
   public static GlitchShiftFx defaults() {
      return new GlitchShiftFx("glitch_shift", false, 2.2, 0.35, 1.5, 14.0, 3, 0.07, 0.8, 0.2, 1.35, 0.6, null);
   }

   /** 预设：重度崩坏（BOSS 濒死 / 系统崩坏段）。 */
   public static GlitchShiftFx heavy() {
      return new GlitchShiftFx("glitch_shift_heavy", false, 1.1, 0.55, 2.6, 26.0, 5, 0.09, 1.6, 0.3, 1.8, 0.75, null);
   }

   /** 预设：轻微信号干扰（只色差 + 微抖，光敏友好）。 */
   public static GlitchShiftFx mild() {
      return new GlitchShiftFx("glitch_shift_mild", false, 3.0, 0.25, 1.0, 6.0, 2, 0.05, 0.4, 0.1, 1.15, 0.45, null);
   }

   /** 预设：shader 模式标准档（横带撕裂 + 色差 + 微抖，GPU 逐像素）。 */
   public static GlitchShiftFx shaderDefaults() {
      return new GlitchShiftFx("glitch_shift_shader", true, 2.0, 0.35, 2.0, 16.0, 4, 0.08, 1.0, 0.2, 1.4, 0.65, null);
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
      return this.shaderMode ? SHADER_PROGRAM : "";
   }

   public boolean shaderMode() {
      return this.shaderMode;
   }

   public double period() {
      return this.period;
   }

   public double burst() {
      return this.burst;
   }

   public double chroma() {
      return this.chroma;
   }

   public double tearPx() {
      return this.tearPx;
   }

   public int tearCount() {
      return this.tearCount;
   }

   public double tearWindow() {
      return this.tearWindow;
   }

   public double jitter() {
      return this.jitter;
   }

   public double flicker() {
      return this.flicker;
   }

   public double glow() {
      return this.glow;
   }

   public double chromaAlpha() {
      return this.chromaAlpha;
   }

   /** 故障包络：波内 0→1→0 的 smooth 脉冲（shader 模式取 uniform 用）。 */
   public double envelopeAt(double ageSeconds) {
      double phase = Math.max(0.0, ageSeconds) % this.period;
      if (phase >= this.burst || this.burst <= 0.0) {
         return 0.0;
      }
      double t = phase / this.burst;
      return Math.sin(Math.PI * t);
   }

   /** 以本特效为基、按参数覆盖派生（JSON {@code extends}）。 */
   public GlitchShiftFx overlay(Map<String, Object> overrides) {
      if (overrides == null || overrides.isEmpty()) {
         return this;
      }
      Object mode = overrides.get("mode");
      boolean shader = mode instanceof String s && "shader".equalsIgnoreCase(s);
      return new GlitchShiftFx(
         this.id,
         overrides.containsKey("mode") ? shader : this.shaderMode,
         num(overrides, "period", this.period),
         num(overrides, "burst", this.burst),
         num(overrides, "chroma", this.chroma),
         num(overrides, "tear_px", this.tearPx),
         (int)num(overrides, "tear_count", this.tearCount),
         num(overrides, "tear_window", this.tearWindow),
         num(overrides, "jitter", this.jitter),
         num(overrides, "flicker", this.flicker),
         num(overrides, "glow", this.glow),
         num(overrides, "chroma_alpha", this.chromaAlpha),
         this.customParams
      );
   }

   @Override
   public State sample(Context context) {
      State state = new State();
      double age = Math.max(0.0, context.ageSeconds);
      long seed = context.seed;
      double env = this.envelopeAt(age);
      double waveIndex = Math.floor(age / this.period);
      // 微抖：30Hz 确定性哈希，波内全量、波外 35% 残留
      long tick = (long)Math.floor(age * 30.0);
      double jitterScale = 0.35 + 0.65 * env;
      state.dx = (float)((hash(seed, tick, 11) - 0.5) * 2.0 * this.jitter * jitterScale);
      state.dy = (float)((hash(seed, tick, 23) - 0.5) * 2.0 * this.jitter * 0.6 * jitterScale);
      // 撕裂跳位：波内每段 window 窗口期间瞬间横移
      if (this.tearCount > 0) {
         double phase = age % this.period;
         for (int i = 0; i < this.tearCount; i++) {
            double start = this.burst * hash(seed, (long)waveIndex, 31 + i);
            if (phase >= start && phase < start + this.tearWindow) {
               state.dx += (float)((hash(seed, tick * 7 + i, 53 + i) - 0.5) * 2.0 * this.tearPx);
            }
         }
      }
      // alpha 闪烁（波内）
      if (this.flicker > 0.0 && env > 0.0) {
         state.alpha = (float)(1.0 - this.flicker * hash(seed, tick, 71) * env);
      }
      // 发光抬升
      state.glowMultiplier = (float)(1.0 + (this.glow - 1.0) * env);
      // CPU 色差（shader 模式下渲染层不用此字段，但保留给未加载着色器时的回落）
      state.chroma = (float)(this.chroma * jitterScale);
      state.chromaAlpha = (float)this.chromaAlpha;
      return state;
   }

   static double num(Map<String, Object> map, String key, double fallback) {
      Object value = map.get(key);
      if (value instanceof Number n) {
         return n.doubleValue();
      }
      if (value instanceof String s) {
         try {
            return Double.parseDouble(s);
         } catch (NumberFormatException ignored) {
            return fallback;
         }
      }
      return fallback;
   }

   /** 确定性哈希 → [0,1)。 */
   public static double hash(long seed, long a, long b) {
      long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL);
      h ^= h >>> 33;
      h *= 0xFF51AFD7ED558CCDL;
      h ^= h >>> 33;
      h *= 0xC4CEB9FE1A85EC53L;
      h ^= h >>> 33;
      return (h & 0xFFFFFFL) / (double)0xFFFFFFL;
   }
}
