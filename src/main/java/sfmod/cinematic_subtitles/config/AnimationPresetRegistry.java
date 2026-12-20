package sfmod.cinematic_subtitles.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * v1.0.0：**动画方案注册表**。与 {@link SubtitleTypeRegistry}（字形样式注册表）并列。
 *
 * <p>这里注册的是「可序列化、可导出」的动画配置方案（{@link AnimationPreset}），
 * 与 {@code animation.AnimationRegistry} 里注册的「动画算法工厂」是两个层次：
 * 后者把 preset 名映射到一段渲染代码，前者描述某个 id 用哪几段算法、多少时长、哪些参数。</p>
 *
 * <p>{@link #get(String)} 会递归解析 {@code extends} 继承链：先拿基底，再逐层覆盖，
 * 因此第三方只要写「extends: 内置预设 id + 少量覆盖」就能派生全新风格，
 * 同时又能用 {@link AnimationPreset#getCustomParams()} 携带自己的配置完整注册 / 导出。</p>
 *
 * <p>纯 Java，不依赖 Minecraft / Forge / Gson。</p>
 */
public final class AnimationPresetRegistry {
   private static final Map<String, AnimationPreset> REGISTRY = new ConcurrentHashMap<>();

   private AnimationPresetRegistry() {
   }

   private static String key(String id) {
      return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
   }

   public static void register(AnimationPreset preset) {
      if (preset != null && preset.getId() != null && !preset.getId().isBlank()) {
         REGISTRY.put(key(preset.getId()), preset);
      } else {
         throw new IllegalArgumentException("Animation preset id must not be empty");
      }
   }

   /** 别名注册：把同一个方案挂到另一个 id（便于第三方复用本模组预设的名字）。 */
   public static void registerAlias(String alias, String targetId) {
      AnimationPreset target = get(targetId);
      if (target != null && alias != null && !alias.isBlank()) {
         AnimationPreset copy = target.copy();
         copy.setId(alias.trim());
         REGISTRY.put(key(alias), copy);
      }
   }

   public static boolean contains(String id) {
      return id != null && REGISTRY.containsKey(key(id));
   }

   /** 直接取原始注册对象（不解析继承）。 */
   public static AnimationPreset raw(String id) {
      return id == null ? null : REGISTRY.get(key(id));
   }

   /** 解析继承链后返回一份独立方案；未注册返回 null。 */
   public static AnimationPreset get(String id) {
      if (id == null) {
         return null;
      }
      AnimationPreset preset = REGISTRY.get(key(id));
      if (preset == null) {
         return null;
      }
      return resolve(preset, new HashSet<>());
   }

   private static AnimationPreset resolve(AnimationPreset preset, Set<String> visiting) {
      AnimationPreset out = preset.copy();
      String parentId = out.getExtendsPreset();
      if (parentId.isEmpty() || !visiting.add(key(parentId))) {
         return out;
      }
      AnimationPreset parent = REGISTRY.get(key(parentId));
      if (parent != null) {
         return out.overlay(resolve(parent, visiting));
      }
      return out;
   }

   public static Map<String, AnimationPreset> all() {
      Map<String, AnimationPreset> out = new LinkedHashMap<>();
      List<String> keys = new ArrayList<>(REGISTRY.keySet());
      Collections.sort(keys);
      for (String k : keys) {
         AnimationPreset p = REGISTRY.get(k);
         out.put(p.getId(), p);
      }
      return Collections.unmodifiableMap(out);
   }

   /** 列出全部已注册 id（原始 id，已解析继承的名字）。 */
   public static List<String> ids() {
      List<String> out = new ArrayList<>();
      for (AnimationPreset p : all().values()) {
         out.add(p.getId());
      }
      return Collections.unmodifiableList(out);
   }

   public static int size() {
      return REGISTRY.size();
   }

   public static void clear() {
      REGISTRY.clear();
      registerBuiltins();
   }

   /**
    * 注册一组内置方案。这些预设的 entry / exit preset 名都指向
    * {@code animation.AnimationRegistry} 里已有的算法工厂，因此开箱即用。
    */
   public static void registerBuiltins() {
      // 霓虹闪烁入场 + 淡出 + 常驻炫光
      AnimationPreset neon = new AnimationPreset("neon_intro");
      neon.setEntry(new AnimationConfig("neon_flicker", 900).withParam("flicker_count", 3).withParam("stable_brightness", 1.0));
      neon.setExit(new AnimationConfig("fade_out", 400));
      IdleAnimationConfig shimmer = new IdleAnimationConfig();
      shimmer.setPreset("shimmer");
      neon.setIdle(shimmer);
      neon.setSource("builtin");
      register(neon);

      // 打字机入场 + 粒子消散出场
      AnimationPreset typewriter = new AnimationPreset("typewriter_reveal");
      typewriter.setEntry(new AnimationConfig("typewriter", 1200));
      typewriter.setExit(new AnimationConfig("particle_dissolve", 600));
      typewriter.setSource("builtin");
      register(typewriter);

      // 弹进入场 + 淡出 + 震动常驻
      AnimationPreset popShake = new AnimationPreset("pop_shake");
      popShake.setEntry(new AnimationConfig("scale_pop", 450));
      popShake.setExit(new AnimationConfig("fade_out", 350));
      IdleAnimationConfig shake = new IdleAnimationConfig();
      shake.setPreset("shake");
      popShake.setIdle(shake);
      popShake.setSource("builtin");
      register(popShake);

      // 故障入场 + 故障消散
      AnimationPreset glitch = new AnimationPreset("glitch_cut");
      glitch.setEntry(new AnimationConfig("glitch", 500).withParam("amplitude", 5.0));
      glitch.setExit(new AnimationConfig("particle_dissolve", 500));
      glitch.setSource("builtin");
      register(glitch);

      // 上浮淡入 + 淡出 + 呼吸闪烁常驻
      AnimationPreset softBlink = new AnimationPreset("soft_blink");
      softBlink.setEntry(new AnimationConfig("fade_up", 600).withParam("distance", 18.0));
      softBlink.setExit(new AnimationConfig("fade_out", 500));
      IdleAnimationConfig blink = new IdleAnimationConfig();
      blink.setPreset("blink");
      blink.setPeriod(1400);
      blink.setMinAlpha(0.45F);
      softBlink.setIdle(blink);
      softBlink.setSource("builtin");
      register(softBlink);
   }

   static {
      registerBuiltins();
   }
}
