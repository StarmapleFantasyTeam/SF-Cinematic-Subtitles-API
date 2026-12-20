# 模块 03 · 多格式字幕触发

本模组支持 4 种字幕脚本格式 + 代码内嵌表，触发后字幕按时间轴自动播放、渲染、结束。

## 支持的格式

| 格式 | 触发方法 | 特点 |
|---|---|---|
| **SRT** | `triggerFromSrtString` / `triggerFromLrc` 的兄弟方法 | 标准字幕格式，带时间码 |
| **LRC** | `triggerFromLrc` / `triggerFromLrcString` | 歌词格式，逐行时间点 |
| **.sfst** | `triggerFromSfstString` / `triggerFromSfst` | 本模组扩展格式，支持样式覆盖 / 分段 / 世界字段 |
| **JSON** | `triggerFromJson` | 结构化，便于程序生成 |
| **文件** | `triggerFromFile(Path)` | 按扩展名自动选上面 4 种解析器 |
| **代码内嵌** | `trigger(type, SubtitleTable)` | builder 直接构建 |

## 核心 API

| 方法 | 说明 |
|---|---|
| `trigger(String type, SubtitleTable table)` | 触发一张已构建的表（底层入口） |
| `triggerFromSrtString(type, tableId, srt)` | 触发 SRT 文本 |
| `triggerFromLrc(type, tableId, InputStream)` | 从流触发 LRC |
| `triggerFromLrcString(type, tableId, lrc)` | 触发 LRC 文本 |
| `triggerFromSfstString(type, tableId, sfst)` | 触发 .sfst 文本 |
| `triggerFromJson(type, json)` | 触发 JSON 文本 |
| `triggerFromLocalization(type, keys...)` | 用本地化键逐行触发 |
| `triggerFromFile(type, Path)` | 按扩展名触发文件 |

## SubtitleTable 构建

`SubtitleTable.builder()` 链式方法：

- `.id(String)` / `.type(String)` / `.language(String)` / `.credits(...)`
- `.add(double start, double end, String text)` —— 带起止时间
- `.add(double time, String text)` —— 只给起点，时长用样式默认
- `.build()`

快捷：`SubtitleTable.createSimple(text, durationSeconds, type)` 生成单行表。

查询：`getDuration()` / `getLineCount()` / `primaryEntries()` / `toSrt()` / `exportSrt(path)`。

## 注意事项

- `tableId` 是这张表的标识，用于字幕库 / 资源包覆盖查找；代码内嵌触发可随意取名。
- **分段呈现**（模块 13）在文本里写 `{segmentation:秒}` 即可，所有格式通用。
- 触发是**替换式**的：同一 `type` 再次触发会替换当前实例（除非配置了多段合并，见模块 11）。
- 时间单位是**秒**（`double`），支持小数。

## 完整示例

见 [TriggerFormatsExample.java](TriggerFormatsExample.java)。
