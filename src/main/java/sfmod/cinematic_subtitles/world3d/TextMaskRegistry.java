package sfmod.cinematic_subtitles.world3d;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * v1.1.0：{@code text_mask} 标记注册表 —— 遮挡擦除的"白名单"。
 *
 * <p>只有被本注册表标记的场景元素（世界内任意 Entity 实体，或宿主代码生成的任意元素）
 * 经过字幕投影时，才会对该字幕产生遮挡擦除；未标记元素一律不参与遮挡，字幕照常显示。</p>
 *
 * <p>纯客户端数据结构：标记以字符串 id 表示（实体 uuid / 名字、元素 id 均可），
 * 支持任意线程读写（渲染线程读、游戏逻辑线程写）。无服务端依赖——即使在无服务端的
 * 假 clientLevel 里，宿主也能用 {@link #mark(String)} 标记自己的元素。</p>
 */
public final class TextMaskRegistry {
   private static final Set<String> MARKED = ConcurrentHashMap.newKeySet();

   private TextMaskRegistry() {
   }

   /** 给一个元素打上 text_mask 标记。id 可为实体 uuid / 名字 / 代码元素 id。 */
   public static void mark(String id) {
      if (id != null && !id.isBlank()) {
         MARKED.add(id.trim());
      }
   }

   /** 移除一个元素的 text_mask 标记。 */
   public static void unmark(String id) {
      if (id != null) {
         MARKED.remove(id.trim());
      }
   }

   /** 该元素是否持有 text_mask 标记。 */
   public static boolean isMarked(String id) {
      return id != null && MARKED.contains(id.trim());
   }

   /** 清空全部标记（自检 / 场景切换）。 */
   public static void clear() {
      MARKED.clear();
   }

   /** 当前标记快照。 */
   public static Set<String> snapshot() {
      return Collections.unmodifiableSet(new LinkedHashSet<>(MARKED));
   }

   public static int size() {
      return MARKED.size();
   }
}
