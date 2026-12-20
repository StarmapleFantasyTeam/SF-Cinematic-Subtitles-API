package sfmod.cinematic_subtitles.world3d;

import sfmod.cinematic_subtitles.fontfx.FontEffect;

/**
 * v1.1.1：把 2D 字体特效（shooting star / extrude / glitch / per-char / bloom）
 * 的求值状态适配到 3D 世界渲染的纯 Java 层。
 *
 * <p>设计：{@link FontEffect.State} 里 CPU 路径的像素位移 / 挤出层 / 发光倍率等，
 * 在世界空间里按"世界单位/像素"比例换算成 3D 参数——尤其 extrude 特效的
 * {@code extrudeDepth} 直接映射为 3D 厚度（这正是 shooting star 01 技能 ex 字体
 * "有立体厚度感"的来源）。渲染层读取本对象输出的 {@link Adapted} 完成多层绘制。</p>
 *
 * <p>纯 Java，不依赖 Minecraft / Forge，可脱离游戏独立自检。</p>
 */
public final class WorldTextFxAdapter {
   /** 每像素拖尾位移换算到世界单位的比例（可被 surface 厚度缩放）。 */
   public static final double DEFAULT_PIXEL_TO_WORLD = 0.0006;

   private WorldTextFxAdapter() {
   }

   /** 适配后的 3D 渲染参数。 */
   public static final class Adapted {
      /** 世界空间位移（叠加到坐标上，来自 shooting star 入场划入）。 */
      public final double offsetX, offsetY, offsetZ;
      /** 实际绘制厚度（世界单位）：surface.thickness + fx.extrudeDepth 换算。 */
      public final double thickness;
      /** 厚度侧面颜色（ARGB）：fx.extrudeColor 优先，否则 surface.extrudeColor。 */
      public final int extrudeColor;
      /** 发光倍率（乘到主体亮度）。 */
      public final float glow;
      /** alpha 倍率。 */
      public final float alpha;
      /** 旋转附加（度，叠加到轨道旋转上；来自 per-char / glitch 的整体旋转）。 */
      public final float rotationDeg;
      /** 拖尾副本数量（世界空间用多层半透明副本近似拖尾）。 */
      public final int trailCount;
      /** 每个拖尾副本的世界位移。 */
      public final double trailStepX, trailStepY;
      /** 拖尾首段 alpha。 */
      public final float trailAlpha;
      /** 是否启用（无任何特效且无厚度时为 false，渲染层可走静态快路径）。 */
      public final boolean active;

      public Adapted(double offsetX, double offsetY, double offsetZ, double thickness, int extrudeColor,
                     float glow, float alpha, float rotationDeg, int trailCount,
                     double trailStepX, double trailStepY, float trailAlpha, boolean active) {
         this.offsetX = offsetX;
         this.offsetY = offsetY;
         this.offsetZ = offsetZ;
         this.thickness = thickness;
         this.extrudeColor = extrudeColor;
         this.glow = glow;
         this.alpha = alpha;
         this.rotationDeg = rotationDeg;
         this.trailCount = trailCount;
         this.trailStepX = trailStepX;
         this.trailStepY = trailStepY;
         this.trailAlpha = trailAlpha;
         this.active = active;
      }
   }

   /**
    * 把一条 Surface 及其（可选）特效状态适配成 3D 渲染参数。
    *
    * @param surface 世界字幕（提供基础厚度 / 侧面色 / 像素换算）
    * @param state   特效在当前的求值状态；null = 无特效（仅用 surface 厚度）
    */
   public static Adapted adapt(WorldSurface surface, FontEffect.State state) {
      double pxToWorld = pixelToWorld(surface);
      double thickness = Math.max(0.0, surface.getThickness());
      int sideColor = surface.getExtrudeColor();
      float glow = 1.0F;
      float alpha = 1.0F;
      float rotation = 0.0F;
      double offX = 0.0, offY = 0.0, offZ = 0.0;
      int trailCount = 0;
      double tStepX = 0.0, tStepY = 0.0;
      float tAlpha = 0.0F;
      boolean active = thickness > 0.0;

      if (state != null) {
         active = true;
         // 位移：屏幕像素 → 世界单位（shooting star 划入）
         offX = state.dx * pxToWorld;
         offY = state.dy * pxToWorld;
         // 厚度：extrude 特效的挤出层数 → 世界厚度（shooting star 01 ex 立体感）
         if (state.extrudeDepth > 0.0F) {
            thickness = Math.max(thickness, state.extrudeDepth * pxToWorld * 8.0);
            if (state.extrudeColor != 0) {
               sideColor = state.extrudeColor;
            }
         }
         glow = state.glowMultiplier;
         alpha = state.alpha;
         rotation = state.rotationDeg;
         trailCount = Math.max(0, state.trailCount);
         tStepX = state.trailStepX * pxToWorld;
         tStepY = state.trailStepY * pxToWorld;
         tAlpha = state.trailAlpha;
      }

      return new Adapted(offX, offY, offZ, thickness, sideColor,
         glow, alpha, rotation, trailCount, tStepX, tStepY, tAlpha, active);
   }

   /** 像素→世界比例：厚度越大，拖尾/挤出位移越明显（避免平面字完全无立体反馈）。 */
   private static double pixelToWorld(WorldSurface surface) {
      double base = DEFAULT_PIXEL_TO_WORLD;
      if (surface.getThickness() > 0.0) {
         base *= (1.0 + Math.min(3.0, surface.getThickness() * 4.0));
      }
      return base;
   }
}
