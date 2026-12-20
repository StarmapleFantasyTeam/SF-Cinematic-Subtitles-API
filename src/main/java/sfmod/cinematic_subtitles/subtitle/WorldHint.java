package sfmod.cinematic_subtitles.subtitle;

/**
 * v1.1.0：一条字幕行携带的"世界空间投影"提示（.sfst 解析产物）。
 *
 * <p>纯 Java 数据对象，不依赖 Minecraft。渲染层读取它把该句转为世界空间字幕/贴花，
 * 或由宿主代码按标签提取后替换为 {@code WorldSurface}。</p>
 */
public final class WorldHint {
   /** 是否启用世界空间渲染。 */
   public final boolean enabled;
   /** 绑定类型字符串（world / entity / block / element）。 */
   public final String bind;
   /** 绑定目标 id 或坐标原始串。 */
   public final String target;
   /** 投影几何（billboard / face / world）。 */
   public final String placement;
   /** 裁剪模式（crop / fit / fill）。 */
   public final String crop;
   /** 缩放百分比（全屏百分比，1.0 = 100%）。 */
   public final double scale;
   /** 是否启用擦除。 */
   public final boolean erase;
   /** 完全遮挡后删除。 */
   public final boolean removeWhenFullyMasked;
   /** 擦除出入场动画时长（毫秒）。 */
   public final int eraseEnterMs;
   public final int eraseExitMs;
   /** 标签列表。 */
   public final java.util.List<String> tags;

   // ---- v1.1.1 新增（可变 + setter，保持旧构造兼容）----
   /** 3D 厚度（世界单位比例，0=平面）。 */
   public double thickness = 0.0;
   /** 厚度侧面颜色 ARGB。 */
   public int extrudeColor = 0xFF14080C;
   /** 挂载字体特效 id。 */
   public String fxId;
   /** 时间轴坐标运动轨道原始串（WorldMotionTrack.parseCompact）。 */
   public String motionRaw;
   /** 自转轴 none/x/y/z/camera。 */
   public String spinAxis = "none";
   /** 自转速度（度/秒）。 */
   public double spinDeg = 0.0;
   /** v1.1.1 运动模式：全局便捷项（同时作用坐标与旋转）。 */
   public String ease;
   /** 坐标移动的运动模式（覆盖 ease 的坐标部分）。 */
   public String posEase;
   /** 旋转的运动模式（覆盖 ease 的旋转部分）。 */
   public String rotEase;
   /** 自转的运动模式（缓动曲线名）。 */
   public String spinEase;
   /** 世界坐标 [x,y,z]（脚本 world 直给坐标；优先于 bind/target）。 */
   public double[] coord;

   public WorldHint(boolean enabled, String bind, String target, String placement, String crop,
                    double scale, boolean erase, boolean removeWhenFullyMasked,
                    int eraseEnterMs, int eraseExitMs, java.util.List<String> tags) {
      this.enabled = enabled;
      this.bind = bind;
      this.target = target;
      this.placement = placement;
      this.crop = crop;
      this.scale = scale;
      this.erase = erase;
      this.removeWhenFullyMasked = removeWhenFullyMasked;
      this.eraseEnterMs = eraseEnterMs;
      this.eraseExitMs = eraseExitMs;
      this.tags = tags == null ? java.util.List.of() : java.util.List.copyOf(tags);
   }

   public WorldHint thickness(double v) { this.thickness = Math.max(0.0, v); return this; }
   public WorldHint extrudeColor(int v) { this.extrudeColor = v; return this; }
   public WorldHint fx(String v) { this.fxId = v; return this; }
   public WorldHint motion(String v) { this.motionRaw = v; return this; }
   public WorldHint spin(String axis, double deg) { this.spinAxis = axis; this.spinDeg = deg; return this; }
   public WorldHint ease(String v) { this.ease = v; return this; }
   public WorldHint posEase(String v) { this.posEase = v; return this; }
   public WorldHint rotEase(String v) { this.rotEase = v; return this; }
   public WorldHint spinEase(String v) { this.spinEase = v; return this; }
   public WorldHint coord(double[] v) { this.coord = v; return this; }

   public boolean hasTag(String tag) {
      if (tag == null) {
         return false;
      }
      for (String t : tags) {
         if (tag.equalsIgnoreCase(t)) {
            return true;
         }
      }
      return false;
   }
}
