package sfmod.cinematic_subtitles.render;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * v1.0.2：字体纹理平滑（shooting star 式"字体放大不锯齿"的等效实现）。
 *
 * <p>原版字体纹理（{@code FontTexture}）上传时使用 NEAREST 过滤，样式层 {@code pxScale}
 * 放大字号后会出现明显锯齿。The Shooting Star 通过 GlyphFilterMixin 在上传时改写过滤参数；
 * 本模组选择<b>零侵入的运行时方案</b>：在渲染线程对已创建的字体纹理重新执行
 * {@code glTexParameteri(GL_LINEAR)}——效果等价（放大平滑、配合发光更透亮），
 * 且不需要 mixin / refmap / 混淆重映射，构建与运行风险为零。</p>
 *
 * <p><b>机制</b>：反射读取 {@code TextureManager.byPath}，扫描名字含 {@code font} 的纹理，
 * 对每个未处理过的 {@link AbstractTexture} 绑定后设置 MIN / MAG 过滤为 LINEAR。
 * 每次字幕渲染入口调用 {@link #ensureSmoothed()}；已处理集合用弱引用持有，
 * 字体资源重载（旧纹理被回收、新纹理创建）后新页面会自动补一次设置。</p>
 *
 * <p><b>性能</b>：扫描本身是 O(已注册纹理数) 的轻量遍历，且只在字幕模组有可见内容时执行；
 * 真正的 GL 参数设置只对每个纹理发生一次。可用 {@link #setEnabled(boolean)} 全局关闭。</p>
 */
@OnlyIn(Dist.CLIENT)
public final class FontSmoothing {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/FontSmoothing");

   private static volatile boolean enabled = true;
   private static volatile boolean failed = false;
   private static Field byPathField;
   private static final Set<AbstractTexture> PROCESSED =
      Collections.newSetFromMap(new WeakHashMap<>());

   private FontSmoothing() {
   }

   /** 全局开关（配置 {@code font.smooth_scaling}；API 亦可切）。 */
   public static void setEnabled(boolean value) {
      enabled = value;
      if (!value) {
         PROCESSED.clear();
      }
   }

   public static boolean enabled() {
      return enabled;
   }

   /**
    * 确保所有已创建的字体纹理为线性过滤。必须在渲染线程调用
    * （SubtitleRenderer 的渲染入口保证这一点）。
    */
   public static void ensureSmoothed() {
      if (!enabled || failed) {
         return;
      }
      Map<ResourceLocation, AbstractTexture> map = byPath();
      if (map == null || map.isEmpty()) {
         return;
      }
      for (Map.Entry<ResourceLocation, AbstractTexture> entry : map.entrySet()) {
         String path = entry.getKey().getPath();
         if (!path.contains("font")) {
            continue;
         }
         AbstractTexture texture = entry.getValue();
         if (texture == null || !PROCESSED.add(texture)) {
            continue;
         }
         applyLinear(texture);
      }
   }

   /** 绑定纹理并把 MIN / MAG 过滤改为 LINEAR（结束后解绑，避免污染后续绑定状态）。 */
   private static void applyLinear(AbstractTexture texture) {
      try {
         int id = texture.getId();
         if (id <= 0) {
            return;
         }
         com.mojang.blaze3d.platform.GlStateManager._bindTexture(id);
         com.mojang.blaze3d.platform.GlStateManager._texParameter(
            org.lwjgl.opengl.GL11.GL_TEXTURE_2D,
            org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER,
            org.lwjgl.opengl.GL11.GL_LINEAR);
         com.mojang.blaze3d.platform.GlStateManager._texParameter(
            org.lwjgl.opengl.GL11.GL_TEXTURE_2D,
            org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER,
            org.lwjgl.opengl.GL11.GL_LINEAR);
         com.mojang.blaze3d.platform.GlStateManager._bindTexture(0);
      } catch (Throwable t) {
         failed = true;
         LOGGER.error("Failed to smooth font texture; font smoothing disabled", t);
      }
   }

   /** 反射读取 TextureManager.byPath（失败置 failed，整体静默停用）。 */
   @SuppressWarnings("unchecked")
   private static Map<ResourceLocation, AbstractTexture> byPath() {
      if (failed) {
         return null;
      }
      try {
         if (byPathField == null) {
            byPathField = net.minecraft.client.renderer.texture.TextureManager.class
               .getDeclaredField("byPath");
            byPathField.setAccessible(true);
         }
         Object map = byPathField.get(net.minecraft.client.Minecraft.getInstance().getTextureManager());
         return (Map<ResourceLocation, AbstractTexture>) map;
      } catch (Throwable t) {
         failed = true;
         LOGGER.warn("TextureManager.byPath unavailable (mapping changed); font smoothing disabled", t);
         return null;
      }
   }
}
