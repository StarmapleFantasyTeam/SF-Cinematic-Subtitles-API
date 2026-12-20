package sfmod.cinematic_subtitles.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.render.ClientText;
import sfmod.cinematic_subtitles.render.SubtitleRenderer;
import sfmod.cinematic_subtitles.text.LangTagExpander;

@EventBusSubscriber(
   modid = "cinematic_subtitles",
   bus = Bus.MOD,
   value = {Dist.CLIENT}
)
public class ClientSetup {
   @SubscribeEvent
   public static void onClientSetup(FMLClientSetupEvent event) {
      MinecraftForge.EVENT_BUS.register(new SubtitleRenderer());
      // v1.0.2：安装字体纹理平滑的客户端实现（API 桥接 + 配置默认开启）
      sfmod.cinematic_subtitles.render.FontSmoothingBridge.install(
         sfmod.cinematic_subtitles.render.FontSmoothing::enabled,
         sfmod.cinematic_subtitles.render.FontSmoothing::setEnabled
      );
      event.enqueueWork(() -> {
         StyleConfigLoader.bootstrap();
         StyleConfigLoader.reload();
         // v0.2.6：把原版语言查询注入 {lang:键名} 展开器，再建立多格式字幕库
         LangTagExpander.setDefaultTranslator(ClientText::translate);
         SubtitleLibraryLoader.reload();
      });
   }

   /**
    * v1.0.2：注册内置核心着色器 {@code cinematic_subtitles:fontfx_post}
    * （glitch / bloom 字体特效的 GLSL 通道）。资源重载时会再次触发本事件完成重注册。
    */
   @SubscribeEvent
   public static void onRegisterShaders(net.minecraftforge.client.event.RegisterShadersEvent event) {
      sfmod.cinematic_subtitles.render.FontFxShaderPass.registerShader(event);
   }

   /**
    * v1.0.3：资源重载（F3+T）后失效自定义字体缓存——原生字体 provider 已被原版
    * FontManager 关闭重建，缓存里的 FontSet / 委托列表必须重建。
    */
   @SubscribeEvent
   public static void onRegisterClientReloadListeners(net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
      event.registerReloadListener(
         (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> {
            sfmod.cinematic_subtitles.render.SubtitleFonts.clear();
            // v1.1.0：资源重载时清空世界空间字幕的擦除运行时状态
            sfmod.cinematic_subtitles.render.WorldSpaceRenderer.reset();
         }
      );
   }
}
