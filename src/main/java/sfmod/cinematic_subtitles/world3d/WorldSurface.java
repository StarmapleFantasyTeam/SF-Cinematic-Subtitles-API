package sfmod.cinematic_subtitles.world3d;

import sfmod.cinematic_subtitles.config.FontConfig;

import java.util.Locale;

/**
 * v1.1.0：世界空间投影面（World Surface）——一条 3D 空间字幕 / 贴花的纯数据模型。
 *
 * <p>一条 Surface 描述"把什么内容、以什么字体样式、绑定在哪个场景元素上、画幅多大、
 * 怎么裁剪缩放、怎么处理遮挡擦除"。纯 Java，不依赖 Minecraft / Forge / Gson，
 * 因此可脱离游戏独立自检。MC 侧的 {@code WorldSpaceRenderer} 读取本对象完成实际绘制。</p>
 *
 * <p>内容类型由 {@link #kind} 区分：TEXT / IMAGE / GIF。图片 / GIF / 文本统一走
 * "贴在某个特定元素上层"的投影语义，具体投影几何由 {@link #placement} 决定。</p>
 */
public final class WorldSurface {
   /** 内容类型。 */
   public enum Kind { TEXT, IMAGE, GIF }

   /** 绑定目标类型。 */
   public enum BindType {
      /** 世界坐标固定点 [x,y,z]。 */
      WORLD,
      /** 实体（按 uuid / 名称匹配）；实体移动时投影跟随。 */
      ENTITY,
      /** 方块坐标 [x,y,z] + 面朝向。 */
      BLOCK,
      /** 假 clientLevel / 纯代码生成的元素（宿主自定义 id）。 */
      ELEMENT
   }

   /** 投影几何（相对于绑定元素的朝向策略）。 */
   public enum Placement {
      /** 始终面向相机（billboard）。 */
      BILLBOARD,
      /** 贴合元素面法线（贴花：贴在方块面 / 实体表面）。 */
      FACE,
      /** 世界坐标轴对齐（固定 yaw/pitch）。 */
      WORLD_ALIGNED
   }

   /** 裁剪模式。 */
   public enum CropMode {
      /** 裁掉超出画幅的部分（保持原尺寸）。 */
      CROP,
      /** 等比缩放完整显示（contain）。 */
      FIT,
      /** 等比拉伸填满画幅（cover）。 */
      FILL
   }

   /** 擦除效果配置。 */
   public static final class Erasure {
      /** 是否启用遮挡擦除。 */
      public final boolean enabled;
      /** 全部擦完后是否删除（停止渲染）；false = 暂态遮挡，离开后重新露出。 */
      public final boolean removeWhenFullyMasked;
      /** 擦除入场动画时长（毫秒），0 = 瞬间。 */
      public final int enterMs;
      /** 擦除退场动画时长（毫秒），0 = 瞬间。 */
      public final int exitMs;

      public Erasure(boolean enabled, boolean removeWhenFullyMasked, int enterMs, int exitMs) {
         this.enabled = enabled;
         this.removeWhenFullyMasked = removeWhenFullyMasked;
         this.enterMs = Math.max(0, enterMs);
         this.exitMs = Math.max(0, exitMs);
      }

      public static Erasure none() {
         return new Erasure(false, false, 0, 0);
      }
   }

   /** 画幅大小 + 缩放配置。 */
   public static final class Frame {
      /** 绑定区域画幅宽（GUI 像素，作为投影目标尺寸基准）。 */
      public final int width;
      /** 绑定区域画幅高。 */
      public final int height;
      /** 裁剪模式。 */
      public final CropMode crop;
      /** 默认 true = 处理后自动缩放填充绑定区域完整屏幕大小。 */
      public final boolean autoFill;
      /**
       * 单独指定的缩放比例（全屏大小的百分比，1.0 = 100% 全屏）。
       * 仅当 {@link #autoFill} 为 false 时生效。
       */
      public final double scalePercent;

      public Frame(int width, int height, CropMode crop, boolean autoFill, double scalePercent) {
         this.width = Math.max(1, width);
         this.height = Math.max(1, height);
         this.crop = crop == null ? CropMode.FIT : crop;
         this.autoFill = autoFill;
         this.scalePercent = scalePercent <= 0.0 ? 1.0 : scalePercent;
      }
   }

   // ---- 身份 / 时间轴 ----
   private final String id;
   private final double start;
   private final double end;

   // ---- 内容 / 样式 ----
   private final Kind kind;
   private final String content;
   private final String styleId;
   private final FontConfig font;

   // ---- 绑定 / 几何 ----
   private final BindType bindType;
   private final String bindId;
   private final double[] bindCoord; // [x,y,z] 或 [x,y,z,face]
   private final Placement placement;
   private final float yawDeg;
   private final float pitchDeg;

   // ---- 画幅 / 擦除 ----
   private final Frame frame;
   private final Erasure erasure;

   /** 持有该字幕的标签集合（用于脚本按标签批量提取/替换）。 */
   private final java.util.List<String> tags;

   // ---- v1.1.1：3D 厚度 / 旋转轴动画 / 字体特效 / 时间轴坐标 ----
   /** 3D 字体厚度（世界单位比例，0 = 平面文字；>0 沿文字法线挤出多层形成立体侧厚）。 */
   private final double thickness;
   /** 厚度侧面颜色（ARGB）。 */
   private final int extrudeColor;
   /** 挂载的字体特效 id（shooting_star / extrude / glitch 等；null = 无特效）。 */
   private final String fxId;
   /** 时间轴 → 世界坐标 + 三轴旋转的运动轨道（null = 静态绑定坐标）。 */
   private final WorldMotionTrack motion;
   /** 自转轴：none / x / y / z / camera。 */
   private final String spinAxis;
   /** 自转速度（度/秒，绕 spinAxis）。 */
   private final double spinDeg;
   /** 自转运动模式（缓动曲线名）：把线性自转相位重新映射成加速/减速；null / 空 = 匀速。 */
   private final String spinEase;
   /** 坐标是否为相对（相对命令触发点 / 相机）：true = 解析时叠加基准坐标。 */
   private final boolean relative;

   private WorldSurface(Builder b) {
      this.id = b.id == null || b.id.isBlank() ? "surface" : b.id.trim();
      this.start = Math.max(0.0, b.start);
      this.end = b.end < this.start ? this.start + 3.0 : b.end;
      this.kind = b.kind == null ? Kind.TEXT : b.kind;
      this.content = b.content == null ? "" : b.content;
      this.styleId = b.styleId;
      this.font = b.font == null ? new FontConfig() : b.font;
      this.bindType = b.bindType == null ? BindType.ELEMENT : b.bindType;
      this.bindId = b.bindId;
      this.bindCoord = b.bindCoord == null ? null : b.bindCoord.clone();
      this.placement = b.placement == null ? Placement.BILLBOARD : b.placement;
      this.yawDeg = b.yawDeg;
      this.pitchDeg = b.pitchDeg;
      this.frame = b.frame == null ? new Frame(1920, 1080, CropMode.FIT, true, 1.0) : b.frame;
      this.erasure = b.erasure == null ? Erasure.none() : b.erasure;
      this.tags = b.tags == null ? java.util.List.of() : java.util.List.copyOf(b.tags);
      this.thickness = Math.max(0.0, b.thickness);
      this.extrudeColor = b.extrudeColor;
      this.fxId = b.fxId;
      this.motion = b.motion;
      this.spinAxis = b.spinAxis == null || b.spinAxis.isBlank() ? "none" : b.spinAxis.trim().toLowerCase(Locale.ROOT);
      this.spinDeg = b.spinDeg;
      this.spinEase = b.spinEase == null || b.spinEase.isBlank() ? null : b.spinEase.trim().toLowerCase(Locale.ROOT);
      this.relative = b.relative;
   }

   public String getId() { return id; }
   public double getStart() { return start; }
   public double getEnd() { return end; }
   public boolean isVisibleAt(double t) { return t >= start && t <= end; }
   public Kind getKind() { return kind; }
   public String getContent() { return content; }
   public String getStyleId() { return styleId; }
   public FontConfig getFont() { return font; }
   public BindType getBindType() { return bindType; }
   public String getBindId() { return bindId; }
   public double[] getBindCoord() { return bindCoord == null ? null : bindCoord.clone(); }
   public Placement getPlacement() { return placement; }
   public float getYawDeg() { return yawDeg; }
   public float getPitchDeg() { return pitchDeg; }
   public Frame getFrame() { return frame; }
   public Erasure getErasure() { return erasure; }
   public java.util.List<String> getTags() { return tags; }

   // ---- v1.1.1 getters ----
   public double getThickness() { return thickness; }
   public int getExtrudeColor() { return extrudeColor; }
   public String getFxId() { return fxId; }
   public WorldMotionTrack getMotion() { return motion; }
   public String getSpinAxis() { return spinAxis; }
   public double getSpinDeg() { return spinDeg; }
   public String getSpinEase() { return spinEase; }
   public boolean isRelative() { return relative; }

   /** 在时间点 t（秒）按运动轨道采样得到世界坐标与旋转；无轨道返回 null（由绑定静态坐标决定）。 */
   public WorldMotionTrack.MotionState motionAt(double t) {
      if (motion == null || motion.isEmpty()) {
         return null;
      }
      return motion.sample(t - start);
   }

   public boolean hasTag(String tag) {
      if (tag == null) {
         return false;
      }
      for (String t : tags) {
         if (tag.equalsIgnoreCase(t)) {
            return true;
         }
      }
      return false;
   }

   public static Builder builder() {
      return new Builder();
   }

   public static final class Builder {
      private String id;
      private double start = 0.0;
      private double end = 3.0;
      private Kind kind = Kind.TEXT;
      private String content = "";
      private String styleId;
      private FontConfig font;
      private BindType bindType = BindType.ELEMENT;
      private String bindId;
      private double[] bindCoord;
      private Placement placement = Placement.BILLBOARD;
      private float yawDeg = 0.0F;
      private float pitchDeg = 0.0F;
      private Frame frame;
      private Erasure erasure;
      private java.util.List<String> tags;
      // v1.1.1
      private double thickness = 0.0;
      private int extrudeColor = 0xFF14080C;
      private String fxId;
      private WorldMotionTrack motion;
      private String spinAxis = "none";
      private double spinDeg = 0.0;
      private String spinEase;
      private boolean relative = false;

      public Builder id(String v) { this.id = v; return this; }
      public Builder time(double s, double e) { this.start = s; this.end = e; return this; }
      public Builder kind(Kind v) { this.kind = v; return this; }
      public Builder text(String v) { this.kind = Kind.TEXT; this.content = v; return this; }
      public Builder image(String v) { this.kind = Kind.IMAGE; this.content = v; return this; }
      public Builder gif(String v) { this.kind = Kind.GIF; this.content = v; return this; }
      public Builder style(String v) { this.styleId = v; return this; }
      public Builder font(FontConfig v) { this.font = v; return this; }

      /** 绑定到世界坐标 [x,y,z]。 */
      public Builder bindWorld(double x, double y, double z) {
         this.bindType = BindType.WORLD;
         this.bindCoord = new double[]{x, y, z};
         return this;
      }

      /** 绑定到方块坐标 + 面朝向。 */
      public Builder bindBlock(double x, double y, double z, int face) {
         this.bindType = BindType.BLOCK;
         this.bindCoord = new double[]{x, y, z, face};
         return this;
      }

      /** 绑定到实体（uuid / 名称）。 */
      public Builder bindEntity(String uuidOrName) {
         this.bindType = BindType.ENTITY;
         this.bindId = uuidOrName;
         return this;
      }

      /** 绑定到代码生成的元素 / 假 clientLevel 元素 id。 */
      public Builder bindElement(String elementId) {
         this.bindType = BindType.ELEMENT;
         this.bindId = elementId;
         return this;
      }

      public Builder placement(Placement v) { this.placement = v; return this; }
      public Builder rotation(float yaw, float pitch) { this.yawDeg = yaw; this.pitchDeg = pitch; return this; }
      public Builder frame(Frame v) { this.frame = v; return this; }
      public Builder erasure(Erasure v) { this.erasure = v; return this; }
      public Builder tags(String... v) {
         this.tags = v == null ? null : java.util.Arrays.asList(v);
         return this;
      }

      /** v1.1.1：3D 厚度（世界单位比例，0 = 平面）。 */
      public Builder thickness(double v) { this.thickness = Math.max(0.0, v); return this; }
      /** v1.1.1：厚度侧面颜色（ARGB）。 */
      public Builder extrudeColor(int v) { this.extrudeColor = v; return this; }
      /** v1.1.1：挂载字体特效 id（shooting_star / extrude / glitch 等）。 */
      public Builder fx(String v) { this.fxId = v; return this; }
      /** v1.1.1：时间轴坐标 + 三轴旋转运动轨道。 */
      public Builder motion(WorldMotionTrack v) { this.motion = v; return this; }
      /** v1.1.1：绕指定轴自转（axis = none/x/y/z/camera，deg = 度每秒）。 */
      public Builder spin(String axis, double deg) { this.spinAxis = axis; this.spinDeg = deg; return this; }
      /** v1.1.1：自转运动模式（缓动曲线名；null / 空 = 匀速）。 */
      public Builder spinEase(String v) { this.spinEase = v; return this; }
      /** v1.1.1：坐标为相对坐标（相对命令触发点 / 相机）。 */
      public Builder relative(boolean v) { this.relative = v; return this; }

      public WorldSurface build() {
         return new WorldSurface(this);
      }
   }

   /** 便捷：默认画幅（全屏，FIT，自动填充）。 */
   public static Frame fullFrame(CropMode crop) {
      return new Frame(1920, 1080, crop, true, 1.0);
   }

   /** 便捷：按全屏百分比缩放的画幅。 */
   public static Frame percentFrame(int w, int h, CropMode crop, double percent) {
      return new Frame(w, h, crop, false, percent);
   }
}
