# 模块 08 · 虚拟幕布与多屏

幕布（CinemaScreen）是宿主 CG 系统的"摄像机画面"抽象。字幕可绑定幕布白名单，实现**只在指定画面渲染** + **按画幅自适应缩放 / 裁剪**。用于画中画、多屏 tile、视角切换等演出。

## 何时调用

- `declareScreen`：初始化阶段声明已知幕布。
- `setActiveScreen(s)`：**每帧**调用（宿主 CG 渲染循环），快照带 ~600ms TTL，宿主停止刷新后绑定幕布的字幕自动不再渲染。
- `bindTypeToScreen`：演出配置阶段。
- `registerScreenProvider`：初始化阶段注册，provider 每帧被自动调用。

## 核心 API

| 方法 | 说明 |
|---|---|
| `declareScreen(String id)` / `declareScreen(CinemaScreen)` | 声明已知幕布 |
| `setActiveScreen(String id)` | 便捷：设置一块活跃全屏主画面 |
| `setActiveScreen(String id, x, y, w, h)` | 便捷：设置一块活跃画幅窗 |
| `setActiveScreens(List<CinemaScreen>)` | 设置当帧活跃幕布快照（按 order 升序渲染） |
| `clearActiveScreens()` | 清空快照（演出结束） |
| `bindTypeToScreen(String type, String... screens)` | 字幕类型绑定幕布白名单；传空数组解除 |
| `boundScreens(String type)` | 查询绑定（未注册返回 null） |
| `registerScreenProvider` / `unregisterScreenProvider` | 注册 / 注销第三方幕布提供者 |
| `activeScreens()` / `declaredScreens()` | 查询当帧活跃 / 已知幕布 |

## CinemaScreen 工厂

- `CinemaScreen.fullscreen(String id)` / `fullscreen(String id, int order)`
- `CinemaScreen.window(String id, int x, int y, int width, int height)` / `(…, int order)`
- `CinemaScreen.of(String id, int x, int y, int w, int h, int order, String label)`

坐标 x/y/w/h 为 GUI 坐标。字段：`getId()` / `getLabel()` / `getX/Y/Width/Height()` / `getOrder()` / `isFullscreen()`。

## ScreenProvider（函数式接口）

```java
List<CinemaScreen> snapshot();
```

每帧返回**当帧真实活跃**的幕布列表（可空、不可 null）。不活跃的机位不要返回，否则字幕会在看不见画面的地方渲染。

## 注意事项

- 字幕类型绑定白名单后，只在列出的幕布上渲染；未绑定的类型行为不变（全屏）。
- 幕布字幕会按画幅做自适应：白名单外的画面占比过小时，字幕会缩小并移入同相对位置。
- TTL 机制意味着宿主必须每帧刷新活跃快照，否则字幕会自动消失——这是防止演出结束后字幕残留的保护。

## 完整示例

见 [ScreenExample.java](ScreenExample.java)。
