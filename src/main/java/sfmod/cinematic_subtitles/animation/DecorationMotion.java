package sfmod.cinematic_subtitles.animation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import sfmod.cinematic_subtitles.config.DecorationEffect;

/**
 * v1.0.1：装饰特效的<b>运动求值器</b>——纯函数、确定性，只依赖 {@code elapsedSeconds}。
 *
 * <p>一个装饰特效可同时叠加三类运动，各自带「幅度 + 速度」：</p>
 * <ul>
 *   <li>move：{@code offsetX = wave(phaseX) * amplitudeX}，
 *       {@code offsetY = wave(phaseY) * amplitudeY}，phase = t * speed；</li>
 *   <li>rotate：{@code rotationDeg = wave(phaseR) * amplitudeDeg}；
 *       当 amplitudeDeg == 0 且 speedDeg != 0 时退化为匀速持续旋转（phase * 360）；</li>
 *   <li>scale：{@code scale = 1 + wave(phaseS) * amplitudeScale}。</li>
 * </ul>
 *
 * <p>波形（sine / triangle / saw）由 {@link DecorationEffect.MotionAxis} 决定。
 * 不读随机数、不读系统时间，因此暂停 / 恢复 / 网络同步都不跳变，且可脱离 MC 独立自检。</p>
 */
public final class DecorationMotion {
   /** v1.0.1「配置函数」：按装饰 id 注册的自定义求值器（第三方 API），键为装饰 id 小写。 */
   private static final Map<String, BiFunction<String, Double, State>> OVERRIDES = new ConcurrentHashMap<>();

   private DecorationMotion() {
   }

   /** 注册自定义运动配置函数（返回非 null 的 State 才会覆盖内置结果）。 */
   public static void registerOverride(String id, BiFunction<String, Double, State> fn) {
      if (id != null && !id.isBlank() && fn != null) {
         OVERRIDES.put(id.trim().toLowerCase(), fn);
      }
   }

   public static void unregisterOverride(String id) {
      if (id != null) {
         OVERRIDES.remove(id.trim().toLowerCase());
      }
   }

   public static void clearOverrides() {
      OVERRIDES.clear();
   }

   /** 某帧的装饰变换：在字幕包围盒定位基础上再叠加的偏移 / 旋转 / 缩放 / alpha。 */
   public static final class State {
      public final float offsetX;
      public final float offsetY;
      public final float rotationDeg;
      public final float scale;
      public final float alpha;

      public State(float offsetX, float offsetY, float rotationDeg, float scale, float alpha) {
         this.offsetX = offsetX;
         this.offsetY = offsetY;
         this.rotationDeg = rotationDeg;
         this.scale = scale;
         this.alpha = alpha;
      }
   }

   private static final State NEUTRAL = new State(0.0F, 0.0F, 0.0F, 1.0F, 1.0F);

   /**
    * 求值。{@code elapsedSeconds} 通常取「该句字幕出现以来的秒数」，这样每句装饰从头播放；
    * 若要全屏同步的常驻装饰可传全局时间。
    */
   public static State evaluate(DecorationEffect cfg, double elapsedSeconds) {
      if (cfg == null || cfg.getPath().isEmpty()) {
         return NEUTRAL;
      }
      double t = Math.max(0.0, elapsedSeconds);
      // 第三方「配置函数」优先：返回非 null 即覆盖内置求值
      BiFunction<String, Double, State> override = OVERRIDES.get(cfg.getId().toLowerCase());
      if (override != null) {
         State custom = override.apply(cfg.getId(), t);
         if (custom != null) {
            return custom;
         }
      }

      float phaseX = (float)(t * (double)cfg.getSpeedX());
      float phaseY = (float)(t * (double)cfg.getSpeedY());
      float dx = cfg.getMoveAxis().wave(phaseX) * cfg.getAmplitudeX();
      float dy = cfg.getMoveAxis().wave(phaseY) * cfg.getAmplitudeY();

      float rotation;
      if (Math.abs(cfg.getAmplitudeDeg()) < 1e-6F && Math.abs(cfg.getSpeedDeg()) > 1e-6F) {
         // 幅度 0 + 速度非 0 = 匀速旋转
         rotation = (float)((t * (double)cfg.getSpeedDeg() * 360.0) % 360.0);
      } else {
         rotation = cfg.getRotateAxis().wave((float)(t * (double)cfg.getSpeedDeg())) * cfg.getAmplitudeDeg();
      }

      float scale = 1.0F + cfg.getScaleAxis().wave((float)(t * (double)cfg.getSpeedScale())) * cfg.getAmplitudeScale();
      if (scale < 0.01F) {
         scale = 0.01F;
      }

      return new State(dx, dy, rotation, scale, cfg.getAlpha());
   }

   /** 装饰完成一个运动周期所需的时间（秒），取三条轴中各自周期的最小公倍近似，仅供文档 / 调试。 */
   public static double cycleSeconds(DecorationEffect cfg) {
      if (cfg == null) {
         return 0.0;
      }
      double maxPeriod = 0.0;
      maxPeriod = Math.max(maxPeriod, period(cfg.getSpeedX()));
      maxPeriod = Math.max(maxPeriod, period(cfg.getSpeedY()));
      maxPeriod = Math.max(maxPeriod, period(cfg.getSpeedDeg()));
      maxPeriod = Math.max(maxPeriod, period(cfg.getSpeedScale()));
      return maxPeriod;
   }

   private static double period(float speed) {
      return Math.abs(speed) < 1e-6 ? 0.0 : 1.0 / Math.abs(speed);
   }
}
