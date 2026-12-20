package sfmod.cinematic_subtitles.render;

/**
 * v1.1.0：Credits 滚动速度 / 总时长换算（纯 Java）。
 *
 * <p>滚动行程（travel）= 内容总高度 + 屏幕高度 + 底部留白：从"首行第一个字体像素刚出现在
 * 屏幕底部"到"尾行最后一个字体像素完全滚出屏幕顶部"正好走完这段距离。</p>
 *
 * <p>两种配置：</p>
 * <ul>
 *   <li><b>speed 模式</b>（像素/秒）：直接采用显式 speed；</li>
 *   <li><b>总时长模式</b>（秒，支持小数）：speed = travel / totalDuration，
 *       在总时长内刚好滚完整个行程。</li>
 * </ul>
 *
 * <p><b>优先级</b>：speed 字段被显式设置（speedExplicit=true）时优先用 speed；
 * 否则若 totalDuration &gt; 0，用总时长换算；都没有时用默认 speed。</p>
 *
 * <p>纯 Java、确定性，可脱离游戏独立自检。</p>
 */
public final class CreditsTiming {
   private CreditsTiming() {
   }

   /**
    * 解析实际滚动速度（像素/秒）。
    *
    * @param speed          配置的速度（像素/秒）
    * @param speedExplicit  速度是否被显式设置（显式时优先）
    * @param totalDuration  配置的滚动总时长（秒，&lt;=0 表示未设置）
    * @param travel         滚动总行程（像素）
    * @param defaultSpeed   兜底默认速度
    */
   public static double resolveSpeed(double speed, boolean speedExplicit, double totalDuration,
                                     double travel, double defaultSpeed) {
      if (speedExplicit && speed > 0.0) {
         return speed;
      }
      if (totalDuration > 0.0 && travel > 0.0) {
         return travel / totalDuration;
      }
      if (speed > 0.0) {
         return speed;
      }
      return defaultSpeed > 0.0 ? defaultSpeed : 40.0;
   }

   /** 滚动总行程 = 内容高度 + 屏幕高度 + 底部留白。 */
   public static double travel(double contentHeight, int screenHeight, double paddingBottom) {
      return Math.max(1.0, contentHeight + screenHeight + paddingBottom);
   }

   /**
    * 由显式 speed 反推总时长（秒）——供展示/自检使用。
    */
   public static double durationOf(double speed, double travel) {
      return speed > 0.0 && travel > 0.0 ? travel / speed : 0.0;
   }
}
