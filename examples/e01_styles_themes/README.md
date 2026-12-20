# 模块 01 · 样式注册与主题

样式（style / type）决定字幕的**颜色、字体、发光、布局、动画引用**等全部外观。它是其它所有功能的基础——触发字幕时传入的 `subtitleType` 就是这里注册的样式 id。

## 何时调用

模组初始化阶段（客户端）注册样式即可。通常放在 `FMLClientSetupEvent` 或你的客户端 init 流程里。

## 核心 API

| 方法 | 说明 |
|---|---|
| `registerStyle(String id, String json)` | 用 JSON 文本一行注册样式（最常用） |
| `registerStyle(SubtitleStyleConfig config)` | 用配置对象注册（适合代码动态构建） |
| `styleTemplate(String id)` | 取一个已有样式的**副本**，便于基于它扩展 |
| `getStyle(String id)` / `hasStyle(String id)` | 查询 / 判断样式是否存在 |
| `registeredTypes()` | 列出所有已注册样式 id |
| `exportStyle(String id)` | 导出样式到 `config` 目录，返回 `Path` |
| `reloadStyles()` | 重载全部样式（同步刷新图片缓存与字幕库） |

## 关键配置类

**`FontConfig`**（`style.getFont()`）：

| 方法 | 说明 |
|---|---|
| `setSource(FontSource)` | 字体来源：`BUILTIN` / `EXTERNAL` / `GAME_NATIVE` |
| `setSize(int)` | 字号 |
| `setColor(String)` / `setGlowColor(String)` | 正文色 / 发光色，支持 `#RRGGBB` |
| `setGlow(boolean)` / `setGlowRadius(int)` | 发光开关与半径 |
| `setShadow(boolean)` / `setOutlineWidth(int)` | 阴影 / 描边 |

**`SubtitleStyleConfig`** 常用项：`setType`、`setFont`、`setPerLineDuration(int)`（每行毫秒）、`setAnimationRef` / `setDecorateRef` / `setFontFx`（引用动画 / 装饰 / 字体特效）、`setScreenBind(List<String>)`（幕布白名单，见模块 08）。

## 注意事项

- JSON 里 `type` 可省略，注册时自动用 `id` 填充。
- `styleTemplate()` / `getStyle()` 返回的是**副本**（`copy()`），改它不会影响已注册样式，需再调用 `registerStyle` 才会生效。
- 内置样式样本：`lyric_cn`、`dialogue`、`credits`、`heiti_cn`（v1.1.2 新增的公共版权黑体）等，可直接 `styleTemplate` 参考其字段写法。
- 用 `BUILTIN` 字体时 `path` 直接写文件名（如 `NotoSansSC-Regular.ttf`），会自动映射到 `cinematic_subtitles:fonts/`。

## 完整示例

见 [StyleAndThemeExample.java](StyleAndThemeExample.java)。
