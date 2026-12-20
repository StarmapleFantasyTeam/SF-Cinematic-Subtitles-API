package sfmod.cinematic_subtitles.config;

/**
 * 字体与颜色配置。
 *
 * <p>v0.2.1 改动：色值解析统一走 {@link #parseColor(String)}，把十六进制先换算成十进制
 * 数值，再规范化成带 0xFF alpha 的 ARGB。这样 {@code 0xffffff} / {@code 16777215} /
 * {@code -1} 都不会再因为 alpha=0（或被当成 -1 哨兵）而变成全透明。</p>
 */
public class FontConfig {
   /**
    * 不透明白色 0xFFFFFFFF。注意它在 Java int 里等于 -1，
    * 因此渲染层绝不能再用 "color == -1" 当作"跳过绘制"的哨兵。
    */
   public static final int OPAQUE_WHITE = 0xFFFFFFFF;

   private FontSource source = FontSource.GAME_NATIVE;
   private String path = "";
   private String fallbackBuiltin = "";
   private int size = 24;
   private String color = "#FFFFFF";
   private String outlineColor = "#000000";
   private int outlineWidth = 0;
   private boolean glow = false;
   private String glowColor = "#FFFFFF";
   private int glowRadius = 4;
   private boolean shadow = false;
   /**
    * v0.2.7 隐藏开关：true 时该字体的 glow 走旧版「单半径 8 方向等亮重影」实现，
    * false（默认）走多层描边渐变发光。保留旧实现仅供快速对比 / 回归测试。
    * 配置键：{@code font.old_glow} 或 {@code font.glow_mode: "old"}。
    */
   private boolean oldGlow = false;

   // ---------------- v1.0.3：字体三项（高清化 / 缺字回退链 / 精调） ----------------

   /** v1.0.3：oversample 默认值——字形按 {@code size × oversample} 光栅化，绘制时缩回，放大特效不糊。 */
   public static final float DEFAULT_OVERSAMPLE = 2.0F;
   /** v1.0.3：oversample 下限（1 = 与 1.0.2 行为一致）。 */
   public static final float MIN_OVERSAMPLE = 1.0F;
   /** v1.0.3：oversample 上限（4 已经 16 倍纹理内存，再高对 CJK 不划算）。 */
   public static final float MAX_OVERSAMPLE = 4.0F;

   /**
    * v1.0.3：字形超采样倍率（配置键 {@code font.oversample}）。
    * 字形纹理按 {@code size × oversample} 光栅化，绘制按 1/oversample 缩回——
    * 版面尺寸不变，仅清晰度提升；配合 shooting star 放大 / 立体化 / bloom 明显更细腻。
    */
   private float oversample = DEFAULT_OVERSAMPLE;
   /**
    * v1.0.3：缺字回退字体列表（配置键 {@code font.fallback_external}，按顺序逐字形回退）。
    * 主字体缺某字形（如英文字体遇中文）时依次尝试列表中的字体文件，
    * 全部缺字再落到游戏原生字体（unifont 覆盖 CJK）。列表可为空。
    */
   private java.util.List<String> fallbackExternal = new java.util.ArrayList<>();
   /** v1.0.3：字形水平微调（配置键 {@code font.shift_x}，GUI 像素；立体化/基线对齐用）。 */
   private float shiftX = 0.0F;
   /** v1.0.3：字形垂直微调（配置键 {@code font.shift_y}，GUI 像素；基线对齐用）。 */
   private float shiftY = 0.0F;

   /** v1.0.3：把 oversample 规范到 {@link #MIN_OVERSAMPLE}..{@link #MAX_OVERSAMPLE}（NaN/负数回默认）。 */
   public static float clampOversample(float value) {
      if (Float.isNaN(value)) {
         return DEFAULT_OVERSAMPLE;
      }
      if (value < MIN_OVERSAMPLE) {
         return value <= 0.0F ? DEFAULT_OVERSAMPLE : MIN_OVERSAMPLE;
      }
      return Math.min(value, MAX_OVERSAMPLE);
   }

   /** v1.0.3：字形超采样倍率。 */
   public float getOversample() {
      return this.oversample;
   }

   /** v1.0.3：设置超采样倍率（自动 clamp 到 1..4）。 */
   public void setOversample(float oversample) {
      this.oversample = clampOversample(oversample);
   }

   /** v1.0.3：缺字回退字体文件列表（不可变快照）。 */
   public java.util.List<String> getFallbackExternal() {
      return java.util.Collections.unmodifiableList(this.fallbackExternal);
   }

   /** v1.0.3：设置缺字回退字体文件列表（null 清空；内部做防御性拷贝）。 */
   public void setFallbackExternal(java.util.List<String> fallbackExternal) {
      this.fallbackExternal = new java.util.ArrayList<>();
      if (fallbackExternal != null) {
         for (String path : fallbackExternal) {
            if (path != null && !path.isBlank()) {
               this.fallbackExternal.add(path.trim());
            }
         }
      }
   }

   /** v1.0.3：字形水平微调（GUI 像素）。 */
   public float getShiftX() {
      return this.shiftX;
   }

   /** v1.0.3：设置字形水平微调（NaN 回 0）。 */
   public void setShiftX(float shiftX) {
      this.shiftX = Float.isNaN(shiftX) ? 0.0F : shiftX;
   }

   /** v1.0.3：字形垂直微调（GUI 像素）。 */
   public float getShiftY() {
      return this.shiftY;
   }

   /** v1.0.3：设置字形垂直微调（NaN 回 0）。 */
   public void setShiftY(float shiftY) {
      this.shiftY = Float.isNaN(shiftY) ? 0.0F : shiftY;
   }

   public FontSource getSource() {
      return this.source;
   }

   public void setSource(FontSource source) {
      this.source = source;
   }

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path == null ? "" : path;
   }

   public String getFallbackBuiltin() {
      return this.fallbackBuiltin;
   }

   public void setFallbackBuiltin(String fallbackBuiltin) {
      this.fallbackBuiltin = fallbackBuiltin == null ? "" : fallbackBuiltin;
   }

   public int getSize() {
      return this.size;
   }

   public void setSize(int size) {
      this.size = size;
   }

   public String getColor() {
      return this.color;
   }

   public void setColor(String color) {
      this.color = color;
   }

   public String getOutlineColor() {
      return this.outlineColor;
   }

   public void setOutlineColor(String outlineColor) {
      this.outlineColor = outlineColor;
   }

   public int getOutlineWidth() {
      return this.outlineWidth;
   }

   public void setOutlineWidth(int outlineWidth) {
      this.outlineWidth = outlineWidth;
   }

   public boolean isGlow() {
      return this.glow;
   }

   public void setGlow(boolean glow) {
      this.glow = glow;
   }

   public String getGlowColor() {
      return this.glowColor;
   }

   public void setGlowColor(String glowColor) {
      this.glowColor = glowColor;
   }

   public int getGlowRadius() {
      return this.glowRadius;
   }

   public void setGlowRadius(int glowRadius) {
      this.glowRadius = glowRadius;
   }

   public boolean isShadow() {
      return this.shadow;
   }

   public void setShadow(boolean shadow) {
      this.shadow = shadow;
   }

   /** v0.2.7：是否启用旧版重影 glow（隐藏开关，默认 false）。 */
   public boolean isOldGlow() {
      return this.oldGlow;
   }

   public void setOldGlow(boolean oldGlow) {
      this.oldGlow = oldGlow;
   }

   public int getColorArgb() {
      return normalizeArgb(parseColor(this.color));
   }

   public int getOutlineColorArgb() {
      return normalizeArgb(parseColor(this.outlineColor));
   }

   public int getGlowColorArgb() {
      return normalizeArgb(parseColor(this.glowColor));
   }

   /**
    * 统一色值解析：把十六进制写法先换算成十进制整数，再规范化成"可见"的 ARGB。
    *
    * <p>支持：</p>
    * <ul>
    *   <li>{@code #RGB} / {@code #RRGGBB} / {@code #AARRGGBB}（8 位按 ARGB 读）；</li>
    *   <li>{@code 0xRRGGBB} / {@code 0xAARRGGBB}；不带前缀的 3/6/8 位纯 hex；</li>
    *   <li>十进制整数：{@code 16777215}(=0xFFFFFF)、{@code 4278190080}(=0xFF000000)、
    *       {@code -1}(=0xFFFFFFFF)、{@code -16777216}(=0xFF000000)；</li>
    *   <li>无法解析时回落到不透明白，而不是返回"透明"。</li>
    * </ul>
    *
    * <p>核心规则：只要高 8 位 alpha 为 0，就自动补 0xFF。
    * 这样 {@code 0xffffff → 16777215 → 0x00FFFFFF → 0xFFFFFFFF}，
    * 不会再出现"白色变透明"。</p>
    */
   public static int parseColor(String raw) {
      if (raw == null) {
         return OPAQUE_WHITE;
      }
      String s = raw.trim();
      if (s.isEmpty()) {
         return OPAQUE_WHITE;
      }

      boolean hexLiteral = s.startsWith("#") || s.startsWith("0x") || s.startsWith("0X");
      String body = s;
      if (body.startsWith("#")) {
         body = body.substring(1);
      }
      if (body.startsWith("0x") || body.startsWith("0X")) {
         body = body.substring(2);
      }
      if (body.isEmpty()) {
         return OPAQUE_WHITE;
      }

      // 十进制写法：配置里直接写 16777215 / -1 这类"已换算好的十进制色值"
      if (!hexLiteral && isDecimalInt(body)) {
         return fromDecimal(body);
      }

      try {
         if (body.length() == 3) {
            int r = Integer.parseInt(body.substring(0, 1), 16) * 17;
            int g = Integer.parseInt(body.substring(1, 2), 16) * 17;
            int b = Integer.parseInt(body.substring(2, 3), 16) * 17;
            return 0xFF000000 | r << 16 | g << 8 | b;
         }
         // 十六进制 -> 十进制数值，再统一补 alpha
         long value = Long.parseLong(body, 16);
         return normalizeArgb((int)value);
      } catch (NumberFormatException var5) {
         return OPAQUE_WHITE;
      }
   }

   /**
    * 把任意 int 位模式规范化成可见的 ARGB：
    * alpha 为 0 时补 0xFF，其余原样返回（包括 0xFFFFFFFF / -1 这种合法的不透明白）。
    */
   public static int normalizeArgb(int raw) {
      long unsigned = raw & 0xFFFFFFFFL;
      long rgb = unsigned & 0xFFFFFFL;
      long alpha = unsigned >>> 24 & 0xFFL;
      if (alpha == 0L) {
         return (int)(0xFF000000L | rgb);
      }
      return (int)unsigned;
   }

   private static boolean isDecimalInt(String s) {
      int start = s.startsWith("-") || s.startsWith("+") ? 1 : 0;
      if (start >= s.length()) {
         return false;
      }
      for (int i = start; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c < '0' || c > '9') {
            return false;
         }
      }
      return true;
   }

   private static int fromDecimal(String s) {
      try {
         return normalizeArgb((int)Long.parseLong(s));
      } catch (NumberFormatException var2) {
         return OPAQUE_WHITE;
      }
   }

   public FontConfig copy() {
      FontConfig c = new FontConfig();
      c.source = this.source;
      c.path = this.path;
      c.fallbackBuiltin = this.fallbackBuiltin;
      c.size = this.size;
      c.color = this.color;
      c.outlineColor = this.outlineColor;
      c.outlineWidth = this.outlineWidth;
      c.glow = this.glow;
      c.glowColor = this.glowColor;
      c.glowRadius = this.glowRadius;
      c.shadow = this.shadow;
      c.oldGlow = this.oldGlow;
      // v1.0.3：字体三项
      c.oversample = this.oversample;
      c.fallbackExternal = new java.util.ArrayList<>(this.fallbackExternal);
      c.shiftX = this.shiftX;
      c.shiftY = this.shiftY;
      return c;
   }
}
