package sfmod.cinematic_subtitles.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 全局颜色标签注册表。
 *
 * <p>把 {@code {time}} 这类标签名映射到已经规范化过的 ARGB 色值。标签可以在
 * {@code config/cinematic_subtitles/color_tags.json} 中定义，也可以通过
 * {@code SubtitleAPI.registerColorTag(...)} 在运行时注册。</p>
 *
 * <p>本类是纯 Java 实现，不依赖 Minecraft / Forge 类，方便单独测试。</p>
 */
public final class ColorTagRegistry {
   private static final Map<String, Integer> TAGS = new LinkedHashMap<>();

   private ColorTagRegistry() {
   }

   /** 清空全部标签（reload 时调用）。 */
   public static synchronized void clear() {
      TAGS.clear();
   }

   /** 注册标签，argb 会自动补上 alpha 通道。 */
   public static synchronized void register(String name, int argb) {
      String key = normalize(name);
      if (!key.isEmpty()) {
         TAGS.put(key, FontConfig.normalizeArgb(argb));
      }
   }

   /** 用色值字符串注册标签，支持 #RRGGBB / 0xRRGGBB / 十进制等所有写法。 */
   public static synchronized void register(String name, String color) {
      String key = normalize(name);
      if (!key.isEmpty()) {
         TAGS.put(key, FontConfig.parseColor(color));
      }
   }

   /** 批量注册（值已是 ARGB）。 */
   public static synchronized void putAll(Map<String, Integer> values) {
      if (values != null) {
         values.forEach(ColorTagRegistry::register);
      }
   }

   /** 查找标签，找不到返回 null。 */
   public static synchronized Integer resolve(String name) {
      String key = normalize(name);
      return key.isEmpty() ? null : TAGS.get(key);
   }

   public static synchronized boolean contains(String name) {
      return resolve(name) != null;
   }

   public static synchronized Map<String, Integer> snapshot() {
      return Collections.unmodifiableMap(new LinkedHashMap<>(TAGS));
   }

   public static synchronized int size() {
      return TAGS.size();
   }

   /** 标签名统一小写、去首尾空格，便于配置里大小写混用。 */
   public static String normalize(String name) {
      return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
   }
}
