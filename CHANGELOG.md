# Cinematic Subtitles — 更新日志 / Changelog

基于 `cinematic_subtitles-0.2.0.jar`（Forge 1.20.1 / 47.x，Java 17）反编译还原后的社区增强版。

**运行环境 / Requirements:** Minecraft `1.20.1` · Forge `47.x` · Java `17`

> 发布用法：`changelogs/` 下每个版本一份独立的中英双语更新日志。`## English` 段落可直接粘贴到 CurseForge 对应版本文件的 Changelog 输入框，`## 中文` 用于 Modrinth / 国内发布页与说明文档。本文件是索引与速览，完整条目请看各分版文件。

> Release notes: one bilingual changelog per version under `changelogs/`. Paste the `## English` section straight into the CurseForge changelog box for that file; the `## 中文` section is for Modrinth / CN release pages. This file is an index and quick overview.

> **单页累积版 / Single-page cumulative:** 只发布最新 jar、用一页写全历史时请用 [CHANGELOG-full.md](CHANGELOG-full.md)（中英双语，两段各自完整）或 [CHANGELOG-full-en.md](CHANGELOG-full-en.md)（纯英文，可全选直接粘贴到 CurseForge）。

| 版本 | 主题 | 完整日志 |
| --- | --- | --- |
| [1.0.4](#104) | fx 独立样式体系 / sfst 新参数（fx_effect / fx_font / pos）/ credits 缩放·标题装饰·截断范围 / 多屏自适应缩放 | [changelogs/1.0.4.md](changelogs/1.0.4.md) |
| [1.0.3](#103) | 字体三项：OTF 支持 / oversample 高清化 / 缺字回退链（自定义字体适配全套特效） | [changelogs/1.0.3.md](changelogs/1.0.3.md) |
| [1.0.2](#102) | 虚拟幕布 screen_bind（字幕绑定摄像机画面）/ 字体特效 fontfx（glitch / 单字动画 / 立体化 / bloom / 字体平滑） | [changelogs/1.0.2.md](changelogs/1.0.2.md) |
| [1.0.1](#101) | 模糊渐显/渐隐动画 / 独立装饰特效 decorates / 配置函数 | [changelogs/1.0.1.md](changelogs/1.0.1.md) |
| [1.0.0](#100) | 全新 `.sfst` 对象块格式 / 样式与动画分离 / 独立动画方案 / 第三方注册与导出 | [changelogs/1.0.0.md](changelogs/1.0.0.md) |
| [0.2.7](#027) | glow 改描边渐变发光 / 保留隐藏 `old_glow` / 修复字体闪烁 | [changelogs/0.2.7.md](changelogs/0.2.7.md) |
| [0.2.6](#026) | 多格式共存 / 首选格式与 root.json 分组 / `{lang:}` 本地化 / LRC 结束时间轴 | [changelogs/0.2.6.md](changelogs/0.2.6.md) |
| [0.2.5](#025) | 关键帧动画 / 粒子 / 发光 / Credits 嵌套子标题 | [changelogs/0.2.5.md](changelogs/0.2.5.md) |
| [0.2.4](#024) | 行内插图 `{img:}` / `.sfst` 多样式 CG | [changelogs/0.2.4.md](changelogs/0.2.4.md) |
| [0.2.3](#023) | Credits 图片与 GIF / `§` 格式 / 常驻动画 | [changelogs/0.2.3.md](changelogs/0.2.3.md) |
| [0.2.2](#022) | `.sfst` 自定义格式 / `\n` 手动换行 | [changelogs/0.2.2.md](changelogs/0.2.2.md) |
| [0.2.1](#021) | 色值换算 / `{...}{-end}` 行内着色 | [changelogs/0.2.1.md](changelogs/0.2.1.md) |
| 0.2.0 | 原始模组（反编译基线，未改动） | — |

## 1.0.4

**中文**：**fx 独立样式体系**——特效字与普通 style 完全分离：普通 `style_type` 只走现有 2D 字幕渲染框架，字面纹理 / 3D 立体仅在 fx 模式生效；fontfx JSON 新增 `"style"` 块（size / color / source / path / oversample / fallback，吃上 1.0.3 字体三项全部能力）。**sfst 新参数**：`fx_effect`（不填默认走 style_type 常规样式）、`fx_font`（只走特效字：fx 样式渲染 + 跳过 2D 装饰层）、`pos:[int,int]`（屏幕相对坐标，默认正中心，不同 pos 自动独立分组）。**credits 增强**：`scale` 整体元素缩放（字号/行距/图片同步）、`title_decor` 标题上下横杠包裹、`clip:{x,y,w,h}` 内容截断范围（内容裁框内、背景画满屏，为第四部边框内裁剪演出做准备）。**多屏自适应**：非全屏幕布窗按占屏占比缩小整屏布局并移入窗口内相同相对位置。**修复**：fontfx JSON id 透传（1.0.2 起自定义 id 被工厂父 id 吞掉导致覆盖内置预设）。自检 **1193 项全通过**（新增第 14 段 67 项）；ForgeGradle 实测构建通过（含 reobf）。[完整日志](changelogs/1.0.4.md)

**English:** **Standalone fx style** — effect text is fully separated from normal style: `style_type` keeps the existing 2D pipeline; texture / 3D effects only in fx mode; fontfx JSON gains a `"style"` block (size / color / source / path / oversample / fallbacks with full 1.0.3 font capabilities). **New sfst params**: `fx_effect` (absent → normal style), `fx_font` (render purely as effect text, skipping 2D decoration layers), `pos:[int,int]` (screen-relative position, default center, separate grouping). **Credits**: `scale` shrinks fonts/spacings/images together, `title_decor` wraps titles with dashed bars, `clip:{x,y,w,h}` scissor-clips content while the background fills the screen. **Adaptive multi-screen**: windowed screens render the full-screen layout scaled by occupancy and moved to the same relative position. **Fix**: fontfx JSON ids now thread through correctly. **1193 assertions passing** (new segment 14, 67 assertions); ForgeGradle build verified. [Full changelog](changelogs/1.0.4.md)

---

## 1.0.3

**中文**：**字体三项**——① **OTF 支持**：`.ttf` / `.otf` / `.ttc` 同一通路加载，实测确认 1.20.1 同版本 stb_truetype（LWJGL 3.3.1）完整支持 CFF/OTTO 轮廓（Source Sans 3 独立 JVM 实证），无需 AWT 备选；自定义字体**零改动兼容 shooting star 全套特效**（per_char / extrude / bloom / glitch 含 shader 模式）。② **oversample 高清化**：`font.oversample`（默认 2.0，clamp 1..4）字形按 `size×oversample` 光栅化、绘制缩回，版面尺寸不变、放大/立体化/bloom 更细腻；附 `font.shift_x/shift_y` 精调。③ **缺字回退链**：`font.fallback_external` 按顺序逐字形回退到备用字体文件，全部缺字再落**游戏原生字体**（反射委托原生 provider，缺字以 `glyphIndex==0` 识别不画 tofu）；F3+T 后缓存自动重建。导出仅非默认值写出、round-trip 无损。自检 **1125 项全通过**（新增第 13 段 51 项）；ForgeGradle 1.20.1 实测构建通过（含 reobf）。[完整日志](changelogs/1.0.3.md)

**English:** **Font trio** — (1) **OTF support**: `.ttf` / `.otf` / `.ttc` load through one pipeline; verified that the 1.20.1-version stb_truetype (LWJGL 3.3.1) fully supports CFF/OTTO outlines (validated with Source Sans 3 in a standalone JVM test); custom fonts work with the **full Shooting Star effect set unchanged**. (2) **Oversample sharpening**: `font.oversample` (default 2.0, clamped 1..4) rasterizes glyphs at `size×oversample` and scales back on draw — layout unchanged, crisper scaling/extrusion/bloom; plus `font.shift_x/shift_y` tuning. (3) **Missing-glyph fallback chain**: `font.fallback_external` falls back per glyph through ordered font files, then the **game native font** (reflection-delegated native providers; missing glyphs identified by `glyphIndex==0`, no tofu); caches rebuild automatically after F3+T. Exports write keys only when non-default; lossless round-trip. **1125 assertions passing** (new segment 13, 51 assertions); ForgeGradle 1.20.1 build verified (incl. reobf). [Full changelog](changelogs/1.0.3.md)

---

## 1.0.2

**中文**：新增**虚拟幕布 `screen_bind`**——字幕默认全屏（任何画面都显示），绑定后只在白名单机位画面渲染，双摄像机多屏时白名单之外一律不画、且始终叠在非白名单底层画幅之上；三种粒度（类型级 `bindTypeToScreen` / 样式 `screen_bind` / 逐句 `.sfst` `screen_bind`），`CinemaScreen.window` 画幅窗裁剪，宿主 API `ScreenStage.declare/setActive/registerProvider`（600ms TTL 防闪烁），安装 Unbound 自动桥接其 7 种 HUD 画面（`unbound:flight` 等），`/subtitles screens` 查看。新增**字体特效系统 `fontfx`**（shooting star 式演出，与动画分离）：内置 **14 套预设**——glitch 故障错位（RGB 色差 + 撕裂跳位，CPU 3 档 + **shader 模式** 走离屏 FBO + GLSL 核心着色器 `cinematic_subtitles:fontfx_post` 逐像素横带撕裂）、per_char 逐字动画（打字机砸落 / 字符波浪 / 单字崩解飞散）、extrude 字体立体化（3D 挤出 + 倾角摆动）、bloom 真辉光（shader 8 方向加色），另有**字体纹理平滑**（运行时 LINEAR 过滤，放大不锯齿）。`fontfx/*.json` 独立配置、`extends` 继承、第三方 Java 注册（`FontFxRenderHook` 自定义 shader 钩子）、`/subtitles fontfx` 与 `export fontfx`。**性能原则**：未绑定零参与、FBO 惰性创建、GL 失败一次性降级 CPU。自检 **1074 项全通过**；ForgeGradle 1.20.1 实测构建通过（含 reobf，`BUILD SUCCESSFUL`）。 [完整日志](changelogs/1.0.2.md)

**English:** Added **cinema screens (`screen_bind`)** — subtitles render fullscreen by default, and once bound only render on whitelisted camera tiles: in dual-camera multi-screen staging nothing is drawn on non-whitelisted views, and subtitles always stack above the base frame of non-whitelisted tiles. Three granularities (type-level `bindTypeToScreen`, style `screen_bind`, per-line `.sfst` `screen_bind`), windowed `CinemaScreen` clipping, host API `ScreenStage.declare/setActive/registerProvider` (600 ms TTL), automatic bridging of Unbound's 7 HUD modes (`unbound:flight` etc.), and a `/subtitles screens` inspector. Added the **font effect system (`fontfx`)**, Shooting Star-style staging separate from animations, with **14 built-in presets**: glitch aberration (RGB split + tear jumps; 3 CPU tiers plus a **shader mode** using an offscreen FBO and the GLSL core shader `cinematic_subtitles:fontfx_post` for per-pixel band tearing), per-char animations (typewriter slam / glyph wave / scatter disintegration), extruded 3D lettering with tilt wobble, true bloom (shader 8-direction additive), and **font texture smoothing** (runtime LINEAR filtering — artifact-free upscaling). Configurable via `fontfx/*.json` with `extends`, third-party Java registration (`FontFxRenderHook` shader hooks), `/subtitles fontfx` and `export fontfx`. **Performance principles**: zero participation when unbound, lazy FBOs, one-shot CPU fallback on GL failure. **1074 assertions passing**; ForgeGradle 1.20.1 build verified (incl. reobf, `BUILD SUCCESSFUL`). [Full changelog](changelogs/1.0.2.md)

---

## 1.0.1

**中文**：新增 **`blur_in` 渐显模糊入场**（失焦半透明 → 渐渐清晰，模糊强度 1→0 并接入包络末端收敛，无闪烁）与 **`blur_fade_out` 模糊渐隐出场**（清晰 → 模糊透明，终点不回弹），纯 Java `BlurField` 同心环采样（0 强度零开销、含采样预算）。新增**独立装饰特效 `decorates`**：一条装饰 = 一张 PNG/GIF + 移动/旋转/缩放各自的「幅度 + 速度」（sine/triangle/saw 波形），放 `decorations/*.json` 独立配置/导出，随包 3 套预设，样式用 `decorate_ref` 附加、`front:false` 可置于字幕后。第三方可用 `registerDecoration*` API、`customParams` 透传、`extends` 继承，并有 **`registerDecorationMotion(id, 配置函数)`** 完全自定义运动求值。自检 959 项全通过；另以 ForgeGradle 完成 1.20.1 全量构建（含 reobf，`BUILD SUCCESSFUL`），修正 `ParticlePainter` 因子类导入与 `SubtitleRenderer` 装饰锚点 int 参数两处编译缺陷。 [完整日志](changelogs/1.0.1.md)

**English:** Added **`blur_in` blur-fade-in entrance** (out-of-focus/translucent → sharp, blur 1→0 with envelope tail convergence, no flicker) and **`blur_fade_out` blur-fade-out exit** (sharp → blurred/transparent, no rebound), backed by a pure-Java `BlurField` concentric sampler (zero overhead at strength 0, sample-budgeted). Added **standalone decoration effects (`decorates`)**: one decoration = a PNG/GIF plus move/rotate/scale each with configurable **amplitude + speed** (sine/triangle/saw waves), configured/exported in `decorations/*.json` with 3 bundled presets, attached via style `decorate_ref` and `front:false` for behind-subtitle layering. Third parties get `registerDecoration*` APIs, `customParams` passthrough, `extends` inheritance, and **`registerDecorationMotion(id, config function)`** to fully program motion. 959 self-test assertions passing; also completed a full 1.20.1 ForgeGradle build (incl. reobf, `BUILD SUCCESSFUL`), fixing two compile defects in `ParticlePainter` factor imports and `SubtitleRenderer` decoration anchor int args. [Full changelog](changelogs/1.0.1.md)

---

## 1.0.0

**中文**：`.sfst` **彻底重做为对象块格式**（`{ style / timeline / text / animation }`，字段乱序随意、保留全部转义、完全兼容旧三行块），解决与 `.srt` 太像、多条文字难辨认的问题。**字形样式与动画分离**：`style` 只管字色/字号/排版/描边/装饰，动画独立负责入场/出场/常驻（霓虹闪烁、震动、炫光、打字机、故障、弹入、粒子消散等）。新增**独立动画方案 `AnimationPreset`**（`animations/*.json` 或代码注册），5 套预设开箱即用，逐句 `animation:"id"` 或样式 `animation_ref` 引用，支持 **`extends` 继承**按参数派生新风格。第三方可**注册全新样式/动画**并透传任意自定义参数，指令 `/subtitles export style|animation|both` 导出到 `styles/`、`animations/`（均为复数目录名，自定义参数原样写回）。自检 873 项全通过。 [完整日志](changelogs/1.0.0.md)

**English:** `.sfst` **reworked into object blocks** (`{ style / timeline / text / animation }`, free field order, all escapes preserved, fully compatible with legacy three-line blocks), solving the "too similar to `.srt`, hard to read many lines" problem. **Glyph style and animation separated**: `style` covers only color/size/layout/outline/decoration; animations independently cover entry/exit/idle (neon flicker, shake, shimmer, typewriter, glitch, scale-pop, particle dissolve, etc.). Added **standalone `AnimationPreset`** (`animations/*.json` or code registration) with 5 ready-to-use presets, referenced per-line via `animation:"id"` or per-style via `animation_ref`, with **`extends` inheritance** to derive new flavors. Third parties can **register brand-new styles/animations** with arbitrary custom parameters, exported via `/subtitles export style|animation|both` into `styles/` and `animations/` (both plural directory names, custom params written back verbatim). 873 self-test assertions passing. [Full changelog](changelogs/1.0.0.md)

---

## 0.2.7

**中文**：把 glow 从「单半径 8 方向等亮重影」改为**描边渐变发光**（多层同心描边环，内亮外淡、采样点随半径增多，受采样预算约束），旧版重影保留为隐藏开关 `old_glow` / `glow_mode:"old"` 供对比测试。修复「字体有时候闪一下再出现 / 渐隐后突然闪一下然后消失」：入场动画窗口末端按 smoothstep 平滑收敛回中性（消除 `neon_flicker` 类动画在窗口关闭时 alpha 跳回 1.0），出场动画改用此前被忽略的 `visibleEnd` 作为渐隐终点（渐隐总在字幕移除时归零、不回弹）。自检 810 项全通过。 [完整日志](changelogs/0.2.7.md)

**English:** Reworked glow from "8 equally-bright ghost copies at a single radius" into an **outline gradient glow** (concentric outline rings, bright inside fading outward, sample counts growing with radius, budget-capped). The old ghosting is kept as a hidden `old_glow` / `glow_mode:"old"` toggle for comparison. Fixed "text sometimes flashes once before appearing / a sudden flash after fading out, then disappears": the entry window now converges smoothly back to neutral (smoothstep), removing the alpha jump back to 1.0 when presets like `neon_flicker` close; the exit window now uses the previously-ignored `visibleEnd` as its fade target, so fading always reaches zero exactly when the line is removed and never rebounds. 810 self-test assertions passing. [Full changelog](changelogs/0.2.7.md)

---

## 0.2.6

**中文**：一条字幕可同时共存 `.srt` / `.sfst` / `.lrc` / `.json` 与代码内嵌变体，播放时按首选格式挑一份（缺失自动回落）。新增分组 `root.json`（默认 srt）、第三方模组代码指定默认格式、玩家 `/subtitles prefer` 修改、资源包 `subtitle_formats.json` 覆盖（F3+T 立即生效），并有明确优先级链。所有字幕支持 `{lang:键名}` 搭配原版 lang 本地化；JSON 可直接把 `text` 改成 `lang` 或写纯本地化格式；LRC 行尾可加 `[结束时间轴]` 得到时间区间，不写则沿用默认规则。 [完整日志](changelogs/0.2.6.md)

**English:** One subtitle can now coexist in `.srt` / `.sfst` / `.lrc` / `.json` and code-embedded variants, with a preferred format (plus automatic fallback) deciding which one plays. Added per-group `root.json` (defaults to srt), addon-specified global defaults, player `/subtitles prefer`, and resource-pack `subtitle_formats.json` overrides (live after F3+T), all behind an explicit priority chain. `{lang:key}` vanilla localization works in every source; JSON may replace `text` with `lang` or use a pure localization format; LRC accepts a trailing `[end timestamp]` for explicit ranges while staying fully backwards compatible. [Full changelog](changelogs/0.2.6.md)

---

## 0.2.5

**中文**：新增剪辑软件式关键帧动画（移动 / 缩放 / 旋转 / 渐变 + 缓动，文字与图片均可挂）、以已注册图片或 GIF 为素材的确定性粒子场（含加色混合、自转、重力、着色）、带呼吸脉冲的自定义发光特效，以及支持无限层嵌套、每层独立样式、纯图 / 纯文 / 图文混排的 Credits 子标题。自检 520 项全通过。 [完整日志](changelogs/0.2.5.md)

**English:** Editor-style keyframe animation (move / scale / rotate / fade with easing, on both text and images), deterministic particle fields using registered images or GIFs as sprites (additive blending, spin, gravity, tint), custom glow with a breathing pulse, and arbitrarily nested credits sub-sections with per-level styles supporting text-only, image-only or mixed content. 520 self-test assertions passing. [Full changelog](changelogs/0.2.5.md)

---

## 0.2.4

**中文**：新增 `{img:file:...}` / `{img:resource:...}` 任意正文行内插图与 GIF（零宽锚点、占位顶开、锚点随换行 / 打字机 / 炫光重映射）。修复 `.sfst` 混用样式时布局被统一取整表默认 type 的缺陷，改为每句携带自己的布局并分组独立定位，从而一个文件即可整合多种样式成一段完整 CG。 [完整日志](changelogs/0.2.4.md)

**English:** Inline images / GIFs anywhere in subtitle text via `{img:file:...}` / `{img:resource:...}` (zero-width anchors, space-reserving flow, anchors remapped across breaks / typewriter / shimmer). Fixed mixed-style `.sfst` files collapsing to the default type's layout — every line now carries its own layout and is grouped for independent positioning, so one file can combine several styles into a single CG. [Full changelog](changelogs/0.2.4.md)

---

## 0.2.3

**中文**：Credits 正文段支持图片 / GIF 且图片占位顶开后续正文（屏幕比例宽高、stretch / cover / contain / native）。正文兼容 `{mc:...}` 与裸 `§` 原版格式（含 `§x` 自定义 RGB，零宽不占打字机预算）。新增每个 type 独立的常驻动画：抖动 / 半透明闪烁 / 炫光扫过。 [完整日志](changelogs/0.2.3.md)

**English:** Credits entries accept images / GIFs that reserve vertical space and push text down (screen-relative sizing, stretch / cover / contain / native). Vanilla formatting via `{mc:...}` and bare `§` (including `§x` custom RGB) is now zero-width for the typewriter. Added per-type idle animations: shake, alpha blink and shimmer sweep. [Full changelog](changelogs/0.2.3.md)

---

## 0.2.2

**中文**：新增 `.sfst` 自定义字幕格式（三行块：样式名 / 时间轴 / 正文，每句可单独指定样式，时间轴兼容 SRT / LRC / 毫秒 / 纯秒数与自动补结束时间），以及渲染层统一解码的 `\n` 手动换行；导出 SRT 时写成标准 `\N` 并剥离标记。 [完整日志](changelogs/0.2.2.md)

**English:** Added the `.sfst` format (three-line blocks: style / timeline / text, per-line style override, SRT / LRC / millisecond / plain-second timelines with auto-filled end times) and `\n` manual line breaks decoded once in the render layer. SRT exports write standard `\N` and strip markers. [Full changelog](changelogs/0.2.2.md)

---

## 0.2.1

**中文**：色值十六进制 ↔ 十进制自动换算并统一补 alpha；修复不透明白 `#FFFFFF` / `16777215` 被 `-1` 哨兵误判为透明导致整行不绘制的问题。新增 `{标签或色值}内容{-end}` 行内着色与全局 / 样式局部颜色标签表。 [完整日志](changelogs/0.2.1.md)

**English:** Automatic hex ↔ decimal color conversion with alpha padding; fixed pure white (`#FFFFFF` / `16777215`) disappearing because `-1` was used as a skip sentinel. Added `{tag or color}text{-end}` inline coloring plus global and per-style color tag tables. [Full changelog](changelogs/0.2.1.md)

---

## 0.2.0

原始模组版本，作为反编译与后续改动的基线；未包含以上任何增强。

The original upstream release, used as the decompilation baseline. None of the enhancements above are present.
