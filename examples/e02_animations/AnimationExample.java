package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.config.AnimationConfig;
import sfmod.cinematic_subtitles.config.AnimationPreset;
import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;

import java.nio.file.Path;
import java.util.List;

/**
 * 模块 02：动画方案与常驻动画
 *
 * <p>演示：注册自定义入场 / 入场动画方案（preset）、基于内置 preset 扩展、
 * 给字幕类型设置常驻动画（抖动 / 闪烁 / 炫光），以及导出动画方案。</p>
 */
public final class AnimationExample {

   /** 一个自定义动画方案的 JSON：出场用打字机，入场用淡出。 */
   private static final String PRESET_JSON = "{"
      + "\"id\":\"my_typewriter\","
      + "\"entry\":{\"preset\":\"typewriter\",\"duration\":1200},"
      + "\"exit\":{\"preset\":\"fade\",\"duration\":400},"
      + "\"customParams\":{\"charDelay\":0.03}"
      + "}";

   public static void demo() throws Exception {
      // ---- 1. 用 JSON 注册一个动画方案 ----
      SubtitleAPI.registerAnimationPreset("my_typewriter", PRESET_JSON);
      System.out.println("已注册方案: " + SubtitleAPI.animationPresets());

      // ---- 2. 取已有方案副本，改造后重新注册 ----
      AnimationPreset preset = SubtitleAPI.animationPreset("my_typewriter");
      if (preset != null) {
         preset.setCustomParam("charDelay", 0.05);
         preset.setSource("api");
         SubtitleAPI.registerAnimationPreset(preset);
      }

      // ---- 3. 用代码构建 AnimationConfig 挂到样式 ----
      SubtitleStyleConfig style = SubtitleAPI.styleTemplate("my_dialogue");
      if (style != null) {
         AnimationConfig entry = new AnimationConfig("slide_in", 800).withParam("distance", 30.0);
         style.setEntryAnimation(entry);
         style.setExitAnimation(new AnimationConfig("fade", 300));
         SubtitleAPI.registerStyle(style);
      }

      // ---- 4. 设置常驻动画（显示期间的持续效果）----
      // 4a. 用枚举 + 参数
      IdleAnimationConfig idle = new IdleAnimationConfig();
      idle.setPreset(IdleAnimationConfig.Preset.SHIMMER);
      idle.withParam("amplitude", 2.0).withColor("#FF00FF");
      SubtitleAPI.setIdleAnimation("my_dialogue", idle);

      // 4b. 快捷：内置常驻动画也可直接引用
      IdleAnimationConfig blink = new IdleAnimationConfig();
      blink.setPreset(IdleAnimationConfig.Preset.BLINK);
      SubtitleAPI.setIdleAnimation("my_lyric", blink);

      IdleAnimationConfig got = SubtitleAPI.idleAnimation("my_dialogue");
      System.out.println("常驻动画: " + (got == null ? "无" : got.getPreset()));

      // ---- 5. 导出动画方案 ----
      Path p = SubtitleAPI.exportAnimationPreset("my_typewriter");
      Path[] both = SubtitleAPI.exportStyleAndAnimation("my_dialogue", "my_typewriter");
      System.out.println("导出: " + p + " / " + both.length + " 个文件");
   }
}
