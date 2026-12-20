# Cinematic Subtitles API —— 开发示例集（v1.1.2）

面向**第三方模组开发者**的逐功能接入示例。每个功能模块都有：

- 一个独立的 `Example.java`（可直接参考的 Java 代码）
- 一份独立的 `README.md`（功能说明、调用时机、API 表、参数、注意事项）

所有示例均基于真实 API 签名编写（源码版本 `1.1.2`）。

## 模块索引

| 编号 | 目录 | 功能 | 核心 API |
|---|---|---|---|
| 01 | [e01_styles_themes](e01_styles_themes/) | 样式注册与主题 | `registerStyle` / `styleTemplate` / `exportStyle` |
| 02 | [e02_animations](e02_animations/) | 动画方案与常驻动画 | `registerAnimationPreset` / `setIdleAnimation` |
| 03 | [e03_trigger_formats](e03_trigger_formats/) | 多格式字幕触发 | `triggerFromSrtString` / `triggerFromLrc` / `triggerFromSfstString` |
| 04 | [e04_subtitle_library](e04_subtitle_library/) | 字幕库与内嵌字幕 | `registerEmbeddedSubtitle` / `playSubtitle` |
| 05 | [e05_lifecycle](e05_lifecycle/) | 生命周期控制 | `pause` / `resume` / `terminate` / `isRunning` |
| 06 | [e06_color_tags](e06_color_tags/) | 颜色标签与行内着色 | `registerColorTag` / `parseColor` |
| 07 | [e07_decorations](e07_decorations/) | 装饰特效（PNG/GIF） | `registerDecoration` / `attachDecoration` |
| 08 | [e08_screens](e08_screens/) | 虚拟幕布与多屏 | `declareScreen` / `setActiveScreen` / `bindTypeToScreen` |
| 09 | [e09_fontfx](e09_fontfx/) | 字体特效与纹理平滑 | `registerFontEffect` / `setFontSmoothing` |
| 10 | [e10_world_surface](e10_world_surface/) | 世界空间字幕 / 贴花 | `addWorldSurface` / `WorldSurface.builder()` |
| 11 | [e11_masking_tags](e11_masking_tags/) | 遮挡擦除 / 标签 / 多段合并 | `markTextMask` / `extractTags` / `mergeStyles` |
| 12 | [e12_3dfx_motion](e12_3dfx_motion/) | 3D 特效字幕与运动缓动 | `add3dfxSubtitle` / `parseWorldMotion` / `motionEase` |
| 13 | [e13_segmentation](e13_segmentation/) | 字幕分段呈现 | `hasSegmentation` / `revealSegmentation` |

## 通用约定

1. **依赖**：所有 API 都在 `sfmod.cinematic_subtitles.api.SubtitleAPI`（静态门面）。编译期可只依赖本模组 jar。
2. **调用端**：字幕渲染是纯客户端逻辑。触发类 API 请在**客户端**调用（如客户端 tick、客户端事件、CG 系统客户端回调）。世界空间字幕（模块 10-12）为纯客户端，无需服务端同步。
3. **线程**：示例中的 `demo()` 方法演示调用顺序；实际接入时由你自己的事件/调度系统调用。
4. **幂等**：重复注册同 id 的样式 / 动画 / 装饰 / 特效会覆盖，通常无害。
5. **命名空间**：所有示例统一放在 `sfmod.cinematic_subtitles_examples` 包下，方便你整包复制到 `src/main/java`。

## 快速上手

```java
import sfmod.cinematic_subtitles.api.SubtitleAPI;

// 1. 注册一个样式（也可用 JSON 文本一行注册）
SubtitleAPI.registerStyle("my_dialogue", "{... style json ...}");

// 2. 触发一段字幕
SubtitleAPI.triggerFromSrtString(
    "my_dialogue", "demo",
    "1\n00:00:00,000 --> 00:00:03,000\n你好，世界\n");

// 3. 演出结束后清理
SubtitleAPI.terminate("my_dialogue");
```

需要某个功能的完整细节，直接进入对应模块目录查看 `README.md`。
