package sfmod.cinematic_subtitles.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfmod.cinematic_subtitles.fontfx.BloomFx;
import sfmod.cinematic_subtitles.fontfx.FontEffect;
import sfmod.cinematic_subtitles.fontfx.GlitchShiftFx;

/**
 * v1.0.2：字体特效的 GLSL 着色器通道（客户端）——shooting star 式
 * "把文字抓进离屏画面再逐像素加工" 的真 GPU 路径。
 *
 * <p>流程：把该行文字（含行内着色 / 样式位）绘制进一张<b>惰性创建</b>的离屏
 * {@link RenderTarget}，然后绑定内置核心着色器 {@code cinematic_subtitles:fontfx_post}
 * （JSON + .vsh + .fsh，随模组发布）把这块画面绘制回主画面：片元里做
 * <b>RGB 色差</b>、<b>横带撕裂</b>、<b>微抖</b>、<b>alpha 闪烁</b>（glitch 参数）
 * 与 <b>8 方向邻域 bloom 加色</b>（bloom 参数）。</p>
 *
 * <p><b>性能与健壮性</b>：</p>
 * <ul>
 *   <li>只对声明了 {@code shaderProgram()} 且当帧激活的特效行执行；无绑定零开销；</li>
 *   <li>离屏缓冲按需创建 / 缩放并跨帧复用，特效未使用时不占显存；</li>
 *   <li>着色器在资源重载事件注册一次；加载失败或渲染抛错时置 {@code broken}，
 *       之后所有特效行自动回落 CPU 路径（GlitchShiftFx/BloomFx 的 CPU state 兜底），
 *       不再尝试 GL，避免每帧刷错误日志。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class FontFxShaderPass {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/FontFxShader");
   /** 内置后处理着色器（同 GlitchShiftFx.SHADER_PROGRAM）。 */
   public static final ResourceLocation PROGRAM = new ResourceLocation("cinematic_subtitles", "fontfx_post");
   /** 文字区外扩留白（像素），给色差 / 撕裂 / bloom 光晕留空间。 */
   private static final float PAD = 24.0F;

   private static ShaderInstance shader;
   private static RenderTarget buffer;
   private static boolean broken = false;

   private FontFxShaderPass() {
   }

   /** 由 ClientSetup 在 RegisterShadersEvent 里调用（MOD 事件，资源重载时重注册）。 */
   public static void registerShader(net.minecraftforge.client.event.RegisterShadersEvent event) {
      shader = null;
      broken = false;
      try {
         event.registerShader(
            new ShaderInstance(event.getResourceProvider(), PROGRAM, DefaultVertexFormat.POSITION_COLOR_TEX),
            instance -> shader = instance
         );
      } catch (Exception e) {
         broken = true;
         LOGGER.error("Failed to load core shader {} ; font fx shader path disabled, CPU fallback in use", PROGRAM, e);
      }
   }

   /** 着色器是否可用（未加载 / 加载失败返回 false，调用方走 CPU 路径）。 */
   public static boolean available() {
      return !broken && shader != null;
   }

   /**
    * 对一行文字执行着色器后处理。
    *
    * @param graphics 主画面 GuiGraphics（pose / 批次）
    * @param painter  行绘制样式（含行内着色与样式位）
    * @param flow     行的「文字 + 图片」流布局（只处理文字段）
    * @param x / y    行包围盒左上角（当前虚拟屏幕坐标）
    * @param width / height 行包围盒尺寸
    * @param alpha    行最终 alpha（动画 × 全局 × 特效叠加后）
    * @param fx       特效实例（决定 uniforms：glitch / bloom 参数）
    * @param state    同帧 CPU 求值状态（glowMultiplier 传入绘制）
    */
   public static void render(
      GuiGraphics graphics, TextPainter.Style painter, InlineImageLayout.Result flow,
      float x, float y, float width, float height, float alpha,
      double ageSeconds, double elapsedSeconds, FontEffect fx, FontEffect.State state
   ) {
      if (broken || alpha <= 0.02F || fx == null) {
         return;
      }
      if (shader == null) {
         // 着色器未注册成功：记一次后禁用，回落 CPU
         broken = true;
         LOGGER.warn("Core shader {} is not registered; font fx shader path disabled, CPU fallback in use", PROGRAM);
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      try {
         run(mc, graphics, painter, flow, x, y, width, height, alpha, ageSeconds, elapsedSeconds, fx, state);
      } catch (Throwable t) {
         broken = true;
         LOGGER.error("Font fx shader pass failed; disabling shader path (CPU fallback)", t);
      }
   }

   private static void run(
      Minecraft mc, GuiGraphics graphics, TextPainter.Style painter, InlineImageLayout.Result flow,
      float x, float y, float width, float height, float alpha,
      double ageSeconds, double elapsedSeconds, FontEffect fx, FontEffect.State state
   ) {
      float guiScale = Math.max(1.0F, (float)mc.getWindow().getGuiScale());
      float regionW = width + PAD * 2.0F;
      float regionH = height + PAD * 2.0F;
      int bufW = Math.max(8, (int)Math.ceil(regionW * guiScale));
      int bufH = Math.max(8, (int)Math.ceil(regionH * guiScale));

      ensureBuffer(bufW, bufH);

      RenderTarget main = mc.getMainRenderTarget();
      Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
      VertexSorting savedSorting = RenderSystem.getVertexSorting();

      // ---- 1) 文字绘制进离屏缓冲 ----
      buffer.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
      buffer.clear(false);
      buffer.bindWrite(true);
      RenderSystem.getModelViewStack().pushPose();
      RenderSystem.getModelViewStack().setIdentity();
      RenderSystem.setProjectionMatrix(
         new Matrix4f().ortho2D(0.0F, regionW, regionH, 0.0F), VertexSorting.ORTHOGRAPHIC_Z);

      GuiGraphics fg = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
      float textY = PAD + (height - 9.0F * painter.pxScale) / 2.0F;
      for (InlineImageLayout.Piece piece : flow.pieces) {
         if (piece.isImage() || piece.text.isEmpty()) {
            continue; // 图片 / GIF 段不进着色器路径（照常画在主画面）
         }
         TextPainter.drawRich(fg, painter, piece.text, PAD + (float)piece.offset, textY, 1.0F, 1.0F, 0.0F);
      }
      mc.renderBuffers().bufferSource().endBatch();

      // ---- 2) 回到主画面，用核心着色器把离屏画面绘制回来 ----
      main.bindWrite(true);
      RenderSystem.getModelViewStack().popPose();
      RenderSystem.setProjectionMatrix(savedProj, savedSorting);

      applyUniforms(fx, state, ageSeconds, elapsedSeconds, bufW, bufH, alpha);
      RenderSystem.setShader(() -> shader);
      RenderSystem.setShaderTexture(0, buffer.getColorTextureId());
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();

      BufferBuilder bb = Tesselator.getInstance().getBuilder();
      bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
      Matrix4f pose = graphics.pose().last().pose();
      float x0 = x - PAD;
      float y0 = y - PAD;
      float x1 = x + width + PAD;
      float y1 = y + height + PAD;
      // uv: (0,0) 左上 → 片元里翻转 v 与离屏缓冲方向对齐
      addQuad(bb, pose, x0, y0, x1, y1, 0.0F, 0.0F, 1.0F, 1.0F, alpha);
      BufferUploader.drawWithShader(bb.end());

      RenderSystem.setShaderTexture(0, 0);
   }

   private static void ensureBuffer(int bufW, int bufH) {
      if (buffer == null) {
         buffer = new com.mojang.blaze3d.pipeline.MainTarget(bufW, bufH);
         buffer.setFilterMode(com.mojang.blaze3d.platform.GlConst.GL_LINEAR);
      } else if (buffer.width < bufW || buffer.height < bufH) {
         buffer.destroyBuffers();
         buffer = new com.mojang.blaze3d.pipeline.MainTarget(bufW, bufH);
         buffer.setFilterMode(com.mojang.blaze3d.platform.GlConst.GL_LINEAR);
      }
   }

   /** 把特效参数写入着色器 uniforms（glitch 与 bloom 共用一个 shader）。 */
   private static void applyUniforms(
      FontEffect fx, FontEffect.State state, double age, double elapsed,
      int bufW, int bufH, float alpha
   ) {
      float burst = 0.0F;
      float chroma = 0.0F;
      float tearPx = 0.0F;
      float tearWindow = 0.07F;
      float jitter = 0.0F;
      float flicker = 0.0F;
      float bloom = 0.0F;
      float bloomRadius = 7.0F;

      if (fx instanceof GlitchShiftFx glitch) {
         burst = (float)glitch.envelopeAt(age);
         chroma = (float)glitch.chroma();
         tearPx = (float)glitch.tearPx();
         tearWindow = (float)glitch.tearWindow();
         jitter = (float)glitch.jitter();
         flicker = (float)glitch.flicker();
      } else if (fx instanceof BloomFx bloomFx) {
         bloom = (float)bloomFx.strength();
         bloomRadius = (float)bloomFx.radius();
         if (state != null) {
            bloom = state.bloomStrength;
            bloomRadius = Math.max(1.0F, state.bloomRadius);
         }
         if (bloomFx.chroma() > 0.0) {
            chroma = (float)bloomFx.chroma();
         }
      }
      if (state != null) {
         chroma = Math.max(chroma, state.chroma);
      }

      ShaderInstance s = shader;
      s.safeGetUniform("Time").set((float)elapsed);
      s.safeGetUniform("InSize").set((float)bufW, (float)bufH);
      s.safeGetUniform("Burst").set(burst);
      s.safeGetUniform("Chroma").set(chroma);
      s.safeGetUniform("TearPx").set(tearPx);
      s.safeGetUniform("TearWindow").set(tearWindow);
      s.safeGetUniform("Jitter").set(jitter);
      s.safeGetUniform("Flicker").set(flicker);
      s.safeGetUniform("Seed").set(Math.abs(fx.id().hashCode() % 977) + 0.5F);
      s.safeGetUniform("BloomStrength").set(bloom * alpha);
      s.safeGetUniform("BloomRadius").set(bloomRadius);
      s.safeGetUniform("AlphaMult").set(alpha);
   }

   private static void addQuad(
      BufferBuilder bb, Matrix4f pose, float x0, float y0, float x1, float y1,
      float u0, float v0, float u1, float v1, float alpha
   ) {
      put(bb, pose, x0, y0, u0, v0, alpha);
      put(bb, pose, x0, y1, u0, v1, alpha);
      put(bb, pose, x1, y1, u1, v1, alpha);
      put(bb, pose, x1, y0, u1, v0, alpha);
   }

   private static void put(BufferBuilder bb, Matrix4f pose, float x, float y, float u, float v, float alpha) {
      Vector3f p = pose.transformPosition(new Vector3f(x, y, 0.0F), new Vector3f());
      bb.vertex(p.x(), p.y(), p.z());
      bb.color(1.0F, 1.0F, 1.0F, alpha);
      bb.uv(u, v);
      bb.endVertex();
   }
}
