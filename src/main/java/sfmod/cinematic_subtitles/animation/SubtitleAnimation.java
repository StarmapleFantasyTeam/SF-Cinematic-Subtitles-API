package sfmod.cinematic_subtitles.animation;

import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;

public interface SubtitleAnimation {
   AnimationPhase getPhase();

   String getName();

   int getDuration();

   RenderParams apply(float var1, SubtitleEntry var2, String var3, RenderParams var4);

   default RenderParams update(float progress, SubtitleEntry line, String text) {
      RenderParams params = new RenderParams();
      this.apply(progress, line, text, params);
      return params;
   }
}
