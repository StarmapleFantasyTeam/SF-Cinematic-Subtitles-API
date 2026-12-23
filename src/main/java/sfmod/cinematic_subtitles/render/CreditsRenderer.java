package sfmod.cinematic_subtitles.render;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import sfmod.cinematic_subtitles.animation.AnimationPhase;
import sfmod.cinematic_subtitles.animation.AnimationRegistry;
import sfmod.cinematic_subtitles.animation.IdleAnimation;
import sfmod.cinematic_subtitles.animation.RenderParams;
import sfmod.cinematic_subtitles.animation.SubtitleAnimation;
import sfmod.cinematic_subtitles.config.Anchor;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.GlowConfig;
import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.KeyframeTrack;
import sfmod.cinematic_subtitles.config.OverlayImage;
import sfmod.cinematic_subtitles.config.ParticleConfig;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.config.SubtitleTypeRegistry;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleInstance;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.RichText;

/**
 * 片尾字幕渲染器。
 *
 * <p>v0.2.1：支持 {@code {色值}} / {@code {标签}} / {@code {-end}} 行内着色。
 * v0.2.2：标题与成员名单支持字面 {@code \n} 手动换行。</p>
 *
 * <p>v0.2.3 改动：</p>
 * <ul>
 *   <li>正文改由 {@link CreditsLayout} 统一排布：图片是与文字共用同一条 y 游标的
 *       <b>占位元素</b>，插入图片后下一条正文自动排到图片之外；</li>
 *   <li>图片支持静态图与 GIF 动图（{@link ImageTexture}），宽高支持屏幕比例，
 *       fit 支持拉伸 / 裁剪 / 完整显示（{@link ImageSizing}）；</li>
 *   <li>文本同样自动支持 {@code {mc:...}} 与裸 {@code §} 原版格式（解析器统一处理）；</li>
 *   <li>每个 type 的常驻动画（抖动 / 闪烁 / 炫光）同样作用于片尾文本；</li>
 *   <li>背景图与浮层图也改走 {@code ImageTexture}，因此可用 GIF，并让 {@code background.fit} 生效。</li>
 * </ul>
 */
public final class CreditsRenderer {
   private static final SubtitleEntry DUMMY_ENTRY = new SubtitleEntry(0.0, 1.0, "");

   private CreditsRenderer() {
   }

   public static void render(GuiGraphics graphics, SubtitleInstance instance, String language) {
      CreditsConfig credits = instance.getCredits();
      if (credits != null) {
         CreditsRemoteLoader.ensureLoaded(credits);
         int screenWidth = graphics.guiWidth();
         int screenHeight = graphics.guiHeight();
         float elapsed = (float)instance.getElapsed();
         double elapsedSeconds = instance.getElapsed();
         float globalAlpha = instance.getInterruptAlpha();
         drawBackground(graphics, credits, screenWidth, screenHeight, elapsedSeconds);
         // v1.0.4：内容截断范围（clip）——内容流 / 浮层 / 粒子裁剪在框内，背景图画满屏不受影响；
         // 为"边框内裁剪、框外纯背景图渲染"的演出形态做准备。
         boolean clipEnabled = credits.isClipEnabled();
         int cx1 = credits.getClipX() >= 0 ? credits.getClipX() : screenWidth + credits.getClipX();
         int cy1 = credits.getClipY() >= 0 ? credits.getClipY() : screenHeight + credits.getClipY();
         if (clipEnabled) {
            graphics.enableScissor(Math.max(0, cx1), Math.max(0, cy1),
               Math.min(screenWidth, cx1 + credits.getClipW()), Math.min(screenHeight, cy1 + credits.getClipH()));
         }
         // v0.2.5：credits 级粒子（下层），生成区域为整个画面外扩 margin
         ParticleConfig particles = credits.getParticles();
         if (particles != null && !particles.isFront()) {
            drawParticles(graphics, particles, elapsedSeconds, screenWidth, screenHeight, globalAlpha);
         }
         List<CreditsRenderer.Element> elements = buildElements(credits, screenWidth, screenHeight);
         if (elements.isEmpty()) {
            if (clipEnabled) {
               graphics.disableScissor();
            }
            if (instance.getElapsed() > 2.0) {
               instance.requestComplete();
            }
         } else {
            float contentHeight = 0.0F;

            for (CreditsRenderer.Element element : elements) {
               contentHeight = Math.max(contentHeight, element.item.y + element.item.height);
            }

            float scale = (float)credits.getScale();
            float travel = contentHeight + (float)screenHeight + (float)credits.getPaddingBottom() * scale;
            // v1.1.0：speed 优先，否则用 total_duration 按整段行程自动换算实际速度
            float effectiveSpeed = (float)CreditsTiming.resolveSpeed(
               credits.getScrollSpeed(), credits.isSpeedExplicit(), credits.getTotalDuration(),
               travel, 40.0);
            float scroll = elapsed * Math.max(1.0F, effectiveSpeed);
            if (credits.getEndBehavior() == CreditsConfig.EndBehavior.LOOP && travel > 1.0F) {
               scroll %= travel;
            }

            // v1.1.0：横排从下往上（内容沿 y 上移），竖排从右往左（内容沿 x 左移）
            float contentTop = (float)(screenHeight + credits.getPaddingTop() * scale) - scroll;
            float contentRight = (float)(screenWidth + credits.getPaddingTop() * scale) - scroll;

            boolean vertical = credits.isVertical();
            // v1.2.0：裁剪区域边界渐显/渐隐（沿滚动轴：横排为 y，竖排为 x）
            double clipFadeSeconds = clipEnabled ? credits.getClipFade() : 0.0;
            float clipAxisStart = vertical ? cx1 : cy1;
            float clipAxisSize = vertical ? credits.getClipW() : credits.getClipH();
            float cullMargin = clipFadeSeconds > 0.0
               ? Math.max(40.0F, effectiveSpeed * (float)clipFadeSeconds + 64.0F)
               : 40.0F;
            float cullMin = clipEnabled ? clipAxisStart - cullMargin : -40.0F;
            float cullMax = clipEnabled ? clipAxisStart + clipAxisSize + cullMargin
               : (float)(vertical ? screenWidth : screenHeight) + 40.0F;
            for (CreditsRenderer.Element element : elements) {
               // v1.1.0：横排沿 y 从下往上滚；竖排沿 x 从右往左滚（内容流偏移映射到对应轴）
               float flowOffset = element.item.y;
               float pos = (vertical ? contentRight : contentTop) + flowOffset;
               float extent = element.item.height;
               int viewport = vertical ? screenWidth : screenHeight;
               if (pos + extent >= cullMin && pos <= cullMax) {
                  float age = ((float)viewport - pos) / Math.max(1.0F, effectiveSpeed);
                  RenderParams params = new RenderParams();
                  SubtitleStyleConfig style = element.style;
                  if (style != null) {
                     SubtitleAnimation animation = AnimationRegistry.get(style.getEntryAnimation(), AnimationPhase.ENTRY);
                     if (animation != null && animation.getDuration() > 0) {
                        float progress = age / ((float)animation.getDuration() / 1000.0F);
                        if (progress < 1.0F) {
                           animation.apply(clamp(progress), DUMMY_ENTRY, element.plain(), params);
                        }
                     }
                  }

                  // 常驻动画：抖动 / 闪烁 / 炫光按显示时长持续求值
                  IdleAnimationConfig idle = style == null ? null : style.getIdleAnimation();
                  IdleAnimation.Effect fx = IdleAnimation.evaluate(idle, elapsedSeconds);
                  float alpha = globalAlpha * params.alpha * fx.alpha;

                  // v0.2.5：元素关键帧（移动 / 缩放 / 旋转 / 渐变），时间基准 = 该元素滚入画面的时刻
                  float ageSeconds = Math.max(0.0F, age);
                  KeyframeTrack kfTrack = style == null ? null : style.getKeyframes();
                  KeyframeTrack.State kf = kfTrack == null ? null : kfTrack.sample(ageSeconds);
                  float kdx = kf == null ? 0.0F : kf.dx;
                  float kdy = kf == null ? 0.0F : kf.dy;
                  float kscale = kf == null ? 1.0F : Math.max(0.0F, kf.scale);
                  float krot = kf == null ? 0.0F : kf.rotationDeg;
                  alpha *= kf == null ? 1.0F : kf.alpha;

                  // v1.2.0：裁剪边界渐变（提前 D 秒起渐变、边界处 0.5、再过 D 秒归零/满值）
                  if (clipFadeSeconds > 0.0) {
                     alpha *= CreditsClipFade.factor(pos + extent / 2.0F, clipAxisStart,
                        clipAxisSize, effectiveSpeed, clipFadeSeconds);
                  }

                  if (vertical) {
                     drawVerticalElement(graphics, element, pos, screenWidth, screenHeight, alpha,
                        elapsedSeconds, ageSeconds, kdx, kdy, kscale, krot, params, fx, glowOf(style, elapsedSeconds, params));
                  } else if (element.item.isImage()) {
                     drawInlineImage(graphics, element, contentTop + element.item.y, screenWidth, alpha,
                        elapsedSeconds, ageSeconds, kdx, kdy, kscale, krot);
                  } else {
                     RichText toDraw = IdleAnimation.applyShimmer(element.rich, idle, elapsedSeconds);
                     // v0.2.5：自定义发光特效覆盖绘制时的光晕参数
                     TextPainter.Style drawPainter = element.painter;
                     float glowMult = params.glowMultiplier;
                     GlowConfig glow = style == null ? null : style.getGlowEffect();
                     if (glow != null && glow.isEnabled()) {
                        drawPainter = element.painter.copy();
                        drawPainter.glow = true;
                        drawPainter.glowColor = glow.getColorArgb();
                        drawPainter.glowRadius = Math.max(1, glow.getRadius());
                        // v0.2.7：隐藏开关取「或」，font / glow_effect 任一开启即走旧版重影。
                        drawPainter.oldGlow = drawPainter.oldGlow || glow.isOldGlow();
                        glowMult *= (float)glow.evaluate(elapsedSeconds * 1000.0);
                     }
                     float x = SubtitleRenderer.anchorX(
                        style.getLayout().getAnchor(), screenWidth, element.width(), style.getLayout().getOffsetX()
                     ) + params.offsetX + fx.offsetX + kdx;
                     float drawY = pos + (float)style.getLayout().getOffsetY() + params.offsetY + fx.offsetY + kdy;
                     float halfW = element.width() / 2.0F;
                     float halfH = element.item.height / 2.0F;
                     boolean posed = SubtitleRenderer.withTransform(graphics, x + halfW, drawY + halfH, kscale, krot);
                     TextPainter.drawRich(
                        graphics,
                        drawPainter,
                        toDraw,
                        x,
                        drawY,
                        alpha,
                        glowMult,
                        params.dissolve
                     );
                     SubtitleRenderer.endTransform(graphics, posed);
                  }
               }
            }

            drawOverlays(graphics, credits, instance, contentTop, screenWidth, screenHeight, globalAlpha, elapsedSeconds);
            // v0.2.5：credits 级粒子（front = true 时画在内容之上）
            if (particles != null && particles.isFront()) {
               drawParticles(graphics, particles, elapsedSeconds, screenWidth, screenHeight, globalAlpha);
            }
            if (clipEnabled) {
               graphics.disableScissor();
            }
            if (credits.getEndBehavior() == CreditsConfig.EndBehavior.STOP && scroll > travel) {
               instance.requestComplete();
            }
         }
      }
   }

   private static List<CreditsRenderer.Element> buildElements(CreditsConfig credits, int screenWidth, int screenHeight) {
      // v1.0.4：整体元素缩放——字号 / 行高在此按 scale 缩放（行距 / 组距 / 图片在 CreditsLayout 内缩放）
      double scale = credits.getScale();
      List<CreditsLayout.Item> items = CreditsLayout.build(
         credits,
         screenWidth,
         screenHeight,
         style -> 9.0 * (double)TextPainter.Style.from(style.getFont(), SubtitleFonts.resolve(style.getFont())).pxScale * scale,
         ImageTexture::sizeOf,
         // v0.2.5：节的 style 引用按名称在注册表解析
         name -> SubtitleTypeRegistry.contains(name) ? SubtitleTypeRegistry.get(name) : null,
         scale,
         // v1.0.4：标题上下横杠包裹装饰
         credits::decorateTitle
      );
      List<CreditsRenderer.Element> out = new ArrayList<>(items.size());
      for (CreditsLayout.Item item : items) {
         out.add(new CreditsRenderer.Element(item, scale));
      }
      return out;
   }

   /** v1.1.0：取元素的自定义发光倍率（含 glow_effect 求值）。 */
   private static float glowOf(SubtitleStyleConfig style, double elapsedSeconds, RenderParams params) {
      float glowMult = params.glowMultiplier;
      GlowConfig glow = style == null ? null : style.getGlowEffect();
      if (glow != null && glow.isEnabled()) {
         glowMult *= (float)glow.evaluate(elapsedSeconds * 1000.0);
      }
      return glowMult;
   }

   /**
    * v1.1.0：竖排 credits 元素——文字逐字竖排在列位置，图片按 placement 绘制。
    * 竖排内容沿 x 从右往左滚：{@code columnX = pos}，每个字符沿 y 自上而下排列。
    */
   private static void drawVerticalElement(
      GuiGraphics graphics, Element element, float columnX, int screenWidth, int screenHeight, float alpha,
      double elapsedSeconds, float ageSeconds, float kdx, float kdy, float kscale, float krot,
      RenderParams params, IdleAnimation.Effect fx, float glowMult
   ) {
      SubtitleStyleConfig style = element.style;
      if (style == null) {
         return;
      }
      float charSpacing = (float)style.getLayout().getCharSpacing();
      float charHeight = 9.0F * element.painter.pxScale + charSpacing;

      if (element.item.isImage()) {
         // 竖排图片：按居中锚点定位纵向位置，横向随滚动列移动（drawInlineImage 内部按 align 算 x）
         float y = SubtitleRenderer.anchorY(
            style.getLayout() == null ? Anchor.CENTER : style.getLayout().getAnchor(),
            screenHeight, (float)element.item.placement.boxH,
            style.getLayout() == null ? 0 : style.getLayout().getOffsetY()) + kdy;
         drawInlineImage(graphics, element, y, screenWidth, alpha, elapsedSeconds, ageSeconds,
            kdx + columnX - screenWidth / 2.0F, 0.0F, kscale, krot);
         return;
      }

      RichText toDraw = IdleAnimation.applyShimmer(element.rich, style.getIdleAnimation(), elapsedSeconds);
      TextPainter.Style painter = element.painter;
      GlowConfig glow = style.getGlowEffect();
      if (glow != null && glow.isEnabled()) {
         painter = element.painter.copy();
         painter.glow = true;
         painter.glowColor = glow.getColorArgb();
         painter.glowRadius = Math.max(1, glow.getRadius());
         painter.oldGlow = painter.oldGlow || glow.isOldGlow();
      }

      int columnCount = element.plain().length();
      float columnHeight = columnCount * charHeight;
      float baseY = SubtitleRenderer.anchorY(style.getLayout().getAnchor(), screenHeight, columnHeight,
         style.getLayout().getOffsetY()) + params.offsetY + fx.offsetY + kdy;
      float cx = columnX + params.offsetX + fx.offsetX + kdx;
      boolean posed = SubtitleRenderer.withTransform(graphics, cx + charHeight / 2.0F,
         baseY + columnHeight / 2.0F, kscale, krot);
      int offset = 0;
      int charIndex = 0;
      float cy = baseY;
      String plain = element.plain();
      while (offset < plain.length()) {
         int cp = plain.codePointAt(offset);
         String ch = new String(Character.toChars(cp));
         float cw = TextPainter.measure(painter.font, ch, 0) * painter.pxScale;
         float px = cx + (charHeight - cw) / 2.0F;
         int argb = toDraw.colorAt(charIndex);
         int flags = toDraw.flagsAt(charIndex);
         if (alpha > 0.004F) {
            TextPainter.drawCharColoredBlurred(graphics, painter, ch, argb, flags,
               px, cy, alpha, glowMult, params.dissolve, params.blur, params.blurRadius);
         }
         cy += charHeight;
         offset += Character.charCount(cp);
         charIndex++;
      }
      SubtitleRenderer.endTransform(graphics, posed);
   }

   /** v0.2.5：绘制 credits 级粒子（生成区域为整个画面外扩 margin）。 */
   private static void drawParticles(
      GuiGraphics graphics, ParticleConfig cfg, double elapsedSeconds, int screenWidth, int screenHeight, float alpha
   ) {
      float margin = (float)cfg.getMargin();
      long seed = cfg.getPath().hashCode() * 31L + cfg.getCount();
      ParticlePainter.draw(graphics, cfg, elapsedSeconds,
         -margin, -margin, screenWidth + margin * 2.0F, screenHeight + margin * 2.0F, alpha, seed);
   }

   /** 绘制正文流中的一张图片（静态或 GIF 当前帧），含拉伸 / 裁剪 UV。 */
   private static void drawInlineImage(
      GuiGraphics graphics, CreditsRenderer.Element element, float y, int screenWidth, float alpha, double elapsedSeconds,
      float ageSeconds, float kdx, float kdy, float kscale, float krot
   ) {
      CreditsLayout.Item item = element.item;
      InlineImage image = item.image;
      if (image == null || item.placement == null) {
         return;
      }
      ImageTexture texture = ImageTexture.resolve(image.getPath());
      if (!texture.isValid()) {
         return;
      }
      ResourceLocation location = texture.frameAt(elapsedSeconds, image.getFps());
      if (location == null) {
         return;
      }
      float imageAlpha = alpha * image.getAlpha();
      ImageSizing.Placement p = item.placement;
      float x = SubtitleRenderer.anchorX(image.getAlign(), screenWidth, (float)p.boxW, image.getOffsetX()) + (float)p.offsetX + kdx;
      float drawY = y + (float)p.offsetY + (float)image.getOffsetY() + kdy;

      // v0.2.5：图片自己的关键帧轨道（时间基准与元素一致）
      KeyframeTrack track = image.getKeyframes();
      if (track != null && !track.isEmpty()) {
         KeyframeTrack.State s = track.sample(ageSeconds);
         imageAlpha *= Math.max(0.0F, Math.min(1.0F, s.alpha));
         x += s.dx;
         drawY += s.dy;
         kscale *= Math.max(0.0F, s.scale);
         krot += s.rotationDeg;
      }
      if (imageAlpha <= 0.01F) {
         return;
      }
      boolean posed = SubtitleRenderer.withTransform(
         graphics, x + (float)p.drawW / 2.0F, drawY + (float)p.drawH / 2.0F, kscale, krot);
      graphics.setColor(1.0F, 1.0F, 1.0F, imageAlpha);
      graphics.blit(
         location,
         (int)x,
         (int)drawY,
         Math.max(1, (int)p.drawW),
         Math.max(1, (int)p.drawH),
         (float)p.uOffset,
         (float)p.vOffset,
         Math.max(1, (int)p.uWidth),
         Math.max(1, (int)p.vHeight),
         item.srcW,
         item.srcH
      );
      graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
      SubtitleRenderer.endTransform(graphics, posed);
   }

   private static void drawBackground(
      GuiGraphics graphics, CreditsConfig credits, int screenWidth, int screenHeight, double elapsedSeconds
   ) {
      if (!credits.getBackgroundImage().isBlank()) {
         ImageTexture texture = ImageTexture.resolve(credits.getBackgroundImage());
         if (texture.isValid()) {
            ResourceLocation location = texture.frameAt(elapsedSeconds, 0.0);
            if (location == null) {
               return;
            }
            InlineImage spec = new InlineImage();
            spec.setWidth(Integer.toString(screenWidth));
            spec.setHeight(Integer.toString(screenHeight));
            spec.setFit(credits.getBackgroundFit());
            ImageSizing.Placement p = ImageSizing.resolve(spec, screenWidth, screenHeight, texture.width(), texture.height());
            graphics.blit(
               location,
               (int)p.offsetX,
               (int)p.offsetY,
               Math.max(1, (int)p.drawW),
               Math.max(1, (int)p.drawH),
               (float)p.uOffset,
               (float)p.vOffset,
               Math.max(1, (int)p.uWidth),
               Math.max(1, (int)p.vHeight),
               texture.width(),
               texture.height()
            );
         }
      }
   }

   private static void drawOverlays(
      GuiGraphics graphics, CreditsConfig credits, SubtitleInstance instance, float contentTop,
      int screenWidth, int screenHeight, float alpha, double elapsedSeconds
   ) {
      if (!credits.getOverlayImages().isEmpty()) {
         float elapsedMillis = (float)(elapsedSeconds * 1000.0);

         for (OverlayImage image : credits.getOverlayImages()) {
            if (!image.getPath().isBlank()) {
               ImageTexture texture = ImageTexture.resolve(image.getPath());
               if (texture.isValid()) {
                  ResourceLocation location = texture.frameAt(elapsedSeconds, 0.0);
                  if (location == null) {
                     continue;
                  }
                  int width = image.getWidth() > 0 ? image.getWidth() : texture.width();
                  int height = image.getHeight() > 0 ? image.getHeight() : texture.height();
                  Anchor anchor = image.getAnchor();
                  float x = SubtitleRenderer.anchorX(anchor, screenWidth, (float)width, image.getOffsetX());
                  float y = image.isFollowScroll()
                     ? contentTop + (float)image.getOffsetY()
                     : SubtitleRenderer.anchorY(anchor, screenHeight, (float)height, image.getOffsetY());
                  float imageAlpha = alpha;
                  if (image.getEntryDuration() > 0) {
                     imageAlpha = alpha * Math.min(1.0F, elapsedMillis / (float)image.getEntryDuration());
                  }

                  if (!(imageAlpha <= 0.01F)) {
                     graphics.setColor(1.0F, 1.0F, 1.0F, imageAlpha);
                     graphics.blit(
                        location,
                        (int)x,
                        (int)y,
                        width,
                        height,
                        0.0F,
                        0.0F,
                        texture.width(),
                        texture.height(),
                        texture.width(),
                        texture.height()
                     );
                     graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
                  }
               }
            }
         }
      }
   }

   private static float clamp(float p) {
      return p < 0.0F ? 0.0F : Math.min(1.0F, p);
   }

   /** 一个待绘制元素：文本项带 RichText / painter，图片项直接带布局结果。 */
   private static final class Element {
      final CreditsLayout.Item item;
      final RichText rich;
      final String plain;
      final SubtitleStyleConfig style;
      final TextPainter.Style painter;

      Element(CreditsLayout.Item item, double scale) {
         this.item = item;
         if (item.isImage()) {
            this.style = null;
            this.painter = null;
            this.rich = null;
            this.plain = "";
         } else {
            this.style = item.style;
            Font font = SubtitleFonts.resolve(item.style.getFont());
            this.painter = TextPainter.Style.from(item.style.getFont(), font);
            // v1.0.4：整体元素缩放作用于绘制尺寸（宽度 / 行高随之缩放，与布局一致）
            this.painter.pxScale = this.painter.pxScale * (float)scale;
            // item.text 已经过 \n 解码与拆行，这里只负责颜色 / 原版格式标记解析
            this.rich = InlineColorParser.parse(
               item.text, this.painter.color, item.style == null ? null : item.style.getColorTags()
            );
            this.plain = this.rich.plain();
         }
      }

      String plain() {
         return this.plain;
      }

      float width() {
         if (item.isImage()) {
            return (float)item.placement.boxW;
         }
         return TextPainter.measureRich(this.painter.font, this.rich, this.painter.charSpacing) * this.painter.pxScale;
      }
   }
}
