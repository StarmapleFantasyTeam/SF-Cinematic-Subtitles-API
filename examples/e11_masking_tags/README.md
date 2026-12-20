# 模块 11 · 遮挡擦除 / 标签 / 多段合并

三个相关能力：

1. **遮挡擦除**：用 `text_mask` 标记场景元素，只有被标记的元素才会遮挡开启擦除的世界字幕（配合模块 10 的 `Erasure`）。
2. **标签提取 / 替换**：从台词里提取 `{tag="..."}`，按标签批量替换字幕行或世界字幕。
3. **多 style 合并**：同 style 时间轴重叠时下一条整条替换上一条，异 style 并行保留。

## 何时调用

- `markTextMask` / `unmarkTextMask`：场景元素出现 / 消失时。
- `extractTags` / `replaceTaggedSubtitles` / `mergeStyles`：脚本预处理阶段（触发前）。

## 核心 API

| 方法 | 说明 |
|---|---|
| `markTextMask(String elementId)` | 给元素打 text_mask 标记（实体 uuid / 名称 / 代码元素 id） |
| `unmarkTextMask(String elementId)` | 移除标记 |
| `hasTextMask(String elementId)` | 是否标记 |
| `extractTags(String raw)` | 从台词提取 `{tag="..."}` 标签列表 |
| `replaceTaggedSubtitles(SubtitleTable, String tag, SubtitleTable)` | 按标签批量替换字幕行 |
| `mergeStyles(SubtitleTable)` | 多 style 合并（返回 MergeResult） |
| `replaceWorldSurfacesByTag(String tag, WorldSurface)` | 按标签批量替换世界字幕（模块 10） |

## 结果类

**`ScriptTransform.ReplaceResult`**
- `table`：替换后的表
- `replaced`：被替换的行数

**`ScriptTransform.MergeResult`**
- `tracks`：`Map<String, List<SubtitleEntry>>` 合并后的轨道
- `removedBySameStyleOverlap`：因同 style 重叠被删除的条数

## 合并规则

- **同 style**：时间轴重叠时，下一条**整条替换**上一条（不是逐字覆盖）。
- **异 style**：并行保留，各走各的轨道。

## 标签语法

```
{tag="boss"}这句台词属于 boss 标签
```

`extractTags` 返回所有匹配的标签名。替换时按标签名精确匹配。

## 遮挡擦除要点

- 白名单机制：**只有** `text_mask` 标记的元素会遮挡；未标记元素即使挡在前面也不擦除。
- 必须给世界字幕设置 `Erasure.enabled=true` 才会生效。
- `removeWhenFullyMasked=true` 时，完全擦除后立即停止渲染并移除（配合模块 10）。

## 完整示例

见 [MaskingAndTagsExample.java](MaskingAndTagsExample.java)。
