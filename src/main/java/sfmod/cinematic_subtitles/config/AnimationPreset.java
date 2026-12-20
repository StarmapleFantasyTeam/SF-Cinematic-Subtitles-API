package sfmod.cinematic_subtitles.config;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v1.0.0：**独立的动画方案**（与字形样式彻底分离）。
 *
 * <p>样式（{@link SubtitleStyleConfig}）只负责字形层：字色 / 字号 / 排版 / 描边 /
 * 文字装饰（发光、图案装饰）/ 字体样式。动画方案只负责：</p>
 * <ul>
 *   <li>{@code entry} —— 入场动画（如霓虹闪烁出场 neon_flicker / typewriter / scale_pop）；</li>
 *   <li>{@code exit} —— 出场动画（如 fade_out / particle_dissolve）；</li>
 *   <li>{@code idle} —— 常驻动画（如震动 shake / 闪烁 blink / 炫光 shimmer）。</li>
 * </ul>
 *
 * <p>两者都可以通过独立 JSON 文件（{@code config/cinematic_subtitles/style} 与
 * {@code .../animation} 目录）或代码注册；代码注册的可以用指令原样导出为 JSON。</p>
 *
 * <p><b>第三方扩展</b>：{@link #getCustomParams()} 是一张透传参数表，第三方模组注册
 * 全新动画方案时可以塞入任意自有参数（数值 / 布尔 / 字符串 / 嵌套 Map / List），
 * 这些参数既不影响本模组渲染，也会被导出逻辑完整写回 JSON，从而"兼容自研参数导出"。
 * {@link #getExtendsPreset()} 允许第三方以本模组内置预设为基底只覆盖少量参数。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge / Gson。</p>
 */
public class AnimationPreset {
   private String id = "";
   /** 可选：继承的另一个动画方案 id（先取基底，再覆盖本方案的字段）。 */
   private String extendsPreset = "";
   private AnimationConfig entry = new AnimationConfig("fade_in", 500);
   private AnimationConfig exit = new AnimationConfig("fade_out", 500);
   private IdleAnimationConfig idle = new IdleAnimationConfig();
   /** 第三方自定义参数，导出时原样写回。 */
   private final Map<String, Object> customParams = new LinkedHashMap<>();
   /** 来源：builtin / file / api。 */
   private String source = "inline";
   /** v1.0.0：字段是否被显式设置——继承合并时只有显式设置的字段才覆盖基底。 */
   private boolean entrySet = false;
   private boolean exitSet = false;
   private boolean idleSet = false;

   public AnimationPreset() {
   }

   public AnimationPreset(String id) {
      this.id = id == null ? "" : id.trim();
   }

   public String getId() {
      return this.id;
   }

   public void setId(String id) {
      this.id = id == null ? "" : id.trim();
   }

   public String getExtendsPreset() {
      return this.extendsPreset;
   }

   public void setExtendsPreset(String extendsPreset) {
      this.extendsPreset = extendsPreset == null ? "" : extendsPreset.trim();
   }

   public AnimationConfig getEntry() {
      return this.entry;
   }

   public void setEntry(AnimationConfig entry) {
      this.entry = entry == null ? new AnimationConfig() : entry;
      this.entrySet = true;
   }

   public boolean isEntrySet() {
      return this.entrySet;
   }

   public AnimationConfig getExit() {
      return this.exit;
   }

   public void setExit(AnimationConfig exit) {
      this.exit = exit == null ? new AnimationConfig() : exit;
      this.exitSet = true;
   }

   public boolean isExitSet() {
      return this.exitSet;
   }

   public IdleAnimationConfig getIdle() {
      return this.idle;
   }

   public void setIdle(IdleAnimationConfig idle) {
      this.idle = idle == null ? new IdleAnimationConfig() : idle;
      this.idleSet = true;
   }

   public boolean isIdleSet() {
      return this.idleSet;
   }

   public Map<String, Object> getCustomParams() {
      return this.customParams;
   }

   public void setCustomParam(String key, Object value) {
      if (key != null && !key.isBlank()) {
         this.customParams.put(key, value);
      }
   }

   public String getSource() {
      return this.source;
   }

   public void setSource(String source) {
      this.source = source == null ? "inline" : source;
   }

   /** 深拷贝（第三方参数做浅层容器拷贝，值本身共享——它们被视为不可变配置）。 */
   public AnimationPreset copy() {
      AnimationPreset c = new AnimationPreset(this.id);
      c.extendsPreset = this.extendsPreset;
      c.entry = this.entry.copy();
      c.exit = this.exit.copy();
      c.idle = copyIdle(this.idle);
      c.customParams.putAll(this.customParams);
      c.source = this.source;
      c.entrySet = this.entrySet;
      c.exitSet = this.exitSet;
      c.idleSet = this.idleSet;
      return c;
   }

   /**
    * 把本方案叠加到基底之上，返回新的方案。
    * <p>只有本方案<b>显式设置</b>过的动画段才覆盖基底；未设置的段完整继承基底，
    * 且同一 preset 的 params 会逐键合并（本方案同名键覆盖），从而支持"只改一两个参数"。</p>
    */
   public AnimationPreset overlay(AnimationPreset base) {
      AnimationPreset out = base == null ? new AnimationPreset(this.id) : base.copy();
      out.id = this.id;
      if (this.entrySet) {
         if (base != null && base.entrySet && samePreset(base.entry, this.entry)) {
            AnimationConfig merged = base.entry.copy();
            for (Map.Entry<String, Double> e : this.entry.getParams().entrySet()) {
               merged.withParam(e.getKey(), e.getValue());
            }
            merged.setDuration(this.entry.getDuration());
            merged.setPreset(this.entry.getPreset());
            out.entry = merged;
         } else {
            out.entry = this.entry.copy();
         }
         out.entrySet = true;
      }
      if (this.exitSet) {
         out.exit = this.exit.copy();
         out.exitSet = true;
      }
      if (this.idleSet) {
         out.idle = copyIdle(this.idle);
         out.idleSet = true;
      }
      // 基底的自定义参数先保留，本方案同名键覆盖
      Map<String, Object> merged = new LinkedHashMap<>();
      if (base != null) {
         merged.putAll(base.customParams);
      }
      merged.putAll(this.customParams);
      out.customParams.clear();
      out.customParams.putAll(merged);
      if (this.source != null && !this.source.isBlank()) {
         out.source = this.source;
      }
      return out;
   }

   private static boolean samePreset(AnimationConfig a, AnimationConfig b) {
      if (a == null || b == null || a.getPreset() == null || b.getPreset() == null) {
         return false;
      }
      return a.getPreset().equalsIgnoreCase(b.getPreset());
   }

   /** 把本动画方案应用到一份样式副本上：显式设置的动画段才覆盖样式。 */
   public SubtitleStyleConfig applyTo(SubtitleStyleConfig style) {
      SubtitleStyleConfig target = style == null ? new SubtitleStyleConfig() : style.copy();
      if (this.entrySet) {
         target.setEntryAnimation(this.entry.copy());
      }
      if (this.exitSet) {
         target.setExitAnimation(this.exit.copy());
      }
      if (this.idleSet) {
         target.setIdleAnimation(copyIdle(this.idle));
      }
      return target;
   }

   private static IdleAnimationConfig copyIdle(IdleAnimationConfig src) {
      if (src == null) {
         return new IdleAnimationConfig();
      }
      IdleAnimationConfig c = new IdleAnimationConfig();
      c.setPreset(src.getPreset());
      c.setAmplitudeX(src.getAmplitudeX());
      c.setAmplitudeY(src.getAmplitudeY());
      c.setSpeed(src.getSpeed());
      c.setPeriod(src.getPeriod());
      c.setMinAlpha(src.getMinAlpha());
      c.setBandWidth(src.getBandWidth());
      c.setColor(src.getColor());
      c.setGap(src.getGap());
      c.setSpeedTick(src.getSpeedTick());
      return c;
   }
}
