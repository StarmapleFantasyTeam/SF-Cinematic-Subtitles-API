package sfmod.cinematic_subtitles;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfmod.cinematic_subtitles.event.SubtitleTickHandler;

@Mod("cinematic_subtitles")
public class CinematicSubtitles {
   public static final String MODID = "cinematic_subtitles";
   public static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles");

   public CinematicSubtitles() {
      IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
      MinecraftForge.EVENT_BUS.register(new SubtitleTickHandler());
      LOGGER.info("Cinematic Subtitles API initialized.");
   }
}
