package sfmod.cinematic_subtitles.fontfx;

import java.util.Map;

/**
 * v1.0.2：字体特效（Font Effect）—— 类似 shooting star 的"超酷字体特效"注册接口。
 *
 * <p>与入场/出场/常驻动画（animation）不同：<b>动画方案</b>管一行字幕整体的出现与消失；
 * <b>字体特效</b>管的是字本身的"演出质感"——流星划入、拖尾余辉、字符扰动、着色器滤镜等，
 * 可以与任意动画叠加。</p>
 *
 * <p>两条渲染路径：</p>
 * <ul>
 *   <li><b>CPU 路径（默认）</b>：实现 {@link #sample(Context)} 返回 {@link State}，
 *       渲染层按状态施加位移 / 缩放 / 旋转 / 渐变 / 发光，并按 {@link State} 里的拖尾参数
 *       沿运动反方向绘制多段递减亮度的错位副本（拖尾）。纯 Java、可自检、无 GL 依赖；</li>
 *   <li><b>着色器路径（第三方）</b>：额外实现 {@code sfmod.cinematic_subtitles.fontfx.FontEffectHooks}
 *       （MC 侧接口，pre/post 钩子拿 GuiGraphics），可在钩子里做任意 GL / shader 操作——
 *       第三方模组"通过 shader 着色器渲染的字体特效"由此注册进本模组。
 *       接口本体保持纯 Java（不 import MC 类），自检可覆盖。</li>
 * </ul>
 *
 * <p>特效可携带 {@code customParams}（JSON 透传 / extends 继承），求值时随 {@link Context}
 * 提供，第三方按自己的约定读取。</p>
 */
public interface FontEffect {
   /** 特效注册 id。 */
   String id();

   /**
    * v1.0.4：fx 独立样式（字体大小 / 颜色 / 字体来源等，来自 fontfx JSON 的 {@code "style"} 块）。
    *
    * <p>语义：特效字属于非常规样式——普通 {@code style_type} 只走现有 2D 字幕渲染框架；
    * 当条目启用 {@code fx_font}（只走特效字）且本特效携带 fx 样式时，字形、字号与颜色
    * 改用本配置（复用 {@link sfmod.cinematic_subtitles.config.FontConfig}：size / color /
    * source / path / oversample / shift / fallback 全部可用，字面纹理与 3D 立体等效果
    * 仍只由特效本体的状态参数驱动）。返回 null = 未配置，fx_font 条目回落沿用 style_type 的字形。</p>
    */
   default sfmod.cinematic_subtitles.config.FontConfig fxStyle() {
      return null;
   }

   /** 自定义参数（JSON customParams / extends 继承合并后的只读视图；默认空）。 */
   default Map<String, Object> customParams() {
      return Map.of();
   }

   /**
    * v1.0.2：声明本特效使用的核心着色器程序（shader 路径的内置通道）。
    *
    * <p>返回非空 id（形如 {@code cinematic_subtitles:fontfx_glitch}）时，渲染层会先把该行
    * 文字绘制到离屏帧缓冲，再用该核心 shader 采样绘制回主画面——位移 / 色差 / 撕裂等
    * 效果都在 GPU 上逐像素完成，比 CPU 叠加副本更细腻。返回空字符串（默认）则只走 CPU 路径。</p>
    *
    * <p>第三方也可以注册自己的核心 shader（名称任意），再让特效声明它——shader 加载由
    * 渲染层统一处理：先查 {@code <namespace>:<path>}，未注册时回落到 CPU 路径并记日志。</p>
    */
   default String shaderProgram() {
      return "";
   }

   /**
    * 对一行字幕求值一次（每帧每行调用，时间基准 = 该句出现以来的秒数）。
    *
    * @param context 求值上下文（年龄 / 种子 / 自定义参数 / 基础色）
    * @return 渲染状态（返回 null 视为无效果）
    */
   State sample(Context context);

   /** 求值上下文（纯 Java）。 */
   final class Context {
      /** 该句出现以来的秒数（与关键帧同一时间基准）。 */
      public final double ageSeconds;
      /** 字幕表时间轴秒数（整段 CG 内的时间）。 */
      public final double elapsedSeconds;
      /** 稳定随机种子（来自配置哈希，跨帧一致）。 */
      public final long seed;
      /** 自定义参数（customParams + fx_params 合并，第三方自行读取）。 */
      public final Map<String, Object> params;
      /** 行的纯文本长度（可用来做逐字符错峰等）。 */
      public final int charCount;
      /** 行的基础色 ARGB（行内着色后回落色）。 */
      public final int baseColor;

      public Context(double ageSeconds, double elapsedSeconds, long seed, Map<String, Object> params, int charCount, int baseColor) {
         this.ageSeconds = ageSeconds;
         this.elapsedSeconds = elapsedSeconds;
         this.seed = seed;
         this.params = params == null ? Map.of() : params;
         this.charCount = charCount;
         this.baseColor = baseColor;
      }

      /** 读自定义参数（缺省回默认值）。 */
      public double param(String key, double fallback) {
         Object value = this.params.get(key);
         if (value instanceof Number number) {
            return number.doubleValue();
         }
         try {
            return value == null ? fallback : Double.parseDouble(String.valueOf(value));
         } catch (NumberFormatException ignored) {
            return fallback;
         }
      }

      public boolean param(String key, boolean fallback) {
         Object value = this.params.get(key);
         if (value instanceof Boolean b) {
            return b;
         }
         return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value));
      }
   }

   /** 渲染状态（CPU 路径的全部输出）。 */
   final class State {
      /** 位移（像素，叠加在动画 / 关键帧之后）。 */
      public float dx = 0.0F;
      public float dy = 0.0F;
      /** 缩放（乘法叠加）。 */
      public float scale = 1.0F;
      /** 旋转（度，叠加）。 */
      public float rotationDeg = 0.0F;
      /** alpha 倍率。 */
      public float alpha = 1.0F;
      /** 发光倍率（&gt;1 头部更亮）。 */
      public float glowMultiplier = 1.0F;
      /** 基础色覆盖（0 = 不覆盖）。 */
      public int colorOverride = 0;

      // ---- 拖尾（沿运动反方向的错位副本）----
      /** 拖尾段数（0 = 无拖尾）。 */
      public int trailCount = 0;
      /** 每段拖尾相对上一段的位移（向运动反方向）。 */
      public float trailStepX = 0.0F;
      public float trailStepY = 0.0F;
      /** 第一段拖尾的 alpha 倍率。 */
      public float trailAlpha = 0.5F;
      /** 每段衰减系数（0..1，1 = 不衰减）。 */
      public float trailFalloff = 0.55F;
      /** 拖尾的发光倍率。 */
      public float trailGlow = 0.6F;

      // ---- 色差（RGB 分离重影，glitch / shader 故障感）----
      /** 色差偏移强度（像素，0 = 关闭）。渲染层据此在主体两侧画红 / 青分离重影。 */
      public float chroma = 0.0F;
      /** 色差重影的 alpha 倍率。 */
      public float chromaAlpha = 0.6F;

      // ---- 立体化（extrusion，shooting star 式立体字）----
      /** 挤出层数（0 = 关闭）。渲染层沿步进方向画 depth 层渐暗副本再画顶面。 */
      public float extrudeDepth = 0.0F;
      /** 每层挤出步进（像素）。 */
      public float extrudeStepX = 1.0F;
      public float extrudeStepY = 1.0F;
      /** 挤出层颜色（ARGB；0 = 按主体色自动暗化 70%）。 */
      public int extrudeColor = 0;

      // ---- bloom（shader 路径 uniforms；CPU 回落时仅 glowMultiplier 生效）----
      /** bloom 加色强度（0 = 关闭）。 */
      public float bloomStrength = 0.0F;
      /** bloom 采样半径（像素）。 */
      public float bloomRadius = 7.0F;

      // ---- 逐字符状态（SDF 风格单字动画；null = 无逐字效果）----
      /** 每个字符的独立状态（长度为该行字符数；null 条目按中性处理）。 */
      public CharState[] charStates = null;

      /** v1.0.2：单个字符的独立状态（位移 / 缩放 / 旋转 / alpha / 颜色覆盖）。 */
      public static final class CharState {
         public float dx = 0.0F;
         public float dy = 0.0F;
         public float scale = 1.0F;
         public float rotationDeg = 0.0F;
         public float alpha = 1.0F;
         /** 颜色覆盖（0 = 沿用该字符原色）。 */
         public int colorOverride = 0;
      }

      /** 便捷：读取第 i 个字符状态（越界 / null 返回中性状态）。 */
      public CharState charAt(int index) {
         if (this.charStates == null || index < 0 || index >= this.charStates.length) {
            return null;
         }
         return this.charStates[index];
      }
   }
}
