package sfmod.cinematic_subtitles.config;

/**
 * v0.2.5：单个关键帧 —— 某一时刻上「移动 / 缩放 / 旋转 / 渐变」的目标状态。
 *
 * <p>字段使用 {@link Double} 包装：{@code null} 表示该通道<b>不参与动画</b>，
 * 采样时沿用上一个定义过该通道的关键帧值（首个关键帧未定义则取基准值：
 * 位移 0 / 缩放 1 / 旋转 0 / 不透明度 1）。这样每帧可以只写需要变化的通道，
 * 与剪辑软件的关键帧面板一致。</p>
 *
 * <pre>
 * JSON 写法（样式或图片配置里）：
 * "keyframes": [
 *   { "time": 0.0, "dy": 24, "alpha": 0.0, "scale": 0.6, "rotation": -6, "easing": "ease_out" },
 *   { "time": 0.8, "dy": 0,  "alpha": 1.0, "scale": 1.0, "rotation": 0 },
 *   { "time": 3.0, "dx": 14 }
 * ]
 * </pre>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public class Keyframe {
   /** 关键帧时刻（秒），相对元素出现的时刻。 */
   private double time = 0.0;
   /** 水平位移（px，向右为正）。null = 不动。 */
   private Double dx;
   /** 垂直位移（px，向下为正）。null = 不动。 */
   private Double dy;
   /** 等比缩放倍率。null = 1。 */
   private Double scale;
   /** 旋转角度（度，顺时针为正，绕元素中心）。null = 0。 */
   private Double rotationDeg;
   /** 不透明度 0..1。null = 1。 */
   private Double alpha;
   /** 离开本关键帧、前往下一帧的插值曲线。 */
   private Easing easing = Easing.EASE_IN_OUT;

   public double getTime() {
      return this.time;
   }

   public void setTime(double time) {
      this.time = Math.max(0.0, time);
   }

   public Double getDx() {
      return this.dx;
   }

   public void setDx(Double dx) {
      this.dx = dx;
   }

   public Double getDy() {
      return this.dy;
   }

   public void setDy(Double dy) {
      this.dy = dy;
   }

   public Double getScale() {
      return this.scale;
   }

   public void setScale(Double scale) {
      this.scale = scale;
   }

   public Double getRotationDeg() {
      return this.rotationDeg;
   }

   public void setRotationDeg(Double rotationDeg) {
      this.rotationDeg = rotationDeg;
   }

   public Double getAlpha() {
      return this.alpha;
   }

   public void setAlpha(Double alpha) {
      this.alpha = alpha;
   }

   public Easing getEasing() {
      return this.easing;
   }

   public void setEasing(Easing easing) {
      this.easing = easing == null ? Easing.EASE_IN_OUT : easing;
   }

   public void setEasing(String raw) {
      this.easing = Easing.from(raw, Easing.EASE_IN_OUT);
   }
}
