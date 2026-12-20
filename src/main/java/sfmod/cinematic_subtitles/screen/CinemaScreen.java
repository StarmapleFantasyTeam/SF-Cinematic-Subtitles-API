package sfmod.cinematic_subtitles.screen;

/**
 * v1.0.2：虚拟幕布（Cinema Screen）—— 一块可以被字幕绑定的"摄像机画面"。
 *
 * <p>一条幕布 = 幕布 id + 屏幕区域（GUI 坐标）。区域为全屏（或未给出）时，该幕布
 * 就是一块"主画面"（如整屏的先驱者第一人称视角）；区域是局部矩形时，该幕布就是一块
 * "画幅窗"（如双摄像机屏幕里的画中画窗口、变异特写窗、回放窗）。</p>
 *
 * <p>字幕（按类型或按句）绑定幕布白名单后：</p>
 * <ul>
 *   <li>只在<b>宿主声明为活跃</b>的白名单幕布之上渲染；</li>
 *   <li>绑定了<b>画幅窗</b>的字幕跟随该窗的位置与尺寸渲染，并被裁剪在窗内；
 *       同屏的其他（非白名单）画面上不会出现这些字幕；</li>
 *   <li>字幕作为覆盖层始终叠在非白名单摄像机画面的底层画幅之上。</li>
 * </ul>
 *
 * <p>不可变对象；纯 Java，不依赖 Minecraft / Forge / Gson。</p>
 */
public final class CinemaScreen {
   /** 幕布 id（宿主命名，如 {@code plot4_harbinger_fp}）。 */
   private final String id;
   /** 区域左上角 X（GUI 坐标）。 */
   private final int x;
   /** 区域左上角 Y（GUI 坐标）。 */
   private final int y;
   /** 区域宽（&lt;=0 视为全屏宽）。 */
   private final int width;
   /** 区域高（&lt;=0 视为全屏高）。 */
   private final int height;
   /** 渲染排序（小的先画；字幕始终叠在所有底层画幅之上，此值只影响多窗之间的次序）。 */
   private final int order;
   /** 幕布标签（宿主备注，仅用于 /subtitles screens 展示）。 */
   private final String label;

   private CinemaScreen(String id, int x, int y, int width, int height, int order, String label) {
      this.id = id == null ? "" : id.trim();
      this.x = x;
      this.y = y;
      this.width = width;
      this.height = height;
      this.order = order;
      this.label = label == null ? "" : label.trim();
   }

   /** 创建一块全屏主画面幕布。 */
   public static CinemaScreen fullscreen(String id) {
      return new CinemaScreen(id, 0, 0, 0, 0, 0, null);
   }

   /** 创建一块全屏主画面幕布（带渲染排序）。 */
   public static CinemaScreen fullscreen(String id, int order) {
      return new CinemaScreen(id, 0, 0, 0, 0, order, null);
   }

   /** 创建一块画幅窗幕布（局部区域）。 */
   public static CinemaScreen window(String id, int x, int y, int width, int height) {
      return new CinemaScreen(id, x, y, width, height, 0, null);
   }

   /** 创建一块画幅窗幕布（局部区域 + 渲染排序）。 */
   public static CinemaScreen window(String id, int x, int y, int width, int height, int order) {
      return new CinemaScreen(id, x, y, width, height, order, null);
   }

   /** 全量构造（label 可空）。 */
   public static CinemaScreen of(String id, int x, int y, int width, int height, int order, String label) {
      return new CinemaScreen(id, x, y, width, height, order, label);
   }

   public String getId() {
      return this.id;
   }

   public int getX() {
      return this.x;
   }

   public int getY() {
      return this.y;
   }

   public int getWidth() {
      return this.width;
   }

   public int getHeight() {
      return this.height;
   }

   public int getOrder() {
      return this.order;
   }

   public String getLabel() {
      return this.label;
   }

   /** 是否全屏幕布（区域未给出或宽高任一 &lt;= 0）。 */
   public boolean isFullscreen() {
      return this.width <= 0 || this.height <= 0;
   }

   @Override
   public String toString() {
      return this.isFullscreen()
         ? this.id + "(fullscreen)"
         : this.id + "(" + this.x + "," + this.y + " " + this.width + "x" + this.height + ")";
   }
}
