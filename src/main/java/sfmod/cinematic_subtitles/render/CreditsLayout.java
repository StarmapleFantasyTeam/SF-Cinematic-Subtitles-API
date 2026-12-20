package sfmod.cinematic_subtitles.render;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.CreditsGroup;
import sfmod.cinematic_subtitles.config.CreditsSection;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.text.InlineImageParser;
import sfmod.cinematic_subtitles.text.LangTagExpander;
import sfmod.cinematic_subtitles.text.TextEscapes;

/**
 * Credits（片尾字幕）正文流布局。
 *
 * <p>v0.2.3 新增。把 {@link CreditsConfig} 展开成一个<b>有序的绘制元素列表</b>，
 * 每个元素都带好相对内容顶部的 {@code y} 与占位高度。文本与图片共用同一条 y 游标：</p>
 *
 * <pre>
 *   标题行        (TEXT,  height = 行高,  y += 行高 + lineSpacing)
 *   正文 A        (TEXT)
 *   ┌──────────┐  (IMAGE, height = 图片显示框高度 —— 占据流空间)
 *   │  图片     │
 *   └──────────┘
 *   正文 B        (TEXT,  y 已被图片顶开，从图片下缘之后开始)
 * </pre>
 *
 * <p>因此「在某一条正文段插入图片」后，下一条正文自动排到图片之外，不会重叠。
 * 图片的实际绘制尺寸、拉伸 / 裁剪 UV 由 {@link ImageSizing} 预先算好。</p>
 *
 * <p>纯 Java 实现：字体行高与图片源尺寸通过两个回调注入，渲染层提供真实实现，
 * 自检可以直接传固定值，因此布局逻辑能脱离 Minecraft 独立验证。</p>
 */
public final class CreditsLayout {
   /** 与 InlineColorParser 一致的 {@code {img:...}} 标记（用于把图片抽成独立块）。 */
   private static final Pattern IMG_TOKEN = Pattern.compile("\\{img:[^}]*}");

   private CreditsLayout() {
   }

   /** 提供文本行的像素高度（渲染层按字体 pxScale 计算）。 */
   public interface LineHeight {
      double of(SubtitleStyleConfig style);
   }

   /** 提供图片源尺寸；返回 null 或宽高 &le; 0 表示该图不可用（会被跳过，不留空洞）。 */
   public interface ImageSizeProvider {
      int[] sizeOf(String path);
   }

   /**
    * v0.2.5：按名称解析已注册样式的回调（渲染层传 {@code SubtitleTypeRegistry}，
    * 自检可传 Map 查询）。返回 null 表示未注册。
    */
   public interface StyleResolver {
      SubtitleStyleConfig byName(String name);
   }

   public enum Kind { TEXT, IMAGE }

   public static final class Item {
      public final Kind kind;
      /** TEXT：已解码并按 \n 拆好的单行文本。 */
      public final String text;
      /** TEXT：该行使用的样式。 */
      public final SubtitleStyleConfig style;
      /** IMAGE：图片配置。 */
      public final InlineImage image;
      /** IMAGE：绘制尺寸与 UV 裁剪。 */
      public final ImageSizing.Placement placement;
      /** IMAGE：源图像素尺寸（blit 的 textureWidth / textureHeight）。 */
      public final int srcW;
      public final int srcH;
      /** 相对内容顶部的纵坐标。 */
      public final float y;
      /** 该元素在流中占据的高度。 */
      public final float height;

      private Item(Kind kind, String text, SubtitleStyleConfig style, InlineImage image,
                   ImageSizing.Placement placement, int srcW, int srcH, float y, float height) {
         this.kind = kind;
         this.text = text;
         this.style = style;
         this.image = image;
         this.placement = placement;
         this.srcW = srcW;
         this.srcH = srcH;
         this.y = y;
         this.height = height;
      }

      public boolean isImage() {
         return this.kind == Kind.IMAGE;
      }
   }

   /** v0.2.5 之前的旧签名：不解析样式名引用，保留以兼容旧调用方。 */
   public static List<Item> build(
      CreditsConfig credits, int screenW, int screenH, LineHeight lineHeight, ImageSizeProvider sizes
   ) {
      return build(credits, screenW, screenH, lineHeight, sizes, null);
   }

   /** v0.2.5 签名（无缩放无标题装饰），保留以兼容旧调用方。 */
   public static List<Item> build(
      CreditsConfig credits, int screenW, int screenH, LineHeight lineHeight, ImageSizeProvider sizes,
      StyleResolver resolver
   ) {
      return build(credits, screenW, screenH, lineHeight, sizes, resolver, 1.0, null);
   }

   /**
    * v1.0.4：完整签名——整体元素缩放 + 标题装饰。
    *
    * @param scale          整体缩放系数（字号行距由调用方的 lineHeight 回调配合缩放；图片与间距在此缩放）
    * @param titleDecorator 标题装饰回调（credits.decorateTitle；null = 原样）
    */
   public static List<Item> build(
      CreditsConfig credits, int screenW, int screenH, LineHeight lineHeight, ImageSizeProvider sizes,
      StyleResolver resolver, double scale, java.util.function.UnaryOperator<String> titleDecorator
   ) {
      List<Item> out = new ArrayList<>();
      if (credits == null) {
         return out;
      }
      float s = (float)(scale <= 0.0 ? 1.0 : scale);
      int lineSpacing = Math.round(Math.max(0, credits.getLineSpacing()) * s);
      int groupSpacing = Math.round(Math.max(0, credits.getGroupSpacing()) * s);
      java.util.function.UnaryOperator<String> deco = titleDecorator == null
         ? java.util.function.UnaryOperator.identity() : titleDecorator;
      float y = 0.0F;

      // v0.2.5：嵌套子标题树优先
      if (!credits.getSections().isEmpty()) {
         for (CreditsSection section : credits.getSections()) {
            y = walk(out, section, credits.getBodyStyle(), credits.getTitleStyle(), y,
               lineSpacing, lineHeight, screenW, screenH, sizes, resolver, deco);
            y += (float)groupSpacing;
         }
         return out;
      }

      for (CreditsGroup group : credits.getGroups()) {
         SubtitleStyleConfig titleStyle = credits.getTitleStyle();
         if (!group.getTitle().isEmpty()) {
            y = appendText(out, deco.apply(group.getTitle()), titleStyle, y, lineSpacing, lineHeight, screenW, screenH, sizes);
         }

         SubtitleStyleConfig bodyStyle = group.getBodyStyleOverride() != null
            ? group.getBodyStyleOverride()
            : credits.getBodyStyle();

         List<String> members = group.getMembers();
         List<InlineImage> images = group.getImages();
         for (int i = 0; i < members.size(); i++) {
            String member = members.get(i);
            InlineImage image = i < images.size() ? images.get(i) : null;

            if (image != null && !image.isBlank() && image.getPosition() == InlineImage.Position.BEFORE) {
               y = appendImage(out, image, y, lineSpacing, screenW, screenH, sizes, s);
            }
            if (member != null && !member.isEmpty()) {
               y = appendText(out, member, bodyStyle, y, lineSpacing, lineHeight, screenW, screenH, sizes);
            }
            if (image != null && !image.isBlank() && image.getPosition() == InlineImage.Position.AFTER) {
               y = appendImage(out, image, y, lineSpacing, screenW, screenH, sizes, s);
            }
         }

         y += (float)groupSpacing;
      }
      return out;
   }


   /**
    * v0.2.5：递归展开一个节（含嵌套子节）。
    *
    * <p>样式规则：本节自带样式（内联 / 注册名）时，标题与正文都用它；
    * 否则标题沿用 {@code inheritedTitle}（顶层为 credits 默认标题样式，子节为父节正文样式），
    * 正文沿用 {@code inheritedBody}。</p>
    */
   private static float walk(
      List<Item> out, CreditsSection section, SubtitleStyleConfig inheritedBody, SubtitleStyleConfig inheritedTitle,
      float y, int lineSpacing, LineHeight lineHeight, int screenW, int screenH,
      ImageSizeProvider sizes, StyleResolver resolver, java.util.function.UnaryOperator<String> deco
   ) {
      SubtitleStyleConfig own = section.resolveStyle(resolver == null ? null : resolver::byName);
      SubtitleStyleConfig titleStyle = own != null ? own : inheritedTitle;
      SubtitleStyleConfig bodyStyle = own != null ? own : inheritedBody;

      if (!section.getTitle().isEmpty()) {
         y = appendText(out, deco.apply(section.getTitle()), titleStyle, y, lineSpacing, lineHeight, screenW, screenH, sizes);
      }

      for (Object item : section.getItems()) {
         if (item instanceof String) {
            y = appendText(out, (String)item, bodyStyle, y, lineSpacing, lineHeight, screenW, screenH, sizes);
         } else if (item instanceof InlineImage) {
            y = appendImage(out, (InlineImage)item, y, lineSpacing, screenW, screenH, sizes, 1.0F);
         } else if (item instanceof CreditsSection) {
            // 子节：标题默认继承父节正文样式，正文继承父节正文样式
            y = walk(out, (CreditsSection)item, bodyStyle, bodyStyle, y,
               lineSpacing, lineHeight, screenW, screenH, sizes, resolver, deco);
         }
      }
      return y;
   }

   /** 内容的总高度（滚动行程计算用）。 */
   public static float contentHeight(List<Item> items) {
      float max = 0.0F;
      for (Item item : items) {
         max = Math.max(max, item.y + item.height);
      }
      return max;
   }

   /**
    * 解码字面 \n、拆成多个绘制行，并把行内 {@code {img:...}} 抽成<b>独立的图片块</b>
    * （图片占据流高度，后续文字自动排到图片之外），返回新的 y 游标。
    *
    * <p>v0.2.4：这样 credits 与普通字幕共用同一套 {@code {img:...}} 语法，
    * 写在成员名单、组标题里也会生效；其余标记（颜色 / §）原样留给渲染层解析。</p>
    */
   private static float appendText(
      List<Item> out, String text, SubtitleStyleConfig style, float y, int lineSpacing, LineHeight lineHeight,
      int screenW, int screenH, ImageSizeProvider sizes
   ) {
      // v1.0.4：scale 由调用方在 lineHeight 回调 / painter.pxScale 中统一应用，这里保持原语义
      // v0.2.6：先展开 {lang:键名}，翻译结果里仍可写 {img:...} / 颜色标记，随后照常抽图片
      String[] parts = TextEscapes.decodeNewlines(LangTagExpander.expand(text)).split("\n", -1);
      double h = lineHeight == null ? 9.0 : Math.max(1.0, lineHeight.of(style));
      for (String part : parts) {
         if (part.isEmpty()) {
            continue; // 跳过空行，避免片尾出现无内容的滚动行
         }
         Matcher matcher = IMG_TOKEN.matcher(part);
         int cursor = 0;
         boolean found = false;
         while (matcher.find()) {
            // {{img:x}} 是转义出来的字面花括号，不当作图片
            if (matcher.start() > 0 && part.charAt(matcher.start() - 1) == '{'
               && matcher.end() < part.length() && part.charAt(matcher.end()) == '}') {
               continue;
            }
            found = true;
            String before = part.substring(cursor, matcher.start());
            if (!before.isEmpty()) {
               out.add(new Item(Kind.TEXT, before, style, null, null, 0, 0, y, (float)h));
               y += (float)h + (float)lineSpacing;
            }
            String token = matcher.group();
            InlineImageParser.Parsed parsed = InlineImageParser.parse(token.substring(5, token.length() - 1));
            if (parsed != null) {
               y = appendImage(out, parsed.image, y, lineSpacing, screenW, screenH, sizes);
            }
            cursor = matcher.end();
         }
         String tail = found ? part.substring(cursor) : part;
         if (!tail.isEmpty()) {
            out.add(new Item(Kind.TEXT, tail, style, null, null, 0, 0, y, (float)h));
            y += (float)h + (float)lineSpacing;
         }
      }
      return y;
   }

   /** 插入一张行内图片（不缩放），返回新的 y 游标。 */
   private static float appendImage(
      List<Item> out, InlineImage image, float y, int lineSpacing, int screenW, int screenH, ImageSizeProvider sizes
   ) {
      return appendImage(out, image, y, lineSpacing, screenW, screenH, sizes, 1.0F);
   }

   /** v1.0.4：插入一张行内图片（整体缩放系数作用于图片尺寸与上下间距）。 */
   private static float appendImage(
      List<Item> out, InlineImage image, float y, int lineSpacing, int screenW, int screenH, ImageSizeProvider sizes, float scale
   ) {
      int[] size = sizes == null ? null : sizes.sizeOf(image.getPath());
      if (size == null || size[0] <= 0 || size[1] <= 0) {
         return y; // 图片不可用：直接跳过，不留下空白块
      }
      int srcW = size[0];
      int srcH = size[1];
      ImageSizing.Placement placement = ImageSizing.resolve(image, screenW, screenH, srcW, srcH).scaled(scale);

      float above = (image.getSpacingAbove() >= 0 ? (float)image.getSpacingAbove() : 0.0F) * scale;
      float below = (image.getSpacingBelow() >= 0 ? (float)image.getSpacingBelow() : (float)lineSpacing) * scale;
      float top = y + above;
      out.add(new Item(Kind.IMAGE, null, null, image, placement, srcW, srcH, top, (float)placement.flowHeight()));
      return top + (float)placement.flowHeight() + below;
   }
}
