package sfmod.cinematic_subtitles.world3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;

/**
 * v1.1.1：世界空间 3D 字体运动轨道 —— 按「时间轴 → 世界坐标 + 旋转」的关键帧序列，
 * 让一条 3D 字幕沿指定轨迹在场景内运动（位置 + yaw/pitch/roll 三轴旋转）。
 *
 * <p>每个关键帧可只定义部分通道：未定义的通道沿用前一帧的值（首帧未定义取 0），
 * 帧间对已定义通道做插值。<b>坐标（x/y/z）与旋转（yaw/pitch/roll）各有独立的运动模式
 * （缓动曲线）</b>，由该段起始帧的 {@link #posEase} / {@link #rotEase} 决定。</p>
 *
 * <p>紧凑写法（供命令 / .sfst 使用）：帧间用 {@code ;} 分隔，帧内
 * {@code time@x,y,z,yaw,pitch,roll}，尾部通道可省略。缓动用 {@code ^posMode|rotMode} 附加：
 * 只写一个模式则坐标与旋转共用；用 {@code |} 分隔则前者作用于坐标、后者作用于旋转；
 * 例如 {@code 0@0,0,0^linear;2@5,1,-3,90,0,0^ease_in_out|bounce_out}。</p>
 *
 * <p>纯 Java，不依赖 Minecraft / Forge / Gson，可脱离游戏独立自检。</p>
 */
public final class WorldMotionTrack {
   /** 线性缓动（默认，匀速）。 */
   public static final DoubleUnaryOperator LINEAR = MotionEase.LINEAR;
   public static final DoubleUnaryOperator EASE_IN = MotionEase.EASE_IN;
   public static final DoubleUnaryOperator EASE_OUT = MotionEase.EASE_OUT;

   private final List<Frame> frames;

   public WorldMotionTrack(List<Frame> frames) {
      List<Frame> copy = new ArrayList<>();
      if (frames != null) {
         for (Frame f : frames) {
            if (f != null) {
               copy.add(f);
            }
         }
      }
      copy.sort((a, b) -> Double.compare(a.time, b.time));
      this.frames = Collections.unmodifiableList(copy);
   }

   public boolean isEmpty() {
      return this.frames.isEmpty();
   }

   public List<Frame> frames() {
      return this.frames;
   }

   /** 采样某一时刻（秒，相对该条字幕出现）的位置与旋转。轨道为空时返回原点零旋转。 */
   public MotionState sample(double seconds) {
      int n = this.frames.size();
      if (n == 0) {
         return MotionState.ORIGIN;
      }
      if (n == 1 || seconds <= this.frames.get(0).time) {
         return resolved(0);
      }
      if (seconds >= this.frames.get(n - 1).time) {
         return resolved(n - 1);
      }
      int i = 0;
      while (i + 1 < n && this.frames.get(i + 1).time <= seconds) {
         i++;
      }
      Frame a = this.frames.get(i);
      Frame b = this.frames.get(i + 1);
      double[] ra = resolvedArray(i);
      double[] rb = resolvedArray(i + 1);
      double span = b.time - a.time;
      double t = span <= 1.0E-9 ? 1.0 : (seconds - a.time) / span;
      double pPos = a.posEase.applyAsDouble(t);
      double pRot = a.rotEase.applyAsDouble(t);
      return new MotionState(
         ra[0] + (rb[0] - ra[0]) * pPos,
         ra[1] + (rb[1] - ra[1]) * pPos,
         ra[2] + (rb[2] - ra[2]) * pPos,
         ra[3] + (rb[3] - ra[3]) * pRot,
         ra[4] + (rb[4] - ra[4]) * pRot,
         ra[5] + (rb[5] - ra[5]) * pRot
      );
   }

   private MotionState resolved(int index) {
      double[] r = resolvedArray(index);
      return new MotionState(r[0], r[1], r[2], r[3], r[4], r[5]);
   }

   /** 解析第 index 帧各通道的生效值：未定义通道向前携带，首帧未定义取 0。 */
   private double[] resolvedArray(int index) {
      double x = 0.0, y = 0.0, z = 0.0;
      double yaw = 0.0, pitch = 0.0, roll = 0.0;
      for (int i = 0; i <= index; i++) {
         Frame f = this.frames.get(i);
         if (f.x != null) x = f.x;
         if (f.y != null) y = f.y;
         if (f.z != null) z = f.z;
         if (f.yawDeg != null) yaw = f.yawDeg;
         if (f.pitchDeg != null) pitch = f.pitchDeg;
         if (f.rollDeg != null) roll = f.rollDeg;
      }
      return new double[]{x, y, z, yaw, pitch, roll};
   }

   /** 关键帧。通道为 null 表示沿用前一帧。posEase 作用于坐标，rotEase 作用于旋转。 */
   public static final class Frame {
      public final double time;
      public final Double x, y, z;
      public final Double yawDeg, pitchDeg, rollDeg;
      /** 离开本帧前往下一帧时，坐标通道的缓动（默认线性匀速）。 */
      public final DoubleUnaryOperator posEase;
      /** 离开本帧前往下一帧时，旋转通道的缓动（默认线性匀速）。 */
      public final DoubleUnaryOperator rotEase;
      /** @deprecated 旧的整段统一缓动；等价于 {@link #posEase}。保留二进制兼容。 */
      @Deprecated
      public final DoubleUnaryOperator easing;

      public Frame(double time, Double x, Double y, Double z,
                   Double yawDeg, Double pitchDeg, Double rollDeg, DoubleUnaryOperator easing) {
         this(time, x, y, z, yawDeg, pitchDeg, rollDeg, easing, easing);
      }

      public Frame(double time, Double x, Double y, Double z,
                   Double yawDeg, Double pitchDeg, Double rollDeg,
                   DoubleUnaryOperator posEase, DoubleUnaryOperator rotEase) {
         this.time = time;
         this.x = x;
         this.y = y;
         this.z = z;
         this.yawDeg = yawDeg;
         this.pitchDeg = pitchDeg;
         this.rollDeg = rollDeg;
         this.posEase = posEase == null ? LINEAR : posEase;
         this.rotEase = rotEase == null ? LINEAR : rotEase;
         this.easing = this.posEase;
      }

      /** 旧式运动模式名（同时应用到坐标与旋转）。 */
      public static DoubleUnaryOperator easeOf(String name) {
         return MotionEase.ease(name);
      }
   }

   /** 采样结果：世界坐标 + 三轴旋转角（度）。 */
   public static final class MotionState {
      public static final MotionState ORIGIN = new MotionState(0, 0, 0, 0, 0, 0);
      public final double x, y, z;
      public final double yawDeg, pitchDeg, rollDeg;

      public MotionState(double x, double y, double z, double yawDeg, double pitchDeg, double rollDeg) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.yawDeg = yawDeg;
         this.pitchDeg = pitchDeg;
         this.rollDeg = rollDeg;
      }
   }

   /**
    * 解析紧凑写法；无有效帧返回 null。
    * 缓动写法：{@code ^mode} 表示坐标与旋转共用；{@code ^posMode|rotMode} 分别指定。
    */
   public static WorldMotionTrack parseCompact(String raw) {
      if (raw == null || raw.isBlank()) {
         return null;
      }
      List<Frame> frames = new ArrayList<>();
      for (String part : raw.split(";")) {
         String seg = part.trim();
         if (seg.isEmpty()) {
            continue;
         }
         String[] halves = seg.split("@", 2);
         double time;
         try {
            time = Double.parseDouble(halves[0].trim());
         } catch (NumberFormatException e) {
            continue;
         }
         Double[] ch = new Double[6];
         DoubleUnaryOperator posEase = LINEAR;
         DoubleUnaryOperator rotEase = LINEAR;
         if (halves.length == 2) {
            String values = halves[1];
            int caret = values.indexOf('^');
            if (caret >= 0) {
               String modes = values.substring(caret + 1).trim();
               values = values.substring(0, caret);
               int bar = modes.indexOf('|');
               if (bar >= 0) {
                  posEase = MotionEase.ease(modes.substring(0, bar).trim());
                  rotEase = MotionEase.ease(modes.substring(bar + 1).trim());
               } else {
                  // 旧写法：单模式同时应用到坐标与旋转（兼容 ^in / ^out）
                  posEase = rotEase = MotionEase.ease(modes);
               }
            }
            String[] nums = values.split(",");
            for (int i = 0; i < nums.length && i < 6; i++) {
               String v = nums[i].trim();
               if (!v.isEmpty()) {
                  try {
                     ch[i] = Double.parseDouble(v);
                  } catch (NumberFormatException ignored) {
                     // 通道保留 null
                  }
               }
            }
         }
         frames.add(new Frame(time, ch[0], ch[1], ch[2], ch[3], ch[4], ch[5], posEase, rotEase));
      }
      return frames.isEmpty() ? null : new WorldMotionTrack(frames);
   }

   /** 把已解析轨道的所有帧统一套用新的坐标/旋转运动模式（命令 ease / pos_ease / rot_ease 用）。 */
   public WorldMotionTrack withEase(String posMode, String rotMode) {
      List<Frame> out = new ArrayList<>();
      for (Frame f : this.frames) {
         DoubleUnaryOperator pe = posMode == null || posMode.isBlank() ? f.posEase : MotionEase.ease(posMode);
         DoubleUnaryOperator re = rotMode == null || rotMode.isBlank() ? f.rotEase : MotionEase.ease(rotMode);
         out.add(new Frame(f.time, f.x, f.y, f.z, f.yawDeg, f.pitchDeg, f.rollDeg, pe, re));
      }
      return new WorldMotionTrack(out);
   }
}
