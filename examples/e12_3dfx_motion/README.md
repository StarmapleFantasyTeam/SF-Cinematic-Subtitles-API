# 模块 12 · 3D 特效字幕与运动缓动

在世界内投影渲染**3D 特效字幕**：文字带时间轴世界坐标、旋转轴、立体厚度、shooting star 特效、遮挡擦除，并可沿关键帧轨道运动，坐标与旋转分别指定缓动曲线。

## 何时调用

任意客户端时机添加世界字幕；运动轨道随附在 `WorldSurface` 上，渲染层每帧自动采样。

## 核心 API

| 方法 | 说明 |
|---|---|
| `add3dfxSubtitle(String id, String text, String options, double[] base)` | 一步添加 3D 特效字幕，返回 WorldSurface |
| `parse3dfxOptions(String raw)` | 解析选项串为 Command3dfxOptions（高级） |
| `parseWorldMotion(String raw)` | 解析紧凑运动轨道串 |
| `motionEase(String name)` | 按名称取缓动函数（DoubleUnaryOperator） |
| `applyMotionEase(track, posMode, rotMode)` | 给轨道统一套用模式（null = 沿用原值） |

## 选项串 key=value（空格分隔）

| key（别名） | 含义 |
|---|---|
| `start` / `t0` / `in` | 起始秒 |
| `end` / `t1` / `out` / `dur` | 结束秒 / 时长 |
| `pos` / `at` / `coord`（或 `x`/`y`/`z`） | 世界坐标 |
| `relative` / `rel` | 是否相对 base 坐标 |
| `face` / `facing` | 朝向（down/up/north/south/west/east/billboard/world） |
| `yaw` / `pitch` | 旋转角 |
| `thickness` / `depth` / `thick` | 立体厚度 |
| `extrude` / `extrude_color` | 挤出侧面色 |
| `spin=轴,度` 或 `spin_axis` + `spin_speed` | 自转 |
| `fx` / `effect` / `fontfx` | 字体特效 id |
| `style` / `type` | 样式 id |
| `ease` / `pos_ease` / `rot_ease` / `spin_ease` | 运动模式 |
| `erase` / `mask` / `remove` | 遮挡擦除相关 |
| `motion` / `path` / `track` | 运动轨道串 |

> 注意：挤出色 key 是 `extrude` 或 `extrude_color`（**不是** `extrudeColor`，那是 Java builder 方法名）。

## 运动轨道紧凑串

```
time@x,y,z,yaw,pitch,roll[^posEase|rotEase];...
```

例：`0@0,0,0^linear|smooth;2@5,1,-3,90,0,0^bounce_out;4@10,2,0,180,0,0`

- 尾部通道可省略，未定义沿用前帧。
- `^posEase|rotEase` 分别指定该段坐标 / 旋转的缓动；单模式则共用。
- `WorldMotionTrack.sample(seconds)` 返回 `MotionState`（`x/y/z/yawDeg/pitchDeg/rollDeg` 公有字段）。

## 运动模式（MotionEase）

`linear`（匀速）、`ease_in_out` / `smooth`（平滑淡入淡出）、`ease_in` / `ease_out`、sine/quad/cubic/quart/quint、expo/circ、back/elastic/bounce、step。含中文别名。`motionEase(name)` 返回 `DoubleUnaryOperator`，用 `applyAsDouble(t)` 求值。

## 注意事项

- 坐标移动与旋转**分别**支持缓动：紧凑串用 `^posMode|rotMode`，API 用 `applyMotionEase(track,pos,rot)`。
- 插值使用"离开当前帧"的缓动。
- 3D 字幕纯客户端，无需服务端。

## 完整示例

见 [Fx3dMotionExample.java](Fx3dMotionExample.java)。
