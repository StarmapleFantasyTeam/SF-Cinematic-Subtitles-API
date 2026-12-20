package sfmod.cinematic_subtitles.subtitle;

import java.util.ArrayList;
import java.util.List;

public class SubtitleEntry {
   private final double start;
   private final double end;
   private final SubtitleText text;
   private final String typeOverride;
   /** v1.0.0：逐句动画覆盖（动画注册 id）。为空时沿用样式的 entry/exit/idle 动画。 */
   private final String animationOverride;
   /** v1.0.2：逐句幕布白名单（screen id 列表）。null/空 = 沿用类型样式绑定；含 "*" = 强制全屏。 */
   private final List<String> screenBind;
   /** v1.0.2：逐句字体特效覆盖（fontfx 注册 id）。为空时沿用样式的 font_fx。 */
   private final String fontFxOverride;
   /** v1.0.4：fx_font 开关——true 且特效可用时，该句只走特效字（fx 样式渲染）。 */
   private final boolean fxOnly;
   /** v1.0.4：屏幕相对显示坐标 [x,y]（相对屏幕中心的偏移）；null = 默认正中心。 */
   private final int[] pos;
   /** v1.1.0：世界空间投影提示（.sfst world 字段）；null = 普通 2D 字幕。 */
   private final WorldHint worldHint;

   public SubtitleEntry(double start, double end, String text) {
      this(start, end, SubtitleText.literal(text), null, null, null, null);
   }

   public SubtitleEntry(double start, double end, SubtitleText text, String typeOverride) {
      this(start, end, text, typeOverride, null, null, null);
   }

   public SubtitleEntry(double start, double end, SubtitleText text, String typeOverride, String animationOverride) {
      this(start, end, text, typeOverride, animationOverride, null, null);
   }

   public SubtitleEntry(
      double start, double end, SubtitleText text, String typeOverride,
      String animationOverride, List<String> screenBind, String fontFxOverride
   ) {
      this(start, end, text, typeOverride, animationOverride, screenBind, fontFxOverride, false, null, null);
   }

   /** v1.0.4：完整构造（含 fx_font 开关与屏幕相对坐标）。 */
   public SubtitleEntry(
      double start, double end, SubtitleText text, String typeOverride,
      String animationOverride, List<String> screenBind, String fontFxOverride,
      boolean fxOnly, int[] pos
   ) {
      this(start, end, text, typeOverride, animationOverride, screenBind, fontFxOverride, fxOnly, pos, null);
   }

   /** v1.1.0：完整构造（含世界空间投影提示）。 */
   public SubtitleEntry(
      double start, double end, SubtitleText text, String typeOverride,
      String animationOverride, List<String> screenBind, String fontFxOverride,
      boolean fxOnly, int[] pos, WorldHint worldHint
   ) {
      this.start = start;
      this.end = end;
      this.text = text;
      this.typeOverride = typeOverride;
      this.animationOverride = animationOverride == null || animationOverride.isBlank() ? null : animationOverride.trim();
      this.screenBind = normalizeScreens(screenBind);
      this.fontFxOverride = fontFxOverride == null || fontFxOverride.isBlank() ? null : fontFxOverride.trim();
      this.fxOnly = fxOnly;
      this.pos = pos == null || pos.length != 2 ? null : new int[]{pos[0], pos[1]};
      this.worldHint = worldHint;
   }

   private static List<String> normalizeScreens(List<String> screens) {
      if (screens == null || screens.isEmpty()) {
         return null;
      }
      List<String> normalized = new ArrayList<>();
      for (String id : screens) {
         if (id != null && !id.isBlank() && !normalized.contains(id.trim())) {
            normalized.add(id.trim());
         }
      }
      return normalized.isEmpty() ? null : List.copyOf(normalized);
   }

   public double getStart() { return this.start; }
   public double getEnd() { return this.end; }
   public SubtitleText getText() { return this.text; }
   public String getTypeOverride() { return this.typeOverride; }

   /** v1.0.0：逐句动画覆盖 id（可能为 null）。 */
   public String getAnimationOverride() { return this.animationOverride; }

   /** v1.0.2：逐句幕布白名单（可能为 null = 未逐句指定）。 */
   public List<String> getScreenBind() { return this.screenBind; }

   /** v1.0.2：逐句字体特效覆盖 id（可能为 null）。 */
   public String getFontFxOverride() { return this.fontFxOverride; }

   /** v1.0.4：fx_font 开关——true 且特效可用时该句只走特效字。 */
   public boolean isFxOnly() { return this.fxOnly; }

   /** v1.0.4：屏幕相对坐标 [x,y]（相对屏幕中心）；null = 未逐句指定。 */
   public int[] getPos() { return this.pos; }

   /** v1.1.0：世界空间投影提示；null = 普通 2D 字幕。 */
   public WorldHint getWorldHint() { return this.worldHint; }

   public double getDuration() {
      return Math.max(0.0, this.end - this.start);
   }

   public boolean isVisibleAt(double time) {
      return time >= this.start && time <= this.end;
   }

   public SubtitleEntry withTypeOverride(String type) {
      return new SubtitleEntry(this.start, this.end, this.text, type, this.animationOverride, this.screenBind,
         this.fontFxOverride, this.fxOnly, this.pos, this.worldHint);
   }

   public SubtitleEntry withAnimationOverride(String animation) {
      return new SubtitleEntry(this.start, this.end, this.text, this.typeOverride, animation, this.screenBind,
         this.fontFxOverride, this.fxOnly, this.pos, this.worldHint);
   }

   public SubtitleEntry withScreenBind(List<String> screens) {
      return new SubtitleEntry(this.start, this.end, this.text, this.typeOverride, this.animationOverride, screens,
         this.fontFxOverride, this.fxOnly, this.pos, this.worldHint);
   }

   public SubtitleEntry withFontFx(String fxId) {
      return new SubtitleEntry(this.start, this.end, this.text, this.typeOverride, this.animationOverride, this.screenBind,
         fxId, this.fxOnly, this.pos, this.worldHint);
   }

   /** v1.0.4：设置 fx_font 开关与屏幕相对坐标。 */
   public SubtitleEntry withFxPresentation(boolean fxOnly, int[] pos) {
      return new SubtitleEntry(this.start, this.end, this.text, this.typeOverride, this.animationOverride, this.screenBind,
         this.fontFxOverride, fxOnly, pos, this.worldHint);
   }

   /** v1.1.0：设置世界空间投影提示。 */
   public SubtitleEntry withWorldHint(WorldHint hint) {
      return new SubtitleEntry(this.start, this.end, this.text, this.typeOverride, this.animationOverride, this.screenBind,
         this.fontFxOverride, this.fxOnly, this.pos, hint);
   }

   public SubtitleEntry withRange(double newStart, double newEnd) {
      return new SubtitleEntry(newStart, newEnd, this.text, this.typeOverride, this.animationOverride, this.screenBind,
         this.fontFxOverride, this.fxOnly, this.pos, this.worldHint);
   }
}
