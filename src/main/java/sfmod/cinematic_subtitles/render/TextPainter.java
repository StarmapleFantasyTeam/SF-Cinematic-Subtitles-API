package sfmod.cinematic_subtitles.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.text.RichText;

/**
 * 文本绘制器。
 *
 * <p>v0.2.1 改动：</p>
 * <ul>
 *   <li>删除了 {@code -1 == "跳过绘制"} 这个哨兵。0xFFFFFFFF 本身就是合法的不透明白色，
 *       旧逻辑会把纯白文字整行丢弃，这也是 {@code 0xffffff} "变透明"的直接原因。</li>
 *   <li>新增 {@link #drawRich(GuiGraphics, TextPainter.Style, RichText, float, float, float, float, float)}，
 *       按 {@link RichText} 的分段逐段上色绘制，段与段之间精确累加横坐标。</li>
 * </ul>
 *
 * <p>v0.2.3 改动：{@link RichText.Run} 现在还带原版 {@code §} 字体样式位
 * （粗体 / 斜体 / 下划线 / 删除线 / 混淆字）。带样式的段会整体转成带
 * {@link net.minecraft.network.chat.Style} 的 {@link Component} 交给 Font 绘制，
 * 因此逐字符绘制（字间距 / 溶解 / 竖排）时每个字符都保持样式，不会再出现
 * 「§ 和码字符被当成可见字符画成乱码」的问题。宽度测量同样按段计算，
 * 粗体带来的额外字宽会正确计入段间游标。</p>
 *
 * <p>v0.2.7 改动：glow 由旧版「单半径 8 方向等亮重影」改为<b>多层描边渐变发光</b>
 * （{@link GlowLayers}：同心环、内亮外淡、采样点随半径增多）。
 * 旧版重影保留为隐藏开关 {@link TextPainter.Style#oldGlow}
 * （配置 {@code font.old_glow} / {@code glow_mode:"old"}），仅供回归对比测试。</p>
 */
public final class TextPainter {
   private TextPainter() {
   }

   /** 单色绘制（保留旧签名，兼容 CreditsRenderer / 其他调用方）。 */
   public static float draw(
      GuiGraphics g, TextPainter.Style style, String text, float x, float y, float alpha, float glowMultiplier, float dissolve, int visibleChars
   ) {
      String visible = clampText(text, visibleChars);
      if (visible.isEmpty()) {
         return 0.0F;
      }
      return drawRich(g, style, RichText.plain(visible, style.color), x, y, alpha, glowMultiplier, dissolve);
   }

   public static float drawChar(GuiGraphics g, TextPainter.Style style, String ch, float x, float y, float alpha, float glowMultiplier, float dissolve) {
      return draw(g, style, ch, x, y, alpha, glowMultiplier, dissolve, Integer.MAX_VALUE);
   }

   /** 带指定颜色的单字符绘制（竖排逐字上色用）。 */
   public static float drawCharColored(
      GuiGraphics g, TextPainter.Style style, String ch, int argb, float x, float y, float alpha, float glowMultiplier, float dissolve
   ) {
      return drawCharColored(g, style, ch, argb, 0, x, y, alpha, glowMultiplier, dissolve);
   }

   /** v0.2.3：竖排逐字绘制时同时带上原版字体样式位。 */
   public static float drawCharColored(
      GuiGraphics g, TextPainter.Style style, String ch, int argb, int flags, float x, float y, float alpha, float glowMultiplier, float dissolve
   ) {
      return drawRich(g, style, RichText.single(ch, argb, flags), x, y, alpha, glowMultiplier, dissolve);
   }

   /**
    * 分段颜色绘制：逐段应用自己的 ARGB 与字体样式，并按段宽累加游标。
    * glow / outline 仍使用样式里配置的统一颜色，主文字颜色随段变化。
    */
   public static float drawRich(
      GuiGraphics g, TextPainter.Style style, RichText rich, float x, float y, float alpha, float glowMultiplier, float dissolve
   ) {
      if (rich == null || rich.isEmpty() || style == null || style.font == null) {
         return 0.0F;
      }
      if (alpha <= 0.001F) {
         return 0.0F;
      }

      Font font = style.font;
      float spacing = (float)style.charSpacing;
      float width = measureRich(font, rich, style.charSpacing) * style.pxScale;
      float dissolveInFontUnits = dissolve / style.pxScale;

      PoseStack pose = g.pose();
      pose.pushPose();
      pose.translate(x, y, 0.0F);
      pose.scale(style.pxScale, style.pxScale, 1.0F);

      float cursor = 0.0F;
      List<RichText.Run> runs = rich.runs();
      for (int ri = 0; ri < runs.size(); ri++) {
         RichText.Run run = runs.get(ri);
         int color = applyAlpha(run.argb, alpha);

         if (style.glow && style.glowRadius > 0) {
            if (style.oldGlow) {
               // v0.2.7 隐藏开关：旧版「单半径 8 方向等亮重影」，仅供回归 / 对比测试。
               int glowColor = applyAlpha(style.glowColor, alpha * 0.18F * Math.max(0.2F, glowMultiplier));
               float radius = (float)style.glowRadius * 0.9F;
               for (int i = 0; i < 8; i++) {
                  double angle = (Math.PI * 2) * (double)i / 8.0;
                  float dx = (float)(Math.cos(angle) * (double)radius);
                  float dy = (float)(Math.sin(angle) * (double)radius);
                  drawString(g, font, run, cursor + dx, dy, glowColor, spacing, false, dissolveInFontUnits);
               }
            } else {
               // v0.2.7：多层同心描边环，内亮外淡 → 描边渐变发光（不再是 8 个字形副本）。
               // v1.1.2 全局修复：采样点先栅格化到整数像素并去重（GlowLayers.rasterize），
               // 每个像素只绘制一次，杜绝重复叠加导致的水平条纹 / 网格过曝伪影。
               for (GlowLayers.Pixel px : GlowLayers.rasterize(GlowLayers.plan(style.glowRadius, alpha, glowMultiplier))) {
                  int ringColor = applyAlpha(style.glowColor, px.alpha);
                  drawString(g, font, run, cursor + px.dx, px.dy, ringColor, spacing, false, dissolveInFontUnits);
               }
            }
         }

         if (style.outlineWidth > 0) {
            int outlineColor = applyAlpha(style.outlineColor, alpha);
            int w = style.outlineWidth;
            for (int dx = -w; dx <= w; dx++) {
               for (int dy = -w; dy <= w; dy++) {
                  if ((dx != 0 || dy != 0) && Math.abs(dx) + Math.abs(dy) <= w + 1) {
                     drawString(g, font, run, cursor + (float)dx, (float)dy, outlineColor, spacing, false, dissolveInFontUnits);
                  }
               }
            }
         }

         float used = drawString(g, font, run, cursor, 0.0F, color, spacing, style.shadow, dissolveInFontUnits);
         cursor += used;
         // 段与段之间也要补一个字间距，保证分段累加与整行测量完全一致
         if (ri < runs.size() - 1) {
            cursor += spacing;
         }
      }

      pose.popPose();
      return width;
   }

   /**
    * v1.0.2：字体特效的逐字符绘制（SDF 风格单字动画）——每个字符可带独立的
    * 位移 / 缩放 / 旋转 / alpha / 颜色覆盖（{@link sfmod.cinematic_subtitles.fontfx.FontEffect.State.CharState}）。
    * 字符状态为 null / 越界时按中性处理；alpha ≤ 0 的字符直接跳过（零渲染开销）。
    * 逐字路径不叠加行级 glow / outline / blur（特效行建议与发光样式错开使用），
    * 字符间距 / pxScale / 行内着色 / 原版样式位全部保留。
    * 返回整行宽度（布局不受影响）。
    */
   public static float drawRichPerChar(
      GuiGraphics g, Style style, RichText rich, float x, float y, float alpha,
      float glowMultiplier, float dissolve, sfmod.cinematic_subtitles.fontfx.FontEffect.State.CharState[] states
   ) {
      if (rich == null || rich.isEmpty() || style == null || style.font == null || alpha <= 0.001F) {
         return drawRich(g, style, rich, x, y, alpha, glowMultiplier, dissolve);
      }
      Font font = style.font;
      float spacing = (float)style.charSpacing;
      PoseStack pose = g.pose();
      pose.pushPose();
      pose.translate(x, y, 0.0F);
      pose.scale(style.pxScale, style.pxScale, 1.0F);

      float cursor = 0.0F;
      int charIndex = 0;
      List<RichText.Run> runs = rich.runs();
      for (int ri = 0; ri < runs.size(); ri++) {
         RichText.Run run = runs.get(ri);
         int offset = 0;
         while (offset < run.text.length()) {
            int codePoint = run.text.codePointAt(offset);
            String ch = new String(Character.toChars(codePoint));
            float charW = widthOf(font, ch, run.flags);

            sfmod.cinematic_subtitles.fontfx.FontEffect.State.CharState cs =
               states != null && charIndex < states.length ? states[charIndex] : null;
            float charAlpha = cs == null ? alpha : alpha * cs.alpha;
            if (charAlpha > 0.004F) {
               int baseColor = cs != null && cs.colorOverride != 0 ? cs.colorOverride : run.argb;
               int color = applyAlpha(baseColor, charAlpha);
               float scale = cs == null ? 1.0F : cs.scale;
               float rotation = cs == null ? 0.0F : cs.rotationDeg;
               float dx = cs == null ? 0.0F : cs.dx;
               float dy = cs == null ? 0.0F : cs.dy;

               pose.pushPose();
               pose.translate(cursor + dx + charW * 0.5F, dy, 0.0F);
               if (Math.abs(rotation) > 0.01F) {
                  pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(rotation));
               }
               pose.scale(scale, scale, 1.0F);
               drawOne(g, font, ch, mcStyle(run.flags, false), -charW * 0.5F, 0.0F, color, style.shadow);
               pose.popPose();
            }
            cursor += charW + spacing;
            offset += Character.charCount(codePoint);
            charIndex++;
         }
      }
      if (!runs.isEmpty()) {
         cursor -= spacing; // 最后一个字符后不补间距，保证测量一致
      }
      pose.popPose();
      return cursor;
   }

   /**
    * v1.0.2：字体立体化（extrusion）——沿 {@code stepX / stepY} 方向画 {@code depth} 层
    * 挤出副本（颜色暗化、alpha 渐降），最后画顶面主体。
    * {@code extrudeColor == 0} 时按主体色自动暗化 70%。返回整行宽度。
    */
   public static float drawRichExtruded(
      GuiGraphics g, Style style, RichText rich, float x, float y, float alpha,
      float glowMultiplier, float dissolve, float depth, float stepX, float stepY, int extrudeColor
   ) {
      if (rich == null || rich.isEmpty() || style == null || style.font == null || alpha <= 0.001F) {
         return drawRich(g, style, rich, x, y, alpha, glowMultiplier, dissolve);
      }
      if (depth <= 0.01F) {
         return drawRich(g, style, rich, x, y, alpha, glowMultiplier, dissolve);
      }
      int layers = Math.max(1, Math.round(depth));
      // 挤出层：关闭 glow / outline / shadow 的纯色副本（保留行内分段结构，仅换色）
      Style side = new Style();
      side.font = style.font;
      side.color = style.color;
      side.pxScale = style.pxScale;
      side.charSpacing = style.charSpacing;

      List<RichText.Run> plainRuns = new java.util.ArrayList<>();
      for (RichText.Run run : rich.runs()) {
         int col = extrudeColor != 0 ? extrudeColor : darken(run.argb, 0.3F);
         plainRuns.add(new RichText.Run(run.text, col, run.flags));
      }
      RichText sideText = RichText.of(plainRuns);

      for (int l = layers; l >= 1; l--) {
         float t = layers <= 1 ? 1.0F : (l - 1) / (float)(layers - 1);
         float layerAlpha = alpha * (1.0F - 0.45F * t);
         drawRich(g, side, sideText, x + stepX * l, y + stepY * l, layerAlpha, 0.0F, dissolve);
      }
      return drawRich(g, style, rich, x, y, alpha, glowMultiplier, dissolve);
   }

   /** 颜色暗化（保留 alpha 通道）。 */
   private static int darken(int argb, float factor) {
      int a = (argb >>> 24) & 0xFF;
      int r = (int)(((argb >>> 16) & 0xFF) * factor);
      int gr = (int)(((argb >>> 8) & 0xFF) * factor);
      int b = (int)((argb & 0xFF) * factor);
      return (a << 24) | (r << 16) | (gr << 8) | b;
   }

   /**
    * v1.0.1：模糊感知绘制。当 {@code blur <= 0} 时退化为普通 {@link #drawRich}（零额外开销）；
    * 否则按 {@link BlurField#plan(float, float)} 的采样做多次错位叠加：中心副本保留、外圈副本
    * 用各自的 alpha 权重绘制，形成「失焦 → 清晰」的过渡。返回首遍测得的宽度，布局不受影响。
    */
   public static float drawRichBlurred(
      GuiGraphics g, Style style, RichText rich, float x, float y,
      float alpha, float glowMultiplier, float dissolve, float blur, float radius
   ) {
      if (blur <= 0.001F) {
         return drawRich(g, style, rich, x, y, alpha, glowMultiplier, dissolve);
      }
      float width = 0.0F;
      boolean first = true;
      for (BlurField.Sample sample : BlurField.plan(blur, radius)) {
         // 外圈副本关闭 glow / outline，避免多层叠加导致过曝；中心副本保留原样
         Style passStyle = sample.core ? style : withoutGlow(style);
         float passAlpha = alpha * sample.alpha;
         if (passAlpha <= 0.001F) {
            continue;
         }
         float w = drawRich(g, passStyle, rich, x + sample.dx, y + sample.dy, passAlpha, glowMultiplier, dissolve);
         if (first) {
            width = w;
            first = false;
         }
      }
      return width;
   }

   /** v1.0.1：竖排逐字模糊绘制（模糊外圈关闭 glow / outline 防过曝）。 */
   public static float drawCharColoredBlurred(
      GuiGraphics g, Style style, String ch, int argb, int flags, float x, float y,
      float alpha, float glowMultiplier, float dissolve, float blur, float radius
   ) {
      if (blur <= 0.001F) {
         return drawCharColored(g, style, ch, argb, flags, x, y, alpha, glowMultiplier, dissolve);
      }
      float width = 0.0F;
      boolean first = true;
      for (BlurField.Sample sample : BlurField.plan(blur, radius)) {
         Style passStyle = sample.core ? style : withoutGlow(style);
         float passAlpha = alpha * sample.alpha;
         if (passAlpha <= 0.001F) {
            continue;
         }
         float w = drawCharColored(g, passStyle, ch, argb, flags, x + sample.dx, y + sample.dy, passAlpha, glowMultiplier, dissolve);
         if (first) {
            width = w;
            first = false;
         }
      }
      return width;
   }

   /** 复制样式并关闭 glow / outline（模糊外圈用）。 */
   public static Style withoutGlow(Style style) {
      Style copy = style.copy();
      copy.glow = false;
      copy.outlineWidth = 0;
      return copy;
   }

   /**
    * 绘制一段文字并返回它占用的横向宽度（字体单位）。
    * 带 {@code §} 样式的段整体转成带 Style 的 Component，逐字符绘制时每个字符也带样式。
    */
   private static float drawString(
      GuiGraphics g, Font font, RichText.Run run, float x, float y, int color, float spacing, boolean shadow, float dissolve
   ) {
      String text = run.text;
      int flags = run.flags;
      net.minecraft.network.chat.Style mcStyle = flags == 0 ? null : mcStyle(flags, false);

      if (spacing == 0.0F && dissolve <= 0.001F) {
         drawOne(g, font, text, mcStyle, x, y, color, shadow);
         return widthOf(font, text, flags);
      }

      float cursor = x;
      int offset = 0;
      int index = 0;
      while (offset < text.length()) {
         int codePoint = text.codePointAt(offset);
         String ch = new String(Character.toChars(codePoint));
         float ox = 0.0F;
         float oy = 0.0F;
         if (dissolve > 0.001F) {
            int hash = 31 * index + codePoint;
            ox = ((float)(hash & 0xFF) / 255.0F - 0.5F) * 12.0F * dissolve;
            oy = ((float)(hash >> 8 & 0xFF) / 255.0F - 0.5F) * 12.0F * dissolve - dissolve * 4.0F;
         }

         drawOne(g, font, ch, mcStyle, cursor + ox, y + oy, color, shadow);
         cursor += widthOf(font, ch, flags);
         offset += Character.charCount(codePoint);
         if (offset < text.length()) {
            cursor += spacing;
         }
         index++;
      }
      return cursor - x;
   }

   private static void drawOne(
      GuiGraphics g, Font font, String text, net.minecraft.network.chat.Style mcStyle,
      float x, float y, int color, boolean shadow
   ) {
      // MC 1.20.1 的 GuiGraphics.drawString 坐标参数是 int（已用官方 mappings + javap 核对），
      // 反编译源码里省略的 (int) 强转在这里补回，保证在官方 mappings 的 MDK 里能编译。
      if (mcStyle == null) {
         g.drawString(font, text, (int)x, (int)y, color, shadow);
      } else {
         g.drawString(font, Component.literal(text).withStyle(mcStyle), (int)x, (int)y, color, shadow);
      }
   }

   /** 按样式位构造 MC 的 Style；测量时排除混淆字（避免随机字符宽度抖动）。 */
   private static net.minecraft.network.chat.Style mcStyle(int flags, boolean measuring) {
      net.minecraft.network.chat.Style s = net.minecraft.network.chat.Style.EMPTY;
      if ((flags & RichText.BOLD) != 0) {
         s = s.withBold(true);
      }
      if ((flags & RichText.ITALIC) != 0) {
         s = s.withItalic(true);
      }
      if ((flags & RichText.UNDERLINE) != 0) {
         s = s.withUnderlined(true);
      }
      if ((flags & RichText.STRIKETHROUGH) != 0) {
         s = s.withStrikethrough(true);
      }
      if (!measuring && (flags & RichText.OBFUSCATED) != 0) {
         s = s.withObfuscated(true);
      }
      return s;
   }

   /** 带样式位的字形宽度（粗体会比普通文字略宽，必须计入段间游标）。 */
   private static float widthOf(Font font, String text, int flags) {
      if (text == null || text.isEmpty()) {
         return 0.0F;
      }
      if (flags == 0) {
         return (float)font.width(text);
      }
      return (float)font.width(Component.literal(text).withStyle(mcStyle(flags, true)));
   }

   public static float measure(Font font, String text, int charSpacing) {
      if (text == null || text.isEmpty()) {
         return 0.0F;
      } else if (charSpacing == 0) {
         return (float)font.width(text);
      } else {
         int count = text.codePointCount(0, text.length());
         return (float)(font.width(text) + charSpacing * Math.max(0, count - 1));
      }
   }

   /** 测量分段文本宽度：等于各段（含字体样式）的字形宽度之和 + 整行字符间距。 */
   public static float measureRich(Font font, RichText rich, int charSpacing) {
      if (rich == null || rich.isEmpty() || font == null) {
         return 0.0F;
      }
      float glyphs = 0.0F;
      for (RichText.Run r : rich.runs()) {
         glyphs += widthOf(font, r.text, r.flags);
      }
      return glyphs + (float)charSpacing * Math.max(0, rich.charCount() - 1);
   }

   public static String clampText(String text, int visibleChars) {
      if (text == null || text.isEmpty()) {
         return "";
      } else if (visibleChars == Integer.MAX_VALUE) {
         return text;
      } else if (visibleChars <= 0) {
         return "";
      } else {
         int count = text.codePointCount(0, text.length());
         return visibleChars >= count ? text : text.substring(0, text.offsetByCodePoints(0, visibleChars));
      }
   }

   public static int charCount(String text) {
      return text == null ? 0 : text.codePointCount(0, text.length());
   }

   public static int withAlpha(int argb, float alpha) {
      return applyAlpha(argb, alpha);
   }

   /** 只按比例缩放 alpha，不再返回 -1 作为"跳过"标志。 */
   private static int applyAlpha(int argb, float alpha) {
      float clamped = Math.max(0.0F, Math.min(1.0F, alpha));
      int a = (int)((float)(argb >>> 24 & 0xFF) * clamped);
      return a << 24 | argb & 16777215;
   }

   public static final class Style {
      public Font font;
      public int color = FontConfig.OPAQUE_WHITE;
      public int outlineColor = 0xFF000000;
      public int glowColor = FontConfig.OPAQUE_WHITE;
      public int outlineWidth = 0;
      public int glowRadius = 0;
      public int charSpacing = 0;
      public boolean glow = false;
      public boolean shadow = false;
      /** v0.2.7 隐藏开关：true 用旧版重影 glow，false（默认）用描边渐变发光。 */
      public boolean oldGlow = false;
      public float pxScale = 1.0F;

      public static TextPainter.Style from(FontConfig config, Font resolved) {
         TextPainter.Style s = new TextPainter.Style();
         s.font = resolved;
         s.color = config.getColorArgb();
         s.outlineColor = config.getOutlineColorArgb();
         s.outlineWidth = Math.max(0, config.getOutlineWidth());
         s.glow = config.isGlow();
         s.glowColor = config.getGlowColorArgb();
         s.glowRadius = Math.max(0, config.getGlowRadius());
         s.shadow = config.isShadow();
         s.oldGlow = config.isOldGlow();
         float lineHeight = (float)Math.max(1, 9);
         s.pxScale = Math.max(0.15F, (float)config.getSize() / lineHeight);
         return s;
      }

      /** v0.2.5：复制一份样式（供渲染层在逐行绘制前临时覆盖发光参数，不影响测量基准）。 */
      public TextPainter.Style copy() {
         TextPainter.Style c = new TextPainter.Style();
         c.font = this.font;
         c.color = this.color;
         c.outlineColor = this.outlineColor;
         c.glowColor = this.glowColor;
         c.outlineWidth = this.outlineWidth;
         c.glowRadius = this.glowRadius;
         c.charSpacing = this.charSpacing;
         c.glow = this.glow;
         c.shadow = this.shadow;
         c.oldGlow = this.oldGlow;
         c.pxScale = this.pxScale;
         return c;
      }
   }
}
