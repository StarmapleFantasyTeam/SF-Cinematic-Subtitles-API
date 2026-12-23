# cinematic_subtitles v1.1.2 更新日志 / Changelog

## 中文

**主题：字幕分段呈现 + 内置开源黑体 + 发光字幕条纹修复**

> 基于 1.1.1。纯 Java 自检 17 段全绿，1.20.1 Forge 全量构建通过。

### 一、字幕分段呈现 `{segmentation:间隔秒}`

一句台词现在可以按时间间隔拆成多段依次出现：前段保留，后段**逐字追加到同一句末尾**，最终拼成完整句子。全程保持该句原有样式（颜色 / 字体 / 发光 / 前缀都不替换）。

- **竖排歌词、横排旁白通用**：同一机制，两种排版都支持，无需分别设置。
- **写法**：在台词任意位置插入 `{segmentation:N}`，`N` 为等待秒数，**支持小数**（如 `{segmentation:2.5}`），冒号两侧空格容忍。
- **多段连写**：`这是黑暗篇章的终点{segmentation:3}也是光明旅途{segmentation:2}的起点` —— `t=0` 显示第一段，`t=3` 追加第二段，`t=5` 再追加「的起点」。
- **与打字机叠加**：分段逐字和打字机动画同时存在时取较慢者，动画连贯不跳字。
- **边界处理**：负数间隔归零立即出现；纯等待空段自动跳过，只计时不显示。
- **全来源自动生效**：SRT / LRC / JSON / `.sfst` / 本地化键 / 命令 / API 传参均可，无需改解析器。

### 二、内置开源黑体 TTF + 样式样本

- 随包内置 **Noto Sans CJK SC Regular**（思源黑体，SIL Open Font License 1.1，可自由商用/分发），无需玩家自行安装字体。
- 新增样式样本 `heiti_cn.json`（内置字体 + 打字机入场 + 白字紫发光），可直接使用或作为自制样式模板。

### 三、发光字幕条纹 / 网格修复

修复了整合包中发光字周围出现的规则**水平条纹 / 网格伪影**。根因是描边发光采样点栅格化到同一像素后被反复叠加、亮度过曝（发光字本身问题，非模组冲突）。现已改为像素去重 + 标准 alpha 合成，光晕平滑连续、无条纹，同时采样更少、性能更好。旧发光模式保留开关以便回归对比。

### 验证

- 纯 Java 自检 **17 段全绿**（V112 新增 58 项断言，0 失败），覆盖分段解析 / 小数与负间隔 / 暗排歌词通用 / 打字机协同 / 发光像素去重 / 字体资源。
- **1.20.1 Forge 实测构建通过**（ForgeGradle 6.x + Gradle 8.1.1 + JDK 17）。

---

## English

**Theme: Segmentation reveal + bundled open-source Heiti font + glowing-text stripe fix**

> Based on 1.1.1. Pure-Java self-tests all green (17 stages); full 1.20.1 Forge build verified.

### 1. Segmentation reveal `{segmentation:interval}`

A single line can now be revealed in segments over time: earlier segments stay on screen while later ones are **typed out and appended to the end of the same line**, forming the full sentence. The line's original style (color / font / glow / prefix) is preserved throughout.

- **Works for both vertical lyrics and horizontal narration** — same mechanism, two layouts, no separate setup.
- **Syntax**: insert `{segmentation:N}` anywhere in the line, where `N` is the wait time in seconds and **supports decimals** (e.g. `{segmentation:2.5}`); spaces around the colon are tolerated.
- **Chained segments**: `The end of a dark chapter{segmentation:3}and the start{segmentation:2}of a bright journey` — at `t=0` the first part shows, `t=3` appends the second, `t=5` appends the last.
- **Stacks with typewriter**: when segmentation and typewriter overlap, the slower animation wins — smooth, no character skipping.
- **Edge cases**: negative intervals clamp to 0 (instant reveal); empty wait-only segments are skipped (timing only).
- **All sources work automatically**: SRT / LRC / JSON / `.sfst` / localization keys / commands / API arguments — no parser changes needed.

### 2. Bundled open-source Heiti TTF + style sample

- Ships with **Noto Sans CJK SC Regular** (SIL Open Font License 1.1, free for commercial use and redistribution) — no manual font install required.
- New style sample `heiti_cn.json` (built-in font + typewriter intro + white text with purple glow) — use directly or as a template for your own styles.

### 3. Glowing-text stripe / grid fix

Fixed the regular **horizontal stripes / grid artifacts** seen around glowing text in modpacks. Root cause was rendering, not a mod conflict: glow sampling points rasterized onto the same pixel were drawn repeatedly, over-saturating alpha (worst at small radii). Now uses pixel de-duplication with standard alpha compositing — smooth, continuous glow with no stripes and fewer samples (better performance). The legacy glow mode remains available via a toggle for regression comparison.

### Verification

- Pure-Java self-tests **all green across 17 stages** (58 new V112 assertions, 0 failures): segmentation parsing / decimal & negative intervals / vertical-lyric compatibility / typewriter stacking / glow pixel de-duplication / font resource presence.
- **Real 1.20.1 Forge build verified** (ForgeGradle 6.x + Gradle 8.1.1 + JDK 17).
