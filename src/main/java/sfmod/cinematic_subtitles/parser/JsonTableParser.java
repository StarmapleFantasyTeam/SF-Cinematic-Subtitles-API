package sfmod.cinematic_subtitles.parser;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sfmod.cinematic_subtitles.CinematicSubtitles;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;

public final class JsonTableParser {
   private JsonTableParser() {
   }

   public static SubtitleTable parse(String json, String fallbackId) {
      JsonElement rootEl = JsonParser.parseString(json);
      if (!rootEl.isJsonObject()) {
         throw new IllegalArgumentException("Subtitle table JSON must be an object");
      } else {
         JsonObject root = rootEl.getAsJsonObject();
         String id = StyleConfigLoader.string(root, "id", fallbackId);
         String type = StyleConfigLoader.string(root, "type", "normal");
         CreditsConfig credits = null;
         JsonObject creditsObject = StyleConfigLoader.object(root, "credits");
         if (creditsObject != null) {
            credits = StyleConfigLoader.parseCredits(creditsObject);
         } else if ("credits".equalsIgnoreCase(type) || root.has("groups")) {
            credits = StyleConfigLoader.parseCredits(root);
         }

         Map<String, List<SubtitleEntry>> tracks = new LinkedHashMap<>();
         JsonObject trackObject = StyleConfigLoader.object(root, "tracks");
         if (trackObject != null) {
            for (String lang : trackObject.keySet()) {
               JsonElement el = trackObject.get(lang);
               if (el.isJsonArray()) {
                  tracks.put(SubtitleTable.normalize(lang), parseTrack(el.getAsJsonArray(), id));
               }
            }
         }

         if (tracks.isEmpty()) {
            JsonArray single = StyleConfigLoader.array(root, "entries");
            if (single == null) {
               single = StyleConfigLoader.array(root, "lines");
            }
            // v0.2.6：整张表也可以直接写成本地化格式 —— "lang": ["键1", "键2", ...]
            // 键名直接来自原版 lang，不需要 {lang:} 标签，也不需要写 text
            if (single == null) {
               single = StyleConfigLoader.array(root, "lang");
            }
            if (single == null) {
               single = StyleConfigLoader.array(root, "lang_keys");
            }

            if (single != null) {
               tracks.put("default", parseTrack(single, id));
            }
         }

         if (tracks.isEmpty()) {
            tracks.put("default", List.of());
         }

         applyPerLineOverrides(root, tracks);
         if (tracks.values().stream().allMatch(List::isEmpty) && credits == null) {
            CinematicSubtitles.LOGGER.warn("[JsonTableParser] No entries parsed for table '{}'", id);
         }

         return new SubtitleTable(id, type, tracks, credits, "json");
      }
   }

   private static List<SubtitleEntry> parseTrack(JsonArray array, String tableId) {
      List<SubtitleEntry> entries = new ArrayList<>();

      for (JsonElement el : array) {
         // v0.2.6：数组元素可以直接是一个本地化键字符串（json 键值化 / 纯本地化格式）。
         // 没有时间轴时按出现顺序每条 3 秒排布，交给下面的 resolve 补结束时间。
         if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            String key = el.getAsString().trim();
            if (!key.isEmpty()) {
               entries.add(new SubtitleEntry(entries.size() * SubtitleTable.DEFAULT_STAY_SECONDS, -1.0,
                  SubtitleText.translatable(key), null));
            }
            continue;
         }
         if (el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            double t = time(o.get("t"), 0.0);
            double start = o.has("start") ? time(o.get("start"), t) : t;
            double end = o.has("end") ? time(o.get("end"), -1.0) : -1.0;
            SubtitleText text = readText(o);
            if (text.raw().isEmpty()) {
               CinematicSubtitles.LOGGER.debug("[JsonTableParser] Skip empty line in table '{}'", tableId);
            } else {
               String override = StyleConfigLoader.string(o, "type", null);
               entries.add(new SubtitleEntry(start, end, text, override));
            }
         }
      }

      entries.sort((a, b) -> Double.compare(a.getStart(), b.getStart()));
      List<SubtitleEntry> resolved = new ArrayList<>(entries.size());

      for (int i = 0; i < entries.size(); i++) {
         SubtitleEntry e = entries.get(i);
         double end = e.getEnd();
         if (end < 0.0) {
            if (i + 1 < entries.size()) {
               end = entries.get(i + 1).getStart();
            } else {
               end = e.getStart() + 3.0;
            }
         }

         if (end < e.getStart()) {
            end = e.getStart();
         }

         resolved.add(new SubtitleEntry(e.getStart(), end, e.getText(), e.getTypeOverride()));
      }

      return List.copyOf(resolved);
   }

   /**
    * v0.2.6：JSON 条目的文本来源，按优先级：
    * <ol>
    *   <li>{@code "lang"} / {@code "lang_key"} / {@code "translatable"} / 旧有的
    *       {@code "key"} / {@code "translation"} / {@code "i18n"} —— 值就是本地化键，
    *       <b>把 text 改成 lang 即可，无需 {lang:} 标签</b>；</li>
    *   <li>{@code "text": {"lang": "键名"}} —— 对象形式的本地化格式；</li>
    *   <li>{@code "text": "键名"} + {@code "translatable": true}（或 {@code "translate": true}）
    *       —— 把 text 的值整体当作本地化键；</li>
    *   <li>普通 {@code "text": "正文"}（值里仍可写 {@code {lang:键名}}，由渲染层展开）。</li>
    * </ol>
    */
   private static SubtitleText readText(JsonObject o) {
      String key = firstString(o, "lang", "lang_key", "translatable", "key", "translation", "i18n");
      if (key != null && !key.isBlank()) {
         return SubtitleText.translatable(key);
      }

      JsonElement textEl = o.get("text");
      if (textEl != null && textEl.isJsonObject()) {
         JsonObject textObj = textEl.getAsJsonObject();
         String nestedKey = firstString(textObj, "lang", "lang_key", "key", "translation", "i18n", "translatable");
         if (nestedKey != null && !nestedKey.isBlank()) {
            return SubtitleText.translatable(nestedKey);
         }
         return SubtitleText.literal(StyleConfigLoader.string(textObj, "text", ""));
      }

      String text = StyleConfigLoader.string(o, "text", "");
      if (!text.isEmpty() && (StyleConfigLoader.bool(o, "translatable", false)
         || StyleConfigLoader.bool(o, "translate", false))) {
         return SubtitleText.translatable(text);
      }
      return SubtitleText.literal(text);
   }

   /** 依次取第一个「字符串型」字段值；布尔 / 数值字段跳过，避免把 true 当成键名。 */
   private static String firstString(JsonObject o, String... keys) {
      for (String k : keys) {
         JsonElement el = o.get(k);
         if (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            String v = el.getAsString().trim();
            if (!v.isEmpty()) {
               return v;
            }
         }
      }
      return null;
   }

   private static void applyPerLineOverrides(JsonObject root, Map<String, List<SubtitleEntry>> tracks) {
      JsonArray overrides = StyleConfigLoader.array(root, "per_line_override");
      if (overrides != null) {
         for (String lang : new ArrayList<>(tracks.keySet())) {
            List<SubtitleEntry> list = new ArrayList<>(tracks.get(lang));

            for (JsonElement el : overrides) {
               if (el.isJsonObject()) {
                  JsonObject o = el.getAsJsonObject();
                  int index = StyleConfigLoader.integer(o, "index", -1);
                  String type = StyleConfigLoader.string(o, "type", null);
                  if (index >= 0 && index < list.size() && type != null) {
                     list.set(index, list.get(index).withTypeOverride(type));
                  }
               }
            }

            tracks.put(lang, List.copyOf(list));
         }
      }
   }

   private static double time(JsonElement el, double fallback) {
      if (el != null && !el.isJsonNull()) {
         try {
            if (el.getAsJsonPrimitive().isNumber()) {
               return el.getAsDouble();
            } else {
               String raw = el.getAsString().trim();
               if (raw.isEmpty()) {
                  return fallback;
               } else {
                  raw = raw.replace('[', ' ').replace(']', ' ').trim().replace(',', '.');
                  String[] parts = raw.split(":");
                  if (parts.length == 2) {
                     return Double.parseDouble(parts[0]) * 60.0 + Double.parseDouble(parts[1]);
                  } else {
                     return parts.length == 3
                        ? Double.parseDouble(parts[0]) * 3600.0 + Double.parseDouble(parts[1]) * 60.0 + Double.parseDouble(parts[2])
                        : Double.parseDouble(raw);
                  }
               }
            }
         } catch (Exception var5) {
            return fallback;
         }
      } else {
         return fallback;
      }
   }
}
