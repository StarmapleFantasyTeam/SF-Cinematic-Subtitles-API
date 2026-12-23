# Cinematic Subtitles —— 反编译源码 + 功能增强

对 `cinematic_subtitles-0.2.0.jar` 反编译后还原出的完整 Java 源码，并在其上持续迭代（0.2.1 → 1.0.1）。
原模组：Forge `1.20.1` / `forge 47.x`、Java 17（class major 61）、MIT 许可、modId `cinematic_subtitles`、作者 ETBW_Team。
本工程版本号统一为 **1.2.0**（`mods.toml` 与 `build.gradle`），便于和原版区分；1.20.1 单个 jar 同时兼容 Forge 47.x 与 NeoForge 47.1.x。

> 🚀 **1.2.0 多版本成品见 [releases/1.2.0.md](releases/1.2.0.md)**（Forge 1.19.2 / 1.19.4 / 1.20.1 / 1.20.4、NeoForge 1.20.4 / 1.21.1）；后续版本移植规划见 [VERSION_ROADMAP.md](VERSION_ROADMAP.md)。

> 📚 **第三方开发者请看 [examples/](examples/README.md)**：13 个功能模块各有独立的 Java 示例代码 + 描述文档，已通过 javac 编译验证。

> 本 README「三～十一」的功能详解记录到 0.2.4；v0.2.6 见第十四节，v0.2.7 见第十五节，v1.0.0 见第十六节，v1.0.1 见第十七节，v1.0.2 见第十八节，v1.0.3 见第十九节，v1.0.4 见第二十节，各版本的**中英双语更新日志**见 [CHANGELOG.md](CHANGELOG.md) 与 [changelogs/](changelogs/)。

0.2.1–0.2.4 的九项更新：

1. 自定义色值十六进制 ↔ 十进制自动换算（并修复白色被判为透明的 bug）
2. `{标签或色值}内容{-end}` 行内着色
3. `.sfst` 自定义字幕格式（每句可单独指定字体样式）
4. `\n` 手动换行
5. Credits 行内图片 / GIF 动图（图片占位顶开后续正文，宽高按画面比例，支持拉伸 / 裁剪）
6. `{mc:原版预设颜色值/§字体}` 与裸 `§` 原版格式兼容（零宽标记，不参与打字动画）
7. 各 type 显示时常驻动画：X/Y 抖动、半透明循环闪烁、炫光
8. **`{img:file:...}` / `{img:resource:...}` 任意字幕正文行内插图 / GIF**（零宽锚点、占位顶开后续文字）
9. **`.sfst` 多样式整合为一个 CG**：每句样式连布局（锚点 / 横竖排 / 行距）一起生效，分组独立定位

---

## 一、目录结构

```
cinematic_subtitles-0.2.0-src/
├── build.gradle / settings.gradle / gradle.properties   # 补齐的 Forge MDK 构建脚本（原 jar 内没有）
├── README.md
├── src/main/
│   ├── java/sfmod/cinematic_subtitles/                  # 73 个 Java 源文件
│   │   ├── config/      # 样式配置、色值解析、标签表 + InlineImage / IdleAnimationConfig
│   │   ├── text/        # RichText / InlineColorParser / TextEscapes / LegacyFormat
│   │   │                # +【0.2.4】ImageAnchor / InlineImageParser
│   │   ├── parser/      # LRC / SRT / JSON + SfstBlocks / SfstParser
│   │   ├── render/      # 绘制器 + ImageSizing / GifFrames / CreditsLayout / ImageTexture
│   │   │                # +【0.2.4】InlineImageLayout / LineGrouping
│   │   ├── animation/   # IdleAnimation（常驻动画求值）
│   │   └── subtitle/ client/ api/ event/
│   └── resources/
│       ├── META-INF/mods.toml, pack.mcmeta
│       └── assets/cinematic_subtitles/
│           ├── color_tags.json                          # 全局标签表模板（time = #00662c）
│           ├── textures/demo_badge.png / .gif           # 可直接使用的示例图片与动图
│           ├── default_styles/*.json                    # + idle_shake / idle_blink / idle_shimmer
│           ├── default_subtitles/demo_inline_colors.json
│           ├── default_subtitles/demo_styles.sfst
│           ├── default_subtitles/demo_mc_format.sfst
│           ├── default_subtitles/demo_inline_images.sfst # 【0.2.4】{img:...} 语法示例
│           ├── default_subtitles/demo_cg.sfst            # 【0.2.4】一个文件混用多样式的完整 CG
│           └── lang/
├── original_decompiled/                                 # 未修改的原版反编译源码（39 个 .java，已重映射，便于对照）
└── verify/                                              # 独立自检（不需要 MC/Forge）
    ├── run.sh                        # 十一段自检，一条命令跑完
    ├── ColorFeatureSelfTest.java      # 1/8 色值 / 行内着色 / 换行 / .sfst 解析
    ├── InlineImageSelfTest.java       # 2/8 {img:} / 锚点变换 / 流布局 / 多样式分组
    ├── FormatAndIdleSelfTest.java     # 3/8 {mc:} / § / 三种常驻动画
    ├── IntegrationSelfTest.java      # 4/8 SfstParser -> SubtitleTable -> toSrt / 示例字幕
    ├── ImageFeatureSelfTest.java      # 5/8 图片尺寸 / GIF 解码 / credits 流布局 / JSON 解析
    ├── KeyframeParticleSelfTest.java  # 6/8 关键帧 / 粒子 / 发光 / 嵌套 credits
    ├── LocalizationLibrarySelfTest.java # 7/8 {lang:} / 多格式共存 / 首选格式 / LRC 区间
    ├── GlowFlickerSelfTest.java       # 8/8 描边渐变发光 / old_glow / 动画窗口连续性
    ├── testdata/demo.gif              # 真实多帧 GIF（不同帧延迟）
    └── stubs/ stubs2/                 # 最小替身类，仅替代自检时的 Forge / 日志 / FMLPaths
```

---

## 二、反编译与还原过程

1. 用 **CFR 0.152** 与 **Vineflower 1.10.1** 各反编译一遍，两者都得到 39 个 `.java`（59 个 `.class`，内部类被合并进外部类文件），最终采用 Vineflower 输出。
2. 原 jar 是**生产环境 jar**：Minecraft 成员名是 SRG 形式（`Minecraft.m_91087_()`、`mc.f_91074_`），直接用官方 mappings 的 MDK 无法编译。
   因此用 **Mojang 官方 1.20.1 `client.txt`** + **Forge MCPConfig `joined.tsrg`** 桥接出 `SRG → Mojang` 映射，把 33 个 SRG 名全部还原（`getInstance` / `player` / `options.hideGui` / `GuiGraphics.pose()` / `Font.width()` 等），源码现在可以直接在官方 mappings 下编译。
3. 保留了原有资源文件（`mods.toml`、`default_styles`、`lang`、demo 字幕）。

> 说明：反编译源码不含原始注释，局部变量名由反编译器生成；这是还原版源码，不是官方源码。

---

## 三、功能一：自定义色值十六进制 ↔ 十进制自动换算

### 原来的问题

- `FontConfig.parseColor` 只接受字符串形式的 3/6/8 位 hex，JSON 里写十进制数（如 `16777215`）会被当作 8 位 hex 解析成 `0x16777215`（alpha = 0x16，几乎透明）。
- 更关键的是 `TextPainter` 用 **`-1` 当作「跳过绘制」哨兵**（`if (color == -1) return`），而 `0xFFFFFFFF`（不透明白）在 Java int 里恰好就是 `-1`；同时 `applyAlpha` 在 alpha < 4 时也返回 `-1`。
  结果：`#FFFFFF` / `0xffffff` / `16777215` 这类白色会被判成「透明」而整行不画。

### 修复方式

- `FontConfig.parseColor`：把十六进制**先换算成十进制数值**，再交给 `normalizeArgb` 统一补齐 `0xFF` alpha；解析失败回落到不透明白而不是「透明」。
- `FontConfig.normalizeArgb`：只要高 8 位 alpha 为 0 就自动补 `0xFF`，`0xFFFFFFFF`（`-1`）保持为合法的不透明白。
- `TextPainter`：删除 `-1` 哨兵，改为在入口用 `alpha <= 0` 早退；颜色值原样传给字体渲染。
- `RenderParams.colorOverride`（动画覆盖色）也走 `normalizeArgb`，不会再引入 alpha=0 的色值。

### 现在支持的写法

| 配置里写的值 | 换算 / 处理 | 最终 ARGB |
| --- | --- | --- |
| `"#FFFFFF"` | hex → 16777215 → 补 alpha | `0xFFFFFFFF` |
| `"0xffffff"` | 去掉 `0x` → 16777215 → 补 alpha | `0xFFFFFFFF` |
| `16777215`（JSON 数字或字符串） | 十进制 16777215 = `0x00FFFFFF` → 补 alpha | `0xFFFFFFFF` |
| `"-1"` | `0xFFFFFFFF`，alpha 已满 | `0xFFFFFFFF` |
| `"#5c668e"` / `"0x5c668e"` | hex → 6055566 | `0xFF5C668E` |
| `6055566` | 十进制 = `0x5C668E` → 补 alpha | `0xFF5C668E` |
| `"#F0F"` | 3 位简写展开 | `0xFFFF00FF` |
| `"FF5C668E"` | 8 位按 **ARGB** 读 | `0xFF5C668E` |
| `"805C668E"` | 8 位，保留半透明 alpha | `0x805C668E` |

> 8 位写法按 ARGB 读（与旧行为一致）。若想显式半透明，把 alpha 写在前面；不带 alpha 的 3/6 位一律补成不透明。

---

## 四、功能二：`{标签或色值}内容{-end}` 行内着色

### 语法

标记是**切换式**：遇到新标记就换色，直到下一个标记或 `{-end}`。`{-end}` 把颜色**还原为整句基础颜色**（样式里 `font.color` 的值，受动画覆盖色影响）。

```
{#5c668e}星辰大海{time}11:45:14{-end}你好世界
```

假设 `time` 标签定义为 `#00662c`、整句基础色为白色，渲染结果是：

| 文本 | 颜色 |
| --- | --- |
| 星辰大海 | `#5C668E` |
| 11:45:14 | `#00662C`（time 标签） |
| 你好世界 | 整句基础色（如 `#FFFFFF`） |

### 标记里可以写什么

| 写法 | 含义 |
| --- | --- |
| `{#5c668e}` / `{0x5c668e}` / `{5c668e}` | 直接给十六进制色值 |
| `{16777215}` / `{6055566}` / `{-1}` | 直接给十进制色值（同样自动补 alpha） |
| `{time}` / `{name}` | 查标签表 |
| `{-end}` | 还原整句基础色（兼容 `{reset}` `{end}` `{-}` `{/}`） |
| `{{` / `}}` | 转义出字面花括号 |
| 未注册的标签 | 标记被吞掉、文字保留、颜色不变 |

### 标签定义在哪

1. **全局（推荐）**：`config/cinematic_subtitles/color_tags.json`，模组首次启动会释放模板：

   ```json
   { "time": "#00662c", "name": "#FFD700", "highlight": "#FF6B6B" }
   ```

   改完用 `/reload` 或 `SubtitleAPI.reloadStyles()` 生效。模板里 `time` 已按需求设为 `#00662c`。
2. **样式局部**：在任意样式 JSON 顶层加 `"color_tags": { "time": "#00662c" }`，**优先级高于全局**，可让同一标签在不同字幕类型里显示不同颜色。
3. **代码注册**：`SubtitleAPI.registerColorTag("time", "#00662c")` 或 `registerColorTag("time", 0xFF00662C)`。

### 适用范围

解析在**渲染层统一完成**，所以所有台词来源都自动支持，不需要改解析器：

- `.lrc` / `.srt` / `.json` / `.sfst` 字幕表
- 本地化翻译键（`SubtitleTable.fromLocalization`）
- `SubtitleTable.Builder.add(...)`、`SubtitleAPI.trigger*` 直接传入的字符串
- 片尾字幕（credits）的标题与成员名单

其它行为：

- **打字机动画**按「去掉标记后的纯文本」计算进度，标记本身不占可见字符数；按字符截断时颜色分段会被正确保留。
- **横排**按段绘制并精确累加横坐标；**竖排**逐字取色；`char_spacing`、描边、发光、旋转、溶解等效果照常工作。
- 导出的 SRT、动画入参等使用 `RichText.plain()`（纯文本），不会把标记写出去。

可直接查看 `default_subtitles/demo_inline_colors.json` 里的 5 条示例台词。

---

## 五、功能三：`.sfst` 自定义字幕格式

### 格式

每个条目是一个三行块，块之间建议空行分隔（不写空行也能正确切分）：

```
type（字体样式）
开始时间轴 - 结束时间轴
字幕内容
```

一个完整例子（`default_subtitles/demo_styles.sfst` 节选）：

```
dialogue
00:00:01 - 00:00:04
你好，世界

lyric_cn
00:00:05.500 - 00:00:09
{#5c668e}星辰大海{time}11:45:14{-end}\n你好世界

narrator
00:00:10 - 00:00:14
第一行\n第二行\n第三行
```

第二句里同时用上了功能一、二、四：行内着色标签 + `\n` 手动换行。

### 三行各自的含义

| 行 | 说明 |
| --- | --- |
| 第 1 行 · 字体样式 | 样式名写入 `SubtitleEntry.typeOverride`。若该样式已在 `SubtitleTypeRegistry` 注册，渲染时按它绘制该句；否则回落到整表默认 type。可省略（省略时用整表默认 type），也支持 `type: dialogue` / `type=dialogue` 写法。 |
| 第 2 行 · 时间轴 | `开始 - 结束`。分隔符兼容 `-` / `-->` / `~` / `至` / `到`。结束可以留空（或写 `-`、`?`），由 `SubtitleTable.Builder` 自动补到**下一条开始时间**（末条补 3 秒）。 |
| 第 3 行起 · 内容 | 可占多个物理行（自动拼成多行），也可用 `\n` 手动换行（见第六节）。支持 `{...}` 行内着色。 |

### 时间轴兼容的写法

| 写法 | 解析结果（秒） | 说明 |
| --- | --- | --- |
| `00:00:01 - 00:00:04` | 1 → 4 | SRT 风格 `HH:MM:SS` |
| `00:00:05.500 - 00:00:09` | 5.5 → 9 | 带毫秒，`.` 或 `,` 都行 |
| `[01:23.45] - [01:27.00]` | 83.45 → 87 | LRC 风格 `MM:SS.xx`（可带方括号） |
| `15 - 18` | 15 → 18 | 纯秒数 |
| `00:00:06 -` | 6 → 自动补 | 省略结束时间 |

两段按「分:秒」、三段按「时:分:秒」，与工程内 JSON / LRC 解析规则保持一致。

### 切块规则

以**时间轴行**为锚点切块，因此：

- 条目之间写不写空行都能正确切分；
- 内容占多个物理行时，不会被下一个条目的样式行吞掉；
- 时间轴行的**前一行**自动成为该条的样式行；
- 以 `#` 或 `//` 开头的行视为注释，不会进入台词（可写在文件头部或块之间）。

> 提示：避免把台词内容本身写成纯 `时间 - 时间` 的形式，否则会被识别成下一条的时间轴行。

### 播放方式

```
/subtitles play demo_styles.sfst
/subtitles play demo_styles.sfst dialogue      # 第二个参数是兜底 type（块内写了样式时以块内为准）
```

代码侧：

```java
SubtitleAPI.triggerFromSfstString("normal", "demo", sfstText);
SubtitleAPI.triggerFromSfst("normal", "demo", inputStream);
SubtitleAPI.triggerFromFile("normal", Paths.get("demo_styles.sfst"));
```

模组首次启动会把 `demo_styles.sfst` 释放到 `config/cinematic_subtitles/subtitles/`，可直接改名使用。

---

## 六、功能四：`\n` 手动换行

任意台词里写字面的 `\n`（反斜杠 + n）即可手动换行，无需把一条字幕拆成多个条目。

```
第一行\n第二行\n第三行
```

### 支持的转义

| 写法 | 结果 |
| --- | --- |
| `\n` / `\N` / `\r` / `\R` | 换行 |
| `\\n` | 显示字面的 `\n` 两个字符（转义，不换行） |
| `\\` | 单个反斜杠 |
| 其它反斜杠组合（如 `C:\path`） | 原样保留 |
| 文件里真实存在的换行 / CRLF | 归一为换行并保留 |

### 覆盖范围

解码在**渲染层唯一一处**完成（`SubtitleRenderer` 与 `CreditsRenderer` 取到文本后、解析颜色标记之前），因此所有来源自动支持：

- `.lrc` / `.srt` / `.json` / `.sfst` 字幕表
- 本地化键、`SubtitleTable.Builder.add(...)`、`/subtitles test`、`/subtitles testFor`
- `SubtitleAPI.trigger*` 直接传入的字符串
- 片尾字幕的标题与成员名单（会拆成多个滚动行）

处理顺序：`TextEscapes.decodeNewlines()` → `InlineColorParser.parse()` → `RichText.splitLines()` → 逐行绘制。
因此**换行与行内着色可以叠加**，换行符也会计入打字机动画的进度（占 1 个字符）。

> 只有渲染层解码一次，命令里原有的 `replace("\\n", "\n")` 已移除，避免重复解码破坏 `\\n` 转义。
> 外部若需要提前解码，可调用 `SubtitleAPI.decodeNewlines(String)`。

### 导出

`/subtitles export` 生成的 SRT 会把手动换行写成 SRT 标准的 `\N`，并去掉行内颜色标记，因此导出的字幕表仍可被其它播放器正确识别。

---

## 七、功能五：Credits 行内图片 / GIF 动图

在 `default_styles/credits.json`（或任意 credits 样式）的 `groups[].members` 里，每条正文段都可以携带一张图片。图片会**参与正文流布局**：占据一块垂直高度，下一条正文自动排到图片之外，不会重叠。

```json
{
  "title": "视觉设计",
  "members": [
    "纯文本正文段",
    {
      "text": "概念设定图",
      "image": {
        "path": "textures/demo_badge.png",
        "width": "25%",
        "fit": "contain",
        "align": "center",
        "spacing_below": 24
      }
    },
    {
      "text": "动态标识（GIF 动图）",
      "image": {
        "path": "textures/demo_badge.gif",
        "width": "20%",
        "height": "12%h",
        "fit": "cover",
        "fps": 0
      }
    }
  ]
}
```

也支持与 `members` 一一对应的 `images` 平行数组（元素可以是路径字符串或图片对象），以及纯图片段（`text` 省略）。远程 credits JSON 使用完全相同的语法。

**图片来源**（`path`）：绝对路径、`config/cinematic_subtitles/` 相对路径、`config/cinematic_subtitles/images/`、游戏目录相对路径，最后回落到 MC 资源包（`namespace:path` 或本 mod 的 `textures/`）。随模组附带了 `textures/demo_badge.png` 与 `textures/demo_badge.gif`，可直接播放。

**宽高**（游戏画面 px 比例）：

| 写法 | 含义 |
| --- | --- |
| `320` / `"320px"` | 320 屏幕像素 |
| `"30%"` | 本轴屏幕尺寸的 30%（宽按屏宽、高按屏高） |
| `0.3` / `"0.3v"` | 同上，小数形式 |
| `"25%w"` / `"25%h"` / `"0.3w"` | 显式指定按屏宽 / 屏高 |
| `"auto"` | 按原图宽高比从另一侧推算；两侧都 auto 时用原图像素尺寸 |

**fit**（拉伸 / 裁剪）：

| fit | 行为 |
| --- | --- |
| `stretch` | 拉伸到目标框，不保持比例 |
| `cover` | 等比放大填满目标框，超出部分居中裁剪（用 UV 裁剪实现） |
| `contain` | 等比完整显示，居中留白（默认） |
| `native` | 按原图像素尺寸显示 |

其它字段：`align`（`left` / `center` / `right`）、`position`（`after` 默认 / `before`，图片放在本条正文之后或之前）、`spacing_above` / `spacing_below`（额外留白，默认沿用 `line_spacing`）、`offset_x` / `offset_y`、`alpha`、`fps`（>0 覆盖 GIF 自带帧延迟）。

**GIF**：用 JDK `ImageIO` 逐帧解码并按 disposal 方式合成，每帧注册成 `DynamicTexture`，渲染时按字幕已显示时间取帧。静态图支持 PNG / JPG / BMP 等 ImageIO 可读格式。背景图 `background.fit` 与 `overlay_images` 也改走同一贴图源，因此同样支持 GIF 与 fit。

`SubtitleAPI.clearImageCache()` 可手动释放纹理缓存；`SubtitleAPI.reloadStyles()` 会自动释放。

---

## 八、功能六：`{mc:原版预设颜色值/§字体}` 与裸 `§` 兼容

**核查结论**：原版模组里 `§` 只出现在命令反馈与语言文件（走原生 `Component`，由 MC 自己处理），**字幕正文并不支持**。因为 `TextPainter` 会逐段 / 逐字调用 `GuiGraphics.drawString`，启用字间距、溶解、竖排或打字机时，`§` 和它后面的码字符会被当成可见字符画成乱码，还会错误计入宽度和打字进度。

现已统一支持两种写法，解析到同一套「颜色 + 字体样式」：

```
{mc:c}红字{mc:§l}粗体红字{-end}还原
{mc:red}红 {mc:dark_red}暗红 {mc:#FF00FF}品红{-end}
§c红字§l粗体§r还原
§x§F§F§5§5§A§A 自定义 RGB（1.16+ 写法）
```

`{mc:...}` 里可以写：原版 16 色码（`c` / `§c`）、颜色名（`red` / `dark_red` / `gold`）、直接色值（`#RRGGBB`）、字体样式码或名字（`l` / `§l` / `bold` / `italic` / `underline` / `strikethrough` / `obfuscated`）、`reset`，以及组合（`§c§l`、`§x§R§R§G§G§B§B`）。

**零宽标记**（对应「不参与动画渲染过程」）：`{mc:...}` 与 `§...` 在解析阶段被**整体消费**——不产生可见字符、不出现在 `RichText.plain()`、不占用打字机字符预算。所以打字动画不会把 `§c` 拆成 `§` 与 `c` 两半分别渲染，格式码也不会被逐字动画单独画出来；解析结果只是给后续的整段文字附带颜色与样式。`{mc:...}` 与普通标签逻辑完全一致，可被 `{-end}` 还原。

**颜色分层**（三种语法可叠加）：

| 层 | 设定者 | 还原方式 |
| --- | --- | --- |
| 整句基础色 | 样式的 `font.color` | `{-end}` / `{mc:reset}` |
| `{}` 标签层 | `{#色值}` / `{标签}` / `{mc:颜色}` | 新的颜色标签会重置裸 `§` 层 |
| 裸 `§` 层 | `§c` / `§x...` | `§r` 只清这一层，回到 `{}` 标签层颜色 |

字体样式位（粗体 / 斜体 / 下划线 / 删除线 / 混淆字）会随段整体转成 MC 的 `Style`，逐字符绘制时每个字符都带样式，粗体带来的额外字宽也正确计入段间游标。所有来源（LRC / SRT / JSON / SFST / 命令 / API / 本地化 / credits）自动生效；导出 SRT 时会剥掉格式码。`default_subtitles/demo_mc_format.sfst` 是可直接播放的示例。

---

## 九、功能七：各 type 显示时常驻动画

常驻动画在字幕**停留在屏幕上的整个期间**持续生效，与只在出现 / 消失时播放一次的 `entry_animation` / `exit_animation` 相互独立。挂在任意字幕 type 的样式 JSON 顶层，所以每个 type 可以有自己独立的一套。

```json
"idle_animation": {
  "preset": "shake",
  "params": { "amplitude_x": 3, "amplitude_y": 2, "speed": 6 }
}
```

| preset | 参数 | 行为 |
| --- | --- | --- |
| `shake` | `amplitude_x` / `amplitude_y`（像素幅度）、`speed`（每秒周期数） | 两组不同频率正弦叠加出 X/Y 抖动 |
| `blink` | `period`（一次明暗周期毫秒）、`min_alpha`（最低透明度 0..1） | 三角波在 1.0 与 `min_alpha` 之间循环 |
| `shimmer` | `band_width`（高亮字格宽度）、`color`（炫光颜色）、`gap`（两组炫光间字格数）、`speed_tick`（每 tick 前进字格数） | 一道高亮带按可见字格扫过文字，带内颜色向炫光色插值 |

求值器 `IdleAnimation` 是**纯函数、确定性**的（只依赖 `instance.getElapsed()`），不读随机数也不读系统时钟，因此暂停 / 恢复时画面不跳变，且能脱离 MC 独立自检。炫光在打字机 `limit()` 之后应用，只作用于当前可见字符；竖排逐字取色时同样生效。

随模组附带 `idle_shake.json` / `idle_blink.json` / `idle_shimmer.json` 三个可直接使用的样式，配合 `demo_mc_format.sfst` 演示。API：`SubtitleAPI.setIdleAnimation(type, config)` / `idleAnimation(type)`。

---

## 十、功能八：`{img:file:...}` / `{img:resource:...}` 行内插图 / GIF

在**任意字幕正文**的标记位置插入一张图片或 GIF 动图，图片会把后面的文字顶开：

```
前方{img:resource:cinematic_subtitles:textures/demo_badge.gif|w=96|h=54|fit=cover|fps=12}发现目标
坐标 {img:file:images/logo.png|w=20%} 已锁定
{img:resource:cinematic_subtitles:textures/demo_badge.png|w=25%}        ← 纯图片也能单独成一行
```

**两种定位（严格区分，不会互相串）**

| 前缀 | 含义 | 查找范围 |
| --- | --- | --- |
| `file:` | 只查外部文件 | 绝对路径，或相对 `config/cinematic_subtitles/`、其 `images/` 子目录、游戏目录 |
| `resource:` / `res:` | 只查 MC 资源包 | `namespace:path`，或本 mod 的 `textures/` 简写 |
| 不写前缀 | `AUTO`（兼容旧配置） | 先找外部文件，找不到再回落资源包 |

`file:` 找不到就静默跳过，不会把标记原文显示出来；`resource:` 直接走 `ResourceLocation`，因此也可以放资源包里的图。

**参数**（用 `|` 分隔，写法与 credits 图片一致）

| 参数 | 说明 |
| --- | --- |
| `w` / `h` | `120`(px)、`20%`(屏宽)、`0.25`、`25%h`(屏高)、`auto`（按原图比例推算） |
| `fit` | `stretch` 拉伸 / `cover` 等比居中裁剪 / `contain` 完整显示 / `native` 原图像素 |
| `fps` | GIF 固定帧率覆盖；`0`(默认) 用 GIF 自带帧延迟 |
| `alpha` / `gap` | 图片透明度 / 与左右文字的留白 px |
| `align`、`x`、`y` | 对齐与像素偏移 |
| `path=`、`src=` | 也可把定位串整体写进参数，例如 `{img:path=foo.png|src=resource}` |

**关键行为**

- **零宽标记**：和 `{#色值}`、`{mc:...}`、裸 `§` 共用同一个解析器，整体消费，不产生可见字符、不进入 `plain()`、**不占打字机预算、不参与逐字动画**。图片只是挂在「纯文本 code point 索引」上的一个锚点。
- **占位顶开**：`InlineImageLayout` 把一行切成「文字段 / 图片段」交替的 Piece 序列，图片占主方向长度；横排顶开后面的字，竖排顶开后面的字格，并把行高 / 列宽撑大。
- **锚点跟随变换**：`RichText` 的 `splitLines()` / `limit()` / `slice()` / `withCharTint()` 会携带并重映射锚点，所以 `\n` 换行、打字机截断、炫光着色都不会让图片错位或丢失；超出打字进度的图片和未打出的文字一起被裁掉。
- **GIF**：`ImageTexture` 逐帧合成后注册成 `DynamicTexture`，按字幕已显示时间取帧。
- **与其余语法叠加**：行内着色、`{-end}`、`{mc:}`、`§`、`\n`、三种常驻动画、旋转、溶解、描边全部照常生效。
- **导出**：`toSrt()` 会自动剥掉图片标记，不会把 `{img:...}` 写进 SRT。
- **Credits**：片尾正文与组标题里直接写 `{img:...}` 同样生效，作为独立图片块插入滚动流并把后续正文顶开；这与 `credits.json` 里 `members` 的 `image` / `images` 结构化配置等价，两种写法可混用。

随附 `demo_inline_images.sfst`（语法大全）与 `textures/demo_badge.png` / `.gif`，`/subtitles play demo_inline_images.sfst` 可直接看效果。

---

## 十一、功能九：`.sfst` 多样式整合为一个 CG

`.sfst` 最大的用处是：**一个文件就是一段完整 CG**。所有块进同一张 `SubtitleTable` → 同一个 `SubtitleInstance` → 同一条时间轴，按顺序播放、统一暂停/终止/打断；而每块第一行可以指定不同的字幕样式：

```
narrator                     ← 顶部旁白（top_center, offset_y=48）
00:00:00.500 - 00:00:03.500
第一章\n星海启程

dialogue                     ← 底部对白（bottom_center, offset_y=-40）
00:00:08 - 00:00:12
看，那颗星在动

lyric_cn                     ← 竖排歌词（vertical_left, center_left）
00:00:13 - 00:00:18
星辰大海\n你好世界
```

修复前的一个真实缺陷：`renderLines()` 里 `LayoutConfig layout = baseStyle.getLayout()` —— **布局永远取整表默认 type**。也就是说 `typeOverride` 只换了字体 / 颜色 / 动画，锚点、横竖排、行距、偏移全被统一，混用样式时所有句子挤在同一个位置，横排竖排也只能二选一，整不成 CG。

0.2.4 改为每个 `VisualLine` 携带**自己那一句**的 `LayoutConfig`，并由 `LineGrouping` 按布局签名分组渲染：

| 情况 | 行为 |
| --- | --- |
| 所有句子布局相同（最常见） | 单独一组，统一堆叠，结果与旧版**逐字节一致**，无回归 |
| 相邻句子布局不同 | 拆成不同组，各组按自己的锚点 / 横竖排 / 行距 / 偏移独立定位 |

于是一段 CG 里可以同时出现「顶部旁白 + 底部对白 + 左侧竖排歌词 + 居中标题」。分组只看**连续且签名相同**的行，保持时间顺序；若两句同时显示且锚点相同，会各自按该锚点定位（通常不同样式的句子时间不重叠，不会冲突）。

集成自检用真实的 `SfstParser` 验证了 `demo_cg.sfst`：7 个块、4 种样式、时间轴递增、全部落在**同一张表 / 同一条轨道**，样式只是每句的 `typeOverride`，不会被拆成互相打断的多个实例。`/subtitles play demo_cg.sfst` 可看完整演出（含行内图片）。

---

## 十二、编译与验证

### 编译

- 需要 **JDK 17** + **Gradle 8.x**（ForgeGradle 6.x 需用 Gradle 8.1.1 验证通过），首次构建需联网下载 ForgeGradle 与 `net.minecraftforge:forge:1.20.1-47.3.0`。
- 在工程根目录执行 `gradle build`（或先 `gradle wrapper` 生成 wrapper 后用 `./gradlew build`）。
- 产物：`build/libs/cinematic_subtitles-1.0.1.jar`（已经 `reobfJar` 重混淆，可直接放入 `mods/`）。
- 若本地已装 JDK 17 而不想让 foojay 插件联网解析 toolchain，可临时注释掉 `settings.gradle` 里的
  `org.gradle.toolchains.foojay-resolver-convention` 插件并以 JDK 17 运行 Gradle；构建完再还原即可（本包 `settings.gradle` 已保持原样）。

### 已做的验证

| 检查 | 结果 |
| --- | --- |
| `bash verify/run.sh` 1/8 核心自检（色值换算、用户示例分段、标签优先级、转义、打字机截断、`\n` 换行、`.sfst` 块切分与时间解析） | 84 通过 / 0 失败 |
| `bash verify/run.sh` 2/8 行内图片 / 锚点变换 / 流布局 / 多样式分组（`file`/`resource` 定位、零宽、`splitLines`/`limit`/`slice`/`withCharTint` 重映射、图片顶开、分组规则） | 99 通过 / 0 失败 |
| `bash verify/run.sh` 3/8 原版格式与常驻动画（`{mc:}` / 裸 `§` / `§x` RGB / 三层叠加 / 抖动 / 闪烁 / 炫光） | 76 通过 / 0 失败 |
| `bash verify/run.sh` 4/8 集成自检（真实 `SfstParser` → `SubtitleTable` → SRT 导出、4 个随附示例字幕解析、一个 CG 混用 4 种样式） | 55 通过 / 0 失败 |
| `bash verify/run.sh` 5/8 图片自检（屏幕比例 / stretch-cover-contain UV / **真实多帧 GIF 解码与帧时间轴** / 图片占位顶开 / credits 的 `{img:}` / `credits.json` 与三个动画样式解析） | 103 通过 / 0 失败 |
| `bash verify/run.sh` 6/8 关键帧 / 粒子 / 发光 / credits 嵌套子标题（v0.2.5） | 103 通过 / 0 失败 |
| `bash verify/run.sh` 7/8 `{lang:}` 本地化 / 多格式共存 / 首选格式 / LRC 结束时间轴（v0.2.6） | 198 通过 / 0 失败 |
| `bash verify/run.sh` 8/8 描边渐变发光 / `old_glow` / 动画窗口连续性（v0.2.7） | 92 通过 / 0 失败 |
| `bash verify/run.sh` 9/11 全新 `.sfst` 对象块格式（v1.0.0，含随包资源解析校验） | 58 通过 / 0 失败 |
| `bash verify/run.sh` 10/11 样式/动画分离、继承、第三方注册与导出（v1.0.0） | 37 通过 / 0 失败 |
| `bash verify/run.sh` 11/11 模糊渐显/渐隐 + 独立装饰特效 + 配置函数（v1.0.1） | 54 通过 / 0 失败 |
| **合计（十一段）** | **959 通过 / 0 失败** |
| 全部 JSON 资源合法性 | 0 失败 |
| **ForgeGradle 全量构建（v1.0.1 实测）** | **Gradle 8.1.1 + JDK 17 + ForgeGradle 6.x / Forge 47.3.0：`BUILD SUCCESSFUL`**，137 个 Java 源文件 + 资源 + `reobfJar` 全部通过，产物 class major 61（Java 17）；构建期修复 `ParticlePainter` 因子类导入与 `SubtitleRenderer` 装饰锚点 int 参数两处编译缺陷 |
| 全量 `javac` 编译 | 100 条错误全部是「缺少 MC/Forge/Gson/slf4j 外部依赖」的连锁报错，无内部语法或类型错误（真实构建以上方 ForgeGradle 结果为准） |
| MC API 核对 | 用 Mojang 官方 `client.txt` + 1.20.1 `client.jar` 的 `javap` 逐一核对 `Style.withBold` / `Font.width(FormattedText)` / `TextureManager.register`·`release` / `DynamicTexture(NativeImage)` / `GuiGraphics.drawString`；并用真实字节码描述符 `(Lacq;IIIIFFIIII)V` 确认 11 参数 `blit` 重载存在。据此把反编译源码里省略的 `(int)` 强转补回，保证官方 mappings 下可编译 |

`verify/` 只编译纯 Java 核心类并用最小 stub 替代 Forge / 日志 / `FMLPaths` 依赖，不需要游戏环境即可复现验证；stub 位于 `verify/stubs/`、`verify/stubs2/`，**不参与 Gradle 工程编译**。

---

## 十三、改动文件清单

**新增**

| 文件 | 作用 |
| --- | --- |
| `config/ColorTagRegistry.java` | 全局颜色标签注册表（纯 Java） |
| `text/RichText.java` | 分段颜色文本模型（分段、纯文本、按行拆分、按字符截断、逐字取色） |
| `text/InlineColorParser.java` | `{...}` / `{-end}` 标记解析器 |
| `text/TextEscapes.java` | `\n` 换行转义解码 / 编码（纯 Java） |
| `parser/SfstBlocks.java` | `.sfst` 纯解析层：以时间轴行切块 + 时间解析（零外部依赖，可单独测试） |
| `parser/SfstParser.java` | 把 `.sfst` 块组装成 `SubtitleTable`，样式写入 `typeOverride` |
| `assets/.../color_tags.json` | 全局标签模板（`time = #00662c`） |
| `assets/.../default_subtitles/demo_inline_colors.json` | 行内着色示例台词 |
| `assets/.../default_subtitles/demo_styles.sfst` | `.sfst` 格式示例字幕（含 `\n` 与行内着色叠加） |
| `build.gradle` / `settings.gradle` / `gradle.properties` / `README.md` / `verify/*` | 工程、自检与文档 |

**修改**

| 文件 | 改动 |
| --- | --- |
| `config/FontConfig.java` | 重写 `parseColor` + 新增 `normalizeArgb`，支持十进制/十六进制/负数并补 alpha |
| `render/TextPainter.java` | 删除 `-1` 哨兵；新增 `drawRich` 分段绘制、`measureRich`、`drawCharColored`；修正字符间距累加 |
| `render/SubtitleRenderer.java` | 渲染前解码 `\n` 并解析 `RichText`；动画入参用纯文本；横排/竖排/打字机全部按段上色 |
| `render/CreditsRenderer.java` | 片尾字幕支持行内着色；按 `\n` 拆成多个滚动行 |
| `config/SubtitleStyleConfig.java` | 新增样式局部 `color_tags` 字段 |
| `config/StyleConfigLoader.java` | 加载全局 `color_tags.json`、解析样式内 `color_tags`、释放示例字幕（含 `.sfst`） |
| `client/SubtitleSourceLoader.java` | 扩展名分派新增 `sfst` |
| `client/SubtitleCommand.java` | 移除重复的 `\n` replace，交由渲染层统一解码 |
| `subtitle/SubtitleTable.java` | SRT 导出解码 `\n`（写成 `\N`）并去掉颜色标记 |
| `api/SubtitleAPI.java` | 新增颜色标签/色值工具，以及 `triggerFromSfst*` / `decodeNewlines`；`triggerFromFile` 支持 `.sfst` |
| `META-INF/mods.toml` / `build.gradle` | 版本 0.2.0 → 0.2.1 → 0.2.2 → 0.2.3 → **0.2.4** |

**0.2.3 新增**

| 文件 | 作用 |
| --- | --- |
| `text/LegacyFormat.java` | 原版 `§` 码表：16 色、样式位、`§x` 自定义 RGB、颜色名 / 样式名（纯 Java） |
| `config/InlineImage.java` | 行内图片配置：路径、宽高表达式、fit、align、position、间距、fps、alpha |
| `config/IdleAnimationConfig.java` | 常驻动画配置（三种 preset 与全部参数） |
| `animation/IdleAnimation.java` | 常驻动画纯函数求值 + 炫光按字符着色（可独立自检） |
| `render/ImageSizing.java` | px / 屏幕比例换算、stretch / cover / contain / native 的绘制尺寸与 UV 裁剪（纯 Java） |
| `render/GifFrames.java` | GIF 逐帧合成（disposal / 透明 / 偏移）、帧延迟、帧时间轴（纯 JDK） |
| `render/CreditsLayout.java` | Credits 流布局：图片作为占位元素顶开后续正文（纯 Java） |
| `render/ImageTexture.java` | 外部文件 / 资源包读图，静态与 GIF 帧转 `DynamicTexture` 注册、按时间取帧、缓存清理 |
| `assets/.../textures/demo_badge.png` · `.gif` | 可直接使用的示例图片与动图 |
| `assets/.../default_styles/idle_*.json` | 三种常驻动画的可运行样式示例 |
| `assets/.../default_subtitles/demo_mc_format.sfst` | `{mc:}` / 裸 `§` / 三种动画的示例字幕 |
| `verify/FormatAndIdleSelfTest.java` · `ImageFeatureSelfTest.java` · `testdata/` · `stubs2/` | 新增两段自检与真实 GIF 测试数据 |

**0.2.3 修改**

| 文件 | 改动 |
| --- | --- |
| `text/RichText.java` | `Run` 增加字体样式位；新增 `flagsAt` / `withCharTint`；`splitLines` / `limit` 保留样式 |
| `text/InlineColorParser.java` | 同一状态机里零宽解析 `{mc:...}` 与裸 `§`；三层颜色 / 样式叠加；`stripMarkers` 一并剥离 |
| `render/TextPainter.java` | 带样式段整体转成带 `Style` 的 `Component` 绘制；宽度按段（含粗体）测量；段间字间距补齐；补回 `drawString` 的 `(int)` 强转 |
| `render/SubtitleRenderer.java` | 横排 / 竖排接入常驻动画；竖排逐字带字体样式；`VisualLine` 记录所属 type 的动画配置 |
| `render/CreditsRenderer.java` | 改用 `CreditsLayout` 统一绘制文本与行内图片；背景 / 浮层支持 GIF 与 `background.fit` |
| `config/CreditsGroup.java` | 新增与 `members` 等长的 `images` 平行列表与 `addMember(text, image)` |
| `config/SubtitleStyleConfig.java` | 新增 `idleAnimation` 字段 |
| `config/StyleConfigLoader.java` | 解析 `idle_animation`、members 对象 / `image` / `images` 平行数组；释放新增示例资源 |
| `render/CreditsRemoteLoader.java` | 远程 credits JSON 同步支持图片语法 |
| `api/SubtitleAPI.java` | `clearImageCache` / `setIdleAnimation` / `idleAnimation`；`reloadStyles` 自动释放贴图缓存 |

**0.2.4 新增**

| 文件 | 作用 |
| --- | --- |
| `text/ImageAnchor.java` | 行内图片锚点（纯文本 code point 索引 + 图片配置 + 留白），零宽标记的数据模型 |
| `text/InlineImageParser.java` | `{img:file:...}` / `{img:resource:...}` 语法解析：定位前缀、`w/h/fit/fps/alpha/gap/align/x/y` 参数（纯 Java） |
| `render/InlineImageLayout.java` | 把一行切成文字段 / 图片段交替的 Piece 序列，图片占位顶开后续文字（纯 Java，横竖排共用） |
| `render/LineGrouping.java` | 按布局签名把连续的行分成组，供 `.sfst` 多样式 CG 各自独立定位（纯 Java） |
| `assets/.../default_subtitles/demo_inline_images.sfst` | `{img:...}` 语法大全示例字幕 |
| `assets/.../default_subtitles/demo_cg.sfst` | 一个文件混用 4 种样式 + 行内图片的完整 CG 示例 |
| `verify/InlineImageSelfTest.java` | 第 2 段自检：语法 / 零宽 / 锚点重映射 / 流布局 / 分组 |

**0.2.4 修改**

| 文件 | 改动 |
| --- | --- |
| `text/RichText.java` | 携带 `List<ImageAnchor>`；新增 `images()` / `hasImages()` / `slice()`；`splitLines` / `limit` / `withCharTint` 全部重映射锚点；`isEmpty()` 让纯图片行可渲染 |
| `text/InlineColorParser.java` | 同一状态机零宽消费 `{img:...}`，产出锚点；`stripMarkers` 一并剥离图片标记 |
| `render/SubtitleRenderer.java` | 逐 Piece 绘制文字与图片 / GIF；`VisualLine` 携带该句 `LayoutConfig` 并按 `LineGrouping` 分组渲染；横排 / 竖排 / 旋转 / 常驻动画全部兼容 |
| `render/ImageTexture.java` | `resolve(path, source)` 显式区分 `FILE` / `RESOURCE` / `AUTO`，缓存键带来源；`sizeOf` 同步重载 |
| `render/CreditsLayout.java` | `appendText` 把正文里的 `{img:...}` 抽成独立图片块，credits 也自动支持同一语法 |
| `config/InlineImage.java` | 新增 `Source` 枚举与 `getSource/setSource` |
| `config/StyleConfigLoader.java` | 默认释放列表加入两个新示例字幕 |
| `verify/run.sh` + `IntegrationSelfTest.java` + `ImageFeatureSelfTest.java` | 扩展为五段自检，新增 CG 多样式与 credits `{img:}` 断言 |

---

## 十四、v0.2.6：多格式共存 / 首选格式 / `{lang:}` 本地化

> 完整的逐版本更新日志见 [CHANGELOG.md](CHANGELOG.md) 与 [changelogs/](changelogs/)。

### 目录约定

```
config/cinematic_subtitles/
├── subtitle_preferences.json          ← 玩家偏好（/subtitles prefer 会写这里，也可手改）
└── subtitles/
    ├── root.json                      ← 可选：默认分组（平铺文件）的 root.json
    ├── demo_lyric.lrc                 ← 平铺旧文件，id = demo_lyric
    └── demo_pack/                     ← 分组
        ├── root.json
        ├── intro.srt                  ┐
        ├── intro.sfst                 ├ 同一个 id「demo_pack/intro」共存 4 种格式
        ├── intro.lrc                  │
        └── intro.json                ┘
```

四份文件（外加剧本里 `SubtitleAPI.registerEmbeddedSubtitle("demo_pack/intro", table)` 内嵌的一张表）共同组成一个**已注册字幕**。模组首次启动会释放 `demo_pack/` 完整示例。

### root.json

```json
{
  "default_format": "srt",
  "type": "dialogue",
  "preferred": { "ending": "lrc" }
}
```

`default_format` 是该分组的首选格式（**不写则不占用本层**，交给全局默认 / 内置 srt），`preferred` 可按短名或完整 id 逐条覆盖，`type` 是该分组播放时的兜底字幕样式。

### 首选格式优先级

| 级别 | 逐条显式偏好 | 默认格式 |
| --- | --- | --- |
| 1 | `PLAYER`（`subtitle_preferences.json` / `/subtitles prefer`） | `PLAYER` 的 `default_format` |
| 2 | `RESOURCE_PACK`（资源包 `subtitle_formats.json` 的 `preferred`） | `RESOURCE_PACK` 的 `default_format` |
| 3 | `GROUP_ROOT`（分组 `root.json` 的 `preferred`） | `GROUP_ROOT` 的 `default_format` |
| 4 | — | `API_GLOBAL`（第三方模组 `SubtitleAPI.setDefaultSubtitleFormat`） |
| 5 | — | 内置 `srt` |

**逐条显式偏好永远优先于任何默认格式。** 首选格式在该 id 下没有对应变体时，按 `srt → sfst → lrc → json → inline` 自动回落到第一个存在的格式。资源包覆盖每次播放都会重读，游戏里 **F3+T** 后立即生效。

### 调用方式

```
/subtitles play demo_pack/intro          # 不带扩展名：按已注册 id 播放，自动选格式
/subtitles play demo_pack/intro.sfst     # 带扩展名：明确播放某个文件（旧行为）
/subtitles formats                       # 列出已注册字幕 / 共存格式 / 当前首选与来源
/subtitles prefer demo_pack/intro sfst   # 玩家修改首选格式（写入 config）
/subtitles reload                        # 重建样式 + 字幕库
```

API（供第三方模组 / 脚本调用）：

```java
SubtitleAPI.setDefaultSubtitleFormat("lrc");                       // 全局默认格式
SubtitleAPI.registerEmbeddedSubtitle("demo_pack/intro", table);   // 代码内嵌变体
SubtitleAPI.registerEmbeddedSubtitle("demo_pack/intro", SubtitleFormat.SFST, sfstText);
SubtitleAPI.setPreferredSubtitleFormat("demo_pack/intro", SubtitleFormat.SFST);
SubtitleAPI.playSubtitle("demo_pack/intro");                      // 按首选格式播放
SubtitleAPI.registeredSubtitles();                                // 快照
```

### `{lang:键名}` 本地化

任意来源的正文里直接写 `{lang:cinematic_subtitles.demo.greeting}`，渲染前用**原版语言文件**展开。展开发生在换行解码与行内着色之前，翻译结果里仍可写 `{#色值}` / `{mc:}` / 裸 `§` / `{img:}` / `\n`，且展开后的文字正常参与打字机动画。兼容 `{lang=...}` / `{translate:...}` / `{i18n:...}` / `{tr:...}`，`{{` 转义不展开，只扫描一轮（自引用安全），导出 SRT 也会展开。语言键写在 `assets/cinematic_subtitles/lang/zh_cn.json` / `en_us.json`（或任意资源包的 lang 文件），切换游戏语言即可看到不同文本。

### JSON 的本地化格式（无需 `{lang:}` 标签）

```json
{
  "entries": [
    { "start": 0, "end": 3, "lang": "mod.demo.line1" },
    { "start": 3, "end": 6, "text": { "lang": "mod.demo.line2" } },
    { "start": 6, "end": 9, "text": "mod.demo.line3", "translatable": true },
    "mod.demo.line4"
  ]
}
```

也可整张表写成纯本地化格式 `{"lang":["mod.demo.line1","mod.demo.line2"]}`（按顺序每条 3 秒），或在 `tracks` 的某个轨道里直接放键名字符串数组。旧有的 `key` / `translation` / `i18n` 字段保持兼容。

### LRC 行尾结束时间轴

```
[00:01.00]这一句有区间，1.00s ~ 4.50s[00:04.50]
[00:06.00]这一句没写结束戳，按 LRC 默认持续到下一行开始
[00:22.00][00:25.00]同一句在两个时刻显示，统一 28.00s 结束[00:28.00]
```

判定规则：一行有 **2 个及以上**时间戳、且**最后一个之后没有文本**时，最后一个是结束时间，其余为开始时间；否则全部按开始时间处理，沿用 LRC 默认规则（持续到下一行，末条 +3 秒）。不写结束戳的旧文件逐字节兼容；结束早于开始时自动夹紧。

### 新增 / 改动文件（0.2.6）

| 文件 | 作用 |
| --- | --- |
| `config/SubtitleFormat.java` | 格式枚举（srt/sfst/lrc/json/inline）与别名、回落顺序（纯 Java） |
| `config/GroupRoot.java` | 分组 `root.json` 模型（纯 Java） |
| `config/SubtitleLibraryScanner.java` | 目录扫描、`root.json` / 偏好文件解析、写回玩家偏好（纯 Java + Gson） |
| `subtitle/SubtitleLibrary.java` | 变体注册、分层偏好、首选选择与回落、内嵌表（纯 Java） |
| `text/LangTagExpander.java` | `{lang:键名}` 展开器（纯 Java） |
| `client/SubtitleLibraryLoader.java` | 资源包覆盖读取、按格式分派解析（MC 层） |
| `parser/LrcParser.java` | 行尾结束时间轴 |
| `parser/JsonTableParser.java` | `lang` 字段 / 字符串条目 / 纯本地化格式 |
| `render/ClientText.java` · `render/CreditsLayout.java` · `subtitle/SubtitleTable.java` | 渲染层 / credits / SRT 导出统一展开 `{lang:}` |
| `client/SubtitleSourceLoader.java` · `client/SubtitleCommand.java` · `api/SubtitleAPI.java` · `client/ClientSetup.java` | 按 id 播放、`formats` / `prefer` 命令、公开 API、启动注入 |
| `verify/LocalizationLibrarySelfTest.java` | 第 7 段自检（198 项） |

---

## 十五、v0.2.7：描边渐变发光 / 修复字体闪烁

### 1. glow 由「重影」改为「描边渐变发光」

旧版 `TextPainter` 的 glow 把整段文字在**单一半径的 8 个方向**各画一遍、全部用同一个低透明度，肉眼看到的是 8 个离散字形副本（字体重影），边缘生硬。

现改为 `render/GlowLayers.java` 规划的**多层同心描边环**：

- 半径从内到外逐层递增，每层透明度**逐层递减**（内亮外淡，`alpha = strength · 0.42 · ((1-t)² + 0.06)`），叠加出从文字边缘向外平滑淡出的渐变光带，近似高斯辉光；
- 每环的采样点随周长增多（`clamp(2πr/2.2, 8, 28)`），保证光带连续、不出现缺口；
- `glow_radius` 越大层数越多（2~6 层），采样点总数受 `SAMPLE_BUDGET = 96` 约束，避免一行文字被复制上百次拖垮帧率；
- 呼吸脉冲 / 动画发光倍率照常叠加，`intensity > 1` 能真正提亮而不被提前截平。

`font.glow` 与样式级 `glow_effect`（覆盖光晕颜色 / 半径 / 呼吸脉冲）都自动使用新的渐变发光，横排、竖排逐字、Credits 文本全部生效。示例：`default_styles/glow_gradient_demo.json`。

### 2. 隐藏开关 `old_glow`（保留旧版重影）

旧版「单半径 8 方向等亮重影」的实现**没有删除**，保留为隐藏开关，供快速对比 / 回归测试。在 `font` 或 `glow_effect` 段里加任一写法即可切回：

```json
"font": { "glow": true, "old_glow": true }
"font": { "glow": true, "glow_mode": "old" }
"glow_effect": { "radius": 6, "glow_mode": "classic" }
```

`glow_mode` 别名 `old` / `legacy` / `classic` 等价。`font` 与 `glow_effect` 任一方开启即生效（渲染层取「或」）。**默认关闭**，即默认使用描边渐变发光。这是隐藏配置，不写进正式样式模板；解析由 `StyleConfigLoader.oldGlowFlag(...)` 统一处理。

### 3. 修复「字体闪一下 / 渐隐后闪一下再消失」

两处确定性根因（均在 `animation/AnimationRegistry.compose`）：

| 现象 | 旧逻辑问题 | 修复 |
| --- | --- | --- |
| 有时候闪一下再出现 | 入场动画仅在 `time < start + 入场时长`（开区间）内应用；`neon_flicker` 之类在窗口末端 alpha 可能仍在暗帧，窗口一关闭就**不再应用**、`RenderParams.alpha` 跳回默认 `1.0`。最后一帧落在亮/暗帧取决于帧率 →「有时候」 | `AnimationEnvelope` 在入场窗口末端（最后 22%）按 smoothstep **平滑收敛回中性**，窗口关闭前后无缝衔接 |
| 渐隐后突然闪一下再消失 | 短句时入场 / 出场窗口重叠，入场窗口在渐隐进行中突然关闭，同样把 alpha 从暗帧拉回 `1.0`；另外 `compose` **接收 `visibleEnd` 却完全没用**，出场以 `end + 固定时长` 归一化，而字幕实际在 `visibleEnd`（会被下一句 `nextStart` 截断）消失 | 同上收敛修复；出场窗口改以 `visibleEnd` 为终点，渐隐总在字幕移除那一刻恰好归零，越过终点后保持终态 `0`、不回弹 |

`animation/AnimationEnvelope.java` 是纯 Java、确定性实现（入场进度 / 收敛权重 / 出场窗口 / 终点保持），保证 alpha 序列逐帧连续、无孤立尖峰，暂停 / 恢复 / 跳时间都不跳变。第 8 段自检用内联复刻的**旧版 `compose` 做对照**，并注册一个「末端恒定暗但无固有阶跃」的自定义动画，精确证明窗口关闭跳变已消除。

### 新增 / 改动文件（0.2.7）

| 文件 | 作用 |
| --- | --- |
| `render/GlowLayers.java` | 描边渐变发光的层规划器（纯 Java，半径 / alpha 单调、采样预算） |
| `animation/AnimationEnvelope.java` | 动画窗口连续性包络（纯 Java） |
| `animation/AnimationRegistry.java` | `compose` 接入收敛与 `visibleEnd` 终点 |
| `render/TextPainter.java` | glow 分流：渐变发光（默认）/ 旧版重影（`oldGlow`） |
| `config/FontConfig.java` · `config/GlowConfig.java` | 隐藏 `oldGlow` 字段与 `copy()` 传递 |
| `config/StyleConfigLoader.java` | 解析 `old_glow` / `glow_mode` 隐藏键 |
| `render/SubtitleRenderer.java` · `render/CreditsRenderer.java` | `glow_effect` 覆盖时传递 `oldGlow`（取「或」） |
| `default_styles/glow_gradient_demo.json` | 渐变发光 + 呼吸脉冲示例（含隐藏开关说明） |
| `verify/GlowFlickerSelfTest.java` | 第 8 段自检（92 项，含旧版逻辑对照） |

---

## 十六、v1.0.0：全新 .sfst 格式 / 样式与动画分离 / 独立动画方案 / 第三方注册与导出

### 16.1 `.sfst` 对象块格式（重大变更）

旧 `.sfst` 与 `.srt` 三行结构太像、多条文字难以辨认，v1.0.0 彻底重做为对象块。每个条目是一个 `{ ... }`：

```
{
  style:"dialogue"                    // 字形样式注册 id（可省略，回落整表默认）
  timeline:[00:00:01 - 00:00:04]      // 开始 - 结束；结束可省略 / 写 - 或 ?
  text:"{#5c668e}你好{-end}\n世界"    // 保留全部参数转义，\n 手动换行
  animation:"neon_intro"              // 可选：独立动画方案 id
}
```

- 字段顺序随意、键名大小写不敏感；字段 / 块之间的空行与 `#`、`//` 注释被忽略。
- `text` 完整保留 `{#色值}` / `{time}` / `{mc:...}` / 裸 `§` / `{img:...}` / `{lang:...}` / `\n` 等转义，行内花括号不再误判为块边界。
- `timeline` 兼容 `HH:MM:SS,mmm` / `MM:SS.xx` / `[MM:SS.xx]` / 纯秒数；结束省略时自动补到下一条开始时间。
- **完全兼容旧三行块**：`SfstBlocks.parse` 先尝试对象块，未发现则自动回落，老字幕无需迁移。

### 16.2 样式与动画分离

- **字形样式 `SubtitleStyleConfig`**：只负责字色、字号、排版、描边、文字装饰（发光 / 图案装饰）、字体样式。
- **动画方案 `AnimationPreset`**：只负责入场 `entry` / 出场 `exit` / 常驻 `idle` 三段动画（霓虹闪烁、震动、炫光、打字机、故障、弹入、粒子消散等）。
- 引用规则：台词 `animation:"id"` 优先 → 样式 `"animation_ref": "id"` → 样式内嵌动画；未注册时安全回落。`StyleComposer.compose` 在渲染期合成，不污染注册表原始样式。

### 16.3 独立动画方案 / 继承 / 预设

```json
{
  "id": "neon_intro",
  "extends": "base_preset",
  "entry": { "preset": "neon_flicker", "duration": 900, "params": { "flicker_count": 3 } },
  "exit":  { "preset": "fade_out", "duration": 400 },
  "idle":  { "preset": "shimmer", "band_width": 3, "speed_tick": 0.3 },
  "custom": { "任意第三方键": 123 }
}
```

- 动画方案放 `config/cinematic_subtitles/animations/*.json` 或代码注册；随模组附带 5 套预设：`neon_intro` / `typewriter_reveal` / `pop_shake` / `glitch_cut` / `soft_blink`。
- `extends` 继承：只覆盖少数参数派生新风格，未设置的段完整继承基底，同名 preset 的 `params` 逐键合并。

### 16.4 第三方注册与导出

- API：`registerAnimationPreset(...)` / `registerAnimationPreset(id, json)` / `registerStyle(id, json)` / `styleTemplate(id)` / `animationPreset(id)`；第三方可用自己的配置方案完整注册全新样式/动画，也可用本模组自研样式副本改造或 `extends` 派生。
- 样式与动画都带 `customParams`，第三方任意参数随导出原样写回 JSON。
- 指令：`/subtitles export style [id]`、`export animation [id]`、`export both <styleId> <animationId>` 分别写入 `styles/`（既有目录）、`animations/`（新增目录，复数命名便于区分）（省略 id 导出全部）；`/subtitles animations` 列出全部方案。API 对应 `exportStyle` / `exportAnimationPreset` / `exportStyleAndAnimation`。

### 新增 / 改动文件（1.0.0）

| 文件 | 作用 |
| --- | --- |
| `parser/SfstBlocks.java` | 新对象块解析 + 旧三行块回落，Block 增加 `animation` |
| `subtitle/SubtitleEntry.java` · `SubtitleTable.java` · `parser/SfstParser.java` | 逐句 `animationOverride` 透传 |
| `config/AnimationPreset.java` · `AnimationPresetRegistry.java` | 独立动画方案与注册表（继承、内置预设、第三方扩展） |
| `config/AnimationPresetLoader.java` · `ConfigExporter.java` | 动画方案解析/加载与样式/动画 JSON 导出 |
| `animation/StyleComposer.java` | 渲染期「样式 + 动画方案」合成 |
| `config/StyleConfigLoader.java` | `styles/`、`animations/` 目录；`animation_ref` / `extends` / 自定义参数解析 |
| `api/SubtitleAPI.java` · `client/SubtitleCommand.java` | 第三方注册/获取/导出 API 与导出指令 |
| `default_animations/*.json` · `default_subtitles/demo_v1.sfst` | 5 套预设 + 新格式演示 |
| `verify/SfstV1SelfTest.java` · `verify/StyleAnimationSelfTest.java` | 第 9、10 段自检（26 + 37 项） |

---

## 十七、v1.0.1：模糊渐显/渐隐动画 / 独立装饰特效 decorates / 配置函数

### 17.1 模糊动画

- **`blur_in`（渐显模糊入场）**：字幕出现时从「失焦 + 半透明」平滑过渡到「清晰 + 全不透明」。模糊强度随入场进度 1→0，并接入 0.2.7 的动画包络在窗口末端继续收敛到清晰，无闪烁跳变。参数 `radius`（模糊半径，默认 4px）。
- **`blur_fade_out`（模糊渐隐出场）**：字幕消失时从「清晰」过渡到「模糊 + 透明」，终点 alpha=0、模糊=1 保持不回弹。
- 两者与既有动画一样可用 `animations/*.json` 配置，被台词 `animation:"id"` 或样式 `animation_ref` 引用。
- **模糊采样层 `render/BlurField.java`**：纯 Java 同心环采样，把「模糊强度」转成带 alpha 权重的错位副本；强度 0 收敛到单个锐利副本（零额外开销），强度越高副本越多越分散，采样预算上限 25。渲染层 `TextPainter.drawRichBlurred` / `drawCharColoredBlurred` 据此多次错位绘制，外圈副本关闭 glow/outline 防过曝。

### 17.2 独立装饰特效 decorates

装饰特效与字幕动画、字形样式都分离：一条装饰 = 一张 PNG/GIF 资源 + 一组运动参数，绑定到字幕后在包围盒附近叠加绘制，随字幕出现/消失。

- **资源**：来源 `auto` / `file` / `resource`（同 `{img:}`），可指向外部文件或资源包，GIF 按 `fps` 取帧；尺寸为像素宽高或相对字幕包围盒比例（`size.relative`）。
- **运动（幅度 + 速度）**：
  - `move`：`amplitude_x/y`（像素幅度）、`speed_x/y`（周期/秒）、`wave`（sine/triangle/saw）；
  - `rotate`：`amplitude_deg`（角度幅度）、`speed_deg`（周期/秒）；幅度 0 + 速度非 0 = 匀速旋转；
  - `scale`：`amplitude`（比例幅度，如 0.15 = ±15%）、`speed`、`wave`。
- **配置与导出**：放 `config/cinematic_subtitles/decorations/*.json`（复数，与 `styles/`、`animations/` 并列），随包 3 套预设 `spin_runes` / `float_sparkles` / `pulse_halo`。指令 `/subtitles export decoration [id]` 单独导出到 `decorations/`，`/subtitles decorations` 列出全部。
- **附加到样式**：样式新增 `decorate_ref`（或 `decorate`）字段；`front:false` 可让装饰画在字幕后。
- **第三方扩展**：装饰带 `customParams`（随导出原样写回）、`extends`（基于内置装饰派生）；新 API `registerDecoration` / `registerDecoration(id, json)` / `decoration(id)` / `decorations()` / `exportDecoration(id)` / `attachDecoration(type, id)`。

### 17.3 配置函数

- `SubtitleAPI.registerDecorationMotion(id, (decoId, seconds) -> DecorationMotion.State)`：第三方登记一条自定义运动配置函数，求值阶段按装饰 id 覆盖内置结果；`unregisterDecorationMotion(id)` 取消。装饰运动因此可被完全编程。

### 新增 / 改动文件（1.0.1）

| 文件 | 作用 |
| --- | --- |
| `animation/RenderParams.java` · `animation/AnimationEnvelope.java` | 新增 blur / blurRadius 通道，参与 merge/copy 与末端收敛 |
| `render/BlurField.java` | 纯 Java 模糊采样（`Sample` / `plan` / `totalAlpha`） |
| `animation/PresetAnimations.java` · `animation/AnimationRegistry.java` | `blur_in` / `blur_fade_out` 预设与注册 |
| `render/TextPainter.java` · `render/SubtitleRenderer.java` | 模糊多次采样绘制 + 装饰特效叠加渲染 |
| `config/DecorationEffect.java` · `config/DecorationRegistry.java` | 独立装饰配置（资源/尺寸/锚点/运动）、注册表与内置预设 |
| `config/DecorationLoader.java` | 装饰 JSON 解析/加载/导出（含 extends 与自定义参数） |
| `animation/DecorationMotion.java` | 装饰运动确定性求值 + 第三方配置函数（registerOverride） |
| `config/StyleConfigLoader.java` · `config/ConfigExporter.java` · `config/SubtitleStyleConfig.java` | `decorations/` 目录、`decorate_ref` 解析/导出/`doubleOf` 辅助 |
| `api/SubtitleAPI.java` · `client/SubtitleCommand.java` | 装饰注册/获取/导出/附加 API 与 `export decoration` / `decorations` 指令 |
| `default_decorations/*.json` | 3 套随包装饰预设 |
| `verify/V101SelfTest.java` | 第 11 段自检（54 项） |

### 17.4 构建修复与实测（随源码包保留）

以 **ForgeGradle 6.x + Gradle 8.1.1 + JDK 17** 对 1.20.1 / Forge 47.3.0 执行完整 `gradle build`（含 `reobfJar`），`BUILD SUCCESSFUL`，产物 class major 61。构建期修复三处遗留问题，源码包已保留修正：

| 文件 | 问题 | 修正 |
| --- | --- | --- |
| `render/ParticlePainter.java` | 顶层导入 `com.mojang.blaze3d.platform.SourceFactor` / `DestFactor` 在 1.20.1 不存在 | 改用 `GlStateManager.SourceFactor.SRC_ALPHA` / `GlStateManager.DestFactor.ONE`（内部类枚举） |
| `render/SubtitleRenderer.java` | 装饰渲染 `anchorX`/`anchorY` 第 4 参传 `0.0F`，与 `int offsetX/offsetY` 签名不符（lossy conversion） | 改为 `0` |
| `settings.gradle` | foojay 联网解析插件需在线解析 toolchain | 构建时临时移除并使用本地 JDK 17，构建后已还原，交付版保持原样 |

产物 `build/libs/cinematic_subtitles-1.0.1.jar` 可直接放入 `mods/` 运行。

---

## 十八、v1.0.2：虚拟幕布 screen_bind / 字体特效系统 fontfx

### 18.1 虚拟幕布（字幕绑定特定摄像机）

字幕**默认全屏**（任何画面都显示）。绑定幕布白名单后，字幕只在被绑定的机位画面上渲染——双摄像机 / 多屏演出中，白名单之外的画面一律不画字幕，且字幕始终叠加在非白名单机位的底层画幅之上。

| 能力 | 用法 |
| --- | --- |
| 类型级绑定 | `SubtitleAPI.bindTypeToScreen("system_line", "pilot_view")` |
| 样式级绑定 | 样式 JSON `"screen_bind": ["pilot_view", "unbound:moment"]` |
| 逐句级绑定 | `.sfst` 对象块 `screen_bind:["..."]`（优先级 逐句 > 样式） |
| 画幅窗 | `CinemaScreen.window(id,x,y,w,h)` 区域裁剪（分屏/画中画） |
| 宿主声明幕布 | `ScreenStage.declare(...)` / `setActive(...)`（600ms TTL）/ `registerProvider(...)` |
| 通配 | `"*"` 或空白名单 = 未绑定（全屏） |
| Unbound 桥 | 安装 unbound 后 7 种 HUD 画面自动成为 `unbound:<mode>` 全屏幕布 |
| 查看状态 | `/subtitles screens` |

核心类：`screen/CinemaScreen.java`（幕布描述）、`screen/ScreenStage.java`（声明/活跃/匹配/类型绑定）、`screen/ScreenProvider.java`（动态提供者）、`client/UnboundScreens.java`（软依赖桥，纯反射）。

### 18.2 字体特效系统（fontfx，shooting star 式演出）

与动画方案（出场/入场）分离的"字体演出质感"层。样式 `font_fx` / 逐句 `font_fx_override`；目录 `fontfx/*.json`；`extends` 继承；第三方 Java 注册与导出。

| 预设（14 套内置） | 效果 |
| --- | --- |
| `shooting_star` / `shooting_star_gold` / `star_rain` | 流星划入拖尾 + 发光脉动 |
| `glitch_shift` / `_heavy` / `_mild` | 故障错位：RGB 色差重影 + 周期故障波（撕裂跳位/微抖/闪烁/发光抬升） |
| `glitch_shift_shader` | 同上，**shader 模式**：离屏 FBO + GLSL 核心着色器 `cinematic_subtitles:fontfx_post` 逐像素横带撕裂 |
| `typewriter_slam` | 打字机砸落（逐字延迟 + 下落 + 弹性回弹） |
| `glyph_wave` | 字符波浪（逐字相位差 y 位移 + 微缩放） |
| `char_scatter` | 单字崩解飞散（hold 后确定性向外飞散 + 旋转 + 淡出） |
| `extrude` / `extrude_boss` | 字体立体化：多层渐暗挤出副本成 3D 厚度 + 倾角摆动 + 辉光脉动 |
| `bloom_pulse` / `bloom_intense` | 真 bloom 辉光（shader 8 方向邻域加色，强度/半径/脉动可调） |

**字体纹理平滑**：运行时把字体纹理过滤改 LINEAR（GlyphFilterMixin 的零侵入等效实现），`pxScale` 放大字号平滑不锯齿；`SubtitleAPI.setFontSmoothing(boolean)` 全局开关。

**第三方扩展**：纯 CPU 特效实现 `FontEffect` 即可；shader 特效实现 `FontFxRenderHook`（pre/post 钩子拿 GuiGraphics 做 GL），或声明自定义核心着色器 `shaderProgram()`。

**性能原则**：未绑定零参与（`FontEffect.sample` 不被调用、不建对象）；shader 通道 FBO 惰性创建（无绑定不占显存）；GL 失败一次性降级 CPU（不刷日志）；全部特效为确定性纯函数（seed + 时间哈希），可逐帧自检。

核心类：`fontfx/FontEffect.java`（接口 + State：拖尾/色差/立体化/逐字状态/bloom）、`fontfx/FontEffectRegistry.java`、`fontfx/FontFxLoader.java`（JSON 工厂，4 种 kind）、`fontfx/GlitchShiftFx.java` / `PerCharFx.java` / `ExtrudeFx.java` / `BloomFx.java`、`render/FontFxShaderPass.java`（FBO + GLSL 通道）、`render/FontSmoothing.java`（纹理平滑）、`render/TextPainter.java`（`drawRichPerChar` / `drawRichExtruded`）、`render/SubtitleRenderer.java`（特效分流 + 色差副本 + shader 通道接入）。

### 18.3 验证与构建

- 自检扩展为**十二段、1074 项全部通过 / 0 失败**（新增 `verify/V102SelfTest.java` 115 项）。
- **1.20.1 Forge 实测构建通过**：ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0，`gradle build` 全量通过（含 reobfJar），产物 `cinematic_subtitles-1.0.2.jar`（class major 61）。

## 十九、v1.0.3：字体三项——OTF 支持 / oversample 高清化 / 缺字回退链

### 19.1 OTF 字体支持

`.ttf` / `.otf` / `.ttc`（取首个字体）**同一通路加载**。实测确认 LWJGL 3.3.1 的 stb_truetype（与 MC 1.20.1 同版本）完整支持 **CFF/OTTO 轮廓**：InitFont、字形索引、advance、位图光栅化在独立 JVM 测试中全部通过（以 Source Sans 3 OTF 实证），此前"stb 读不了 OTF"的认知过时，无需引入 AWT 栅格化备选路径。

- 加载位置不变：`config/cinematic_subtitles/fonts/`、绝对路径、资源包 `assets/.../fonts/`；
- 解析失败自动回退 `font.fallback_builtin` → 游戏原生字体；
- **自定义字体零改动兼容 shooting star 全套特效**（1.0.2 的 per_char / extrude / bloom / glitch 含 shader 模式全部经 `Font` 抽象绘制）。

### 19.2 oversample 高清化与精调

| 配置键 | 默认 | 说明 |
| --- | --- | --- |
| `font.oversample` | 2.0 | 字形按 `size × oversample` 光栅化、绘制缩回 1/oversample；**版面尺寸与行宽完全不变**（原版 advance 内部已除回），仅清晰度提升。自动 clamp 1..4；CJK 大字符集建议 2.0，英文标题字体可上 4.0 |
| `font.shift_x` / `font.shift_y` | 0 | 字形微调（GUI 像素），立体化/基线对齐用 |

配合 shooting star 的放大 / 立体化 / bloom / 字体纹理平滑（LINEAR）效果明显更细腻，大字号边缘无锯齿。

### 19.3 缺字回退链（英文字体 + 中文台词不再是空白/tofu）

| 配置键 | 说明 |
| --- | --- |
| `font.fallback_external` | 按顺序**逐字形**回退的字体文件列表（JSON 数组，或分号/逗号分隔字符串） |

回退顺序：主字体 → `fallback_external` 各字体（按列表顺序）→ **游戏原生字体**（自动覆盖 unifont 的 CJK 等）。缺字由 `glyphIndex == 0` 识别，**不会画出 tofu 框**；原生字体逐字委托经反射按类型匹配实现（不依赖 SRG 字段名），探测失败静默降级。F3+T 资源重载后字体缓存自动失效重建（原生 provider 被原版关闭重建）。

```json
{
  "font": {
    "source": "external",
    "path": "fonts/main.ttf",
    "size": 20,
    "oversample": 3,
    "fallback_external": ["fonts/cjk.otf", "fonts/bold.ttf"],
    "shift_x": 0.5,
    "shift_y": -1.5
  }
}
```

导出（`/subtitles export`）：新键仅在非默认值时写出，导出↔解析 round-trip 无损。

### 19.4 验证与构建

- 自检扩展为**十三段、1125 项全部通过 / 0 失败**（新增 `verify/V103SelfTest.java` 51 项：oversample clamp 边界、新字段默认值、解析（含非法值收敛与字符串写法）、copy 隔离、导出键与非默认省略、round-trip）。
- **1.20.1 Forge 实测构建通过**：ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0，`gradle build` 全量通过（含 reobfJar），产物 `cinematic_subtitles-1.0.3.jar`（class major 61）。

## 二十、v1.0.4：fx 独立样式体系 / sfst 新参数 / credits 增强 / 多屏自适应

### 20.1 fx 独立样式体系（与 style 完全分离）

**语义**：特效字属于非常规样式——普通 `style_type` 只走现有 2D 游戏内字幕渲染框架；字面纹理 / 3D 立体等效果**仅在 fx 模式中配置调用**，两套互不掺和。

fontfx JSON（`config/cinematic_subtitles/fontfx/*.json`）新增 `"style"` 块（fx 独立样式）：

```json
{
  "id": "boss_glitch", "kind": "glitch_shift",
  "chroma": 2.5,
  "style": {
    "size": 30, "color": "#EAEAEA",
    "source": "external", "path": "fonts/boss.ttf",
    "oversample": 2, "shift_x": 0, "shift_y": -1,
    "fallback_external": ["fonts/cjk.otf"]
  }
}
```

fx 样式复用 FontConfig 全部字体能力（吃上 1.0.3 的 OTF / oversample / 缺字回退链）。一个 `fx_effect` id 即携带"特效 + fx 样式"全套。

### 20.2 sfst 新增条目参数

| 参数 | 写法 | 语义 |
| --- | --- | --- |
| `fx_effect` | `fx_effect:"glitch_shift_shader"` | 独立于 style 的字体特效 id；**不填默认走 style_type 常规样式** |
| `fx_font` | `fx_font:true` | 该条**只走特效字**：fx 样式渲染，跳过 outline / glow / shadow / 装饰框 / 粒子 / 常驻动画（入场出场动画保留） |
| `pos` | `pos:[120,-40]` 或 `pos:120,-40` | 屏幕相对显示坐标 `[int,int]`（相对屏幕中心的偏移，GUI 像素，支持小数）；**默认屏幕正中心**；不同 pos 自动独立分组定位 |

`style` / `timeline` / `text` 基础框架不变。

### 20.3 credits 增强

| 配置 | 说明 |
| --- | --- |
| `"scale": 0.75` | **整体元素缩放**（0.05..8，默认 1.0）——字号 / 行高 / 行距 / 组距 / 上下内边距 / 图片尺寸与间距同步缩放，解决 credits 占满全屏的问题 |
| `"title_decor": {...}` | **标题上下横杠包裹**：`enabled` / `char`（默认 `-`）/ `count`（默认 10）/ `gap`（默认单空格）；简写 `true` 或 `"≡"`；自动作用于所有组标题与嵌套节标题。标题 / 正文分区样式不变，手机端同字体用法不受影响 |
| `"clip": { "x": 160, "y": -120, "w": 960, "h": 540 }` | **指定截断范围**：内容流 / 浮层图 / 粒子裁剪在框内，**背景图画满屏不受影响**；x/y 为负表示距右/下边缘——为第四部"边框内裁剪、框外纯背景图渲染"演出做准备 |

### 20.4 多屏自适应缩放

非全屏幕布窗（白名单机位画幅窗）把**整屏布局**按 `min(winW/screenW, winH/screenH)` 缩小并移入窗口内**相同相对位置**（缩放后的整屏画幅在窗内居中，宽高比不同时留边），仍裁剪在窗内——左右分屏时字幕等比缩进各自半屏。

### 20.5 修复与验证

- **修复**：fontfx JSON id 透传——`{"id":"xxx","kind":"glitch_shift"}` 的 id 自 1.0.2 起被工厂父 id 吞掉（自定义 id 特效文件会注册成内置 id 造成覆盖），现已正确透传，导出同样保留。
- 自检扩展为 **14 段、1193 项全部通过 / 0 失败**（新增 `verify/V104SelfTest.java` 67 项）。
- **1.20.1 Forge 实测构建通过**：ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0，`gradle build` 全量通过（含 reobfJar），产物 `cinematic_subtitles-1.0.4.jar`（class major 61）。

---

## 二十一、v1.1.0：世界空间投影字幕 / 遮挡擦除 / 贴花 API / 多 style 合并 / Credits 增强

> 架构级更新。完整中英双语日志见 [changelogs/1.1.0.md](changelogs/1.1.0.md)。

### 21.1 世界空间投影字幕（WorldSurface）

字幕可作为「场景内投影元素」绑定并绘制在 3D 坐标中（贴在方块面 / 实体表面）。通过 `SubtitleAPI.addWorldSurface(...)` 单独添加，绑定类型 `WORLD` / `BLOCK` / `ENTITY`（跟随移动）/ `ELEMENT`（假 clientLevel）；投影几何 `BILLBOARD` / `FACE`（贴花）/ `WORLD_ALIGNED`。**纯客户端**，无服务端也能渲染。

### 21.2 贴花与画幅参数

`WorldSurface` 统一承载图片 / GIF / 文本贴花，参数包含：绑定元素、画幅大小、裁剪模式（`CROP` 裁掉超出 / `FIT` 等比显示 / `FILL` 等比填满）、缩放（默认自动填充绑定区域完整屏幕，亦可 API 指定全屏百分比）、擦除效果、字体样式参数（复用 style + 自定义 TTF）。`KeyframeSurface` 支持关键帧单独添加。

### 21.3 遮挡擦除（text_mask）

只有 `SubtitleAPI.markTextMask(elementId)` 标记的元素经过字幕时才遮挡擦除。`removeWhenFullyMasked`：**开** = 逐字形永久擦除、整条擦完立即停止渲染与掩码更新；**关** = 暂态遮挡、元素离开后原位置重新露出。擦除支持出/入场动画（`enterMs`/`exitMs`）。

### 21.4 标签提取替换 / 多 style 合并

`{tag="..."}` 标记可按标签批量提取并替换为指定字幕文件。单文件合并多字体时：**先核对 style、再看时间轴重叠**——同 style 重叠则下一条整条替换上一条，异 style 并行渲染。

### 21.5 .sfst 新字段

`world` / `bind` / `target` / `placement` / `crop` / `world_scale` / `erase` / `remove_when_masked` / `erase_enter` / `erase_exit` / `tag`。

### 21.6 Credits 增强

`total_duration`（秒，float）按「首行首像素出现 → 尾行末像素滚出屏幕」整段行程自动换算滚动速度；`speed` 优先。`orientation`：`vertical` 竖排从右往左滚、`horizontal` 横排从下往上滚。

### 21.7 验证

自检 **15 段 1291 项全部通过 / 0 失败**（新增 `V110SelfTest.java` 98 项）；1.20.1 Forge 全量构建通过（含 reobfJar），产物 `cinematic_subtitles-1.1.0.jar`。

---

## 二十二、v1.1.1：3D 字体运动动画 / 立体厚度 / shooting star 适配 / 运动模式 / 命令重构

> 完整中英双语日志见 [changelogs/1.1.1.md](changelogs/1.1.1.md)。

### 22.1 3D 字体时间轴运动动画
`WorldMotionTrack` 关键帧 `time@x,y,z,yaw,pitch,roll;...` 让 3D 字幕沿世界坐标 + yaw/pitch/roll 轨迹运动；尾部通道可省略、未定义沿用前帧。世界坐标 / 相对坐标（`relative`）。

### 22.2 立体厚度（Extrusion）
`thickness` 沿文字法线挤出多层侧厚（类 MC 标题），`extrudeColor` 侧面色；shooting star 01 技能的 ex 立体效果通过 `Extrude` 特效状态映射为厚度 + 侧面着色。

### 22.3 shooting star 特效适配 3D 字体
3D 字幕可挂载任何 fontfx；`WorldTextFxAdapter` 把特效状态映射为划入位移 / 拖尾副本 / 发光 / 附加旋转 / 厚度，出/入场动画叠加在轨道运动之上。

### 22.4 运动模式（缓动曲线）系统
`MotionEase` 完整 Penner 缓动库：**匀速线性** `linear`、**平滑淡入淡出** `ease_in_out`/`smooth`、缓入/缓出、sine/quad/cubic/quart/quint、expo/circ、back/elastic/bounce、step，含中文别名「匀速/平滑/回弹/弹性/弹跳/阶跃」。**坐标与旋转分别指定**：`^posMode|rotMode`（单模式则共用）；`ease` 全局项可被 `pos_ease`/`rot_ease` 覆盖；`spin_ease` 缓动自转。示例：`0@0,0,0^linear|bounce_out;2@5,1,-3,90,0,0`。

### 22.5 命令体系重构
2D 触发命令迁移到 `screen_text` 子命令组（顶层保留别名）；新增 `3dfx_subtitle`（世界内投影渲染）：擦除开关、时间轴世界坐标、朝向、厚度、自转、运动模式、特效与样式。

### 22.6 .sfst 与 API
新增 world_* 字段；`SubtitleAPI`：`parseWorldMotion` / `motionEase(name)` / `applyMotionEase(track,pos,rot)` / `add3dfxSubtitle` / `parse3dfxOptions`。

### 22.7 验证
自检 **16 段 1253 项全部通过 / 0 失败**（V111SelfTest 132 项）；1.20.1 Forge 全量构建通过（含 reobfJar）。

## 二十三、v1.1.2：字幕分段呈现 / 公共版权黑体 / 发光条纹修复

> 完整中英双语日志见 [changelogs/1.1.2.md](changelogs/1.1.2.md)，成品见 [releases/](releases/)。

### 23.1 字幕分段呈现 `{segmentation:N}`
台词中的 `{segmentation:N}` 被转义为分段符，`N` 为**间隔秒数（支持小数）**。前段先显示并保持当前 style 不替换，等待 N 秒后后段**追加到同一句末尾**逐字延长，最终呈现完整台词。左侧竖排歌词与中间横排旁白共用同一机制，对所有来源（SRT/LRC/JSON/sfst/命令/API）生效。示例：`我的世界{segmentation:2.5}探索光明的世界`。

### 23.2 公共版权黑体 TTF + 样式样本
内置 **Noto Sans CJK SC Regular**（SIL OFL 1.1 公共版权黑体，见 `fonts/OFL.txt`），子集化约 2.2 万常用码点；样式样本 `default_styles/heiti_cn.json` 可直接调用。

### 23.3 发光条纹全局修复
描边环采样点取整后多像素重叠导致 alpha 累积过曝（水平条纹/网格）。`GlowLayers.rasterize()` 做像素级去重 + alpha 合成，每个像素只绘制一次，光晕平滑且采样更少。

### 23.4 验证
自检 17 段全部通过 / 0 失败（V112 新增 58 项）；1.20.1 Forge 全量构建通过（含 reobfJar），产物 `cinematic_subtitles-1.1.2.jar`。
