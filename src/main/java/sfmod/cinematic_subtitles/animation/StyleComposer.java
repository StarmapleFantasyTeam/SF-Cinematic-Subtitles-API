package sfmod.cinematic_subtitles.animation;

import sfmod.cinematic_subtitles.config.AnimationPreset;
import sfmod.cinematic_subtitles.config.AnimationPresetRegistry;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;

/**
 * v1.0.0：把「字形样式」与「动画方案」在渲染期合成为一份最终样式。
 *
 * <p>优先级：台词自带的 {@code animation} 覆盖（来自新 .sfst 的 {@code animation:"id"}，
 * 存于 {@code SubtitleEntry.animationOverride}） &gt; 样式上引用的 {@code animation_ref}
 * &gt; 样式内嵌的 entry/exit/idle 动画。若引用的动画方案未注册，则安全回落到样式自带动画，
 * 不会让字幕消失。</p>
 *
 * <p>纯 Java，不依赖 Minecraft / Forge / Gson。</p>
 */
public final class StyleComposer {
   private StyleComposer() {
   }

   public static SubtitleStyleConfig compose(SubtitleStyleConfig style, String animationOverride) {
      if (style == null) {
         return null;
      }
      String animId = animationOverride != null && !animationOverride.isBlank()
         ? animationOverride
         : style.getAnimationRef();
      if (animId == null || animId.isBlank()) {
         return style;
      }
      AnimationPreset preset = AnimationPresetRegistry.get(animId);
      if (preset == null) {
         return style;
      }
      SubtitleStyleConfig out = preset.applyTo(style);
      // 第三方自定义参数随方案注入合成样式，便于渲染扩展读取（不覆盖样式同名字段）
      for (java.util.Map.Entry<String, Object> e : preset.getCustomParams().entrySet()) {
         out.getCustomParams().putIfAbsent(e.getKey(), e.getValue());
      }
      return out;
   }
}
