package sfmod.cinematic_subtitles.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiEvent.Post;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import sfmod.cinematic_subtitles.animation.AnimationRegistry;
import sfmod.cinematic_subtitles.animation.IdleAnimation;
import sfmod.cinematic_subtitles.animation.RenderParams;
import sfmod.cinematic_subtitles.animation.StyleComposer;
import sfmod.cinematic_subtitles.animation.DecorationMotion;
import sfmod.cinematic_subtitles.fontfx.FontEffect;
import sfmod.cinematic_subtitles.fontfx.FontEffectRegistry;
import sfmod.cinematic_subtitles.screen.CinemaScreen;
import sfmod.cinematic_subtitles.screen.ScreenStage;
import sfmod.cinematic_subtitles.config.Anchor;
import sfmod.cinematic_subtitles.config.DecorationEffect;
import sfmod.cinematic_subtitles.config.DecorationRegistry;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.GlowConfig;
import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.KeyframeTrack;
import sfmod.cinematic_subtitles.config.LayoutConfig;
import sfmod.cinematic_subtitles.config.LayoutMode;
import sfmod.cinematic_subtitles.config.ParticleConfig;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.config.SubtitleTypeRegistry;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleInstance;
import sfmod.cinematic_subtitles.subtitle.SubtitleManager;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.RichText;
import sfmod.cinematic_subtitles.text.TextEscapes;

/**
 * 字幕渲染器。
 *
 * <p>v0.2.1：文本渲染前先解析成 {@link RichText}，任意来源都支持行内着色。
 * v0.2.2：渲染前统一解码字面 {@code \n}，由 {@link RichText#splitLines()} 拆行，这里是唯一解码点。</p>
 *
 * <p>v0.2.4 两项改动：</p>
 * <ul>
 *   <li><b>行内图片 / GIF</b>：{@code {img:file:...}} / {@code {img:resource:...}} 解析成零宽
 *       {@code ImageAnchor}，由 {@link InlineImageLayout} 把一行切成文字段与图片段交替的
 *       {@code Piece} 序列。图片是<b>占位元素</b>，会顶开后续文字；横排逐段绘制、
 *       竖排按字符索引插入格子。图片不占打字机预算、不参与逐字动画，GIF 按显示时间取帧。</li>
 *   <li><b>.sfst 多样式 CG</b>：每个 {@code VisualLine} 携带<b>自己那一句</b>的
 *       {@link LayoutConfig}（原来一律取整表默认 type）。按布局签名分组后，同组仍统一堆叠
 *       （默认行为不变），不同组各自按自己的锚点 / 横竖排 / 行距定位，于是一个 .sfst 文件里
 *       混用多套样式时，标题居中、对白靠下、旁白竖排可以同时成立，整合成一段完整 CG。</li>
 * </ul>
 *
 * <p>v0.2.5 三项改动（时间轴关键帧 / 粒子 / 自定义发光）：</p>
 * <ul>
 *   <li><b>关键帧</b>：样式（或行内图片）可挂 {@link KeyframeTrack}，在时间轴上定义
 *       移动 / 缩放 / 旋转 / 渐变关键帧，渲染时按「该句出现以来的秒数」采样。
 *       位移与渐变直接叠加；缩放与旋转绕行包围盒中心做 pose 变换，不参与重新排版，
 *       与剪辑软件的变换语义一致。</li>
 *   <li><b>粒子</b>：样式的 {@link ParticleConfig} 会在字幕包围盒外扩 margin 的区域内
 *       生成粒子（{@link ParticleField} 确定性模拟 + {@link ParticlePainter} 绘制），
 *       支持加色混合、上色、自转，可画在字幕后面或前面。</li>
 *   <li><b>自定义发光</b>：样式的 {@link GlowConfig} 覆盖绘制时的光晕颜色 / 半径，
 *       并按强度 × 呼吸脉冲周期求倍率。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public class SubtitleRenderer {
   @SubscribeEvent
   public void onRenderGui(Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && !mc.options.hideGui) {
         GuiGraphics graphics = event.getGuiGraphics();
         String language = ClientText.currentLanguage();
         RenderSystem.enableBlend();
         RenderSystem.defaultBlendFunc();

         for (SubtitleInstance instance : SubtitleManager.get().getRenderable()) {
            if (instance.isRenderable()) {
               if (instance.isCredits()) {
                  CreditsRenderer.render(graphics, instance, language);
               } else {
                  this.renderLines(graphics, instance, language);
               }
            }
         }

         graphics.flush();
         RenderSystem.disableBlend();
      }
   }

   private void renderLines(GuiGraphics graphics, SubtitleInstance instance, String language) {
      List<SubtitleInstance.VisibleLine> visible = instance.visibleLines(language);
      if (!visible.isEmpty()) {
         // v1.0.2：字体纹理平滑（仅在有可见字幕时执行一次；未启用即零开销）
         FontSmoothing.ensureSmoothed();
         SubtitleStyleConfig baseStyle = instance.getStyle();
         List<SubtitleRenderer.VisualLine> lines = new ArrayList<>();

         for (SubtitleInstance.VisibleLine visibleLine : visible) {
            SubtitleEntry entry = visibleLine.getEntry();
            SubtitleStyleConfig style = baseStyle;
            String override = entry.getTypeOverride();
            if (override != null && SubtitleTypeRegistry.contains(override)) {
               style = SubtitleTypeRegistry.get(override);
            }
            // v1.0.0：样式（字形层）+ 动画方案（出场/入场/常驻）合成。
            // 台词自带的 animation:"id" 优先于样式引用的 animation_ref。
            style = StyleComposer.compose(style, entry.getAnimationOverride());

            // v1.0.4：fx_font —— 只走特效字时，字形 / 字号 / 颜色来自特效自带的 fx 独立样式
            // （fontfx JSON 的 "style" 块）；未配置 fx 样式时回落 style_type 字形。
            FontConfig effFont = style.getFont();
            if (entry.isFxOnly()) {
               String fxPreId = entry.getFontFxOverride() != null ? entry.getFontFxOverride() : style.getFontFx();
               FontEffect fxPre = fxPreId == null || fxPreId.isEmpty() ? null : FontEffectRegistry.get(fxPreId);
               if (fxPre != null && fxPre.fxStyle() != null) {
                  effFont = fxPre.fxStyle();
               }
            }

            // 统一解码字面 \n（唯一解码点），随后颜色 / 图片标记解析、splitLines 拆行
            String raw = TextEscapes.decodeNewlines(ClientText.resolve(entry.getText()));
            // v1.1.2：分段呈现——{segmentation:N} 让后段延迟 N 秒逐字追加到前段末尾，
            // 同一句内累积延长（竖排歌词 / 横排旁白通用）；门控只裁剪文本，不改 entry 数量。
            sfmod.cinematic_subtitles.text.SegmentationReveal.Reveal seg =
               sfmod.cinematic_subtitles.text.SegmentationReveal.reveal(
                  raw, instance.getElapsed() - entry.getStart(),
                  sfmod.cinematic_subtitles.text.SegmentationReveal.DEFAULT_TYPE_SECONDS);
            if (seg.segmented) {
               raw = seg.text;
            }
            if (!raw.isEmpty()) {
               Font font = SubtitleFonts.resolve(effFont);
               TextPainter.Style painter = TextPainter.Style.from(effFont, font);

               // 先把整句基础色定下来，再解析行内标记
               RichText rich = InlineColorParser.parse(raw, painter.color, style.getColorTags());
               String plain = rich.plain();

               // 动画（尤其是打字机）按纯文本长度计算，图片 / 格式标记不占进度
               RenderParams params = AnimationRegistry.compose(style, entry, instance.getElapsed(), visibleLine.getVisibleEnd(), plain);
               // v1.1.2：分段门控与打字机共用 visibleChars 通道，取较小值保证两者都生效。
               if (seg.segmented) {
                  params.visibleChars = Math.min(params.visibleChars, seg.visibleChars);
               }
               painter.pxScale = painter.pxScale * params.scale;
               if (params.colorOverride != 0) {
                  painter.color = FontConfig.normalizeArgb(params.colorOverride);
                  // 动画改了基础色，重新解析一次，让 {-end} 回落到新的基础色（锚点不丢）
                  rich = InlineColorParser.parse(raw, painter.color, style.getColorTags());
               }

               List<RichText> parts = rich.splitLines();
               for (int partIndex = 0; partIndex < parts.size(); partIndex++) {
                  RichText part = parts.get(partIndex);
                  if (!part.isEmpty()) {
                     int budget = params.visibleChars;
                     RichText shown = part.limit(budget);
                     if (!shown.isEmpty()) {
                        lines.add(new SubtitleRenderer.VisualLine(shown, painter, params, style, entry));
                     }

                     if (budget != Integer.MAX_VALUE) {
                        int used = part.charCount() + (partIndex < parts.size() - 1 ? 1 : 0);
                        params.visibleChars = Math.max(0, budget - used);
                        if (params.visibleChars == 0) {
                           break;
                        }
                     }
                  }
               }
            }
         }

         if (!lines.isEmpty()) {
            float globalAlpha = instance.getInterruptAlpha();
            int screenWidth = graphics.guiWidth();
            int screenHeight = graphics.guiHeight();
            double elapsed = instance.getElapsed();

            // 按「该句自己的布局」分组：同组统一堆叠，不同组各自独立定位
            List<LineGrouping.Key> keys = new ArrayList<>(lines.size());
            for (SubtitleRenderer.VisualLine line : lines) {
               keys.add(line.key);
            }

            for (int[] range : LineGrouping.group(keys)) {
               List<SubtitleRenderer.VisualLine> group = lines.subList(range[0], range[1]);
               LayoutConfig layout = group.get(0).layout;
               // v1.0.2：幕布绑定。null = 未绑定 → 全屏渲染一次；非空 → 只在活跃白名单幕布上渲染。
               List<CinemaScreen> matchedScreens = ScreenStage.match(group.get(0).screens);
               if (matchedScreens == null) {
                  if (layout.isVertical()) {
                     this.renderVertical(graphics, group, layout, screenWidth, screenHeight, globalAlpha, elapsed);
                  } else {
                     this.renderHorizontal(graphics, group, layout, screenWidth, screenHeight, globalAlpha, elapsed);
                  }
               } else {
                  for (CinemaScreen screen : matchedScreens) {
                     if (screen.isFullscreen()) {
                        if (layout.isVertical()) {
                           this.renderVertical(graphics, group, layout, screenWidth, screenHeight, globalAlpha, elapsed);
                        } else {
                           this.renderHorizontal(graphics, group, layout, screenWidth, screenHeight, globalAlpha, elapsed);
                        }
                     } else {
                        // 画幅窗：v1.0.4 自适应绑定——整屏布局按窗口占屏占比缩小，移入窗口内
                        // 相同相对位置（缩放后的整屏画幅在窗内居中，宽高比不同时留边），
                        // 并裁剪在窗内；字幕作为覆盖层叠在窗内底层画幅之上。
                        int wx = Math.max(0, screen.getX());
                        int wy = Math.max(0, screen.getY());
                        float fit = Math.min(
                           (float)screen.getWidth() / (float)Math.max(1, screenWidth),
                           (float)screen.getHeight() / (float)Math.max(1, screenHeight));
                        fit = Math.max(0.05F, Math.min(1.0F, fit));
                        float ox = ((float)screen.getWidth() - (float)screenWidth * fit) / 2.0F;
                        float oy = ((float)screen.getHeight() - (float)screenHeight * fit) / 2.0F;
                        graphics.pose().pushPose();
                        graphics.pose().translate(wx + ox, wy + oy, 0.0F);
                        graphics.pose().scale(fit, fit, 1.0F);
                        graphics.enableScissor(wx, wy, wx + screen.getWidth(), wy + screen.getHeight());
                        if (layout.isVertical()) {
                           this.renderVertical(graphics, group, layout, screenWidth, screenHeight, globalAlpha, elapsed);
                        } else {
                           this.renderHorizontal(graphics, group, layout, screenWidth, screenHeight, globalAlpha, elapsed);
                        }
                        graphics.disableScissor();
                        graphics.pose().popPose();
                     }
                  }
               }
            }
         }
      }
   }

   private void renderHorizontal(
      GuiGraphics graphics, List<SubtitleRenderer.VisualLine> lines, LayoutConfig layout,
      int screenWidth, int screenHeight, float globalAlpha, double elapsed
   ) {
      float spacing = (float)layout.getLineSpacing();
      int n = lines.size();

      // 第一遍：测量并定位每一行，收集包围盒（粒子生成区域用）
      float totalHeight = 0.0F;
      float[] widths = new float[n];
      float[] heights = new float[n];
      for (int i = 0; i < n; i++) {
         SubtitleRenderer.VisualLine line = lines.get(i);
         InlineImageLayout.Result flow = line.flow(line.rich, screenWidth, screenHeight, false);
         widths[i] = (float)flow.totalAdvance;
         heights[i] = line.lineHeight(flow);
         totalHeight += heights[i] + spacing;
      }

      totalHeight -= spacing;
      float cursorY = anchorY(layout.getAnchor(), screenHeight, totalHeight, layout.getOffsetY());
      float[] xs = new float[n];
      float[] ys = new float[n];
      for (int i = 0; i < n; i++) {
         xs[i] = anchorX(layout.getAnchor(), screenWidth, widths[i], layout.getOffsetX());
         ys[i] = cursorY;
         cursorY += heights[i] + spacing;
      }

      // v0.2.5：下层粒子
      ParticleConfig particles = lines.get(0).particles;
      boolean particlesFront = particles != null && particles.isFront();
      if (particles != null && !particlesFront) {
         drawGroupParticles(graphics, particles, elapsed, xs, ys, widths, heights, globalAlpha);
      }

      for (int i = 0; i < n; i++) {
         SubtitleRenderer.VisualLine line = lines.get(i);
         float lineAge = (float)(elapsed - line.lineStart);

         // v0.2.3：常驻动画按「显示时长」持续求值，每行取自己的 type 配置
         IdleAnimation.Effect fx = IdleAnimation.evaluate(line.idle, elapsed);
         RichText toDraw = IdleAnimation.applyShimmer(line.rich, line.idle, elapsed);
         InlineImageLayout.Result flow = line.flow(toDraw, screenWidth, screenHeight, false);
         float lineHeight = line.lineHeight(flow);
         float width = (float)flow.totalAdvance;

         // v0.2.5：关键帧采样（时间基准 = 该句出现时刻）
         KeyframeTrack.State kf = line.keyframes == null ? null : line.keyframes.sample(lineAge);
         float kdx = kf == null ? 0.0F : kf.dx;
         float kdy = kf == null ? 0.0F : kf.dy;
         float kscale = kf == null ? 1.0F : Math.max(0.0F, kf.scale);
         float krot = kf == null ? 0.0F : kf.rotationDeg;
         float kalpha = kf == null ? 1.0F : kf.alpha;

         float x = xs[i] + line.params.offsetX + fx.offsetX + kdx;
         float y = ys[i] + line.params.offsetY + fx.offsetY + kdy;
         float alpha = line.params.alpha * globalAlpha * fx.alpha * kalpha;
         float rotation = line.params.rotationDeg + krot;

         // v1.0.2：字体特效（shooting_star 等）求值并叠加
         FontEffect.State fxs = this.sampleFontFx(line, lineAge, elapsed);
         if (fxs != null) {
            x += fxs.dx;
            y += fxs.dy;
            alpha *= fxs.alpha;
            rotation += fxs.rotationDeg;
            kscale *= Math.max(0.0F, fxs.scale);
         }

         // v0.2.5：自定义发光特效覆盖绘制时的光晕参数
         TextPainter.Style drawPainter = this.applyGlowEffect(line, elapsed);
         float glowMult = line.params.glowMultiplier;
         if (line.glowEffect != null && line.glowEffect.isEnabled()) {
            glowMult *= (float)line.glowEffect.evaluate(elapsed * 1000.0);
         }
         if (fxs != null) {
            glowMult *= fxs.glowMultiplier;
         }

         // v1.0.1：下层装饰（画在字幕后面）
         if (line.decoration != null && !line.decoration.isFront()) {
            this.drawDecoration(graphics, line.decoration, x, y, width, lineHeight, alpha, elapsed, lineAge);
         }

         // v1.0.2：字体特效渲染钩子（shader 路径）+ 拖尾（画在主体后面）
         FontFxRenderHook hook = line.fx instanceof FontFxRenderHook renderHook ? renderHook : null;
         FontFxRenderHook.Context hookCtx = hook == null ? null : new FontFxRenderHook.Context(
            graphics, x, y, width, lineHeight, alpha, lineAge, elapsed, line.fx.customParams());
         if (hook != null) {
            hook.beforeLine(hookCtx);
         }
         if (fxs != null) {
            this.drawTrail(graphics, drawPainter, flow, line, x, y, lineHeight, alpha, fxs, glowMult);
         }

         // v1.0.2：CPU 色差副本（RGB 分离重影，画在主体后面）
         if (fxs != null && fxs.chroma > 0.05F) {
            this.drawChromaCopies(graphics, drawPainter, flow, line, x, y, lineHeight, alpha, fxs);
         }

         boolean posed = withTransform(graphics, x + width / 2.0F, y + lineHeight / 2.0F, kscale, rotation);
         // v1.0.2：字体特效主体绘制分流——逐字状态 / 立体化 / 普通模糊绘制
         boolean perCharMode = fxs != null && fxs.charStates != null;
         boolean extrudeMode = !perCharMode && fxs != null && fxs.extrudeDepth > 0.01F;
         int charBase = 0;
         for (InlineImageLayout.Piece piece : flow.pieces) {
            float pieceX = x + (float)piece.offset;
            if (piece.isImage()) {
               float pieceY = y + (lineHeight - (float)piece.cross) / 2.0F;
               this.drawImagePiece(graphics, piece, pieceX, pieceY, alpha, elapsed, lineAge);
            } else if (!piece.text.isEmpty()) {
               float textY = y + (lineHeight - 9.0F * line.painter.pxScale) / 2.0F;
               if (perCharMode) {
                  // 逐字状态按「整行字符序」切片（行内图片段的字符不占位但占索引）
                  int pieceChars = piece.text.plain().length();
                  FontEffect.State.CharState[] slice = sliceStates(fxs.charStates, charBase, pieceChars);
                  TextPainter.drawRichPerChar(
                     graphics, drawPainter, piece.text, pieceX, textY, alpha,
                     glowMult, line.params.dissolve, slice
                  );
                  charBase += pieceChars;
               } else if (extrudeMode) {
                  TextPainter.drawRichExtruded(
                     graphics, drawPainter, piece.text, pieceX, textY, alpha,
                     glowMult, line.params.dissolve,
                     fxs.extrudeDepth, fxs.extrudeStepX, fxs.extrudeStepY, fxs.extrudeColor
                  );
               } else {
                  TextPainter.drawRichBlurred(
                     graphics, drawPainter, piece.text, pieceX, textY, alpha,
                     glowMult, line.params.dissolve, line.params.blur, line.params.blurRadius
                  );
               }
            }
         }
         endTransform(graphics, posed);

         // v1.0.2：字体特效渲染钩子（shader 路径，主体之后）
         if (hook != null) {
            hook.afterLine(hookCtx);
         }

         // v1.0.2：GLSL 着色器通道（glitch / bloom 的 GPU 逐像素路径；失败自动回落 CPU）
         if (line.fx != null && !line.fx.shaderProgram().isEmpty()) {
            FontFxShaderPass.render(graphics, drawPainter, flow, x, y, width, lineHeight, alpha,
               lineAge, elapsed, line.fx, fxs);
         }

         // v1.0.1：上层装饰（画在字幕前面）
         if (line.decoration != null && line.decoration.isFront()) {
            this.drawDecoration(graphics, line.decoration, x, y, width, lineHeight, alpha, elapsed, lineAge);
         }
      }

      // v0.2.5：上层粒子
      if (particles != null && particlesFront) {
         drawGroupParticles(graphics, particles, elapsed, xs, ys, widths, heights, globalAlpha);
      }
   }

   private void renderVertical(
      GuiGraphics graphics, List<SubtitleRenderer.VisualLine> lines, LayoutConfig layout,
      int screenWidth, int screenHeight, float globalAlpha, double elapsed
   ) {
      float columnSpacing = (float)layout.getLineSpacing();
      float charSpacing = (float)layout.getCharSpacing();
      float columnWidth = 0.0F;
      float maxColumnHeight = 0.0F;
      // v1.0.2：竖排逐字状态支持（字符序全局对齐）
      int verticalCharBase = 0;

      for (SubtitleRenderer.VisualLine line : lines) {
         InlineImageLayout.Result flow = line.flow(line.rich, screenWidth, screenHeight, true);
         columnWidth = Math.max(columnWidth, (float)flow.maxCross);
         maxColumnHeight = Math.max(maxColumnHeight, (float)flow.totalAdvance);
      }

      float step = columnWidth + columnSpacing;
      float blockWidth = (float)lines.size() * step - columnSpacing;
      float baseX = anchorX(layout.getAnchor(), screenWidth, blockWidth, layout.getOffsetX());
      float baseY = anchorY(layout.getAnchor(), screenHeight, maxColumnHeight, layout.getOffsetY());

      // v0.2.5：竖排块级粒子（区域 = 整个竖排块外扩 margin）
      ParticleConfig particles = lines.get(0).particles;
      if (particles != null && particles.isEnabled() && !particles.isFront()) {
         float margin = (float)particles.getMargin();
         long seed = particleSeed(particles);
         ParticlePainter.draw(graphics, particles, elapsed,
            baseX - margin, baseY - margin, blockWidth + margin * 2.0F, maxColumnHeight + margin * 2.0F,
            globalAlpha, seed);
      }

      for (int i = 0; i < lines.size(); i++) {
         SubtitleRenderer.VisualLine line = lines.get(i);
         float lineAge = (float)(elapsed - line.lineStart);
         float columnX = layout.getMode() == LayoutMode.VERTICAL_RIGHT
            ? baseX + (float)(lines.size() - 1 - i) * step
            : baseX + (float)i * step;
         IdleAnimation.Effect fx = IdleAnimation.evaluate(line.idle, elapsed);
         RichText toDraw = IdleAnimation.applyShimmer(line.rich, line.idle, elapsed);
         InlineImageLayout.Result flow = line.flow(toDraw, screenWidth, screenHeight, true);

         // v0.2.5：关键帧采样
         KeyframeTrack.State kf = line.keyframes == null ? null : line.keyframes.sample(lineAge);
         float kdx = kf == null ? 0.0F : kf.dx;
         float kdy = kf == null ? 0.0F : kf.dy;
         float kscale = kf == null ? 1.0F : Math.max(0.0F, kf.scale);
         float krot = kf == null ? 0.0F : kf.rotationDeg;
         float kalpha = kf == null ? 1.0F : kf.alpha;

         float alpha = line.params.alpha * globalAlpha * fx.alpha * kalpha;
         float charHeight = 9.0F * line.painter.pxScale + charSpacing;
         float rotation = line.params.rotationDeg + krot;

         // v0.2.5：自定义发光特效
         TextPainter.Style drawPainter = this.applyGlowEffect(line, elapsed);
         float glowMult = line.params.glowMultiplier;
         if (line.glowEffect != null && line.glowEffect.isEnabled()) {
            glowMult *= (float)line.glowEffect.evaluate(elapsed * 1000.0);
         }

         // v1.0.2：字体特效（块级位移 / 缩放 / 旋转 / 渐变 / 发光；竖排不画拖尾）
         FontEffect.State fxs = this.sampleFontFx(line, lineAge, elapsed);
         if (fxs != null) {
            kdx += fxs.dx;
            kdy += fxs.dy;
            kscale *= Math.max(0.0F, fxs.scale);
            krot += fxs.rotationDeg;
            rotation += fxs.rotationDeg;
            alpha *= fxs.alpha;
            glowMult *= fxs.glowMultiplier;
         }

         columnX += kdx;
         float columnBaseY = baseY + kdy;
         // v1.0.1：下层装饰（竖排列盒）
         if (line.decoration != null && !line.decoration.isFront()) {
            this.drawDecoration(graphics, line.decoration, columnX, columnBaseY, columnWidth,
               (float)flow.totalAdvance, alpha, elapsed, lineAge);
         }

         boolean posed = withTransform(graphics,
            columnX + columnWidth / 2.0F, columnBaseY + (float)flow.totalAdvance / 2.0F, kscale, rotation);

         for (InlineImageLayout.Piece piece : flow.pieces) {
            float pieceY = columnBaseY + (float)piece.offset + line.params.offsetY + fx.offsetY;
            if (piece.isImage()) {
               float pieceX = columnX + (columnWidth - (float)piece.cross) / 2.0F + line.params.offsetX + fx.offsetX;
               this.drawImagePiece(graphics, piece, pieceX, pieceY, alpha, elapsed, lineAge);
            } else if (!piece.text.isEmpty()) {
               String plain = piece.text.plain();
               int offset = 0;
               int charIndex = 0;
               float cy = pieceY;
               // v1.0.2：竖排逐字状态（位移 / alpha / 颜色覆盖；缩放 / 旋转仅水平路径支持）
               boolean hasStates = fxs != null && fxs.charStates != null;
               while (offset < plain.length()) {
                  int codePoint = plain.codePointAt(offset);
                  String ch = new String(Character.toChars(codePoint));
                  float charWidth = TextPainter.measure(line.painter.font, ch, 0) * line.painter.pxScale;
                  float cx = columnX + (columnWidth - charWidth) / 2.0F + line.params.offsetX + fx.offsetX;
                  int argb = piece.text.colorAt(charIndex);
                  int flags = piece.text.flagsAt(charIndex);
                  float charAlpha = alpha;
                  float cdx = 0.0F;
                  float cdy = 0.0F;
                  if (hasStates) {
                     int gIdx = verticalCharBase + charIndex;
                     FontEffect.State.CharState cs = gIdx < fxs.charStates.length ? fxs.charStates[gIdx] : null;
                     if (cs != null) {
                        cdx = cs.dx;
                        cdy = cs.dy;
                        charAlpha *= cs.alpha;
                        if (cs.colorOverride != 0) {
                           argb = cs.colorOverride;
                        }
                     }
                  }
                  // 竖排逐字取色 + 取字体样式，{mc:...} / § / 炫光都生效
                  if (charAlpha > 0.004F) {
                     TextPainter.drawCharColoredBlurred(
                        graphics, drawPainter, ch, argb, flags,
                        cx + cdx, cy + cdy, charAlpha, glowMult, line.params.dissolve, line.params.blur, line.params.blurRadius
                     );
                  }
                  cy += charHeight;
                  offset += Character.charCount(codePoint);
                  charIndex++;
               }
               verticalCharBase += plain.length();
            }
         }
         endTransform(graphics, posed);

         // v1.0.1：上层装饰（竖排列盒）
         if (line.decoration != null && line.decoration.isFront()) {
            this.drawDecoration(graphics, line.decoration, columnX, columnBaseY, columnWidth,
               (float)flow.totalAdvance, alpha, elapsed, lineAge);
         }
      }

      if (particles != null && particles.isEnabled() && particles.isFront()) {
         float margin = (float)particles.getMargin();
         long seed = particleSeed(particles);
         ParticlePainter.draw(graphics, particles, elapsed,
            baseX - margin, baseY - margin, blockWidth + margin * 2.0F, maxColumnHeight + margin * 2.0F,
            globalAlpha, seed);
      }
   }

   /**
    * v0.2.5：把样式的自定义发光特效落到绘制样式副本上（开启 glow、覆盖颜色与半径）。
    * 返回原样式（无特效）或副本（有特效）；测量基准不变。
    */
   private TextPainter.Style applyGlowEffect(SubtitleRenderer.VisualLine line, double elapsed) {
      GlowConfig glow = line.glowEffect;
      if (glow == null || !glow.isEnabled()) {
         return line.painter;
      }
      TextPainter.Style copy = line.painter.copy();
      copy.glow = true;
      copy.glowColor = glow.getColorArgb();
      copy.glowRadius = Math.max(1, glow.getRadius());
      // v0.2.7：隐藏开关取「或」——font.old_glow 与 glow_effect.old_glow 任一开启即走旧版重影。
      copy.oldGlow = copy.oldGlow || glow.isOldGlow();
      return copy;
   }

   /** v0.2.5：按组绘制粒子（区域 = 组内所有行包围盒的并集外扩 margin）。 */
   private static void drawGroupParticles(
      GuiGraphics graphics, ParticleConfig cfg, double elapsed,
      float[] xs, float[] ys, float[] widths, float[] heights, float globalAlpha
   ) {
      if (xs.length == 0) {
         return;
      }
      float minX = Float.MAX_VALUE;
      float minY = Float.MAX_VALUE;
      float maxX = -Float.MAX_VALUE;
      float maxY = -Float.MAX_VALUE;
      for (int i = 0; i < xs.length; i++) {
         minX = Math.min(minX, xs[i]);
         minY = Math.min(minY, ys[i]);
         maxX = Math.max(maxX, xs[i] + widths[i]);
         maxY = Math.max(maxY, ys[i] + heights[i]);
      }
      float margin = (float)cfg.getMargin();
      ParticlePainter.draw(graphics, cfg, elapsed,
         minX - margin, minY - margin,
         maxX - minX + margin * 2.0F, maxY - minY + margin * 2.0F,
         globalAlpha, particleSeed(cfg));
   }

   /** 粒子种子：来自贴图路径与数量的稳定哈希，跨帧一致。 */
   private static long particleSeed(ParticleConfig cfg) {
      return cfg.getPath().hashCode() * 31L + cfg.getCount();
   }

   /**
    * v1.0.2：CPU 色差重影——把该行文字以纯红 / 纯青两份副本沿 ±chroma 错开绘制
    * （glitch_shift 的 RGB 分离观感；shader 模式下由 GLSL 完成，此方法不参与）。
    */
   private void drawChromaCopies(
      GuiGraphics graphics, TextPainter.Style painter, InlineImageLayout.Result flow,
      SubtitleRenderer.VisualLine line, float x, float y, float lineHeight, float alpha,
      FontEffect.State fxs
   ) {
      float ca = alpha * fxs.chromaAlpha;
      if (ca <= 0.01F) {
         return;
      }
      TextPainter.Style flat = TextPainter.withoutGlow(painter);
      for (InlineImageLayout.Piece piece : flow.pieces) {
         if (piece.isImage() || piece.text.isEmpty()) {
            continue;
         }
         float textY = y + (lineHeight - 9.0F * line.painter.pxScale) / 2.0F;
         TextPainter.drawRich(graphics, flat, tinted(piece.text, 0xFFFF4040),
            x + (float)piece.offset + fxs.chroma, textY, ca, 0.0F, 0.0F);
         TextPainter.drawRich(graphics, flat, tinted(piece.text, 0xFF3BE8FF),
            x + (float)piece.offset - fxs.chroma, textY, ca, 0.0F, 0.0F);
      }
   }

   /** 纯色副本（丢弃行内图片锚点，保留分段结构与字体样式位）。 */
   private static RichText tinted(RichText text, int color) {
      List<RichText.Run> runs = new ArrayList<>();
      for (RichText.Run run : text.runs()) {
         runs.add(new RichText.Run(run.text, color, run.flags));
      }
      return RichText.of(runs);
   }

   /** v1.0.2：切出整行字符序中 [base, base+n) 的逐字状态（越界补中性状态）。 */
   private static FontEffect.State.CharState[] sliceStates(FontEffect.State.CharState[] states, int base, int n) {
      FontEffect.State.CharState[] out = new FontEffect.State.CharState[n];
      for (int i = 0; i < n; i++) {
         int idx = base + i;
         out[i] = states != null && idx >= 0 && idx < states.length ? states[idx] : null;
      }
      return out;
   }

   /** v1.0.2：对该行求值字体特效（无特效 / 第三方异常返回 null，不拖垮字幕渲染）。 */
   private static FontEffect.State sampleFontFx(SubtitleRenderer.VisualLine line, double ageSeconds, double elapsed) {
      if (line.fx == null) {
         return null;
      }
      FontEffect.Context context = new FontEffect.Context(
         ageSeconds, elapsed, line.params.seed, line.fx.customParams(),
         line.rich.plain().length(), line.painter.color
      );
      try {
         return line.fx.sample(context);
      } catch (Throwable ignored) {
         return null;
      }
   }

   /**
    * v1.0.2：沿运动反方向绘制整行拖尾副本（shooting_star 等）。
    * 只拖文字段（图片 / GIF 不参与拖尾），拖尾不做缩放旋转 pose（简化，视觉上拖尾本就弥散）。
    */
   private void drawTrail(
      GuiGraphics graphics, TextPainter.Style painter, InlineImageLayout.Result flow,
      SubtitleRenderer.VisualLine line, float x, float y, float lineHeight, float alpha,
      FontEffect.State fxs, float glowMult
   ) {
      if (fxs.trailCount <= 0) {
         return;
      }
      float base = alpha * fxs.trailAlpha;
      for (int t = 1; t <= fxs.trailCount && base > 0.01F; t++) {
         float segmentAlpha = base * (float)Math.pow(fxs.trailFalloff, t - 1);
         if (segmentAlpha <= 0.01F) {
            break;
         }
         float trailX = x + fxs.trailStepX * t;
         float trailY = y + fxs.trailStepY * t;
         for (InlineImageLayout.Piece piece : flow.pieces) {
            if (piece.isImage() || piece.text.isEmpty()) {
               continue;
            }
            float pieceX = trailX + (float)piece.offset;
            float textY = trailY + (lineHeight - 9.0F * line.painter.pxScale) / 2.0F;
            TextPainter.drawRichBlurred(
               graphics, painter, piece.text, pieceX, textY, segmentAlpha,
               glowMult * fxs.trailGlow, line.params.dissolve, 0.0F, 0.0F
            );
         }
      }
   }

   /** 绘制一个图片 Piece（静态图或 GIF 当前帧），尺寸 / UV 由 ImageSizing 预先算好。 */
   private void drawImagePiece(
      GuiGraphics graphics, InlineImageLayout.Piece piece, float x, float y, float alpha, double elapsed, float ageSeconds
   ) {
      InlineImage image = piece.image;
      if (image == null || piece.placement == null) {
         return;
      }
      ImageTexture texture = ImageTexture.resolve(image.getPath(), image.getSource());
      if (!texture.isValid()) {
         return;
      }
      ResourceLocation location = texture.frameAt(elapsed, image.getFps());
      if (location == null) {
         return;
      }
      float imageAlpha = alpha * image.getAlpha();
      ImageSizing.Placement p = piece.placement;
      float px = x + (float)p.offsetX + (float)image.getOffsetX();
      float py = y + (float)p.offsetY + (float)image.getOffsetY();
      float kscale = 1.0F;
      float krot = 0.0F;

      // v0.2.5：图片自己的关键帧（移动 / 缩放 / 旋转 / 渐变），时间基准 = 所在句出现时刻
      KeyframeTrack track = image.getKeyframes();
      if (track != null && !track.isEmpty()) {
         KeyframeTrack.State s = track.sample(ageSeconds);
         imageAlpha *= Math.max(0.0F, Math.min(1.0F, s.alpha));
         px += s.dx;
         py += s.dy;
         kscale = Math.max(0.0F, s.scale);
         krot = s.rotationDeg;
      }
      if (imageAlpha <= 0.01F) {
         return;
      }
      float drawW = Math.max(1.0F, (float)p.drawW);
      float drawH = Math.max(1.0F, (float)p.drawH);
      boolean posed = withTransform(graphics, px + drawW / 2.0F, py + drawH / 2.0F, kscale, krot);
      graphics.setColor(1.0F, 1.0F, 1.0F, imageAlpha);
      graphics.blit(
         location,
         (int)px,
         (int)py,
         (int)drawW,
         (int)drawH,
         (float)p.uOffset,
         (float)p.vOffset,
         Math.max(1, (int)p.uWidth),
         Math.max(1, (int)p.vHeight),
         piece.srcW,
         piece.srcH
      );
      graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
      endTransform(graphics, posed);
   }

   /**
    * v1.0.1：在字幕包围盒附近绘制一条附加装饰特效（PNG / GIF + 移动/旋转/缩放）。
    * boxX/boxY/boxW/boxH 为该行（或该组）的屏幕包围盒；装饰按 anchor + 偏移定位，
    * 再叠加 {@link DecorationMotion} 求值出的周期性运动。
    */
   private void drawDecoration(
      GuiGraphics graphics, DecorationEffect deco, float boxX, float boxY, float boxW, float boxH,
      float baseAlpha, double elapsed, double ageSeconds
   ) {
      if (deco == null || deco.getPath().isEmpty()) {
         return;
      }
      ImageTexture texture = ImageTexture.resolve(deco.getPath(), deco.getSource());
      if (!texture.isValid()) {
         return;
      }
      ResourceLocation location = texture.frameAt(elapsed, deco.getFps());
      if (location == null) {
         return;
      }

      DecorationMotion.State motion = DecorationMotion.evaluate(deco, ageSeconds);
      float alpha = baseAlpha * motion.alpha;
      if (alpha <= 0.01F) {
         return;
      }

      // 尺寸：像素或相对字幕包围盒
      float drawW = deco.isRelativeSize() ? Math.max(1.0F, deco.getWidth() * boxW) : Math.max(1.0F, deco.getWidth());
      float drawH = deco.isRelativeSize() ? Math.max(1.0F, deco.getHeight() * boxH) : Math.max(1.0F, deco.getHeight());

      // 锚点：把字幕包围盒当作"屏幕"求相对定位，再加回盒子左上角
      float ax = anchorX(deco.getAnchor(), (int)boxW, drawW, 0);
      float ay = anchorY(deco.getAnchor(), (int)boxH, drawH, 0);
      float x = boxX + ax + deco.getOffsetX() + motion.offsetX;
      float y = boxY + ay + deco.getOffsetY() + motion.offsetY;

      boolean posed = withTransform(graphics, x + drawW / 2.0F, y + drawH / 2.0F, motion.scale, motion.rotationDeg);
      graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
      graphics.blit(location, (int)x, (int)y, (int)drawW, (int)drawH, 0.0F, 0.0F,
         1, 1, texture.width(), texture.height());
      graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
      endTransform(graphics, posed);
   }

   /**
    * v0.2.5：以 (pivotX, pivotY) 为中心应用缩放与旋转的 pose 变换。
    * 不需要变换时返回 false（调用方据此决定是否 popPose）。
    */
   static boolean withTransform(GuiGraphics graphics, float pivotX, float pivotY, float scale, float rotation) {
      if (scale == 1.0F && rotation == 0.0F) {
         return false;
      }
      graphics.pose().pushPose();
      graphics.pose().translate(pivotX, pivotY, 0.0F);
      if (scale != 1.0F) {
         graphics.pose().scale(scale, scale, 1.0F);
      }
      if (rotation != 0.0F) {
         graphics.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
      }
      graphics.pose().translate(-pivotX, -pivotY, 0.0F);
      return true;
   }

   static void endTransform(GuiGraphics graphics, boolean posed) {
      if (posed) {
         graphics.pose().popPose();
      }
   }

   static float anchorX(Anchor anchor, int screenWidth, float width, int offsetX) {
      if (anchor.isLeft()) {
         return (float)offsetX;
      } else {
         return anchor.isRight() ? (float)(screenWidth + offsetX) - width : (float)screenWidth / 2.0F + (float)offsetX - width / 2.0F;
      }
   }

   static float anchorY(Anchor anchor, int screenHeight, float height, int offsetY) {
      if (anchor.isTop()) {
         return (float)offsetY;
      } else {
         return anchor.isBottom() ? (float)(screenHeight + offsetY) - height : ((float)screenHeight - height) / 2.0F + (float)offsetY;
      }
   }

   private static LineGrouping.Key keyOf(LayoutConfig layout, String screens) {
      return new LineGrouping.Key(
         layout.isVertical(), String.valueOf(layout.getAnchor()),
         layout.getOffsetX(), layout.getOffsetY(), layout.getLineSpacing(), layout.getCharSpacing(),
         screens
      );
   }

   private static final class VisualLine {
      final RichText rich;
      final TextPainter.Style painter;
      final RenderParams params;
      /** v0.2.3：该行所属 type 的常驻动画配置。 */
      final IdleAnimationConfig idle;
      /** v0.2.4：该行所属句子的布局（.sfst 每句可不同）。 */
      final LayoutConfig layout;
      /** v0.2.4：布局签名，用于分组渲染。 */
      final LineGrouping.Key key;
      /** v0.2.5：关键帧轨道（样式级，可能为 null）。 */
      final KeyframeTrack keyframes;
      /** v0.2.5：字幕周围粒子配置（可能为 null）。 */
      final ParticleConfig particles;
      /** v0.2.5：自定义发光特效配置（可能为 null）。 */
      final GlowConfig glowEffect;
      /** v1.0.1：附加的独立装饰特效（由 style.decorate_ref 解析，可能为 null）。 */
      final DecorationEffect decoration;
      /** v1.0.2：幕布白名单（null = 未绑定，全屏渲染）。 */
      final java.util.List<String> screens;
      /** v1.0.2：字体特效（可能为 null）。 */
      final FontEffect fx;
      /** v1.0.4：fx_font 生效开关（fx_font 开启且特效可用）。true 时 2D 装饰层全部跳过。 */
      final boolean fxOnly;
      /** v0.2.5：该句在字幕时间轴上的出现时刻（关键帧时间基准）。 */
      final double lineStart;

      VisualLine(RichText rich, TextPainter.Style painter, RenderParams params, SubtitleStyleConfig style, SubtitleEntry entry) {
         this.rich = rich;
         this.painter = painter;
         this.params = params;
         // v1.0.2：字体特效（逐句覆盖 > 样式）；fx_font 开关
         String fxId = entry.getFontFxOverride() != null ? entry.getFontFxOverride() : style.getFontFx();
         this.fx = fxId == null || fxId.isEmpty() ? null : FontEffectRegistry.get(fxId);
         // v1.0.4：fx_font —— 只走特效字：跳过 2D 样式装饰层（outline/glow/装饰框/粒子/常驻动画），
         // 字形已由 fx 独立样式构建；普通 style 条目不受影响，仍走现有 2D 渲染框架。
         this.fxOnly = entry.isFxOnly() && this.fx != null;
         this.idle = this.fxOnly ? null : style.getIdleAnimation();
         // v1.0.4：pos —— 屏幕相对显示坐标（相对屏幕中心的偏移），逐句覆盖样式布局
         int[] pos = entry.getPos();
         if (pos != null) {
            LayoutConfig posLayout = style.getLayout().copy();
            posLayout.setAnchor(Anchor.CENTER);
            posLayout.setOffsetX(pos[0]);
            posLayout.setOffsetY(pos[1]);
            this.layout = posLayout;
         } else {
            this.layout = style.getLayout();
         }
         // v1.0.2：幕布白名单（逐句覆盖 > 类型样式）；"*" 或空 = 未绑定
         java.util.List<String> screens = entry.getScreenBind() != null ? entry.getScreenBind() : style.getScreenBind();
         if (screens != null && (screens.isEmpty() || screens.contains(ScreenStage.ANY))) {
            screens = null;
         }
         this.screens = screens;
         this.key = keyOf(this.layout, screens == null ? null : String.join(",", screens));
         this.keyframes = style.getKeyframes();
         this.particles = this.fxOnly ? null : style.getParticles();
         this.glowEffect = this.fxOnly ? null : style.getGlowEffect();
         this.decoration = !this.fxOnly && !style.getDecorateRef().isEmpty()
            ? DecorationRegistry.get(style.getDecorateRef()) : null;
         this.lineStart = entry.getStart();
      }

      /** 编译「文字 + 图片」的一维流布局；vertical 决定主方向。 */
      InlineImageLayout.Result flow(RichText text, int screenW, int screenH, boolean vertical) {
         final TextPainter.Style p = this.painter;
         final float charH = 9.0F * p.pxScale;
         final float charSpacing = (float)this.layout.getCharSpacing();
         InlineImageLayout.Metrics metrics = new InlineImageLayout.Metrics() {
            @Override
            public double textAdvance(RichText part) {
               if (vertical) {
                  int n = part.charCount();
                  return n <= 0 ? 0.0 : (double)n * (charH + charSpacing) - charSpacing;
               }
               return TextPainter.measureRich(p.font, part, p.charSpacing) * p.pxScale;
            }

            @Override
            public double textCross(RichText part) {
               return vertical ? VisualLine.maxCharWidth(p, part) : charH;
            }

            @Override
            public int[] imageSource(InlineImage image) {
               return ImageTexture.sizeOf(image.getPath(), image.getSource());
            }
         };
         return InlineImageLayout.layout(text, metrics, screenW, screenH, vertical);
      }

      float lineHeight(InlineImageLayout.Result flow) {
         return Math.max(9.0F * this.painter.pxScale, (float)flow.maxCross);
      }

      static float maxCharWidth(TextPainter.Style p, RichText text) {
         float max = 0.0F;
         String plain = text.plain();
         int offset = 0;
         while (offset < plain.length()) {
            int codePoint = plain.codePointAt(offset);
            String ch = new String(Character.toChars(codePoint));
            max = Math.max(max, TextPainter.measure(p.font, ch, 0));
            offset += Character.charCount(codePoint);
         }
         return max * p.pxScale;
      }
   }
}
