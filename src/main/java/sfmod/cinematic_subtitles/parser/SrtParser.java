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

public final class SrtParser {
   private static final Pattern TIME_LINE = Pattern.compile("(\\d{1,3}):(\\d{2}):(\\d{2})[,.](\\d{1,3})\\s*-->\\s*(\\d{1,3}):(\\d{2}):(\\d{2})[,.](\\d{1,3})");

   private SrtParser() {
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
      List<SubtitleEntry> entries = new ArrayList<>();
      if (content != null) {
         String cleaned = content.startsWith("\ufeff") ? content.substring(1) : content;
         String[] lines = cleaned.split("\\r?\\n", -1);
         int i = 0;

         while (i < lines.length) {
            String line = lines[i].trim();
            Matcher matcher = TIME_LINE.matcher(line);
            if (!matcher.find()) {
               i++;
            } else {
               double start = toSeconds(matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
               double end = toSeconds(matcher.group(5), matcher.group(6), matcher.group(7), matcher.group(8));
               StringBuilder text = new StringBuilder();
               i++;

               while (true) {
                  if (i < lines.length && !lines[i].trim().isEmpty()) {
                     String textLine = lines[i].trim();
                     if (!TIME_LINE.matcher(textLine).find()) {
                        if (text.length() > 0) {
                           text.append('\n');
                        }

                        text.append(textLine.replace("\\N", "\n"));
                        i++;
                        continue;
                     }
                  }

                  if (text.length() == 0) {
                     CinematicSubtitles.LOGGER.debug("[SrtParser] Empty subtitle line skipped in table '{}'", tableId);
                  } else {
                     if (end < start) {
                        end = start;
                     }

                     entries.add(new SubtitleEntry(start, end, SubtitleText.literal(text.toString()), null));
                  }
                  break;
               }
            }
         }
      }

      if (entries.isEmpty()) {
         CinematicSubtitles.LOGGER.warn("[SrtParser] No valid entries found for table '{}'", tableId);
      }

      entries.sort((a, b) -> Double.compare(a.getStart(), b.getStart()));
      SubtitleTable.Builder builder = SubtitleTable.builder().id(tableId).type(subtitleType).language(language);

      for (SubtitleEntry entry : entries) {
         builder.add(entry.getStart(), entry.getEnd(), entry.getText(), entry.getTypeOverride());
      }

      return builder.build();
   }

   private static double toSeconds(String h, String m, String s, String ms) {
      int hours = Integer.parseInt(h);
      int minutes = Integer.parseInt(m);
      int seconds = Integer.parseInt(s);
      double fraction = ms.isEmpty() ? 0.0 : (double)Integer.parseInt(ms) / Math.pow(10.0, (double)ms.length());
      return (double)hours * 3600.0 + (double)minutes * 60.0 + (double)seconds + fraction;
   }
}
