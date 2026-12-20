package sfmod.cinematic_subtitles.render;

import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import sfmod.cinematic_subtitles.fontfx.FontEffect;

/**
 * v1.0.2：字体特效的渲染钩子（MC 侧）——第三方"用 shader 着色器渲染字体特效"的注册口。
 *
 * <p>一个特效类可以同时实现 {@link FontEffect}（CPU 路径：位移 / 拖尾 / 发光求值）
 * 与本接口（GL 路径），一起通过 {@code SubtitleAPI.registerFontEffect} 注册。
 * 渲染层在绘制每一行字幕的前后调用钩子；钩子里可以自由做 GL 操作
 * （{@code RenderSystem.setShader(...)}、自绘 shader quad、后处理 uniforms 等）。</p>
 *
 * <p>钩子拿到的坐标是<b>当前虚拟屏幕</b>内的行包围盒（绑定画幅窗幕布时即窗内坐标，
 * 且渲染已被裁剪在窗内），第三方不必关心幕布细节。</p>
 */
@OnlyIn(Dist.CLIENT)
public interface FontFxRenderHook {
   /** 该行绘制前调用（先于拖尾与主体）。 */
   void beforeLine(Context context);

   /** 该行绘制后调用（晚于拖尾与主体）。 */
   void afterLine(Context context);

   /** 钩子上下文。 */
   final class Context {
      public final GuiGraphics graphics;
      /** 行包围盒（当前虚拟屏幕坐标）。 */
      public final float x;
      public final float y;
      public final float width;
      public final float height;
      /** 行最终 alpha（动画 × 全局 × 特效叠加后）。 */
      public final float alpha;
      /** 该句出现以来的秒数。 */
      public final double ageSeconds;
      /** 字幕表时间轴秒数。 */
      public final double elapsedSeconds;
      /** 特效 customParams（只读）。 */
      public final Map<String, Object> params;

      public Context(
         GuiGraphics graphics, float x, float y, float width, float height,
         float alpha, double ageSeconds, double elapsedSeconds, Map<String, Object> params
      ) {
         this.graphics = graphics;
         this.x = x;
         this.y = y;
         this.width = width;
         this.height = height;
         this.alpha = alpha;
         this.ageSeconds = ageSeconds;
         this.elapsedSeconds = elapsedSeconds;
         this.params = params;
      }
   }
}
