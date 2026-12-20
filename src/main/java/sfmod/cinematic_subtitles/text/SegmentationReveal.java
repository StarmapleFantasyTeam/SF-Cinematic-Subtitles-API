package sfmod.cinematic_subtitles.text;

import java.util.List;
import java.util.regex.Pattern;

/**
 * v1.1.2：字幕「分段呈现」的时序门控层（纯 Java，可独立自检）。
 *
 * <p>与 {@link SegmentationSplit} 配合：{@code split} 负责把 {@code {segmentation:N}} 拆成段，
 * 本类负责在给定时刻 local 秒，决定哪些段已解锁、当前段逐字打出多少字符。</p>
 *
 * <p>效果：段0 先出现 → 等待 N 秒 → 段1 逐字追加到段0 末尾 → … → 整句完整。
 * 由于只做「文本门控 + 可见字符数」，不改变 entry 数量、不新增可见行，
 * 因此竖排歌词 / 横排旁白 / 任意 style 全部天然通用，且打字机动画可自然叠加。</p>
 */
public final class SegmentationReveal {
   /** 默认每段逐字打出的时长（秒）。 */
   public static final double DEFAULT_TYPE_SECONDS = 0.7;
   /** 表示不限制可见字符数。 */
   public static final int UNBOUNDED = Integer.MAX_VALUE;

   /** 行内颜色标记 {@code {...}} 与原版 {@code §} 码。 */
   private static final Pattern MARKER = Pattern.compile("\\{[^{}]*\\}|\u00a7.");

   private SegmentationReveal() {
   }

   public static final class Reveal {
      /** 已解锁段的拼接文本（含行内标记，供 InlineColorParser 解析）。 */
      public final String text;
      /** text 内应显示的字符数（打字机通道；UNBOUNDED = 全部）。 */
      public final int visibleChars;
      /** 原始文本是否含 segmentation 标记。 */
      public final boolean segmented;

      public Reveal(String text, int visibleChars, boolean segmented) {
         this.text = text;
         this.visibleChars = visibleChars;
         this.segmented = segmented;
      }
   }

   /**
    * 计算 local 秒时刻的可见文本。
    *
    * @param raw          原始文本（含 {segmentation:N} 标记）
    * @param localSeconds 从该句 entry 开始经过的秒数
    * @param typeSeconds  每段逐字时长（秒）；&le; 0 表示整段立即出现
    */
   public static Reveal reveal(String raw, double localSeconds, double typeSeconds) {
      if (!SegmentationSplit.hasSegmentation(raw)) {
         return new Reveal(raw, UNBOUNDED, false);
      }
      List<SegmentationSplit.Segment> segs = SegmentationSplit.split(raw);
      if (segs.isEmpty()) {
         return new Reveal("", UNBOUNDED, false);
      }
      // 各段出现时刻 = 前面所有 delay 的累加
      double[] starts = new double[segs.size()];
      double acc = 0.0;
      for (int i = 0; i < segs.size(); i++) {
         acc += segs.get(i).delay;
         starts[i] = acc;
      }
      // 最后一个已解锁的段（localSeconds 已越过其出现时刻）
      int lastUnlocked = -1;
      for (int i = 0; i < segs.size(); i++) {
         if (localSeconds + 1e-9 >= starts[i]) {
            lastUnlocked = i;
         }
      }
      if (lastUnlocked < 0) {
         return new Reveal("", 0, true);
      }
      // 拼接已解锁段文本（前段完整保留；当前段在末尾逐字追加）
      StringBuilder text = new StringBuilder();
      for (int i = 0; i <= lastUnlocked; i++) {
         text.append(segs.get(i).text);
      }
      // 可见字符数 = 前面各段完整长度 + 当前段的打字进度
      int visible = 0;
      for (int i = 0; i < lastUnlocked; i++) {
         visible += visibleLength(segs.get(i).text);
      }
      int curLen = visibleLength(segs.get(lastUnlocked).text);
      if (typeSeconds <= 0.0) {
         visible += curLen;
      } else {
         double p = (localSeconds - starts[lastUnlocked]) / typeSeconds;
         if (p >= 1.0) {
            visible += curLen;
         } else {
            visible += (int)Math.ceil(curLen * Math.max(0.0, p));
         }
      }
      return new Reveal(text.toString(), visible, true);
   }

   /** 统计可见字符数：剔除行内颜色标记与 § 码，按 Unicode 码点计。 */
   public static int visibleLength(String raw) {
      if (raw == null || raw.isEmpty()) {
         return 0;
      }
      String clean = MARKER.matcher(raw).replaceAll("");
      return clean.codePointCount(0, clean.length());
   }
}
