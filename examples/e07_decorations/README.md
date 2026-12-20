# 模块 07 · 装饰特效（PNG / GIF）

装饰是叠加在字幕旁的独立视觉元素（图片 / GIF），可带移动、旋转、缩放动画。通过样式的 `decorate_ref` 或 API 挂到字幕类型。

## 何时调用

初始化阶段注册装饰并挂载；自定义运动函数可在需要动态效果的时机注册 / 取消。

## 核心 API

| 方法 | 说明 |
|---|---|
| `registerDecoration(String id, String json)` | 用 JSON 注册装饰 |
| `registerDecoration(DecorationEffect)` | 用配置对象注册 |
| `decoration(String id)` / `decorations()` | 取副本 / 列出全部 id |
| `attachDecoration(String subtitleType, String decorationId)` | 把装饰挂到字幕类型 |
| `registerDecorationMotion(String id, BiFunction<String,Double,State>)` | 自定义运动配置函数（覆盖内置求值） |
| `unregisterDecorationMotion(String id)` | 取消自定义运动 |
| `exportDecoration(String id)` | 导出到 `decorations/` 目录 |

## DecorationEffect 关键字段

**资源**：`setSource(InlineImage.Source)`（`AUTO` / `FILE` / `RESOURCE`）、`setPath(String)`、`setFps(double)`（GIF 帧率）

**尺寸 / 位置**：`setWidth` / `setHeight` / `setOffsetX` / `setOffsetY` / `setRelativeSize(boolean)` / `setFront(boolean)`

**动画轴**：`setMoveAxis` / `setRotateAxis` / `setScaleAxis`，取 `DecorationEffect.MotionAxis`：`NONE / SINE / TRIANGLE / SAW`

**振幅 / 速度**：`setAmplitudeX/Y`、`setSpeedX/Y`、`setAmplitudeDeg`、`setSpeedDeg`、`setAmplitudeScale`、`setSpeedScale`

**其它**：`setAlpha(float)`、`setCustomParam(String,Object)`、`withParam(String,double)`

## 自定义运动 State

`DecorationMotion.State` 构造：`new State(float offsetX, float offsetY, float rotationDeg, float scale, float alpha)`。返回 `null` 表示沿用内置求值器。

## 注意事项

- `decoration()` 返回副本，改动后需重新 `registerDecoration` 才生效。
- `path` 用 `RESOURCE` 源时可写 `namespace:path` 或相对本 mod 的 `textures/` 路径。
- 自定义运动函数签名 `(装饰id, 已显示秒数) -> State`，按装饰 id 匹配。

## 完整示例

见 [DecorationExample.java](DecorationExample.java)。
