# 模块 09 · 字体特效与纹理平滑

字体特效（fontfx）管的是**字本身的演出质感**——流星划入、拖尾余辉、逐字扰动、着色器滤镜、立体挤出等，可与动画（模块 02）叠加。

## 两条渲染路径

1. **CPU 路径（默认）**：实现 `sample(Context)` 返回 `State`，渲染层按状态施加位移 / 缩放 / 旋转 / 渐变 / 发光 / 拖尾 / 色差 / 立体挤出。纯 Java、可自检、无 GL 依赖。
2. **着色器路径（第三方）**：额外实现 `FontEffectHooks`（MC 侧接口），pre/post 钩子拿 `GuiGraphics` 做任意 GL / shader 操作。或在 `shaderProgram()` 返回内置核心 shader id。

## 核心 API

| 方法 | 说明 |
|---|---|
| `registerFontEffect(FontEffect)` | 注册字体特效 |
| `unregisterFontEffect(String id)` | 注销 |
| `fontEffect(String id)` / `fontEffects()` | 取特效 / 列出全部 id |
| `exportFontEffect(String id)` | 导出内置特效（仅内置 kind）到 `fontfx/` |
| `setFontSmoothing(boolean)` / `fontSmoothing()` | 字体纹理线性过滤开关（放大不锯齿） |

## FontEffect 接口

```java
String id();                       // 注册 id
State sample(Context ctx);         // 每帧每行求值一次
default FontConfig fxStyle();      // v1.0.4 独立 fx 样式（可选）
default Map<String,Object> customParams();
default String shaderProgram();    // 非空 = 走 shader 路径
```

## Context（求值上下文，公有字段）

| 字段 | 含义 |
|---|---|
| `ageSeconds` | 该句出现以来的秒数（逐字错峰常用这个） |
| `elapsedSeconds` | 整段时间轴秒数 |
| `seed` | 稳定随机种子（跨帧一致） |
| `charCount` | 行纯文本长度 |
| `baseColor` | 行基础色 ARGB |
| `params` | 自定义参数 map |

方法：`param(String,double)` / `param(String,boolean)` 读自定义参数。

## State（渲染状态，公有可变字段）

- 基础：`dx` / `dy` / `scale` / `rotationDeg` / `alpha` / `glowMultiplier` / `colorOverride`
- 拖尾：`trailCount` / `trailStepX/Y` / `trailAlpha` / `trailFalloff` / `trailGlow`
- 色差：`chroma` / `chromaAlpha`
- 立体：`extrudeDepth` / `extrudeStepX/Y` / `extrudeColor`
- 逐字：`charAt(int)` 返回 `CharState`（含 `dx/dy/scale/rotationDeg/alpha/colorOverride`）

## 内置特效

`shooting_star`（流星）、`glitch`（故障）、`per_char`（逐字）、`extrude`（立体）、`bloom`（辉光）。

## 注意事项

- 逐字错峰用 `ageSeconds`（该句相对时间），不要用 `elapsedSeconds`（整段绝对时间），否则错峰相位会错。
- `fxStyle()` 返回 null 时，fx_font 条目回落沿用 style_type 的字形（v1.0.4 独立 fx 样式机制）。
- 高性能特效未被调用时零常驻开销——注册本身不产生渲染成本。

## 完整示例

见 [FontFxExample.java](FontFxExample.java)。
