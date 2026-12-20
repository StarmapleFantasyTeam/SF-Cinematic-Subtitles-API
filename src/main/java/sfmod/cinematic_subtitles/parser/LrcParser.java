package sfmod.cinematic_subtitles.parser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import sfmod.cinematic_subtitles.CinematicSubtitles;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;

/**
 * LRC 字幕解析。
 *
 * <p>v0.2.6：支持在<b>每一句末尾额外添加一个 {@code [结束时间轴]}</b>，形成与 SRT / SFST
 * 一致的时间区间：</p>
 *
 * <pre>
 *   [00:01.00]曙光重现[00:04.50]        → 1.00s ~ 4.50s
 *   [00:06.22]黑云压城                    → 6.22s ~ 下一句开始（LRC 默认行为）
 *   [00:12.44][00:18.00]同一句歌词[00:21.00] → 两个开始时间点，统一 21.00s 结束
 * </pre>
 *
 * <p>判定规则：一行里如果出现 <b>两个及以上</b> 时间戳，且<b>最后一个时间戳之后没有文本</b>
 * （只有空白），则最后一个时间戳是「结束时间」，其余都是「开始时间」；文本取最后一个开始戳
 * 与结束戳之间的内容。否则全部时间戳都按开始时间处理，并沿用 LRC 默认行为
 * （持续到下一行开始，末条 +3 秒）。这样不写结束戳的旧文件逐字节兼容。</p>
 */
public final class LrcParser {
   private static final Pattern TIMESTAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");

   private LrcParser() {
   }

   public static SubtitleTable parse(String tableId, String subtitleType, InputStream is) throws IOException {
      SubtitleTable var6;
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
         StringBuilder sb = new StringBuilder();

         String line;
         while ((line = reader.readLine()) != null) {
            sb.append(line).append('\n');
         }

         var6 = parse(tableId, subtitleType, "default", sb.toString());
      }

      return var6;
   }

   public static SubtitleTable parse(String tableId, String subtitleType, String content) {
      return parse(tableId, subtitleType, "default", content);
   }

   public static SubtitleTable parse(String tableId, String subtitleType, String language, String content) {
      List<LrcParser.Raw> raws = new ArrayList<>();
      if (content != null) {
         String cleaned = content.startsWith("\ufeff") ? content.substring(1) : content;

         for (String line : cleaned.split("\\r?\\n")) {
            parseLine(line.trim(), tableId, raws);
         }
      }

      return build(tableId, subtitleType, language, raws);
   }

   private static void parseLine(String line, String tableId, List<LrcParser.Raw> out) {
      if (!line.isEmpty() && !line.startsWith("#")) {
         if (!line.startsWith("[ti:")
            && !line.startsWith("[ar:")
            && !line.startsWith("[al:")
            && !line.startsWith("[by:")
            && !line.startsWith("[offset:")
            && !line.startsWith("[length:")
            && !line.startsWith("[re:")
            && !line.startsWith("[ve:")) {
            Matcher matcher = TIMESTAMP.matcher(line);
            List<LrcParser.Stamp> stamps = new ArrayList<>();

            while (matcher.find()) {
               try {
                  int minutes = Integer.parseInt(matcher.group(1));
                  int seconds = Integer.parseInt(matcher.group(2));
                  String frac = matcher.group(3);
                  double fraction = 0.0;
                  if (frac != null && !frac.isEmpty()) {
                     fraction = (double)Integer.parseInt(frac) / Math.pow(10.0, (double)frac.length());
                  }

                  stamps.add(new LrcParser.Stamp(
                     (double)minutes * 60.0 + (double)seconds + fraction,
                     matcher.start(),
                     matcher.end()
                  ));
               } catch (NumberFormatException var11) {
                  CinematicSubtitles.LOGGER.debug("[LrcParser] Skip invalid timestamp in table '{}': {}", tableId, line);
               }
            }

            if (stamps.isEmpty()) {
               CinematicSubtitles.LOGGER.debug("[LrcParser] Skip line without timestamp in table '{}': {}", tableId, line);
            } else {
               LrcParser.Stamp last = stamps.get(stamps.size() - 1);
               // v0.2.6：末尾额外的时间戳（其后无文本）= 结束时间轴
               boolean hasEndStamp = stamps.size() >= 2 && line.substring(last.end).trim().isEmpty();
               int startCount = hasEndStamp ? stamps.size() - 1 : stamps.size();
               double explicitEnd = hasEndStamp ? last.time : -1.0;

               int textFrom = stamps.get(startCount - 1).end;
               int textTo = hasEndStamp ? last.start : line.length();
               String text = line.substring(Math.min(textFrom, textTo), textTo).trim();

               for (int i = 0; i < startCount; i++) {
                  out.add(new LrcParser.Raw(stamps.get(i).time, explicitEnd, text));
               }
            }
         }
      }
   }

   private static SubtitleTable build(String tableId, String subtitleType, String language, List<LrcParser.Raw> raws) {
      raws.sort((a, b) -> Double.compare(a.time, b.time));
      List<SubtitleEntry> entries = new ArrayList<>();

      for (int i = 0; i < raws.size(); i++) {
         LrcParser.Raw current = raws.get(i);
         if (!current.text.isEmpty()) {
            double end = current.end;

            // 没写结束时间轴：沿用 LRC 默认规则（持续到下一行开始，末条 +3 秒）
            if (end < 0.0) {
               for (int j = i + 1; j < raws.size(); j++) {
                  if (raws.get(j).time > current.time) {
                     end = raws.get(j).time;
                     break;
                  }
               }

               if (end < 0.0) {
                  end = current.time + 3.0;
               }
            }

            if (end < current.time) {
               end = current.time;
            }

            entries.add(new SubtitleEntry(current.time, end, SubtitleText.literal(current.text), null));
         }
      }

      if (entries.isEmpty()) {
         CinematicSubtitles.LOGGER.warn("[LrcParser] No valid entries found for table '{}'", tableId);
      }

      SubtitleTable.Builder builder = SubtitleTable.builder().id(tableId).type(subtitleType).language(language);

      for (SubtitleEntry entry : entries) {
         builder.add(entry.getStart(), entry.getEnd(), entry.getText(), entry.getTypeOverride());
      }

      return builder.build();
   }

   /** 一个时间戳：秒值 + 在行内的起止字符索引。 */
   private static record Stamp(double time, int start, int end) {
   }

   /** 一条原始歌词：开始时间、显式结束时间（-1 表示用 LRC 默认规则）、正文。 */
   private static record Raw(double time, double end, String text) {
   }
}
