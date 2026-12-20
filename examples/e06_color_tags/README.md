# 模块 06 · 颜色标签与行内着色

寄存器颜色标签后，可在台词任意位置用 `{标签}文字{-end}` 改变颜色；也支持 `{mc:...}` 颜色码与裸 `§` 码。

## 何时调用

标签在初始化时注册一次即可；台词文本里的标记在渲染时自动解析。

## 核心 API

| 方法 | 说明 |
|---|---|
| `registerColorTag(String name, String color)` | 注册标签，色值支持 `#RRGGBB` / `0xRRGGBB` / 十进制 |
| `registerColorTag(String name, int argb)` | 用已换算的 ARGB 注册（自动补 alpha） |
| `colorTag(String name)` | 查询标签色值，未注册返回 null |
| `colorTags()` | 快照全部标签 |
| `parseColor(String raw)` | 任意色值写法 → 带 `0xFF` alpha 的 ARGB |
| `stripInlineColors(String raw)` | 去掉行内标记（含 `{mc:...}` 与裸 `§`），返回纯文本 |

## 行内着色语法

```
{hero}勇者啊{-end}，你终于来了。
```

- `{hero}` 开始着色，`{-end}` 结束；可嵌套、可多次。
- 标签名对应 `registerColorTag` 注册的名字。
- 未注册的标签名会被当作普通文本或忽略（不会崩溃）。

## 色值写法

| 写法 | 示例 |
|---|---|
| `#RRGGBB` | `#FFD700` |
| `0xRRGGBB` | `0x00FFCC` |
| 十进制整数 | `16711680`（= 0xFF0000） |

## 注意事项

- 颜色标签是**全局**的，跨所有字幕类型生效；同名重复注册会覆盖。
- `parseColor` 永远返回带 `0xFF` alpha 的不透明色；如需半透明请用 ARGB 整数标签。
- `stripInlineColors` 只去掉颜色标记，不会解码分段标记（`{segmentation:N}`，见模块 13）。

## 完整示例

见 [ColorTagExample.java](ColorTagExample.java)。
