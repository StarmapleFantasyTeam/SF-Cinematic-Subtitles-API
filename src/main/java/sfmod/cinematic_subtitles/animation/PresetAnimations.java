package sfmod.cinematic_subtitles.animation;

import java.util.Random;
import sfmod.cinematic_subtitles.config.AnimationConfig;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;

public final class PresetAnimations {
   private PresetAnimations() {
   }

   static float clamp(float p) {
      return p < 0.0F ? 0.0F : Math.min(p, 1.0F);
   }

   static float easeOutCubic(float p) {
      float inv = 1.0F - p;
      return 1.0F - inv * inv * inv;
   }

   static float easeOutBack(float p) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      float inv = p - 1.0F;
      return 1.0F + c3 * inv * inv * inv + c1 * inv * inv;
   }

   public static final class FadeIn implements SubtitleAnimation {
      private final int duration;

      public FadeIn(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "fade_in";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         out.alpha = out.alpha * PresetAnimations.clamp(progress);
         return out;
      }
   }

   public static final class FadeOut implements SubtitleAnimation {
      private final int duration;

      public FadeOut(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.EXIT;
      }

      @Override
      public String getName() {
         return "fade_out";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         out.alpha = out.alpha * (1.0F - PresetAnimations.clamp(progress));
         return out;
      }
   }

   public static final class FadeUp implements SubtitleAnimation {
      private final int duration;
      private final float distance;

      public FadeUp(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
         this.distance = (float)cfg.param("distance", 16.0);
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "fade_up";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         float p = PresetAnimations.clamp(progress);
         out.alpha *= p;
         out.offsetY = out.offsetY + this.distance * (1.0F - PresetAnimations.easeOutCubic(p));
         return out;
      }
   }

   public static final class Glitch implements SubtitleAnimation {
      private final int duration;
      private final float amplitude;

      public Glitch(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
         this.amplitude = (float)cfg.param("amplitude", 4.0);
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "glitch";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         float p = PresetAnimations.clamp(progress);
         float decay = 1.0F - p;
         long seed = (long)(line.getStart() * 1000.0) ^ (long)(p * 24.0F);
         Random random = new Random(seed);
         out.offsetX = out.offsetX + (random.nextFloat() - 0.5F) * 2.0F * this.amplitude * decay;
         out.offsetY = out.offsetY + (random.nextFloat() - 0.5F) * this.amplitude * decay;
         if (random.nextFloat() < 0.18F * decay) {
            out.alpha *= 0.55F;
         }

         out.seed = seed;
         return out;
      }
   }

   public static final class NeonFlicker implements SubtitleAnimation {
      private final int duration;
      private final int flickerCount;
      private final float stableBrightness;

      public NeonFlicker(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
         this.flickerCount = (int)cfg.param("flicker_count", 3.0);
         this.stableBrightness = (float)cfg.param("stable_brightness", 1.0);
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "neon_flicker";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         float p = PresetAnimations.clamp(progress);
         float brightness;
         if (p >= 0.999F) {
            brightness = this.stableBrightness;
         } else {
            int steps = Math.max(2, this.flickerCount * 4);
            int step = (int)Math.floor((double)(p * (float)steps));
            brightness = step % 2 == 0 ? 0.22F : this.stableBrightness;
            brightness *= 0.6F + 0.4F * p;
         }

         out.alpha = out.alpha * Math.min(1.0F, brightness);
         out.glowMultiplier *= 0.5F + brightness * 0.9F;
         return out;
      }
   }

   public static final class ParticleDissolve implements SubtitleAnimation {
      private final int duration;

      public ParticleDissolve(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.EXIT;
      }

      @Override
      public String getName() {
         return "particle_dissolve";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         float p = PresetAnimations.clamp(progress);
         out.alpha *= 1.0F - p;
         out.dissolve = Math.max(out.dissolve, p);
         out.offsetY += -10.0F * p;
         return out;
      }
   }

   public static final class ScalePop implements SubtitleAnimation {
      private final int duration;

      public ScalePop(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "scale_pop";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         float p = PresetAnimations.clamp(progress);
         out.alpha = out.alpha * Math.min(1.0F, p * 3.0F);
         out.scale = out.scale * (0.65F + 0.35F * PresetAnimations.easeOutBack(p));
         return out;
      }
   }

   /**
    * v1.0.1：渐显模糊入场——从「模糊 + 半透明」平滑收敛到「清晰 + 全不透明」。
    * strength 随进度由 1 → 0，正好被 {@code AnimationEnvelope} 的末端收敛继续拉平，无跳变。
    */
   public static final class BlurReveal implements SubtitleAnimation {
      private final int duration;
      private final float radius;

      public BlurReveal(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
         this.radius = (float)cfg.param("radius", 4.0);
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "blur_in";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         float p = PresetAnimations.clamp(progress);
         float inv = 1.0F - p;
         out.alpha *= PresetAnimations.easeOutCubic(p);  // 渐显
         out.blur = Math.max(out.blur, inv);             // 模糊 1 → 0
         out.blurRadius = Math.max(out.blurRadius, this.radius);
         return out;
      }
   }

   /** v1.0.1：模糊渐隐出场——从「清晰」平滑过渡到「模糊 + 透明」，终点 alpha=0、blur=1 保持不回弹。 */
   public static final class BlurFadeOut implements SubtitleAnimation {
      private final int duration;
      private final float radius;

      public BlurFadeOut(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
         this.radius = (float)cfg.param("radius", 4.0);
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.EXIT;
      }

      @Override
      public String getName() {
         return "blur_fade_out";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         float p = PresetAnimations.clamp(progress);
         out.alpha *= 1.0F - p;                          // 渐隐
         out.blur = Math.max(out.blur, p);               // 模糊 0 → 1
         out.blurRadius = Math.max(out.blurRadius, this.radius);
         out.offsetY += 2.0F * p;
         return out;
      }
   }

   public static final class Typewriter implements SubtitleAnimation {
      private final int duration;

      public Typewriter(AnimationConfig cfg) {
         this.duration = cfg.getDuration();
      }

      @Override
      public AnimationPhase getPhase() {
         return AnimationPhase.ENTRY;
      }

      @Override
      public String getName() {
         return "typewriter";
      }

      @Override
      public int getDuration() {
         return this.duration;
      }

      @Override
      public RenderParams apply(float progress, SubtitleEntry line, String text, RenderParams out) {
         int total = text == null ? 0 : text.codePointCount(0, text.length());
         float p = PresetAnimations.clamp(progress);
         if (p >= 1.0F) {
            out.visibleChars = total;
         } else {
            out.visibleChars = Math.min(out.visibleChars, (int)Math.ceil((double)((float)total * p)));
         }

         return out;
      }
   }
}
