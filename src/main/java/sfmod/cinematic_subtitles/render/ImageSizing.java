package sfmod.cinematic_subtitles.render;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import sfmod.cinematic_subtitles.config.InlineImage;

/**
 * 行内图片的「尺寸 / 比例 / 拉伸裁剪」换算。
 *
 * <p>v0.2.3 新增。宽高表达式既支持绝对像素，也支持<b>游戏画面的 px 比例</b>：</p>
 *
 * <table border="1">
 *   <caption>尺寸写法</caption>
 *   <tr><th>写法</th><th>含义</th></tr>
 *   <tr><td>{@code 320} / {@code "320px"}</td><td>320 屏幕像素</td></tr>
 *   <tr><td>{@code "30%"}</td><td>本轴屏幕尺寸的 30%（宽按屏宽、高按屏高）</td></tr>
 *   <tr><td>{@code 0.3} / {@code "0.3v"}</td><td>同上，小数形式</td></tr>
 *   <tr><td>{@code "25%w"} / {@code "25vw"}</td><td>屏宽的 25%（显式指定轴）</td></tr>
 *   <tr><td>{@code "25%h"} / {@code "25vh"}</td><td>屏高的 25%</td></tr>
 *   <tr><td>{@code "0.3w"} / {@code "0.3h"}</td><td>小数 + 显式轴</td></tr>
 *   <tr><td>{@code "auto"}</td><td>按原图宽高比从另一侧推算；两侧都 auto 时用原图像素尺寸</td></tr>
 * </table>
 *
 * <p>{@code fit} 决定目标框内的画法：{@code stretch} 直接拉伸、{@code cover} 等比填满并
 * 居中裁剪（输出 UV 裁剪区域给 {@code GuiGraphics.blit}）、{@code contain} 等比完整显示
 * 并居中留白、{@code native} 按原图像素尺寸。</p>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge，可独立自检。</p>
 */
public final class ImageSizing {
   private static final Pattern LENGTH = Pattern.compile(
      "^\\s*([0-9]*\\.?[0-9]+)\\s*(%w|%h|vw|vh|pw|ph|px|%|v|w|h)?\\s*$",
      Pattern.CASE_INSENSITIVE
   );

   private ImageSizing() {
   }

   /**
    * 把一个宽 / 高表达式换算成屏幕像素。
    *
    * @param expr      表达式，null / 空 / auto / 0 返回 0（表示「按另一侧推算」）
    * @param screenW   游戏画面宽（px）
    * @param screenH   游戏画面高（px）
    * @param widthAxis true 表示这是「宽度」表达式（默认轴取屏宽），false 取屏高
    */
   public static double pixels(String expr, int screenW, int screenH, boolean widthAxis) {
      if (expr == null) {
         return 0.0;
      }
      String s = expr.trim();
      if (s.isEmpty() || s.equalsIgnoreCase("auto") || s.equalsIgnoreCase("none")) {
         return 0.0;
      }
      Matcher m = LENGTH.matcher(s);
      if (!m.matches()) {
         return 0.0;
      }
      double value;
      try {
         value = Double.parseDouble(m.group(1));
      } catch (NumberFormatException e) {
         return 0.0;
      }
      if (value <= 0.0) {
         return 0.0;
      }
      String unit = m.group(2) == null ? "" : m.group(2).toLowerCase(java.util.Locale.ROOT);

      boolean axisW = widthAxis;
      switch (unit) {
         case "%w": case "vw": case "pw": case "w":
            axisW = true;
            break;
         case "%h": case "vh": case "ph": case "h":
            axisW = false;
            break;
         default:
            break;
      }
      int extent = Math.max(1, axisW ? screenW : screenH);

      boolean percent = unit.equals("%") || unit.equals("%w") || unit.equals("%h")
         || unit.equals("vw") || unit.equals("vh") || unit.equals("pw") || unit.equals("ph");
      if (percent) {
         return value / 100.0 * (double)extent;
      }
      boolean ratio = unit.equals("v") || unit.equals("w") || unit.equals("h");
      if (ratio) {
         return value * (double)extent;
      }
      // 无单位：0 < v < 1 视为比例，>= 1 视为绝对像素
      if (unit.isEmpty() && value < 1.0) {
         return value * (double)extent;
      }
      return value;
   }

   /** 一次换算的完整结果，供渲染器与流布局共同使用。 */
   public static final class Placement {
      /** 目标框（图片在正文流中占据的完整空间）。 */
      public final double boxW;
      public final double boxH;
      /** 实际绘制尺寸（contain / native 时小于目标框）。 */
      public final double drawW;
      public final double drawH;
      /** 绘制矩形在目标框内的居中偏移。 */
      public final double offsetX;
      public final double offsetY;
      /** blit 的纹理采样区域（像素单位）。 */
      public final double uOffset;
      public final double vOffset;
      public final double uWidth;
      public final double vHeight;

      Placement(double boxW, double boxH, double drawW, double drawH, double offsetX, double offsetY,
                double uOffset, double vOffset, double uWidth, double vHeight) {
         this.boxW = boxW;
         this.boxH = boxH;
         this.drawW = drawW;
         this.drawH = drawH;
         this.offsetX = offsetX;
         this.offsetY = offsetY;
         this.uOffset = uOffset;
         this.vOffset = vOffset;
         this.uWidth = uWidth;
         this.vHeight = vHeight;
      }

      /** 图片在正文流中顶开的高度。 */
      public double flowHeight() {
         return this.boxH;
      }

      /**
       * v1.0.4：按整体缩放系数派生一个缩放后的布局结果（credits 整体元素缩放用）。
       * 目标框 / 绘制尺寸 / 偏移同步缩放；UV 采样区域（源图像素）不变。
       */
      public Placement scaled(double s) {
         if (s == 1.0 || s <= 0.0) {
            return this;
         }
         return new Placement(
            this.boxW * s, this.boxH * s,
            this.drawW * s, this.drawH * s,
            this.offsetX * s, this.offsetY * s,
            this.uOffset, this.vOffset, this.uWidth, this.vHeight
         );
      }
   }

   /**
    * 根据配置、屏幕尺寸与源图尺寸算出绘制参数。
    *
    * @param srcW / srcH 源图像素尺寸（静态图取图片本身，GIF 取帧画布尺寸）
    */
   public static Placement resolve(InlineImage img, int screenW, int screenH, int srcW, int srcH) {
      int sw = Math.max(1, srcW);
      int sh = Math.max(1, srcH);
      double boxW = pixels(img == null ? "auto" : img.getWidth(), screenW, screenH, true);
      double boxH = pixels(img == null ? "auto" : img.getHeight(), screenW, screenH, false);

      if (boxW <= 0.0 && boxH <= 0.0) {
         boxW = sw;
         boxH = sh;
      } else if (boxW <= 0.0) {
         boxW = boxH * (double)sw / (double)sh;
      } else if (boxH <= 0.0) {
         boxH = boxW * (double)sh / (double)sw;
      }
      boxW = Math.max(1.0, boxW);
      boxH = Math.max(1.0, boxH);

      InlineImage.Fit fit = img == null ? InlineImage.Fit.CONTAIN : img.fit();
      switch (fit) {
         case STRETCH:
            return new Placement(boxW, boxH, boxW, boxH, 0.0, 0.0, 0.0, 0.0, sw, sh);
         case NATIVE:
            return new Placement(boxW, boxH, sw, sh, (boxW - sw) / 2.0, (boxH - sh) / 2.0, 0.0, 0.0, sw, sh);
         case COVER: {
            double scale = Math.max(boxW / (double)sw, boxH / (double)sh);
            double visibleW = Math.min((double)sw, boxW / scale);
            double visibleH = Math.min((double)sh, boxH / scale);
            double uo = ((double)sw - visibleW) / 2.0;
            double vo = ((double)sh - visibleH) / 2.0;
            return new Placement(boxW, boxH, boxW, boxH, 0.0, 0.0, uo, vo, visibleW, visibleH);
         }
         case CONTAIN:
         default: {
            double scale = Math.min(boxW / (double)sw, boxH / (double)sh);
            double drawW = sw * scale;
            double drawH = sh * scale;
            return new Placement(boxW, boxH, drawW, drawH,
               (boxW - drawW) / 2.0, (boxH - drawH) / 2.0, 0.0, 0.0, sw, sh);
         }
      }
   }
}
