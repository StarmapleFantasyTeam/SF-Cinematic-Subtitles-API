package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.fontfx.FontEffect;
import sfmod.cinematic_subtitles.config.FontConfig;

import java.nio.file.Path;
import java.util.List;

/**
 * 模块 09：字体特效与纹理平滑
 *
 * <p>演示：注册一个自定义字体特效（实现 FontEffect 接口，逐字演出）、查询 / 注销特效、
 * 导出内置特效，以及开关字体纹理平滑（放大不锯齿）。字体特效让字幕有 shooting star 式的逐字演出。</p>
 */
public final class FontFxExample {

   /** 一个自定义字体特效：逐字向上浮动 + 淡入。 */
   private static final FontEffect MY_FX = new FontEffect() {
      @Override
      public String id() {
         return "my_rise_fx";
      }

      @Override
      public State sample(Context ctx) {
         State s = new State();
         // 整行层面的发光增强
         s.glowMultiplier = 1.4f;
         // 逐字：每个字有自己的延迟（用 charCount 与 seed 做简单相位）
         int n = ctx.charCount;
         for (int i = 0; i < n; i++) {
            FontEffect.State.CharState cs = s.charAt(i);
            double phase = Math.max(0.0, ctx.ageSeconds - i * 0.05);
            cs.dy = (float)(-12.0 * Math.exp(-phase * 3.0));   // 从下方浮起
            cs.alpha = (float)Math.min(1.0, phase * 2.0);        // 淡入
            cs.scale = 1.0f;
         }
         return s;
      }

      @Override
      public FontConfig fxStyle() {
         FontConfig fc = new FontConfig();
         fc.setGlow(true);
         return fc;
      }
   };

   public static void demo() throws Exception {
      // ---- 1. 注册自定义字体特效 ----
      SubtitleAPI.registerFontEffect(MY_FX);
      System.out.println("已注册特效: " + SubtitleAPI.fontEffects());

      // ---- 2. 查询特效 ----
      FontEffect got = SubtitleAPI.fontEffect("my_rise_fx");
      if (got != null) {
         System.out.println("特效 id: " + got.id());
      }

      // ---- 3. 使用特效：在样式里引用，或用 trigger 的 entry 覆盖 ----
      // 方式一：样式引用（见模块 01 的 setFontFx）
      // 方式二：.sfst 里写 fx_effect 字段

      // ---- 4. 导出内置特效（仅内置 kind 可导出）----
      for (String id : new String[]{"shooting_star", "glitch", "extrude", "bloom"}) {
         try {
            Path p = SubtitleAPI.exportFontEffect(id);
            System.out.println("导出 " + id + " -> " + p);
         } catch (IllegalArgumentException ignored) {
            // 未注册或不支持导出
         }
      }

      // ---- 5. 字体纹理平滑（shooting star 式放大不锯齿）----
      SubtitleAPI.setFontSmoothing(true);
      System.out.println("平滑开启: " + SubtitleAPI.fontSmoothing());

      // ---- 6. 注销特效 ----
      // SubtitleAPI.unregisterFontEffect("my_rise_fx");
   }
}
