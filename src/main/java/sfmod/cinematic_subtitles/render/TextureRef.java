package sfmod.cinematic_subtitles.render;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import sfmod.cinematic_subtitles.CinematicSubtitles;

public final class TextureRef {
   private static final Map<String, TextureRef> CACHE = new HashMap<>();
   private final ResourceLocation location;
   private final int width;
   private final int height;
   private final boolean valid;

   private TextureRef(ResourceLocation location, int width, int height, boolean valid) {
      this.location = location;
      this.width = width;
      this.height = height;
      this.valid = valid;
   }

   public ResourceLocation getLocation() {
      return this.location;
   }

   public int getWidth() {
      return this.width;
   }

   public int getHeight() {
      return this.height;
   }

   public boolean isValid() {
      return this.valid;
   }

   public static TextureRef resolve(String path) {
      if (path != null && !path.isBlank()) {
         TextureRef cached = CACHE.get(path);
         if (cached != null) {
            return cached;
         } else {
            TextureRef result = load(path);
            CACHE.put(path, result);
            return result;
         }
      } else {
         return invalid();
      }
   }

   public static void clearCache() {
      CACHE.clear();
   }

   private static TextureRef invalid() {
      return new TextureRef(null, 0, 0, false);
   }

   private static TextureRef load(String path) {
      ResourceLocation location = toResourceLocation(path);

      try {
         Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
         if (resource.isEmpty()) {
            CinematicSubtitles.LOGGER.debug("[TextureRef] Image not found: {}", path);
            return new TextureRef(location, 0, 0, false);
         } else {
            TextureRef var12;
            try (
               InputStream is = resource.get().open();
               DataInputStream data = new DataInputStream(is);
            ) {
               int[] size = readPngSize(data);
               if (size == null) {
                  return new TextureRef(location, 0, 0, false);
               }

               var12 = new TextureRef(location, size[0], size[1], true);
            }

            return var12;
         }
      } catch (Exception var11) {
         CinematicSubtitles.LOGGER.debug("[TextureRef] Failed to read image size: {}", path, var11);
         return new TextureRef(location, 0, 0, false);
      }
   }

   private static int[] readPngSize(DataInputStream in) throws Exception {
      byte[] signature = new byte[8];
      in.readFully(signature);
      if ((signature[0] & 255) == 137 && signature[1] == 80 && signature[2] == 78 && signature[3] == 71) {
         in.skipBytes(4);
         byte[] type = new byte[4];
         in.readFully(type);
         if (type[0] == 73 && type[1] == 72 && type[2] == 68 && type[3] == 82) {
            int width = in.readInt();
            int height = in.readInt();
            return new int[]{width, height};
         } else {
            return null;
         }
      } else {
         return null;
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
         return cleaned.startsWith("textures/")
            ? new ResourceLocation("cinematic_subtitles", cleaned)
            : new ResourceLocation("cinematic_subtitles", "textures/" + cleaned);
      }
   }
}
