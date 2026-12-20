package sfmod.cinematic_subtitles.event;

import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import sfmod.cinematic_subtitles.subtitle.SubtitleManager;

public class SubtitleTickHandler {
   @SubscribeEvent
   public void onClientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         SubtitleManager.get().tickAll();
      }
   }
}
