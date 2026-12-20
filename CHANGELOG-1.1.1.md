# Cinematic Subtitles 1.1.1 — 3D 空间运动字体 / 立体厚度 / 运动模式

**运行环境 / Requirements:** Minecraft `1.20.1` · Forge `47.x` · Java `17`

> 重大更新：3D 世界空间字幕获得**时间轴坐标 + 旋转轴运动动画**、**立体厚度（类 MC 标题的挤出厚感）**、**shooting star 字体特效适配**，并新增**运动模式（缓动曲线）系统**——匀速线性、平滑淡入淡出及各类常用加速模式，可**分别作用于坐标移动与旋转**。游戏内命令体系重构为 `screen_text` / `3dfx_subtitle` 两大分支。

## 中文

### 一、3D 字体时间轴运动动画

- `WorldMotionTrack` 运动轨道：按「时间轴 → 世界坐标 + yaw/pitch/roll 三轴旋转」的关键帧序列，让 3D 字幕沿指定轨迹在场景内运动。
- 紧凑写法：`0@0,2,-5,0,0,0; 2@4,3,-5,90,0,0; 4@8,4,-5,180,0,45`；尾部通道可省略，未定义通道沿用前一帧值。
- 每帧坐标与旋转可指定**不同运动模式**（见第四节）；采样由起始帧的曲线决定帧间插值。
- 世界坐标 / 相对坐标（命令在世界内触发，默认按世界坐标；`relative=true` 叠加触发点）。

### 二、立体厚度（Extrusion）

- `thickness`：指定 3D 字体厚度（世界单位比例），沿文字法线挤出多层形成立体侧厚，类 Minecraft 标题的厚感。
- `extrudeColor`：侧面颜色（ARGB）。
- shooting star 代表性 01 技能的 **ex 字体立体效果**由此映射：`Extrude` 特效的状态（侧面色/层深）自动换算为 3D 厚度与侧面着色。

### 三、shooting star 特效适配 3D 字体

- 3D 字幕可挂载 fontfx（`shooting_star` / `extrude` / `glitch` / `per-char` / `bloom`）。
- `WorldTextFxAdapter` 把特效状态映射为 3D 渲染参数：**划入位移**、**拖尾副本**、**发光倍率**、**附加旋转**、**厚度**。
- 出 / 入场动画叠加在轨道运动之上；擦除效果同样支持出 / 入场动画。

### 四、运动模式（缓动曲线）系统

- 新增 `MotionEase` 完整缓动库（标准 Penner 集合）：
  - **匀速线性** `linear`
  - **平滑淡入淡出** `ease_in_out` / `smooth`
  - **缓入 / 缓出** `ease_in` / `ease_out`
  - **正弦 / 二次 / 三次 / 四次 / 五次** `sine_*` / `quad_*` / `cubic_*` / `quart_*` / `quint_*`
  - **指数 / 圆形** `expo_*` / `circ_*`
  - **回弹 / 弹性 / 弹跳** `back_*` / `elastic_*` / `bounce_*`
  - **阶跃** `step`；并支持中文别名「匀速 / 平滑 / 回弹 / 弹性 / 弹跳 / 阶跃」。
- **坐标与旋转分别指定**：紧凑写法 `^posMode|rotMode`（如 `^linear|bounce_out`），只写一个模式则两者共用；`ease` 全局项可被 `pos_ease` / `rot_ease` 分别覆盖。
- **自转运动模式** `spin_ease`：把线性自转相位重新映射为加速 / 减速 / 弹性曲线。
- 关键帧的运动模式由**离开该帧前往下一帧**的曲线决定。

### 五、命令体系重构

- 原有 2D 触发命令（`test` / `testFor` / `play`）迁移到 `screen_text` 子命令组（顶层保留别名兼容）。
- 新增 `3dfx_subtitle` 分支：在世界内投影渲染 3D 特效字幕，支持
  - 擦除开关 `erase` / `remove` / `erase_enter` / `erase_exit`
  - 各时间轴世界坐标 `pos` / `relative` / `motion`
  - 朝向 `face` / `yaw` / `pitch`
  - 厚度 `thickness` / `extrude`，自转 `spin` / `spin_ease`
  - 运动模式 `ease` / `pos_ease` / `rot_ease`，特效 `fx`，样式 `style`。

### 六、.sfst 与 API

- .sfst 新增 world 字段：`world_thickness` / `world_extrude` / `world_fx` / `world_motion` / `world_spin` / `world_coord` / `world_ease` / `world_pos_ease` / `world_rot_ease` / `world_spin_ease`。
- `SubtitleAPI`：`parseWorldMotion` / `motionEase(name)` / `applyMotionEase(track, pos, rot)` / `add3dfxSubtitle` / `parse3dfxOptions`。

### 七、验证

- 自检 **16 段 1253 项全部通过 / 0 失败**（新增 V111SelfTest 132 项，覆盖运动模式库、坐标/旋转分离、命令与脚本字段）。
- 1.20.1 Forge 全量构建通过（含 reobfJar），产物 `cinematic_subtitles-1.1.1.jar`。

## English

### 1. 3D Timeline Motion
`WorldMotionTrack` keyframes map timeline → world position + yaw/pitch/roll. Compact form `time@x,y,z,yaw,pitch,roll`; omitted channels carry forward. World / relative coordinates.

### 2. Extrusion
`thickness` extrudes glyphs along their normal into layered 3D side depth (Minecraft-title look); `extrudeColor` sets side color. The shooting-star "01 ex" 3D effect maps through `Extrude` state into thickness + side shading.

### 3. Shooting-star FX on 3D Text
3D subtitles can mount any fontfx; `WorldTextFxAdapter` maps FX state into 3D render parameters (slide-in offset, trail copies, glow, rotation, thickness) with entry/exit animation.

### 4. Motion Easing
`MotionEase` full Penner set: linear, ease-in-out/smooth, ease-in/out, sine/quad/cubic/quart/quint, expo/circ, back/elastic/bounce, step (with Chinese aliases). Position and rotation can use **different** modes via `^posMode|rotMode`; `ease` global is overridable by `pos_ease`/`rot_ease`; `spin_ease` eases self-rotation.

### 5. Command Restructure
2D triggers moved under `screen_text`; new `3dfx_subtitle` renders world-projected 3D text with erasure, timeline world coordinates, facing, thickness, spin, motion modes, FX and style.

### 6. .sfst & API
New world fields and `SubtitleAPI` helpers (`parseWorldMotion`, `motionEase`, `applyMotionEase`, `add3dfxSubtitle`, `parse3dfxOptions`).

### 7. Verification
16 self-test sections / 1253 assertions, 0 failures; ForgeGradle 1.20.1 full build (incl. reobfJar) successful.
