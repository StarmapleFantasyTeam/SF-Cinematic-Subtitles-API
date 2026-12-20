# Cinematic Subtitles 1.1.0 — 世界空间投影字幕 / 遮挡擦除

**运行环境 / Requirements:** Minecraft `1.20.1` · Forge `47.x` · Java `17`

> 架构级重大更新：字幕从 2D 覆盖层扩展到 **3D 世界空间投影**，新增**遮挡擦除**、**贴花 API 类族**、**标签提取替换**、**多 style 合并引擎**与 **Credits 总时长/竖排横排**。纯客户端可用，支持无服务端的假 clientLevel。

## 中文

### 一、世界空间投影字幕（WorldSurface）

- 字幕可作为「场景内投影元素」绑定并绘制在 3D 坐标中，像贴在方块面 / 实体表面的电影字幕。
- 绑定类型：`WORLD`（世界坐标）/ `BLOCK`（方块 + 面）/ `ENTITY`（实体，移动跟随）/ `ELEMENT`（代码生成元素 / 假 clientLevel）。
- 投影几何：`BILLBOARD`（面向相机）/ `FACE`（贴合面法线的贴花）/ `WORLD_ALIGNED`（固定朝向）。
- 纯客户端：只依赖 camera / level 上下文，无服务端也可正常渲染；任意支持 3D 渲染的场景均可适配。

### 二、贴花 API 类族（开发者单独添加，非开关）

- `WorldSurface` 统一承载图片 / GIF / 文本三类贴花，通过 `SubtitleAPI.addWorldSurface(...)` 单独创建添加。
- `WorldSurface` 参数：**绑定元素**、**画幅大小**、**裁剪模式**（`CROP` 裁掉超出 / `FIT` 等比完整显示 / `FILL` 等比填满）、**缩放**（默认自动缩放填充绑定区域完整屏幕；亦可通过 API 指定按全屏百分比的单独缩放比例）、**擦除效果**、**字体样式参数**（复用 style + 自定义 TTF）。
- `KeyframeSurface` 支持在特定关键帧添加该效果。

### 三、遮挡擦除（text_mask 白名单 + 完全擦除即停）

- 只有代码里通过 `SubtitleAPI.markTextMask(elementId)` 打上 `text_mask` 标记的元素（世界实体或代码生成元素）经过字幕时才产生遮挡擦除；未标记元素一律不遮挡。
- 逐字形擦除状态机：**擦除出入场动画**（`enterMs`/`exitMs` 渐隐擦掉 / 渐显露出）。
- 新开关 `removeWhenFullyMasked`（完全遮挡后删除）：
  - **开**：字形被擦到即永久擦除，整条擦完立即停止渲染并停止更新擦除掩码，避免持续累加开销；
  - **关**：仅暂态遮挡被挡住的像素，全部遮住也不消失，元素离开后原位置重新露出。
- 擦除效果同时支持**出 / 入场动画**。

### 四、标签提取替换与多 style 合并

- 字幕行可写 `{tag="字符串内容"}`，脚本层按标签批量提取（`extractByTag` / `SubtitleAPI.worldSurfacesByTag`），并按模组代码替换为指定单条字幕文件（`replaceTagged`）。
- 单文件内合并多种字体，**先核对 style、再看时间轴是否重叠**：
  - **style 相同 + 重叠**：下一条开始点直接替换，上一条整条作废删除；
  - **style 不同**：两条字幕轨同时渲染。

### 五、.sfst 新字段

```
world:true             # 启用世界空间投影
bind:"entity"          # world / block / entity / element
target:"boss_001"      # 绑定目标（id 或坐标）
placement:"face"       # billboard / face / world
crop:"crop"            # crop / fit / fill
world_scale:0.75       # 按全屏百分比缩放
erase:true             # 启用遮挡擦除
remove_when_masked:true# 完全遮挡后删除
erase_enter:300        # 擦除入场动画 ms
erase_exit:500         # 擦除退场动画 ms
tag:["sys","plot4"]    # 标签列表
```

### 六、Credits 增强

- 新增 `total_duration`（秒，支持小数 float）：按「首行第一个字体像素出现 → 尾行最后一个字体像素滚出屏幕」的整段行程自动换算滚动速度。
- `speed` 与 `total_duration` 并存，**优先 speed**；仅总时长模式时按规则自动换算实际滚动速度并触发。
- 新增 `orientation`：`vertical`（竖排，从右往左滚）/ `horizontal`（横排，保持从下往上滚），同时作用于配置、导出与脚本。

### 七、验证

- 自检扩展为 **15 段、1291 项全部通过 / 0 失败**（新增 `verify/V110SelfTest.java` 98 项）。
- **1.20.1 Forge 实测构建通过**：ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0，`gradle build` 全量通过（含 reobfJar）。

## English

### 1. World-Space Projected Subtitles (WorldSurface)

- Subtitles can be drawn as in-scene projection elements bound to 3D coordinates, like cinematic text stuck on block faces or entities.
- Bind types: `WORLD`, `BLOCK` (block + face), `ENTITY` (follows movement), `ELEMENT` (code-generated / fake clientLevel).
- Placement: `BILLBOARD`, `FACE` (face-aligned decal), `WORLD_ALIGNED`.
- Client-side only — works without a server and in fake clientLevels.

### 2. Decal API Classes (added individually by developers, not a toggle)

- `WorldSurface` carries image / GIF / text decals, added via `SubtitleAPI.addWorldSurface(...)`.
- Parameters: bound element, frame size, crop mode (`CROP` / `FIT` / `FILL`), scale (auto-fill by default, or per-screen percentage via API), erasure, font style (reusing styles + custom TTF).
- `KeyframeSurface` for adding the effect at specific keyframes.

### 3. Occlusion Erasure (text_mask whitelist + stop when fully erased)

- Only elements marked with `SubtitleAPI.markTextMask(elementId)` cause erasure; unmarked elements never occlude.
- Per-glyph erasure state machine with enter/exit animation.
- `removeWhenFullyMasked`: when on, erased glyphs are permanent and rendering stops once fully erased (no accumulating mask cost); when off, occlusion is temporary and text reappears when the element leaves.

### 4. Tag Extraction & Multi-style Merge

- `{tag="..."}` markers, batch extract and replace by tag.
- Merge flow: first compare style, then check timeline overlap. Same style + overlap → next line replaces the previous entirely; different styles → both tracks render simultaneously.

### 5. .sfst Fields

`world`, `bind`, `target`, `placement`, `crop`, `world_scale`, `erase`, `remove_when_masked`, `erase_enter`, `erase_exit`, `tag`.

### 6. Credits Enhancements

- `total_duration` (float seconds) auto-derives scroll speed from first-pixel-in to last-pixel-out.
- `speed` takes priority; duration mode converts to real speed automatically.
- `orientation`: `vertical` (scrolls right-to-left) / `horizontal` (scrolls bottom-to-top).

### 7. Verification

- 15 sections, 1291 checks, 0 failures (new `V110SelfTest.java`, 98 checks).
- Forge 1.20.1 full build passed (ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0, including reobfJar).
