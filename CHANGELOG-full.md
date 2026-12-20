# Cinematic Subtitles — 完整更新日志 / Full Changelog (0.2.1 – 1.0.4)

| | |
| --- | --- |
| 适用版本 / Applies to | **1.0.3**（含 0.2.1–1.0.2 全部变更） |
| Minecraft | 1.20.1 |
| Forge | 47.x |
| Java | 17 |
| 基线 / Baseline | 0.2.0（原版反编译基线，未含以下增强） |

> **用法**：本文件是**单页累积日志**，适合「只发布最新 jar + 一页写全历史」的发布方式。`# English` 以下整段可直接粘贴到 CurseForge 的 Changelog 框，`# 中文` 用于国内发布页；两段各自完整、标题层级自洽。若按版本逐个发布，请改用 `changelogs/` 下的分版文件。另附 `CHANGELOG-full-en.md`（纯英文、无提示文字），可直接全选复制。
>
> **Release notes:** This is a single-page cumulative changelog for a "latest jar only + one page of full history" release. Everything under `# English` can be pasted straight into the CurseForge changelog box; `# 中文` is for CN release pages. Both sections are self-contained with their own heading levels. For per-file releases use the individual files under `changelogs/`. `CHANGELOG-full-en.md` is an English-only, paste-ready copy with no notes.

---

# 中文


## 1.0.4 —— fx 独立样式体系 + sfst 新参数 + credits 增强 + 多屏自适应

- **fx 独立样式体系**：特效字与普通 style 完全分离——普通 `style_type` 只走现有 2D 字幕渲染框架；字面纹理 / 3D 立体等效果仅在 fx 模式中配置调用。fontfx JSON 新增 `"style"` 块（fx 独立样式：size / color / source / path / oversample / shift / fallback_external，复用 1.0.3 字体三项全部能力）。`fx_font` 条目只走特效字：字形来自 fx 样式，跳过 outline / glow / shadow / 装饰框 / 粒子 / 常驻动画。
- **sfst 新增条目参数**（`style` / `timeline` / `text` 基础框架不变）：`fx_effect`（独立于 style 的特效 id，不填默认走 style_type 常规样式）、`fx_font:true`（只走特效字）、`pos:[int,int]`（屏幕相对显示坐标，相对屏幕中心偏移，默认正中心；不同 pos 自动独立分组定位）。
- **credits 增强**：`scale`（0.05..8）整体元素缩放——字号 / 行高 / 行距 / 组距 / 内边距 / 图片同步缩放；`title_decor` 标题上下横杠包裹（enabled / char / count / gap，支持布尔与字符简写）；`clip:{x,y,w,h}` 指定截断范围——内容流 / 浮层 / 粒子裁框内，背景图画满屏不受影响（为第四部边框内裁剪演出做准备）。
- **多屏自适应缩放**：非全屏幕布窗把整屏布局按 `min(winW/screenW, winH/screenH)` 缩小并移入窗口内相同相对位置（宽高比不同时居中留边），仍裁剪在窗内。
- **修复**：fontfx JSON id 透传——修复 1.0.2 起 `{"id":"xxx","kind":...}` 的 id 被工厂父 id 吞掉的问题（自定义 id 特效文件此前会注册成内置 id 造成覆盖）；导出同样保留正确 id。
- 自检 **14 段 1193 项全部通过**（新增第 14 段 67 项）；ForgeGradle 1.20.1 实测构建通过（含 reobfJar）。

## 1.0.3 —— 字体三项：OTF 支持 / oversample 高清化 / 缺字回退链

- **OTF 字体支持**：`.ttf` / `.otf` / `.ttc`（取首字体）同一通路加载——实测确认 LWJGL 3.3.1 的 stb_truetype（1.20.1 同版本）完整支持 CFF/OTTO 轮廓（Source Sans 3 独立 JVM 实证：InitFont / 字形索引 / advance / 位图光栅化全部通过），无需 AWT 栅格化备选；加载位置不变，失败回退 `fallback_builtin` → 原生字体。**自定义字体零改动兼容 shooting star 全套特效**。
- **oversample 高清化**：`font.oversample`（默认 2.0，clamp 1..4）——字形按 `size × oversample` 光栅化、绘制缩回 1/oversample，版面尺寸与行宽不变、仅清晰度提升；配合放大 / 立体化 / bloom / LINEAR 平滑更细腻。CJK 大字符集建议 2.0；附 `font.shift_x` / `font.shift_y` 精调（默认 0）。
- **缺字回退链**：`font.fallback_external`（数组或分号/逗号分隔字符串）按顺序**逐字形**回退到备用字体文件，全部缺字再落**游戏原生字体**（反射类型匹配委托原生 provider 列表，探测失败静默降级）；缺字由 `glyphIndex == 0` 识别，不画 tofu 框。F3+T 资源重载后字体缓存自动失效重建。
- 其它：`FontConfig` 新字段 + `copy()` 透传；导出仅非默认值写出、round-trip 无损；清理 `UnboundScreens` 尾部孤儿注释；自检 **13 段 1125 项全通过**（新增第 13 段 51 项）。

## 1.0.2 —— 虚拟幕布 screen_bind + 字体特效系统 fontfx

- **虚拟幕布（screen_bind）**：字幕默认全屏渲染；新增幕布白名单绑定后只在绑定画面渲染。
  - 多屏正确性：双摄像机 / 多画面时，白名单之外一律不渲染，字幕始终叠在非白名单机位底层画幅之上（`order` 控制多窗次序）。
  - 三种粒度：类型级 `bindTypeToScreen` / 样式级 `screen_bind` / 逐句级 `.sfst` `screen_bind`（优先级 逐句 > 样式）。
  - 画幅窗：`CinemaScreen.window(id,x,y,w,h)` 区域裁剪（分屏 / 画中画）；`fullscreen(id)` 全屏主画面。
  - 宿主 API：`ScreenStage.declare/undeclare/setActive/clearActive/registerProvider`（活跃快照 600ms TTL，漏发不闪烁）；`SubtitleAPI.bindTypeToScreen / declaredScreens / activeScreens / boundScreens`。
  - 通配：`"*"` / 空白名单 = 未绑定；未声明幕布名被忽略；类型未注册时 `bindTypeToScreen` 返回 false。
  - Unbound 软依赖桥：安装 unbound 后 7 种 HUD 画面自动映射为 `unbound:<mode>` 全屏幕布（纯反射，未装零开销零日志）。
  - 命令：`/subtitles screens`。
- **字体特效系统（fontfx）**：与动画方案分离的字体演出层；样式 `font_fx` / 逐句 `font_fx_override`；独立目录 `fontfx/*.json`；`extends` 继承；第三方注册与导出。
  - glitch_shift 故障错位（系统台词专用）：RGB 色差重影 + 周期故障波（撕裂跳位 / 微抖 / alpha 闪烁 / 发光抬升），确定性哈希；CPU 3 档 + shader 1 档。**shader 模式** = 离屏 FBO + 内置 GLSL 核心着色器 `cinematic_subtitles:fontfx_post` 逐像素横带撕裂；失败自动回落 CPU。
  - per_char 逐字动画：slam 打字机砸落 / wave 字符波浪 / scatter 单字崩解飞散；每字独立位移/缩放/旋转/alpha/颜色覆盖，行内图片与逐字序全局对齐。
  - extrude 字体立体化：多层渐暗挤出副本成 3D 厚度，tilt_wave 倾角摆动 + glow 脉动；extrude_boss 重立体档。
  - bloom 真辉光（shader）：离屏 8 方向邻域加色光晕，强度/半径/脉动可调。
  - 字体纹理平滑：运行时字体纹理 LINEAR 过滤（GlyphFilterMixin 零侵入等效），pxScale 放大不锯齿；`SubtitleAPI.setFontSmoothing` 开关。
  - 内置 14 套预设随包释放；`/subtitles fontfx` 与 `/subtitles export fontfx [id]`。
  - API：`registerFontEffect / unregisterFontEffect / fontEffect / fontEffects / exportFontEffect`；第三方 shader 钩子 `FontFxRenderHook`、自定义核心着色器 `shaderProgram()`。
- **性能原则**：未绑定零参与（sample 不被调用、不建对象）；FBO 惰性创建（无绑定不占显存）；GL 失败一次性降级 CPU（不再尝试、不刷日志）；全部确定性纯函数求值。
- **验证**：自检扩展为十二段、1074 项全部通过 / 0 失败（新增第 12 段 115 项）；1.20.1 ForgeGradle 实测构建通过（ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0，含 reobf，`BUILD SUCCESSFUL`），产物 `cinematic_subtitles-1.0.2.jar`（class major 61）。


## 1.0.4 — Standalone fx style + new sfst params + credits enhancements + adaptive multi-screen

- **Standalone fx style**: effect text is fully separated from normal style — `style_type` keeps the existing 2D subtitle pipeline; texture / 3D extrusion effects are configured only in fx mode. fontfx JSON gains a `"style"` block (size / color / source / path / oversample / shift / fallback_external — full 1.0.3 font capabilities). With `fx_font` enabled the line renders purely as effect text: glyphs come from the fx style; outline / glow / shadow / decoration / particles / idle layers are skipped.
- **New sfst entry params** (`style` / `timeline` / `text` unchanged): `fx_effect` (effect id independent from style; absent → normal style rendering), `fx_font:true` (pure effect text), `pos:[int,int]` (screen-relative position offset from center; default center; different pos values group separately).
- **Credits enhancements**: `scale` (0.05..8) shrinks fonts / line heights / spacings / paddings / images together; `title_decor` wraps titles with dashed bars (enabled / char / count / gap, boolean and char shorthands supported); `clip:{x,y,w,h}` scissor-clips content, overlays and particles inside the box while the background still fills the screen.
- **Adaptive multi-screen**: non-fullscreen screen windows render the full-screen layout scaled by `min(winW/screenW, winH/screenH)`, moved into the window at the same relative position (centered letterbox on aspect mismatch), still clipped inside.
- **Fix**: fontfx JSON ids now thread through correctly (since 1.0.2 a custom id was silently replaced by the factory parent id, clobbering builtins); exports keep the right id too.
- Self-test **14 segments, 1193 assertions passing** (new segment 14, 67 assertions); ForgeGradle 1.20.1 full build verified (incl. reobfJar).

## 1.0.3 — Font trio: OTF support / oversample sharpening / missing-glyph fallback chain

- **OTF support**: `.ttf` / `.otf` / `.ttc` (first face) load through one pipeline — verified that stb_truetype shipped with LWJGL 3.3.1 (the 1.20.1 version) fully supports CFF/OTTO outlines (validated with Source Sans 3 in a standalone JVM test); **custom fonts work with the full Shooting Star effect set unchanged**.
- **Oversample sharpening**: `font.oversample` (default 2.0, clamped 1..4) rasterizes glyphs at `size × oversample` and scales back on draw — layout unchanged, only sharpness improves; plus `font.shift_x` / `font.shift_y` tuning.
- **Missing-glyph fallback chain**: `font.fallback_external` falls back per glyph through ordered font files, then the **game native font** (reflection delegation, no tofu); caches rebuild after F3+T.
- Misc: exports write keys only when non-default, lossless round-trip; self-test **13 segments, 1125 assertions passing** (new segment 13, 51 assertions).

## 1.0.2 — Cinema screens (screen_bind) + font effect system (fontfx)

- **Cinema screens (screen_bind)**: subtitles render fullscreen by default; with a screen whitelist bound they only render on bound viewports.
  - Multi-screen correctness: with dual cameras / multi-viewports nothing renders on non-whitelisted tiles, and subtitles always stack above the base frame of non-whitelisted tiles (`order` sequences multi-windows).
  - Three granularities: type-level `bindTypeToScreen`, style-level `screen_bind`, per-line `.sfst` `screen_bind` (line > style).
  - Windowed screens: `CinemaScreen.window(id,x,y,w,h)` clips into any region (split-screen / PiP); `fullscreen(id)` is a fullscreen master.
  - Host API: `ScreenStage.declare/undeclare/setActive/clearActive/registerProvider` (active snapshot with 600 ms TTL — a missed frame doesn't flicker); `SubtitleAPI.bindTypeToScreen / declaredScreens / activeScreens / boundScreens`.
  - Wildcards: `"*"` / empty whitelist = unbound; undeclared ids ignored; `bindTypeToScreen` returns false for unregistered types.
  - Unbound soft-dep bridge: with unbound installed its 7 HUD modes map to `unbound:<mode>` fullscreen screens (pure reflection, zero overhead / zero logs when absent).
  - Command: `/subtitles screens`.
- **Font effect system (fontfx)**: a staging layer separate from animation presets; style `font_fx`, line `font_fx_override`; dedicated `fontfx/*.json` directory; `extends` inheritance; third-party registration & export.
  - glitch_shift (system lines / boss system layer): RGB chromatic ghosting + periodic glitch waves (tear jumps / jitter / alpha flicker / glow lift), deterministic hashing; 3 CPU tiers + 1 shader tier. **Shader mode** = offscreen FBO + built-in GLSL core shader `cinematic_subtitles:fontfx_post` with per-pixel band tearing; automatic CPU fallback on failure.
  - per_char animations: typewriter slam / glyph wave / scatter disintegration; per-char dx/scale/rotation/alpha/color override, globally indexed across inline-image runs.
  - extrude: layered darkening extrusion copies for 3D thickness, tilt wobble + glow pulse; `extrude_boss` heavy tier.
  - bloom (shader): true additive glow via 8-direction neighborhood sampling; strength / radius / pulse tunable.
  - Font texture smoothing: runtime LINEAR filtering on font textures (zero-intrusion GlyphFilterMixin equivalent) — smooth pxScale upscaling; toggle via `SubtitleAPI.setFontSmoothing`.
  - 14 built-in presets released with the jar; `/subtitles fontfx` and `/subtitles export fontfx [id]`.
  - API: `registerFontEffect / unregisterFontEffect / fontEffect / fontEffects / exportFontEffect`; third-party shader hooks via `FontFxRenderHook` and custom core shaders via `shaderProgram()`.
- **Performance principles**: zero participation when unbound (sample never called, no objects); lazy FBOs (no VRAM when idle); one-shot CPU fallback on GL failure (no retries, no log spam); fully deterministic pure-function evaluation.
- **Verification**: self-tests extended to twelve stages, 1074 assertions all passing / 0 failures (new stage 12, 115 checks); real 1.20.1 ForgeGradle build verified (ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0, incl. reobf, `BUILD SUCCESSFUL`), artifact `cinematic_subtitles-1.0.2.jar` (class major 61).

## 1.0.1 — 模糊渐显/渐隐动画 / 独立装饰特效 decorates / 配置函数

- **模糊动画**：新增 `blur_in`（渐显模糊入场，失焦半透明 → 渐渐清晰，模糊强度 1→0，接入包络末端收敛无闪烁）与 `blur_fade_out`（模糊渐隐出场，清晰 → 模糊透明，终点 alpha=0 不回弹）。参数 `radius`（默认 4px）。两者与既有动画一样可用 `animations/*.json` 配置、被台词 `animation:"id"` 引用。
- **模糊采样层 `BlurField`**：纯 Java 同心环采样，把模糊强度转成带 alpha 权重的错位副本；强度 0 收敛到单个锐利副本（零开销），强度越高副本越多越分散，采样预算上限 25。
- **独立装饰特效 `decorates`**：新增 `DecorationEffect`，一条装饰 = 一张 PNG/GIF + 运动参数，绑定到字幕后在包围盒附近叠加绘制。资源来源 `auto`/`file`/`resource`，GIF 按 `fps` 取帧；尺寸支持像素或相对包围盒比例。
- **移动/旋转/缩放**：各自可配「幅度 + 速度」——`move`（amplitude_x/y、speed_x/y、wave: sine/triangle/saw）、`rotate`（amplitude_deg、speed_deg；幅度 0 + 速度非 0 = 匀速旋转）、`scale`（amplitude、speed、wave）。
- **独立配置与导出**：装饰放 `config/cinematic_subtitles/decorations/*.json`（复数，与 styles/animations 并列），随包 3 套预设 `spin_runes`/`float_sparkles`/`pulse_halo`；`/subtitles export decoration [id]` 单独导出、`/subtitles decorations` 列出全部。
- **附加到样式**：样式新增 `decorate_ref`（或 `decorate`），API `attachDecoration(type, id)`；`front:false` 画在字幕后。
- **第三方扩展与配置函数**：装饰带 `customParams` 随导出原样写回、`extends` 可基于内置派生；新 API `registerDecoration` / `registerDecoration(id, json)` / `decoration(id)` / `decorations()` / `exportDecoration(id)`，以及 `registerDecorationMotion(id, 配置函数)` 完全自定义运动求值（含 `unregisterDecorationMotion`）。
- **验证**：自检扩展为十一段、959 项全部通过 / 0 失败。另以 ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 完成 1.20.1 / Forge 47.3.0 全量构建（含 reobf，`BUILD SUCCESSFUL`，class major 61）；修正 `ParticlePainter` 中 `SourceFactor`/`DestFactor` 改为 `GlStateManager` 内部枚举引用、`SubtitleRenderer` 装饰锚点第 4 参 `0.0F`→`0` 两处编译缺陷，构建后已还原临时移除的 foojay 插件。

## 1.0.0 — 全新 .sfst 对象块格式 / 样式与动画分离 / 独立动画方案 / 第三方注册与导出

### 重大变更（.sfst 格式重做）

- **`.sfst` 全面改为对象块格式**：旧的 `.sfst` 与 `.srt` 三行结构太像、多条文字难以辨认，现彻底重做。每个条目是一个 `{ ... }` 对象，字段顺序随意、大小写不敏感：`style:"样式注册id"`、`timeline:[开始 - (可选)结束]`、`text:"内容（保留全部转义，\n 换行）"`、可选 `animation:"动画注册id"`。`text` 完整保留 `{#色值}` / `{time}` / `{mc:...}` / 裸 `§` / `{img:...}` / `{lang:...}` / `\n`；`timeline` 兼容 `HH:MM:SS,mmm` / `MM:SS.xx` / `[MM:SS.xx]` / 纯秒数，结束可省略自动补到下一条开始；空行与 `#` / `//` 注释被忽略，行内 `{标签}` 不再误判为块边界。**完全兼容旧三行块**：未发现对象块时自动回落，老字幕无需迁移。
- **字段逐句动画覆盖**：台词自带的 `animation:"id"` 优先于样式引用的动画方案，未注册时安全回落到样式自带动画。

### 新增（样式与动画分离）

- **字形样式与动画彻底分离**：`style` 只负责字形层——字色、字号、排版、描边、文字装饰（发光、图案装饰）、字体样式；动画独立负责**入场 / 出场 / 常驻**三类效果（霓虹闪烁 `neon_flicker`、震动 `shake`、炫光 `shimmer`、打字机、故障、弹入、粒子消散等）。
- **独立动画方案 `AnimationPreset`**：可用独立 JSON（`config/cinematic_subtitles/animations/*.json`）或代码配置，与字形样式目录 `styles/` 并列（复数命名便于区分）。方案含 `entry` / `exit` / `idle` 三段（各带 `preset` / `duration` / `params`），并带 `custom` 段承载第三方参数。随模组附带 5 套开箱即用预设：`neon_intro` / `typewriter_reveal` / `pop_shake` / `glitch_cut` / `soft_blink`。样式可用 `"animation_ref": "id"` 引用方案。
- **`extends` 继承**：样式 / 动画方案可基于本模组自研预设派生新风格，只覆盖少数参数；动画继承按参数逐键合并——未设置的段完整继承基底，同名 preset 的 `params` 逐键覆盖。

### 新增（第三方注册与导出）

- **第三方注册全新样式 / 动画**：API 新增 `registerAnimationPreset(...)` / `registerAnimationPreset(id, json)` / `registerStyle(id, json)` / `styleTemplate(id)` / `animationPreset(id)`，第三方可用自己的配置方案完整注册，也可用本模组自研样式副本改造或用 `extends` 派生。
- **自定义参数透传导出**：样式与动画方案都带 `customParams`，第三方任意参数（数值 / 布尔 / 字符串 / Map / List）随导出原样写回 JSON。
- **指令导出**：`/subtitles export style [id]` / `export animation [id]` / `export both <styleId> <animationId>` 分别写入 `styles/`（既有目录）、`animations/`（新增目录），不写 id 导出全部；新增 `/subtitles animations` 列出全部方案。API 对应 `exportStyle` / `exportAnimationPreset` / `exportStyleAndAnimation`。导出时样式只写 `animation_ref` 引用，不再内嵌动画。

### 改进与验证

- 新增示例 `demo_v1.sfst` 演示对象块格式，随模组自动释放。自检扩展为十段 **873 项全部通过 / 0 失败**。全量 `javac` 复核：报错全部为缺少外部依赖，新代码零语法 / 签名错误。

---

## 0.2.7 — 描边渐变发光 / 保留隐藏 old_glow / 修复字体闪烁

### 修复

- **glow 不再是「字体重影」**：旧版发光是把整段文字在**单一半径的 8 个方向**各画一遍、全部用同一个低透明度，肉眼看到的是 8 个离散字形副本，边缘生硬。现改为**描边渐变发光**——多层同心描边环，半径从内到外递增、每层透明度递减（内亮外淡），每环的采样点随周长增多以保证光带连续。叠加结果是从文字边缘向外平滑淡出的柔光，近似高斯辉光，不再是等亮度的字形复制。
- **修复「字体有时候闪一下然后再出现」**：`neon_flicker` 等入场动画在窗口末端 alpha 仍可能落在暗帧，而旧逻辑在 `time < start + 入场时长` 这个**开区间**之外就不再应用动画，导致 `RenderParams.alpha` 从暗帧值直接跳回默认 `1.0`。最后一帧落在亮帧还是暗帧取决于帧率，因此表现为「有时候」闪一下。现在入场窗口末端会按 smoothstep **平滑收敛回中性**，窗口关闭前后无缝衔接。
- **修复「渐隐后突然闪一下然后消失」**：同上根因在短句（句长小于入场时长）时更明显——入场与出场窗口重叠，入场窗口在渐隐进行中突然关闭，把 alpha 从暗帧拉回 `1.0`。收敛修复后渐隐过程单调、不再回弹。
- **修复出场动画与可见终点不对齐**：`compose` 此前接收 `visibleEnd` 参数却完全没用，出场以 `entry.getEnd() + 固定时长` 归一化，而字幕实际在 `visibleEnd`（会被下一句开始时间截断）消失，导致「渐隐没走完就突然消失 / 边界回弹」。现在出场窗口以 `visibleEnd` 为终点，渐隐总在字幕移除那一刻恰好归零，越过终点后保持终态 0、不回弹。

### 新增

- **渐变发光层规划器** `GlowLayers`（纯 Java）：`glow_radius` 越大层数越多（2~6 层），采样点总数受预算约束（上限 96），避免一行文字被复制上百次拖垮帧率；`intensity > 1` 能真正提亮光环而不被提前截平。呼吸脉冲 / 动画发光倍率照常叠加。
- **隐藏开关 `old_glow`（保留旧版重影）**：如需切回旧版「单半径 8 方向等亮重影」做对比 / 回归测试，在 `font` 或 `glow_effect` 段加 `"old_glow": true`，或写 `"glow_mode": "old"`（别名 `legacy` / `classic`）。默认关闭（即默认用新的渐变发光）。`glow_effect` 与 `font` 任一方开启即生效。这是隐藏配置，不写进正式样式模板。
- **动画窗口连续性包络** `AnimationEnvelope`（纯 Java、确定性）：统一管理入场进度、末端收敛权重、以 `visibleEnd` 为基准的出场窗口与终点保持，保证 alpha 序列逐帧连续、无孤立尖峰，暂停 / 恢复 / 跳时间都不跳变。
- 新增示例样式 `glow_gradient_demo.json`（渐变发光 + 呼吸脉冲，并在注释里说明隐藏 `old_glow` 写法），随模组自动释放。

### 改进

- 自检扩展为八段 **810 项全部通过 / 0 失败**（新增第 8 段 92 项：渐变环的半径 / 透明度单调性与采样预算、`old_glow` 三种配置写法解析、`AnimationEnvelope` 收敛与终点连续性、`compose` 逐帧无闪烁——并用内联复刻的**旧版逻辑做对照**，用「末端不收敛但无固有阶跃」的自定义动画精确证明窗口关闭跳变已消除）。
- 全量 `javac` 复核：100 条错误全部为缺少 MC / Forge / Gson / slf4j 外部依赖，新代码零语法或签名错误；24 个 JSON 全部合法。

## 0.2.6 — 多格式共存 / 首选格式 / {lang:} 本地化 / LRC 结束时间轴

### 新增

- **一条字幕可共存多种格式**：同一个逻辑字幕 id 下可以同时放 `.srt`、`.sfst`、`.lrc`、`.json`（json 键值化）四份文件，再加一份**代码内嵌**字幕表，播放时按「首选格式」挑一份。新增纯 Java 的 `SubtitleLibrary`（变体注册、分层偏好、回落）与 `SubtitleFormat` 枚举（含 `subrip` / `kv` / `code` 等别名、固定回落顺序 `srt → sfst → lrc → json → inline`）。
- **分组 `root.json`**：在 `config/cinematic_subtitles/subtitles/<分组>/` 里放 `root.json`，用 `default_format` 设置该分组的首选字幕格式（**默认 srt**），用 `preferred` 对分组内逐条字幕覆盖，还可用 `type` 指定该分组默认字幕样式。平铺在 `subtitles/` 根目录的旧文件继续可用（根目录 `root.json` 作为「默认分组」）。
- **第三方模组代码指定默认格式**：`SubtitleAPI.setDefaultSubtitleFormat("lrc")` 设置全局默认；`registerEmbeddedSubtitle(id, table)` / `registerEmbeddedSubtitle(id, format, content)` 把字幕直接内嵌在代码里，与同 id 的文件变体共存且不会被 `/subtitles reload` 清掉。
- **玩家自主修改每条字幕的首选格式**：`/subtitles prefer <id> <format>` 写入 `config/cinematic_subtitles/subtitle_preferences.json`（也可手改文件），`PLAYER` 层为最高优先级。
- **资源包覆盖**：在自己的资源包里放 `assets/cinematic_subtitles/subtitle_formats.json`，用 `preferred`（逐条字幕 id）、`groups`（整个分组）、`default_format`（全局）覆盖每条已注册字幕的首选格式类型；每次播放都会重新读取，因此游戏内 **F3+T 重载资源包后立即生效**。
- **优先级规则**：逐条显式偏好 `PLAYER > RESOURCE_PACK > GROUP_ROOT`；默认格式 `PLAYER > RESOURCE_PACK > GROUP_ROOT（分组 root.json） > API_GLOBAL（模组代码） > 内置 srt`。显式偏好始终优先于任何默认格式；若首选格式在该 id 下不存在，按 `srt → sfst → lrc → json → inline` 自动回落到第一个存在的变体。
- **`{lang:键名}` 原版本地化**：任意来源（`.sfst` / `.srt` / `.lrc` / `.json` / 命令 / API / credits）的正文里都能直接写 `{lang:cinematic_subtitles.demo.greeting}`，渲染前用原版语言文件（`I18n`）展开。展开发生在换行解码与行内着色之前，所以翻译出来的文本里仍可写 `{#色值}`、`{mc:}`、裸 `§`、`{img:}`、`\n`；展开后的文字正常参与打字机动画。兼容 `{lang=...}` / `{translate:...}` / `{i18n:...}` / `{tr:...}`，`{{` 转义不展开，翻译结果不再递归展开（防自引用死循环）。导出的 SRT 也会展开，不会留下标签。
- **JSON 直接写本地化格式，无需 `{lang:}` 标签**：条目可把 `text` 改成 `lang`（或 `lang_key` / `translatable`），也可写成 `{"text":{"lang":"键名"}}`、`"text":"键名" + "translatable":true`；数组元素可以就是一个本地化键字符串；整张表还能写成 `{"lang":["键1","键2",...]}` 的纯本地化格式（按顺序每条 3 秒）。旧有的 `key` / `translation` / `i18n` 字段保持兼容。
- **LRC 行尾 `[结束时间轴]`**：在每一句末尾额外加一个 `[MM:SS.xx]` 即可得到与 SRT / SFST 一致的时间区间，例如 `[00:01.00]歌词[00:04.50]` 表示 1.00s ~ 4.50s；不写则完全沿用 LRC 默认规则（持续到下一行开始，末条 +3 秒），旧文件逐字节兼容。支持行首多时间戳 + 行尾结束戳（同一句在多个时间点显示、统一结束），结束早于开始时自动夹紧。
- **命令**：`/subtitles play <id>` 不带扩展名即按已注册字幕 id 播放（自动选格式），带扩展名仍按明确文件播放（旧行为不变）；新增 `/subtitles formats` 列出已注册字幕、共存格式、当前首选格式与来源，`/subtitles reload` 同步重建字幕库。
- 新增示例：分组 `demo_pack/`（同一 `intro` 的 4 种格式 + `root.json`）、`demo_lang.sfst` / `demo_lang.json` / `demo_lang_keys.json`（本地化写法大全）、`demo_lrc_range.lrc`（结束时间轴）、玩家偏好模板与资源包覆盖示例，以及中英双语演示语言键。

### 改进

- 自检扩展为七段 **718 项全部通过 / 0 失败**（新增第 7 段 198 项：`{lang:}` 展开与零宽/转义/防循环/导出、LRC 区间与多时间戳/夹紧/旧文件兼容、JSON 的 4 类 lang 写法与纯本地化格式、格式枚举、SubtitleLibrary 优先级与回落与内嵌、`root.json` 与偏好文件解析、目录扫描、共存分组端到端解析）。
- 全量 `javac` 复核：100 条错误全部为缺少 MC / Forge / Gson / slf4j 外部依赖，新代码零语法或签名错误。

## 0.2.5 — 关键帧动画 / 资源粒子 / 发光特效 / Credits 嵌套子标题

### 新增

- **关键帧动画（剪辑软件式）**：样式 JSON 顶层 `keyframes` 数组可为字幕文字配置移动 / 缩放 / 旋转 / 渐变，字段 `time`（相对该句出现时刻的秒）、`dx` / `dy`、`scale`、`rotation`、`alpha`、`easing`。采样规则与剪辑软件一致：首帧前保持第一帧、末帧后 hold、帧间按缓动曲线插值、**未写的通道自动沿用上一帧**。缓动支持 `linear` / `ease_in` / `ease_out` / `ease_in_out` / `step`。位移与渐变直接叠加，缩放 / 旋转绕行包围盒中心做变换，不干扰排版。

  ```json
  "keyframes": [
    { "time": 0,   "dy": 24, "scale": 0.6, "rotation": -6, "alpha": 0, "easing": "ease_out" },
    { "time": 0.8, "dy": 0,  "scale": 1,   "rotation": 0,  "alpha": 1 },
    { "time": 3,   "dx": 14, "alpha": 0 }
  ]
  ```

- **图片关键帧**：`InlineImage` 同样可挂 `keyframes`（JSON 配置图），或在行内用紧凑写法 `kf=`，例如 `{img:file:a.png|kf=0@0,20,0.6,-6,0;0.8@0,0,1,0,1;3@14}`。横排、竖排、字幕正文与 Credits 滚动流中的图片全部生效。
- **资源素材粒子 `particles`**：可用任意已注册的图片 / GIF 作为字幕周围的粒子（GIF 会让粒子逐帧换图）。样式级 `particles` 的区域跟随字幕包围盒，Credits 级 `particles` 的区域为全画面。参数齐全：`path`、`count`、`size` / `jitter`、`lifetime`、`speed`、`direction`（`up` / `down` / `outward` 辐射 / 自定义角度）、`angle_jitter`、`gravity`、`drift_x`、`alpha`、`fade_in` / `fade_out`、`spin`（自转）、`tint`（着色）、`additive`（加色混合）、`front`（字幕前 / 后）、`margin`。粒子场是**确定性**的纯 Java 求值：同一时间输入永远得到同一输出，暂停 / 跳时间不会跳变。
- **自定义发光特效 `glow_effect`**：`color` / `radius` / `intensity` / `pulse_period`（呼吸脉冲周期）/ `pulse_min` / `pulse_max`。渲染时覆盖光晕颜色与半径，并按强度 × 正弦脉冲求倍率；横排、竖排逐字、Credits 全部生效。
- **Credits 嵌套子标题 `sections`**：节的 `items` 可混排 **String 正文 / InlineImage 图片 / 嵌套子节**，因此纯文本节、纯图片节、图文混排节都允许；子标题可无限层嵌套，且**每层可独立指定样式**（`style` 引用已注册样式名，或 `style_override` 内联样式，否则继承父层 / 默认样式）。`hasContent()` 校验「至少一条正文」，解析时无正文会告警；旧 `groups` 配置完全向后兼容。Credits 元素同样支持样式级关键帧 + 图片关键帧 + 发光特效。
- 新增示例 `keyframes_demo.json`、`particle_glow_demo.json`、`credits_nested.json`（含两层嵌套配音组）、`demo_keyframes.sfst`，均随模组自动释放。

### 改进

- 自检扩展为六段 **520 项全部通过 / 0 失败**（新增第 6 段 103 项：缓动曲线、关键帧采样与紧凑写法、粒子确定性与重力 / 生命周期包络、发光脉冲、嵌套节展开与样式继承、JSON / SFST 解析）。
- 全量 `javac` 复核：所有编译错误均为缺少 MC / Forge / Gson 外部依赖所致，新代码零语法或签名错误。

## 0.2.4 — `{img:...}` 行内插图 / `.sfst` 多样式整合 CG

### 新增

- **`{img:file:...}` / `{img:resource:...}` 任意字幕正文行内插图 / GIF**：在标记位置插入图片并把后面的文字顶开，纯图片也能单独成一行。
  - `file:` 只查外部文件（绝对路径，或相对 `config/cinematic_subtitles/`、其 `images/` 子目录、游戏目录），找不到静默跳过；`resource:` / `res:` 只查 MC 资源包（`namespace:path` 或本 mod 的 `textures/` 简写）；不写前缀为 `AUTO`，先找文件再回落资源包。
  - 参数用 `|` 分隔：`w` / `h`（px、屏幕比例、`auto`）、`fit`（`stretch` / `cover` / `contain` / `native`）、`fps`（GIF 固定帧率覆盖）、`alpha`、`gap`（与左右文字留白）、`align`、`x` / `y`；也可用 `path=` / `src=` 把定位串写进参数，例如 `{img:path=foo.png|src=resource}`。
- **零宽锚点**：图片标记与 `{#色值}`、`{mc:...}`、裸 `§` 共用同一个解析器，整体消费，不产生可见字符、不进入纯文本、不占打字机预算。图片挂在纯文本 code point 索引上；`splitLines()` / `limit()` / `slice()` / `withCharTint()` 都会携带并重映射锚点，因此 `\n` 换行、打字机截断、炫光着色都不会让图片错位或丢失，超出打字进度的图片与未打出的文字一起被裁掉。
- **占位顶开**：`InlineImageLayout` 把一行切成「文字段 / 图片段」交替的 Piece 序列，图片占主方向长度并撑大行高 / 列宽；横排顶开后面的字，竖排顶开后面的字格。与行内着色、`{-end}`、`{mc:}`、`§`、`\n`、三种常驻动画、旋转、溶解、描边全部兼容，导出 SRT 会自动剥掉图片标记。
- **`.sfst` 多样式整合成一个 CG**：一个文件内每个块可指定不同样式，全部进同一张 `SubtitleTable` → 同一个 `SubtitleInstance` → 同一条时间轴，按顺序播放、统一暂停 / 终止 / 打断。于是同一段 CG 里可以同时出现「顶部旁白 + 底部对白 + 左侧竖排歌词 + 居中标题」。
- 新增示例 `demo_inline_images.sfst`（语法大全）与 `demo_cg.sfst`（7 个块、4 种样式、含行内图片的完整 CG）；`/subtitles play demo_cg.sfst` 可直接观看。片尾字幕正文与组标题里直接写 `{img:...}` 同样生效，与 `credits.json` 里 `members` 的结构化 `image` / `images` 配置等价，两种写法可混用。

### 修复

- **修复混用样式时布局被统一的缺陷**：原先 `renderLines()` 里布局永远取整表默认 type 的 `LayoutConfig`，`typeOverride` 只换了字体 / 颜色 / 动画，锚点、横竖排、行距、偏移全被统一，导致所有句子挤在同一位置、横排竖排只能二选一。现在每个 `VisualLine` 携带**自己那一句**的 `LayoutConfig`，由 `LineGrouping` 按布局签名把连续且签名相同的行分组，各组按自己的锚点 / 横竖排 / 行距 / 偏移独立定位。布局完全相同的句子仍走同一组，结果与旧版逐字节一致，无回归。
- `ImageTexture.resolve(path, source)` 显式区分 `FILE` / `RESOURCE` / `AUTO`，缓存键带上来源，避免同名路径在两种来源之间互相串图。

### 改进

- 自检扩展为五段 **417 项全部通过 / 0 失败**（新增第 2 段 103 项：语法 / 零宽 / 锚点重映射 / 流布局 / 分组），集成自检用真实 `SfstParser` 验证 `demo_cg.sfst`：7 个块、4 种样式、时间轴递增、全部落在同一张表 / 同一条轨道，不会被拆成互相打断的多个实例。

## 0.2.3 — Credits 图片与 GIF / 原版 `§` 格式 / 常驻动画

### 新增

- **Credits 正文段插图 / GIF 动图**：`groups[].members` 的每条正文段可携带 `image` 对象，或用 `images` 平行数组一一对应，也支持纯图片段。图片**参与滚动流布局**，占据一块垂直高度并把后续正文顶开，不会重叠。宽高支持屏幕像素 `320` / `"320px"`、屏幕比例 `"30%"` / `0.3` / `"25%w"` / `"25%h"`，以及按原图比例推算的 `"auto"`；`fit` 提供 `stretch`（拉伸）、`cover`（等比填满后居中裁剪）、`contain`（完整显示留白，默认）、`native`（原图像素）。另有 `align`、`position`（`after` / `before`）、`spacing_above` / `spacing_below`、`offset_x` / `offset_y`、`alpha`、`fps` 等参数。
- **图片来源与 GIF**：`path` 支持绝对路径、`config/cinematic_subtitles/` 相对路径及其 `images/` 子目录、游戏目录相对路径，最后回落到 MC 资源包（`namespace:path` 或本 mod 的 `textures/` 简写）。GIF 用 JDK `ImageIO` 逐帧解码并按 disposal 方式合成，每帧注册为 `DynamicTexture`，按字幕已显示时间取帧（`fps > 0` 可覆盖自带帧延迟）。背景图 `background.fit` 与 `overlay_images` 走同一贴图源，同样支持 GIF 与 fit。随附可直接使用的 `demo_badge.png` / `.gif`。
- **原版 `§` 格式兼容**：正文支持 `{mc:原版预设颜色值/§字体}` 与裸 `§` 两种写法，含 16 色码、颜色名（`red` / `dark_red` / `gold`）、直接色值 `#RRGGBB`、样式码或名字（粗体 / 斜体 / 下划线 / 删除线 / 混淆字）、`reset`、组合（`§c§l`）以及 1.16+ 的 `§x§F§F§5§5§A§A` 自定义 RGB。三层颜色可叠加：`{-end}` 还原整句基础色，`§r` 只清裸 `§` 层回到标签层颜色。
- **每个 type 独立的常驻动画 `idle_animation`**：挂在任意样式 JSON 顶层，字幕停留在屏幕上的整个期间持续生效，与只播放一次的入场 / 退场动画互不干扰。
  - `shake`：`amplitude_x` / `amplitude_y`（像素幅度）、`speed`（每秒周期数），两组不同频率正弦叠加出 X / Y 抖动。
  - `blink`：`period`（一次明暗周期毫秒）、`min_alpha`（最低透明度 0..1），三角波循环。
  - `shimmer`：`band_width`（高亮字格宽度）、`color`、`gap`（两组炫光间字格数）、`speed_tick`（每 tick 前进字格数），高亮带扫过文字。
- 新增三个可直接使用的样式 `idle_shake.json` / `idle_blink.json` / `idle_shimmer.json`，示例字幕 `demo_mc_format.sfst`，以及 API `clearImageCache()` / `setIdleAnimation(type, config)` / `idleAnimation(type)`；`reloadStyles()` 会自动释放贴图缓存。

### 修复

- 修复逐段 / 逐字绘制时 `§` 与其后的码字符被当成可见字符画成乱码、并错误计入宽度与打字进度的问题。格式码现在是**零宽标记**：不产生可见字符、不进入纯文本、不占打字机预算，只给整段文字附带颜色与样式。
- 修复字体样式位（粗体等）在逐字绘制时丢失的问题：整段转成 MC 的 `Style` 后每个字符都带样式，粗体带来的额外字宽正确计入段间游标。

### 改进

- 常驻动画求值器是**纯函数、确定性**的（只依赖字幕已显示时间），不读随机数或系统时钟，因此暂停 / 恢复时画面不跳变；炫光在打字机截断之后应用，只作用于当前可见字符，竖排逐字取色同样生效。
- 远程 credits JSON 同步支持图片语法；导出 SRT 时自动剥离格式码。所有来源（LRC / SRT / JSON / SFST / 命令 / API / 本地化 / credits）自动生效。

## 0.2.2 — `.sfst` 自定义格式 / `\n` 手动换行

### 新增

- **`.sfst` 自定义字幕格式**：每个条目为一个三行块 —— 第 1 行字体样式名、第 2 行时间轴、第 3 行起正文。样式名写入该句的 `typeOverride`，因此**每一句都能单独指定字幕样式**；也支持 `type: dialogue` / `type=dialogue` 写法，或省略该行以使用整表默认 type。
- **时间轴兼容多种写法**：SRT 风格 `00:00:01 - 00:00:04`、带毫秒 `00:00:05.500`（`.` 或 `,`）、LRC 风格 `[01:23.45] - [01:27.00]`（可带方括号）、纯秒数 `15 - 18`；分隔符兼容 `-` / `-->` / `~` / `至` / `到`。结束时间可留空（或写 `-` / `?`），自动补到下一条开始时间，末条补 3 秒。
- **`\n` 手动换行**：任意台词里写字面的 `\n`（反斜杠 + n）即可换行，无需把一条字幕拆成多个条目。支持 `\N` / `\r` / `\R`，`\\n` 显示字面 `\n` 两个字符，`\\` 输出单个反斜杠，其它组合（如 `C:\path`）原样保留；文件里的真实换行 / CRLF 会归一化。
- **API 与命令**：`SubtitleAPI.triggerFromSfst(...)` / `triggerFromSfstString(...)` / `triggerFromFile(...)` 支持 `.sfst`，`decodeNewlines(String)` 可提前解码；`/subtitles play demo_styles.sfst [兜底type]` 直接播放。模组首次启动会把 `demo_styles.sfst` 释放到 `config/cinematic_subtitles/subtitles/`。

### 改进

- 换行解码集中在**渲染层唯一一处**（在解析颜色标记之前），因此 `.lrc` / `.srt` / `.json` / `.sfst`、本地化键、命令、API 以及片尾字幕的标题与成员名单全部自动支持，且与行内着色可以叠加；换行符计入打字机进度（占 1 个字符）。
- `.sfst` 以**时间轴行**为锚点切块：条目之间写不写空行都能正确切分，正文占多个物理行时不会被下一条的样式行吞掉；以 `#` 或 `//` 开头的行视为注释。
- `/subtitles export` 生成的 SRT 会把手动换行写成标准的 `\N` 并剥掉行内颜色标记，仍可被其它播放器正确识别。
- 移除了命令里原有的 `replace("\\n", "\n")`，避免重复解码破坏 `\\n` 转义。

## 0.2.1 — 色值换算 / 行内着色

### 新增

- **色值十六进制 ↔ 十进制自动换算**：样式 JSON 中的 `#RRGGBB`、`0xRRGGBB`、十进制整数（如 `16777215`）、3 位简写 `#F0F`、8 位 ARGB 写法全部统一解析；不带 alpha 的值自动补 `0xFF`，8 位写法按 ARGB 读取并保留半透明。
- **行内着色语法 `{标签或色值}内容{-end}`**：同一句里可分段换色，`{-end}`（兼容 `{reset}` / `{end}` / `{-}` / `{/}`）还原为整句基础色。标记支持 `{#5c668e}`、`{0x5c668e}`、`{16777215}`、`{time}` 等写法；`{{` / `}}` 转义出字面花括号；未注册的标签会被吞掉而文字保留。例：`{#5c668e}星辰大海{time}11:45:14{-end}你好世界`。
- **颜色标签表**：全局 `config/cinematic_subtitles/color_tags.json`（首次启动自动释放模板，`time = #00662c`），样式 JSON 顶层可用 `color_tags` 局部覆盖，也可通过 `SubtitleAPI.registerColorTag(...)` 在代码里注册。优先级为「样式局部 > 全局」。
- 新增示例台词 `demo_inline_colors.json`，以及 `SubtitleAPI.decodeNewlines(...)` 等色值 / 标签工具方法。

### 修复

- 修复**不透明白被判为透明**导致整行不绘制的问题：`0xFFFFFFFF` 在 Java int 里恰好等于 `-1`，而绘制层把 `-1` 当作「跳过绘制」哨兵；现在删除该哨兵，改由 alpha 判断，`#FFFFFF` / `0xffffff` / `16777215` / `-1` 都能正确显示为白色。
- 修复十进制色值被当作 8 位十六进制读取的问题（原先 `16777215` 会被解析成 `0x16777215`，alpha 只有 `0x16`，几乎全透明）。

### 改进

- 行内着色标记**不占打字机字符预算**：按字符截断时颜色分段仍被正确保留；横排按段绘制并精确累加横坐标，竖排逐字取色，`char_spacing`、描边、发光、旋转、溶解照常工作。
- 解析统一在渲染层完成，因此 `.lrc` / `.srt` / `.json` 字幕表、本地化翻译键、`SubtitleAPI.trigger*`、命令以及片尾字幕（credits）全部自动支持，无需改动解析器。
- 导出的 SRT 与动画入参使用纯文本，不会把标记写出去。

## 0.2.0

原始模组版本，作为反编译与后续改动的基线；未包含以上任何增强。

---

# English

## 1.0.1 — Blur in/out animations, standalone decoration effects (decorates), configuration function

- **Blur animations**: added `blur_in` (blur-fade-in entrance, out-of-focus/translucent → sharp, blur 1→0 with envelope tail convergence, no flicker) and `blur_fade_out` (blur-fade-out exit, sharp → blurred/transparent, ending at alpha=0 without rebound). Parameter `radius` (default 4px). Both work with `animations/*.json` and per-line `animation:"id"` like existing animations.
- **Blur sampler `BlurField`**: pure-Java concentric sampler turning blur strength into alpha-weighted offset copies; converges to a single crisp copy at strength 0 (zero overhead), more/spread copies at higher strength, capped sample budget (25).
- **Standalone decoration effects (`decorates`)**: new `DecorationEffect` — one decoration = a PNG/GIF plus motion parameters, drawn around the subtitle box. Source `auto`/`file`/`resource`, GIF frames by `fps`; size in pixels or as a ratio of the subtitle box.
- **Move/rotate/scale**: each with configurable amplitude + speed — `move` (amplitude_x/y, speed_x/y, wave: sine/triangle/saw), `rotate` (amplitude_deg, speed_deg; amplitude 0 + non-zero speed = constant spin), `scale` (amplitude, speed, wave).
- **Standalone config & export**: decorations live in `config/cinematic_subtitles/decorations/*.json` (plural, alongside styles/animations) with 3 bundled presets `spin_runes`/`float_sparkles`/`pulse_halo`; `/subtitles export decoration [id]` exports separately, `/subtitles decorations` lists them.
- **Attach to styles**: styles gain `decorate_ref` (or `decorate`), API `attachDecoration(type, id)`; `front:false` draws behind the subtitle.
- **Third-party extensibility & config function**: `customParams` written back verbatim, `extends` to derive from built-ins; new APIs `registerDecoration` / `registerDecoration(id, json)` / `decoration(id)` / `decorations()` / `exportDecoration(id)`, plus `registerDecorationMotion(id, config function)` to fully program motion (with `unregisterDecorationMotion`).
- **Verification**: self-tests extended to eleven stages, 959 assertions all passing / 0 failures. Also completed a full 1.20.1 / Forge 47.3.0 build with ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 (incl. reobf, `BUILD SUCCESSFUL`, class major 61); fixed two compile defects — `ParticlePainter` factor imports switched to `GlStateManager` nested enums, and `SubtitleRenderer` decoration anchor 4th arg `0.0F`→`0`; the temporarily removed foojay plugin was restored after building.

## 1.0.0 — New .sfst object-block format, style/animation separation, standalone animation presets, third-party registration & export

### Major Change (.sfst rework)

- **`.sfst` reworked into object blocks**: the old `.sfst` looked too much like `.srt` and was hard to read with many lines. Each entry is now a `{ ... }` object with free field order and case-insensitive keys: `style:"style-id"`, `timeline:[start - (optional) end]`, `text:"content (all escapes preserved, \n for newline)"`, optional `animation:"animation-id"`. `text` preserves `{#color}` / `{time}` / `{mc:...}` / bare `§` / `{img:...}` / `{lang:...}` / `\n`; `timeline` accepts `HH:MM:SS,mmm` / `MM:SS.xx` / `[MM:SS.xx]` / plain seconds with the end optional (auto-filled to the next start); blank lines and `#` / `//` comments are ignored, and inline `{tags}` no longer confuse block boundaries. **Legacy three-line blocks still work**: automatic fallback when no object block is found, so old subtitles need no migration.
- **Per-line animation override**: a line's own `animation:"id"` takes priority over the style's animation preset; unregistered ids fall back safely to the style's built-in animation.

### Added (style / animation separation)

- **Glyph style and animation fully separated**: `style` covers only the glyph layer — color, size, layout, outline, text decoration (glow, ornaments), font style; animations independently cover **entry / exit / idle** effects (neon flicker, shake, shimmer, typewriter, glitch, scale-pop, particle dissolve, etc.).
- **Standalone `AnimationPreset`**: configured via independent JSON (`config/cinematic_subtitles/animations/*.json`) or code, alongside the `styles/` glyph-style directory (both plural for clarity). A preset holds `entry` / `exit` / `idle` segments (each with `preset` / `duration` / `params`) plus a `custom` section for third-party parameters. Five ready-to-use presets ship with the mod: `neon_intro` / `typewriter_reveal` / `pop_shake` / `glitch_cut` / `soft_blink`. Styles reference a preset via `"animation_ref": "id"`.
- **`extends` inheritance**: styles / presets can derive a new flavor from a built-in base, overriding only a few parameters; animation inheritance merges per parameter — unset segments fully inherit the base, and same-preset `params` are merged key by key.

### Added (third-party registration & export)

- **Register brand-new styles / animations**: new API — `registerAnimationPreset(...)` / `registerAnimationPreset(id, json)` / `registerStyle(id, json)` / `styleTemplate(id)` / `animationPreset(id)`. Third parties can fully register with their own scheme, copy a built-in style, or derive with `extends`.
- **Custom parameter passthrough on export**: styles and presets both carry `customParams`; arbitrary values (number / boolean / string / Map / List) are written back verbatim on export.
- **Export commands**: `/subtitles export style [id]` / `export animation [id]` / `export both <styleId> <animationId>` write into `styles/` (existing directory) and `animations/` (new directory) respectively; omit id to export all. Added `/subtitles animations`. API counterparts: `exportStyle` / `exportAnimationPreset` / `exportStyleAndAnimation`. Exported styles write only an `animation_ref` and no longer embed animations.

### Improvements & verification

- Added `demo_v1.sfst` demonstrating the object-block format, shipped automatically. Self-tests extended to ten sections, **873 passed / 0 failed**. Full `javac` review: all errors are missing external dependencies; new code has zero syntax / signature errors.

---

## 0.2.7 — Outline gradient glow, hidden old_glow, flicker fixes

### Fixed

- **Glow is no longer "ghosted text".** The old glow drew the whole line eight times at a *single* radius in eight directions, all at the same low opacity — visually eight discrete copies of the glyphs with hard edges. It is now an **outline gradient glow**: several concentric outline rings with increasing radius and decreasing per-ring opacity (bright inside, fading outward), with sample counts growing with circumference so the band stays continuous. The result is a soft light falloff from the glyph edge outward, close to a Gaussian bloom, instead of equally-bright duplicated glyphs.
- **Fixed "text sometimes flashes once before appearing".** Entry presets such as `neon_flicker` can still land on a dark frame at the very end of their window, but the old code applied the animation only while `time < start + entry_duration` (an open interval) and stopped applying it afterwards — so `RenderParams.alpha` jumped straight from a dark-frame value back to the default `1.0`. Whether the last frame lands on a bright or dark step depends on frame rate, hence "sometimes". The entry window now **converges smoothly back to neutral** (smoothstep) at its tail, so the seam at window close is continuous.
- **Fixed "a sudden flash after fading out, then it disappears".** Same root cause, but more visible on short lines (line shorter than the entry duration): the entry and exit windows overlap, and the entry window used to snap closed during the fade-out, pulling alpha from a dark frame back to `1.0`. With tail convergence the fade-out stays monotonic and no longer rebounds.
- **Fixed exit animation drifting out of sync with the visibility end.** `compose` received a `visibleEnd` argument but never used it; the exit was normalized against `entry.getEnd() + fixed duration`, while the subtitle actually disappears at `visibleEnd` (which can be truncated by the next line's start). This caused "fading that never finishes before the line vanishes / a rebound at the boundary". The exit window now ends at `visibleEnd`, so the fade always reaches zero exactly when the line is removed and stays at zero (no rebound) afterwards.

### Added

- **Gradient glow layer planner** `GlowLayers` (pure Java): larger `glow_radius` gives more rings (2–6), and the total sample count is budget-capped (96) so a single line is never copied hundreds of times. `intensity > 1` now genuinely brightens the rings instead of being clamped away early. Breathing pulse / animated glow multipliers still stack on top.
- **Hidden `old_glow` toggle (legacy ghosting kept).** To switch back to the old "single-radius, 8-direction, equally-bright ghosting" for comparison or regression testing, add `"old_glow": true` (or `"glow_mode": "old"`, aliases `legacy` / `classic`) to the `font` or `glow_effect` section. Off by default (i.e. the new gradient glow is the default). Enabling it in either `font` or `glow_effect` is enough. This is a hidden option and is not written into the shipped style templates.
- **Animation window continuity envelope** `AnimationEnvelope` (pure Java, deterministic): centralizes entry progress, tail convergence weight, and the `visibleEnd`-anchored exit window / terminal hold, guaranteeing a frame-by-frame continuous alpha sequence with no isolated spikes across pause / resume / time jumps.
- New example style `glow_gradient_demo.json` (gradient glow + breathing pulse, with a comment documenting the hidden `old_glow` toggle), shipped automatically with the mod.

### Changed

- Self-tests extended to eight stages, **810 passing / 0 failing** (new stage 8: 92 checks covering ring radius / opacity monotonicity and sample budget, all three `old_glow` config forms, `AnimationEnvelope` convergence and terminal continuity, and frame-by-frame flicker-free `compose` — using an inline reimplementation of the **legacy logic as a control**, plus a custom "dark-but-not-convergent, no inherent stepping" animation to precisely prove the window-close jump is gone).
- Full `javac` review: all 100 errors are missing MC / Forge / Gson / slf4j external dependencies; no syntax or signature errors in the new code; all 24 JSON files valid.

## 0.2.6 — Coexisting formats, preferred format, {lang:} localization, LRC end timestamps

### Added

- **Multiple formats can coexist for one subtitle.** A single logical subtitle id may ship `.srt`, `.sfst`, `.lrc` and `.json` (key-value) files at the same time, plus one **code-embedded** table; playback picks one according to the preferred format. Added the pure-Java `SubtitleLibrary` (variant registry, layered preferences, fallback) and the `SubtitleFormat` enum (aliases such as `subrip` / `kv` / `code`, fixed fallback order `srt → sfst → lrc → json → inline`).
- **Per-group `root.json`.** Drop a `root.json` into `config/cinematic_subtitles/subtitles/<group>/` to set that group's preferred format with `default_format` (**defaults to srt**), override individual subtitles with `preferred`, and optionally set a default subtitle style with `type`. Legacy flat files in `subtitles/` still work (a root-level `root.json` acts as the default group).
- **Addon-specified defaults.** `SubtitleAPI.setDefaultSubtitleFormat("lrc")` sets a global default; `registerEmbeddedSubtitle(id, table)` / `registerEmbeddedSubtitle(id, format, content)` embed subtitles directly in code, coexisting with file variants under the same id and surviving `/subtitles reload`.
- **Player-editable per-subtitle preference.** `/subtitles prefer <id> <format>` writes to `config/cinematic_subtitles/subtitle_preferences.json` (also hand-editable); the `PLAYER` layer has the highest priority.
- **Resource-pack overrides.** Ship `assets/cinematic_subtitles/subtitle_formats.json` in any resource pack to override the preferred format of every registered subtitle via `preferred` (per id), `groups` (whole group) or `default_format` (global). It is re-read on every playback, so **F3+T resource reload takes effect immediately**.
- **Priority rules:** explicit per-subtitle preferences `PLAYER > RESOURCE_PACK > GROUP_ROOT`; default formats `PLAYER > RESOURCE_PACK > GROUP_ROOT (group root.json) > API_GLOBAL (addon code) > built-in srt`. An explicit preference always beats any default. If the preferred format has no variant for that id, the library falls back to the first available one in `srt → sfst → lrc → json → inline` order.
- **`{lang:key}` vanilla localization.** Any source (`.sfst` / `.srt` / `.lrc` / `.json`, commands, API, credits) can write `{lang:cinematic_subtitles.demo.greeting}` and it is expanded through the vanilla language file (`I18n`) before rendering. Expansion happens before newline decoding and inline color parsing, so translated text may still contain `{#hex}`, `{mc:}`, bare `§`, `{img:}` and `\n`, and the resulting glyphs take part in the typewriter animation normally. Aliases `{lang=...}`, `{translate:...}`, `{i18n:...}`, `{tr:...}` work; `{{` escaping is respected; results are not recursively expanded (self-reference safe). SRT exports expand the tags too.
- **Native localization format in JSON, no `{lang:}` tag required.** An entry may replace `text` with `lang` (or `lang_key` / `translatable`), use `{"text":{"lang":"key"}}`, or `"text":"key" + "translatable":true`. Array elements can be plain localization-key strings, and a whole table can be `{"lang":["key1","key2",...]}` (3 seconds per line). Legacy `key` / `translation` / `i18n` fields stay compatible.
- **Optional trailing `[end timestamp]` in LRC.** Append one `[MM:SS.xx]` at the end of a line to get SRT / SFST-style ranges, e.g. `[00:01.00]Lyrics[00:04.50]` = 1.00s–4.50s. Without it, classic LRC behaviour is unchanged (lasts until the next line, +3 s for the final one), byte-for-byte compatible with existing files. Multiple leading timestamps plus a trailing end stamp are supported (same line shown at several times, one shared end), and an end earlier than the start is clamped.
- **Commands:** `/subtitles play <id>` without an extension plays a registered subtitle id (automatic format selection); with an extension it still loads that exact file (legacy behaviour). Added `/subtitles formats` listing registered subtitles, coexisting formats, current preference and its source; `/subtitles reload` now rebuilds the library too.
- Added samples: the `demo_pack/` group (4 formats of the same `intro` + `root.json`), `demo_lang.sfst` / `demo_lang.json` / `demo_lang_keys.json` (localization reference), `demo_lrc_range.lrc` (end timestamps), player-preference and resource-pack-override examples, and bilingual demo language keys.

### Changed

- Self-tests expanded to seven suites, **718 assertions passing, 0 failures** (new suite 7 with 198 assertions: `{lang:}` expansion / zero-width / escaping / recursion guard / export, LRC ranges / multi-timestamps / clamping / legacy compatibility, all four JSON lang forms and the pure-localization format, format enum, `SubtitleLibrary` priority / fallback / embedded variants, `root.json` and preference-file parsing, directory scanning, and end-to-end parsing of a coexisting group).
- Full `javac` review: all 100 errors are missing external MC / Forge / Gson / slf4j dependencies; no syntax or signature errors in the new code.

## 0.2.5 — Keyframes, particles, glow, nested credits

### Added

- **Editor-style keyframe animation.** A top-level `keyframes` array in any style JSON animates subtitle text with move / scale / rotate / fade. Fields: `time` (seconds since that line appeared), `dx` / `dy`, `scale`, `rotation`, `alpha`, `easing`. Sampling matches a video editor: hold the first frame before it starts, hold the last frame after it ends, interpolate between frames with an easing curve, and **carry forward any channel that a frame omits**. Easings: `linear`, `ease_in`, `ease_out`, `ease_in_out`, `step`. Offset and alpha are added directly; scale and rotation are applied around the line's bounding-box center so layout is untouched.

  ```json
  "keyframes": [
    { "time": 0,   "dy": 24, "scale": 0.6, "rotation": -6, "alpha": 0, "easing": "ease_out" },
    { "time": 0.8, "dy": 0,  "scale": 1,   "rotation": 0,  "alpha": 1 },
    { "time": 3,   "dx": 14, "alpha": 0 }
  ]
  ```

- **Keyframes on images.** `InlineImage` accepts the same `keyframes` in JSON, or the compact inline form `kf=`, e.g. `{img:file:a.png|kf=0@0,20,0.6,-6,0;0.8@0,0,1,0,1;3@14}`. Works in horizontal and vertical layout, in subtitle text, and in the credits scrolling flow.
- **Resource-based particles via `particles`.** Any registered image / GIF can be used as particles around a subtitle (GIFs make particles change frames over time). Style-level `particles` follow the subtitle's bounding box; credits-level `particles` use the whole screen. Full parameter set: `path`, `count`, `size` / `jitter`, `lifetime`, `speed`, `direction` (`up` / `down` / `outward` radial / custom angle), `angle_jitter`, `gravity`, `drift_x`, `alpha`, `fade_in` / `fade_out`, `spin`, `tint`, `additive` blending, `front` (behind / in front of text) and `margin`. The particle field is a **deterministic** pure-Java evaluation: the same time input always yields the same output, so pausing or seeking never causes a jump.
- **Custom glow via `glow_effect`.** `color`, `radius`, `intensity`, `pulse_period` (breathing pulse), `pulse_min` / `pulse_max`. Rendering overrides the halo color and radius and scales intensity by a sine pulse; effective in horizontal layout, vertical per-glyph layout and credits.
- **Nested credits sections via `sections`.** A section's `items` can mix **String text / InlineImage / nested sub-sections**, so text-only, image-only and mixed sections are all valid. Sub-sections nest to any depth and **each level can pick its own style** (`style` references a registered style name, or `style_override` supplies an inline style; otherwise the parent / default style is inherited). `hasContent()` enforces "at least one text line" and warns when a section has none. The legacy `groups` config remains fully backwards compatible. Credits elements also support style-level keyframes, image keyframes and glow.
- Added samples `keyframes_demo.json`, `particle_glow_demo.json`, `credits_nested.json` (with a two-level nested cast group) and `demo_keyframes.sfst`; all are extracted automatically.

### Changed

- Self-tests expanded to six suites, **520 assertions passing, 0 failures** (new suite 6 with 103 assertions: easing curves, keyframe sampling and compact syntax, particle determinism / gravity / lifetime envelope, glow pulse, nested section expansion and style inheritance, JSON / SFST parsing).
- Full `javac` review: every compile error is caused by missing external MC / Forge / Gson dependencies; no syntax or signature errors in the new code.

## 0.2.4 — Inline `{img:...}` and multi-style `.sfst` CGs

### Added

- **Inline images / GIFs anywhere in subtitle text with `{img:file:...}` / `{img:resource:...}`.** The image is inserted at the marker's position and pushes following text aside; an image-only line is valid too.
  - `file:` searches external files only (absolute paths, or paths relative to `config/cinematic_subtitles/`, its `images/` subfolder, or the game directory) and skips silently when missing. `resource:` / `res:` searches MC resource packs only (`namespace:path`, or this mod's `textures/` shorthand). With no prefix, `AUTO` tries files first and falls back to resource packs.
  - Parameters are separated by `|`: `w` / `h` (px, screen fractions, `auto`), `fit` (`stretch` / `cover` / `contain` / `native`), `fps` (override GIF frame rate), `alpha`, `gap` (spacing to adjacent text), `align`, `x` / `y`. `path=` / `src=` can carry the locator inside the parameters, e.g. `{img:path=foo.png|src=resource}`.
- **Zero-width anchors.** Image markers share the same parser as `{#hex}`, `{mc:...}` and bare `§`: fully consumed, no visible character, absent from plain text, no typewriter budget. Each image is bound to a plain-text code point index, and `splitLines()` / `limit()` / `slice()` / `withCharTint()` all carry and remap those anchors — so `\n` breaks, typewriter truncation and shimmer tinting never displace or drop an image. Images beyond the typing progress are clipped together with the text that has not appeared yet.
- **Space-reserving flow layout.** `InlineImageLayout` splits a line into alternating TEXT / IMAGE pieces; the image takes space along the main axis and grows the line height / column width. Horizontal layout pushes the following glyphs, vertical layout pushes the following glyph cells. Stacks with inline coloring, `{-end}`, `{mc:}`, `§`, `\n`, all three idle animations, rotation, dissolve and outline. SRT exports strip image markers automatically.
- **Multiple styles in one `.sfst` CG.** Each block in a file may name a different style, yet all blocks go into one `SubtitleTable` → one `SubtitleInstance` → one timeline, playing in order with unified pause / stop / interrupt. A single CG can therefore combine a top narration, bottom dialogue, left-side vertical lyrics and a centered title.
- Added `demo_inline_images.sfst` (syntax reference) and `demo_cg.sfst` (7 blocks, 4 styles, inline images); `/subtitles play demo_cg.sfst` plays the whole sequence. Writing `{img:...}` directly in credits text or group titles also works and is equivalent to the structured `image` / `images` config on `credits.json` `members`; both forms can be mixed.

### Fixed

- **Mixed styles no longer collapse into one layout.** Previously `renderLines()` always took the `LayoutConfig` of the table's default type, so `typeOverride` only changed font / color / animation while anchor, orientation, line spacing and offset were unified — every line landed in the same spot and horizontal / vertical could not coexist. Now each `VisualLine` carries **its own** `LayoutConfig`, and `LineGrouping` groups consecutive lines with identical layout signatures so each group positions itself with its own anchor, orientation, spacing and offset. Lines with identical layouts still form one group, producing byte-for-byte the same output as before (no regression).
- `ImageTexture.resolve(path, source)` now explicitly distinguishes `FILE` / `RESOURCE` / `AUTO` and includes the source in the cache key, so identical paths from different sources can no longer cross-contaminate.

### Changed

- Self-tests expanded to five suites, **417 assertions passing, 0 failures** (new suite 2 with 103 assertions covering syntax, zero-width behavior, anchor remapping, flow layout and grouping). The integration suite uses the real `SfstParser` on `demo_cg.sfst`: 7 blocks, 4 styles, increasing timeline, all on a single table / single track instead of being split into mutually interrupting instances.

## 0.2.3 — Credits images & GIFs, vanilla `§` formatting, idle animations

### Added

- **Inline images and GIFs in credits.** Each entry of `groups[].members` can carry an `image` object, or be paired with an `images` array; image-only entries are supported too. Images **take part in the scrolling flow layout**: they reserve vertical space and push subsequent text down instead of overlapping it. Sizes accept screen pixels (`320`, `"320px"`), screen fractions (`"30%"`, `0.3`, `"25%w"`, `"25%h"`) and `"auto"` derived from the source aspect ratio. `fit` offers `stretch`, `cover` (scale to fill, center-crop), `contain` (fit with letterboxing, default) and `native` (source pixels). Also available: `align`, `position` (`after` / `before`), `spacing_above` / `spacing_below`, `offset_x` / `offset_y`, `alpha` and `fps`.
- **Image sources and GIF playback.** `path` accepts absolute paths, paths relative to `config/cinematic_subtitles/`, its `images/` subfolder, or the game directory, and finally falls back to MC resource packs (`namespace:path`, or this mod's `textures/` shorthand). GIFs are decoded frame-by-frame with JDK `ImageIO`, composited according to disposal methods, registered as `DynamicTexture`s and advanced by elapsed display time (`fps > 0` overrides the built-in frame delays). `background.fit` and `overlay_images` use the same texture source, so they support GIFs and fit modes as well. `demo_badge.png` / `.gif` are included and ready to use.
- **Vanilla `§` formatting in subtitle text.** Both `{mc:vanilla-color-or-§-style}` and bare `§` codes are supported: the 16 legacy colors, color names (`red`, `dark_red`, `gold`), direct `#RRGGBB` values, style codes or names (bold / italic / underline / strikethrough / obfuscated), `reset`, combinations (`§c§l`), and 1.16+ `§x§F§F§5§5§A§A` custom RGB. Three color layers stack: `{-end}` restores the line's base color, while `§r` only clears the bare-`§` layer and falls back to the tag layer.
- **Per-type idle animations via `idle_animation`**, set at the top level of any style JSON. They run for the whole time a subtitle stays on screen, independently of one-shot entry / exit animations.
  - `shake` — `amplitude_x` / `amplitude_y` (pixels), `speed` (cycles per second); two sine frequencies are combined for X / Y jitter.
  - `blink` — `period` (ms per light/dark cycle), `min_alpha` (0..1); a triangle wave loops between 1.0 and the minimum.
  - `shimmer` — `band_width` (highlight band in glyph cells), `color`, `gap` (cells between bands), `speed_tick` (cells per tick); a highlight band sweeps across the text.
- Added three ready-to-use styles (`idle_shake.json`, `idle_blink.json`, `idle_shimmer.json`), the `demo_mc_format.sfst` sample, and API methods `clearImageCache()`, `setIdleAnimation(type, config)`, `idleAnimation(type)`. `reloadStyles()` now releases the texture cache automatically.

### Fixed

- Bare `§` codes and their following code characters were previously drawn as visible garbage and incorrectly counted toward width and typewriter progress. Format codes are now **zero-width markers**: no visible character, absent from plain text, no typewriter budget — they only attach color and style to the following segment.
- Font style bits (bold, etc.) no longer vanish during per-glyph drawing: segments are converted to MC `Style` so every glyph carries its style, and bold's extra advance is added to the segment cursor.

### Changed

- Idle animation evaluation is a **deterministic pure function** of elapsed display time (no RNG, no system clock), so pausing and resuming never causes a visual jump. Shimmer is applied after typewriter truncation, affecting only visible glyphs, and works in vertical per-glyph layout too.
- Remote credits JSON accepts the same image syntax; SRT exports strip format codes. All sources (LRC / SRT / JSON / SFST, commands, API, localization, credits) are covered automatically.

## 0.2.2 — `.sfst` format and `\n` manual line breaks

### Added

- **`.sfst`, a custom subtitle format.** Each entry is a three-line block: style name, timeline, then text. The style name becomes that line's `typeOverride`, so **every line can pick its own subtitle style**. `type: dialogue` / `type=dialogue` are also accepted, and the line may be omitted to fall back to the table's default type.
- **Flexible timelines.** SRT-style `00:00:01 - 00:00:04`, milliseconds `00:00:05.500` (`.` or `,`), LRC-style `[01:23.45] - [01:27.00]` (brackets optional), or plain seconds `15 - 18`. Separators `-`, `-->`, `~`, `至`, `到` all work. Leave the end time blank (or `-` / `?`) and it is filled to the next entry's start; the last entry gets +3 seconds.
- **Manual line breaks with `\n`.** A literal `\n` (backslash + n) in any line breaks it without splitting the entry. `\N` / `\r` / `\R` work too, `\\n` prints a literal `\n`, `\\` prints one backslash, and other sequences (e.g. `C:\path`) are left untouched. Real newlines / CRLF in the file are normalized.
- **API and command:** `SubtitleAPI.triggerFromSfst(...)`, `triggerFromSfstString(...)`, `triggerFromFile(...)` handle `.sfst`, `decodeNewlines(String)` decodes early, and `/subtitles play demo_styles.sfst [fallbackType]` plays it. `demo_styles.sfst` is extracted to `config/cinematic_subtitles/subtitles/` on first launch.

### Changed

- Newline decoding happens at a **single point in the render layer**, before color markers are parsed. That makes LRC / SRT / JSON / SFST, localization keys, commands, the API, and credits titles & member lists all support it automatically, and it stacks with inline coloring. A break counts as one character for the typewriter effect.
- `.sfst` blocks are split on **timeline lines**: blank lines between entries are optional, multi-line text is not swallowed by the next style line, and lines starting with `#` or `//` are comments.
- `/subtitles export` writes manual breaks as standard SRT `\N` and strips inline color markers, so exported files remain valid for other players.
- Removed the command's old `replace("\\n", "\n")`, which double-decoded and broke `\\n` escaping.

## 0.2.1 — Color conversion and inline coloring

### Added

- **Automatic hex ↔ decimal color conversion.** Style JSON now accepts `#RRGGBB`, `0xRRGGBB`, plain decimal integers (e.g. `16777215`), 3-digit shorthand `#F0F`, and 8-digit ARGB values. Values without an alpha channel are padded to `0xFF`; 8-digit values are read as ARGB so explicit transparency is preserved.
- **Inline coloring with `{tag or color}text{-end}`.** Switch colors mid-line and restore the line's base color with `{-end}` (also `{reset}`, `{end}`, `{-}`, `{/}`). Markers accept `{#5c668e}`, `{0x5c668e}`, `{16777215}`, `{time}`, etc. `{{` / `}}` escape literal braces, and unknown tags are silently consumed while their text is kept. Example: `{#5c668e}星辰大海{time}11:45:14{-end}你好世界`.
- **Color tag tables.** A global `config/cinematic_subtitles/color_tags.json` is shipped on first launch (`time = #00662c`); a `color_tags` object at the top level of any style overrides it, and `SubtitleAPI.registerColorTag(...)` registers tags from code. Precedence: per-style > global.
- Added the `demo_inline_colors.json` sample set and color/tag utility methods on `SubtitleAPI`.

### Fixed

- **Pure white no longer disappears.** `0xFFFFFFFF` equals `-1` as a Java int, and the painter used `-1` as a "skip drawing" sentinel, so `#FFFFFF` / `0xffffff` / `16777215` rendered as fully transparent and the whole line vanished. The sentinel is gone; drawing is now gated by alpha.
- Decimal color values were previously read as 8-digit hex (`16777215` → `0x16777215`, alpha `0x16`, nearly invisible). They are now interpreted as decimal numbers.

### Changed

- Inline markers are **zero-width for the typewriter effect**: colors survive character-by-character truncation, horizontal layout accumulates segment widths precisely, and vertical layout samples color per glyph. `char_spacing`, outline, glow, rotation and dissolve keep working.
- Parsing happens in a single place at render time, so LRC / SRT / JSON tables, localization keys, `SubtitleAPI.trigger*`, commands and credits all support the syntax automatically.
- SRT exports and animation inputs use plain text; markers are never written out.

## 0.2.0

The original upstream release, used as the decompilation baseline. None of the enhancements above are present.
