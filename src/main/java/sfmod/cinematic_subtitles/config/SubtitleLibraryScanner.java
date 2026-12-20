package sfmod.cinematic_subtitles.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary.PreferenceSource;

/**
 * v0.2.6：扫描 {@code config/cinematic_subtitles/subtitles/} 目录，把「多格式共存」的字幕
 * 注册进 {@link SubtitleLibrary}，并加载分组 {@code root.json} 与玩家偏好。
 *
 * <p>目录约定：</p>
 * <pre>
 * config/cinematic_subtitles/
 * ├── subtitle_preferences.json          ← 玩家可编辑：逐条字幕的首选格式
 * └── subtitles/
 *     ├── root.json                      ← 可选：默认分组（平铺文件）的 root.json
 *     ├── demo_lyric.lrc                 ← 平铺旧文件，id = demo_lyric
 *     └── demo_pack/                     ← 分组
 *         ├── root.json                  ← { "default_format": "srt", "preferred": {...} }
 *         ├── intro.srt                  ┐
 *         ├── intro.sfst                 ├ 同一个 id「demo_pack/intro」共存 4 种格式
 *         ├── intro.lrc                  │
 *         └── intro.json                ┘
 * </pre>
 *
 * <p>纯 Java + Gson 实现（路径由参数传入，不引用 FMLPaths / Minecraft），可脱离游戏自检。
 * 资源包覆盖由 client 层的 {@code SubtitleLibraryLoader} 读取后调用
 * {@link #applyPreferenceFile} 注入。</p>
 */
public final class SubtitleLibraryScanner {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/Library");
   public static final String ROOT_FILE = "root.json";
   public static final String PLAYER_PREFERENCES_FILE = "subtitle_preferences.json";
   public static final String RESOURCE_PACK_FILE = "subtitle_formats.json";

   /** 分组 root.json 里可选的 {@code "type"}，按完整 id 记录，播放时作为兜底样式。 */
   private static final Map<String, String> GROUP_TYPES = new LinkedHashMap<>();

   private SubtitleLibraryScanner() {
   }

   /**
    * 全量重建：清空扫描层 → 扫描目录 → 加载 root.json → 加载玩家偏好。
    * 代码内嵌表与第三方模组设置的 {@code API_GLOBAL} 默认<b>不会被清掉</b>。
    *
    * @return 注册进去的逻辑字幕 id 数量
    */
   public static int scan(Path subtitlesDir, Path configRoot) {
      SubtitleLibrary.clearFileVariants();
      SubtitleLibrary.clearSource(PreferenceSource.GROUP_ROOT);
      SubtitleLibrary.clearSource(PreferenceSource.PLAYER);
      GROUP_TYPES.clear();

      if (subtitlesDir == null || !Files.isDirectory(subtitlesDir)) {
         return 0;
      }

      // 1) 默认分组（subtitles/ 根目录）下的平铺文件
      List<String> flatIds = new ArrayList<>();
      try (Stream<Path> stream = Files.list(subtitlesDir)) {
         for (Path file : stream.filter(Files::isRegularFile).sorted().toList()) {
            String name = file.getFileName().toString();
            if (ROOT_FILE.equalsIgnoreCase(name)) {
               continue; // root.json 是配置，不是字幕
            }
            SubtitleFormat format = SubtitleFormat.fromFileName(name);
            if (format == null || !format.isFileFormat()) {
               continue;
            }
            String id = stripExtension(name);
            registerFile(id, format, file);
            flatIds.add(id);
         }
      } catch (IOException e) {
         LOGGER.error("Failed to list subtitle directory {}", subtitlesDir, e);
      }

      // 根目录 root.json：作用于所有平铺字幕（默认分组）
      GroupRoot defaultRoot = readRoot(subtitlesDir.resolve(ROOT_FILE));
      if (defaultRoot != null) {
         applyGroup(defaultRoot, "", flatIds);
      }

      // 2) 分组子目录，每个分组可以有自己的 root.json
      try (Stream<Path> stream = Files.list(subtitlesDir)) {
         for (Path dir : stream.filter(Files::isDirectory).sorted().toList()) {
            String group = dir.getFileName().toString();
            List<String> groupIds = new ArrayList<>();
            try (Stream<Path> inner = Files.list(dir)) {
               for (Path file : inner.filter(Files::isRegularFile).sorted().toList()) {
                  String name = file.getFileName().toString();
                  if (ROOT_FILE.equalsIgnoreCase(name)) {
                     continue;
                  }
                  SubtitleFormat format = SubtitleFormat.fromFileName(name);
                  if (format == null || !format.isFileFormat()) {
                     continue;
                  }
                  String id = group + "/" + stripExtension(name);
                  registerFile(id, format, file);
                  groupIds.add(id);
               }
            }
            GroupRoot root = readRoot(dir.resolve(ROOT_FILE));
            if (root != null) {
               applyGroup(root, group, groupIds);
            }
         }
      } catch (IOException e) {
         LOGGER.error("Failed to list subtitle groups {}", subtitlesDir, e);
      }

      // 3) 玩家偏好（最高优先级）
      if (configRoot != null) {
         Path prefs = configRoot.resolve(PLAYER_PREFERENCES_FILE);
         if (Files.exists(prefs)) {
            try {
               applyPreferenceFile(Files.readString(prefs, StandardCharsets.UTF_8), PreferenceSource.PLAYER);
            } catch (Exception e) {
               LOGGER.error("Failed to load player subtitle preferences {}", prefs, e);
            }
         }
      }

      int size = SubtitleLibrary.size();
      LOGGER.info("Registered {} subtitle(s) with coexisting formats from {}", size, subtitlesDir);
      return size;
   }

   private static void registerFile(String id, SubtitleFormat format, Path file) {
      try {
         SubtitleLibrary.registerContent(id, format, Files.readString(file, StandardCharsets.UTF_8));
      } catch (IOException e) {
         LOGGER.warn("Failed to read subtitle file {}", file, e);
      }
   }

   private static GroupRoot readRoot(Path file) {
      if (!Files.isRegularFile(file)) {
         return null;
      }
      try {
         return parseGroupRoot(Files.readString(file, StandardCharsets.UTF_8));
      } catch (Exception e) {
         LOGGER.error("Failed to parse group root {}", file, e);
         return null;
      }
   }

   /** 解析分组 {@code root.json}。 */
   public static GroupRoot parseGroupRoot(String json) {
      JsonObject o = toObject(json);
      if (o == null) {
         return null;
      }
      GroupRoot root = new GroupRoot();
      root.setDefaultFormat(SubtitleFormat.from(string(o, "default_format")));
      root.setType(string(o, "type"));
      JsonObject preferred = object(o, "preferred");
      if (preferred != null) {
         for (Map.Entry<String, JsonElement> e : preferred.entrySet()) {
            SubtitleFormat f = SubtitleFormat.from(asString(e.getValue()));
            root.putPreferred(e.getKey(), f);
         }
      }
      return root;
   }

   /** 把分组 root.json 展开成该分组内每条字幕的 GROUP_ROOT 层偏好。 */
   private static void applyGroup(GroupRoot root, String group, List<String> ids) {
      for (String id : ids) {
         String shortName = group.isEmpty() ? id : id.substring(group.length() + 1);
         SubtitleFormat format = pick(root, id, shortName);
         if (format != null) {
            SubtitleLibrary.setPreferred(id, PreferenceSource.GROUP_ROOT, format);
         }
         if (!root.getType().isEmpty()) {
            GROUP_TYPES.put(SubtitleLibrary.normalize(id), root.getType());
         }
      }
   }

   private static SubtitleFormat pick(GroupRoot root, String id, String shortName) {
      for (Map.Entry<String, SubtitleFormat> e : root.getPreferred().entrySet()) {
         String k = normalizeKey(e.getKey());
         if (k.equals(id) || k.equals(shortName)) {
            return e.getValue();
         }
      }
      return root.getDefaultFormat();
   }

   /**
    * 应用一份偏好文件（玩家偏好 / 资源包覆盖）。支持：
    * {@code default_format}、{@code preferred:{id:format}}、{@code groups:{group:format}}。
    *
    * @param source 偏好来源（PLAYER 或 RESOURCE_PACK）
    * @return 应用了多少条逐条偏好
    */
   public static int applyPreferenceFile(String json, PreferenceSource source) {
      PreferenceFile parsed = parsePreferenceFile(json);
      if (parsed == null) {
         return 0;
      }
      SubtitleLibrary.clearSource(source);
      if (parsed.defaultFormat != null) {
         SubtitleLibrary.setDefaultFormat(source, parsed.defaultFormat);
      }
      int count = 0;
      for (Map.Entry<String, SubtitleFormat> e : parsed.preferred.entrySet()) {
         SubtitleLibrary.setPreferred(e.getKey(), source, e.getValue());
         count++;
      }
      // 分组级覆盖：作用于该分组下全部已注册字幕
      for (Map.Entry<String, SubtitleFormat> e : parsed.groups.entrySet()) {
         String prefix = SubtitleLibrary.normalize(e.getKey()) + "/";
         for (SubtitleLibrary.Entry entry : SubtitleLibrary.snapshot()) {
            String key = SubtitleLibrary.normalize(entry.id);
            if (key.startsWith(prefix)) {
               // 玩家显式逐条偏好优先级更高，资源包分组覆盖不覆盖玩家设置
               if (source == PreferenceSource.PLAYER
                  || SubtitleLibrary.explicitSource(entry.id) != PreferenceSource.PLAYER) {
                  SubtitleLibrary.setPreferred(entry.id, source, e.getValue());
                  count++;
               }
            }
         }
      }
      return count;
   }

   /** 解析偏好文件（不产生副作用）。 */
   public static PreferenceFile parsePreferenceFile(String json) {
      JsonObject o = toObject(json);
      if (o == null) {
         return null;
      }
      PreferenceFile pf = new PreferenceFile();
      pf.defaultFormat = SubtitleFormat.from(string(o, "default_format"));
      JsonObject preferred = object(o, "preferred");
      if (preferred != null) {
         for (Map.Entry<String, JsonElement> e : preferred.entrySet()) {
            SubtitleFormat f = SubtitleFormat.from(asString(e.getValue()));
            if (f != null) {
               pf.preferred.put(e.getKey(), f);
            }
         }
      }
      JsonObject groups = object(o, "groups");
      if (groups != null) {
         for (Map.Entry<String, JsonElement> e : groups.entrySet()) {
            SubtitleFormat f = SubtitleFormat.from(asString(e.getValue()));
            if (f != null) {
               pf.groups.put(e.getKey(), f);
            }
         }
      }
      return pf;
   }

   /** 玩家用 {@code /subtitles prefer <id> <format>} 修改偏好并写回磁盘。 */
   public static synchronized void writePlayerPreference(Path configRoot, String id, SubtitleFormat format) throws IOException {
      Path file = configRoot.resolve(PLAYER_PREFERENCES_FILE);
      JsonObject root = file.toFile().exists() ? toObject(Files.readString(file, StandardCharsets.UTF_8)) : null;
      if (root == null) {
         root = new JsonObject();
      }
      JsonObject preferred = object(root, "preferred");
      if (preferred == null) {
         preferred = new JsonObject();
         root.add("preferred", preferred);
      }
      preferred.addProperty(id, format.key());
      Files.createDirectories(configRoot);
      Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root), StandardCharsets.UTF_8);
      SubtitleLibrary.setPreferred(id, PreferenceSource.PLAYER, format);
   }

   /** 查询分组 root.json 为某条字幕指定的默认样式；没有返回空串。 */
   public static String typeFor(String id) {
      return GROUP_TYPES.getOrDefault(SubtitleLibrary.normalize(id), "");
   }

   // ---------- 小工具 ----------

   private static JsonObject toObject(String json) {
      if (json == null || json.isBlank()) {
         return null;
      }
      try {
         JsonElement el = JsonParser.parseString(json);
         return el.isJsonObject() ? el.getAsJsonObject() : null;
      } catch (Exception e) {
         LOGGER.warn("Invalid subtitle preference JSON: {}", e.getMessage());
         return null;
      }
   }

   private static JsonObject object(JsonObject parent, String key) {
      if (parent == null) {
         return null;
      }
      JsonElement el = parent.get(key);
      return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
   }

   private static String string(JsonObject o, String key) {
      return asString(o == null ? null : o.get(key));
   }

   private static String asString(JsonElement el) {
      return el != null && el.isJsonPrimitive() ? el.getAsString() : null;
   }

   private static String stripExtension(String name) {
      int dot = name.lastIndexOf('.');
      return dot > 0 ? name.substring(0, dot) : name;
   }

   private static String normalizeKey(String key) {
      if (key == null) {
         return "";
      }
      String s = stripExtension(key.trim()).replace('\\', '/').toLowerCase(Locale.ROOT);
      while (s.startsWith("/")) {
         s = s.substring(1);
      }
      return s;
   }

   /** 偏好文件的解析结果。 */
   public static final class PreferenceFile {
      public SubtitleFormat defaultFormat = null;
      public final Map<String, SubtitleFormat> preferred = new LinkedHashMap<>();
      public final Map<String, SubtitleFormat> groups = new LinkedHashMap<>();
   }
}
