package sfmod.cinematic_subtitles.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.ParticleConfig;

/**
 * v0.2.5：粒子绘制器（渲染层，MC 侧）。
 *
 * <p>粒子状态全部来自 {@link ParticleField} 的确定性模拟，这里只负责：
 * 解析粒子贴图（与字幕图片同一套 {@link ImageTexture}，支持 file / resource / AUTO、
 * 也可以是 GIF——粒子会随时间换帧）、按 tint 上色、加色混合（additive）、
 * spin 自转（绕粒子中心做 pose 旋转）。</p>
 */
@OnlyIn(Dist.CLIENT)
public final class ParticlePainter {
   private ParticlePainter() {
   }

   /**
    * 绘制一批粒子。
    *
    * @param areaX/Y/W/H 生成区域（通常是字幕包围盒或全画面外扩 margin 后的矩形）
    * @param alpha       全局透明度（打断了字幕时会被压低）
    * @param seed        随机种子（来自配置哈希，跨帧稳定）
    */
   public static void draw(
      GuiGraphics graphics, ParticleConfig cfg, double elapsedSeconds,
      float areaX, float areaY, float areaW, float areaH, float alpha, long seed
   ) {
      if (cfg == null || !cfg.isEnabled() || alpha <= 0.01F) {
         return;
      }
      ImageTexture texture = ImageTexture.resolve(cfg.getPath(), cfg.getSource());
      if (!texture.isValid()) {
         return;
      }
      ResourceLocation location = texture.frameAt(elapsedSeconds, 0.0);
      if (location == null) {
         return;
      }
      List<ParticleField.P> particles = ParticleField.simulate(cfg, elapsedSeconds, areaX, areaY, areaW, areaH, seed);
      if (particles.isEmpty()) {
         return;
      }

      int tint = FontConfig.normalizeArgb(FontConfig.parseColor(cfg.getTint()));
      float tr = (tint >> 16 & 0xFF) / 255.0F;
      float tg = (tint >> 8 & 0xFF) / 255.0F;
      float tb = (tint & 0xFF) / 255.0F;
      int texW = texture.width();
      int texH = texture.height();
      boolean additive = cfg.isAdditive();
      boolean spin = Math.abs(cfg.getSpin()) > 0.001;
      if (additive) {
         RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
      }

      for (ParticleField.P p : particles) {
         float a = p.alpha * alpha;
         if (a <= 0.01F || p.size <= 0.5F) {
            continue;
         }
         boolean posed = false;
         if (spin) {
            graphics.pose().pushPose();
            graphics.pose().translate(p.x, p.y, 0.0F);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(p.rotationDeg));
            graphics.pose().translate(-p.x, -p.y, 0.0F);
            posed = true;
         }
         graphics.setColor(tr, tg, tb, Math.min(1.0F, a));
         int half = (int)(p.size / 2.0F);
         graphics.blit(
            location,
            (int)p.x - half,
            (int)p.y - half,
            Math.max(1, (int)p.size),
            Math.max(1, (int)p.size),
            0.0F,
            0.0F,
            texW,
            texH,
            texW,
            texH
         );
         if (posed) {
            graphics.pose().popPose();
         }
      }

      graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
      if (additive) {
         RenderSystem.defaultBlendFunc();
      }
   }
}
