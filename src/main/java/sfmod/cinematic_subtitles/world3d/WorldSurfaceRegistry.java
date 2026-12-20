package sfmod.cinematic_subtitles.world3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v1.1.0：世界空间字幕 / 贴花的注册表中枢。
 *
 * <p>开发者通过本类（或 {@code SubtitleAPI} 的门面）单独添加一条 {@link WorldSurface}：
 * 图片贴花、GIF 贴花、文本贴花、关键帧字幕等。每条Surface 自带绑定元素、画幅、裁剪缩放、
 * 擦除配置与字体样式参数，彼此独立，与普通 2D 字幕实例互不干扰。</p>
 *
 * <p>标签提取：字幕可携带标签，宿主代码按标签批量提取并替换为指定字幕文件
 * （见 {@link #byTag(String)} / {@link #replaceByTag(String, WorldSurface)}）。</p>
 *
 * <p>纯 Java、线程安全（渲染线程读、宿主任意线程写）。</p>
 */
public final class WorldSurfaceRegistry {
   private static final Map<String, WorldSurface> SURFACES = new LinkedHashMap<>();

   private WorldSurfaceRegistry() {
   }

   /** 添加一条世界字幕/贴花；同 id 覆盖。 */
   public static synchronized void add(WorldSurface surface) {
      if (surface != null) {
         SURFACES.put(surface.getId(), surface);
      }
   }

   /** 移除一条；返回被移除的对象（不存在返回 null）。 */
   public static synchronized WorldSurface remove(String id) {
      return id == null ? null : SURFACES.remove(id);
   }

   /** 查询一条。 */
   public static synchronized WorldSurface get(String id) {
      return id == null ? null : SURFACES.get(id);
   }

   /** 全部 Surface 快照（按添加顺序）。 */
   public static synchronized List<WorldSurface> all() {
      return List.copyOf(SURFACES.values());
   }

   /** 在指定时间点可见的 Surface。 */
   public static synchronized List<WorldSurface> visibleAt(double time) {
      List<WorldSurface> out = new ArrayList<>();
      for (WorldSurface s : SURFACES.values()) {
         if (s.isVisibleAt(time)) {
            out.add(s);
         }
      }
      return out;
   }

   /** 按绑定元素 id 提取（实体 uuid / 元素 id）。 */
   public static synchronized List<WorldSurface> byBinding(String elementId) {
      List<WorldSurface> out = new ArrayList<>();
      if (elementId == null) {
         return out;
      }
      for (WorldSurface s : SURFACES.values()) {
         if (elementId.equals(s.getBindId())) {
            out.add(s);
         }
      }
      return out;
   }

   /** 按标签批量提取持有该标签的 Surface。 */
   public static synchronized List<WorldSurface> byTag(String tag) {
      List<WorldSurface> out = new ArrayList<>();
      if (tag == null) {
         return out;
      }
      for (WorldSurface s : SURFACES.values()) {
         if (s.hasTag(tag)) {
            out.add(s);
         }
      }
      return out;
   }

   /**
    * 按标签批量替换：把所有持有 {@code tag} 的 Surface 移除，统一替换为一条新的 Surface
    * （"根据模组代码替换这些字幕为指定的单条字幕文件"）。返回被替换掉的数量。
    */
   public static synchronized int replaceByTag(String tag, WorldSurface replacement) {
      List<String> toRemove = new ArrayList<>();
      for (Map.Entry<String, WorldSurface> e : SURFACES.entrySet()) {
         if (e.getValue().hasTag(tag)) {
            toRemove.add(e.getKey());
         }
      }
      for (String id : toRemove) {
         SURFACES.remove(id);
      }
      if (replacement != null) {
         SURFACES.put(replacement.getId(), replacement);
      }
      return toRemove.size();
   }

   /** 清空全部（场景切换 / 自检）。 */
   public static synchronized void clear() {
      SURFACES.clear();
   }

   public static synchronized int size() {
      return SURFACES.size();
   }

   /** 只读视图（不可修改）。 */
   public static synchronized Map<String, WorldSurface> snapshotMap() {
      return Collections.unmodifiableMap(new LinkedHashMap<>(SURFACES));
   }
}
