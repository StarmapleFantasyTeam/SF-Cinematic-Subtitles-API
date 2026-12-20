package sfmod.cinematic_subtitles.config;

import java.util.Locale;

/**
 * v0.2.5：字幕周围粒子特效配置。
 *
 * <p>把一张<b>已注册的资源素材</b>（MC 资源定位或外部文件均可，走
 * {@code ImageTexture} 同一套解析）作为粒子贴图，在字幕包围盒向外扩
 * {@code margin} 的区域内持续生成、飘散、消散。既可挂在任意字幕样式的
 * {@code particles} 段（生成区域跟随字幕包围盒），也可挂在 credits 的
 * {@code particles} 段（生成区域为整个画面）。</p>
 *
 * <pre>
 * "particles": {
 *   "path": "resource:cinematic_subtitles:textures/demo_badge.png",
 *   "count": 18, "size": 10, "size_jitter": 0.5,
 *   "lifetime": 2600, "speed": 26, "direction": "up",
 *   "angle_jitter": 30, "gravity": 0, "drift_x": 0,
 *   "alpha": 0.55, "fade_in": 0.15, "fade_out": 0.35,
 *   "spin": 40, "tint": "#FFE082", "additive": true,
 *   "front": false, "margin": 24, "loop": true
 * }
 * </pre>
 *
 * <p>粒子运动本身由 {@code render.ParticleField} 做确定性模拟（同一输入永远同一输出），
 * 纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public class ParticleConfig {
   /** 飘散方向。 */
   public enum Direction {
      UP, DOWN, LEFT, RIGHT,
      /** 从区域中心向外辐射。 */
      OUTWARD,
      /** 自定义角度（{@code angle} 度，0 = 向右，90 = 向下）。 */
      CUSTOM;

      public static Direction from(String raw, Direction fallback) {
         if (raw == null) {
            return fallback;
         }
         switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "up": case "rise": case "float": return UP;
            case "down": case "fall": case "rain": return DOWN;
            case "left": return LEFT;
            case "right": return RIGHT;
            case "outward": case "out": case "radial": case "burst": return OUTWARD;
            case "custom": case "angle": return CUSTOM;
            default: return fallback;
         }
      }
   }

   private String path = "";
   private InlineImage.Source source = InlineImage.Source.AUTO;
   private int count = 24;
   private double size = 4.0;
   private double sizeJitter = 0.4;
   private int lifetime = 2500;
   private double speed = 20.0;
   private Direction direction = Direction.UP;
   private double angle = -90.0;
   private double angleJitter = 30.0;
   private double gravity = 0.0;
   private double driftX = 0.0;
   private double alpha = 1.0;
   private double fadeIn = 0.15;
   private double fadeOut = 0.35;
   private double spin = 0.0;
   private String tint = "#FFFFFF";
   private boolean additive = true;
   private boolean front = false;
   private double margin = 16.0;
   private boolean loop = true;

   public boolean isEnabled() {
      return !this.path.isBlank() && this.count > 0;
   }

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path == null ? "" : path;
   }

   public InlineImage.Source getSource() {
      return this.source;
   }

   public void setSource(InlineImage.Source source) {
      this.source = source == null ? InlineImage.Source.AUTO : source;
   }

   public void setSource(String raw) {
      this.source = InlineImage.Source.from(raw, InlineImage.Source.AUTO);
   }

   public int getCount() {
      return this.count;
   }

   public void setCount(int count) {
      this.count = Math.max(0, count);
   }

   public double getSize() {
      return this.size;
   }

   public void setSize(double size) {
      this.size = Math.max(0.0, size);
   }

   public double getSizeJitter() {
      return this.sizeJitter;
   }

   public void setSizeJitter(double sizeJitter) {
      this.sizeJitter = Math.max(0.0, Math.min(1.0, sizeJitter));
   }

   public int getLifetime() {
      return this.lifetime;
   }

   public void setLifetime(int lifetime) {
      this.lifetime = Math.max(1, lifetime);
   }

   public double getSpeed() {
      return this.speed;
   }

   public void setSpeed(double speed) {
      this.speed = speed;
   }

   public Direction getDirection() {
      return this.direction;
   }

   public void setDirection(Direction direction) {
      this.direction = direction == null ? Direction.UP : direction;
   }

   public double getAngle() {
      return this.angle;
   }

   public void setAngle(double angle) {
      this.angle = angle;
   }

   public double getAngleJitter() {
      return this.angleJitter;
   }

   public void setAngleJitter(double angleJitter) {
      this.angleJitter = Math.abs(angleJitter);
   }

   public double getGravity() {
      return this.gravity;
   }

   public void setGravity(double gravity) {
      this.gravity = gravity;
   }

   public double getDriftX() {
      return this.driftX;
   }

   public void setDriftX(double driftX) {
      this.driftX = driftX;
   }

   public double getAlpha() {
      return this.alpha;
   }

   public void setAlpha(double alpha) {
      this.alpha = Math.max(0.0, Math.min(1.0, alpha));
   }

   public double getFadeIn() {
      return this.fadeIn;
   }

   public void setFadeIn(double fadeIn) {
      this.fadeIn = Math.max(0.0, Math.min(0.9, fadeIn));
   }

   public double getFadeOut() {
      return this.fadeOut;
   }

   public void setFadeOut(double fadeOut) {
      this.fadeOut = Math.max(0.0, Math.min(0.9, fadeOut));
   }

   public double getSpin() {
      return this.spin;
   }

   public void setSpin(double spin) {
      this.spin = spin;
   }

   public String getTint() {
      return this.tint;
   }

   public void setTint(String tint) {
      this.tint = tint == null || tint.isBlank() ? "#FFFFFF" : tint;
   }

   public boolean isAdditive() {
      return this.additive;
   }

   public void setAdditive(boolean additive) {
      this.additive = additive;
   }

   public boolean isFront() {
      return this.front;
   }

   public void setFront(boolean front) {
      this.front = front;
   }

   public double getMargin() {
      return this.margin;
   }

   public void setMargin(double margin) {
      this.margin = Math.max(0.0, margin);
   }

   public boolean isLoop() {
      return this.loop;
   }

   public void setLoop(boolean loop) {
      this.loop = loop;
   }
}
