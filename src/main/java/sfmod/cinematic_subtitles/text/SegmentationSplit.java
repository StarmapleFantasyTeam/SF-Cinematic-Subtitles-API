package sfmod.cinematic_subtitles.text;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * v1.1.2：字幕「分段呈现」——把台词里的 {@code {segmentation:间隔秒}} 转义为分段符。
 *
 * <p>效果（左侧竖排歌词 / 横排台词同款）：一条台词被拆成多个「段」，每段保持同一 style，
 * 按间隔时间先后出现，前段保留、后段叠加显示，最终合起来呈现完整台词。</p>
 *
 * <pre>
 *   我的世界{segmentation:2.5}探索光明的世界
 *   -&gt; 段1「我的世界」(delay 0) + 段2「探索光明的世界」(delay 2.5)
 * </pre>
 *
 * <p>标签中的间隔秒数是「从上一段出现到本段出现」的间隔；段的 delay 相对上一段，
 * 调用方累加得到绝对出现时间。纯 Java 实现，不依赖 Minecraft / Forge，可独立自检。</p>
 */
public final class SegmentationSplit {
   /** 分段标签：{segmentation:2.5}，间隔秒数为非负小数，容忍冒号两侧空格。 */
   private static final Pattern TAG = Pattern.compile("\\{segmentation\\s*:\\s*(-?\\d+(?:\\.\\d+)?)\\s*\\}");

   private SegmentationSplit() {
   }

   /** 一个分段：文本内容 + 相对于上一段的出现延迟（秒）。 */
   public static final class Segment {
      public final String text;
      public final double delay;

      public Segment(String text, double delay) {
         this.text = text;
         this.delay = delay;
      }

      @Override
      public String toString() {
         return "Segment{" + this.text + ", +" + this.delay + "s}";
      }
   }

   /** 是否含分段标签。 */
   public static boolean hasSegmentation(String raw) {
      return raw != null && TAG.matcher(raw).find();
   }

   /** 去掉所有分段标签，返回连续文本（用于导出 / 纯文本显示）。 */
   public static String strip(String raw) {
      return raw == null ? "" : TAG.matcher(raw).replaceAll("");
   }

   /** 分段标签数量。 */
   public static int count(String raw) {
      if (raw == null) {
         return 0;
      }
      int n = 0;
      Matcher m = TAG.matcher(raw);
      while (m.find()) {
         n++;
      }
      return n;
   }

   /**
    * 拆分文本为多个段。永返回至少 1 段（整段文本，delay=0）。
    * 段的 delay 是「相对上一段」的间隔；调用方累加得到绝对出现时间。
    * trim 后为空的段会被跳过（保留至少一段），便于 {@code A{segmentation:2}{segmentation:2}B} 这类纯等待写法。
    */
   public static List<Segment> split(String raw) {
      List<Segment> out = new ArrayList<>();
      if (raw == null || raw.isEmpty()) {
         out.add(new Segment("", 0.0));
         return out;
      }
      Matcher m = TAG.matcher(raw);
      int cursor = 0;
      double nextDelay = 0.0;
      while (m.find()) {
         String text = raw.substring(cursor, m.start());
         if (!text.trim().isEmpty()) {
            out.add(new Segment(text, nextDelay));
         }
         nextDelay = parseDelay(m.group(1));
         cursor = m.end();
      }
      String tail = raw.substring(cursor);
      if (!tail.trim().isEmpty() || out.isEmpty()) {
         out.add(new Segment(tail, nextDelay));
      }
      return out;
   }

   private static double parseDelay(String number) {
      try {
         double v = Double.parseDouble(number);
         return v < 0.0 ? 0.0 : v;
      } catch (NumberFormatException e) {
         return 0.0;
      }
   }
}
