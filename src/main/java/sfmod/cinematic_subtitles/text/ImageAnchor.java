package sfmod.cinematic_subtitles.text;

import sfmod.cinematic_subtitles.config.InlineImage;

/**
 * 行内图片锚点：记录一个 {@code {img:...}} 标记在「去掉所有标记后的纯文本」中的
 * code point 位置，以及该图片的配置。
 *
 * <p>v0.2.4 新增。{@code {img:...}} 与 {@code {mc:...}} / 裸 {@code §} 一样是<b>零宽标记</b>：
 * 它不产生可见字符、不进入 {@link RichText#plain()}、不占用打字机字符预算。区别在于它会
 * 额外挂一个锚点，渲染层按 {@link #charIndex} 把图片插入到那段文字所在的位置。</p>
 *
 * <p>因为锚点坐标是「纯文本字符索引」，{@link RichText} 的 {@code splitLines()}、
 * {@code limit()}、{@code withCharTint()} 都能自动把锚点重映射到新文本，所以：</p>
 * <ul>
 *   <li>{@code \n} 换行会把锚点分到正确的行；</li>
 *   <li>打字机截断会把超出可见范围的图片一起裁掉（图片跟随它所在的字符出现，不会被拆开）；</li>
 *   <li>炫光 / 行内着色只改文字颜色，锚点原样保留。</li>
 * </ul>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge，可独立自检。</p>
 */
public final class ImageAnchor {
   /** 在所属 {@link RichText#plain()} 中的 code point 索引，范围 [0, charCount]。 */
   public final int charIndex;
   /** 图片配置（路径、宽高、fit、fps、alpha、来源类型等）。 */
   public final InlineImage image;
   /** 图片左右各留出的空白（屏幕像素），避免紧贴文字。 */
   public final double gap;

   public ImageAnchor(int charIndex, InlineImage image) {
      this(charIndex, image, 2.0);
   }

   public ImageAnchor(int charIndex, InlineImage image, double gap) {
      this.charIndex = Math.max(0, charIndex);
      this.image = image;
      this.gap = Math.max(0.0, gap);
   }

   /** 把锚点平移到以 {@code from} 为起点的新文本坐标系。 */
   public ImageAnchor rebase(int from) {
      return new ImageAnchor(this.charIndex - from, this.image, this.gap);
   }

   public boolean isValid() {
      return this.image != null && !this.image.isBlank();
   }

   @Override
   public String toString() {
      return "ImageAnchor@" + this.charIndex + "(" + (this.image == null ? "null" : this.image.getPath()) + ")";
   }
}
