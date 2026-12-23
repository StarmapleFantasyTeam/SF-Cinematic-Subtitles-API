# Cinematic Subtitles API — 多版本移植计划表

> 版本号策略：自 **1.2.0** 起全版本线统一版本号起步（含现有 1.20.1 主线与 1.21.1 NeoForge 移植版）。
> 本表仅登记规划；「已交付」以外的条目均为**计划，尚未开工**。

## 当前实际使用（整合包开发）

| 版本 | 加载器 | 状态 | 说明 |
| --- | --- | --- | --- |
| **1.20.1** | Forge / NeoForge 47.1 双端 | **已交付 1.2.0** | 主线；`forge` 依赖已放宽至 `[47.1,48)`，一个 jar 同时兼容 Forge 47.x 与 NeoForge 47.1.x |
| **1.21.1** | NeoForge | **已交付 1.2.0** | 四代独立字幕 API 前置库移植版，保留 6 个四代特有 dev/play 类 |

## 新增计划（登记，暂不更新）

| 版本 | 加载器 | Java | 移植性质 / 备注 |
| --- | --- | --- | --- |
| **1.21.1** | **Forge** | 21 | 后续有更新点时加入移植计划；与 1.21.1 NeoForge 共享核心层，仅平台桥接层不同 |
| **1.21.4 / 1.21.8 / 1.21.11** | NeoForge | 21 | 以 1.21.1 NeoForge 1.2.0 为供体逐级升级，不加内容保持 1.2.0 |

## 已完成版本

| 版本 | 加载器 | Java | 交付物 |
| --- | --- | --- | --- |
| 1.19.2 | Forge | 17 | `cinematic_subtitles-1.2.0-forge1.19.2.jar` + 源码包 |
| 1.19.4 | Forge | 17 | `cinematic_subtitles-1.2.0-forge1.19.4.jar` + 源码包 |
| 1.20.1 | Forge + NeoForge 47.x | 17 | `cinematic_subtitles-1.2.0.jar` + 源码包 |
| **1.20.4** | Forge 49.x | 21 | `cinematic_subtitles-1.2.0-forge1.20.4.jar` + 源码包 |
| **1.20.4** | NeoForge 20.4.x | 21 | `cinematic_subtitles-1.2.0-neoforge1.20.4.jar` + 源码包 |
| 1.21.1 | NeoForge | 21 | `cinematic_subtitles-1.2.0-neoforge1.21.1.jar` + 源码包 |

## 后续梯队（沿用既有规划，暂不开工）

| 梯队 | 目标 | Java | 移植性质 |
| --- | --- | --- | --- |
| A · NeoForge 同代 | 1.21.11 → 1.21.8 → 1.21.4 | 21 | 以 1.21.1 NeoForge 为供体增量克隆，收益/成本比最高 |
| B · 新一代 | 26.1 → 26.3 | 25 | 26.1 起去混淆、NeoForm 版本格式变更；26.3 等 beta 稳定 |
| C · 老 Forge | 1.18.2 → 1.17.1 | 17 / 16 | 1.17 引入 `PoseStack`、`RenderLevelStageEvent`，渲染层接近 1.19 |
| 压轴 | 1.16.5 | 8 / 16 | `MatrixStack` + 旧字体绘制路径，需独立渲染后端；最后单独评估 |

**明确不做**：1.12.2、1.7.10（1.13.2 扁平化之前，平台层需整体重写，且当前份额与优化水平不划算）。

## 跨版本复用边界

- **几乎零改动复用**（纯 Java 层）：`SegmentationSplit` / `SegmentationReveal`、`GlowLayers.rasterize()` 像素去重、`.sfst`/SRT/LRC/JSON 解析、样式与动画注册表、`MotionEase` 缓动库、Credits 布局与 `CreditsClipFade` 边界渐显、`SubtitleAPI` 门面。
- **按版本适配**（渲染与平台桥接层）：`Font.drawInBatch` 与字体纹理过滤、核心着色器 `fontfx_post`、`RenderLevelStageEvent` 挂点、命令与网络 payload、FMLPaths / 模组元数据声明。

## 工具链预留

| JDK | 路径 | 对应目标 |
| --- | --- | --- |
| Zulu 8.0.492 | `/opt/jdk8` | Forge 1.16.5 |
| Temurin 17.0.21 | `/opt/jdk17` | Forge 1.17.1 / 1.18.2 / 1.19.2 / 1.19.4 / 1.20.1 |
| Zulu 21.0.9 | `/opt/jdk21` | NeoForge 1.20.4 / 1.21.1 / 1.21.4 / 1.21.8 / 1.21.11；Forge 1.20.4 / 1.21.1 |
| Oracle 25.0.4.1 LTS | `/opt/jdk25` | NeoForge 26.1 / 26.3 |
