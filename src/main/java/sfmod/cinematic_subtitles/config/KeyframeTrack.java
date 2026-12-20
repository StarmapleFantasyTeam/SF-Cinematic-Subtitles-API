package sfmod.cinematic_subtitles.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * v0.2.5：关键帧轨道 —— 一串按时间排序的 {@link Keyframe}，可在任意时刻采样出
 * 「移动 / 缩放 / 旋转 / 渐变」的当前状态。字幕文字与行内图片都支持各自挂一条轨道。
 *
 * <p>采样规则（与剪辑软件一致）：</p>
 * <ul>
 *   <li>首帧之前 —— 保持第一帧状态；</li>
 *   <li>末帧之后 —— 保持最后一帧状态（hold）；</li>
 *   <li>两帧之间 —— 逐通道线性插值，进度由前一段关键帧的 {@link Easing} 决定；</li>
 *   <li>未定义的通道沿用上一个定义过该通道的帧（首个未定义则取基准值）。</li>
 * </ul>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public final class KeyframeTrack {
   /** 基准状态：位移 0 / 缩放 1 / 旋转 0 / 不透明度 1。 */
   public static final State NEUTRAL = new State(0.0F, 0.0F, 1.0F, 0.0F, 1.0F);

   private static final State[] EMPTY_CACHE = {NEUTRAL};
   private final List<Keyframe> keyframes;

   public KeyframeTrack(List<Keyframe> frames) {
      List<Keyframe> copy = new ArrayList<>();
      if (frames != null) {
         for (Keyframe k : frames) {
            if (k != null) {
               copy.add(k);
            }
         }
      }
      copy.sort((a, b) -> Double.compare(a.getTime(), b.getTime()));
      this.keyframes = Collections.unmodifiableList(copy);
   }

   public static KeyframeTrack of(Keyframe... frames) {
      List<Keyframe> list = new ArrayList<>();
      Collections.addAll(list, frames);
      return new KeyframeTrack(list);
   }

   public boolean isEmpty() {
      return this.keyframes.isEmpty();
   }

   public List<Keyframe> getKeyframes() {
      return this.keyframes;
   }

   /** 采样某一时刻的状态。{@code seconds} 相对元素出现的时刻。 */
   public State sample(double seconds) {
      int n = this.keyframes.size();
      if (n == 0) {
         return NEUTRAL;
      }
      if (n == 1 || seconds <= this.keyframes.get(0).getTime()) {
         return this.state(this.resolved(0));
      }
      if (seconds >= this.keyframes.get(n - 1).getTime()) {
         return this.state(this.resolved(n - 1));
      }

      // 找到 seconds 所处的段 [i, i+1]
      int i = 0;
      while (i + 1 < n && this.keyframes.get(i + 1).getTime() <= seconds) {
         i++;
      }
      Keyframe a = this.keyframes.get(i);
      Keyframe b = this.keyframes.get(i + 1);
      double[] ra = this.resolved(i);
      double[] rb = this.resolved(i + 1);
      double span = b.getTime() - a.getTime();
      double t = span <= 1.0E-9 ? 1.0 : (seconds - a.getTime()) / span;
      double p = a.getEasing().apply(t);
      return new State(
         (float)(ra[0] + (rb[0] - ra[0]) * p),
         (float)(ra[1] + (rb[1] - ra[1]) * p),
         (float)Math.max(0.0, ra[2] + (rb[2] - ra[2]) * p),
         (float)(ra[3] + (rb[3] - ra[3]) * p),
         (float)Math.max(0.0, Math.min(1.0, ra[4] + (rb[4] - ra[4]) * p))
      );
   }

   /**
    * 解析第 {@code index} 帧上各通道的「生效值」：未定义的通道向前携带，
    * 首帧未定义则取基准值。返回 {@code [dx, dy, scale, rot, alpha]}。
    */
   private double[] resolved(int index) {
      double dx = 0.0;
      double dy = 0.0;
      double scale = 1.0;
      double rot = 0.0;
      double alpha = 1.0;
      for (int i = 0; i <= index; i++) {
         Keyframe k = this.keyframes.get(i);
         if (k.getDx() != null) {
            dx = k.getDx();
         }
         if (k.getDy() != null) {
            dy = k.getDy();
         }
         if (k.getScale() != null) {
            scale = k.getScale();
         }
         if (k.getRotationDeg() != null) {
            rot = k.getRotationDeg();
         }
         if (k.getAlpha() != null) {
            alpha = k.getAlpha();
         }
      }
      return new double[]{dx, dy, scale, rot, alpha};
   }

   private State state(double[] r) {
      return new State((float)r[0], (float)r[1], (float)Math.max(0.0, r[2]), (float)r[3],
         (float)Math.max(0.0, Math.min(1.0, r[4])));
   }

   /**
    * 解析紧凑写法（供 {@code {img:...|kf=...}} 使用）：帧之间用 {@code ;} 分隔，
    * 帧内为 {@code 时间@dx,dy,scale,rot,alpha}，尾部通道可省略（省略 = 该通道沿用前一帧）。
    *
    * <pre>
    *   kf=0@0,20,0.6,-6,0;0.8@0,0,1,0,1;3@14
    * </pre>
    *
    * 无有效帧时返回 {@code null}。
    */
   public static KeyframeTrack parseCompact(String raw) {
      if (raw == null || raw.isBlank()) {
         return null;
      }
      List<Keyframe> frames = new ArrayList<>();
      for (String part : raw.split(";")) {
         String segment = part.trim();
         if (segment.isEmpty()) {
            continue;
         }
         String[] halves = segment.split("@", 2);
         Keyframe k = new Keyframe();
         try {
            k.setTime(Double.parseDouble(halves[0].trim()));
         } catch (NumberFormatException e) {
            continue;
         }
         if (halves.length == 2) {
            String[] values = halves[1].split(",");
            Double[] parsed = new Double[5];
            for (int i = 0; i < values.length && i < 5; i++) {
               String v = values[i].trim();
               if (!v.isEmpty()) {
                  try {
                     parsed[i] = Double.parseDouble(v);
                  } catch (NumberFormatException ignored) {
                     // 该通道保留 null
                  }
               }
            }
            k.setDx(parsed[0]);
            k.setDy(parsed[1]);
            k.setScale(parsed[2]);
            k.setRotationDeg(parsed[3]);
            k.setAlpha(parsed[4]);
         }
         frames.add(k);
      }
      return frames.isEmpty() ? null : new KeyframeTrack(frames);
   }

   /** 采样结果：位移 / 缩放 / 旋转 / 不透明度。 */
   public static final class State {
      public final float dx;
      public final float dy;
      public final float scale;
      public final float rotationDeg;
      public final float alpha;

      public State(float dx, float dy, float scale, float rotationDeg, float alpha) {
         this.dx = dx;
         this.dy = dy;
         this.scale = scale;
         this.rotationDeg = rotationDeg;
         this.alpha = alpha;
      }

      public boolean isNeutral() {
         return this.dx == 0.0F && this.dy == 0.0F && this.scale == 1.0F
            && this.rotationDeg == 0.0F && this.alpha == 1.0F;
      }
   }
}
