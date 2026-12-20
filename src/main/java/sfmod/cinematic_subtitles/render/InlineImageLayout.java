package sfmod.cinematic_subtitles.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.text.ImageAnchor;
import sfmod.cinematic_subtitles.text.RichText;

/**
 * 普通字幕正文里的「文字 + 行内图片」一维流布局（纯 Java，不依赖 Minecraft / Forge）。
 *
 * <p>v0.2.4 新增。{@code {img:...}} 在 {@link RichText} 里是一个绑定 code point 索引的
 * 零宽锚点。这里把一行按锚点切成有序的 {@link Piece}：文字段与图片段交替，
 * <b>图片作为占位元素占据主方向的长度</b>，因此后面的文字（以及竖排时后面的字）
 * 会自动排到图片之外，不会被覆盖。</p>
 *
 * <p>主方向由 {@code vertical} 决定：横排时主方向是 x、交叉方向是行高；
 * 竖排时主方向是 y、交叉方向是列宽。渲染层只需要把 {@code offset / cross}
 * 映射到屏幕坐标即可，横竖排共用同一份布局结果。</p>
 *
 * <p>尺寸 / fit / 屏幕比例换算复用 {@link ImageSizing}，字体测量与源图尺寸通过
 * {@link Metrics} 回调注入，因此本类可以脱离游戏环境独立自检。</p>
 */
public final class InlineImageLayout {
   private InlineImageLayout() {
   }

   /** 由渲染层注入的度量能力。 */
   public interface Metrics {
      /** 文字段沿主方向占的长度（横排=像素宽，竖排=字符数×字高）。 */
      double textAdvance(RichText part);
      /** 文字段在交叉方向占的尺寸（横排=行高，竖排=最大字宽）。 */
      double textCross(RichText part);
      /** 源图像素尺寸 {w,h}；取不到时返回 {0,0}，由 ImageSizing 兜底。 */
      int[] imageSource(InlineImage image);
   }

   public enum Kind {
      TEXT, IMAGE
   }

   public static final class Piece {
      public final Kind kind;
      /** TEXT 时的文字子段（含颜色 / 字体样式，锚点已被剥离）。 */
      public final RichText text;
      /** IMAGE 时的图片配置。 */
      public final InlineImage image;
      /** IMAGE 时的尺寸换算结果。 */
      public final ImageSizing.Placement placement;
      public final int srcW;
      public final int srcH;
      /** 沿主方向的绘制起点。 */
      public final double offset;
      /** 沿主方向的绘制长度（不含两侧留白）。 */
      public final double advance;
      /** 交叉方向占的尺寸，用于行高 / 列宽。 */
      public final double cross;
      /** 图片两侧留白（像素）。 */
      public final double gap;

      private Piece(Kind kind, RichText text, InlineImage image, ImageSizing.Placement placement,
                    int srcW, int srcH, double offset, double advance, double cross, double gap) {
         this.kind = kind;
         this.text = text;
         this.image = image;
         this.placement = placement;
         this.srcW = srcW;
         this.srcH = srcH;
         this.offset = offset;
         this.advance = advance;
         this.cross = cross;
         this.gap = gap;
      }

      public boolean isImage() {
         return this.kind == Kind.IMAGE;
      }
   }

   public static final class Result {
      public final List<Piece> pieces;
      /** 整行沿主方向的总长度（含图片留白）。 */
      public final double totalAdvance;
      /** 整行在交叉方向需要的最大尺寸。 */
      public final double maxCross;

      Result(List<Piece> pieces, double totalAdvance, double maxCross) {
         this.pieces = Collections.unmodifiableList(pieces);
         this.totalAdvance = totalAdvance;
         this.maxCross = maxCross;
      }

      public boolean hasImages() {
         for (Piece p : this.pieces) {
            if (p.isImage()) {
               return true;
            }
         }
         return false;
      }
   }

   /**
    * @param rich      已解析、已按需要 {@code limit()} / {@code withCharTint()} 的一行文本
    * @param metrics   字体与源图尺寸回调
    * @param screenW   当前 GUI 宽（供百分比尺寸换算）
    * @param screenH   当前 GUI 高
    * @param vertical  是否竖排（决定主 / 交叉方向）
    */
   public static Result layout(RichText rich, Metrics metrics, int screenW, int screenH, boolean vertical) {
      List<Piece> pieces = new ArrayList<>();
      if (rich == null || metrics == null) {
         return new Result(pieces, 0.0, 0.0);
      }
      int charCount = rich.charCount();
      int cursor = 0;
      double offset = 0.0;
      double maxCross = 0.0;

      for (ImageAnchor anchor : rich.images()) {
         if (anchor == null || !anchor.isValid()) {
            continue;
         }
         int at = Math.max(cursor, Math.min(charCount, anchor.charIndex));
         if (at > cursor) {
            RichText part = rich.slice(cursor, at);
            double adv = metrics.textAdvance(part);
            double cross = metrics.textCross(part);
            pieces.add(new Piece(Kind.TEXT, part, null, null, 0, 0, offset, adv, cross, 0.0));
            offset += adv;
            maxCross = Math.max(maxCross, cross);
         }
         cursor = at;

         int[] src = metrics.imageSource(anchor.image);
         int sw = src != null && src.length > 0 ? Math.max(1, src[0]) : 1;
         int sh = src != null && src.length > 1 ? Math.max(1, src[1]) : 1;
         ImageSizing.Placement p = ImageSizing.resolve(anchor.image, screenW, screenH, sw, sh);
         double main = vertical ? p.boxH : p.boxW;
         double cross = vertical ? p.boxW : p.boxH;
         double gap = anchor.gap;
         pieces.add(new Piece(Kind.IMAGE, null, anchor.image, p, sw, sh,
            offset + gap, main, cross, gap));
         offset += gap + main + gap;
         maxCross = Math.max(maxCross, cross);
      }

      if (cursor < charCount) {
         RichText part = rich.slice(cursor, charCount);
         double adv = metrics.textAdvance(part);
         double cross = metrics.textCross(part);
         pieces.add(new Piece(Kind.TEXT, part, null, null, 0, 0, offset, adv, cross, 0.0));
         offset += adv;
         maxCross = Math.max(maxCross, cross);
      }

      return new Result(pieces, offset, maxCross);
   }
}
