package sfmod.cinematic_subtitles.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import sfmod.cinematic_subtitles.CinematicSubtitles;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.CreditsGroup;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;

public final class CreditsRemoteLoader {
   private static final Set<String> LOADED = ConcurrentHashMap.newKeySet();
   private static final Set<String> IN_FLIGHT = ConcurrentHashMap.newKeySet();

   private CreditsRemoteLoader() {
   }

   public static void ensureLoaded(CreditsConfig credits) {
      if (credits != null && credits.isRemoteEnabled() && !credits.getRemoteUrl().isBlank()) {
         String key = credits.getRemoteUrl() + "|" + credits.getRemoteCacheTtl();
         if (!LOADED.contains(key) && IN_FLIGHT.add(key)) {
            Thread thread = new Thread(() -> {
               label37: {
                  try {
                     List<CreditsGroup> groups = fetch(credits.getRemoteUrl());
                     if (groups.isEmpty()) {
                        break label37;
                     }

                     credits.setGroups(groups);
                     LOADED.add(key);
                     CinematicSubtitles.LOGGER.info("[Credits] Loaded {} remote group(s) from {}", groups.size(), credits.getRemoteUrl());
                  } catch (Exception var6) {
                     CinematicSubtitles.LOGGER.warn("[Credits] Remote fetch failed: {} ({})", credits.getRemoteUrl(), var6.toString());
                     break label37;
                  } finally {
                     IN_FLIGHT.remove(key);
                  }

                  return;
               }

               loadFallback(credits);
            }, "CinematicSubtitles-CreditsFetch");
            thread.setDaemon(true);
            thread.start();
         }
      }
   }

   private static void loadFallback(CreditsConfig credits) {
      String fallback = credits.getRemoteFallbackFile();
      if (!fallback.isBlank()) {
         try {
            Path path = Path.of(fallback);
            if (!path.isAbsolute()) {
               Path inConfig = StyleConfigLoader.configRoot().resolve(fallback);
               path = Files.exists(inConfig) ? inConfig : Path.of(fallback);
            }

            if (!Files.exists(path)) {
               CinematicSubtitles.LOGGER.warn("[Credits] Fallback file not found: {}", path);
               return;
            }

            List<CreditsGroup> groups = parseGroups(Files.readString(path, StandardCharsets.UTF_8));
            if (!groups.isEmpty()) {
               credits.setGroups(groups);
               CinematicSubtitles.LOGGER.info("[Credits] Loaded fallback credits from {}", path);
            }
         } catch (Exception var4) {
            CinematicSubtitles.LOGGER.warn("[Credits] Fallback loading failed", var4);
         }
      }
   }

   private static List<CreditsGroup> fetch(String url) throws Exception {
      HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5L)).followRedirects(Redirect.NORMAL).build();
      HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8L)).header("Accept", "application/json").GET().build();
      HttpResponse<String> response = client.send(request, BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (response.statusCode() != 200) {
         throw new IllegalStateException("HTTP " + response.statusCode());
      } else {
         return parseGroups(response.body());
      }
   }

   public static List<CreditsGroup> parseGroups(String json) {
      List<CreditsGroup> groups = new ArrayList<>();
      JsonElement root = JsonParser.parseString(json);
      JsonArray array = null;
      if (root.isJsonArray()) {
         array = root.getAsJsonArray();
      } else if (root.isJsonObject()) {
         JsonObject object = root.getAsJsonObject();
         JsonElement element = object.get("groups");
         if (element != null && element.isJsonArray()) {
            array = element.getAsJsonArray();
         }
      }

      if (array == null) {
         return groups;
      } else {
         for (JsonElement el : array) {
            if (el.isJsonObject()) {
               JsonObject o = el.getAsJsonObject();
               CreditsGroup group = new CreditsGroup();
               group.setTitle(StyleConfigLoader.string(o, "title", ""));
               // v0.2.3：远程 JSON 与本地 credits 配置保持同一套 members / image 语法
               JsonElement members = o.get("members");
               if (members != null && members.isJsonArray()) {
                  for (JsonElement member : members.getAsJsonArray()) {
                     if (member.isJsonPrimitive()) {
                        group.addMember(member.getAsString(), null);
                     } else if (member.isJsonObject()) {
                        JsonObject mo = member.getAsJsonObject();
                        JsonObject imageObj = StyleConfigLoader.object(mo, "image");
                        group.addMember(
                           StyleConfigLoader.string(mo, "text", ""),
                           imageObj == null ? null : StyleConfigLoader.parseInlineImage(imageObj)
                        );
                     }
                  }
               }

               JsonElement imageArray = o.get("images");
               if (imageArray != null && imageArray.isJsonArray()) {
                  JsonArray arr = imageArray.getAsJsonArray();
                  for (int k = 0; k < arr.size() && k < group.getImages().size(); k++) {
                     JsonElement imageEl = arr.get(k);
                     if (imageEl.isJsonObject()) {
                        group.getImages().set(k, StyleConfigLoader.parseInlineImage(imageEl.getAsJsonObject()));
                     } else if (imageEl.isJsonPrimitive() && !imageEl.getAsString().isBlank()) {
                        InlineImage image = new InlineImage();
                        image.setPath(imageEl.getAsString());
                        group.getImages().set(k, image);
                     }
                  }
               }

               JsonObject override = StyleConfigLoader.object(o, "body_style_override");
               if (override != null) {
                  group.setBodyStyleOverride(StyleConfigLoader.parseStyle(override, "credits_body"));
               }

               groups.add(group);
            }
         }

         return groups;
      }
   }
}
