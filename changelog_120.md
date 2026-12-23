# cinematic_subtitles v1.2.0 更新日志 / Changelog

## 中文

**主题：致谢名单裁剪边界渐显 / 渐隐 + 1.20.1 双端通用 + 新增 1.19.2 / 1.19.4 版本线**

### 一、致谢名单裁剪区域边界渐显

- 原有 `clip`（`x/y/w/h`）已支持范围外裁断；1.2.0 新增**边界渐变**：从边界滚进 / 滚出的文字与图片会有额外的淡入 / 淡出效果，**边界交界处透明度恒为 0.5**。
- 可指定渐变秒数 `clip.fade`（或 `fade_seconds`，顶层简写 `clip_fade`），例如设为 `0.7`：提前 0.7 秒开始渐隐，边界处正好剩一半透明度，之后以剩下的 0.7 秒继续渐隐并滚出区域；进入过程同理，换成淡入，计算逻辑完全一致。
- 横排（下→上）与竖排（右→左）通用；与入场动画、常驻动画、关键帧、缩放叠加。默认 `0` 为关闭，完全兼容旧配置。

```json
"clip": { "x": 160, "y": -120, "w": 960, "h": 540, "fade": 0.7 }
```

### 二、1.20.1 双端通用

- 放宽 `forge` 依赖下限到 `[47.1,48)`，同一 jar 可用于 **Forge 47.x 与 NeoForge 47.1.x**。
- 逐项核对全部 17 个 Forge 导入类在 NeoForge 47.1.106 运行时库中存在（0 缺失），确认无仅 Forge 可用的专用代码。

### 三、版本线与验证

- 新增 **1.19.2 / 1.19.4** 支持，各版本线统一以 **1.2.0** 起步。
- 纯 Java 自检扩展为 **18 段全绿**（V1.2.0 专项 35 项断言），ForgeGradle 1.20.1 全量构建通过。

---

## English

**Theme: Credits clip-boundary fade + dual-loader 1.20.1 + new 1.19.2 / 1.19.4 lines**

### 1. Credits clip-region boundary fade

- The existing `clip` (`x/y/w/h`) hard-clips content outside the region; 1.2.0 adds **boundary fade**: text and images scrolling into or out of a clip boundary gain an extra fade-in / fade-out, with **exactly 0.5 alpha at the boundary**.
- Configurable fade duration `clip.fade` (or `fade_seconds`, top-level shorthand `clip_fade`) in seconds. With `0.7`: fading starts 0.7 s before the boundary, alpha is exactly 0.5 at the boundary, then continues fading over the remaining 0.7 s as it scrolls out. Entry works the same way with fade-in — identical calculation, opposite direction.
- Works for horizontal (bottom→top) and vertical (right→left) scrolling, composes with entry/idle animations, keyframes and scaling. Default `0` = disabled, fully backwards compatible.

```json
"clip": { "x": 160, "y": -120, "w": 960, "h": 540, "fade": 0.7 }
```

### 2. Dual-loader 1.20.1

- Relaxed the `forge` dependency lower bound to `[47.1,48)` — the same JAR now works on **Forge 47.x and NeoForge 47.1.x**.
- Verified all 17 Forge imports exist in the NeoForge 47.1.106 runtime libraries (0 missing); no Forge-only code.

### 3. Version lines & verification

- Added **1.19.2 / 1.19.4** support; all version lines now start at **1.2.0**.
- Pure-Java self-tests extended to **18 stages, all green** (35 new V1.2.0 assertions); full ForgeGradle 1.20.1 build verified.
