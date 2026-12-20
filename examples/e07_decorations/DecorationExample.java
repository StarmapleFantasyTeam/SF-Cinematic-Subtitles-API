package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.animation.DecorationMotion;
import sfmod.cinematic_subtitles.config.DecorationEffect;
import sfmod.cinematic_subtitles.config.InlineImage;

import java.nio.file.Path;
import java.util.List;

/**
 * 模块 07：装饰特效（PNG / GIF）
 *
 * <p>演示：注册一条装饰特效（图片 / GIF + 移动 / 旋转 / 缩放）、挂到某个字幕类型、
 * 用配置函数钩子自定义运动、以及导出。装饰是叠加在字幕旁的独立视觉元素。</p>
 */
public final class DecorationExample {

   /** 一条装饰特效 JSON：一张会左右摆动 + 旋转的 PNG。 */
   private static final String DECOR_JSON = "{"
      + "\"path\":\"textures/decor/spark.png\","
      + "\"width\":64,\"height\":64,\"alpha\":0.9,"
      + "\"moveAxis\":\"SINE\",\"amplitudeX\":12,\"speedX\":1.5,"
      + "\"rotateAxis\":\"SINE\",\"amplitudeDeg\":15,\"speedDeg\":2.0,"
      + "\"relativeSize\":true,\"front\":true"
      + "}";

   public static void demo() {
      // ---- 1. 用 JSON 注册一条装饰特效 ----
      SubtitleAPI.registerDecoration("spark_decor", DECOR_JSON);
      System.out.println("已注册装饰: " + SubtitleAPI.decorations());

      // ---- 2. 用配置对象构建 ----
      DecorationEffect effect = new DecorationEffect();
      effect.setId("pulse_decor");
      effect.setSource(InlineImage.Source.RESOURCE);
      effect.setPath("textures/decor/pulse.gif");
      effect.setWidth(80);
      effect.setHeight(80);
      effect.setFps(12.0);
      effect.setMoveAxis(DecorationEffect.MotionAxis.SINE);
      effect.setAmplitudeY(8.0f);
      effect.setSpeedY(1.0f);
      effect.setScaleAxis(DecorationEffect.MotionAxis.TRIANGLE);
      effect.setAmplitudeScale(0.1f);
      effect.setCustomParam("myParam", 1.0);
      SubtitleAPI.registerDecoration(effect);

      // ---- 3. 挂到某个字幕类型（写进样式的 decorate_ref）----
      SubtitleAPI.attachDecoration("my_dialogue", "spark_decor");

      // ---- 4. 自定义运动配置函数：覆盖某条装饰的求值 ----
      SubtitleAPI.registerDecorationMotion("spark_decor", (id, elapsed) -> {
         // 自定义：做一个更快的圆周平移
         float x = (float)(Math.cos(elapsed * 3.0) * 20.0);
         float y = (float)(Math.sin(elapsed * 3.0) * 20.0);
         return new DecorationMotion.State(x, y, (float)(elapsed * 90.0), 1.0f, 1.0f);
      });
      // 取消覆盖：SubtitleAPI.unregisterDecorationMotion("spark_decor");

      // ---- 5. 查询 / 导出 ----
      DecorationEffect got = SubtitleAPI.decoration("spark_decor");
      if (got != null) {
         System.out.println("装饰宽: " + got.getWidth());
      }
      try {
         Path p = SubtitleAPI.exportDecoration("spark_decor");
         System.out.println("导出到: " + p);
      } catch (Exception e) {
         e.printStackTrace();
      }
   }
}
