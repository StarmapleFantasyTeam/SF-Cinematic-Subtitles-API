package sfmod.cinematic_subtitles.api;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import sfmod.cinematic_subtitles.animation.AnimationRegistry;
import sfmod.cinematic_subtitles.animation.SubtitleAnimation;
import sfmod.cinematic_subtitles.config.AnimationConfig;
import sfmod.cinematic_subtitles.config.ColorTagRegistry;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.config.SubtitleFormat;
import sfmod.cinematic_subtitles.config.SubtitleLibraryScanner;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.config.SubtitleTypeRegistry;
import sfmod.cinematic_subtitles.client.SubtitleLibraryLoader;
import sfmod.cinematic_subtitles.render.ImageTexture;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.LangTagExpander;
import sfmod.cinematic_subtitles.text.TextEscapes;
import sfmod.cinematic_subtitles.parser.JsonTableParser;
import sfmod.cinematic_subtitles.parser.LrcParser;
import sfmod.cinematic_subtitles.parser.SfstParser;
import sfmod.cinematic_subtitles.parser.SrtParser;
import sfmod.cinematic_subtitles.subtitle.SubtitleInstance;
import sfmod.cinematic_subtitles.subtitle.SubtitleManager;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;

public final class SubtitleAPI {
   private SubtitleAPI() {
   }

   public static void registerStyle(SubtitleStyleConfig config) {
      SubtitleTypeRegistry.register(config);
   }

   public static void registerAnimation(String name, Function<AnimationConfig, SubtitleAnimation> factory) {
      AnimationRegistry.register(name, factory);
   }

   // ---------- v1.0.0：样式 / 动画分离、第三方注册与导出 ----------

   /**
    * 注册一个独立动画方案（出场 / 入场 / 常驻）。第三方可用它注册全新动画风格，
    * 且方案里的 {@code customParams} 会随导出原样写回。
    */
   public static void registerAnimationPreset(sfmod.cinematic_subtitles.config.AnimationPreset preset) {
      sfmod.cinematic_subtitles.config.AnimationPresetRegistry.register(preset);
   }

   /** 用 JSON 文本注册一个动画方案（适合第三方把预设写进代码常量）。 */
   public static void registerAnimationPreset(String id, String json) {
      if (id == null || json == null) {
         return;
      }
      com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(json);
      if (el != null && el.isJsonObject()) {
         sfmod.cinematic_subtitles.config.AnimationPreset preset =
            sfmod.cinematic_subtitles.config.AnimationPresetLoader.parse(el.getAsJsonObject(), id);
         if (preset.getId().isEmpty()) {
            preset.setId(id);
         }
         preset.setSource("api");
         registerAnimationPreset(preset);
      }
   }

   /** 取一个动画方案副本（解析继承后），第三方可在此基础上改造并重新注册。未注册返回 null。 */
   public static sfmod.cinematic_subtitles.config.AnimationPreset animationPreset(String id) {
      sfmod.cinematic_subtitles.config.AnimationPreset p =
         sfmod.cinematic_subtitles.config.AnimationPresetRegistry.get(id);
      return p == null ? null : p.copy();
   }

   /** 列出全部已注册动画方案 id。 */
   public static List<String> animationPresets() {
      return sfmod.cinematic_subtitles.config.AnimationPresetRegistry.ids();
   }

   /** 用 JSON 文本注册一个全新字形样式（第三方完整按自己的配置方案注册）。 */
   public static void registerStyle(String id, String json) {
      if (id == null || json == null) {
         return;
      }
      com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(json);
      if (el != null && el.isJsonObject()) {
         SubtitleStyleConfig style = StyleConfigLoader.parseStyle(el.getAsJsonObject(), id);
         if (style.getType() == null || style.getType().isBlank()) {
            style.setType(id);
         }
         registerStyle(style);
      }
   }

   /** 取一个字形样式副本，便于第三方"基于本模组自研样式"扩展后重新注册。 */
   public static SubtitleStyleConfig styleTemplate(String id) {
      SubtitleStyleConfig style = SubtitleTypeRegistry.get(id);
      return style == null ? null : style.copy();
   }

   /** 导出一个已注册样式到 {@code styles/<id>.json}；返回文件路径。 */
   public static Path exportStyle(String id) throws IOException {
      SubtitleStyleConfig style = SubtitleTypeRegistry.get(id);
      if (style == null) {
         throw new IllegalArgumentException("Style not registered: " + id);
      }
      return sfmod.cinematic_subtitles.config.ConfigExporter.exportStyle(style);
   }

   /** 导出一个已注册动画方案到 {@code animations/<id>.json}；返回文件路径。 */
   public static Path exportAnimationPreset(String id) throws IOException {
      sfmod.cinematic_subtitles.config.AnimationPreset preset =
         sfmod.cinematic_subtitles.config.AnimationPresetRegistry.get(id);
      if (preset == null) {
         throw new IllegalArgumentException("Animation preset not registered: " + id);
      }
      return sfmod.cinematic_subtitles.config.ConfigExporter.exportAnimation(preset);
   }

   /** 同时导出样式与动画方案；返回 [样式路径, 动画路径]。 */
   public static Path[] exportStyleAndAnimation(String styleId, String animationId) throws IOException {
      SubtitleStyleConfig style = SubtitleTypeRegistry.get(styleId);
      sfmod.cinematic_subtitles.config.AnimationPreset preset =
         sfmod.cinematic_subtitles.config.AnimationPresetRegistry.get(animationId);
      if (style == null) {
         throw new IllegalArgumentException("Style not registered: " + styleId);
      }
      if (preset == null) {
         throw new IllegalArgumentException("Animation preset not registered: " + animationId);
      }
      return sfmod.cinematic_subtitles.config.ConfigExporter.exportBoth(style, preset);
   }

   // ---------- v1.0.1：独立装饰特效（decorates）注册 / 获取 / 导出 ----------

   /** 注册一条独立装饰特效（PNG / GIF + 移动/旋转/缩放）。第三方可用自有配置方案完整注册。 */
   public static void registerDecoration(sfmod.cinematic_subtitles.config.DecorationEffect effect) {
      sfmod.cinematic_subtitles.config.DecorationRegistry.register(effect);
   }

   /** 用 JSON 文本注册一条装饰特效（适合第三方把它写进代码常量）。 */
   public static void registerDecoration(String id, String json) {
      if (id == null || json == null) {
         return;
      }
      com.google.gson.JsonElement el = com.google.gson.JsonParser.parseString(json);
      if (el != null && el.isJsonObject()) {
         sfmod.cinematic_subtitles.config.DecorationEffect effect =
            sfmod.cinematic_subtitles.config.DecorationLoader.parse(el.getAsJsonObject(), id);
         if (effect.getId().isEmpty()) {
            effect.setId(id);
         }
         effect.setSourceLabel("api");
         registerDecoration(effect);
      }
   }

   /** 取一条装饰特效副本（解析继承后）；未注册返回 null。 */
   public static sfmod.cinematic_subtitles.config.DecorationEffect decoration(String id) {
      sfmod.cinematic_subtitles.config.DecorationEffect e =
         sfmod.cinematic_subtitles.config.DecorationRegistry.get(id);
      return e == null ? null : e.copy();
   }

   /** 列出全部已注册装饰特效 id。 */
   public static List<String> decorations() {
      return sfmod.cinematic_subtitles.config.DecorationRegistry.ids();
   }

   /**
    * v1.0.1「配置函数」钩子：第三方可登记一条自定义运动配置函数，按装饰 id 在求值阶段覆盖
    * 内置的运动结果。返回 null 表示沿用内置求值器。函数签名：
    * {@code (装饰id, 已显示秒数) -> State}。
    */
   public static void registerDecorationMotion(
      String id, java.util.function.BiFunction<String, Double, sfmod.cinematic_subtitles.animation.DecorationMotion.State> fn
   ) {
      sfmod.cinematic_subtitles.animation.DecorationMotion.registerOverride(id, fn);
   }

   /** 取消一条装饰的自定义运动配置函数。 */
   public static void unregisterDecorationMotion(String id) {
      sfmod.cinematic_subtitles.animation.DecorationMotion.unregisterOverride(id);
   }

   /** 导出一条已注册装饰特效到 decorations/ 目录；返回文件路径。 */
   public static Path exportDecoration(String id) throws IOException {
      sfmod.cinematic_subtitles.config.DecorationEffect effect =
         sfmod.cinematic_subtitles.config.DecorationRegistry.get(id);
      if (effect == null) {
         throw new IllegalArgumentException("Decoration not registered: " + id);
      }
      return sfmod.cinematic_subtitles.config.ConfigExporter.exportDecoration(effect);
   }

   /** 给某个字幕 type 附加一条装饰特效（写进样式引用的 decorate_ref）。 */
   public static void attachDecoration(String subtitleType, String decorationId) {
      SubtitleStyleConfig style = SubtitleTypeRegistry.get(subtitleType);
      if (style != null) {
         style.setDecorateRef(decorationId);
      }
   }

   public static boolean hasStyle(String subtitleType) {
      return SubtitleTypeRegistry.contains(subtitleType);
   }

   public static SubtitleStyleConfig getStyle(String subtitleType) {
      return SubtitleTypeRegistry.get(subtitleType);
   }

   public static int reloadStyles() {
      // v0.2.3：样式重载时一并释放已注册的图片 / GIF 帧纹理，避免换图后仍显示旧帧
      ImageTexture.clearCache();
      int count = StyleConfigLoader.reload();
      // v0.2.6：同步重建多格式字幕库（分组 / root.json / 玩家偏好 / 资源包覆盖）
      SubtitleLibraryLoader.reload();
      return count;
   }

   public static void trigger(String subtitleType, SubtitleTable table) {
      SubtitleManager.get().trigger(subtitleType, table);
   }

   public static void triggerFromLocalization(String subtitleType, String... translationKeys) {
      trigger(subtitleType, SubtitleTable.fromLocalization(subtitleType, translationKeys));
   }

   public static void triggerFromLrc(String subtitleType, String tableId, InputStream lrcStream) throws IOException {
      trigger(subtitleType, LrcParser.parse(tableId, subtitleType, lrcStream));
   }

   public static void triggerFromLrcString(String subtitleType, String tableId, String lrcContent) {
      trigger(subtitleType, LrcParser.parse(tableId, subtitleType, lrcContent));
   }

   public static void triggerFromSrtString(String subtitleType, String tableId, String srtContent) {
      trigger(subtitleType, SrtParser.parse(tableId, subtitleType, srtContent));
   }

   public static void triggerFromJson(String subtitleType, String json) {
      trigger(subtitleType, JsonTableParser.parse(json, subtitleType));
   }

   public static void triggerFromFile(String subtitleType, Path file) throws IOException {
      String name = file.getFileName().toString();
      String content = Files.readString(file, StandardCharsets.UTF_8);
      String id = name.contains(".") ? name.substring(0, name.lastIndexOf(46)) : name;
      String lower = name.toLowerCase();
      if (lower.endsWith(".lrc")) {
         trigger(subtitleType, LrcParser.parse(id, subtitleType, content));
      } else if (lower.endsWith(".srt")) {
         trigger(subtitleType, SrtParser.parse(id, subtitleType, content));
      } else if (lower.endsWith(".sfst")) {
         trigger(subtitleType, SfstParser.parse(id, subtitleType, content));
      } else if (lower.endsWith(".json")) {
         trigger(subtitleType, JsonTableParser.parse(content, id));
      } else {
         throw new IllegalArgumentException("Unsupported subtitle format: " + name);
      }
   }

   public static void pause(String subtitleType) {
      SubtitleManager.get().pause(subtitleType);
   }

   public static void resume(String subtitleType) {
      SubtitleManager.get().resume(subtitleType);
   }

   public static void terminate(String subtitleType) {
      SubtitleManager.get().terminate(subtitleType);
   }

   public static void terminateAll() {
      SubtitleManager.get().terminateAll();
   }

   public static boolean isRunning(String subtitleType) {
      SubtitleInstance instance = SubtitleManager.get().getInstance(subtitleType);
      return instance != null && instance.isRenderable();
   }

   public static SubtitleInstance getInstance(String subtitleType) {
      return SubtitleManager.get().getInstance(subtitleType);
   }

   public static Collection<SubtitleInstance> activeInstances() {
      return SubtitleManager.get().getRenderable();
   }

   public static List<String> registeredTypes() {
      return List.copyOf(SubtitleTypeRegistry.all().keySet());
   }

   // ---------- 颜色标签 / 色值工具（v0.2.1 新增） ----------

   /** 注册或覆盖一个全局颜色标签；色值支持 #RRGGBB、0xRRGGBB、十进制整数等写法。 */
   public static void registerColorTag(String name, String color) {
      ColorTagRegistry.register(name, color);
   }

   /** 用已换算好的 ARGB 注册标签（会自动补齐 alpha 通道）。 */
   public static void registerColorTag(String name, int argb) {
      ColorTagRegistry.register(name, argb);
   }

   /** 查询标签色值，未注册返回 null。 */
   public static Integer colorTag(String name) {
      return ColorTagRegistry.resolve(name);
   }

   public static Map<String, Integer> colorTags() {
      return ColorTagRegistry.snapshot();
   }

   /** 把任意色值写法解析成带 0xFF alpha 的 ARGB。 */
   public static int parseColor(String raw) {
      return FontConfig.parseColor(raw);
   }

   /** 去掉台词里的行内标记（含 {mc:...} 与裸 §），返回纯文本。 */
   public static String stripInlineColors(String raw) {
      return InlineColorParser.stripMarkers(raw);
   }

   // ---------- 图片 / 常驻动画（v0.2.3 新增） ----------

   /** 清空图片 / GIF 贴图缓存；换图、改尺寸或重载配置后可调用。 */
   public static void clearImageCache() {
      ImageTexture.clearCache();
   }

   /** 给指定 type 设置显示时常驻动画（抖动 / 闪烁 / 炫光）。 */
   public static void setIdleAnimation(String subtitleType, IdleAnimationConfig config) {
      SubtitleStyleConfig style = SubtitleTypeRegistry.get(subtitleType);
      if (style != null) {
         style.setIdleAnimation(config);
      }
   }

   /** 读取指定 type 的常驻动画配置。 */
   public static IdleAnimationConfig idleAnimation(String subtitleType) {
      SubtitleStyleConfig style = SubtitleTypeRegistry.get(subtitleType);
      return style == null ? null : style.getIdleAnimation();
   }

   // ---------- .sfst 自定义格式 / 手动换行（v0.2.2 新增） ----------

   /** 直接播放一段 .sfst 文本；每块第一行的样式名会作为该句的字幕类型覆盖。 */
   public static void triggerFromSfstString(String subtitleType, String tableId, String sfstContent) {
      trigger(subtitleType, SfstParser.parse(tableId, subtitleType, sfstContent));
   }

   /** 从输入流读取 .sfst 并播放。 */
   public static void triggerFromSfst(String subtitleType, String tableId, InputStream sfstStream) throws IOException {
      trigger(subtitleType, SfstParser.parse(tableId, subtitleType, sfstStream));
   }

   /** 把台词里的字面 \n / \N 解码成真实换行（渲染层会自动调用，通常无需手动使用）。 */
   public static String decodeNewlines(String raw) {
      return TextEscapes.decodeNewlines(raw);
   }

   // ---------- v0.2.6：多格式共存 / 首选格式 / {lang:} 本地化 ----------

   /**
    * 第三方模组在代码里内嵌一张字幕表。它会作为 {@code INLINE} 变体与同 id 的文件变体共存，
    * 且不受 {@code /subtitles reload} 影响（不会被扫描清理）。
    */
   public static void registerEmbeddedSubtitle(String id, SubtitleTable table) {
      SubtitleLibrary.registerEmbedded(id, table);
   }

   /**
    * 第三方模组在代码里内嵌一段指定格式的文本（会先解析成表再注册为 INLINE 变体）。
    * 适合把 {@code .sfst} / {@code .srt} / {@code .lrc} / {@code .json} 原文直接写进代码。
    */
   public static void registerEmbeddedSubtitle(String id, SubtitleFormat format, String content) {
      if (format == null || content == null) {
         return;
      }
      SubtitleTable table = SubtitleLibraryLoader.parse(id, format, content, "normal", "default");
      if (table != null) {
         SubtitleLibrary.registerEmbedded(id, table);
      }
   }

   public static void removeEmbeddedSubtitle(String id) {
      SubtitleLibrary.removeEmbedded(id);
   }

   /**
    * 第三方模组指定全局默认字幕格式（{@code API_GLOBAL} 层）。
    * 优先级低于分组 {@code root.json}、资源包覆盖与玩家偏好；不设置时内置默认即 {@code srt}。
    */
   public static void setDefaultSubtitleFormat(SubtitleFormat format) {
      SubtitleLibrary.setDefaultFormat(SubtitleLibrary.PreferenceSource.API_GLOBAL, format);
   }

   public static void setDefaultSubtitleFormat(String format) {
      setDefaultSubtitleFormat(SubtitleFormat.from(format));
   }

   /** 没有逐条偏好时实际生效的全局默认格式（受资源包 / 分组 / 代码设置影响）。 */
   public static SubtitleFormat defaultSubtitleFormat() {
      return SubtitleLibrary.preferredFormat(null);
   }

   /** 玩家（或第三方模组）修改某条字幕的首选格式，并写入 config 目录持久化。 */
   public static void setPreferredSubtitleFormat(String id, SubtitleFormat format) {
      if (id == null || format == null) {
         return;
      }
      try {
         SubtitleLibraryScanner.writePlayerPreference(StyleConfigLoader.configRoot(), id, format);
      } catch (Exception e) {
         // 写盘失败时至少让当前会话生效
         SubtitleLibrary.setPreferred(id, SubtitleLibrary.PreferenceSource.PLAYER, format);
      }
   }

   public static void setPreferredSubtitleFormat(String id, String format) {
      SubtitleFormat parsed = SubtitleFormat.from(format);
      if (parsed != null) {
         setPreferredSubtitleFormat(id, parsed);
      }
   }

   public static SubtitleFormat preferredSubtitleFormat(String id) {
      return SubtitleLibrary.preferredFormat(id);
   }

   public static Set<SubtitleFormat> subtitleFormats(String id) {
      return SubtitleLibrary.availableFormats(id);
   }

   /** 列出全部已注册字幕（含可用格式、当前首选格式与来源）。 */
   public static List<SubtitleLibrary.Entry> registeredSubtitles() {
      return SubtitleLibrary.snapshot();
   }

   /** 按已注册字幕 id 播放（自动按首选格式选一份，缺失则回落）。 */
   public static SubtitleTable playSubtitle(String id, String typeOverride) {
      SubtitleLibraryLoader.refreshResourcePackOverrides();
      SubtitleTable table = SubtitleLibraryLoader.load(id, typeOverride, "default");
      if (table == null) {
         throw new IllegalArgumentException("Subtitle id not registered: " + id);
      }
      String triggerType = typeOverride != null && !typeOverride.isBlank() ? typeOverride : table.getDefaultType();
      trigger(triggerType, table);
      return table;
   }

   public static void playSubtitle(String id) {
      playSubtitle(id, null);
   }

   /** 手动展开 {@code {lang:键名}}（渲染层 / 导出层会自动调用，通常无需手动使用）。 */
   public static String expandLang(String raw) {
      return LangTagExpander.expand(raw);
   }

   /** 注入自定义的语言查询（默认由客户端启动流程注入原版 I18n）。 */
   public static void setLangTranslator(Function<String, String> translator) {
      LangTagExpander.setDefaultTranslator(translator);
   }

   public static void reloadSubtitleLibrary() {
      SubtitleLibraryLoader.reload();
   }

   // ---------- v1.0.2：虚拟幕布（screen / 摄像机绑定） ----------

   /**
    * 注册一块已知幕布（宿主 CG 系统的"摄像机画面"）。全屏幕布用
    * {@link sfmod.cinematic_subtitles.screen.CinemaScreen#fullscreen}，
    * 画幅窗（画中画 / 多屏 tile）用 {@code window(id, x, y, w, h)}。
    */
   public static void declareScreen(sfmod.cinematic_subtitles.screen.CinemaScreen screen) {
      sfmod.cinematic_subtitles.screen.ScreenStage.declare(screen);
   }

   /** 注册一块全屏主画面幕布。 */
   public static void declareScreen(String id) {
      sfmod.cinematic_subtitles.screen.ScreenStage.declare(id);
   }

   /**
    * 声明本帧活跃幕布（宿主每帧调用；幕布按 order 升序渲染，字幕叠在底层画幅之上）。
    * 快照带 TTL（约 600ms），宿主停止刷新后绑定幕布的字幕自动不再渲染。
    */
   public static void setActiveScreens(List<sfmod.cinematic_subtitles.screen.CinemaScreen> screens) {
      sfmod.cinematic_subtitles.screen.ScreenStage.setActive(screens);
   }

   /** 便捷重载：声明一块全屏活跃主画面。 */
   public static void setActiveScreen(String id) {
      sfmod.cinematic_subtitles.screen.ScreenStage.setActive(
         sfmod.cinematic_subtitles.screen.CinemaScreen.fullscreen(id));
   }

   /** 便捷重载：声明一块活跃画幅窗（x/y/w/h 为 GUI 坐标）。 */
   public static void setActiveScreen(String id, int x, int y, int width, int height) {
      sfmod.cinematic_subtitles.screen.ScreenStage.setActive(
         sfmod.cinematic_subtitles.screen.CinemaScreen.window(id, x, y, width, height));
   }

   /** 清空活跃幕布快照（演出结束 / 幕布关闭时调用）。 */
   public static void clearActiveScreens() {
      sfmod.cinematic_subtitles.screen.ScreenStage.clearActive();
   }

   /** 注册第三方幕布提供者（多屏演出模组：每帧并入活跃快照）。 */
   public static void registerScreenProvider(sfmod.cinematic_subtitles.screen.ScreenProvider provider) {
      sfmod.cinematic_subtitles.screen.ScreenStage.registerProvider(provider);
   }

   /** 注销第三方幕布提供者。 */
   public static void unregisterScreenProvider(sfmod.cinematic_subtitles.screen.ScreenProvider provider) {
      sfmod.cinematic_subtitles.screen.ScreenStage.unregisterProvider(provider);
   }

   /** 当帧活跃幕布快照（含 provider）。 */
   public static List<sfmod.cinematic_subtitles.screen.CinemaScreen> activeScreens() {
      return sfmod.cinematic_subtitles.screen.ScreenStage.activeSnapshot();
   }

   /** 已知幕布 id 列表。 */
   public static List<String> declaredScreens() {
      return sfmod.cinematic_subtitles.screen.ScreenStage.declaredIds();
   }

   /**
    * 分镜表约定接口：把<b>字幕类型</b>绑定到幕布白名单——
    * {@code bindTypeToScreen("sys", "plot4_harbinger_fp")} 让系统行只落在先驱者视角幕布上，
    * 对话特写等非系统画面完全不渲染。传 null / 空数组解除绑定。
    *
    * @return 类型未注册返回 false
    */
   public static boolean bindTypeToScreen(String type, String... screens) {
      return sfmod.cinematic_subtitles.screen.ScreenStage.bindTypeToScreen(type, screens);
   }

   /** 查询字幕类型绑定的幕布白名单（未注册返回 null）。 */
   public static List<String> boundScreens(String type) {
      return sfmod.cinematic_subtitles.screen.ScreenStage.boundScreens(type);
   }

   // ---------- v1.0.2：字体特效（fontfx，shooting_star 风格）注册 / 获取 / 导出 ----------

   /**
    * 注册一个字体特效（shooting star 那样的字体演出）。纯 CPU 路径实现 {@code FontEffect} 即可；
    * 需要 shader 的第三方特效让同一个类额外实现
    * {@code sfmod.cinematic_subtitles.render.FontFxRenderHook}（pre/post 钩子拿 GuiGraphics 做 GL 操作）。
    */
   public static void registerFontEffect(sfmod.cinematic_subtitles.fontfx.FontEffect effect) {
      sfmod.cinematic_subtitles.fontfx.FontEffectRegistry.register(effect);
   }

   /** 注销一个字体特效。 */
   public static void unregisterFontEffect(String id) {
      sfmod.cinematic_subtitles.fontfx.FontEffectRegistry.unregister(id);
   }

   /** 取一个字体特效（原对象，非副本）；未注册返回 null。 */
   public static sfmod.cinematic_subtitles.fontfx.FontEffect fontEffect(String id) {
      return sfmod.cinematic_subtitles.fontfx.FontEffectRegistry.get(id);
   }

   /** 列出全部已注册字体特效 id。 */
   public static List<String> fontEffects() {
      return sfmod.cinematic_subtitles.fontfx.FontEffectRegistry.ids();
   }

   /** 导出一个内置字体特效到 fontfx/ 目录（支持全部内置 kind）；返回文件路径。 */
   public static Path exportFontEffect(String id) throws IOException {
      sfmod.cinematic_subtitles.fontfx.FontEffect effect =
         sfmod.cinematic_subtitles.fontfx.FontEffectRegistry.get(id);
      if (effect == null) {
         throw new IllegalArgumentException("Font effect not registered: " + id);
      }
      if (!(effect instanceof sfmod.cinematic_subtitles.fontfx.ShootingStarFx)
         && !(effect instanceof sfmod.cinematic_subtitles.fontfx.GlitchShiftFx)
         && !(effect instanceof sfmod.cinematic_subtitles.fontfx.PerCharFx)
         && !(effect instanceof sfmod.cinematic_subtitles.fontfx.ExtrudeFx)
         && !(effect instanceof sfmod.cinematic_subtitles.fontfx.BloomFx)) {
         throw new IllegalArgumentException("Only built-in font effects can be exported: " + id);
      }
      return sfmod.cinematic_subtitles.config.ConfigExporter.exportFontFx(effect);
   }

   // ---------- v1.0.2：字体纹理平滑（shooting star 式放大不锯齿） ----------

   /** 开 / 关字体纹理线性过滤（配置 {@code font.smooth_scaling} 的运行时入口）。 */
   public static void setFontSmoothing(boolean enabled) {
      sfmod.cinematic_subtitles.render.FontSmoothingBridge.setEnabled(enabled);
   }

   /** 当前字体纹理平滑开关状态。 */
   public static boolean fontSmoothing() {
      return sfmod.cinematic_subtitles.render.FontSmoothingBridge.enabled();
   }

   // ---------- v1.1.0：世界空间投影字幕 / 贴花（world3d，纯客户端） ----------

   /** 添加一条世界空间字幕 / 贴花（图片 / GIF / 文本统一走 WorldSurface）。 */
   public static void addWorldSurface(sfmod.cinematic_subtitles.world3d.WorldSurface surface) {
      sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.add(surface);
   }

   /** 移除一条世界空间字幕 / 贴花。 */
   public static sfmod.cinematic_subtitles.world3d.WorldSurface removeWorldSurface(String id) {
      return sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.remove(id);
   }

   /** 取一条世界空间字幕 / 贴花。 */
   public static sfmod.cinematic_subtitles.world3d.WorldSurface worldSurface(String id) {
      return sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.get(id);
   }

   /** 全部世界空间字幕 / 贴花。 */
   public static java.util.List<sfmod.cinematic_subtitles.world3d.WorldSurface> worldSurfaces() {
      return sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.all();
   }

   /** 按标签批量提取世界空间字幕 / 贴花。 */
   public static java.util.List<sfmod.cinematic_subtitles.world3d.WorldSurface> worldSurfacesByTag(String tag) {
      return sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.byTag(tag);
   }

   /** 按标签批量替换为指定的一条世界字幕（返回被替换数量）。 */
   public static int replaceWorldSurfacesByTag(String tag, sfmod.cinematic_subtitles.world3d.WorldSurface replacement) {
      return sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.replaceByTag(tag, replacement);
   }

   /** 清空全部世界空间字幕 / 贴花与擦除运行时状态。 */
   public static void clearWorldSurfaces() {
      sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.clear();
      sfmod.cinematic_subtitles.render.WorldSpaceRenderer.reset();
   }

   /** 给一个场景元素（实体 uuid / 名称 / 代码元素 id）打上 text_mask 遮挡标记。 */
   public static void markTextMask(String elementId) {
      sfmod.cinematic_subtitles.world3d.TextMaskRegistry.mark(elementId);
   }

   /** 移除一个元素的 text_mask 标记。 */
   public static void unmarkTextMask(String elementId) {
      sfmod.cinematic_subtitles.world3d.TextMaskRegistry.unmark(elementId);
   }

   /** 该元素是否持有 text_mask 标记。 */
   public static boolean hasTextMask(String elementId) {
      return sfmod.cinematic_subtitles.world3d.TextMaskRegistry.isMarked(elementId);
   }

   /** 从字幕文本中提取 {tag="..."} 标签。 */
   public static java.util.List<String> extractTags(String raw) {
      return sfmod.cinematic_subtitles.world3d.ScriptTransform.extractTags(raw);
   }

   /**
    * 按标签批量提取字幕行，并替换为指定单条字幕文件（返回新表与被替换行数）。
    */
   public static sfmod.cinematic_subtitles.world3d.ScriptTransform.ReplaceResult replaceTaggedSubtitles(
      SubtitleTable table, String tag, SubtitleTable replacement
   ) {
      return sfmod.cinematic_subtitles.world3d.ScriptTransform.replaceTagged(table, tag, replacement);
   }

   /**
    * 多 style 合并：同 style 时间轴重叠时下一条整条替换上一条；异 style 并行保留。
    */
   public static sfmod.cinematic_subtitles.world3d.ScriptTransform.MergeResult mergeStyles(SubtitleTable table) {
      return sfmod.cinematic_subtitles.world3d.ScriptTransform.mergeStyles(table, null);
   }

   // ---------- v1.1.1：3D 特效字幕（时间轴坐标 / 旋转轴 / 厚度 / shooting star 特效） ----------

   /** 解析选项串（key=value ...）为 3dfx 命令配置（开发者可用来自定义解析后自行构建）。 */
   public static sfmod.cinematic_subtitles.world3d.Command3dfxOptions parse3dfxOptions(String raw) {
      return sfmod.cinematic_subtitles.world3d.Command3dfxOptions.parse(raw);
   }

   /**
    * 一步添加一条世界内投影的 3D 特效字幕。
    *
    * @param id       唯一 id
    * @param text     文本内容
    * @param options  选项串（pos / relative / face / thickness / fx / spin / motion / erase 等）
    * @param base     相对坐标基准点（世界坐标，relative=true 时叠加；传 null = 用绝对坐标）
    */
   public static sfmod.cinematic_subtitles.world3d.WorldSurface add3dfxSubtitle(
      String id, String text, String options, double[] base
   ) {
      sfmod.cinematic_subtitles.world3d.Command3dfxOptions o =
         sfmod.cinematic_subtitles.world3d.Command3dfxOptions.parse(options);
      sfmod.cinematic_subtitles.world3d.WorldSurface surface = o.toSurface(id, text, base);
      addWorldSurface(surface);
      return surface;
   }

   /** 解析世界坐标运动轨道紧凑串（time@x,y,z,yaw,pitch,roll[^posEase|rotEase];...）。 */
   public static sfmod.cinematic_subtitles.world3d.WorldMotionTrack parseWorldMotion(String raw) {
      return sfmod.cinematic_subtitles.world3d.WorldMotionTrack.parseCompact(raw);
   }

   /** 按名称解析运动模式（缓动曲线）：linear / ease_in_out / bounce_out / elastic_in ... */
   public static java.util.function.DoubleUnaryOperator motionEase(String name) {
      return sfmod.cinematic_subtitles.world3d.MotionEase.ease(name);
   }

   /** 给已解析轨道统一套用运动模式；posMode / rotMode 可为 null（表示该通道沿用原值）。 */
   public static sfmod.cinematic_subtitles.world3d.WorldMotionTrack applyMotionEase(
      sfmod.cinematic_subtitles.world3d.WorldMotionTrack track, String posMode, String rotMode) {
      return track == null ? null : track.withEase(posMode, rotMode);
   }

   // ---------- v1.1.2：字幕分段呈现（{segmentation:间隔秒}） ----------

   /** 检测文本是否含 {@code {segmentation:间隔秒}} 分段标记。 */
   public static boolean hasSegmentation(String raw) {
      return sfmod.cinematic_subtitles.text.SegmentationSplit.hasSegmentation(raw);
   }

   /** 把分段标记转义掉，返回拼接后的连续文本（供导出 / 纯文本显示）。 */
   public static String stripSegmentation(String raw) {
      return sfmod.cinematic_subtitles.text.SegmentationSplit.strip(raw);
   }

   /** 把含分段标记的文本拆成各段（文本 + 相对上一段的间隔秒）。 */
   public static java.util.List<sfmod.cinematic_subtitles.text.SegmentationSplit.Segment> splitSegmentation(String raw) {
      return sfmod.cinematic_subtitles.text.SegmentationSplit.split(raw);
   }

   /**
    * 计算某句开始后 localSeconds 秒时应显示的文本（分段门控）。
    * typeSeconds &le; 0 表示后段到点后整段立即出现。
    */
   public static String revealSegmentation(String raw, double localSeconds, double typeSeconds) {
      return sfmod.cinematic_subtitles.text.SegmentationReveal.reveal(raw, localSeconds, typeSeconds).text;
   }
}
