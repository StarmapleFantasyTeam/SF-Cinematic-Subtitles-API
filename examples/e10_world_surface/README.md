# 模块 10 · 世界空间字幕 / 贴花（纯客户端）

把文字 / 图片 / GIF 贴到**世界空间**——方块面、实体、世界坐标或场景元素上。用于路牌、NPC 名牌、场景告示、剧情贴花等。**纯客户端实现，无需服务端同步，假 `clientLevel` 亦可用。**

## 何时调用

任意客户端时机增删（`addWorldSurface` / `removeWorldSurface`），渲染层每帧自动按时间轴显示。

## 核心 API

| 方法 | 说明 |
|---|---|
| `addWorldSurface(WorldSurface)` | 添加一条世界字幕 / 贴花 |
| `removeWorldSurface(String id)` | 移除（返回被移除对象） |
| `worldSurface(String id)` / `worldSurfaces()` | 查询单条 / 全部 |
| `worldSurfacesByTag(String tag)` | 按标签筛选 |
| `replaceWorldSurfacesByTag(String tag, WorldSurface)` | 按标签批量替换（返回替换数） |
| `clearWorldSurfaces()` | 清空全部 + 重置擦除状态 |

## WorldSurface.builder() 全部方法

**内容**：`.id(String)`、`.time(double start, double end)`、`.kind(Kind)`、`.text(String)` / `.image(String)` / `.gif(String)`、`.style(String)`、`.font(FontConfig)`

**绑定**：`.bindWorld(x,y,z)`、`.bindBlock(x,y,z,face)`、`.bindEntity(String uuid)`、`.bindElement(String id)`、`.relative(boolean)`

**外观**：`.placement(Placement)`、`.rotation(float yaw, float pitch)`、`.frame(Frame)`、`.erasure(Erasure)`、`.tags(String...)`

**3D 特效**：`.thickness(double)`、`.extrudeColor(int)`、`.fx(String)`、`.motion(WorldMotionTrack)`、`.spin(String axis, double deg)`、`.spinEase(String)`

## 枚举

| 枚举 | 常量 | 含义 |
|---|---|---|
| `Kind` | `TEXT` / `IMAGE` / `GIF` | 内容类型 |
| `BindType` | `WORLD` / `ENTITY` / `BLOCK` / `ELEMENT` | 绑定目标 |
| `Placement` | `BILLBOARD` / `FACE` / `WORLD_ALIGNED` | 朝向（面向玩家 / 贴面 / 世界对齐） |
| `CropMode` | `CROP` / `FIT` / `FILL` | 画幅裁剪模式 |

## 画幅 Frame

- `WorldSurface.fullFrame(CropMode)` —— 自动填充整个绑定区域
- `WorldSurface.percentFrame(int w, int h, CropMode, double scalePercent)` —— 指定画幅 + 百分比缩放
- 构造：`new WorldSurface.Frame(int width, int height, CropMode crop, boolean autoFill, double scalePercent)`

## 擦除 Erasure

`new WorldSurface.Erasure(boolean enabled, boolean removeWhenFullyMasked, int enterMs, int exitMs)`

- `enabled`：是否启用遮挡擦除（只有被打 `text_mask` 标记的元素才遮挡，见模块 11）
- `removeWhenFullyMasked`：完全擦除后立即停止渲染并移除
- `enterMs` / `exitMs`：擦除入场 / 出场动画毫秒

## 注意事项

- 世界字形使用默认字体图集（纹理一致性），但 `style` / `font` 的样式参数仍生效。
- 时间 `time(start,end)` 单位秒；`isVisibleAt(t)` 可手动判断可见性。
- 图片 / GIF 的 `path` 走资源定位；换图后可 `SubtitleAPI.clearImageCache()`。

## 完整示例

见 [WorldSurfaceExample.java](WorldSurfaceExample.java)。
