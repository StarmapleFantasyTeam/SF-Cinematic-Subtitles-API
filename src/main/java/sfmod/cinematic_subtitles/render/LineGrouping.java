package sfmod.cinematic_subtitles.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 把一批待绘制的字幕行按「布局签名」分成连续的组（纯 Java，不依赖 Minecraft / Forge）。
 *
 * <p>v0.2.4 新增，服务于 {@code .sfst} 的「一个文件混用多套样式、整合成一个 CG」：
 * 每一句可以带自己的 {@code typeOverride} 样式，因此不同句子的锚点 / 横竖排 / 行距 /
 * 偏移可能都不一样。渲染时<b>同一组</b>仍按原来的方式统一堆叠（多句同时显示时上下错开，
 * 行为与旧版完全一致）；<b>不同组</b>则各自按自己的布局独立定位，于是可以在同一段 CG 里
 * 让标题居中、对白靠下、旁白竖排，互不干扰。</p>
 *
 * <p>分组只看「连续且签名相同」的行：如果整段字幕所有句子用的是同一套布局（最常见的情况），
 * 结果就是单独一组，渲染结果和 v0.2.3 之前逐字节一致，不会引入任何回归。</p>
 */
public final class LineGrouping {
   private LineGrouping() {
   }

   /** 布局签名：凡影响定位与堆叠的属性都参与比较。 */
   public static final class Key {
      public final boolean vertical;
      public final String anchor;
      public final int offsetX;
      public final int offsetY;
      public final int lineSpacing;
      public final int charSpacing;
      /** v1.0.2：幕布绑定签名（null = 未绑定/全屏；逗号串 = 白名单）。不同幕布不能混在一组渲染。 */
      public final String screens;

      public Key(boolean vertical, String anchor, int offsetX, int offsetY, int lineSpacing, int charSpacing) {
         this(vertical, anchor, offsetX, offsetY, lineSpacing, charSpacing, null);
      }

      public Key(boolean vertical, String anchor, int offsetX, int offsetY, int lineSpacing, int charSpacing, String screens) {
         this.vertical = vertical;
         this.anchor = anchor == null ? "" : anchor;
         this.offsetX = offsetX;
         this.offsetY = offsetY;
         this.lineSpacing = lineSpacing;
         this.charSpacing = charSpacing;
         this.screens = screens;
      }

      @Override
      public boolean equals(Object o) {
         if (this == o) {
            return true;
         }
         if (!(o instanceof Key)) {
            return false;
         }
         Key k = (Key)o;
         return this.vertical == k.vertical
            && this.offsetX == k.offsetX
            && this.offsetY == k.offsetY
            && this.lineSpacing == k.lineSpacing
            && this.charSpacing == k.charSpacing
            && this.anchor.equals(k.anchor)
            && java.util.Objects.equals(this.screens, k.screens);
      }

      @Override
      public int hashCode() {
         return Objects.hash(this.vertical, this.anchor, this.offsetX, this.offsetY, this.lineSpacing, this.charSpacing, this.screens);
      }

      @Override
      public String toString() {
         return (this.vertical ? "V" : "H") + "/" + this.anchor + "/" + this.offsetX + "," + this.offsetY
            + "/" + this.lineSpacing + "/" + this.charSpacing
            + (this.screens == null ? "" : "@" + this.screens);
      }
   }

   /**
    * 把连续、签名相同的行合成一组。
    *
    * @return 每组的 {@code [start, end)} 行索引区间（左闭右开），顺序与输入一致
    */
   public static List<int[]> group(List<Key> keys) {
      List<int[]> groups = new ArrayList<>();
      if (keys == null || keys.isEmpty()) {
         return groups;
      }
      int start = 0;
      Key current = keys.get(0);
      for (int i = 1; i < keys.size(); i++) {
         Key next = keys.get(i);
         if (!same(current, next)) {
            groups.add(new int[]{start, i});
            start = i;
            current = next;
         }
      }
      groups.add(new int[]{start, keys.size()});
      return groups;
   }

   private static boolean same(Key a, Key b) {
      if (a == null || b == null) {
         return a == b;
      }
      return a.equals(b);
   }
}
