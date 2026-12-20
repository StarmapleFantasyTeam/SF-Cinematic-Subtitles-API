# 模块 13 · 字幕分段呈现（v1.1.2）

台词中的 `{segmentation:N}` 被转义为分段符，`N` 是**间隔秒数（支持小数）**。前段先显示并保持当前 style 不替换，等待 N 秒后后段**追加到同一句末尾**逐字延长，最终呈现完整台词。

> 这是"同一句内累积延长"，**不是换行叠加**。左侧竖排歌词与中间横排旁白共用同一机制。

## 效果示例

```
"我的世界{segmentation:2.5}探索光明的世界"

t=0     我的世界
t=2.5   我的世界探索光明的世界   （后段逐字追加）
```

多段累积：

```
"这是黑暗篇章的终点{segmentation:3}也是光明旅途{segmentation:2}的起点"

t=0     这是黑暗篇章的终点
t=3     这是黑暗篇章的终点也是光明旅途
t=5     这是黑暗篇章的终点也是光明旅途的起点
```

## 何时调用

- 实际演出：**只需把标记写进台词**，渲染层自动处理，无需手动调用门控 API。
- 预处理 / 导出 / 自定义渲染：用下面的 API 手动拆段与门控。

## 核心 API

| 方法 | 说明 |
|---|---|
| `hasSegmentation(String raw)` | 是否含分段标记 |
| `splitSegmentation(String raw)` | 拆成各段（`List<Segment>`） |
| `stripSegmentation(String raw)` | 去掉标记返回连续文本 |
| `revealSegmentation(String raw, double localSeconds, double typeSeconds)` | 某时刻应显示的文本 |

## Segment 类

`SegmentationSplit.Segment`：
- `text`：段文本
- `delay`：相对上一段的间隔秒（第一段为 0）

## 门控语义

`revealSegmentation(raw, localSeconds, typeSeconds)`：
- `localSeconds`：该句开始后的秒数
- `typeSeconds ≤ 0`：后段到点后整段立即出现
- `typeSeconds > 0`：后段逐字追加（默认 0.7 秒/段）
- 返回：该时刻应显示的完整文本（已含前段）

## 语法要点

- 间隔秒数支持小数：`{segmentation:2.5}`、`{segmentation:0.3}`。
- 冒号两侧空格容忍：`{segmentation: 1.0 }` 合法。
- 负间隔 clamp 到 0；多个连续标记表示纯等待空段。
- 与打字机动画协同时取较慢者，不会双重加速。
- 所有来源通用：SRT / LRC / JSON / .sfst / 命令 / API。

## 完整示例

见 [SegmentationExample.java](SegmentationExample.java)。
