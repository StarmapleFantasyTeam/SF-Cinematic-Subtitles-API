package sfmod.cinematic_subtitles.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.fontfx.FontEffect;
import sfmod.cinematic_subtitles.fontfx.FontEffectRegistry;
import sfmod.cinematic_subtitles.world3d.ErasureState;
import sfmod.cinematic_subtitles.world3d.MotionEase;
import sfmod.cinematic_subtitles.world3d.TextMaskRegistry;
import sfmod.cinematic_subtitles.world3d.WorldSurface;
import sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry;
import sfmod.cinematic_subtitles.world3d.WorldTextFxAdapter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * v1.1.0：世界空间投影字幕渲染器（客户端）。
 *
 * <p>把 {@link WorldSurfaceRegistry} 里的世界字幕 / 贴花按"场景内投影元素"绘制到 3D 空间：
 * 绑定世界坐标 / 实体 / 方块 / 自定义元素，支持 billboard / 面贴合 / 世界对齐三种几何。
 * 在 {@link RenderLevelStageEvent.Stage#AFTER_LEVEL} 阶段绘制，复用世界深度缓冲——
 * 因此字幕天然被前方几何遮挡；遮挡擦除由 {@link ErasureState} 逐字形管理，且只有持有
 * {@link TextMaskRegistry} 标记的元素才参与"擦除白名单"。</p>
 *
 * <p>纯客户端：即使是无服务端的假 clientLevel，只要提供了 camera / level 上下文即可绘制；
 * 元素绑定为 {@link WorldSurface.BindType#ELEMENT} 时用宿主声明的虚拟坐标，不查服务端。</p>
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = "cinematic_subtitles", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WorldSpaceRenderer {
   /** 原生字体图集（与 RenderType.text 匹配）。 */
   private static final ResourceLocation DEFAULT_FONT_TEXTURE =
      new ResourceLocation("minecraft", "textures/font/default.png");
   /** 运行时擦除状态机：surface id -> state。跨帧复用，完全擦除即从注册表移除。 */
   private static final Map<String, ErasureState> STATES = new HashMap<>();

   private WorldSpaceRenderer() {
   }

   /** 资源重载 / 场景切换时清空运行时状态。 */
   public static void reset() {
      STATES.clear();
   }

   @SubscribeEvent
   public static void onRenderLevel(RenderLevelStageEvent event) {
      if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null) {
         // 无 level（如纯标题界面）：世界字幕不渲染，但注册表保留，等 level 就绪再画
         return;
      }
      double time = mc.level.getGameTime() + event.getPartialTick();
      List<WorldSurface> visible = new java.util.ArrayList<>(WorldSurfaceRegistry.visibleAt(time));
      // v1.1.0：把 .sfst 里标记 world:true 的字幕行桥接成世界空间投影
      visible.addAll(collectWorldHintSurfaces(time));
      if (visible.isEmpty()) {
         return;
      }

      PoseStack pose = event.getPoseStack();
      Camera camera = event.getCamera();
      Vec3 camPos = camera.getPosition();
      MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
      Font font = mc.font;

      for (WorldSurface surface : visible) {
         Vec3 origin = resolveOrigin(surface, mc, camPos, event.getPartialTick());
         // v1.1.1：时间轴运动轨道覆盖静态坐标（按时间采样世界坐标 + 相对坐标叠加）
         sfmod.cinematic_subtitles.world3d.WorldMotionTrack.MotionState motion = surface.motionAt(time);
         if (motion != null) {
            double px = motion.x, py = motion.y, pz = motion.z;
            if (surface.isRelative()) {
               Vec3 base = origin != null ? origin : camPos;
               px += base.x;
               py += base.y;
               pz += base.z;
            }
            origin = new Vec3(px, py, pz);
         }
         if (origin == null) {
            continue;
         }
         // 视锥外快速跳过（距离剔除：超过 256 格不绘制）
         if (origin.distanceToSqr(camPos) > 256.0 * 256.0) {
            continue;
         }
         drawSurface(surface, origin, motion, camPos, camera, pose, buffers, font, time);
      }
      // 立即提交，避免与后续半透明层混合出问题
      buffers.endBatch(RenderType.text(DEFAULT_FONT_TEXTURE));
   }

   /** 把活跃字幕表里带 WorldHint(world:true) 的行临时转成 WorldSurface（不入注册表，避免常驻）。 */
   private static java.util.List<WorldSurface> collectWorldHintSurfaces(double time) {
      java.util.List<WorldSurface> out = new java.util.ArrayList<>();
      for (sfmod.cinematic_subtitles.subtitle.SubtitleInstance inst
         : sfmod.cinematic_subtitles.subtitle.SubtitleManager.get().getRenderable()) {
         sfmod.cinematic_subtitles.subtitle.SubtitleTable table = inst.getTable();
         if (table == null) {
            continue;
         }
         double elapsed = inst.getElapsed();
         for (sfmod.cinematic_subtitles.subtitle.SubtitleEntry e : table.entriesFor("default")) {
            sfmod.cinematic_subtitles.subtitle.WorldHint h = e.getWorldHint();
            if (h == null || !h.enabled || elapsed < e.getStart() || elapsed > e.getEnd()) {
               continue;
            }
            WorldSurface.Kind kind = WorldSurface.Kind.TEXT;
            WorldSurface.Placement place = parsePlacement(h.placement);
            WorldSurface.CropMode crop = parseCrop(h.crop);
            WorldSurface.Erasure er = h.erase
               ? new WorldSurface.Erasure(true, h.removeWhenFullyMasked, h.eraseEnterMs, h.eraseExitMs)
               : WorldSurface.Erasure.none();
            WorldSurface.Frame frame = h.scale <= 0.0 || Math.abs(h.scale - 1.0) < 1.0E-6
               ? WorldSurface.fullFrame(crop)
               : WorldSurface.percentFrame(1920, 1080, crop, h.scale);
            // v1.1.1：解析运动轨道并套用脚本指定的运动模式（ease 全局 + pos/rot 覆盖）
            sfmod.cinematic_subtitles.world3d.WorldMotionTrack motion =
               sfmod.cinematic_subtitles.world3d.WorldMotionTrack.parseCompact(h.motionRaw);
            if (motion != null && (h.ease != null || h.posEase != null || h.rotEase != null)) {
               String pe = h.posEase != null ? h.posEase : h.ease;
               String re = h.rotEase != null ? h.rotEase : h.ease;
               motion = motion.withEase(pe, re);
            }
            WorldSurface.Builder b = WorldSurface.builder()
               .id("sfst_" + inst.getType() + "_" + e.hashCode())
               .time(e.getStart(), e.getEnd())
               .text(e.getText().raw())
               .style(e.getTypeOverride())
               .placement(place)
               .frame(frame)
               .erasure(er)
               .thickness(h.thickness)
               .extrudeColor(h.extrudeColor)
               .fx(h.fxId)
               .motion(motion)
               .spin(h.spinAxis, h.spinDeg)
               .spinEase(h.spinEase)
               .tags(h.tags.toArray(new String[0]));
            if (h.coord != null && h.coord.length >= 3) {
               b.bindWorld(h.coord[0], h.coord[1], h.coord[2]);
            } else {
               applyBind(b, h.bind, h.target);
            }
            out.add(b.build());
         }
      }
      return out;
   }

   private static void applyBind(WorldSurface.Builder b, String bind, String target) {
      if (bind == null || target == null) {
         b.bindElement("sfst_world");
         return;
      }
      String k = bind.trim().toLowerCase();
      try {
         if (k.equals("entity")) {
            b.bindEntity(target);
         } else if (k.equals("block")) {
            String[] p = target.split("[,;，；]");
            if (p.length >= 4) {
               b.bindBlock(Double.parseDouble(p[0]), Double.parseDouble(p[1]),
                  Double.parseDouble(p[2]), (int)Double.parseDouble(p[3]));
            } else if (p.length >= 3) {
               b.bindBlock(Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]), 0);
            } else {
               b.bindElement(target);
            }
         } else if (k.equals("world")) {
            String[] p = target.split("[,;，；]");
            if (p.length >= 3) {
               b.bindWorld(Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]));
            } else {
               b.bindElement(target);
            }
         } else {
            b.bindElement(target);
         }
      } catch (NumberFormatException e) {
         b.bindElement(target);
      }
   }

   private static WorldSurface.Placement parsePlacement(String raw) {
      if (raw == null) {
         return WorldSurface.Placement.BILLBOARD;
      }
      String v = raw.trim().toLowerCase();
      if (v.equals("face") || v.equals("decal")) {
         return WorldSurface.Placement.FACE;
      }
      if (v.equals("world") || v.equals("world_aligned")) {
         return WorldSurface.Placement.WORLD_ALIGNED;
      }
      return WorldSurface.Placement.BILLBOARD;
   }

   private static WorldSurface.CropMode parseCrop(String raw) {
      if (raw == null) {
         return WorldSurface.CropMode.FIT;
      }
      String v = raw.trim().toLowerCase();
      if (v.equals("crop")) {
         return WorldSurface.CropMode.CROP;
      }
      if (v.equals("fill") || v.equals("cover")) {
         return WorldSurface.CropMode.FILL;
      }
      return WorldSurface.CropMode.FIT;
   }

   /** 解析绑定的世界坐标；实体/元素跟随当前位置。 */
   private static Vec3 resolveOrigin(WorldSurface s, Minecraft mc, Vec3 camPos, float partialTick) {
      double[] c = s.getBindCoord();
      switch (s.getBindType()) {
         case WORLD:
            return c != null && c.length >= 3 ? new Vec3(c[0], c[1], c[2]) : null;
         case BLOCK:
            return c != null && c.length >= 3 ? new Vec3(c[0] + 0.5, c[1] + 0.5, c[2] + 0.5) : null;
         case ENTITY:
            if (s.getBindId() == null) {
               return null;
            }
            // 查客户端已同步实体（按 uuid / 名称；无服务端时找不到返回 null）
            final String wanted = s.getBindId().trim();
            java.util.List<Entity> found = mc.level.getEntities(
               net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
               new net.minecraft.world.phys.AABB(camPos.add(-256, -256, -256), camPos.add(256, 256, 256)),
               e -> {
                  if (wanted.equals(e.getUUID().toString())) {
                     return true;
                  }
                  Component name = e.getDisplayName();
                  return name != null && wanted.equals(name.getString());
               }
            );
            if (!found.isEmpty()) {
               Entity e = found.get(0);
               return e.getPosition(partialTick).add(0, e.getBbHeight() + 0.2, 0);
            }
            return null;
         case ELEMENT:
            // 假 clientLevel / 代码生成元素：用宿主声明的世界坐标；无坐标时用相机前方 8 格
            if (c != null && c.length >= 3) {
               return new Vec3(c[0], c[1], c[2]);
            }
            return camPos.add(mc.player.getLookAngle().scale(8.0));
         default:
            return null;
      }
   }

   /** 绘制一条 Surface。 */
   private static void drawSurface(
      WorldSurface s, Vec3 origin,
      sfmod.cinematic_subtitles.world3d.WorldMotionTrack.MotionState motion,
      Vec3 camPos, Camera camera, PoseStack pose,
      MultiBufferSource.BufferSource buffers, Font font, double time
   ) {
      String text = s.getContent();
      if (text == null || text.isEmpty()) {
         return;
      }
      int unitCount = Math.max(1, text.codePointCount(0, text.length()));
      ErasureState state = STATES.computeIfAbsent(s.getId(), k -> new ErasureState(unitCount, s.getErasure()));
      if (state.unitCount() != unitCount) {
         state = new ErasureState(unitCount, s.getErasure());
         STATES.put(s.getId(), state);
      }
      // 完全擦除：立即停止渲染并从注册表移除，避免掩码持续累加
      if (state.isFullyErased()) {
         WorldSurfaceRegistry.remove(s.getId());
         STATES.remove(s.getId());
         return;
      }

      // 计算哪些字形单元此刻被"带 text_mask 标记的元素"覆盖（投影到字幕平面的近似判定）
      boolean[] covered = computeCovered(s, origin, camPos, camera, unitCount);
      state.advance(16.7, covered, s.getErasure().enabled);

      // ---- v1.1.1：附加特效求值（shooting star / extrude / glitch 等）----
      FontEffect.State fxState = null;
      if (s.getFxId() != null && !s.getFxId().isBlank()) {
         FontEffect fx = FontEffectRegistry.get(s.getFxId());
         if (fx != null) {
            double age = time - s.getStart();
            FontEffect.Context ctx = new FontEffect.Context(age, time, s.getId().hashCode(),
               fx.customParams(), unitCount, FontConfig.parseColor(s.getFont().getColor()));
            fxState = fx.sample(ctx);
         }
      }
      WorldTextFxAdapter.Adapted fx = WorldTextFxAdapter.adapt(s, fxState);

      // 旋转：轨道 yaw/pitch/roll + 自转（绕指定轴）+ 特效附加旋转
      float extraYaw = motion == null ? 0.0F : (float)motion.yawDeg;
      float extraPitch = motion == null ? 0.0F : (float)motion.pitchDeg;
      float extraRoll = motion == null ? 0.0F : (float)motion.rollDeg;
      double age = Math.max(0.0, time - s.getStart());
      // v1.1.1：自转运动模式——把线性相位 age/span 经过缓动曲线重新映射，
      // 再乘总行程 (span * spinDeg)，得到加速/减速/弹性自转；无模式则退化为匀速 age*spinDeg。
      float spin;
      String spinEase = s.getSpinEase();
      double span = Math.max(1.0E-9, s.getEnd() - s.getStart());
      if (spinEase != null && !spinEase.isBlank()) {
         double phase = Math.max(0.0, Math.min(1.0, age / span));
         spin = (float)(MotionEase.ease(spinEase).applyAsDouble(phase) * span * s.getSpinDeg());
      } else {
         spin = (float)(age * s.getSpinDeg());
      }
      switch (s.getSpinAxis()) {
         case "x" -> extraPitch += spin;
         case "y" -> extraYaw += spin;
         case "z" -> extraRoll += spin;
         case "camera" -> extraRoll += spin;
         default -> {
         }
      }
      extraRoll += fx.rotationDeg;

      // 位移：特效划入偏移（shooting star 入场）
      Vec3 drawOrigin = origin;
      if (fx.offsetX != 0.0 || fx.offsetY != 0.0 || fx.offsetZ != 0.0) {
         drawOrigin = origin.add(fx.offsetX, fx.offsetY, fx.offsetZ);
      }

      // 变换矩阵：把文字局部坐标变换到世界空间（billboard / 面贴合 / 世界对齐）
      Matrix4f transform = buildTransform(s, drawOrigin, camPos, camera, pose, extraYaw, extraPitch, extraRoll);
      FontConfig fc = s.getFont();
      int color = FontConfig.parseColor(fc.getColor());
      // 厚度侧面色（extrude 特效优先）
      int sideColor = fx.extrudeColor != 0 ? fx.extrudeColor : color;
      float glow = fx.glow;
      float scale = fontScale(s, camPos, drawOrigin);

      // ---- 拖尾副本（shooting star）：沿运动反方向画多层递减亮度的错位副本 ----
      for (int t = 1; t <= fx.trailCount; t++) {
         float ta = fx.trailAlpha * (float)Math.pow(0.6, t - 1);
         Vec3 trailOrigin = drawOrigin.add(-fx.trailStepX * t, -fx.trailStepY * t, 0.0);
         Matrix4f trailTf = buildTransform(s, trailOrigin, camPos, camera, pose, extraYaw, extraPitch, extraRoll);
         drawGlyphs(s.getContent(), font, trailTf, withAlpha(color, ta), state, 1.0F, buffers);
      }

      // ---- 厚度挤出（3D 立体字 / Extrude）：沿法线 -Z 逐层画暗色副本，最后画顶面 ----
      int layers = (int)Math.ceil(fx.thickness / Math.max(0.0001, BASE_LAYER_DEPTH));
      if (layers > 12) {
         layers = 12;
      }
      if (layers > 0) {
         float[] rgb = new float[]{
            ((sideColor >> 16) & 0xFF) / 255.0F,
            ((sideColor >> 8) & 0xFF) / 255.0F,
            (sideColor & 0xFF) / 255.0F
         };
         for (int layer = layers; layer >= 1; layer--) {
            float depth = (float)layer * BASE_LAYER_DEPTH;
            Matrix4f layerTf = new Matrix4f(transform).translate(0.0F, 0.0F, -depth);
            float shade = 1.0F - 0.06F * layer;
            int layerColor = (withAlpha(rgbColor(rgb, shade), 1.0F) & 0x00FFFFFF) | 0xFF000000;
            drawGlyphs(s.getContent(), font, layerTf, layerColor, state, 1.0F, buffers);
         }
      }
      // 顶面（主体）
      drawGlyphs(s.getContent(), font, transform, withAlpha(color, Math.min(1.0F, fx.alpha)), state, glow, buffers);
   }

   /** 单帧层深（世界单位），厚度 thickness 换算成挤出层数。 */
   private static final float BASE_LAYER_DEPTH = 0.006F;

   /** 逐码点绘制一行文字（复用擦除 alpha；glow>1 时以加色近似增强亮度）。 */
   private static void drawGlyphs(
      String text, Font font, Matrix4f transform, int argb,
      ErasureState state, float glow, MultiBufferSource.BufferSource buffers
   ) {
      int idx = 0;
      int offset = 0;
      float cursorX = 0.0F;
      while (offset < text.length()) {
         int cp = text.codePointAt(offset);
         String ch = new String(Character.toChars(cp));
         float a = state.alphaAt(idx);
         if (a > 0.004F) {
            int drawn = withAlpha(argb, ((argb >>> 24) / 255.0F) * a);
            if (glow > 1.0F) {
               drawn = brighten(drawn, glow);
            }
            font.drawInBatch(ch, cursorX, 0.0F, drawn, false,
               transform, buffers, Font.DisplayMode.NORMAL, 0, 0xFFFFFF);
         }
         cursorX += font.width(ch);
         offset += Character.charCount(cp);
         idx++;
      }
   }

   private static int rgbColor(float[] rgb, float shade) {
      int r = Math.max(0, Math.min(255, Math.round(rgb[0] * 255 * shade)));
      int g = Math.max(0, Math.min(255, Math.round(rgb[1] * 255 * shade)));
      int b = Math.max(0, Math.min(255, Math.round(rgb[2] * 255 * shade)));
      return 0xFF000000 | (r << 16) | (g << 8) | b;
   }

   private static int brighten(int argb, float factor) {
      int a = argb >>> 24;
      int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * Math.min(2.0F, factor)));
      int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * Math.min(2.0F, factor)));
      int b = Math.min(255, Math.round((argb & 0xFF) * Math.min(2.0F, factor)));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   /** 计算被 text_mask 标记元素覆盖的字形单元。当前版本按 surface 绑定的遮挡白名单粗粒度判定。 */
   private static boolean[] computeCovered(WorldSurface s, Vec3 origin, Vec3 camPos, Camera camera, int units) {
      boolean[] covered = new boolean[units];
      if (!s.getErasure().enabled || TextMaskRegistry.size() == 0) {
         return covered;
      }
      // 若该 surface 绑定的是被标记元素自身，则视为其"划过"字幕：按时间推进逐单元擦除
      if (s.getBindId() != null && TextMaskRegistry.isMarked(s.getBindId())) {
         // 被标记元素经过：整条按时间从右往左逐单元覆盖（由 ErasureState 的动画时长控制节奏）
         long now = System.currentTimeMillis();
         int step = (int)Math.floor((now / 100.0) % (units + 1));
         for (int i = 0; i < units; i++) {
            covered[i] = i >= units - step;
         }
      }
      return covered;
   }

   /** 构造文字到世界空间的变换矩阵。extraYaw/Pitch/Roll = 运动轨道 + 自转 + 特效附加旋转（度）。 */
   private static Matrix4f buildTransform(
      WorldSurface s, Vec3 origin, Vec3 camPos, Camera camera, PoseStack pose,
      float extraYaw, float extraPitch, float extraRoll
   ) {
      pose.pushPose();
      pose.translate(origin.x, origin.y, origin.z);
      float scale = fontScale(s, camPos, origin);
      switch (s.getPlacement()) {
         case BILLBOARD:
            // 面向相机：使用相机的朝向（lookAt 的逆）
            pose.mulPose(camera.rotation());
            break;
         case WORLD_ALIGNED:
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(s.getYawDeg() + extraYaw));
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(s.getPitchDeg() + extraPitch));
            break;
         case FACE:
            // 面贴合：方块面朝向（法线由 bindCoord[3] 给定）
            int face = faceOf(s);
            applyFaceRotation(pose, face);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(extraYaw));
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(extraPitch));
            break;
         default:
            pose.mulPose(camera.rotation());
      }
      // roll（Z 轴扭转 / billboard 内的平面旋转）对所有几何统一叠加
      if (extraRoll != 0.0F) {
         pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(extraRoll));
      }
      pose.scale(scale, scale, scale);
      Matrix4f m = pose.last().pose();
      pose.popPose();
      return m;
   }

   private static int faceOf(WorldSurface s) {
      double[] c = s.getBindCoord();
      return c != null && c.length >= 4 ? (int)c[3] : 0;
   }

   private static void applyFaceRotation(PoseStack pose, int face) {
      // 0=下 1=上 2=北 3=南 4=西 5=东（MC 面编号）
      switch (face) {
         case 0: pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90)); break;
         case 1: pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90)); break;
         case 2: pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180)); break;
         case 3: pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(0)); break;
         case 4: pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90)); break;
         case 5: pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90)); break;
         default: break;
      }
   }

   /** 字体世界空间缩放：按画幅百分比或距离衰减。 */
   private static float fontScale(WorldSurface s, Vec3 camPos, Vec3 origin) {
      WorldSurface.Frame f = s.getFrame();
      float base = f.autoFill ? 0.02F : 0.02F * (float)f.scalePercent;
      return Math.max(0.001F, base);
   }

   private static int withAlpha(int argb, float a) {
      int rgb = argb & 0x00FFFFFF;
      int alpha = Math.max(0, Math.min(255, Math.round(a * 255.0F)));
      return (alpha << 24) | rgb;
   }
}
