package sfmod.cinematic_subtitles.config;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * v1.0.1：**独立装饰特效**（{@code decorates}）—— 与字幕动画、字形样式都分离。
 *
 * <p>一条装饰特效 = 一张 PNG / GIF 资源 + 一组运动参数，绑定到字幕后随字幕出现/消失，
 * 在字幕包围盒附近叠加绘制。运动分三类，每类都可独立设置<b>幅度</b>与<b>速度</b>：</p>
 * <ul>
 *   <li><b>move</b> —— 平移：{@code amplitude_x}/{@code amplitude_y}（像素幅度），
 *       {@code speed_x}/{@code speed_y}（周期/秒）；</li>
 *   <li><b>rotate</b> —— 自转：{@code amplitude_deg}（角度幅度，0 = 持续同向旋转），
 *       {@code speed_deg}（周期/秒）；</li>
 *   <li><b>scale</b> —— 呼吸缩放：{@code amplitude_scale}（比例幅度，如 0.15 = ±15%），
 *       {@code speed_scale}（周期/秒）。</li>
 * </ul>
 *
 * <p>资源来源语义与 {@link InlineImage} 一致（AUTO / FILE / RESOURCE）。位置相对字幕包围盒中心，
 * 用锚点 9 宫格 + 偏移定位；尺寸用像素宽高或相对字幕宽高的比例。</p>
 *
 * <p>第三方扩展：{@link #getCustomParams()} 透传任意自有参数，随导出原样写回；
 * {@link #getExtends()} 允许以内置装饰为基底只覆盖少数参数。纯 Java，不依赖 MC / Forge / Gson。</p>
 */
public class DecorationEffect {
   private String id = "";
   private String extendsId = "";
   private String path = "";
   private InlineImage.Source source = InlineImage.Source.AUTO;
   private float width = 32.0F;
   private float height = 32.0F;
   /** true = width/height 按字幕宽高的比例（0..n）解释；false = 像素。 */
   private boolean relativeSize = false;
   private Anchor anchor = Anchor.CENTER;
   private float offsetX = 0.0F;
   private float offsetY = 0.0F;
   private float alpha = 1.0F;
   private double fps = 0.0;
   private boolean front = true; // true = 画在字幕前面

   // move
   private float amplitudeX = 0.0F;
   private float amplitudeY = 6.0F;
   private float speedX = 0.0F;
   private float speedY = 0.6F;
   // rotate
   private float amplitudeDeg = 0.0F;
   private float speedDeg = 0.0F;
   // scale
   private float amplitudeScale = 0.0F;
   private float speedScale = 0.5F;

   private final Map<String, Object> customParams = new LinkedHashMap<>();
   private String sourceLabel = "inline";

   public enum MotionAxis {
      NONE, SINE, TRIANGLE, SAW;

      public static MotionAxis from(String raw, MotionAxis fallback) {
         if (raw == null || raw.isBlank()) {
            return fallback;
         }
         switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "sine": case "sin": case "wave": return SINE;
            case "triangle": case "tri": return TRIANGLE;
            case "saw": case "sawtooth": case "linear": return SAW;
            case "none": case "off": case "static": case "": return NONE;
            default: return fallback;
         }
      }

      /** 把相位 0..1 映射成 -1..1 的波形值（确定性）。 */
      public float wave(float phase01) {
         float p = phase01 - (float)Math.floor(phase01);
         switch (this) {
            case SINE:
               return (float)Math.sin(p * Math.PI * 2.0F);
            case TRIANGLE:
               // 与 sine 同相位：p=0.25 峰值 1，p=0.75 谷值 -1
               return p < 0.25F ? 4.0F * p
                  : (p < 0.75F ? 2.0F - 4.0F * p : 4.0F * p - 4.0F);
            case SAW:
               return 2.0F * p - 1.0F;
            default:
               return 0.0F;
         }
      }
   }

   private MotionAxis moveAxis = MotionAxis.SINE;
   private MotionAxis rotateAxis = MotionAxis.SINE;
   private MotionAxis scaleAxis = MotionAxis.SINE;

   public String getId() {
      return this.id;
   }

   public void setId(String id) {
      this.id = id == null ? "" : id.trim();
   }

   public String getExtends() {
      return this.extendsId;
   }

   public void setExtends(String extendsId) {
      this.extendsId = extendsId == null ? "" : extendsId.trim();
   }

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path == null ? "" : path.trim();
   }

   public InlineImage.Source getSource() {
      return this.source;
   }

   public void setSource(InlineImage.Source source) {
      this.source = source == null ? InlineImage.Source.AUTO : source;
   }

   public float getWidth() {
      return this.width;
   }

   public void setWidth(float width) {
      this.width = width;
   }

   public float getHeight() {
      return this.height;
   }

   public void setHeight(float height) {
      this.height = height;
   }

   public boolean isRelativeSize() {
      return this.relativeSize;
   }

   public void setRelativeSize(boolean relativeSize) {
      this.relativeSize = relativeSize;
   }

   public Anchor getAnchor() {
      return this.anchor;
   }

   public void setAnchor(Anchor anchor) {
      this.anchor = anchor == null ? Anchor.CENTER : anchor;
   }

   public float getOffsetX() {
      return this.offsetX;
   }

   public void setOffsetX(float offsetX) {
      this.offsetX = offsetX;
   }

   public float getOffsetY() {
      return this.offsetY;
   }

   public void setOffsetY(float offsetY) {
      this.offsetY = offsetY;
   }

   public float getAlpha() {
      return this.alpha;
   }

   public void setAlpha(float alpha) {
      this.alpha = clamp01(alpha);
   }

   public double getFps() {
      return this.fps;
   }

   public void setFps(double fps) {
      this.fps = Math.max(0.0, fps);
   }

   public boolean isFront() {
      return this.front;
   }

   public void setFront(boolean front) {
      this.front = front;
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

   public float getSpeedX() {
      return this.speedX;
   }

   public void setSpeedX(float speedX) {
      this.speedX = speedX;
   }

   public float getSpeedY() {
      return this.speedY;
   }

   public void setSpeedY(float speedY) {
      this.speedY = speedY;
   }

   public float getAmplitudeDeg() {
      return this.amplitudeDeg;
   }

   public void setAmplitudeDeg(float amplitudeDeg) {
      this.amplitudeDeg = amplitudeDeg;
   }

   public float getSpeedDeg() {
      return this.speedDeg;
   }

   public void setSpeedDeg(float speedDeg) {
      this.speedDeg = speedDeg;
   }

   public float getAmplitudeScale() {
      return this.amplitudeScale;
   }

   public void setAmplitudeScale(float amplitudeScale) {
      this.amplitudeScale = amplitudeScale;
   }

   public float getSpeedScale() {
      return this.speedScale;
   }

   public void setSpeedScale(float speedScale) {
      this.speedScale = speedScale;
   }

   public MotionAxis getMoveAxis() {
      return this.moveAxis;
   }

   public void setMoveAxis(MotionAxis moveAxis) {
      this.moveAxis = moveAxis == null ? MotionAxis.SINE : moveAxis;
   }

   public MotionAxis getRotateAxis() {
      return this.rotateAxis;
   }

   public void setRotateAxis(MotionAxis rotateAxis) {
      this.rotateAxis = rotateAxis == null ? MotionAxis.SINE : rotateAxis;
   }

   public MotionAxis getScaleAxis() {
      return this.scaleAxis;
   }

   public void setScaleAxis(MotionAxis scaleAxis) {
      this.scaleAxis = scaleAxis == null ? MotionAxis.SINE : scaleAxis;
   }

   public Map<String, Object> getCustomParams() {
      return this.customParams;
   }

   public void setCustomParam(String key, Object value) {
      if (key != null && !key.isBlank()) {
         this.customParams.put(key, value);
      }
   }

   public String getSourceLabel() {
      return this.sourceLabel;
   }

   public void setSourceLabel(String sourceLabel) {
      this.sourceLabel = sourceLabel == null ? "inline" : sourceLabel;
   }

   /** 应用一个 JSON {@code params} 风格的数值键（供 loader 复用）。 */
   public DecorationEffect withParam(String key, double value) {
      if (key == null) {
         return this;
      }
      switch (key.trim().toLowerCase(Locale.ROOT)) {
         case "width": case "w": this.width = (float)value; break;
         case "height": case "h": this.height = (float)value; break;
         case "offset_x": case "ox": this.offsetX = (float)value; break;
         case "offset_y": case "oy": this.offsetY = (float)value; break;
         case "alpha": case "opacity": this.alpha = clamp01((float)value); break;
         case "fps": this.fps = Math.max(0.0, value); break;
         case "amplitude_x": case "amp_x": case "ax": this.amplitudeX = (float)value; break;
         case "amplitude_y": case "amp_y": case "ay": this.amplitudeY = (float)value; break;
         case "speed_x": case "sx": this.speedX = (float)value; break;
         case "speed_y": case "sy": this.speedY = (float)value; break;
         case "amplitude_deg": case "amp_deg": this.amplitudeDeg = (float)value; break;
         case "speed_deg": case "sdeg": this.speedDeg = (float)value; break;
         case "amplitude_scale": case "amp_scale": this.amplitudeScale = (float)value; break;
         case "speed_scale": case "sscale": this.speedScale = (float)value; break;
         default: break;
      }
      return this;
   }

   /** 深拷贝（自定义参数做浅层容器拷贝，值视为不可变配置）。 */
   public DecorationEffect copy() {
      DecorationEffect c = new DecorationEffect();
      c.id = this.id;
      c.extendsId = this.extendsId;
      c.path = this.path;
      c.source = this.source;
      c.width = this.width;
      c.height = this.height;
      c.relativeSize = this.relativeSize;
      c.anchor = this.anchor;
      c.offsetX = this.offsetX;
      c.offsetY = this.offsetY;
      c.alpha = this.alpha;
      c.fps = this.fps;
      c.front = this.front;
      c.amplitudeX = this.amplitudeX;
      c.amplitudeY = this.amplitudeY;
      c.speedX = this.speedX;
      c.speedY = this.speedY;
      c.amplitudeDeg = this.amplitudeDeg;
      c.speedDeg = this.speedDeg;
      c.amplitudeScale = this.amplitudeScale;
      c.speedScale = this.speedScale;
      c.moveAxis = this.moveAxis;
      c.rotateAxis = this.rotateAxis;
      c.scaleAxis = this.scaleAxis;
      c.customParams.putAll(this.customParams);
      c.sourceLabel = this.sourceLabel;
      return c;
   }

   /** 把本装饰叠加到基底之上（本方案非默认字段覆盖基底；这里采用整体替换 + 参数继承的折中：
    * 基底作为起点，本方案显式设定的标量保留——loader 用 withParam 已把本方案的键写入，故只需
    * 用基底补齐「本方案未写入」的字段。实现上以 "custom 中存在风格 key" 判断较脆弱，
    * 因此 overlay 由 loader 在解析阶段通过 ensures 显式调用；此处保留接口供 API 使用）。 */
   public DecorationEffect overlay(DecorationEffect base) {
      if (base == null) {
         return this.copy();
      }
      DecorationEffect out = base.copy();
      out.id = this.id;
      // 本方案字段都以「构造后写入」方式形成，无法逐一判断是否显式设置，
      // 故约定：extends 场景只覆盖运动/资源/位置这三类核心字段，其余沿用基底。
      if (!this.path.isEmpty()) {
         out.path = this.path;
         out.source = this.source;
      }
      if (this.width != 32.0F || this.height != 32.0F || this.relativeSize) {
         out.width = this.width;
         out.height = this.height;
         out.relativeSize = this.relativeSize;
      }
      // alpha 由派生方显式设置（<1 视为有意覆盖），位置 / 锚点 / 层次同步覆盖
      if (this.alpha < 1.0F) {
         out.alpha = this.alpha;
      }
      if (this.offsetX != 0.0F || this.offsetY != 0.0F) {
         out.offsetX = this.offsetX;
         out.offsetY = this.offsetY;
      }
      if (this.anchor != Anchor.CENTER) {
         out.anchor = this.anchor;
      }
      if (this.fps > 0.0) {
         out.fps = this.fps;
      }
      out.front = this.front;
      out.amplitudeX = this.amplitudeX;
      out.amplitudeY = this.amplitudeY;
      out.speedX = this.speedX;
      out.speedY = this.speedY;
      out.amplitudeDeg = this.amplitudeDeg;
      out.speedDeg = this.speedDeg;
      out.amplitudeScale = this.amplitudeScale;
      out.speedScale = this.speedScale;
      out.moveAxis = this.moveAxis;
      out.rotateAxis = this.rotateAxis;
      out.scaleAxis = this.scaleAxis;
      Map<String, Object> merged = new LinkedHashMap<>(base.customParams);
      merged.putAll(this.customParams);
      out.customParams.clear();
      out.customParams.putAll(merged);
      return out;
   }

   private static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
   }
}
