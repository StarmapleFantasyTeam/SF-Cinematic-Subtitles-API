package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.screen.CinemaScreen;
import sfmod.cinematic_subtitles.screen.ScreenProvider;

import java.util.Arrays;
import java.util.List;

/**
 * 模块 08：虚拟幕布与多屏
 *
 * <p>演示：声明幕布、每帧设置活跃幕布快照、把字幕类型绑定到幕布白名单、
 * 注册第三方幕布提供者。用于 CG / 画中画 / 多屏演出——字幕按幕布画幅自适应并只在指定幕布上渲染。</p>
 */
public final class ScreenExample {

   public static void demo() {
      // ---- 1. 声明已知幕布（全屏主画面 + 两个画幅窗）----
      SubtitleAPI.declareScreen("main_cg");
      SubtitleAPI.declareScreen(CinemaScreen.window("pip_left", 40, 60, 480, 270));
      SubtitleAPI.declareScreen(CinemaScreen.window("pip_right", 720, 60, 480, 270, 2));

      System.out.println("已知幕布: " + SubtitleAPI.declaredScreens());

      // ---- 2. 每帧设置活跃幕布（宿主 CG 系统逐帧调用）----
      // 2a. 便捷：设置一块全屏活跃主画面（带 ~600ms TTL，宿主停刷后自动失效）
      SubtitleAPI.setActiveScreen("main_cg");

      // 2b. 便捷：设置一块活跃画幅窗
      SubtitleAPI.setActiveScreen("pip_left", 40, 60, 480, 270);

      // 2c. 完整：一次声明多块活跃幕布（按 order 升序渲染）
      List<CinemaScreen> active = Arrays.asList(
         CinemaScreen.fullscreen("main_cg", 0),
         CinemaScreen.window("pip_left", 40, 60, 480, 270, 1),
         CinemaScreen.window("pip_right", 720, 60, 480, 270, 2));
      SubtitleAPI.setActiveScreens(active);

      System.out.println("当帧活跃幕布: " + SubtitleAPI.activeScreens().size());

      // ---- 3. 把字幕类型绑定到幕布白名单 ----
      // 系统行只落在先驱者视角幕布，对话特写画面完全不渲染
      SubtitleAPI.bindTypeToScreen("my_system", "pip_right");
      // 歌词只在主画面
      SubtitleAPI.bindTypeToScreen("my_lyric", "main_cg");
      System.out.println("my_system 绑定: " + SubtitleAPI.boundScreens("my_system"));

      // 解除绑定：SubtitleAPI.bindTypeToScreen("my_system");  // 传空数组

      // ---- 4. 注册第三方幕布提供者（多屏演出模组每帧并入活跃快照）----
      ScreenProvider provider = () -> Arrays.asList(
         CinemaScreen.window("provider_screen", 100, 100, 300, 200));
      SubtitleAPI.registerScreenProvider(provider);
      // 演出结束注销：SubtitleAPI.unregisterScreenProvider(provider);

      // ---- 5. 演出结束清空活跃快照 ----
      // SubtitleAPI.clearActiveScreens();
   }
}
