package sfmod.cinematic_subtitles.world3d;

import sfmod.cinematic_subtitles.config.FontConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * v1.1.1：{@code /subtitles 3dfx_subtitle} 命令选项的纯 Java 解析结果。
 *
 * <p>命令在世界内触发，指定坐标一律按世界坐标理解（relative=true 时叠加触发点）。
 * 选项写成 {@code key=value} 序列，例如：</p>
 * <pre>
 * 3dfx_subtitle "BOSS台词" start=2 end=6 pos=10,64,-8 relative=false
 *   face=north thickness=0.08 extrude=#1A0508 spin=y,30
 *   erase=true remove=true motion=0@0,0,0,0,0,0;2@5,1,-3,90,0,0
 *   fx=extrude_boss style=system
 * </pre>
 *
 * <p>纯 Java，不依赖 Minecraft / Forge / Brigadier，可脱离游戏独立自检。</p>
 */
public final class Command3dfxOptions {
   public double start = 0.0;
   public double end = -1.0; // <0 表示未指定，构建时用 start+3
   public double[] pos;      // [x,y,z] 世界坐标（或相对偏移）
   public boolean relative = false;
   /** 面朝向：north/south/east/west/up/down/billboard，或 yaw/pitch 数值对。 */
   public String face = "billboard";
   public Float yaw;
   public Float pitch;
   public double thickness = 0.0;
   public int extrudeColor = 0xFF14080C;
   /** 旋转轴与角速度：spinAxis + spinDegPerSec。 */
   public String spinAxis = "none";
   public double spinDegPerSec = 0.0;
   /** v1.1.1 运动模式：全局便捷项（同时设置坐标与旋转），可被 pos_ease / rot_ease 覆盖。 */
   public String ease;
   /** 坐标移动的运动模式（覆盖 ease 的坐标部分）。 */
   public String posEase;
   /** 旋转（yaw/pitch/roll）的运动模式（覆盖 ease 的旋转部分）。 */
   public String rotEase;
   /** 自转（spin）的运动模式：把自转相位重新映射成加速/减速曲线。 */
   public String spinEase;
   public boolean erase = false;
   public boolean removeWhenFullyMasked = false;
   public int eraseEnterMs = 0;
   public int eraseExitMs = 0;
   public String fxId;
   public String styleId;
   public WorldMotionTrack motion;
   public final List<String> rawTokens = new ArrayList<>();
   public final Map<String, String> unknown = new LinkedHashMap<>();

   /** 解析 {@code key=value ...} 选项串（text 由命令位置参数单独给出，不在本串内）。 */
   public static Command3dfxOptions parse(String raw) {
      Command3dfxOptions o = new Command3dfxOptions();
      if (raw == null || raw.isBlank()) {
         return o;
      }
      for (String token : splitTokens(raw)) {
         if (token.isBlank()) {
            continue;
         }
         o.rawTokens.add(token);
         int eq = token.indexOf('=');
         if (eq < 0) {
            o.unknown.put(token, "");
            continue;
         }
         String key = token.substring(0, eq).trim().toLowerCase(Locale.ROOT);
         String value = stripQuotes(token.substring(eq + 1).trim());
         o.apply(key, value);
      }
      return o;
   }

   private void apply(String key, String value) {
      switch (key) {
         case "start", "t0", "in" -> this.start = Math.max(0.0, num(value, this.start));
         case "end", "t1", "out" -> this.end = Math.max(0.0, num(value, this.end));
         case "dur", "duration" -> this.end = this.start + Math.max(0.0, num(value, 3.0));
         case "pos", "at", "coord" -> this.pos = parseTriple(value);
         case "x" -> ensurePos()[0] = num(value, 0.0);
         case "y" -> ensurePos()[1] = num(value, 0.0);
         case "z" -> ensurePos()[2] = num(value, 0.0);
         case "relative", "rel" -> this.relative = bool(value, this.relative);
         case "face", "facing" -> this.face = value.toLowerCase(Locale.ROOT);
         case "yaw" -> this.yaw = (float)num(value, 0.0);
         case "pitch" -> this.pitch = (float)num(value, 0.0);
         case "thickness", "depth", "thick" -> this.thickness = Math.max(0.0, num(value, 0.0));
         case "extrude", "extrude_color" -> this.extrudeColor = color(value, this.extrudeColor);
         case "spin" -> parseSpin(value);
         case "spin_axis", "axis" -> this.spinAxis = value.toLowerCase(Locale.ROOT);
         case "spin_speed", "spin_deg" -> this.spinDegPerSec = num(value, 0.0);
         case "ease", "motion_mode", "speed_mode" -> this.ease = value.toLowerCase(Locale.ROOT);
         case "pos_ease", "move_ease", "position_ease" -> this.posEase = value.toLowerCase(Locale.ROOT);
         case "rot_ease", "rotate_ease", "rotation_ease" -> this.rotEase = value.toLowerCase(Locale.ROOT);
         case "spin_ease", "spin_mode" -> this.spinEase = value.toLowerCase(Locale.ROOT);
         case "erase", "mask" -> this.erase = bool(value, this.erase);
         case "remove", "remove_when_masked", "remove_when_fully_masked" -> this.removeWhenFullyMasked = bool(value, this.removeWhenFullyMasked);
         case "erase_enter", "erase_enter_ms" -> this.eraseEnterMs = (int)num(value, 0.0);
         case "erase_exit", "erase_exit_ms" -> this.eraseExitMs = (int)num(value, 0.0);
         case "fx", "effect", "fontfx" -> this.fxId = value.isEmpty() ? null : value;
         case "style", "type" -> this.styleId = value.isEmpty() ? null : value;
         case "motion", "path", "track" -> this.motion = WorldMotionTrack.parseCompact(value);
         default -> this.unknown.put(key, value);
      }
   }

   private double[] ensurePos() {
      if (this.pos == null) {
         this.pos = new double[]{0.0, 0.0, 0.0};
      }
      return this.pos;
   }

   private void parseSpin(String value) {
      // axis,deg  或  deg（默认 y 轴）
      String[] p = value.split("[,，]");
      if (p.length >= 2) {
         this.spinAxis = p[0].trim().toLowerCase(Locale.ROOT);
         this.spinDegPerSec = num(p[1], 0.0);
      } else {
         this.spinAxis = "y";
         this.spinDegPerSec = num(value, 0.0);
      }
   }

   /** 该选项串里是否实际声明了某个键（便于命令层区分"未指定"与默认值）。 */
   public boolean has(String key) {
      for (String t : rawTokens) {
         int eq = t.indexOf('=');
         if (eq > 0 && t.substring(0, eq).trim().equalsIgnoreCase(key)) {
            return true;
         }
      }
      return false;
   }

   /** 由解析结果构建一条 WorldSurface。base = 命令触发点（相对坐标叠加用），可为 null。 */
   public WorldSurface toSurface(String id, String text, double[] base) {
      WorldSurface.Erasure erasure = this.erase
         ? new WorldSurface.Erasure(true, this.removeWhenFullyMasked, this.eraseEnterMs, this.eraseExitMs)
         : WorldSurface.Erasure.none();
      WorldSurface.Placement placement = placementOf(this.face);
      FontConfig font = new FontConfig();

      double[] coord = this.pos == null ? new double[]{0.0, 0.0, 0.0} : this.pos.clone();
      if (this.relative && base != null && base.length >= 3) {
         coord[0] += base[0];
         coord[1] += base[1];
         coord[2] += base[2];
      }

      // v1.1.1：把运动模式应用到轨道（ease 全局 + pos_ease/rot_ease 分别覆盖）
      WorldMotionTrack effectiveMotion = this.motion;
      if (effectiveMotion != null && (this.ease != null || this.posEase != null || this.rotEase != null)) {
         String pe = this.posEase != null ? this.posEase : this.ease;
         String re = this.rotEase != null ? this.rotEase : this.ease;
         effectiveMotion = effectiveMotion.withEase(pe, re);
      }

      WorldSurface.Builder b = WorldSurface.builder()
         .id(id)
         .time(this.start, this.end < 0.0 ? this.start + 3.0 : Math.max(this.end, this.start + 0.1))
         .text(text)
         .kind(WorldSurface.Kind.TEXT)
         .style(this.styleId)
         .font(font)
         .bindWorld(coord[0], coord[1], coord[2])
         .placement(placement)
         .frame(WorldSurface.fullFrame(WorldSurface.CropMode.FIT))
         .erasure(erasure)
         .thickness(this.thickness)
         .extrudeColor(this.extrudeColor)
         .fx(this.fxId)
         .motion(effectiveMotion)
         .spin(this.spinAxis, this.spinDegPerSec)
         .spinEase(this.spinEase)
         .relative(this.relative);
      if (this.yaw != null || this.pitch != null) {
         b.rotation(this.yaw == null ? 0.0F : this.yaw, this.pitch == null ? 0.0F : this.pitch);
      }
      return b.build();
   }

   private static WorldSurface.Placement placementOf(String face) {
      if (face == null) {
         return WorldSurface.Placement.BILLBOARD;
      }
      String v = face.toLowerCase(Locale.ROOT);
      if (v.equals("billboard") || v.equals("camera") || v.isEmpty()) {
         return WorldSurface.Placement.BILLBOARD;
      }
      if (v.equals("world") || v.equals("world_aligned")) {
         return WorldSurface.Placement.WORLD_ALIGNED;
      }
      // north/south/east/west/up/down 都按面贴合处理（面编号由 faceIndex 提供）
      return WorldSurface.Placement.FACE;
   }

   /** MC 面编号：0=下 1=上 2=北 3=南 4=西 5=东。 */
   public static int faceIndex(String face) {
      if (face == null) {
         return 3;
      }
      return switch (face.toLowerCase(Locale.ROOT)) {
         case "down" -> 0;
         case "up" -> 1;
         case "north" -> 2;
         case "south" -> 3;
         case "west" -> 4;
         case "east" -> 5;
         default -> 3;
      };
   }

   // ---- 解析工具 ----
   private static List<String> splitTokens(String raw) {
      List<String> out = new ArrayList<>();
      StringBuilder cur = new StringBuilder();
      char quote = 0;
      for (int i = 0; i < raw.length(); i++) {
         char c = raw.charAt(i);
         if (quote != 0) {
            cur.append(c);
            if (c == quote) {
               quote = 0;
            }
         } else if (c == '"' || c == '\'') {
            cur.append(c);
            quote = c;
         } else if (Character.isWhitespace(c)) {
            if (cur.length() > 0) {
               out.add(cur.toString());
               cur.setLength(0);
            }
         } else {
            cur.append(c);
         }
      }
      if (cur.length() > 0) {
         out.add(cur.toString());
      }
      return out;
   }

   private static String stripQuotes(String s) {
      if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
         return s.substring(1, s.length() - 1);
      }
      return s;
   }

   private static double num(String s, double def) {
      try {
         return Double.parseDouble(s);
      } catch (NumberFormatException e) {
         return def;
      }
   }

   private static boolean bool(String s, boolean def) {
      if (s == null || s.isBlank()) {
         return def;
      }
      String v = s.toLowerCase(Locale.ROOT);
      if (v.equals("true") || v.equals("1") || v.equals("yes") || v.equals("on")) {
         return true;
      }
      if (v.equals("false") || v.equals("0") || v.equals("no") || v.equals("off")) {
         return false;
      }
      return def;
   }

   private static double[] parseTriple(String s) {
      String[] p = s.split("[,，]");
      if (p.length < 3) {
         return null;
      }
      return new double[]{num(p[0], 0.0), num(p[1], 0.0), num(p[2], 0.0)};
   }

   /** #RRGGBB 或十进制 ARGB。 */
   private static int color(String s, int def) {
      try {
         String v = s.trim();
         if (v.startsWith("#")) {
            return 0xFF000000 | (int)(Long.parseLong(v.substring(1), 16) & 0xFFFFFFL);
         }
         return (int)Long.parseLong(v, 16);
      } catch (NumberFormatException e) {
         return def;
      }
   }
}
