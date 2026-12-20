package sfmod.cinematic_subtitles.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraftforge.fml.loading.FMLPaths;
import sfmod.cinematic_subtitles.CinematicSubtitles;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;

/**
 * Credits 行内图片 / 背景 / 浮层共用的贴图源。
 *
 * <p>v0.2.3 新增。原来的 {@link TextureRef} 只会从 MC 资源包里读一个 PNG 头拿尺寸，
 * 既不支持外部文件，也不支持 GIF。这里统一改成「读字节 → JDK 解码 → 逐帧注册到
 * TextureManager」的一条路径：</p>
 *
 * <ul>
 *   <li><b>图片来源</b>：绝对路径、{@code config/cinematic_subtitles/} 下的相对路径、
 *       {@code config/cinematic_subtitles/images/}、游戏目录相对路径，
 *       最后回落到 MC 资源包（{@code namespace:path} 或本 mod 的 {@code textures/}）；</li>
 *   <li><b>格式</b>：任何 ImageIO 能读的静态图（PNG / JPG / BMP / WEBP…）以及 GIF 动图；</li>
 *   <li><b>GIF</b>：每一帧合成成完整画面后各自注册成一张 {@link DynamicTexture}，
 *       渲染时按字幕已显示时间取帧，支持配置固定 fps 覆盖；</li>
 *   <li><b>缓存</b>：按路径缓存，{@link #clearCache()} 会释放 GL 纹理，供重载配置时调用。</li>
 * </ul>
 */
public final class ImageTexture {
   private static final Map<String, ImageTexture> CACHE = new HashMap<>();

   private final List<ResourceLocation> locations;
   private final List<DynamicTexture> textures;
   private final int[] delaysMs;
   private final int width;
   private final int height;
   private final boolean valid;
   private final boolean animated;

   private ImageTexture(List<ResourceLocation> locations, List<DynamicTexture> textures,
                        int[] delaysMs, int width, int height, boolean valid) {
      this.locations = locations;
      this.textures = textures;
      this.delaysMs = delaysMs;
      this.width = width;
      this.height = height;
      this.valid = valid;
      this.animated = locations.size() > 1;
   }

   public static synchronized ImageTexture resolve(String path) {
      return resolve(path, InlineImage.Source.AUTO);
   }

   /**
    * v0.2.4：按显式来源解析图片，供 {@code {img:file:...}} / {@code {img:resource:...}} 使用。
    * {@link InlineImage.Source#FILE} 只查外部文件、{@link InlineImage.Source#RESOURCE}
    * 只查 MC 资源包，{@link InlineImage.Source#AUTO} 保持「文件优先、资源回落」的旧行为。
    */
   public static synchronized ImageTexture resolve(String path, InlineImage.Source source) {
      if (path == null || path.isBlank()) {
         return invalid();
      }
      InlineImage.Source src = source == null ? InlineImage.Source.AUTO : source;
      String key = src.name() + "|" + path;
      ImageTexture cached = CACHE.get(key);
      if (cached != null) {
         return cached;
      }
      ImageTexture created = load(path, src);
      CACHE.put(key, created);
      return created;
   }

   /** 供 CreditsLayout 查询源图尺寸；不可用时返回 {0,0}。 */
   public static int[] sizeOf(String path) {
      return sizeOf(path, InlineImage.Source.AUTO);
   }

   public static int[] sizeOf(String path, InlineImage.Source source) {
      ImageTexture t = resolve(path, source);
      return t.isValid() ? new int[]{t.width(), t.height()} : new int[]{0, 0};
   }

   public boolean isValid() {
      return this.valid && !this.locations.isEmpty();
   }

   public boolean isAnimated() {
      return this.animated;
   }

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   /** 按已显示时间取当前帧；静态图恒返回第 0 帧。 */
   public ResourceLocation frameAt(double elapsedSeconds, double fpsOverride) {
      if (!this.isValid()) {
         return null;
      }
      if (!this.animated) {
         return this.locations.get(0);
      }
      int index = GifFrames.frameIndexAt(this.delaysMs, elapsedSeconds, fpsOverride);
      index = Math.max(0, Math.min(this.locations.size() - 1, index));
      return this.locations.get(index);
   }

   public static synchronized void clearCache() {
      try {
         Minecraft mc = Minecraft.getInstance();
         for (ImageTexture t : CACHE.values()) {
            for (int i = 0; i < t.locations.size(); i++) {
               try {
                  mc.getTextureManager().release(t.locations.get(i));
               } catch (Exception ignored) {
                  // 纹理管理器可能已随资源重载清理
               }
            }
            for (DynamicTexture texture : t.textures) {
               try {
                  texture.close();
               } catch (Exception ignored) {
                  // ignore
               }
            }
         }
      } catch (Throwable e) {
         // 服务端调用 reloadStyles() 时 Minecraft 客户端类可能不存在，忽略即可（贴图缓存本来就为空）
         CinematicSubtitles.LOGGER.debug("[ImageTexture] Cache clear skipped: {}", e.toString());
      }
      CACHE.clear();
   }

   private static ImageTexture invalid() {
      return new ImageTexture(List.of(), List.of(), new int[0], 0, 0, false);
   }

   private static ImageTexture load(String path, InlineImage.Source source) {
      byte[] data;
      try {
         data = readBytes(path, source);
      } catch (Exception e) {
         CinematicSubtitles.LOGGER.warn("[ImageTexture] Failed to read image '{}': {}", path, e.toString());
         return invalid();
      }
      if (data == null || data.length == 0) {
         CinematicSubtitles.LOGGER.debug("[ImageTexture] Image not found: {}", path);
         return invalid();
      }

      GifFrames.Result decoded;
      try {
         decoded = GifFrames.decode(data);
      } catch (Exception e) {
         CinematicSubtitles.LOGGER.warn("[ImageTexture] Cannot decode image '{}': {}", path, e.toString());
         return invalid();
      }
      if (decoded.frames.isEmpty()) {
         return invalid();
      }

      String key = Integer.toHexString(Math.abs(path.hashCode()));
      List<ResourceLocation> locations = new ArrayList<>(decoded.frames.size());
      List<DynamicTexture> textures = new ArrayList<>(decoded.frames.size());
      try {
         for (int i = 0; i < decoded.frames.size(); i++) {
            NativeImage nativeImage = toNativeImage(decoded.frames.get(i));
            DynamicTexture texture = new DynamicTexture(nativeImage);
            ResourceLocation location = new ResourceLocation(
               "cinematic_subtitles", "dynamic/" + key + "/" + i
            );
            Minecraft.getInstance().getTextureManager().register(location, texture);
            locations.add(location);
            textures.add(texture);
         }
      } catch (Exception e) {
         CinematicSubtitles.LOGGER.warn("[ImageTexture] Failed to upload frames of '{}': {}", path, e.toString());
         // 已上传的部分释放掉，避免残留
         for (ResourceLocation loc : locations) {
            try {
               Minecraft.getInstance().getTextureManager().release(loc);
            } catch (Exception ignored) {
               // ignore
            }
         }
         for (DynamicTexture texture : textures) {
            try {
               texture.close();
            } catch (Exception ignored) {
               // ignore
            }
         }
         return invalid();
      }

      CinematicSubtitles.LOGGER.info(
         "[ImageTexture] Loaded '{}' {}x{} ({} frame(s))", path, decoded.width, decoded.height, decoded.frames.size()
      );
      return new ImageTexture(locations, textures, decoded.delaysMs, decoded.width, decoded.height, true);
   }

   /** BufferedImage -> PNG bytes -> NativeImage.read，避免手动处理 ABGR 像素格式。 */
   private static NativeImage toNativeImage(BufferedImage img) throws Exception {
      ByteArrayOutputStream bos = new ByteArrayOutputStream();
      ImageIO.write(img, "png", bos);
      try (InputStream is = new ByteArrayInputStream(bos.toByteArray())) {
         return NativeImage.read(is);
      }
   }

   private static byte[] readBytes(String path, InlineImage.Source source) throws Exception {
      String cleaned = path.replace('\\', '/');
      if (source != InlineImage.Source.RESOURCE) {
         byte[] fromFile = readFileBytes(cleaned);
         if (fromFile != null) {
            return fromFile;
         }
         // 显式 file: 不允许偷偷回落到资源包，避免同名歧义
         if (source == InlineImage.Source.FILE) {
            return null;
         }
      }
      return readResourceBytes(cleaned);
   }

   private static byte[] readFileBytes(String cleaned) throws Exception {
      Path file = Path.of(cleaned);
      if (!file.isAbsolute()) {
         Path inConfig = StyleConfigLoader.configRoot().resolve(cleaned);
         Path inImages = StyleConfigLoader.configRoot().resolve("images").resolve(cleaned);
         if (Files.isRegularFile(inConfig)) {
            file = inConfig;
         } else if (Files.isRegularFile(inImages)) {
            file = inImages;
         } else {
            file = FMLPaths.GAMEDIR.get().resolve(cleaned);
         }
      }
      return Files.isRegularFile(file) ? Files.readAllBytes(file) : null;
   }

   private static byte[] readResourceBytes(String cleaned) throws Exception {
      ResourceLocation loc = toResourceLocation(cleaned);
      Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(loc);
      if (resource.isPresent()) {
         try (InputStream is = resource.get().open()) {
            return is.readAllBytes();
         }
      }
      return null;
   }

   private static ResourceLocation toResourceLocation(String path) {
      String cleaned = path.replace('\\', '/');
      if (cleaned.startsWith("assets/")) {
         cleaned = cleaned.substring("assets/".length());
      }
      if (cleaned.contains(":")) {
         String[] parts = cleaned.split(":", 2);
         return new ResourceLocation(parts[0].toLowerCase(Locale.ROOT), parts[1]);
      }
      return cleaned.startsWith("textures/")
         ? new ResourceLocation("cinematic_subtitles", cleaned)
         : new ResourceLocation("cinematic_subtitles", "textures/" + cleaned);
   }
}
