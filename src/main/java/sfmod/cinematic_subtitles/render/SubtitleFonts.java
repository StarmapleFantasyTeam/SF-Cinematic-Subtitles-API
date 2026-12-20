package sfmod.cinematic_subtitles.render;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.TrueTypeGlyphProvider;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import sfmod.cinematic_subtitles.CinematicSubtitles;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.FontSource;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;

/**
 * 字体解析：TTF / OTF（含 CFF 轮廓）自定义字体加载与缺字回退链。
 *
 * <p>v1.0.3 字体三项：</p>
 * <ul>
 *   <li><b>OTF 支持</b>：stb_truetype（LWJGL 3.3.1，与 1.20.1 同版本）直接支持
 *       CFF/OTTO 轮廓，{@code .ttf} / {@code .otf} / {@code .ttc}(取首字体) 同一通路加载；</li>
 *   <li><b>oversample 高清化</b>：{@code font.oversample}（默认 2.0，clamp 1..4）——
 *       字形按 {@code size × oversample} 光栅化、绘制缩回 1/oversample，版面尺寸不变、
 *       放大 / 立体化 / bloom 特效更细腻（原版 advance 已内部除回 oversample，布局无影响）；</li>
 *   <li><b>缺字回退链</b>：{@code font.fallback_external} 按顺序逐字形回退到备用字体文件，
 *       全部缺字再落到<b>游戏原生字体</b>（反射拿到原生 FontSet 的 provider 列表做委托；
 *       原生缺字由原版 missing 字形兜底）。缺字字形由 {@code glyphIndex == 0} 识别，
 *       不会画出 tofu 框。</li>
 * </ul>
 */
public final class SubtitleFonts {
   private static final Map<String, SubtitleFonts.Holder> CACHE = new HashMap<>();
   private static final Set<String> FAILED = new HashSet<>();
   /** v1.0.3：原生字体 provider 列表（反射探测，缓存；资源重载时 {@link #clear()} 失效）。 */
   private static volatile List<GlyphProvider> nativeProviders;
   private static volatile boolean nativeProbed = false;

   private SubtitleFonts() {
   }

   public static Font resolve(FontConfig config) {
      Font nativeFont = Minecraft.getInstance().font;
      if (config == null) {
         return nativeFont;
      } else if (config.getSource() == FontSource.GAME_NATIVE) {
         return nativeFont;
      } else {
         Font font = buildChain(config);
         if (font == null && !config.getFallbackBuiltin().isEmpty()) {
            font = buildSingle(config, FontSource.BUILTIN, config.getFallbackBuiltin());
         }

         if (font == null) {
            CinematicSubtitles.LOGGER.debug("[SubtitleFonts] Fallback to game native font for '{}'", config.getPath());
            return nativeFont;
         } else {
            return font;
         }
      }
   }

   /** 清空缓存（样式重载 / 资源重载时调用，同时使原生 provider 探测失效）。 */
   public static void clear() {
      synchronized (SubtitleFonts.class) {
         CACHE.clear();
         FAILED.clear();
         nativeProviders = null;
         nativeProbed = false;
      }
   }

   /**
    * v1.0.3：主字体 + {@code fallback_external} 回退链 + 原生字体逐字委托，一次构建成单个 {@link Font}。
    * 主字体加载失败返回 null（走 fallback_builtin / 原生整字回退）。
    */
   private static Font buildChain(FontConfig config) {
      String path = config.getPath();
      if (path == null || path.isBlank()) {
         return null;
      }
      String key = chainKey(config);
      synchronized (SubtitleFonts.class) {
         SubtitleFonts.Holder holder = CACHE.get(key);
         if (holder != null) {
            return holder.font;
         }
         if (FAILED.contains(key)) {
            return null;
         }
      }

      try {
         byte[] primary = readBytes(config.getSource(), path);
         if (primary == null || primary.length < 16) {
            CinematicSubtitles.LOGGER.warn("[SubtitleFonts] Font file not found or empty: {} ({})", path, config.getSource());
            return markFailed(key);
         }
         List<GlyphProvider> providers = new ArrayList<>();
         GlyphProvider main = makeProvider(primary, config.getSize(), config.getOversample(), config.getShiftX(), config.getShiftY());
         if (main == null) {
            return markFailed(key);
         }
         providers.add(main);
         // v1.0.3：fallback_external 逐个追加（读不到 / 解析失败的项跳过并告警，不阻断链）
         for (String ext : config.getFallbackExternal()) {
            try {
               byte[] data = readBytes(FontSource.EXTERNAL, ext);
               GlyphProvider p = data == null ? null : makeProvider(data, config.getSize(), config.getOversample(), config.getShiftX(), config.getShiftY());
               if (p != null) {
                  providers.add(p);
               } else {
                  CinematicSubtitles.LOGGER.warn("[SubtitleFonts] Fallback font '{}' not found or unreadable, skipped", ext);
               }
            } catch (Throwable t) {
               CinematicSubtitles.LOGGER.warn("[SubtitleFonts] Fallback font '{}' failed to load, skipped", ext, t);
            }
         }
         // v1.0.3：原生字体逐字委托（反射探测失败则没有这一级，链尾由原版 missing 字形兜底）
         List<GlyphProvider> nativeList = nativeProviders();
         if (nativeList != null && !nativeList.isEmpty()) {
            providers.add(new NativeDelegateProvider(nativeList));
         }

         SubtitleFonts.Holder created = assemble(providers, key, config.getSize());
         synchronized (SubtitleFonts.class) {
            CACHE.put(key, created);
         }
         CinematicSubtitles.LOGGER.info("[SubtitleFonts] Loaded font chain '{}' size={} oversample={} fallbacks={} nativeDelegate={}",
            new Object[]{key, config.getSize(), config.getOversample(), config.getFallbackExternal().size(), nativeList != null});
         return created.font;
      } catch (Throwable t) {
         CinematicSubtitles.LOGGER.warn("[SubtitleFonts] Failed to load font '{}' ({}), fallback to native", new Object[]{path, config.getSource(), t});
         return markFailed(key);
      }
   }

   /** 单文件构建（fallback_builtin 用）。 */
   private static Font buildSingle(FontConfig config, FontSource source, String path) {
      if (path == null || path.isBlank()) {
         return null;
      }
      String key = source.name().toLowerCase(Locale.ROOT) + "|" + path + "|" + config.getSize()
         + "|" + config.getOversample() + "|" + config.getShiftX() + "|" + config.getShiftY();
      synchronized (SubtitleFonts.class) {
         SubtitleFonts.Holder holder = CACHE.get(key);
         if (holder != null) {
            return holder.font;
         }
         if (FAILED.contains(key)) {
            return null;
         }
      }

      try {
         byte[] data = readBytes(source, path);
         if (data == null || data.length < 16) {
            return markFailed(key);
         }
         GlyphProvider provider = makeProvider(data, config.getSize(), config.getOversample(), config.getShiftX(), config.getShiftY());
         if (provider == null) {
            return markFailed(key);
         }
         SubtitleFonts.Holder created = assemble(List.of(provider), key, config.getSize());
         synchronized (SubtitleFonts.class) {
            CACHE.put(key, created);
         }
         return created.font;
      } catch (Throwable t) {
         CinematicSubtitles.LOGGER.warn("[SubtitleFonts] Failed to load font '{}' ({}), fallback to native", new Object[]{path, source, t});
         return markFailed(key);
      }
   }

   private static Font markFailed(String key) {
      synchronized (SubtitleFonts.class) {
         FAILED.add(key);
      }
      return null;
   }

   /** v1.0.3：用 provider 列表组装 FontSet + Font（原版机制：provider 顺序即逐字形优先级）。 */
   private static SubtitleFonts.Holder assemble(List<GlyphProvider> providers, String key, int size) {
      ResourceLocation fontSetId = new ResourceLocation("cinematic_subtitles", "subtitle/" + Integer.toHexString(Math.abs(key.hashCode())));
      FontSet fontSet = new FontSet(Minecraft.getInstance().getTextureManager(), fontSetId);
      fontSet.reload(providers);
      Font font = new Font(id -> fontSet, false);
      return new SubtitleFonts.Holder(font);
   }

   /** v1.0.3：单文件 → TrueTypeGlyphProvider（stb 解析失败返回 null）。 */
   private static GlyphProvider makeProvider(byte[] data, int size, float oversample, float shiftX, float shiftY) {
      try {
         ByteBuffer buffer = ByteBuffer.allocateDirect(data.length).order(ByteOrder.nativeOrder());
         buffer.put(data);
         buffer.flip();
         STBTTFontinfo info = STBTTFontinfo.create();
         if (!STBTruetype.stbtt_InitFont(info, buffer)) {
            throw new IllegalStateException("stbtt_InitFont failed (not ttf/otf?)");
         }
         float clamped = FontConfig.clampOversample(oversample);
         // 注意：构造器第 6 参是"版面 size"（内部乘 oversample 光栅化）；shift 为 GUI 像素（内部乘 oversample）。
         return new TrueTypeGlyphProvider(buffer, info, clamped, shiftX, shiftY, Math.max(4, size), "");
      } catch (Throwable t) {
         CinematicSubtitles.LOGGER.warn("[SubtitleFonts] Glyph provider creation failed: {}", t.toString());
         return null;
      }
   }

   private static String chainKey(FontConfig config) {
      return config.getSource().name().toLowerCase(Locale.ROOT) + "|" + config.getPath() + "|" + config.getSize()
         + "|" + config.getOversample() + "|" + config.getShiftX() + "|" + config.getShiftY()
         + "|" + config.getFallbackBuiltin() + "|" + String.join(">", config.getFallbackExternal());
   }

   // ------------------------------------------------------------------
   // v1.0.3：原生字体 provider 委托（反射，类型匹配，不依赖 SRG 字段名）
   // ------------------------------------------------------------------

   /**
    * 反射拿到游戏原生字体（{@code minecraft:default}）的 GlyphProvider 列表。
    * 路径：Font 的 Function 字段 → apply(default) → FontSet 的 List&lt;GlyphProvider&gt; 字段。
    * 失败返回 null（静默降级，不影响自定义字体链）。
    */
   private static List<GlyphProvider> nativeProviders() {
      if (nativeProbed) {
         return nativeProviders;
      }
      synchronized (SubtitleFonts.class) {
         if (nativeProbed) {
            return nativeProviders;
         }
         try {
            Font nativeFont = Minecraft.getInstance().font;
            Field fn = findFieldByType(Font.class, java.util.function.Function.class);
            Field fl = null;
            Object fontSet = null;
            if (fn != null && nativeFont != null) {
               fn.setAccessible(true);
               @SuppressWarnings("unchecked")
               java.util.function.Function<Object, Object> setFn = (java.util.function.Function) fn.get(nativeFont);
               fontSet = setFn.apply(new ResourceLocation("minecraft", "default"));
               if (fontSet != null) {
                  fl = findProviderListField(fontSet.getClass());
               }
            }
            if (fl != null && fontSet != null) {
               fl.setAccessible(true);
               List<?> raw = (List<?>) fl.get(fontSet);
               List<GlyphProvider> list = new ArrayList<>();
               for (Object o : raw) {
                  if (o instanceof GlyphProvider provider) {
                     list.add(provider);
                  }
               }
               nativeProviders = list.isEmpty() ? null : list;
            } else {
               nativeProviders = null;
            }
         } catch (Throwable t) {
            CinematicSubtitles.LOGGER.debug("[SubtitleFonts] Native font provider probe failed: {}", t.toString());
            nativeProviders = null;
         }
         nativeProbed = true;
         return nativeProviders;
      }
   }

   /** 在类里找第一个类型可赋值给 expected 的字段（SRG 名无关）。 */
   private static Field findFieldByType(Class<?> owner, Class<?> expected) {
      for (Field f : owner.getDeclaredFields()) {
         if (expected.isAssignableFrom(f.getType())) {
            return f;
         }
      }
      return null;
   }

   /** FontSet 里有两个 List 字段（providers / textures）——按泛型实参是 GlyphProvider 区分。 */
   private static Field findProviderListField(Class<?> owner) {
      for (Field f : owner.getDeclaredFields()) {
         if (!List.class.isAssignableFrom(f.getType())) {
            continue;
         }
         Type generic = f.getGenericType();
         if (generic instanceof ParameterizedType pt) {
            Type arg = pt.getActualTypeArguments().length > 0 ? pt.getActualTypeArguments()[0] : null;
            if (arg instanceof Class<?> c && GlyphProvider.class.isAssignableFrom(c)) {
               return f;
            }
         }
      }
      return null;
   }

   /**
    * v1.0.3：原生字体委托 provider——把游戏原生字体的 provider 列表包装成链上的一级。
    * 每个字形按原生顺序取第一个非 null 结果；原生纹理照常由原版 bake 流程进我们的图集。
    */
   private static final class NativeDelegateProvider implements GlyphProvider {
      private final List<GlyphProvider> delegate;

      NativeDelegateProvider(List<GlyphProvider> delegate) {
         this.delegate = delegate;
      }

      @Override
      public GlyphInfo getGlyph(int codepoint) {
         for (GlyphProvider provider : this.delegate) {
            try {
               GlyphInfo info = provider.getGlyph(codepoint);
               if (info != null) {
                  return info;
               }
            } catch (Throwable ignored) {
               // 资源重载后原生 provider 可能已被原版关闭：跳过该级
            }
         }
         return null;
      }

      @Override
      public IntSet getSupportedGlyphs() {
         IntOpenHashSet set = new IntOpenHashSet();
         for (GlyphProvider provider : this.delegate) {
            try {
               set.addAll(provider.getSupportedGlyphs());
            } catch (Throwable ignored) {
               // 同上
            }
         }
         return set;
      }

      @Override
      public void close() {
         // 原生 provider 的生命周期归 FontManager 管，这里绝不关闭。
      }
   }

   private static byte[] readBytes(FontSource source, String path) throws Exception {
      if (source == FontSource.EXTERNAL) {
         Path resolved = Path.of(path);
         if (!resolved.isAbsolute()) {
            Path inConfig = StyleConfigLoader.fontsDir().resolve(path);
            if (Files.exists(inConfig)) {
               resolved = inConfig;
            } else {
               resolved = FMLPaths.GAMEDIR.get().resolve(path);
            }
         }

         return !Files.exists(resolved) ? null : Files.readAllBytes(resolved);
      } else {
         ResourceLocation location = toResourceLocation(path);
         Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
         if (resource.isEmpty()) {
            return null;
         } else {
            byte[] var5;
            try (InputStream is = resource.get().open()) {
               var5 = is.readAllBytes();
            }

            return var5;
         }
      }
   }

   private static ResourceLocation toResourceLocation(String path) {
      String cleaned = path.replace('\\', '/');
      if (cleaned.startsWith("assets/")) {
         cleaned = cleaned.substring("assets/".length());
      }

      if (cleaned.contains(":")) {
         String[] parts = cleaned.split(":", 2);
         return new ResourceLocation(parts[0], parts[1]);
      } else {
         return !cleaned.startsWith("fonts/") && !cleaned.startsWith("font/")
            ? new ResourceLocation("cinematic_subtitles", "fonts/" + cleaned)
            : new ResourceLocation("cinematic_subtitles", cleaned);
      }
   }

   private static final class Holder {
      final Font font;

      Holder(Font font) {
         this.font = font;
      }
   }
}
