package sfmod.cinematic_subtitles.parser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import sfmod.cinematic_subtitles.CinematicSubtitles;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;

/**
 * {@code .sfst} 字幕表解析器：把 {@link SfstBlocks} 产出的块组装成 {@link SubtitleTable}。
 *
 * <p>每块第一行的样式名写入 {@code SubtitleEntry.typeOverride}：渲染时若该样式已在
 * {@code SubtitleTypeRegistry} 注册，就按那条样式绘制该句，否则回落到整表默认 type。
 * 未写结束时间的块由 {@code SubtitleTable.Builder} 自动补到下一条开始时间（末条补 3 秒）。</p>
 *
 * <p>与 LrcParser / SrtParser 保持同样的重载形状：InputStream / String / 指定语言。</p>
 */
public final class SfstParser {
   private SfstParser() {
   }

   public static SubtitleTable parse(String tableId, String subtitleType, InputStream is) throws IOException {
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
         StringBuilder sb = new StringBuilder();
         String line;
         while ((line = reader.readLine()) != null) {
            sb.append(line).append('\n');
         }
         return parse(tableId, subtitleType, "default", sb.toString());
      }
   }

   public static SubtitleTable parse(String tableId, String subtitleType, String content) {
      return parse(tableId, subtitleType, "default", content);
   }

   public static SubtitleTable parse(String tableId, String subtitleType, String language, String content) {
      List<SfstBlocks.Block> blocks = SfstBlocks.parse(content);
      SubtitleTable.Builder builder = SubtitleTable.builder()
         .id(tableId)
         .type(subtitleType)
         .language(language);

      for (SfstBlocks.Block block : blocks) {
         sfmod.cinematic_subtitles.subtitle.WorldHint hint = toWorldHint(block.world);
         builder.add(block.startSeconds, block.endSeconds, SubtitleText.literal(block.text), block.type, block.animation,
            block.screens, block.fontFx, block.fxOnly, block.pos, hint);
      }

      if (blocks.isEmpty()) {
         CinematicSubtitles.LOGGER.warn("[SfstParser] No valid entries found for table '{}'", tableId);
      }

      return builder.build();
   }

   /** v1.1.0：把 .sfst 的 world 字段集合转成 WorldHint。 */
   private static sfmod.cinematic_subtitles.subtitle.WorldHint toWorldHint(java.util.Map<String, String> w) {
      if (w == null || w.isEmpty()) {
         return null;
      }
      boolean enabled = Boolean.parseBoolean(w.getOrDefault("world", "false"));
      if (!enabled) {
         return null;
      }
      String bind = w.get("bind");
      String target = w.get("target");
      String placement = w.get("placement");
      String crop = w.get("crop");
      double scale = 1.0;
      try {
         String sc = w.get("world_scale");
         if (sc != null) {
            scale = Double.parseDouble(sc);
         }
      } catch (NumberFormatException ignored) {
      }
      boolean erase = Boolean.parseBoolean(w.getOrDefault("erase", "false"));
      boolean remove = Boolean.parseBoolean(w.getOrDefault("remove_when_masked", "false"));
      int enterMs = parseInt(w.get("erase_enter"), 0);
      int exitMs = parseInt(w.get("erase_exit"), 0);
      java.util.List<String> tags = new java.util.ArrayList<>();
      String tagsRaw = w.get("tags");
      if (tagsRaw != null) {
         String cleaned = tagsRaw.trim();
         if (cleaned.length() >= 2 && cleaned.charAt(0) == '[' && cleaned.charAt(cleaned.length() - 1) == ']') {
            cleaned = cleaned.substring(1, cleaned.length() - 1);
         }
         for (String t : cleaned.split("[,;，；]")) {
            String v = t.trim();
            if (v.length() >= 2 && ((v.charAt(0) == '"' && v.charAt(v.length() - 1) == '"')
               || (v.charAt(0) == '\'' && v.charAt(v.length() - 1) == '\''))) {
               v = v.substring(1, v.length() - 1);
            }
            if (!v.isBlank()) {
               tags.add(v.trim());
            }
         }
      }
      sfmod.cinematic_subtitles.subtitle.WorldHint hint = new sfmod.cinematic_subtitles.subtitle.WorldHint(
         enabled, bind, target, placement, crop, scale, erase, remove, enterMs, exitMs, tags);
      // v1.1.1：3D 厚度 / 特效 / 运动轨道 / 自转 / 直给世界坐标
      String thickness = w.get("world_thickness");
      if (thickness != null) {
         try {
            hint.thickness(Double.parseDouble(thickness));
         } catch (NumberFormatException ignored) {
         }
      }
      String extrude = w.get("world_extrude");
      if (extrude != null) {
         hint.extrudeColor(parseColor(extrude, hint.extrudeColor));
      }
      hint.fx(w.get("world_fx"));
      hint.motion(w.get("world_motion"));
      // v1.1.1：运动模式（全局 / 坐标 / 旋转 / 自转）
      hint.ease(w.get("world_ease"));
      hint.posEase(w.get("world_pos_ease"));
      hint.rotEase(w.get("world_rot_ease"));
      hint.spinEase(w.get("world_spin_ease"));
      String spin = w.get("world_spin");
      if (spin != null) {
         String[] p = spin.split("[,，]");
         if (p.length >= 2) {
            hint.spin(p[0].trim(), parseInt(p[1], 0));
         } else if (!spin.isBlank()) {
            hint.spin("y", parseInt(spin, 0));
         }
      }
      String coord = w.get("world_coord");
      if (coord != null) {
         String[] p = coord.split("[,，]");
         if (p.length >= 3) {
            try {
               hint.coord(new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2])});
            } catch (NumberFormatException ignored) {
            }
         }
      }
      return hint;
   }

   private static int parseColor(String raw, int def) {
      if (raw == null) {
         return def;
      }
      try {
         String v = raw.trim();
         if (v.startsWith("#")) {
            return 0xFF000000 | (int)(Long.parseLong(v.substring(1), 16) & 0xFFFFFFL);
         }
         return (int)Long.parseLong(v, 16);
      } catch (NumberFormatException e) {
         return def;
      }
   }

   private static int parseInt(String raw, int fallback) {
      if (raw == null) {
         return fallback;
      }
      try {
         return Integer.parseInt(raw.trim());
      } catch (NumberFormatException e) {
         return fallback;
      }
   }
}
