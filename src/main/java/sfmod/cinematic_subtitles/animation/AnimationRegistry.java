package sfmod.cinematic_subtitles.animation;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import sfmod.cinematic_subtitles.config.AnimationConfig;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;

public final class AnimationRegistry {
   private static final Map<String, Function<AnimationConfig, SubtitleAnimation>> FACTORIES = new LinkedHashMap<>();
   private static final Map<AnimationConfig, SubtitleAnimation> CACHE = Collections.synchronizedMap(new IdentityHashMap<>());

   private AnimationRegistry() {
   }

   public static void register(String name, Function<AnimationConfig, SubtitleAnimation> factory) {
      if (name != null && !name.isBlank() && factory != null) {
         FACTORIES.put(name.toLowerCase(), factory);
      }
   }

   public static Set<String> names() {
      return Collections.unmodifiableSet(FACTORIES.keySet());
   }

   public static SubtitleAnimation get(AnimationConfig config, AnimationPhase phase) {
      if (config != null && config.getPreset() != null && !config.getPreset().isBlank()) {
         SubtitleAnimation cached = CACHE.get(config);
         if (cached != null) {
            return cached;
         } else {
            SubtitleAnimation created = create(config, phase);
            if (created != null) {
               CACHE.put(config, created);
            }

            return created;
         }
      } else {
         return null;
      }
   }

   public static SubtitleAnimation create(AnimationConfig config, AnimationPhase phase) {
      Function<AnimationConfig, SubtitleAnimation> factory = FACTORIES.get(config.getPreset().toLowerCase());
      if (factory == null) {
         return null;
      } else {
         try {
            return factory.apply(config);
         } catch (Exception var4) {
            return null;
         }
      }
   }

   public static void clearCache() {
      CACHE.clear();
   }

   /**
    * v0.2.7：合成某句字幕在 {@code time} 时刻的渲染参数。
    *
    * <p>相比旧版：入场动画在窗口末端按 {@link AnimationEnvelope#entryConvergence(float)}
    * 平滑收敛回中性，消除「窗口突然关闭 → alpha 跳回 1.0」的单帧闪烁；
    * 出场动画改用 {@code visibleEnd} 作为渐隐终点（旧版收到了这个参数却完全没用），
    * 让渐隐总在字幕从可见列表移除的那一刻恰好归零，不再「渐隐没走完就突然消失」。</p>
    *
    * @param visibleEnd 该句实际可见终点 = {@code min(end + exitTail, 下一句 start)}；
    *                   &le; 0 或 &le; end 时自动回退到 {@code end + exitSeconds}（向后兼容）
    */
   public static RenderParams compose(SubtitleStyleConfig style, SubtitleEntry entry, double time, double visibleEnd, String text) {
      RenderParams params = new RenderParams();
      if (style == null) {
         return params;
      }

      // ---- 入场：窗口末端收敛到中性，保证窗口关闭前后 alpha 连续 ----
      AnimationConfig entryCfg = style.getEntryAnimation();
      int entryMs = entryCfg == null ? 0 : entryCfg.getDuration();
      if (entryMs > 0) {
         double entrySeconds = (double)entryMs / 1000.0;
         float progress = AnimationEnvelope.entryProgress(time, entry.getStart(), entrySeconds);
         if (progress < 1.0F) {
            SubtitleAnimation animation = get(entryCfg, AnimationPhase.ENTRY);
            if (animation != null) {
               animation.apply(progress, entry, text, params);
            }
            // 末端平滑收敛：neon_flicker / glitch 之类在进度末端 alpha 不收敛的动画，
            // 窗口关闭时不再从暗帧「闪」回 1.0。
            float w = AnimationEnvelope.entryConvergence(progress);
            if (w > 0.0F) {
               AnimationEnvelope.converge(params, w);
            }
         }
         // progress == 1（窗口外）：params 保持中性 = 收敛终态，无缝衔接。
      }

      // ---- 出场：以 visibleEnd 为渐隐终点 ----
      AnimationConfig exitCfg = style.getExitAnimation();
      int exitMs = exitCfg == null ? 0 : exitCfg.getDuration();
      if (exitMs > 0) {
         double exitSeconds = (double)exitMs / 1000.0;
         double end = entry.getEnd();
         double effectiveVisibleEnd = (visibleEnd > end) ? visibleEnd : (end + exitSeconds);
         double start = AnimationEnvelope.exitStart(end, effectiveVisibleEnd, exitSeconds);
         float progress = AnimationEnvelope.exitProgress(time, start, effectiveVisibleEnd);
         if (time > start) {
            SubtitleAnimation animation = get(exitCfg, AnimationPhase.EXIT);
            if (animation != null) {
               RenderParams exitParams = new RenderParams();
               animation.apply(progress, entry, text, exitParams);
               params.merge(exitParams);
            }
         }
         // time > visibleEnd 时 progress 恒为 1（fade_out alpha=0），保持终态不回弹。
      }

      return params;
   }

   private static float clamp(float p) {
      return p < 0.0F ? 0.0F : Math.min(p, 1.0F);
   }

   static {
      register("fade_in", PresetAnimations.FadeIn::new);
      register("fade_out", PresetAnimations.FadeOut::new);
      register("fade_up", PresetAnimations.FadeUp::new);
      register("scale_pop", PresetAnimations.ScalePop::new);
      register("neon_flicker", PresetAnimations.NeonFlicker::new);
      register("typewriter", PresetAnimations.Typewriter::new);
      register("glitch", PresetAnimations.Glitch::new);
      register("particle_dissolve", PresetAnimations.ParticleDissolve::new);
      // v1.0.1：模糊渐显入场 / 模糊渐隐出场
      register("blur_in", PresetAnimations.BlurReveal::new);
      register("blur_fade_out", PresetAnimations.BlurFadeOut::new);
   }
}
