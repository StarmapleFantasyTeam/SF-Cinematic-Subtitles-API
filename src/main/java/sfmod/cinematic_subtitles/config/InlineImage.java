package sfmod.cinematic_subtitles.config;

import java.util.Locale;

/**
 * Credits（片尾字幕）每条正文段可携带的行内图片。
 *
 * <p>v0.2.3 新增。图片<b>参与正文流布局</b>：它会占据一块垂直高度，
 * 下一条正文自动排到图片之外，不会与图片重叠；这一点与 {@link OverlayImage}
 * （绝对定位、不占流）不同。</p>
 *
 * <p>宽高既可以是绝对像素，也可以是<b>游戏画面的比例</b>，例如
 * {@code "30%"}（屏宽 30%）、{@code "0.3"}、{@code "25%h"}（屏高 25%）、
 * {@code "auto"}（按原图宽高比从另一侧推算）。尺寸换算见
 * {@code sfmod.cinematic_subtitles.render.ImageSizing}。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public class InlineImage {
   /**
    * v0.2.4：图片来源类型。用于 {@code {img:file:...}} / {@code {img:resource:...}}
    * 严格区分「外部文件」与「MC 资源包定位」，避免同名歧义。
    * <ul>
    *   <li>{@link #AUTO} —— 默认值，先按外部文件查找，找不到再回落到资源包（兼容旧配置）；</li>
    *   <li>{@link #FILE} —— 只按外部文件路径查找；</li>
    *   <li>{@link #RESOURCE} —— 只按 MC 资源定位（{@code namespace:path} 或本 mod {@code textures/}）查找。</li>
    * </ul>
    */
   public enum Source {
      AUTO, FILE, RESOURCE;

      public static Source from(String raw, Source fallback) {
         if (raw == null) {
            return fallback;
         }
         switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "file": case "disk": case "path": case "local": return FILE;
            case "resource": case "res": case "assets": case "pack": return RESOURCE;
            case "auto": case "": return AUTO;
            default: return fallback;
         }
      }
   }

   /** 显示适配方式。 */
   public enum Fit {
      /** 拉伸到目标框，不保持比例。 */
      STRETCH,
      /** 等比放大并填满目标框，超出部分居中裁剪。 */
      COVER,
      /** 等比缩小到完整放进目标框，可能留白。 */
      CONTAIN,
      /** 按原图像素尺寸显示（仍可用比例缩放）。 */
      NATIVE;

      public static Fit from(String raw, Fit fallback) {
         if (raw == null) {
            return fallback;
         }
         switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "stretch": case "fill": case "scale": case "distort": return STRETCH;
            case "cover": case "crop": case "clip": return COVER;
            case "contain": case "fit": case "letterbox": case "inside": return CONTAIN;
            case "native": case "original": case "pixel": return NATIVE;
            default: return fallback;
         }
      }
   }

   /** 图片相对本条正文文字的位置。 */
   public enum Position {
      AFTER, BEFORE;

      public static Position from(String raw, Position fallback) {
         if (raw == null) {
            return fallback;
         }
         switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "before": case "above": case "top": case "pre": return BEFORE;
            case "after": case "below": case "bottom": case "post": return AFTER;
            default: return fallback;
         }
      }
   }

   private String path = "";
   /** v0.2.4：来源类型，默认 AUTO（文件优先、资源回落）。 */
   private Source source = Source.AUTO;
   private String width = "auto";
   private String height = "auto";
   private String fit = "contain";
   private Anchor align = Anchor.CENTER;
   private Position position = Position.AFTER;
   private int offsetX = 0;
   private int offsetY = 0;
   /** -1 表示沿用 credits 的 line_spacing。 */
   private int spacingAbove = -1;
   private int spacingBelow = -1;
   /** GIF 播放帧率；0 表示使用 GIF 自带的帧延迟。 */
   private double fps = 0.0;
   private float alpha = 1.0F;
   /** v0.2.5：图片自己的关键帧轨道（移动 / 缩放 / 旋转 / 渐变），null = 不做关键帧动画。 */
   private KeyframeTrack keyframes;

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path == null ? "" : path;
   }

   public Source getSource() {
      return this.source;
   }

   public void setSource(Source source) {
      this.source = source == null ? Source.AUTO : source;
   }

   public void setSource(String raw) {
      this.source = Source.from(raw, Source.AUTO);
   }

   public String getWidth() {
      return this.width;
   }

   public void setWidth(String width) {
      this.width = normalizeExpr(width);
   }

   /** 兼容 JSON 数字：整数按 px，0..1 的小数按屏幕比例。 */
   public void setWidth(double value) {
      this.width = value > 0.0 && value < 1.0 ? Double.toString(value) : Integer.toString((int)Math.round(value));
   }

   public String getHeight() {
      return this.height;
   }

   public void setHeight(String height) {
      this.height = normalizeExpr(height);
   }

   public void setHeight(double value) {
      this.height = value > 0.0 && value < 1.0 ? Double.toString(value) : Integer.toString((int)Math.round(value));
   }

   private static String normalizeExpr(String raw) {
      return raw == null || raw.isBlank() ? "auto" : raw.trim();
   }

   public String getFit() {
      return this.fit;
   }

   public void setFit(String fit) {
      this.fit = fit == null ? "contain" : fit;
   }

   public Fit fit() {
      return Fit.from(this.fit, Fit.CONTAIN);
   }

   public Anchor getAlign() {
      return this.align;
   }

   public void setAlign(Anchor align) {
      this.align = align == null ? Anchor.CENTER : align;
   }

   public void setAlign(String raw) {
      this.align = Anchor.from(raw, Anchor.CENTER);
   }

   public Position getPosition() {
      return this.position;
   }

   public void setPosition(Position position) {
      this.position = position == null ? Position.AFTER : position;
   }

   public void setPosition(String raw) {
      this.position = Position.from(raw, Position.AFTER);
   }

   public int getOffsetX() {
      return this.offsetX;
   }

   public void setOffsetX(int offsetX) {
      this.offsetX = offsetX;
   }

   public int getOffsetY() {
      return this.offsetY;
   }

   public void setOffsetY(int offsetY) {
      this.offsetY = offsetY;
   }

   public int getSpacingAbove() {
      return this.spacingAbove;
   }

   public void setSpacingAbove(int spacingAbove) {
      this.spacingAbove = spacingAbove;
   }

   public int getSpacingBelow() {
      return this.spacingBelow;
   }

   public void setSpacingBelow(int spacingBelow) {
      this.spacingBelow = spacingBelow;
   }

   public double getFps() {
      return this.fps;
   }

   public void setFps(double fps) {
      this.fps = fps;
   }

   public float getAlpha() {
      return this.alpha;
   }

   public void setAlpha(float alpha) {
      this.alpha = alpha < 0.0F ? 0.0F : Math.min(1.0F, alpha);
   }

   /** v0.2.5：图片自己的关键帧轨道（可能为 null）。 */
   public KeyframeTrack getKeyframes() {
      return this.keyframes;
   }

   public void setKeyframes(KeyframeTrack keyframes) {
      this.keyframes = keyframes;
   }

   public boolean isBlank() {
      return this.path.isBlank();
   }
}
