package sfmod.cinematic_subtitles.fontfx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v1.0.2：字体特效注册表。内置预设、第三方 Java 注册（含 shader 钩子实现）、
 * JSON 工厂（{@code fontfx/*.json}）与 {@code extends} 继承链。纯 Java。
 */
public final class FontEffectRegistry {
   private static final Map<String, FontEffect> REGISTRY = new LinkedHashMap<>();

   private FontEffectRegistry() {
   }

   public static void register(FontEffect effect) {
      if (effect != null && effect.id() != null && !effect.id().isBlank()) {
         REGISTRY.put(effect.id().trim().toLowerCase(), effect);
      } else {
         throw new IllegalArgumentException("Font effect id must not be empty");
      }
   }

   public static void unregister(String id) {
      if (id != null) {
         REGISTRY.remove(id.trim().toLowerCase());
      }
   }

   /** 按 id 取特效；未注册返回 null（渲染层安全回落：无特效）。 */
   public static FontEffect get(String id) {
      if (id == null || id.isBlank()) {
         return null;
      }
      return REGISTRY.get(id.trim().toLowerCase());
   }

   public static boolean contains(String id) {
      return id != null && REGISTRY.containsKey(id.trim().toLowerCase());
   }

   public static List<String> ids() {
      return Collections.unmodifiableList(new ArrayList<>(REGISTRY.keySet()));
   }

   public static void clear() {
      REGISTRY.clear();
   }

   /** 注册内置预设（随模组附带）。 */
   public static void registerBuiltins() {
      REGISTRY.clear();
      // shooting star 系（v1.0.2）
      register(ShootingStarFx.defaults());
      register(ShootingStarFx.golden());
      register(ShootingStarFx.vertical());
      // glitch 故障错位系（v1.0.2）：CPU 三档 + shader 档
      register(GlitchShiftFx.defaults());
      register(GlitchShiftFx.heavy());
      register(GlitchShiftFx.mild());
      register(GlitchShiftFx.shaderDefaults());
      // SDF 风格单字动画系（v1.0.2）
      register(PerCharFx.slam());
      register(PerCharFx.wave());
      register(PerCharFx.scatter());
      // 立体化（v1.0.2）
      register(ExtrudeFx.defaults());
      register(ExtrudeFx.boss());
      // bloom 辉光（v1.0.2）
      register(BloomFx.defaults());
      register(BloomFx.intense());
   }
}
