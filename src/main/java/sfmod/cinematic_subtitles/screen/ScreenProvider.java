package sfmod.cinematic_subtitles.screen;

import java.util.List;

/**
 * v1.0.2：幕布提供者 SPI —— 第三方模组让"自己的摄像机画面"成为可绑定幕布。
 *
 * <p>每帧渲染字幕前，宿主会调用所有已注册 provider 的 {@link #snapshot()}，把返回的
 * 幕布并入<b>活跃幕布快照</b>。适合的场景：多屏演出模组（每个分屏 tile 一块画幅窗幕布）、
 * 视角切换模组（把当前视角作为全屏主画面幕布）、画中画渲染模组等。</p>
 *
 * <p>注意：provider 必须返回<b>当帧真实活跃</b>的幕布；不活跃的机位不要返回，
 * 否则绑定幕布的字幕会在看不见机位画面的地方渲染出来。</p>
 */
public interface ScreenProvider {
   /** @return 当帧活跃的幕布列表（可为空列表，不可为 null）。 */
   List<CinemaScreen> snapshot();
}
