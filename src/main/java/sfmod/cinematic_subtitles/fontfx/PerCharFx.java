package sfmod.cinematic_subtitles.fontfx;

import java.util.Map;

/**
 * v1.0.2：SDF 风格<b>逐字符</b>动画字体特效（参考 shooting star 的单字演出思路）——
 * 每个字符拥有自己的位移 / 缩放 / 旋转 / alpha / 颜色覆盖，实现「单字移动 / 缩放」的
 * 超酷纹理级动画。三种模式：
 *
 * <ul>
 *   <li>{@code slam}（打字机砸落）：逐字按 {@code stagger} 间隔延迟出现，出现瞬间
 *       从 {@code drop_px} 高处落下、从 {@code overshoot} 倍放大回弹到 1，
 *       「砰砰砰」逐字砸出；</li>
 *   <li>{@code wave}（字符波浪）：每个字符按序号相位差做正弦 y 位移 + 微缩放脉动，
 *       常驻循环，适合标题 / 唱词；</li>
 *   <li>{@code scatter}（单字飞散）：出现 {@code hold} 秒后，每个字符按确定性哈希
 *       向四周飞散 + 旋转 + 淡出，在 {@code duration} 秒内散尽（出场前的"崩解"演出）。</li>
 * </ul>
 *
 * <p>纯 Java、确定性哈希；只对绑定的行求值，未绑定时零开销。
 * 参数：{@code mode / stagger / duration / drop_px / overshoot / wave_amplitude_px /
 * wave_speed / wave_char_phase / hold / scatter_px / spin_deg}</p>
 */
public final class PerCharFx implements FontEffect {
   /** 单字动画模式。 */
   public enum Mode { SLAM, WAVE, SCATTER }

   private final String id;
   private final Mode mode;
   private final double stagger;
   private final double duration;
   private final double dropPx;
   private final double overshoot;
   private final double waveAmplitudePx;
   private final double waveSpeed;
   private final double waveCharPhase;
   private final double hold;
   private final double scatterPx;
   private final double spinDeg;
   private final Map<String, Object> customParams;

   public PerCharFx(
      String id, Mode mode, double stagger, double duration, double dropPx, double overshoot,
      double waveAmplitudePx, double waveSpeed, double waveCharPhase,
      double hold, double scatterPx, double spinDeg, Map<String, Object> customParams
   ) {
      this.id = id;
      this.mode = mode == null ? Mode.SLAM : mode;
      this.stagger = Math.max(0.0, stagger);
      this.duration = Math.max(0.01, duration);
      this.dropPx = Math.max(0.0, dropPx);
      this.overshoot = Math.max(1.0, Math.min(4.0, overshoot));
      this.waveAmplitudePx = Math.max(0.0, waveAmplitudePx);
      this.waveSpeed = Math.max(0.0, waveSpeed);
      this.waveCharPhase = Math.max(0.0, waveCharPhase);
      this.hold = Math.max(0.0, hold);
      this.scatterPx = Math.max(0.0, scatterPx);
      this.spinDeg = Math.max(0.0, spinDeg);
      this.customParams = customParams == null ? Map.of() : Map.copyOf(customParams);
   }

   /** 预设：打字机砸落。 */
   public static PerCharFx slam() {
      return new PerCharFx("typewriter_slam", Mode.SLAM, 0.05, 0.4, 16.0, 1.45, 3.0, 0.0, 0.0, 0.0, 0.0, 0.0, null);
   }

   /** 预设：字符波浪（常驻）。 */
   public static PerCharFx wave() {
      return new PerCharFx("glyph_wave", Mode.WAVE, 0.0, 1.0, 0.0, 1.0, 3.5, 2.4, 0.9, 0.0, 0.0, 0.0, null);
   }

   /** 预设：单字崩解飞散（出场演出）。 */
   public static PerCharFx scatter() {
      return new PerCharFx("char_scatter", Mode.SCATTER, 0.0, 1.6, 0.0, 1.0, 0.0, 0.0, 0.0, 1.5, 42.0, 120.0, null);
   }

   @Override
   public String id() {
      return this.id;
   }

   @Override
   public Map<String, Object> customParams() {
      return this.customParams;
   }

   public Mode mode() {
      return this.mode;
   }

   public double stagger() {
      return this.stagger;
   }

   public double duration() {
      return this.duration;
   }

   public double dropPx() {
      return this.dropPx;
   }

   public double overshoot() {
      return this.overshoot;
   }

   public double waveAmplitudePx() {
      return this.waveAmplitudePx;
   }

   public double waveSpeed() {
      return this.waveSpeed;
   }

   public double waveCharPhase() {
      return this.waveCharPhase;
   }

   public double hold() {
      return this.hold;
   }

   public double scatterPx() {
      return this.scatterPx;
   }

   public double spinDeg() {
      return this.spinDeg;
   }

   /** 以本特效为基、按参数覆盖派生（JSON {@code extends}）。 */
   public PerCharFx overlay(Map<String, Object> overrides) {
      if (overrides == null || overrides.isEmpty()) {
         return this;
      }
      Mode newMode = this.mode;
      Object m = overrides.get("mode");
      if (m instanceof String s) {
         try {
            newMode = Mode.valueOf(s.trim().toUpperCase());
         } catch (IllegalArgumentException ignored) {
            // 保持原 mode
         }
      }
      return new PerCharFx(
         this.id,
         newMode,
         GlitchShiftFx.num(overrides, "stagger", this.stagger),
         GlitchShiftFx.num(overrides, "duration", this.duration),
         GlitchShiftFx.num(overrides, "drop_px", this.dropPx),
         GlitchShiftFx.num(overrides, "overshoot", this.overshoot),
         GlitchShiftFx.num(overrides, "wave_amplitude_px", this.waveAmplitudePx),
         GlitchShiftFx.num(overrides, "wave_speed", this.waveSpeed),
         GlitchShiftFx.num(overrides, "wave_char_phase", this.waveCharPhase),
         GlitchShiftFx.num(overrides, "hold", this.hold),
         GlitchShiftFx.num(overrides, "scatter_px", this.scatterPx),
         GlitchShiftFx.num(overrides, "spin_deg", this.spinDeg),
         this.customParams
      );
   }

   @Override
   public State sample(Context context) {
      State state = new State();
      int count = Math.max(1, Math.min(64, context.charCount));
      State.CharState[] chars = new State.CharState[count];
      double age = Math.max(0.0, context.ageSeconds);
      long seed = context.seed;
      boolean anyVisible = false;

      for (int i = 0; i < count; i++) {
         State.CharState cs = new State.CharState();
         switch (this.mode) {
            case SLAM -> {
               double charAge = age - i * this.stagger;
               if (charAge < 0.0) {
                  // 还没轮到：整字隐藏（渲染层按 alpha=0 跳过）
                  cs.alpha = 0.0F;
               } else {
                  double t = Math.min(1.0, charAge / this.duration);
                  // ease-out-back 弹性落地：scale 从 overshoot 收敛回 1
                  double e = 1.0 - (1.0 - t) * (1.0 - t);
                  double back = Math.sin(Math.PI * t) * (this.overshoot - 1.0) * (1.0 - t);
                  cs.scale = (float)(1.0 + (this.overshoot - 1.0) * Math.pow(1.0 - t, 2.0) + back * 0.6);
                  cs.dy = (float)(-(1.0 - e) * this.dropPx);
                  cs.alpha = (float)Math.min(1.0, t * 4.0);
                  anyVisible = true;
               }
            }
            case WAVE -> {
               double phase = age * this.waveSpeed - i * this.waveCharPhase;
               cs.dy = (float)(Math.sin(phase) * this.waveAmplitudePx);
               cs.scale = (float)(1.0 + 0.06 * Math.sin(phase * 1.7));
               anyVisible = true;
            }
            case SCATTER -> {
               double s = Math.min(1.0, Math.max(0.0, (age - this.hold) / this.duration));
               if (s <= 0.0) {
                  anyVisible = true;
               } else {
                  double ax = GlitchShiftFx.hash(seed, i, 101) * 2.0 - 1.0;
                  double ay = GlitchShiftFx.hash(seed, i, 137) * 2.0 - 1.0;
                  double spin = GlitchShiftFx.hash(seed, i, 173) * 2.0 - 1.0;
                  double ease = s * (2.0 - s); // ease-out
                  cs.dx = (float)(ax * this.scatterPx * ease);
                  cs.dy = (float)(ay * this.scatterPx * ease + s * s * 10.0); // 散开时略下坠
                  cs.scale = (float)Math.max(0.0, 1.0 - 0.35 * s);
                  cs.rotationDeg = (float)(spin * this.spinDeg * ease);
                  cs.alpha = (float)Math.max(0.0, 1.0 - s * s);
               }
            }
         }
         chars[i] = cs;
      }
      if (!anyVisible) {
         // 所有字符都不可见：直接返回整行隐藏状态（渲染层跳过绘制，零渲染开销）
         state.alpha = 0.0F;
         state.charStates = chars;
         return state;
      }
      state.charStates = chars;
      return state;
   }
}
