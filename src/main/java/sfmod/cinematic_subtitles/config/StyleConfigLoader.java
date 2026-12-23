package sfmod.cinematic_subtitles.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StyleConfigLoader {
   private static final Logger LOGGER = LoggerFactory.getLogger("CinematicSubtitles/Config");
   public static final String MOD_CONFIG_DIR = "cinematic_subtitles";
   private static final String[] DEFAULT_STYLES = new String[]{
      "lyric_cn", "lyric_en", "dialogue", "narrator", "system", "credits",
      "idle_shake", "idle_blink", "idle_shimmer",
      "keyframes_demo", "particle_glow_demo", "credits_nested",
      "glow_gradient_demo"
   };
   private static final String[] DEFAULT_TABLES = new String[]{
      "demo_lyric.lrc", "demo_dialogue.srt", "demo_bilingual.json", "demo_inline_colors.json",
      "demo_styles.sfst", "demo_mc_format.sfst", "demo_inline_images.sfst", "demo_cg.sfst",
      "demo_keyframes.sfst",
      // v0.2.6：{lang:} 本地化 / LRC 结束时间轴演示
      "demo_lang.sfst", "demo_lang.json", "demo_lang_keys.json", "demo_lrc_range.lrc",
      // v1.0.0：全新对象块格式 .sfst 演示
      "demo_v1.sfst"
   };
   /** v0.2.6：分组示例（同一个 id 共存 4 种格式 + root.json 指定首选格式）。 */
   private static final String[] DEFAULT_GROUP_FILES = new String[]{
      "demo_pack/root.json",
      "demo_pack/intro.srt",
      "demo_pack/intro.sfst",
      "demo_pack/intro.lrc",
      "demo_pack/intro.json"
   };
   private static final String GLOBAL_COLOR_TAGS = "color_tags.json";
   private static final String PLAYER_PREFERENCES = "subtitle_preferences.json";

   private StyleConfigLoader() {
   }

   public static Path configRoot() {
      return FMLPaths.CONFIGDIR.get().resolve("cinematic_subtitles");
   }

   public static Path stylesDir() {
      return configRoot().resolve("styles");
   }

   /** v1.0.0：独立动画方案目录（复数 {@code animations}，与 {@link #stylesDir()} 对应）。 */
   public static Path animationDir() {
      return configRoot().resolve("animations");
   }

   /** v1.0.1：独立装饰特效目录（复数 {@code decorations}）。 */
   public static Path decorationsDir() {
      return configRoot().resolve("decorations");
   }

   /** v1.0.2：字体特效目录（复数 {@code fontfx}，与 styles/animations/decorations 并列）。 */
   public static Path fontfxDir() {
      return configRoot().resolve("fontfx");
   }

   public static Path subtitlesDir() {
      return configRoot().resolve("subtitles");
   }

   public static Path fontsDir() {
      return configRoot().resolve("fonts");
   }

   public static Path exportsDir() {
      return FMLPaths.GAMEDIR.get().resolve("subtitle_exports");
   }

   public static void bootstrap() {
      try {
         Files.createDirectories(stylesDir());
         Files.createDirectories(animationDir());
         Files.createDirectories(decorationsDir());
         Files.createDirectories(fontfxDir());
         Files.createDirectories(subtitlesDir());
         Files.createDirectories(fontsDir());
         Files.createDirectories(exportsDir());
      } catch (IOException var6) {
         LOGGER.error("Failed to create config directories", var6);
         return;
      }

      for (String name : DEFAULT_STYLES) {
         Path target = stylesDir().resolve(name + ".json");
         if (!Files.exists(target)) {
            String resource = "/assets/cinematic_subtitles/default_styles/" + name + ".json";
            releaseResource(resource, target);
         }
      }

      for (String namex : DEFAULT_TABLES) {
         Path target = subtitlesDir().resolve(namex);
         if (!Files.exists(target)) {
            releaseResource("/assets/cinematic_subtitles/default_subtitles/" + namex, target);
         }
      }

      // v0.2.6：释放分组示例（多格式共存 + root.json）；分组是子目录，需要先建目录
      for (String relative : DEFAULT_GROUP_FILES) {
         Path target = subtitlesDir().resolve(relative);
         if (!Files.exists(target)) {
            try {
               Files.createDirectories(target.getParent());
            } catch (IOException ignored) {
               // releaseResource 会再报一次，这里不中断其它资源的释放
            }
            releaseResource("/assets/cinematic_subtitles/default_subtitles/" + relative, target);
         }
      }

      // v0.2.6：玩家可编辑的「每条字幕首选格式」模板
      Path playerPrefs = configRoot().resolve(PLAYER_PREFERENCES);
      if (!Files.exists(playerPrefs)) {
         releaseResource("/assets/cinematic_subtitles/" + PLAYER_PREFERENCES, playerPrefs);
      }

      // 释放全局颜色标签表模板（用户可在 config 目录里自行增删标签）
      Path globalTags = configRoot().resolve(GLOBAL_COLOR_TAGS);
      if (!Files.exists(globalTags)) {
         releaseResource("/assets/cinematic_subtitles/" + GLOBAL_COLOR_TAGS, globalTags);
      }
   }

   private static void releaseResource(String resource, Path target) {
      try {
         try (InputStream is = StyleConfigLoader.class.getResourceAsStream(resource)) {
            if (is != null) {
               Files.write(target, is.readAllBytes());
               return;
            }

            LOGGER.warn("Bundled resource is missing: {}", resource);
         }
      } catch (IOException var7) {
         LOGGER.warn("Failed to release bundled resource '{}'", resource, var7);
      }
   }

   /**
    * 读取 config/cinematic_subtitles/color_tags.json，注册全局颜色标签。
    * 文件形如：{ "time": "#00662c", "name": "#FFD700" }
    */
   public static void loadGlobalColorTags() {
      Path file = configRoot().resolve(GLOBAL_COLOR_TAGS);
      if (!Files.exists(file)) {
         return;
      }

      try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
         JsonElement root = JsonParser.parseReader(reader);
         if (root == null || !root.isJsonObject()) {
            LOGGER.warn("Global color tags file is not a JSON object: {}", file);
            return;
         }

         for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
            if (e.getValue() != null && e.getValue().isJsonPrimitive()) {
               ColorTagRegistry.register(e.getKey(), e.getValue().getAsString());
            }
         }
         LOGGER.info("Loaded {} global color tag(s) from {}", ColorTagRegistry.size(), file);
      } catch (Exception var6) {
         LOGGER.error("Failed to load global color tags {}", file, var6);
      }
   }

   public static int reload() {
      SubtitleTypeRegistry.clear();
      ColorTagRegistry.clear();
      bootstrap();
      loadGlobalColorTags();
      int count = 0;

      // 从 styles/ 目录加载（早期既有目录，v1.0.0 起样式导出也统一写回此处）。
      if (Files.isDirectory(stylesDir())) {
         try (Stream<Path> files = Files.list(stylesDir())) {
            for (Path file : files.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json")).toList()) {
               if (loadFile(file) != null) {
                  count++;
               }
            }
         } catch (IOException var6) {
            LOGGER.error("Failed to list style directory {}", stylesDir(), var6);
         }
      }

      // v1.0.0：一并加载独立动画方案（animations/ 目录）
      AnimationPresetLoader.loadAll();
      // v1.0.1：一并加载独立装饰特效（decorations/ 目录，含默认文件释放）
      DecorationLoader.reload();
      // v1.0.2：一并加载字体特效（fontfx/ 目录，含内置预设注册）
      sfmod.cinematic_subtitles.fontfx.FontFxLoader.reload();
      // v1.0.2：Unbound 摄像机画面桥（软依赖，未安装则跳过）
      sfmod.cinematic_subtitles.client.UnboundScreens.init();

      if (count == 0) {
         LOGGER.warn("No subtitle style loaded, built-in fallbacks will be used");
      } else {
         LOGGER.info("Loaded {} subtitle style(s) from {}", count, stylesDir());
      }

      return count;
   }

   public static SubtitleStyleConfig loadFile(Path file) {
      try {
         SubtitleStyleConfig var4;
         try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonObject()) {
               LOGGER.warn("Style file is not a JSON object: {}", file);
               return null;
            }

            SubtitleStyleConfig style = parseStyle(root.getAsJsonObject(), stripExtension(file.getFileName().toString()));
            SubtitleTypeRegistry.register(style);
            var4 = style;
         }

         return var4;
      } catch (Exception var7) {
         LOGGER.error("Failed to load style file {}", file, var7);
         return null;
      }
   }

   public static SubtitleStyleConfig parseStyle(JsonObject o, String fallbackType) {
      SubtitleStyleConfig style = new SubtitleStyleConfig();
      style.setType(string(o, "type", fallbackType));
      JsonObject font = object(o, "font");
      if (font != null) {
         FontConfig f = style.getFont();
         f.setSource(parseFontSource(string(font, "source", "game_native")));
         f.setPath(string(font, "path", ""));
         f.setFallbackBuiltin(string(font, "fallback_builtin", ""));
         f.setSize(integer(font, "size", f.getSize()));
         f.setColor(string(font, "color", f.getColor()));
         f.setOutlineColor(string(font, "outline_color", f.getOutlineColor()));
         f.setOutlineWidth(integer(font, "outline_width", f.getOutlineWidth()));
         f.setGlow(bool(font, "glow", f.isGlow()));
         f.setGlowColor(string(font, "glow_color", f.getGlowColor()));
         f.setGlowRadius(integer(font, "glow_radius", f.getGlowRadius()));
         f.setShadow(bool(font, "shadow", f.isShadow()));
         // v0.2.7 隐藏开关：old_glow:true 或 glow_mode:"old" 走旧版重影（供回归测试）
         f.setOldGlow(oldGlowFlag(font));
         // v1.0.3 字体三项：oversample 高清化 / fallback_external 缺字回退链 / shift 精调
         f.setOversample(fnum(font, "oversample", f.getOversample()));
         f.setShiftX(fnum(font, "shift_x", f.getShiftX()));
         f.setShiftY(fnum(font, "shift_y", f.getShiftY()));
         JsonElement fbExt = font.get("fallback_external");
         if (fbExt != null && fbExt.isJsonArray()) {
            java.util.List<String> chain = new java.util.ArrayList<>();
            for (JsonElement e : fbExt.getAsJsonArray()) {
               if (e != null && e.isJsonPrimitive() && !e.getAsString().isBlank()) {
                  chain.add(e.getAsString().trim());
               }
            }
            f.setFallbackExternal(chain);
         } else {
            String singleFb = string(font, "fallback_external", "");
            if (!singleFb.isBlank()) {
               f.setFallbackExternal(java.util.Arrays.stream(singleFb.split("[,;，；]")).map(String::trim).toList());
            }
         }
      }

      JsonObject layout = object(o, "layout");
      if (layout != null) {
         LayoutConfig l = style.getLayout();
         l.setMode(LayoutMode.from(string(layout, "mode", "horizontal"), l.getMode()));
         l.setAnchor(Anchor.from(string(layout, "anchor", "bottom_center"), l.getAnchor()));
         l.setOffsetX(integer(layout, "offset_x", l.getOffsetX()));
         l.setOffsetY(integer(layout, "offset_y", l.getOffsetY()));
         l.setLineSpacing(integer(layout, "line_spacing", l.getLineSpacing()));
         l.setCharSpacing(integer(layout, "char_spacing", l.getCharSpacing()));
      }

      JsonObject entry = object(o, "entry_animation");
      if (entry != null) {
         parseAnimation(entry, style.getEntryAnimation());
      }

      JsonObject exit = object(o, "exit_animation");
      if (exit != null) {
         parseAnimation(exit, style.getExitAnimation());
      }

      // v0.2.3：显示时常驻动画（每个 type 独立配置）
      JsonObject idle = object(o, "idle_animation");
      if (idle != null) {
         style.setIdleAnimation(parseIdleAnimation(idle));
      }

      // v0.2.5：关键帧 / 粒子 / 自定义发光特效
      JsonArray styleKeyframes = array(o, "keyframes");
      if (styleKeyframes != null) {
         style.setKeyframes(parseKeyframes(styleKeyframes));
      }
      JsonObject styleParticles = object(o, "particles");
      if (styleParticles != null) {
         style.setParticles(parseParticles(styleParticles));
      }
      JsonObject styleGlow = object(o, "glow_effect");
      if (styleGlow != null) {
         style.setGlowEffect(parseGlowEffect(styleGlow));
      }

      style.setPerLineDuration(integer(o, "per_line_duration", style.getPerLineDuration()));
      style.setLanguage(string(o, "language", ""));
      style.setInterruptMode(SubtitleStyleConfig.InterruptMode.from(string(o, "interrupt_mode", "fade_out"), SubtitleStyleConfig.InterruptMode.FADE_OUT));

      // 样式私有的颜色标签：{ "color_tags": { "time": "#00662c", "name": "#FFD700" } }
      JsonObject tags = object(o, "color_tags");
      if (tags != null) {
         Map<String, Integer> parsed = new LinkedHashMap<>();
         for (Map.Entry<String, JsonElement> e : tags.entrySet()) {
            if (e.getValue() != null && e.getValue().isJsonPrimitive()) {
               parsed.put(ColorTagRegistry.normalize(e.getKey()), FontConfig.parseColor(e.getValue().getAsString()));
            }
         }
         style.setColorTags(parsed);
      }

      JsonObject credits = object(o, "credits");
      if (credits != null) {
         style.setCredits(parseCredits(credits));
      } else if ("credits".equalsIgnoreCase(style.getType())) {
         style.setCredits(parseCredits(o));
      }

      // v1.0.0：样式/动画分离字段。animation_ref（或 animation）指向独立动画方案 id；
      // extends 指向基底样式 id，第三方可只覆盖自己关心的字形参数。
      style.setAnimationRef(string(o, "animation_ref", string(o, "animation", "")));
      // v1.0.1：decorate_ref / decorate 指向独立装饰特效 id。
      style.setDecorateRef(string(o, "decorate_ref", string(o, "decorate", "")));
      // v1.0.2：虚拟幕布白名单（screen_bind / screens / bind_screens）与字体特效（font_fx / fx）。
      JsonElement screens = o.get("screen_bind");
      if (screens == null) {
         screens = o.get("screens");
      }
      if (screens == null) {
         screens = o.get("bind_screens");
      }
      if (screens != null && screens.isJsonArray()) {
         java.util.List<String> whitelist = new java.util.ArrayList<>();
         for (JsonElement e : screens.getAsJsonArray()) {
            if (e != null && e.isJsonPrimitive()) {
               whitelist.add(e.getAsString());
            }
         }
         style.setScreenBind(whitelist);
      } else {
         String single = string(o, "screen_bind", string(o, "screen", ""));
         if (!single.isBlank()) {
            style.setScreenBind(java.util.Arrays.stream(single.split("[,;，；]")).map(String::trim).toList());
         }
      }
      style.setFontFx(string(o, "font_fx", string(o, "fx", "")));
      style.setExtendsStyle(string(o, "extends", string(o, "extends_style", "")));
      // 第三方自定义参数：所有未被上面识别的顶层原始值都透传保留，导出时原样写回。
      collectCustomParams(o, style.getCustomParams());

      return style;
   }

   /** v1.0.0：把样式 JSON 里未识别的顶层原始值收集成第三方自定义参数。 */
   private static void collectCustomParams(JsonObject o, Map<String, Object> dest) {
      if (o == null || dest == null) {
         return;
      }
      java.util.Set<String> known = new java.util.HashSet<>(java.util.Arrays.asList(
         "type", "font", "layout", "entry_animation", "exit_animation", "idle_animation",
         "keyframes", "particles", "glow_effect", "per_line_duration", "language",
         "interrupt_mode", "color_tags", "credits", "groups", "sections",
         "animation", "animation_ref", "extends", "extends_style",
         "decorate", "decorate_ref",
         "screen_bind", "screens", "bind_screens", "screen", "font_fx", "fx",
         "scroll_speed", "total_duration", "orientation", "line_spacing", "group_spacing", "padding_top", "padding_bottom",
         "end_behavior", "background", "overlay_images", "remote", "title_style", "body_style",
         "scale", "title_decor", "clip"
      ));
      for (Map.Entry<String, JsonElement> e : o.entrySet()) {
         if (known.contains(e.getKey()) || e.getValue() == null) {
            continue;
         }
         Object value = toPlain(e.getValue());
         if (value != null) {
            dest.put(e.getKey(), value);
         }
      }
   }

   /** 把 Gson JsonElement 转成标准 Java 值（Map/List/标量），便于无 Gson 依赖地透传与导出。 */
   static Object toPlain(JsonElement el) {
      if (el == null || el.isJsonNull()) {
         return null;
      }
      if (el.isJsonPrimitive()) {
         com.google.gson.JsonPrimitive p = el.getAsJsonPrimitive();
         if (p.isBoolean()) {
            return p.getAsBoolean();
         }
         if (p.isNumber()) {
            return p.getAsDouble();
         }
         return p.getAsString();
      }
      if (el.isJsonArray()) {
         List<Object> list = new ArrayList<>();
         for (JsonElement child : el.getAsJsonArray()) {
            list.add(toPlain(child));
         }
         return list;
      }
      if (el.isJsonObject()) {
         Map<String, Object> map = new LinkedHashMap<>();
         for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            Object v = toPlain(e.getValue());
            if (v != null) {
               map.put(e.getKey(), v);
            }
         }
         return map;
      }
      return null;
   }

   public static CreditsConfig parseCredits(JsonObject o) {
      CreditsConfig credits = new CreditsConfig();
      JsonObject title = object(o, "title_style");
      if (title != null) {
         credits.setTitleStyle(parseStyle(title, "credits_title"));
      }

      JsonObject body = object(o, "body_style");
      if (body != null) {
         credits.setBodyStyle(parseStyle(body, "credits_body"));
      }

      List<CreditsGroup> groups = new ArrayList<>();
      JsonArray groupArray = array(o, "groups");
      if (groupArray != null) {
         for (JsonElement el : groupArray) {
            if (el.isJsonObject()) {
               JsonObject go = el.getAsJsonObject();
               CreditsGroup group = new CreditsGroup();
               group.setTitle(string(go, "title", ""));
               // v0.2.3：members 既可以是纯字符串，也可以是
               // { "text": "正文", "image": { "path": "...", "width": "30%", "fit": "cover" } }
               JsonArray members = array(go, "members");
               if (members != null) {
                  for (JsonElement m : members) {
                     if (m.isJsonPrimitive()) {
                        group.addMember(m.getAsString(), null);
                     } else if (m.isJsonObject()) {
                        JsonObject mo = m.getAsJsonObject();
                        InlineImage image = null;
                        JsonObject imageObj = object(mo, "image");
                        if (imageObj != null) {
                           image = parseInlineImage(imageObj);
                        }
                        group.addMember(string(mo, "text", ""), image);
                     }
                  }
               }

               // 也支持与 members 一一对应的 images 平行数组（字符串路径或图片对象）
               JsonArray imageArray = array(go, "images");
               if (imageArray != null) {
                  for (int k = 0; k < imageArray.size() && k < group.getImages().size(); k++) {
                     JsonElement imageEl = imageArray.get(k);
                     if (imageEl.isJsonObject()) {
                        group.getImages().set(k, parseInlineImage(imageEl.getAsJsonObject()));
                     } else if (imageEl.isJsonPrimitive() && !imageEl.getAsString().isBlank()) {
                        InlineImage image = new InlineImage();
                        image.setPath(imageEl.getAsString());
                        group.getImages().set(k, image);
                     }
                  }
               }

               JsonObject override = object(go, "body_style_override");
               if (override != null) {
                  group.setBodyStyleOverride(parseStyle(override, "credits_body"));
               }

               groups.add(group);
            }
         }
      }

      credits.setGroups(groups);
      // v0.2.5：嵌套子标题树（非空时优先于 groups）
      JsonArray sections = array(o, "sections");
      if (sections != null) {
         for (JsonElement el : sections) {
            if (el.isJsonObject()) {
               credits.getSections().add(parseSection(el.getAsJsonObject()));
            }
         }
         if (!credits.hasContent()) {
            LOGGER.warn("Credits 'sections' contain no body content (at least one text/image line is required)");
         }
      }
      // v0.2.5：credits 级粒子特效
      JsonObject creditParticles = object(o, "particles");
      if (creditParticles != null) {
         credits.setParticles(parseParticles(creditParticles));
      }
      // v1.1.0：speed 仅在显式给出 scroll_speed 时设置（显式优先于 total_duration）
      if (o.has("scroll_speed")) {
         credits.setScrollSpeed(integer(o, "scroll_speed", credits.getScrollSpeed()));
      }
      credits.setTotalDuration(doubleOf(o, "total_duration", credits.getTotalDuration()));
      credits.setOrientation(CreditsConfig.Orientation.from(
         string(o, "orientation", "horizontal"), CreditsConfig.Orientation.HORIZONTAL));
      credits.setLineSpacing(integer(o, "line_spacing", credits.getLineSpacing()));
      credits.setGroupSpacing(integer(o, "group_spacing", credits.getGroupSpacing()));
      credits.setPaddingTop(integer(o, "padding_top", credits.getPaddingTop()));
      credits.setPaddingBottom(integer(o, "padding_bottom", credits.getPaddingBottom()));
      credits.setEndBehavior(CreditsConfig.EndBehavior.from(string(o, "end_behavior", "stop"), CreditsConfig.EndBehavior.STOP));
      // v1.0.4：整体元素缩放 + 标题横杠装饰 + 内容截断范围
      credits.setScale(doubleOf(o, "scale", credits.getScale()));
      JsonObject titleDecor = object(o, "title_decor");
      if (titleDecor != null) {
         credits.setTitleDecorEnabled(bool(titleDecor, "enabled", credits.isTitleDecorEnabled()));
         credits.setTitleDecorChar(string(titleDecor, "char", credits.getTitleDecorChar()));
         credits.setTitleDecorCount(integer(titleDecor, "count", credits.getTitleDecorCount()));
         credits.setTitleDecorGap(string(titleDecor, "gap", credits.getTitleDecorGap()));
      } else {
         // 简写：title_decor: true = 默认 '-'; 也可以写 title_decor: "≡"
         JsonElement td = o.get("title_decor");
         if (td != null && td.isJsonPrimitive()) {
            if (td.getAsJsonPrimitive().isBoolean()) {
               credits.setTitleDecorEnabled(td.getAsBoolean());
            } else {
               credits.setTitleDecorEnabled(true);
               credits.setTitleDecorChar(td.getAsString());
            }
         }
      }
      // v1.2.0：裁剪边界渐显时长，顶层 clip_fade 为简写，clip.fade / clip.fade_seconds 优先
      credits.setClipFade(doubleOf(o, "clip_fade", credits.getClipFade()));
      JsonObject clip = object(o, "clip");
      if (clip != null) {
         credits.setClipX(integer(clip, "x", credits.getClipX()));
         credits.setClipY(integer(clip, "y", credits.getClipY()));
         credits.setClipW(integer(clip, "w", credits.getClipW()));
         credits.setClipH(integer(clip, "h", credits.getClipH()));
         credits.setClipFade(doubleOf(clip, "fade", doubleOf(clip, "fade_seconds", credits.getClipFade())));
      }
      JsonObject background = object(o, "background");
      if (background != null) {
         credits.setBackgroundImage(string(background, "image", ""));
         credits.setBackgroundFit(string(background, "fit", "cover"));
      }

      JsonArray overlays = array(o, "overlay_images");
      if (overlays != null) {
         for (JsonElement elx : overlays) {
            if (elx.isJsonObject()) {
               JsonObject io = elx.getAsJsonObject();
               OverlayImage image = new OverlayImage();
               image.setPath(string(io, "path", ""));
               image.setAnchor(Anchor.from(string(io, "anchor", "center"), Anchor.CENTER));
               image.setOffsetX(integer(io, "offset_x", 0));
               image.setOffsetY(integer(io, "offset_y", 0));
               image.setWidth(integer(io, "width", 0));
               image.setHeight(integer(io, "height", 0));
               image.setFollowScroll(bool(io, "follow_scroll", false));
               image.setEntryAnimation(string(io, "entry_animation", ""));
               image.setEntryDuration(integer(io, "entry_duration", 500));
               credits.getOverlayImages().add(image);
            }
         }
      }

      JsonObject remote = object(o, "remote");
      if (remote != null) {
         credits.setRemoteEnabled(bool(remote, "enabled", false));
         credits.setRemoteUrl(string(remote, "url", ""));
         credits.setRemoteFallbackFile(string(remote, "fallback_file", ""));
         credits.setRemoteCacheTtl(integer(remote, "cache_ttl", 3600));
      }

      return credits;
   }

   private static void parseAnimation(JsonObject o, AnimationConfig target) {
      target.setPreset(string(o, "preset", target.getPreset()));
      target.setDuration(integer(o, "duration", target.getDuration()));
      JsonObject params = object(o, "params");
      if (params != null) {
         for (String key : params.keySet()) {
            JsonElement v = params.get(key);
            if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) {
               target.withParam(key, v.getAsDouble());
            } else if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean()) {
               target.withParam(key, v.getAsBoolean() ? 1.0 : 0.0);
            }
         }
      }
   }

   /** v0.2.3：解析显示时常驻动画段。参数既可直写在顶层，也可放在 params 里。 */
   public static IdleAnimationConfig parseIdleAnimation(JsonObject o) {
      IdleAnimationConfig cfg = new IdleAnimationConfig();
      cfg.setPreset(string(o, "preset", "none"));
      copyIdleParams(o, cfg);
      JsonObject params = object(o, "params");
      if (params != null) {
         copyIdleParams(params, cfg);
      }
      String color = string(o, "color", "");
      if (!color.isEmpty()) {
         cfg.withColor(color);
      }
      if (params != null) {
         String paramColor = string(params, "color", "");
         if (!paramColor.isEmpty()) {
            cfg.withColor(paramColor);
         }
      }
      return cfg;
   }

   private static void copyIdleParams(JsonObject o, IdleAnimationConfig cfg) {
      for (String key : o.keySet()) {
         JsonElement v = o.get(key);
         if (v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) {
            cfg.withParam(key, v.getAsDouble());
         }
      }
   }

   /** v0.2.3：解析一条正文段携带的图片配置。 */
   public static InlineImage parseInlineImage(JsonObject io) {
      InlineImage image = new InlineImage();
      image.setPath(string(io, "path", ""));
      setImageLength(io, "width", image, true);
      setImageLength(io, "height", image, false);
      image.setFit(string(io, "fit", "contain"));
      image.setAlign(string(io, "align", "center"));
      image.setPosition(string(io, "position", "after"));
      image.setOffsetX(integer(io, "offset_x", 0));
      image.setOffsetY(integer(io, "offset_y", 0));
      image.setSpacingAbove(integer(io, "spacing_above", -1));
      image.setSpacingBelow(integer(io, "spacing_below", -1));
      image.setFps(number(io, "fps", 0.0));
      image.setAlpha((float)number(io, "alpha", 1.0));
      // v0.2.5：图片自己的关键帧（移动 / 缩放 / 旋转 / 渐变）
      JsonArray imageKeyframes = array(io, "keyframes");
      if (imageKeyframes != null) {
         image.setKeyframes(parseKeyframes(imageKeyframes));
      }
      return image;
   }

   /**
    * v0.2.5：解析关键帧数组。每帧形如
    * {@code { "time": 0.8, "dx": 0, "dy": -18, "scale": 1.2, "rotation": 5, "alpha": 0.6, "easing": "ease_out" }}
    * —— 任何通道都可以省略（省略 = 沿用前一帧）。
    */
   public static KeyframeTrack parseKeyframes(JsonArray frames) {
      if (frames == null) {
         return null;
      }
      List<Keyframe> list = new ArrayList<>();
      for (JsonElement el : frames) {
         if (!el.isJsonObject()) {
            continue;
         }
         JsonObject ko = el.getAsJsonObject();
         Keyframe k = new Keyframe();
         double time = number(ko, "time", number(ko, "t", number(ko, "at", 0.0)));
         k.setTime(time);
         k.setDx(optionalNumber(ko, "dx", "offset_x", "x"));
         k.setDy(optionalNumber(ko, "dy", "offset_y", "y"));
         k.setScale(optionalNumber(ko, "scale", "zoom"));
         k.setRotationDeg(optionalNumber(ko, "rotation", "rotation_deg", "rot", "angle"));
         k.setAlpha(optionalNumber(ko, "alpha", "opacity"));
         k.setEasing(Easing.from(string(ko, "easing", ""), Easing.EASE_IN_OUT));
         list.add(k);
      }
      return list.isEmpty() ? null : new KeyframeTrack(list);
   }

   /** 依次尝试多个键名，返回第一个存在的数值；都不存在返回 null。 */
   private static Double optionalNumber(JsonObject o, String... keys) {
      for (String key : keys) {
         JsonElement el = o.get(key);
         if (el != null && el.isJsonPrimitive()) {
            try {
               return el.getAsDouble();
            } catch (Exception ignored) {
               // 继续尝试下一个键名
            }
         }
      }
      return null;
   }

   /** v0.2.5：解析粒子特效配置。 */
   public static ParticleConfig parseParticles(JsonObject po) {
      ParticleConfig p = new ParticleConfig();
      p.setPath(string(po, "path", ""));
      p.setSource(string(po, "source", string(po, "src", "auto")));
      p.setCount(integer(po, "count", p.getCount()));
      p.setSize(number(po, "size", p.getSize()));
      p.setSizeJitter(number(po, "size_jitter", p.getSizeJitter()));
      p.setLifetime(integer(po, "lifetime", p.getLifetime()));
      p.setSpeed(number(po, "speed", p.getSpeed()));
      p.setDirection(ParticleConfig.Direction.from(string(po, "direction", string(po, "flow", "")), p.getDirection()));
      p.setAngle(number(po, "angle", p.getAngle()));
      p.setAngleJitter(number(po, "angle_jitter", p.getAngleJitter()));
      p.setGravity(number(po, "gravity", p.getGravity()));
      p.setDriftX(number(po, "drift_x", p.getDriftX()));
      p.setAlpha(number(po, "alpha", p.getAlpha()));
      p.setFadeIn(number(po, "fade_in", p.getFadeIn()));
      p.setFadeOut(number(po, "fade_out", p.getFadeOut()));
      p.setSpin(number(po, "spin", p.getSpin()));
      p.setTint(string(po, "tint", string(po, "color", p.getTint())));
      p.setAdditive(bool(po, "additive", p.isAdditive()));
      p.setFront(bool(po, "front", p.isFront()));
      p.setMargin(number(po, "margin", p.getMargin()));
      p.setLoop(bool(po, "loop", p.isLoop()));
      return p;
   }

   /** v0.2.5：解析自定义发光特效配置。v0.2.7：附带隐藏的 old_glow 开关。 */
   public static GlowConfig parseGlowEffect(JsonObject go) {
      GlowConfig g = new GlowConfig();
      g.setColor(string(go, "color", g.getColor()));
      g.setRadius(integer(go, "radius", g.getRadius()));
      g.setIntensity(number(go, "intensity", g.getIntensity()));
      g.setPulsePeriod(integer(go, "pulse_period", g.getPulsePeriod()));
      g.setPulseMin(number(go, "pulse_min", g.getPulseMin()));
      g.setPulseMax(number(go, "pulse_max", g.getPulseMax()));
      g.setOldGlow(oldGlowFlag(go));
      return g;
   }

   /**
    * v0.2.7：解析隐藏的旧版重影开关。支持三种等价写法：
    * {@code "old_glow": true}、{@code "glow_mode": "old"}（别名 legacy / classic）。
    * 这是「隐藏」配置，不写进默认样式模板，仅供回归 / 对比测试。
    */
   public static boolean oldGlowFlag(JsonObject o) {
      if (o == null) {
         return false;
      }
      if (bool(o, "old_glow", false)) {
         return true;
      }
      String mode = string(o, "glow_mode", "").trim().toLowerCase(Locale.ROOT);
      return mode.equals("old") || mode.equals("legacy") || mode.equals("classic");
   }

   /**
    * v0.2.5：解析一个 credits 节（可递归嵌套）。items 元素允许：
    * 字符串（正文）/ {@code {"image": {...}}}（图片，可再带 "text"）/
    * {@code {"section": {...}}}（子节）/ 直接写 {@code {"path": ...}} 的图片对象。
    */
   public static CreditsSection parseSection(JsonObject so) {
      CreditsSection s = new CreditsSection();
      s.setTitle(string(so, "title", ""));
      s.setStyleName(string(so, "style", ""));
      JsonObject override = object(so, "style_override");
      if (override != null) {
         s.setStyleOverride(parseStyle(override, "credits_body"));
      }
      JsonArray items = array(so, "items");
      if (items != null) {
         for (JsonElement el : items) {
            if (el.isJsonPrimitive()) {
               s.addText(el.getAsString());
            } else if (el.isJsonObject()) {
               JsonObject io = el.getAsJsonObject();
               JsonObject nested = object(io, "section");
               if (nested != null) {
                  s.addSection(parseSection(nested));
                  continue;
               }
               JsonObject imageObj = object(io, "image");
               if (imageObj != null) {
                  s.addImage(parseInlineImage(imageObj));
                  String text = string(io, "text", "");
                  if (!text.isEmpty()) {
                     s.addText(text);
                  }
               } else if (io.has("path") && io.get("path").isJsonPrimitive()) {
                  s.addImage(parseInlineImage(io));
               } else if (io.has("text") && io.get("text").isJsonPrimitive()) {
                  s.addText(io.get("text").getAsString());
               }
            }
         }
      }
      return s;
   }

   private static void setImageLength(JsonObject o, String key, InlineImage image, boolean width) {
      JsonElement el = o.get(key);
      if (el == null || !el.isJsonPrimitive()) {
         return;
      }
      if (el.getAsJsonPrimitive().isNumber()) {
         double v = el.getAsDouble();
         if (width) {
            image.setWidth(v);
         } else {
            image.setHeight(v);
         }
      } else {
         String s = el.getAsString();
         if (width) {
            image.setWidth(s);
         } else {
            image.setHeight(s);
         }
      }
   }

   public static double number(JsonObject o, String key, double fallback) {
      if (o == null) {
         return fallback;
      }
      JsonElement el = o.get(key);
      if (el != null && el.isJsonPrimitive()) {
         try {
            return el.getAsDouble();
         } catch (Exception e) {
            return fallback;
         }
      }
      return fallback;
   }

   private static FontSource parseFontSource(String raw) {
      if (raw == null) {
         return FontSource.GAME_NATIVE;
      } else {
         String var1 = raw.trim().toLowerCase(Locale.ROOT);
         switch (var1) {
            case "external":
               return FontSource.EXTERNAL;
            case "builtin":
            case "built_in":
            case "resource":
               return FontSource.BUILTIN;
            default:
               return FontSource.GAME_NATIVE;
         }
      }
   }

   private static String stripExtension(String name) {
      return stripDotJson(name);
   }

   /** v1.0.0：去掉文件名扩展名（供动画方案等加载器共用）。 */
   public static String stripDotJson(String name) {
      int dot = name.lastIndexOf(46);
      return dot > 0 ? name.substring(0, dot) : name;
   }

   public static JsonObject object(JsonObject parent, String key) {
      if (parent == null) {
         return null;
      } else {
         JsonElement el = parent.get(key);
         return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
      }
   }

   public static JsonArray array(JsonObject parent, String key) {
      if (parent == null) {
         return null;
      } else {
         JsonElement el = parent.get(key);
         return el != null && el.isJsonArray() ? el.getAsJsonArray() : null;
      }
   }

   public static String string(JsonObject o, String key, String fallback) {
      if (o == null) {
         return fallback;
      } else {
         JsonElement el = o.get(key);
         return el != null && el.isJsonPrimitive() ? el.getAsString() : fallback;
      }
   }

   public static int integer(JsonObject o, String key, int fallback) {
      if (o == null) {
         return fallback;
      } else {
         JsonElement el = o.get(key);
         if (el != null && el.isJsonPrimitive()) {
            try {
               return el.getAsInt();
            } catch (Exception var5) {
               return fallback;
            }
         } else {
            return fallback;
         }
      }
   }

   /** v1.0.1：浮点配置读取（装饰特效等用），缺省返回 fallback。 */
   public static double doubleOf(JsonObject o, String key, double fallback) {
      if (o == null) {
         return fallback;
      }
      JsonElement el = o.get(key);
      if (el != null && el.isJsonPrimitive()) {
         try {
            return el.getAsDouble();
         } catch (Exception ignored) {
            return fallback;
         }
      }
      return fallback;
   }

   /** v1.0.3：单精度浮点配置读取（font.oversample / shift_x / shift_y 用）。 */
   public static float fnum(JsonObject o, String key, float fallback) {
      return (float)doubleOf(o, key, (double)fallback);
   }

   public static boolean bool(JsonObject o, String key, boolean fallback) {
      if (o == null) {
         return fallback;
      } else {
         JsonElement el = o.get(key);
         if (el != null && el.isJsonPrimitive()) {
            try {
               return el.getAsBoolean();
            } catch (Exception var5) {
               return fallback;
            }
         } else {
            return fallback;
         }
      }
   }

   public static JsonObject readBundledJson(String path) {
      String normalized = path.startsWith("/") ? path : "/" + path;

      try {
         JsonObject var5;
         try (InputStream is = StyleConfigLoader.class.getResourceAsStream(normalized)) {
            if (is == null) {
               return null;
            }

            try (Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
               JsonElement root = JsonParser.parseReader(reader);
               var5 = root.isJsonObject() ? root.getAsJsonObject() : null;
            }
         }

         return var5;
      } catch (Exception var10) {
         return null;
      }
   }
}
