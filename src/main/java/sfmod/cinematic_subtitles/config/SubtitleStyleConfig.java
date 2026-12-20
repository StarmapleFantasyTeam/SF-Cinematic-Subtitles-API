package sfmod.cinematic_subtitles.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SubtitleStyleConfig {
   private String type;
   /** 本样式私有的颜色标签表，优先级高于全局 color_tags.json。 */
   private Map<String, Integer> colorTags = new LinkedHashMap<>();
   private FontConfig font = new FontConfig();
   private LayoutConfig layout = new LayoutConfig();
   private AnimationConfig entryAnimation = new AnimationConfig("fade_in", 500);
   private AnimationConfig exitAnimation = new AnimationConfig("fade_out", 500);
   /** v0.2.3：显示时常驻动画（抖动 / 闪烁 / 炫光），每个 type 独立配置。 */
   private IdleAnimationConfig idleAnimation = new IdleAnimationConfig();
   /** v0.2.5：关键帧轨道（移动 / 缩放 / 旋转 / 渐变），时间基准为该句出现的时刻；null = 未配置。 */
   private KeyframeTrack keyframes;
   /** v0.2.5：字幕周围粒子特效；null = 未配置。 */
   private ParticleConfig particles;
   /** v0.2.5：自定义发光特效（颜色 / 半径 / 强度 / 呼吸脉冲）；null = 未配置。 */
   private GlowConfig glowEffect;
   private int perLineDuration = 0;
   private String language = "";
   private SubtitleStyleConfig.InterruptMode interruptMode = SubtitleStyleConfig.InterruptMode.FADE_OUT;
   private CreditsConfig credits;
   /** v1.0.0：外置动画方案引用（动画注册 id）。为空时样式动画就地生效；非空时渲染期由 AnimationPreset 覆盖。 */
   private String animationRef = "";
   /** v1.0.1：附加的独立装饰特效 id（decorates 注册 id）；为空时不绘制装饰。 */
   private String decorateRef = "";
   /** v1.0.2：虚拟幕布白名单（screen id 列表）。空 = 不绑定（全屏渲染）；非空 = 只在白名单幕布上渲染。 */
   private List<String> screenBind = new ArrayList<>();
   /** v1.0.2：字体特效注册 id（fontfx，如 shooting_star）；为空 = 无字体特效。 */
   private String fontFx = "";
   /** v1.0.0：可选基底样式 id——第三方可「基于本模组自研样式」扩展，仅覆盖自己关心的字形参数。 */
   private String extendsStyle = "";
   /** v1.0.0：第三方自定义参数，注册后随样式一并导出，原样写回 JSON。 */
   private final Map<String, Object> customParams = new LinkedHashMap<>();

   public String getType() {
      return this.type;
   }

   public void setType(String type) {
      this.type = type;
   }

   public FontConfig getFont() {
      return this.font;
   }

   public void setFont(FontConfig font) {
      this.font = font;
   }

   public LayoutConfig getLayout() {
      return this.layout;
   }

   public void setLayout(LayoutConfig layout) {
      this.layout = layout;
   }

   public AnimationConfig getEntryAnimation() {
      return this.entryAnimation;
   }

   public void setEntryAnimation(AnimationConfig entryAnimation) {
      this.entryAnimation = entryAnimation;
   }

   public AnimationConfig getExitAnimation() {
      return this.exitAnimation;
   }

   public void setExitAnimation(AnimationConfig exitAnimation) {
      this.exitAnimation = exitAnimation;
   }

   /** 显示时常驻动画配置（可能为 null 表示未配置）。 */
   public IdleAnimationConfig getIdleAnimation() {
      return this.idleAnimation;
   }

   public void setIdleAnimation(IdleAnimationConfig idleAnimation) {
      this.idleAnimation = idleAnimation;
   }

   /** v0.2.5：关键帧轨道（可能为 null 表示未配置）。 */
   public KeyframeTrack getKeyframes() {
      return this.keyframes;
   }

   public void setKeyframes(KeyframeTrack keyframes) {
      this.keyframes = keyframes;
   }

   /** v0.2.5：字幕周围粒子特效配置（可能为 null 表示未配置）。 */
   public ParticleConfig getParticles() {
      return this.particles;
   }

   public void setParticles(ParticleConfig particles) {
      this.particles = particles;
   }

   /** v0.2.5：自定义发光特效配置（可能为 null 表示未配置）。 */
   public GlowConfig getGlowEffect() {
      return this.glowEffect;
   }

   public void setGlowEffect(GlowConfig glowEffect) {
      this.glowEffect = glowEffect;
   }

   public int getPerLineDuration() {
      return this.perLineDuration;
   }

   public void setPerLineDuration(int perLineDuration) {
      this.perLineDuration = perLineDuration;
   }

   public String getLanguage() {
      return this.language;
   }

   public void setLanguage(String language) {
      this.language = language;
   }

   public SubtitleStyleConfig.InterruptMode getInterruptMode() {
      return this.interruptMode;
   }

   public void setInterruptMode(SubtitleStyleConfig.InterruptMode interruptMode) {
      this.interruptMode = interruptMode;
   }

   public CreditsConfig getCredits() {
      return this.credits;
   }

   public void setCredits(CreditsConfig credits) {
      this.credits = credits;
   }

   public boolean isCredits() {
      return this.credits != null || "credits".equalsIgnoreCase(this.type);
   }

   /** v1.0.0：外置动画方案引用 id（可能为 null / 空）。 */
   public String getAnimationRef() {
      return this.animationRef;
   }

   public void setAnimationRef(String animationRef) {
      this.animationRef = animationRef == null ? "" : animationRef.trim();
   }

   /** v1.0.1：附加装饰特效 id（可能为 null / 空）。 */
   public String getDecorateRef() {
      return this.decorateRef;
   }

   public void setDecorateRef(String decorateRef) {
      this.decorateRef = decorateRef == null ? "" : decorateRef.trim();
   }

   /** v1.0.2：虚拟幕布白名单（只读；空 = 不绑定，全屏渲染）。 */
   public List<String> getScreenBind() {
      return Collections.unmodifiableList(this.screenBind);
   }

   public void setScreenBind(List<String> screenBind) {
      this.screenBind = new ArrayList<>();
      if (screenBind != null) {
         for (String id : screenBind) {
            if (id != null && !id.isBlank()) {
               this.screenBind.add(id.trim());
            }
         }
      }
   }

   /** 便捷方法：追加一个幕布 id 到白名单。 */
   public void addScreenBind(String screenId) {
      if (screenId != null && !screenId.isBlank() && !this.screenBind.contains(screenId.trim())) {
         this.screenBind.add(screenId.trim());
      }
   }

   /** v1.0.2：字体特效注册 id（可能为 null / 空）。 */
   public String getFontFx() {
      return this.fontFx;
   }

   public void setFontFx(String fontFx) {
      this.fontFx = fontFx == null ? "" : fontFx.trim();
   }

   /** v1.0.0：基底样式 id（可能为 null / 空）。 */
   public String getExtendsStyle() {
      return this.extendsStyle;
   }

   public void setExtendsStyle(String extendsStyle) {
      this.extendsStyle = extendsStyle == null ? "" : extendsStyle.trim();
   }

   /** v1.0.0：第三方自定义参数（只读）。 */
   public Map<String, Object> getCustomParams() {
      return this.customParams;
   }

   public void setCustomParam(String key, Object value) {
      if (key != null && !key.isBlank()) {
         this.customParams.put(key, value);
      }
   }

   /**
    * v1.0.0：浅拷贝一份样式（集合/对象字段共享引用，标量字段独立）。
    * 供「样式 + 外置动画方案」渲染期合成使用，避免污染注册表里的原始样式。
    */
   public SubtitleStyleConfig copy() {
      SubtitleStyleConfig c = new SubtitleStyleConfig();
      c.type = this.type;
      c.colorTags = new LinkedHashMap<>(this.colorTags);
      c.font = this.font;
      c.layout = this.layout;
      c.entryAnimation = this.entryAnimation;
      c.exitAnimation = this.exitAnimation;
      c.idleAnimation = this.idleAnimation;
      c.keyframes = this.keyframes;
      c.particles = this.particles;
      c.glowEffect = this.glowEffect;
      c.perLineDuration = this.perLineDuration;
      c.language = this.language;
      c.interruptMode = this.interruptMode;
      c.credits = this.credits;
      c.animationRef = this.animationRef;
      c.decorateRef = this.decorateRef;
      c.screenBind = new ArrayList<>(this.screenBind);
      c.fontFx = this.fontFx;
      c.extendsStyle = this.extendsStyle;
      c.customParams.putAll(this.customParams);
      return c;
   }

   /** 返回本样式的局部颜色标签表（只读）。行内 {标签} 会优先查这里。 */
   public Map<String, Integer> getColorTags() {
      return Collections.unmodifiableMap(this.colorTags);
   }

   public void setColorTags(Map<String, Integer> colorTags) {
      this.colorTags = colorTags == null ? new LinkedHashMap<>() : new LinkedHashMap<>(colorTags);
   }

   /** 便捷方法：给当前样式追加一个颜色标签。 */
   public void registerColorTag(String name, String color) {
      String key = ColorTagRegistry.normalize(name);
      if (!key.isEmpty()) {
         this.colorTags.put(key, FontConfig.parseColor(color));
      }
   }

   public static enum InterruptMode {
      FADE_OUT,
      IMMEDIATE_CLEAR,
      FREEZE;

      public static SubtitleStyleConfig.InterruptMode from(String raw, SubtitleStyleConfig.InterruptMode fallback) {
         if (raw == null) {
            return fallback;
         } else {
            String var2 = raw.trim().toLowerCase();
            switch (var2) {
               case "immediate_clear":
               case "immediate":
               case "clear":
                  return IMMEDIATE_CLEAR;
               case "freeze":
                  return FREEZE;
               case "fade_out":
               case "fade":
                  return FADE_OUT;
               default:
                  return fallback;
            }
         }
      }
   }
}
