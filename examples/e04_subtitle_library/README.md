# 模块 04 · 字幕库与内嵌字幕

字幕库统一管理所有可用字幕（文件扫描 + 代码内嵌 + 资源包覆盖），支持**多格式共存**与**首选格式**。适合把台词直接写进 jar、不想外挂资源文件的模组。

## 何时调用

- 内嵌字幕：客户端初始化阶段注册一次。
- 播放：剧情触发点调用 `playSubtitle(id)`。
- 首选格式：设置项变更时调用（会持久化到 config）。

## 核心 API

| 方法 | 说明 |
|---|---|
| `registerEmbeddedSubtitle(String id, SubtitleTable)` | 内嵌一张表（INLINE 变体，不受 reload 清理） |
| `registerEmbeddedSubtitle(String id, SubtitleFormat, String content)` | 内嵌一段脚本文本（自动解析） |
| `removeEmbeddedSubtitle(String id)` | 移除内嵌字幕 |
| `playSubtitle(String id)` | 按 id 播放（自动选首选格式） |
| `playSubtitle(String id, String typeOverride)` | 播放并覆盖样式类型 |
| `setDefaultSubtitleFormat(SubtitleFormat)` / `defaultSubtitleFormat()` | 全局默认格式 |
| `setPreferredSubtitleFormat(String id, SubtitleFormat)` | 逐条首选格式（持久化） |
| `preferredSubtitleFormat(String id)` | 查询逐条首选格式 |
| `subtitleFormats(String id)` | 查询某条可用格式集合 |
| `registeredSubtitles()` | 列出全部已注册字幕（`Entry`） |
| `reloadSubtitleLibrary()` | 重载字幕库 |

## 格式枚举 `SubtitleFormat`

`SRT` / `SFST` / `LRC` / `JSON` / `INLINE`；方法 `from(String)` / `fromExtension(String)` / `key()` / `extension()`。

## 格式优先级（从高到低）

1. 玩家显式偏好（`setPreferredSubtitleFormat`）
2. 资源包覆盖
3. 分组 `root.json`
4. 全局默认（`setDefaultSubtitleFormat`）
5. 内置默认 `SRT`

## Entry 字段

`registeredSubtitles()` 返回的 `SubtitleLibrary.Entry` 含：`id`、`formats`（可用格式集）、`preferred`（首选格式）、`source`（偏好来源，null 表示用默认）。

## 注意事项

- 内嵌表与同 id 的文件变体**共存**，不会互相覆盖；缺失格式会按 `FALLBACK_ORDER` 回落。
- `{lang:键名}` 本地化标签在渲染 / 导出时自动展开，也可用 `expandLang` / `setLangTranslator` 手动处理。
- 设置首选格式会尝试写盘，失败时至少让当前会话生效。

## 完整示例

见 [SubtitleLibraryExample.java](SubtitleLibraryExample.java)。
