package sfmod.cinematic_subtitles.text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 一行带分段颜色、可选原版字体样式、可选行内图片锚点的文本。
 *
 * <p>每个 {@link Run} 保存一段连续文字、它的 ARGB 色值，以及 v0.2.3 新增的原版字体样式标志
 * （粗体 / 斜体 / 下划线 / 删除线 / 混淆字）。所有标记语法（{@code {#RRGGBB}}、
 * {@code {标签}}、{@code {mc:...}}、裸 {@code §...}、{@code {-end}}、{@code {img:...}}）都在
 * {@link InlineColorParser} 中解析完毕，标记本身被<b>整体消费</b>，这里只剩纯净模型。</p>
 *
 * <p>v0.2.4：新增 {@link ImageAnchor} 列表。{@code {img:...}} 是<b>零宽标记</b>——不产生
 * 可见字符、不进入 {@link #plain()}、不占用打字机字符预算，但会绑定一个「纯文本 code point
 * 索引」，渲染层按这个索引把图片插进文字流中并顶开后续内容。</p>
 *
 * <p>所有变换（{@link #splitLines()}、{@link #limit(int)}、{@link #slice(int, int)}、
 * {@link #withCharTint(java.util.function.IntUnaryOperator)}）都会携带并重映射锚点，
 * 因此 {@code \n} 换行、打字机截断、炫光着色都不会让图片丢失或错位。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public final class RichText {
   // 原版字体样式位，与 LegacyFormat 中的常量一致
   public static final int OBFUSCATED = 1;
   public static final int BOLD = 2;
   public static final int STRIKETHROUGH = 4;
   public static final int UNDERLINE = 8;
   public static final int ITALIC = 16;

   /** 一段同色、同样式的文字。 */
   public static final class Run {
      public final String text;
      public final int argb;
      /** 原版字体样式位掩码，0 表示无额外样式。 */
      public final int flags;

      public Run(String text, int argb) {
         this(text, argb, 0);
      }

      public Run(String text, int argb, int flags) {
         this.text = text == null ? "" : text;
         this.argb = argb;
         this.flags = flags;
      }

      public boolean hasStyle() {
         return this.flags != 0;
      }
   }

   private final List<Run> runs;
   private final List<ImageAnchor> images;
   private final String plain;
   private final int charCount;

   private RichText(List<Run> source, List<ImageAnchor> anchors) {
      List<Run> cleaned = new ArrayList<>();
      StringBuilder sb = new StringBuilder();
      int count = 0;
      if (source != null) {
         for (Run r : source) {
            if (r == null || r.text.isEmpty()) {
               continue;
            }
            cleaned.add(r);
            sb.append(r.text);
            count += r.text.codePointCount(0, r.text.length());
         }
      }
      this.runs = Collections.unmodifiableList(cleaned);
      this.plain = sb.toString();
      this.charCount = count;
      List<ImageAnchor> valid = new ArrayList<>();
      if (anchors != null) {
         for (ImageAnchor a : anchors) {
            if (a != null && a.isValid() && a.charIndex <= count) {
               valid.add(a);
            }
         }
      }
      // 同一位置可插入多张图，保持解析时的先后顺序
      this.images = Collections.unmodifiableList(valid);
   }

   public static RichText of(List<Run> runs) {
      return new RichText(runs, List.of());
   }

   public static RichText of(List<Run> runs, List<ImageAnchor> anchors) {
      return new RichText(runs, anchors);
   }

   public static RichText single(String text, int argb) {
      return single(text, argb, 0);
   }

   public static RichText single(String text, int argb, int flags) {
      return new RichText(List.of(new Run(text, argb, flags)), List.of());
   }

   /** 兼容旧代码的单色文本构造。 */
   public static RichText plain(String text, int argb) {
      return single(text, argb);
   }

   public static RichText empty() {
      return new RichText(List.of(), List.of());
   }

   /** 不可变的分段列表，顺序即绘制顺序。 */
   public List<Run> runs() {
      return this.runs;
   }

   /** v0.2.4：该行的图片锚点（按 charIndex 升序，同位置保持解析顺序）。 */
   public List<ImageAnchor> images() {
      return this.images;
   }

   public boolean hasImages() {
      return !this.images.isEmpty();
   }

   /** 去掉所有标记后的纯文本，用于动画进度、宽度测量、导出等。 */
   public String plain() {
      return this.plain;
   }

   public boolean isEmpty() {
      return this.plain.isEmpty() && this.images.isEmpty();
   }

   /** 以 Unicode code point 计数的字符数（中文算 1，emoji 也算 1）。 */
   public int charCount() {
      return this.charCount;
   }

   /** 取第 index 个 code point 的颜色，越界时返回最后一段的颜色。 */
   public int colorAt(int index) {
      int seen = 0;
      for (Run r : this.runs) {
         int c = r.text.codePointCount(0, r.text.length());
         if (index < seen + c) {
            return r.argb;
         }
         seen += c;
      }
      return this.runs.isEmpty() ? 0xFFFFFFFF : this.runs.get(this.runs.size() - 1).argb;
   }

   /** 取第 index 个 code point 的字体样式位，越界时返回最后一段的样式。 */
   public int flagsAt(int index) {
      int seen = 0;
      for (Run r : this.runs) {
         int c = r.text.codePointCount(0, r.text.length());
         if (index < seen + c) {
            return r.flags;
         }
         seen += c;
      }
      return this.runs.isEmpty() ? 0 : this.runs.get(this.runs.size() - 1).flags;
   }

   /**
    * 按 \n 拆成多行，行为与 {@code String.split("\n", -1)} 一致（保留空行、保留尾随空行）。
    * 拆分后每段仍带着原本的颜色与字体样式，图片锚点按所在的字符区间分配到对应行。
    *
    * <p>区间规则：第 k 行接收 {@code charIndex ∈ [start_k, end_k]}（含端点），其中 end_k 是
    * 该行末尾换行符的位置。因此写在 {@code 文字{img}\n} 里的图片归到上一行行尾，写在
    * {@code \n{img}文字} 里的图片归到下一行行首。</p>
    */
   public List<RichText> splitLines() {
      List<Integer> breaks = new ArrayList<>();
      int idx = 0;
      for (int off = 0; off < this.plain.length(); ) {
         int cp = this.plain.codePointAt(off);
         if (cp == '\n') {
            breaks.add(idx);
         }
         off += Character.charCount(cp);
         idx++;
      }

      int segments = breaks.size() + 1;
      List<RichText> out = new ArrayList<>(segments);
      for (int k = 0; k < segments; k++) {
         int start = k == 0 ? 0 : breaks.get(k - 1) + 1;
         int end = k < breaks.size() ? breaks.get(k) : this.charCount;
         List<Run> segRuns = sliceRuns(start, end);
         List<ImageAnchor> segAnchors = new ArrayList<>();
         for (ImageAnchor a : this.images) {
            if (a.charIndex >= start && a.charIndex <= end) {
               segAnchors.add(a.rebase(start));
            }
         }
         out.add(new RichText(segRuns, segAnchors));
      }
      return out;
   }

   /**
    * 按可见字符数截断（打字机动画用），保留颜色分段与字体样式。
    * 传入 {@link Integer#MAX_VALUE} 表示不截断。格式码已在解析阶段被移除，
    * 因此这里永远只会截断「真实可见字符」，不会把格式标记拆开。
    *
    * <p>v0.2.4：图片跟随它所在的字符出现——只保留 {@code charIndex <= visibleChars}
    * 的锚点，超出的图片与尚未打出的文字一起被裁掉，不会被拆到下一帧。</p>
    */
   public RichText limit(int visibleChars) {
      if (visibleChars == Integer.MAX_VALUE || visibleChars >= this.charCount) {
         return this;
      }
      if (visibleChars <= 0) {
         // 纯图片行（或图片恰在句首）在打字进度为 0 时仍应显示：保留 index 0 的锚点
         List<ImageAnchor> atStart = new ArrayList<>();
         for (ImageAnchor a : this.images) {
            if (a.charIndex == 0) {
               atStart.add(a);
            }
         }
         return new RichText(List.of(), atStart);
      }
      List<Run> out = sliceRuns(0, visibleChars);
      List<ImageAnchor> kept = new ArrayList<>();
      for (ImageAnchor a : this.images) {
         if (a.charIndex <= visibleChars) {
            kept.add(a);
         }
      }
      return new RichText(out, kept);
   }

   /**
    * 切出 {@code [from, to)} 之间的可见字符（code point 计），保留颜色与字体样式。
    * 图片锚点只保留 {@code charIndex ∈ [from, to)} 的，并重映射到新文本坐标系；
    * 位于 {@code to} 边界的锚点属于下一段（图片本身），不在此文字段内。
    */
   public RichText slice(int from, int to) {
      int a = Math.max(0, Math.min(this.charCount, from));
      int b = Math.max(a, Math.min(this.charCount, to));
      List<ImageAnchor> kept = new ArrayList<>();
      for (ImageAnchor anchor : this.images) {
         if (anchor.charIndex >= a && anchor.charIndex < b) {
            kept.add(anchor.rebase(a));
         }
      }
      return new RichText(sliceRuns(a, b), kept);
   }

   /** 按 code point 区间切分 runs，不含任何锚点处理。 */
   private List<Run> sliceRuns(int from, int to) {
      if (from >= to) {
         return List.of();
      }
      List<Run> out = new ArrayList<>();
      int seen = 0;
      for (Run r : this.runs) {
         int c = r.text.codePointCount(0, r.text.length());
         int segStart = seen;
         int segEnd = seen + c;
         if (segEnd <= from || segStart >= to) {
            seen = segEnd;
            continue;
         }
         int localFrom = Math.max(0, from - segStart);
         int localTo = Math.min(c, to - segStart);
         if (localTo > localFrom) {
            int charFrom = r.text.offsetByCodePoints(0, localFrom);
            int charTo = r.text.offsetByCodePoints(0, localTo);
            out.add(new Run(r.text.substring(charFrom, charTo), r.argb, r.flags));
         }
         seen = segEnd;
      }
      return out;
   }

   /**
    * 按「全局可见字符索引」重新着色（常驻「炫光」动画用）：
    * {@code tint.apply(index)} 返回非 0 的颜色时该字符改用这个颜色，返回 0 保持原色。
    * 字体样式位与图片锚点始终保留。相邻同色同样式的字符会合并成一段，避免绘制调用爆炸。
    */
   public RichText withCharTint(java.util.function.IntUnaryOperator tint) {
      if (tint == null || this.runs.isEmpty()) {
         return this;
      }
      List<Run> out = new ArrayList<>();
      int globalIndex = 0;
      int pendingColor = 0;
      int pendingFlags = 0;
      StringBuilder pending = new StringBuilder();

      for (Run r : this.runs) {
         int offset = 0;
         while (offset < r.text.length()) {
            int cp = r.text.codePointAt(offset);
            String ch = new String(Character.toChars(cp));
            int override = tint.applyAsInt(globalIndex);
            int color = override == 0 ? r.argb : override;
            int flags = r.flags;
            if (pending.length() > 0 && (pendingColor != color || pendingFlags != flags)) {
               out.add(new Run(pending.toString(), pendingColor, pendingFlags));
               pending.setLength(0);
            }
            if (pending.length() == 0) {
               pendingColor = color;
               pendingFlags = flags;
            }
            pending.append(ch);
            offset += Character.charCount(cp);
            globalIndex++;
         }
      }
      if (pending.length() > 0) {
         out.add(new Run(pending.toString(), pendingColor, pendingFlags));
      }
      return new RichText(out, this.images);
   }

   @Override
   public String toString() {
      return this.plain;
   }
}
