package sfmod.cinematic_subtitles.subtitle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Function;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.LangTagExpander;
import sfmod.cinematic_subtitles.text.TextEscapes;

public class SubtitleTable {
   public static final double DEFAULT_STAY_SECONDS = 3.0;
   private final String tableId;
   private final String defaultType;
   private final Map<String, List<SubtitleEntry>> tracks;
   private final CreditsConfig credits;
   private final String source;

   public SubtitleTable(String tableId, String defaultType, Map<String, List<SubtitleEntry>> tracks) {
      this(tableId, defaultType, tracks, null, "inline");
   }

   public SubtitleTable(String tableId, String defaultType, Map<String, List<SubtitleEntry>> tracks, CreditsConfig credits, String source) {
      this.tableId = tableId;
      this.defaultType = defaultType;
      this.tracks = Collections.unmodifiableMap(new LinkedHashMap<>(tracks));
      this.credits = credits;
      this.source = source;
   }

   public String getTableId() {
      return this.tableId;
   }

   public String getDefaultType() {
      return this.defaultType;
   }

   public String getSource() {
      return this.source;
   }

   public CreditsConfig getCredits() {
      return this.credits;
   }

   public boolean isCreditsTable() {
      return this.credits != null;
   }

   public Map<String, List<SubtitleEntry>> getTracks() {
      return this.tracks;
   }

   public List<SubtitleEntry> entriesFor(String language) {
      if (this.tracks.isEmpty()) {
         return List.of();
      } else {
         String lang = normalize(language);
         List<SubtitleEntry> direct = this.tracks.get(lang);
         if (direct != null) {
            return direct;
         } else {
            List<SubtitleEntry> fallback = this.tracks.get("default");
            if (fallback != null) {
               return fallback;
            } else {
               String base = lang.contains("_") ? lang.substring(0, lang.indexOf(95)) : lang;

               for (Entry<String, List<SubtitleEntry>> e : this.tracks.entrySet()) {
                  String key = normalize(e.getKey());
                  if (key.equals(base) || key.startsWith(base + "_")) {
                     return e.getValue();
                  }
               }

               return this.tracks.values().iterator().next();
            }
         }
      }
   }

   public List<SubtitleEntry> primaryEntries() {
      if (this.tracks.isEmpty()) {
         return List.of();
      } else {
         List<SubtitleEntry> def = this.tracks.get("default");
         return def != null ? def : this.tracks.values().iterator().next();
      }
   }

   public boolean hasLanguage(String language) {
      return this.tracks.containsKey(normalize(language));
   }

   public double getDuration() {
      double max = 0.0;

      for (List<SubtitleEntry> list : this.tracks.values()) {
         for (SubtitleEntry e : list) {
            if (e.getEnd() > max) {
               max = e.getEnd();
            }
         }
      }

      return max;
   }

   public int getLineCount() {
      int count = 0;

      for (List<SubtitleEntry> list : this.tracks.values()) {
         count += list.size();
      }

      return count;
   }

   public SubtitleTable withPerLineDuration(int millis) {
      if (millis <= 0) {
         return this;
      } else {
         double duration = (double)millis / 1000.0;
         Map<String, List<SubtitleEntry>> remapped = new LinkedHashMap<>();

         for (Entry<String, List<SubtitleEntry>> track : this.tracks.entrySet()) {
            List<SubtitleEntry> list = track.getValue();
            List<SubtitleEntry> out = new ArrayList<>(list.size());

            for (int i = 0; i < list.size(); i++) {
               SubtitleEntry entry = list.get(i);
               double end = entry.getStart() + duration;
               if (i + 1 < list.size()) {
                  end = Math.min(end, list.get(i + 1).getStart());
               }

               out.add(entry.withRange(entry.getStart(), Math.max(entry.getStart(), end)));
            }

            remapped.put(track.getKey(), List.copyOf(out));
         }

         return new SubtitleTable(this.tableId, this.defaultType, remapped, this.credits, this.source);
      }
   }

   public static SubtitleTable createSimple(String text, double durationSeconds, String type) {
      SubtitleEntry entry = new SubtitleEntry(0.0, durationSeconds, text);
      Map<String, List<SubtitleEntry>> tracks = new LinkedHashMap<>();
      tracks.put("default", List.of(entry));
      return new SubtitleTable("inline_" + type, type, tracks, null, "inline");
   }

   public static SubtitleTable fromLocalization(String type, String... translationKeys) {
      return fromLocalization(type, 3.0, translationKeys);
   }

   public static SubtitleTable fromLocalization(String type, double perLineSeconds, String... translationKeys) {
      SubtitleTable.Builder builder = builder().type(type).id("localization_" + type);
      double t = 0.0;

      for (String key : translationKeys) {
         builder.add(t, t + perLineSeconds, SubtitleText.translatable(key));
         t += perLineSeconds;
      }

      return builder.build();
   }

   public static SubtitleTable of(String tableId, String type, List<SubtitleEntry> entries) {
      SubtitleTable.Builder builder = builder().id(tableId).type(type);

      for (SubtitleEntry entry : entries) {
         builder.add(entry.getStart(), entry.getEnd(), entry.getText(), entry.getTypeOverride(), entry.getAnimationOverride());
      }

      return builder.build();
   }

   public static SubtitleTable.Builder builder() {
      return new SubtitleTable.Builder();
   }

   public Path exportSrt() {
      return this.exportSrt(this.tableId + ".srt");
   }

   public Path exportSrt(String path) {
      Path raw = Path.of(path);
      Path target;
      if (raw.isAbsolute()) {
         target = raw;
      } else {
         target = StyleConfigLoader.exportsDir().resolve(path);
      }

      try {
         if (target.getParent() != null) {
            Files.createDirectories(target.getParent());
         }

         Files.writeString(target, this.toSrt(), StandardCharsets.UTF_8);
         return target;
      } catch (IOException var5) {
         throw new IllegalStateException("Failed to export srt to " + target, var5);
      }
   }

   public String toSrt() {
      List<SubtitleEntry> list = this.primaryEntries();
      StringBuilder sb = new StringBuilder();
      int index = 1;

      for (SubtitleEntry entry : list) {
         sb.append(index++).append('\n');
         sb.append(formatSrtTime(entry.getStart())).append(" --> ").append(formatSrtTime(entry.getEnd())).append('\n');
         // v0.2.6：先展开 {lang:键名}（整句 translatable 也一并翻译），
         // 再解码字面 \n、去掉行内颜色标记，最后把真实换行写成 SRT 标准的 \N
         String raw = entry.getText().raw();
         if (entry.getText().isTranslatable()) {
            Function<String, String> translator = LangTagExpander.defaultTranslator();
            if (translator != null) {
               String translated = translator.apply(raw);
               if (translated != null) {
                  raw = translated;
               }
            }
         }
         String line = TextEscapes.decodeNewlines(
            InlineColorParser.stripMarkers(LangTagExpander.expand(raw))
         );
         sb.append(TextEscapes.encodeNewlines(line, "\\N")).append("\n\n");
      }

      return sb.toString();
   }

   public static String formatSrtTime(double seconds) {
      long totalMillis = Math.max(0L, Math.round(seconds * 1000.0));
      long hours = totalMillis / 3600000L;
      long minutes = totalMillis % 3600000L / 60000L;
      long secs = totalMillis % 60000L / 1000L;
      long millis = totalMillis % 1000L;
      return String.format(Locale.ROOT, "%02d:%02d:%02d,%03d", hours, minutes, secs, millis);
   }

   public static String normalize(String language) {
      return language != null && !language.isEmpty() ? language.trim().toLowerCase(Locale.ROOT).replace('-', '_') : "default";
   }

   public static class Builder {
      private final Map<String, List<SubtitleEntry>> tracks = new LinkedHashMap<>();
      private String tableId = "inline";
      private String subtitleType = "normal";
      private String currentTrack = "default";
      private CreditsConfig credits;

      public SubtitleTable.Builder id(String id) {
         if (id != null && !id.isBlank()) {
            this.tableId = id;
         }

         return this;
      }

      public SubtitleTable.Builder type(String type) {
         if (type != null && !type.isBlank()) {
            this.subtitleType = type;
         }

         return this;
      }

      public SubtitleTable.Builder language(String language) {
         this.currentTrack = SubtitleTable.normalize(language);
         return this;
      }

      private List<SubtitleEntry> track() {
         return this.tracks.computeIfAbsent(this.currentTrack, k -> new ArrayList<>());
      }

      public SubtitleTable.Builder add(double t, String text) {
         return this.add(t, -1.0, SubtitleText.literal(text), null);
      }

      public SubtitleTable.Builder add(double start, double end, String text) {
         return this.add(start, end, SubtitleText.literal(text), null);
      }

      public SubtitleTable.Builder add(double t, SubtitleText text) {
         return this.add(t, -1.0, text, null);
      }

      public SubtitleTable.Builder add(double start, double end, SubtitleText text) {
         return this.add(start, end, text, null);
      }

      public SubtitleTable.Builder addTranslation(double t, String key) {
         return this.add(t, -1.0, SubtitleText.translatable(key), null);
      }

      public SubtitleTable.Builder addTranslation(double start, double end, String key) {
         return this.add(start, end, SubtitleText.translatable(key), null);
      }

      public SubtitleTable.Builder add(double start, double end, SubtitleText text, String typeOverride) {
         return this.add(start, end, text, typeOverride, null);
      }

      /** v1.0.0：带逐句动画覆盖的 add。 */
      public SubtitleTable.Builder add(double start, double end, SubtitleText text, String typeOverride, String animationOverride) {
         this.track().add(new SubtitleEntry(start, end, text, typeOverride, animationOverride));
         return this;
      }

      /** v1.0.2：带逐句幕布白名单与字体特效覆盖的 add。 */
      public SubtitleTable.Builder add(
         double start, double end, SubtitleText text, String typeOverride,
         String animationOverride, java.util.List<String> screenBind, String fontFxOverride
      ) {
         this.track().add(new SubtitleEntry(start, end, text, typeOverride, animationOverride, screenBind, fontFxOverride));
         return this;
      }

      /** v1.0.4：完整 add（含 fx_font 开关与屏幕相对坐标）。 */
      public SubtitleTable.Builder add(
         double start, double end, SubtitleText text, String typeOverride,
         String animationOverride, java.util.List<String> screenBind, String fontFxOverride,
         boolean fxOnly, int[] pos
      ) {
         this.track().add(new SubtitleEntry(start, end, text, typeOverride, animationOverride, screenBind, fontFxOverride, fxOnly, pos));
         return this;
      }

      /** v1.1.0：完整 add（含世界空间投影提示）。 */
      public SubtitleTable.Builder add(
         double start, double end, SubtitleText text, String typeOverride,
         String animationOverride, java.util.List<String> screenBind, String fontFxOverride,
         boolean fxOnly, int[] pos, WorldHint worldHint
      ) {
         this.track().add(new SubtitleEntry(start, end, text, typeOverride, animationOverride,
            screenBind, fontFxOverride, fxOnly, pos, worldHint));
         return this;
      }

      public SubtitleTable.Builder credits(CreditsConfig credits) {
         this.credits = credits;
         return this;
      }

      public SubtitleTable build() {
         Map<String, List<SubtitleEntry>> resolved = new LinkedHashMap<>();

         for (Entry<String, List<SubtitleEntry>> entry : this.tracks.entrySet()) {
            resolved.put(entry.getKey(), resolve(entry.getValue()));
         }

         if (resolved.isEmpty()) {
            resolved.put("default", List.of());
         }

         return new SubtitleTable(this.tableId, this.subtitleType, resolved, this.credits, "inline");
      }

      private static List<SubtitleEntry> resolve(List<SubtitleEntry> raw) {
         List<SubtitleEntry> sorted = new ArrayList<>(raw);
         sorted.sort((a, b) -> Double.compare(a.getStart(), b.getStart()));
         List<SubtitleEntry> out = new ArrayList<>(sorted.size());

         for (int i = 0; i < sorted.size(); i++) {
            SubtitleEntry e = sorted.get(i);
            double end = e.getEnd();
            if (end < 0.0) {
               end = i + 1 < sorted.size() ? sorted.get(i + 1).getStart() : e.getStart() + 3.0;
            }

            if (end < e.getStart()) {
               end = e.getStart();
            }

            out.add(new SubtitleEntry(e.getStart(), end, e.getText(), e.getTypeOverride(), e.getAnimationOverride(),
               e.getScreenBind(), e.getFontFxOverride(), e.isFxOnly(), e.getPos(), e.getWorldHint()));
         }

         return List.copyOf(out);
      }
   }
}
