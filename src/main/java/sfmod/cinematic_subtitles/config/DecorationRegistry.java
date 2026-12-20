package sfmod.cinematic_subtitles.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v1.0.1：装饰特效注册表（独立 {@code decorates} 效果）。支持内置预设、第三方注册、
 * 以及 {@code extends} 继承链解析。纯 Java，不依赖 MC / Forge / Gson。
 */
public final class DecorationRegistry {
   private static final Map<String, DecorationEffect> REGISTRY = new LinkedHashMap<>();

   private DecorationRegistry() {
   }

   public static void register(DecorationEffect effect) {
      if (effect != null && effect.getId() != null && !effect.getId().isBlank()) {
         REGISTRY.put(effect.getId().toLowerCase(), effect);
      }
   }

   public static DecorationEffect get(String id) {
      if (id == null || id.isBlank()) {
         return null;
      }
      DecorationEffect raw = REGISTRY.get(id.trim().toLowerCase());
      if (raw == null) {
         return null;
      }
      // 解析 extends 链（最多 8 层防循环）
      DecorationEffect resolved = raw;
      for (int i = 0; i < 8 && !resolved.getExtends().isEmpty(); i++) {
         DecorationEffect base = REGISTRY.get(resolved.getExtends().toLowerCase());
         if (base == null || base == resolved) {
            break;
         }
         resolved = resolved.overlay(base);
      }
      return resolved.copy();
   }

   public static List<String> ids() {
      return Collections.unmodifiableList(new ArrayList<>(REGISTRY.keySet()));
   }

   public static boolean contains(String id) {
      return id != null && REGISTRY.containsKey(id.trim().toLowerCase());
   }

   public static void clear() {
      REGISTRY.clear();
   }

   /** 注册内置装饰预设（随模组附带）。 */
   public static void registerBuiltins() {
      REGISTRY.clear();
      register(spinRunes());
      register(floatSparkles());
      register(pulseHalo());
   }

   private static DecorationEffect spinRunes() {
      DecorationEffect d = new DecorationEffect();
      d.setId("spin_runes");
      d.setPath("textures/demo_badge.png");
      d.setSource(InlineImage.Source.RESOURCE);
      d.setWidth(20.0F);
      d.setHeight(20.0F);
      d.setAnchor(Anchor.CENTER_LEFT);
      d.setOffsetX(-18.0F);
      d.setAmplitudeY(4.0F);
      d.setSpeedY(0.7F);
      d.setAmplitudeDeg(360.0F);
      d.setSpeedDeg(0.15F);
      d.setFront(true);
      d.setSourceLabel("builtin");
      return d;
   }

   private static DecorationEffect floatSparkles() {
      DecorationEffect d = new DecorationEffect();
      d.setId("float_sparkles");
      d.setPath("textures/demo_badge.gif");
      d.setSource(InlineImage.Source.RESOURCE);
      d.setWidth(16.0F);
      d.setHeight(16.0F);
      d.setFps(12.0);
      d.setAnchor(Anchor.CENTER_RIGHT);
      d.setOffsetX(18.0F);
      d.setAmplitudeY(8.0F);
      d.setSpeedY(0.9F);
      d.setAmplitudeScale(0.2F);
      d.setSpeedScale(0.6F);
      d.setAlpha(0.85F);
      d.setFront(false);
      d.setSourceLabel("builtin");
      return d;
   }

   private static DecorationEffect pulseHalo() {
      DecorationEffect d = new DecorationEffect();
      d.setId("pulse_halo");
      d.setPath("textures/demo_badge.png");
      d.setSource(InlineImage.Source.RESOURCE);
      d.setWidth(1.0F);
      d.setHeight(1.0F);
      d.setRelativeSize(true);
      d.setAnchor(Anchor.CENTER);
      d.setAmplitudeScale(0.12F);
      d.setSpeedScale(0.5F);
      d.setAlpha(0.35F);
      d.setFront(false);
      d.setSourceLabel("builtin");
      return d;
   }
}
