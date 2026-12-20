package sfmod.cinematic_subtitles.config;

import java.util.Locale;
import sfmod.cinematic_subtitles.text.LegacyFormat;

/**
 * 「显示时常驻动画」配置：字幕停留在屏幕上的整个期间持续生效，
 * 与只在出现 / 消失时播放一次的 entry / exit 动画相互独立。
 *
 * <p>v0.2.3 新增，挂在任意字幕 type 的样式 JSON 顶层 {@code idle_animation} 段，
 * 因此每个 type 都可以有自己独立的一套常驻动画。</p>
 *
 * <pre>
 * "idle_animation": {
 *   "preset": "shake",
 *   "params": { "amplitude_x": 2, "amplitude_y": 1, "speed": 6 }
 * }
 * </pre>
 *
 * <p>三种预设：</p>
 * <ul>
 *   <li>{@code shake} —— X/Y 抖动：{@code amplitude_x} / {@code amplitude_y}（像素幅度），
 *       {@code speed}（每秒抖动周期数）；</li>
 *   <li>{@code blink} —— 半透明循环闪烁：{@code period}（一次明暗周期毫秒），
 *       {@code min_alpha}（最低透明度 0..1）；</li>
 *   <li>{@code shimmer} —— 炫光：{@code band_width}（高亮字格宽度）、{@code color}（炫光颜色）、
 *       {@code gap}（两组炫光之间的字格间隔）、{@code speed_tick}（每游戏 tick 前进多少字格）。</li>
 * </ul>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public class IdleAnimationConfig {
   private Preset preset = Preset.NONE;

   // shake
   private float amplitudeX = 2.0F;
   private float amplitudeY = 2.0F;
   private float speed = 6.0F;          // 周期 / 秒

   // blink
   private int period = 1200;           // 毫秒
   private float minAlpha = 0.25F;      // 0..1

   // shimmer
   private int bandWidth = 3;           // 高亮覆盖的字格数
   private String color = "#FFFFFF";    // 炫光颜色
   private int gap = 8;                 // 两组炫光之间的字格数
   private float speedTick = 0.25F;     // 每 tick 前进的字格数

   public enum Preset {
      NONE, SHAKE, BLINK, SHIMMER;

      public static Preset from(String raw, Preset fallback) {
         if (raw == null) {
            return fallback;
         }
         switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "shake": case "jitter": case "tremble": return SHAKE;
            case "blink": case "flash": case "pulse": return BLINK;
            case "shimmer": case "shine": case "glare": case "sweep": return SHIMMER;
            case "none": case "off": case "": return NONE;
            default: return fallback;
         }
      }
   }

   /**
    * 把 JSON {@code params} 里的任意键套用到对应字段（支持常见别名）。
    * 未知键静默忽略，方便以后扩展。
    */
   public IdleAnimationConfig withParam(String key, double value) {
      if (key == null) {
         return this;
      }
      switch (key.trim().toLowerCase(Locale.ROOT)) {
         // ---- shake ----
         case "amplitude_x": case "amp_x": case "ax": case "x": case "shake_x":
            this.amplitudeX = (float)value; break;
         case "amplitude_y": case "amp_y": case "ay": case "y": case "shake_y":
            this.amplitudeY = (float)value; break;
         case "speed": case "shake_speed": case "frequency": case "freq":
            this.speed = (float)value; break;
         // ---- blink ----
         case "period": case "blink_time": case "blink_period": case "duration": case "interval_ms":
            this.period = (int)value; break;
         case "min_alpha": case "min": case "minimum_alpha": case "floor": case "opacity_min":
            this.minAlpha = (float)value; break;
         // ---- shimmer ----
         case "band_width": case "width": case "band": case "char_width": case "band_chars":
            this.bandWidth = (int)value; break;
         case "gap": case "interval": case "shimmer_gap": case "gap_chars": case "space":
            this.gap = (int)value; break;
         case "speed_tick": case "tick_speed": case "shimmer_speed": case "chars_per_tick":
            this.speedTick = (float)value; break;
         default:
            break;
      }
      return this;
   }

   public IdleAnimationConfig withColor(String raw) {
      if (raw != null && !raw.isBlank()) {
         this.color = raw;
      }
      return this;
   }

   /** 炫光颜色解析成带 0xFF alpha 的 ARGB。 */
   public int getColorArgb() {
      return FontConfig.normalizeArgb(FontConfig.parseColor(this.color));
   }

   public boolean isEnabled() {
      return this.preset != Preset.NONE;
   }

   public Preset getPreset() {
      return this.preset;
   }

   public void setPreset(Preset preset) {
      this.preset = preset == null ? Preset.NONE : preset;
   }

   public void setPreset(String raw) {
      this.preset = Preset.from(raw, Preset.NONE);
   }

   public float getAmplitudeX() {
      return this.amplitudeX;
   }

   public void setAmplitudeX(float amplitudeX) {
      this.amplitudeX = amplitudeX;
   }

   public float getAmplitudeY() {
      return this.amplitudeY;
   }

   public void setAmplitudeY(float amplitudeY) {
      this.amplitudeY = amplitudeY;
   }

   public float getSpeed() {
      return this.speed;
   }

   public void setSpeed(float speed) {
      this.speed = speed;
   }

   public int getPeriod() {
      return this.period;
   }

   public void setPeriod(int period) {
      this.period = period;
   }

   public float getMinAlpha() {
      return this.minAlpha;
   }

   public void setMinAlpha(float minAlpha) {
      this.minAlpha = minAlpha;
   }

   public int getBandWidth() {
      return this.bandWidth;
   }

   public void setBandWidth(int bandWidth) {
      this.bandWidth = bandWidth;
   }

   public String getColor() {
      return this.color;
   }

   public void setColor(String color) {
      this.color = color == null ? "#FFFFFF" : color;
   }

   public int getGap() {
      return this.gap;
   }

   public void setGap(int gap) {
      this.gap = gap;
   }

   public float getSpeedTick() {
      return this.speedTick;
   }

   public void setSpeedTick(float speedTick) {
      this.speedTick = speedTick;
   }

   /** 供 API 使用：把 {@code §c} 之类的原版色值也当作普通色值解析。 */
   public static int parseAnyColor(String raw) {
      if (raw == null || raw.isBlank()) {
         return 0xFFFFFFFF;
      }
      String s = raw.trim();
      if (s.length() >= 2 && s.charAt(0) == LegacyFormat.PREFIX) {
         int c = LegacyFormat.colorOf(s.charAt(1));
         if (c != LegacyFormat.NONE) {
            return c;
         }
      }
      return FontConfig.normalizeArgb(FontConfig.parseColor(s));
   }
}
