package sfmod.cinematic_subtitles.render;

import java.util.ArrayList;
import java.util.List;
import sfmod.cinematic_subtitles.config.ParticleConfig;

/**
 * v0.2.5：粒子场的<b>确定性模拟器</b>（纯 Java，不依赖 Minecraft / Forge）。
 *
 * <p>没有逐帧累积的内部状态：每个粒子在生成区域内的出生点、方向抖动、速度与尺寸抖动
 * 都由「种子 + 粒子序号 + 通道号」的整数哈希决定；任意时刻 {@code t} 的位置由解析式
 * 直接算出。好处是：</p>
 * <ul>
 *   <li>暂停 / 恢复 / 跳时间不会让粒子「跳变」；</li>
 *   <li>同一份配置同一时刻，输出永远完全一致（可独立自检）；</li>
 *   <li>渲染层无需持有任何可变状态。</li>
 * </ul>
 *
 * <p>生命相位错峰：第 i 个粒子的出生时刻相对基准错开
 * {@code lifetime / count * i}，因此 {@code loop} 模式下任意时刻屏面上的
 * 粒子数量近似恒定，形成连续飘散的流。</p>
 */
public final class ParticleField {
   private ParticleField() {
   }

   /** 单个粒子的瞬时状态。 */
   public static final class P {
      public final float x;
      public final float y;
      public final float size;
      /** 0..1，已包含配置的整体 alpha 与淡入淡出包络。 */
      public final float alpha;
      public final float rotationDeg;

      public P(float x, float y, float size, float alpha, float rotationDeg) {
         this.x = x;
         this.y = y;
         this.size = size;
         this.alpha = alpha;
         this.rotationDeg = rotationDeg;
      }
   }

   /**
    * 模拟 {@code timeSec} 时刻的全部粒子。生成区域为
    * {@code (areaX, areaY, areaW, areaH)}（通常是字幕包围盒外扩 margin 后的矩形）。
    */
   public static List<P> simulate(
      ParticleConfig cfg, double timeSec, float areaX, float areaY, float areaW, float areaH, long seed
   ) {
      List<P> out = new ArrayList<>();
      if (cfg == null || !cfg.isEnabled() || areaW <= 0.0F || areaH <= 0.0F) {
         return out;
      }
      int count = cfg.getCount();
      float lifetime = Math.max(1, cfg.getLifetime()) / 1000.0F;
      float stagger = lifetime / Math.max(1, count);

      for (int i = 0; i < count; i++) {
         float r1 = rand(seed, i, 1);
         float r2 = rand(seed, i, 2);
         float r3 = rand(seed, i, 3);
         float r4 = rand(seed, i, 4);
         float r5 = rand(seed, i, 5);

         float age;
         if (cfg.isLoop()) {
            age = (float)((timeSec + (double)i * stagger) % lifetime);
         } else {
            age = (float)(timeSec - (double)i * stagger);
            if (age < 0.0F || age >= lifetime) {
               continue;
            }
         }

         float spawnX = areaX + r1 * areaW;
         float spawnY = areaY + r2 * areaH;

         float baseAngle;
         switch (cfg.getDirection()) {
            case UP: baseAngle = -90.0F; break;
            case DOWN: baseAngle = 90.0F; break;
            case LEFT: baseAngle = 180.0F; break;
            case RIGHT: baseAngle = 0.0F; break;
            case OUTWARD: {
               float cx = areaX + areaW / 2.0F;
               float cy = areaY + areaH / 2.0F;
               baseAngle = (float)Math.toDegrees(Math.atan2((double)(spawnY - cy), (double)(spawnX - cx)));
               break;
            }
            default: baseAngle = (float)cfg.getAngle(); break;
         }
         double rad = Math.toRadians(baseAngle + (r3 * 2.0F - 1.0F) * (float)cfg.getAngleJitter());
         float speed = (float)(cfg.getSpeed() * (0.75 + 0.5 * (double)r4));
         float vx = (float)(Math.cos(rad) * (double)speed) + (float)cfg.getDriftX();
         float vy = (float)(Math.sin(rad) * (double)speed);
         float size = (float)Math.max(0.5,
            cfg.getSize() * (1.0 + cfg.getSizeJitter() * (r5 * 2.0 - 1.0)));

         float px = spawnX + vx * age;
         float py = spawnY + vy * age + (float)(0.5 * cfg.getGravity() * (double)age * (double)age);
         float alpha = (float)(cfg.getAlpha() * envelope(age / lifetime, cfg.getFadeIn(), cfg.getFadeOut()));
         float rot = (float)(cfg.getSpin() * (double)age);
         out.add(new P(px, py, size, alpha, rot));
      }
      return out;
   }

   /**
    * 生命周期包络：前 {@code fadeIn} 比例从 0 升到 1，末 {@code fadeOut} 比例从 1 降到 0。
    */
   public static float envelope(double progress, double fadeIn, double fadeOut) {
      if (progress <= 0.0) {
         return 0.0F;
      }
      if (progress >= 1.0) {
         return 0.0F;
      }
      if (fadeIn > 0.0 && progress < fadeIn) {
         return (float)(progress / fadeIn);
      }
      if (fadeOut > 0.0 && progress > 1.0 - fadeOut) {
         return (float)Math.max(0.0, (1.0 - progress) / fadeOut);
      }
      return 1.0F;
   }

   /**
    * 确定性伪随机（splitmix 风格整数哈希）：同一 (seed, index, channel) 永远同一结果，
    * 返回 0..1。
    */
   static float rand(long seed, int index, int channel) {
      long h = seed * 0x9E3779B97F4A7C15L
         ^ (long)index * 0xC2B2AE3D27D4EB4FL
         ^ (long)channel * 0x165667B19E3779F9L;
      h ^= h >>> 33;
      h *= 0xFF51AFD7ED558CCDL;
      h ^= h >>> 33;
      h *= 0xC4CEB9FE1A85EC53L;
      h ^= h >>> 33;
      return (float)((h >>> 40) / (double)(1L << 24));
   }
}
