package sfmod.cinematic_subtitles.parser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@code .sfst} 自定义字幕格式的<b>纯解析层</b>：把文本切成条目块并解析时间轴。
 *
 * <p><b>v1.0.0 新格式（推荐）</b>——每个条目是一个类 JSON 对象块，字段顺序随意、大小写不敏感，
 * 块之间建议空行分隔（不写也能正确切分）：</p>
 *
 * <pre>
 * {
 * style:"dialogue"                      &lt;- 样式注册 id（可省略，回落整表默认 type）
 * timeline:[00:00:01 - 00:00:04]        &lt;- 开始 - 结束；结束可省略或写 - / ?
 * text:"内容，可用 \n 换行、{#色值}标记"  &lt;- 内容，保留全部参数转义
 * animation:"neon_intro"                 &lt;- 可选：动画注册 id（出场/入场/常驻）
 * screen:"plot4_fp"                      &lt;- 可选（v1.0.2）：绑定幕布白名单，逗号分隔多块；"*" = 强制全屏
 * fx:"shooting_star"                     &lt;- 可选（v1.0.2）：字体特效注册 id
 * }
 * </pre>
 *
 * <p>字段的「键 / 值」分隔符兼容 {@code :}、{@code >}、{@code =} 三种，可混用，例如
 * {@code style>"dialogue"}、{@code text="内容"}、{@code timeline=[00:01 - 00:05]} 均可。</p>
 *
 * <p><b>旧格式（兼容）</b>——每个条目三行，第一行为样式、第二行为时间轴、第三行起为内容：</p>
 *
 * <pre>
 *   dialogue
 *   00:00:01 - 00:00:04
 *   你好，世界
 * </pre>
 *
 * <p>解析策略：先按「独立成行的 {@code {} 与 {@code }}」寻找新对象块；只要解析出至少一条带
 * {@code text} 的块就采用新格式，否则整体回落到旧三行块。这样两种写法可在工程内长期共存。</p>
 *
 * <p>本类零外部依赖（不引用 Minecraft / Forge / Gson），可脱离游戏单独测试；
 * {@link SfstParser} 负责把这里产出的 {@link Block} 组装成 {@code SubtitleTable}。</p>
 */
public final class SfstBlocks {
   /** 解析后的一个条目。endSeconds &lt; 0 表示未写结束时间，交由 SubtitleTable.Builder 自动补齐。 */
   public static final class Block {
      /** 字体样式名；未指定时为 null（回落到整表默认 type）。 */
      public final String type;
      public final double startSeconds;
      public final double endSeconds;
      /** 字幕内容，保留原文（字面 \n 由渲染层统一解码）。 */
      public final String text;
      /** v1.0.0：该句引用的动画注册 id（可为空）。为空时沿用样式自带的动画。 */
      public final String animation;
      /** v1.0.2：该句绑定的幕布白名单（可为 null）。为空时沿用类型样式绑定；含 "*" = 强制全屏。 */
      public final java.util.List<String> screens;
      /** v1.0.2：该句的字体特效注册 id（可为空）。为空时沿用样式 font_fx。 */
      public final String fontFx;
      /** v1.0.4：fx_font 开关——true 时该句只走特效字（fx 样式渲染，跳过 2D 装饰层）。 */
      public final boolean fxOnly;
      /** v1.0.4：屏幕相对显示坐标 [x,y]（相对屏幕中心的偏移，GUI 像素）；null = 默认正中心。 */
      public final int[] pos;
      /** v1.1.0：世界空间投影提示的原始字段集合（键 -> 值）；null = 普通 2D 字幕。 */
      public final Map<String, String> world;

      public Block(String type, double startSeconds, double endSeconds, String text) {
         this(type, startSeconds, endSeconds, text, null);
      }

      public Block(String type, double startSeconds, double endSeconds, String text, String animation) {
         this(type, startSeconds, endSeconds, text, animation, null, null);
      }

      public Block(String type, double startSeconds, double endSeconds, String text, String animation,
                   java.util.List<String> screens, String fontFx) {
         this(type, startSeconds, endSeconds, text, animation, screens, fontFx, false, null, null);
      }

      public Block(String type, double startSeconds, double endSeconds, String text, String animation,
                   java.util.List<String> screens, String fontFx, boolean fxOnly, int[] pos) {
         this(type, startSeconds, endSeconds, text, animation, screens, fontFx, fxOnly, pos, null);
      }

      /** v1.1.0：含世界空间投影字段的构造。 */
      public Block(String type, double startSeconds, double endSeconds, String text, String animation,
                   java.util.List<String> screens, String fontFx, boolean fxOnly, int[] pos, Map<String, String> world) {
         this.type = type;
         this.startSeconds = startSeconds;
         this.endSeconds = endSeconds;
         this.text = text == null ? "" : text;
         this.animation = animation == null || animation.isBlank() ? null : animation.trim();
         if (screens == null || screens.isEmpty()) {
            this.screens = null;
         } else {
            java.util.List<String> normalized = new ArrayList<>();
            for (String id : screens) {
               if (id != null && !id.isBlank() && !normalized.contains(id.trim())) {
                  normalized.add(id.trim());
               }
            }
            this.screens = normalized.isEmpty() ? null : List.copyOf(normalized);
         }
         this.fontFx = fontFx == null || fontFx.isBlank() ? null : fontFx.trim();
         this.fxOnly = fxOnly;
         this.pos = pos == null || pos.length != 2 ? null : new int[]{pos[0], pos[1]};
         this.world = world == null || world.isEmpty() ? null : new LinkedHashMap<>(world);
      }
   }

   /** 单个时间写法：HH:MM:SS[.,mmm] / MM:SS[.,xxx] / 纯秒数（可带小数）。 */
   private static final String TIME_TOKEN =
      "(?:\\d{1,3}:\\d{1,2}(?::\\d{1,2})?(?:[.,]\\d{1,3})?|\\d+(?:[.,]\\d+)?)";

   /**
    * 时间轴行：开始 [分隔符] 结束；结束可省略（写 - 或 ? 也表示缺省）。
    * 分隔符兼容 - / ~ / --> / -> / 半角逗号 , / 中文「至、到」（长符号在前，避免被短符号抢先匹配）。
    * 注意逗号同时用于毫秒小数（如 {@code 00:00:04,500}），正则优先按毫秒解析、必要时回溯为起止分隔。
    */
   private static final Pattern RANGE = Pattern.compile(
      "^\\s*\\[?(" + TIME_TOKEN + ")\\]?\\s*(?:-->|->|~|–|—|,|-|至|到)\\s*(?:\\[?(" + TIME_TOKEN + ")\\]?|-|\\?)?\\s*$"
   );

   /** 样式行允许写成 "type: xxx" / "type=xxx"，也允许直接写样式名。 */
   private static final Pattern TYPE_PREFIX = Pattern.compile("^(?i:type)\\s*[:=]\\s*(.*)$");

   private SfstBlocks() {
   }

   /** 解析整份 .sfst 文本：优先新对象块，未发现则回落到旧三行块。 */
   public static List<Block> parse(String content) {
      List<Block> objects = parseObjects(content);
      return objects.isEmpty() ? parseLegacy(content) : objects;
   }

   // =====================================================================
   // v1.0.0 新对象块格式
   // =====================================================================

   /**
    * 解析新对象块格式。块以「独立成行的 {@code { 或 {@code { 后紧跟内容」开始，
    * 以「独立成行的 {@code }」结束。text 值里的 {@code {#标签} } 等花括号不会误判，
    * 因为它们不在行首单独成行。
    */
   private static List<Block> parseObjects(String content) {
      List<Block> out = new ArrayList<>();
      if (content == null || content.isEmpty()) {
         return out;
      }
      String cleaned = content.startsWith("\ufeff") ? content.substring(1) : content;
      String[] lines = cleaned.split("\\r?\\n", -1);

      int i = 0;
      while (i < lines.length) {
         String line = lines[i].trim();
         if (!line.startsWith("{")) {
            i++;
            continue;
         }

         Map<String, String> fields = new LinkedHashMap<>();
         String afterBrace = line.substring(1).trim();
         if (!afterBrace.isEmpty() && !afterBrace.equals("}")) {
            // 兼容 "{" 与首个字段写在同一行的紧凑写法
            processField(afterBrace, fields);
            i++;
            while (i < lines.length && !lines[i].trim().startsWith("}")) {
               consumeFieldLine(lines[i], fields);
               i++;
            }
         } else {
            i++;
            while (i < lines.length && !lines[i].trim().startsWith("}")) {
               consumeFieldLine(lines[i], fields);
               i++;
            }
         }
         if (i < lines.length) {
            i++; // 跳过 "}" 行
         }

         Block block = buildFromFields(fields);
         if (block != null) {
            out.add(block);
         }
      }
      return out;
   }

   private static void consumeFieldLine(String raw, Map<String, String> fields) {
      String s = raw == null ? "" : raw.trim();
      if (s.isEmpty() || isComment(s) || s.equals("}")) {
         return;
      }
      processField(s, fields);
   }

   /**
    * 解析一行 {@code key<分隔符>value}。分隔符兼容 {@code :}、{@code >}、{@code =} 三种，
    * 取其中<b>最先出现</b>的一个——因为键名（style / text / timeline / animation）本身不含这些符号，
    * 而值内部可能大量含有（如 {@code w=48}、{@code 00:00:01}、{@code a>b}），
    * 取最先出现者即可正确切分而不会被值里的符号误导。
    * 值支持双引号包裹（如 text / style / animation）或方括号（timeline）。
    */
   private static void processField(String line, Map<String, String> fields) {
      int sep = firstSeparator(line);
      if (sep <= 0) {
         return;
      }
      String key = line.substring(0, sep).trim().toLowerCase();
      String value = line.substring(sep + 1).trim();
      if (key.isEmpty() || value.isEmpty()) {
         return;
      }
      if (key.equals("style") || key.equals("type")) {
         fields.put("style", unquote(value));
      } else if (key.equals("animation") || key.equals("anim")) {
         fields.put("animation", unquote(value));
      } else if (key.equals("timeline") || key.equals("time") || key.equals("range")) {
         fields.put("timeline", stripBrackets(value));
      } else if (key.equals("text") || key.equals("content")) {
         fields.put("text", unquote(value));
      } else if (key.equals("screen") || key.equals("screens") || key.equals("screen_bind") || key.equals("camera")) {
         // v1.0.2：幕布白名单。支持逗号 / 分号分隔多块（screen:"fp,replay"）或方括号列表
         fields.put("screens", stripBrackets(value));
      } else if (key.equals("fx") || key.equals("font_fx") || key.equals("fontfx") || key.equals("fx_effect")) {
         fields.put("fontfx", unquote(value));
      } else if (key.equals("fx_font") || key.equals("fxfont") || key.equals("fx_only")) {
         // v1.0.4：只走特效字开关（true/1/yes/on）
         String flag = unquote(value).trim().toLowerCase(Locale.ROOT);
         fields.put("fx_font", Boolean.toString(flag.equals("true") || flag.equals("1")
            || flag.equals("yes") || flag.equals("on")));
      } else if (key.equals("pos") || key.equals("position") || key.equals("pos_xy")) {
         // v1.0.4：屏幕相对坐标 [x,y]（相对屏幕中心），写法 pos:[120,-40] / pos:120,-40
         fields.put("pos", stripBrackets(value));
      } else if (key.equals("world") || key.equals("world3d") || key.equals("world_space")) {
         // v1.1.0：世界空间投影开关（true/1/yes/on）
         String flag = unquote(value).trim().toLowerCase(Locale.ROOT);
         fields.put("world", Boolean.toString(flag.equals("true") || flag.equals("1")
            || flag.equals("yes") || flag.equals("on")));
      } else if (key.equals("bind") || key.equals("bind_type")) {
         fields.put("bind", unquote(value));
      } else if (key.equals("target") || key.equals("world_target")) {
         fields.put("target", unquote(stripBrackets(value)));
      } else if (key.equals("placement")) {
         fields.put("placement", unquote(value));
      } else if (key.equals("crop") || key.equals("crop_mode")) {
         fields.put("crop", unquote(value));
      } else if (key.equals("world_scale")) {
         fields.put("world_scale", unquote(value));
      } else if (key.equals("erase") || key.equals("erase_enabled")) {
         String flag = unquote(value).trim().toLowerCase(Locale.ROOT);
         fields.put("erase", Boolean.toString(flag.equals("true") || flag.equals("1")
            || flag.equals("yes") || flag.equals("on")));
      } else if (key.equals("remove_when_masked") || key.equals("remove_when_fully_masked")) {
         String flag = unquote(value).trim().toLowerCase(Locale.ROOT);
         fields.put("remove_when_masked", Boolean.toString(flag.equals("true") || flag.equals("1")
            || flag.equals("yes") || flag.equals("on")));
      } else if (key.equals("erase_enter")) {
         fields.put("erase_enter", unquote(value));
      } else if (key.equals("erase_exit")) {
         fields.put("erase_exit", unquote(value));
      } else if (key.equals("tag") || key.equals("tags")) {
         fields.put("tags", stripBrackets(value));
      } else if (key.equals("world_thickness") || key.equals("thickness")) {
         // v1.1.1：3D 厚度
         fields.put("world_thickness", unquote(value));
      } else if (key.equals("world_fx") || key.equals("world_effect")) {
         // v1.1.1：3D 字体挂载特效 id
         fields.put("world_fx", unquote(value));
      } else if (key.equals("world_extrude")) {
         fields.put("world_extrude", unquote(value));
      } else if (key.equals("world_motion")) {
         // v1.1.1：时间轴世界坐标轨道（保持原始串，交给 WorldMotionTrack 解析）
         fields.put("world_motion", unquote(value));
      } else if (key.equals("world_spin")) {
         fields.put("world_spin", unquote(value));
      } else if (key.equals("world_ease") || key.equals("ease") || key.equals("world_speed_mode")) {
         // v1.1.1：运动模式（全局）——匀速 linear / 平滑 ease_in_out / 各类加速模式
         fields.put("world_ease", unquote(value).toLowerCase(Locale.ROOT));
      } else if (key.equals("world_pos_ease") || key.equals("pos_ease") || key.equals("move_ease")) {
         fields.put("world_pos_ease", unquote(value).toLowerCase(Locale.ROOT));
      } else if (key.equals("world_rot_ease") || key.equals("rot_ease") || key.equals("rotate_ease")) {
         fields.put("world_rot_ease", unquote(value).toLowerCase(Locale.ROOT));
      } else if (key.equals("world_spin_ease") || key.equals("spin_ease")) {
         fields.put("world_spin_ease", unquote(value).toLowerCase(Locale.ROOT));
      } else if (key.equals("world_coord") || key.equals("world_pos")) {
         fields.put("world_coord", unquote(stripBrackets(value)));
      }
   }

   /** 返回 {@code :} / {@code >} / {@code =} 中最先出现的位置；都不存在返回 -1。 */
   private static int firstSeparator(String line) {
      int best = -1;
      char[] seps = new char[]{':', '>', '='};
      for (char c : seps) {
         int idx = line.indexOf(c);
         if (idx >= 0 && (best < 0 || idx < best)) {
            best = idx;
         }
      }
      return best;
   }

   /** 去掉首尾双引号，并把 {@code \"} / {@code \\} 还原；{@code \n} 等转义保留字面交给渲染层。 */
   private static String unquote(String v) {
      String s = v == null ? "" : v.trim();
      if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
         String inner = s.substring(1, s.length() - 1);
         // 仅还原"引号 / 反斜杠"两类转义，\n、\N 等保持字面（TextEscapes 会在渲染层解码）
         inner = inner.replace("\\\\", "\u0000").replace("\\\"", "\"").replace("\u0000", "\\");
         return inner;
      }
      return s;
   }

   private static String stripBrackets(String v) {
      String s = v == null ? "" : v.trim();
      if (s.length() >= 2 && s.charAt(0) == '[' && s.charAt(s.length() - 1) == ']') {
         return s.substring(1, s.length() - 1).trim();
      }
      return s;
   }

   private static Block buildFromFields(Map<String, String> fields) {
      String rawText = fields.get("text");
      if (rawText == null || rawText.isEmpty()) {
         return null;
      }
      String rawRange = fields.get("timeline");
      double start = -1.0;
      double end = -1.0;
      if (rawRange != null && !rawRange.isEmpty()) {
         Matcher m = RANGE.matcher(rawRange);
         if (m.matches()) {
            start = parseTime(m.group(1));
            end = m.group(2) == null ? -1.0 : parseTime(m.group(2));
         } else {
            start = parseTime(rawRange);
         }
      }
      if (start < 0.0) {
         return null;
      }
      String style = fields.get("style");
      String animation = fields.get("animation");
      String screensRaw = fields.get("screens");
      java.util.List<String> screens = null;
      if (screensRaw != null && !screensRaw.isBlank()) {
         screens = new ArrayList<>();
         for (String token : screensRaw.split("[,;，；]")) {
            if (!token.isBlank()) {
               screens.add(unquote(token.trim()));
            }
         }
      }
      String fontFx = fields.get("fontfx");
      boolean fxOnly = Boolean.parseBoolean(fields.get("fx_font"));
      int[] pos = parsePos(fields.get("pos"));
      // v1.1.0：收集世界空间字段（仅在出现 world:true 或任一 world 字段时构造）
      Map<String, String> world = null;
      if (fields.containsKey("world") || fields.containsKey("bind") || fields.containsKey("erase")
         || fields.containsKey("tags") || fields.containsKey("placement")
         || fields.containsKey("world_thickness") || fields.containsKey("world_motion")
         || fields.containsKey("world_fx") || fields.containsKey("world_coord")
         || fields.containsKey("world_spin") || fields.containsKey("world_ease")
         || fields.containsKey("world_pos_ease") || fields.containsKey("world_rot_ease")
         || fields.containsKey("world_spin_ease")) {
         world = new LinkedHashMap<>();
         for (String k : new String[]{"world", "bind", "target", "placement", "crop", "world_scale",
            "erase", "remove_when_masked", "erase_enter", "erase_exit", "tags",
            "world_thickness", "world_extrude", "world_fx", "world_motion", "world_spin", "world_coord",
            "world_ease", "world_pos_ease", "world_rot_ease", "world_spin_ease"}) {
            String v = fields.get(k);
            if (v != null) {
               world.put(k, v);
            }
         }
      }
      return new Block(style, start, end, rawText, animation, screens, fontFx, fxOnly, pos, world);
   }

   /**
    * v1.0.4：解析 {@code pos:[x,y]}（相对屏幕中心的偏移，GUI 像素）。
    * 逗号分隔两个整数；非法 / 缺项返回 null（默认屏幕正中心）。
    */
   private static int[] parsePos(String raw) {
      if (raw == null || raw.isBlank()) {
         return null;
      }
      String[] parts = raw.trim().split("[,;，；]");
      if (parts.length != 2) {
         return null;
      }
      try {
         return new int[]{
            (int)Math.round(Double.parseDouble(parts[0].trim())),
            (int)Math.round(Double.parseDouble(parts[1].trim()))
         };
      } catch (NumberFormatException ignored) {
         return null;
      }
   }

   // =====================================================================
   // 旧三行块格式（兼容）
   // =====================================================================

   private static List<Block> parseLegacy(String content) {
      List<Block> out = new ArrayList<>();
      if (content == null || content.isEmpty()) {
         return out;
      }

      String cleaned = content.startsWith("\ufeff") ? content.substring(1) : content;
      String[] lines = cleaned.split("\\r?\\n", -1);

      // 1) 找出所有时间轴行作为切块锚点
      List<Integer> anchors = new ArrayList<>();
      for (int i = 0; i < lines.length; i++) {
         if (isRangeLine(lines[i])) {
            anchors.add(i);
         }
      }
      if (anchors.isEmpty()) {
         return out;
      }

      for (int k = 0; k < anchors.size(); k++) {
         int anchor = anchors.get(k);
         Matcher m = range(lines[anchor]);
         if (!m.matches()) { // 锚点已由 isRangeLine 筛过，这里再执行一次以填充捕获组
            continue;
         }
         double start = parseTime(m.group(1));
         double end = m.group(2) == null ? -1.0 : parseTime(m.group(2));
         if (start < 0.0) {
            continue;
         }

         // 2) 时间轴行的上一行 = 字体样式行（可省略）
         String type = null;
         int typeIndex = anchor - 1;
         if (typeIndex >= 0) {
            String candidate = lines[typeIndex].trim();
            if (!candidate.isEmpty() && !isComment(candidate) && !isRangeLine(lines[typeIndex])) {
               type = stripTypePrefix(candidate);
            }
         }

         // 3) 内容 = 时间轴行之后，到下一个时间轴行的「样式行」之前
         int contentStart = anchor + 1;
         int contentEnd = k + 1 < anchors.size() ? anchors.get(k + 1) - 2 : lines.length - 1;
         if (contentEnd < contentStart) {
            contentEnd = contentStart - 1;
         }

         List<String> body = new ArrayList<>();
         for (int j = contentStart; j <= contentEnd; j++) {
            if (isComment(lines[j].trim())) {
               continue; // 注释行不进入台词
            }
            body.add(lines[j]);
         }

         // 去掉首尾空行，中间空行保留（可用空行制造段间留白）
         int a = 0;
         int b = body.size();
         while (a < b && body.get(a).trim().isEmpty()) {
            a++;
         }
         while (b > a && body.get(b - 1).trim().isEmpty()) {
            b--;
         }
         String text = String.join("\n", body.subList(a, b));
         if (text.isEmpty()) {
            continue;
         }

         out.add(new Block(type, start, end, text));
      }

      return out;
   }

   private static boolean isComment(String trimmed) {
      return trimmed.startsWith("#") || trimmed.startsWith("//");
   }

   private static String stripTypePrefix(String s) {
      Matcher m = TYPE_PREFIX.matcher(s);
      String value = (m.matches() ? m.group(1) : s).trim();
      if (value.isEmpty() || isComment(value) || isRangeLine(value)) {
         return null;
      }
      return value;
   }

   private static boolean isRangeLine(String line) {
      return line != null && range(line).matches();
   }

   private static Matcher range(String line) {
      return RANGE.matcher(line == null ? "" : line.trim());
   }

   /**
    * 把一个时间写法解析成秒。无效输入返回 -1。
    *
    * <p>支持：{@code 01:02:03.500} / {@code 01:02:03,500} / {@code 02:03.5} / {@code [01:23.45]}
    * / {@code 12.25}（纯秒数）。两段按「分:秒」、三段按「时:分:秒」，与工程内 JSON / LRC 解析保持一致。</p>
    */
   public static double parseTime(String raw) {
      if (raw == null) {
         return -1.0;
      }
      String s = raw.trim().replace(',', '.').replace("[", "").replace("]", "").trim();
      if (s.isEmpty() || s.equals("-") || s.equals("?")) {
         return -1.0;
      }

      try {
         String[] parts = s.split(":");
         if (parts.length == 3) {
            return Long.parseLong(parts[0]) * 3600.0
               + Long.parseLong(parts[1]) * 60.0
               + Double.parseDouble(parts[2]);
         }
         if (parts.length == 2) {
            return Long.parseLong(parts[0]) * 60.0 + Double.parseDouble(parts[1]);
         }
         if (parts.length == 1) {
            return Double.parseDouble(s);
         }
      } catch (NumberFormatException ignored) {
         // 落到 -1
      }
      return -1.0;
   }
}
