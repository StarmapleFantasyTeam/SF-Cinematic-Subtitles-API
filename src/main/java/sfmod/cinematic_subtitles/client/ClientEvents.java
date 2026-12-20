package sfmod.cinematic_subtitles.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import sfmod.cinematic_subtitles.subtitle.SubtitleManager;

@EventBusSubscriber(
   modid = "cinematic_subtitles",
   bus = Bus.FORGE,
   value = {Dist.CLIENT}
)
public class ClientEvents {
   @SubscribeEvent
   public static void onLoggingOut(LoggingOut event) {
      SubtitleManager.get().clear();
   }
}
