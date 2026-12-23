# CurseForge 项目页描述 · cinematic_subtitles v1.1.2

> 上半部分为**可直接粘贴到 CurseForge 项目描述框**的中英双语正文；末尾「同名区分备注」仅供你决策参考，不要粘贴到项目页。

---

## 中文正文

**cinematic_subtitles** 是一个面向电影化演出 / 视频字幕的**纯客户端字幕 API 模组**（Minecraft 1.20.1 · Forge 47.x · Java 17）。模组本身不自带剧情台词，而是提供完整的字幕渲染管线与 Java API，供整合包作者、剧情模组与脚本调用，把文字、图片、特效与镜头演出组合成电影级画面。

### 核心能力

- **字幕格式与编排**：自研 `.sfst` 对象块脚本，兼容 `.srt` / `.lrc` / `.json`；资源包覆盖、`{lang:}` 本地化、`{tag="..."}` 标签提取替换、多 style 合并、行内着色与原版 `§` 格式。
- **排版与分段**：横排 / 竖排、手动换行、行内 PNG/GIF 图片、关键帧动画（移动 / 缩放 / 旋转 / 淡入淡出）、粒子与装饰特效；`{segmentation:N}` 分段呈现让后段逐字追加到同一句末尾（支持小数间隔，竖排歌词与横排旁白通用）。
- **字体与特效**：自定义 TTF/OTF 字体，随包内置**开源黑体 Noto Sans CJK SC**（SIL OFL 1.1）及样式样本；独立 `fontfx` 体系含 shooting star、故障错位 glitch（CPU + GLSL shader）、逐字动画、立体挤出 extrude、真辉光 bloom、字体纹理平滑。
- **多屏与虚拟幕布**：`screen_bind` 把字幕绑定到指定摄像机画面，支持分屏 / 画中画裁剪与按画幅占比自适应缩放，可桥接 Unbound 的 HUD 模式。
- **3D 世界空间字幕**：`WorldSurface` 绑定世界坐标 / 方块面 / 实体 / 场景元素，billboard / face / world-aligned 投影；`text_mask` 白名单遮挡擦除、擦完即停；贴花独立 API；3D 字体支持时间轴坐标与旋转轴运动、立体厚度、shooting star 适配与坐标/旋转分别缓动（匀速、平滑、加速等）。
- **滚动致谢名单（Credits）**：图片/GIF 占位、标题装饰、缩放、截断、总时长（秒，支持小数）、竖排 / 横排方向。
- **开发者友好**：`SubtitleAPI` 门面、`/subtitles` 命令组、样式 / 动画 / 特效 / fx 配置导出与第三方 Java 注册；源码与 13 个独立功能示例公开于 [GitHub](https://github.com/StarmapleFantasyTeam/SF-Cinematic-Subtitles-API)。

### 安装与兼容

- 仅需**客户端安装**；无服务端依赖，不改变原版聊天或游戏机制。
- 需要 Minecraft 1.20.1 + Forge 47.x + Java 17。
- 配置与脚本位于 `config/cinematic_subtitles/`（含首次启动释放的示例资源）。

---

## English

**cinematic_subtitles** is a **client-only cinematic subtitle API mod** (Minecraft 1.20.1 · Forge 47.x · Java 17). It ships no story dialogue of its own — instead it provides a complete subtitle rendering pipeline and Java API for modpack authors, story mods and scripts to combine text, images, effects and camera staging into movie-like sequences.

### Features

- **Formats & scripting**: native `.sfst` object-block scripts alongside `.srt` / `.lrc` / `.json`; resource-pack overrides, `{lang:}` localization, `{tag="..."}` tag extraction/replacement, multi-style merging, inline color codes and vanilla `§` formatting.
- **Layout & segmentation**: horizontal / vertical text, manual line breaks, inline PNG/GIF images, keyframe animation (move / scale / rotate / fade), particles and decoration effects; `{segmentation:N}` reveals later segments character-by-character appended to the end of the same line (decimal intervals supported; works for both vertical lyrics and horizontal narration).
- **Fonts & effects**: custom TTF/OTF fonts, bundled **Noto Sans CJK SC** (SIL OFL 1.1 open-source Heiti) with a sample style; an independent `fontfx` system with Shooting Star, glitch (CPU + GLSL shader), per-character animations, 3D extrusion, true bloom and font texture smoothing.
- **Multi-screen & virtual cinema screens**: `screen_bind` binds subtitles to specific camera viewports, with split-screen / PiP clipping and viewport-proportional auto-scaling, plus Unbound HUD bridging.
- **3D world-space subtitles**: `WorldSurface` binds world coordinates, block faces, entities or scene elements with billboard / face / world-aligned projection; `text_mask` whitelist occlusion erasure with instant stop when fully masked; separate decal API; 3D text supports timeline position & rotation keyframes, extrusion thickness, Shooting Star adaptation and independent easing curves for position and rotation (linear, smooth, ease-in/out, etc.).
- **Credits**: PNG/GIF placeholders, title decorations, scaling, clipping, total duration in seconds (decimals), vertical / horizontal orientation.
- **Developer-friendly**: `SubtitleAPI` facade, `/subtitles` command group, exportable style / animation / effect / fx configs, third-party Java registration; source code and 13 standalone feature examples on [GitHub](https://github.com/StarmapleFantasyTeam/SF-Cinematic-Subtitles-API).

### Installation & compatibility

- **Client-side only**; no server-side requirement, does not alter vanilla chat or gameplay.
- Requires Minecraft 1.20.1 + Forge 47.x + Java 17.
- Configs and scripts live under `config/cinematic_subtitles/` (sample resources extracted on first launch).

---

## 同名区分备注（不要粘贴到项目页）

| 平台 | 项目 | 作者 | 定位 | 与本项目关系 |
| --- | --- | --- | --- | --- |
| CurseForge | `cinematic subtitles`（ID 1786568） | **StarmapleFantasy** | 本项目的官方发布页，目前停在 **1.0.4**（2026-12-03） | **就是你自己**，1.1.0 / 1.1.1 / 1.1.2 尚未上传 |
| Modrinth | `cinematic-subtitles` | pr1xv3e.jar | 服务端驱动的打字机字幕系统（`/cinematicsubtitle send`，含客户端无障碍设置与音效，Apache-2.0，1.0.1） | 他人项目，功能定位完全不同，仅在显示名上撞名 |
| MC百科 | 电影化字幕 (Cinematic Subtitles) | 星枫创想开发组 / 星辰之枫 | 本项目收录页（关联 CurseForge 源） | 你自己的收录页 |

**要点**：不存在「CurseForge 被别人占名」的问题，CurseForge 1786568 本来就是你的项目；真正需要避免混淆的是 Modrinth 上那个服务端打字机字幕模组。若要发 Modrinth，需换用不与 `cinematic-subtitles` 冲突的 slug（例如 `cinematic-subtitles-api`），并在描述中强调「纯客户端 / 字幕 API / 3D 世界字幕」以作区分。
