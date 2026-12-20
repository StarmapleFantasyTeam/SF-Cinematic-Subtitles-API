# 模块 02 · 动画方案与常驻动画

动画分两类：

- **入场 / 出场动画**（entry / exit）：字幕出现和消失时播放一次（打字机、划入、淡出等）。
- **常驻动画**（idle）：字幕显示期间持续播放（抖动、闪烁、炫光）。

## 何时调用

样式注册阶段一并设置；常驻动画也可运行时动态切换（例如 BOSS 登场时切换成闪烁）。

## 核心 API

| 方法 | 说明 |
|---|---|
| `registerAnimationPreset(String id, String json)` | 用 JSON 注册动画方案 |
| `registerAnimationPreset(AnimationPreset)` | 用配置对象注册 |
| `animationPreset(String id)` | 取方案副本（解析继承后），未注册返回 null |
| `animationPresets()` | 列出所有方案 id |
| `registerAnimation(String name, Function<AnimationConfig,SubtitleAnimation>)` | 注册一个全新的动画**类型**工厂（高级） |
| `setIdleAnimation(String type, IdleAnimationConfig)` | 给字幕类型设置常驻动画 |
| `idleAnimation(String type)` | 读取常驻动画配置 |
| `exportAnimationPreset(String id)` | 导出方案到 `animations/` 目录 |
| `exportStyleAndAnimation(String styleId, String animId)` | 同时导出样式与方案 |

## 关键配置类

**`AnimationConfig`**（入场 / 出场）
- 构造：`new AnimationConfig()` / `new AnimationConfig(String preset, int durationMs)`
- `setPreset(String)` / `setDuration(int)` / `withParam(String,double)`

**`AnimationPreset`**（方案 = 入场 + 出场 + 常驻 + 自定义参数）
- `setEntry(AnimationConfig)` / `setExit(AnimationConfig)` / `setIdle(IdleAnimationConfig)`
- `setCustomParam(String,Object)` / `overlay(AnimationPreset base)` / `applyTo(SubtitleStyleConfig)`

**`IdleAnimationConfig`**（常驻动画）
- `setPreset(Preset)`，枚举：`NONE / SHAKE / BLINK / SHIMMER`
- `withParam(String,double)` / `withColor(String)`（链式）

## 常用预设名

`typewriter`（打字机）、`fade`（淡入淡出）、`slide_in`（划入）、`scale_in`（缩放）、`neon_flicker`（霓虹闪烁）等。第三方可用 `registerAnimation` 注册全新类型。

## 注意事项

- `animationPreset()` / `styleTemplate()` 返回副本，改动后需重新 `registerAnimationPreset` / `registerStyle` 才生效。
- 动画时长单位是**毫秒**；`duration <= 0` 表示不走该动画。
- 打字机动画与分段呈现（模块 13）会协同：两者取较慢者，不会冲突。

## 完整示例

见 [AnimationExample.java](AnimationExample.java)。
