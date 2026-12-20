# 模块 05 · 生命周期控制

每条正在播放的字幕对应一个 `SubtitleInstance`（实例）。本模块提供对实例的查询与控制。

## 何时调用

- `pause` / `resume`：剧情需要冻结字幕（如弹出菜单、过场）。
- `terminate`：单条台词被跳过、对话被替换。
- `terminateAll`：场景切换、回主菜单、结束整段演出。

## 核心 API

| 方法 | 说明 |
|---|---|
| `isRunning(String type)` | 该类型是否正在播放（实例存在且可渲染） |
| `pause(String type)` | 暂停（冻结时间轴，不销毁） |
| `resume(String type)` | 恢复 |
| `terminate(String type)` | 终止单条（立即销毁实例） |
| `terminateAll()` | 终止全部 |
| `getInstance(String type)` | 取单个实例，未播放返回 null |
| `activeInstances()` | 所有正在渲染的实例集合 |

## SubtitleInstance 常用方法

- `getType()` —— 实例类型
- `getElapsed()` —— 已播放秒数
- `isRenderable()` —— 是否处于可渲染状态
- `tick()` —— 推进一帧（内部渲染循环调用，一般无需手动调）

## 实例状态说明

- **暂停 vs 终止**：`pause` 只是冻结时间、保留实例，可 `resume` 继续；`terminate` 直接销毁，需重新触发。
- **替换式触发**：对同一 `type` 再次 `trigger` 会自动终止旧实例并换新的，通常无需先 `terminate`。
- `isRunning` 为 false 不代表实例不存在——实例可能存在但处于暂停 / 不可渲染态；要精确判断用 `getInstance(type) != null`。

## 完整示例

见 [LifecycleExample.java](LifecycleExample.java)。
