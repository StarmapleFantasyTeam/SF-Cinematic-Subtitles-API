package sfmod.cinematic_subtitles.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import sfmod.cinematic_subtitles.animation.AnimationRegistry;
import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.config.AnimationPreset;
import sfmod.cinematic_subtitles.config.AnimationPresetRegistry;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.config.SubtitleFormat;
import sfmod.cinematic_subtitles.config.SubtitleLibraryScanner;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.config.SubtitleTypeRegistry;
import sfmod.cinematic_subtitles.render.TextureRef;
import sfmod.cinematic_subtitles.subtitle.SubtitleInstance;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary;
import sfmod.cinematic_subtitles.subtitle.SubtitleManager;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;

@EventBusSubscriber(
   modid = "cinematic_subtitles",
   bus = Bus.FORGE,
   value = {Dist.CLIENT}
)
public class SubtitleCommand {
   private static final float DEFAULT_DURATION = 3.0F;

   @SubscribeEvent
   public static void onRegisterCommands(RegisterClientCommandsEvent event) {
      register(event.getDispatcher());
   }

   private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("subtitles");

      // v1.1.1：screen_text 子命令组——收纳全部 2D 屏幕字幕触发命令（test / testFor / play）
      LiteralArgumentBuilder<CommandSourceStack> screenText = Commands.literal("screen_text");
      screenText.then(
         Commands.literal("test")
            .then(
               Commands.argument("type", StringArgumentType.word())
                  .then(
                     Commands.argument("text", StringArgumentType.greedyString())
                        .executes(
                           c -> test((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "type"), StringArgumentType.getString(c, "text"), 3.0F)
                        )
                  )
            )
      );
      screenText.then(
         Commands.literal("testFor")
            .then(
               Commands.argument("type", StringArgumentType.word())
                  .then(
                     Commands.argument("duration", FloatArgumentType.floatArg(0.1F))
                        .then(
                           Commands.argument("text", StringArgumentType.greedyString())
                              .executes(
                                 c -> test(
                                       (CommandSourceStack)c.getSource(),
                                       StringArgumentType.getString(c, "type"),
                                       StringArgumentType.getString(c, "text"),
                                       FloatArgumentType.getFloat(c, "duration")
                                    )
                              )
                        )
                  )
            )
      );
      screenText.then(
         Commands.literal("play")
            .then(
               ((RequiredArgumentBuilder)Commands.argument("file", StringArgumentType.string())
                     .executes(c -> play((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "file"), null)))
                  .then(
                     Commands.argument("type", StringArgumentType.word())
                        .executes(
                           c -> play((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "file"), StringArgumentType.getString(c, "type"))
                        )
                  )
            )
      );
      // v1.1.1：注册 screen_text 子命令组（2D 字幕触发命令的新家）
      root.then(screenText);

      // v1.1.1：3dfx_subtitle —— 世界内投影的 3D 特效字幕（命令在世界内触发，坐标按世界坐标）
      // 用法：3dfx_subtitle "文本内容" [选项串]
      //   选项串：pos=x,y,z relative=true face=north thickness=0.08 fx=extrude_boss
      //           spin=y,30 start=0 end=5 erase=true remove=true motion=0@0,0,0,...;2@...
      LiteralArgumentBuilder<CommandSourceStack> dfx3 = Commands.literal("3dfx_subtitle");
      RequiredArgumentBuilder<CommandSourceStack, String> textArg = Commands.argument("text", StringArgumentType.string());
      textArg.executes(c -> subtitle3dfx(
         (CommandSourceStack)c.getSource(),
         StringArgumentType.getString(c, "text"),
         ""
      ));
      textArg.then(Commands.argument("options", StringArgumentType.greedyString())
         .executes(c -> subtitle3dfx(
            (CommandSourceStack)c.getSource(),
            StringArgumentType.getString(c, "text"),
            StringArgumentType.getString(c, "options")
         )));
      dfx3.then(textArg);
      root.then(dfx3);

      root.then(((LiteralArgumentBuilder)Commands.literal("pause").executes(c -> {
         for (String type : SubtitleManager.get().getActiveInstances().keySet()) {
            SubtitleAPI.pause(type);
         }

         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.pause.all");
         return 1;
      })).then(Commands.argument("type", StringArgumentType.word()).executes(c -> {
         SubtitleAPI.pause(StringArgumentType.getString(c, "type"));
         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.pause.one", StringArgumentType.getString(c, "type"));
         return 1;
      })));
      root.then(((LiteralArgumentBuilder)Commands.literal("resume").executes(c -> {
         for (String type : SubtitleManager.get().getActiveInstances().keySet()) {
            SubtitleAPI.resume(type);
         }

         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.resume.all");
         return 1;
      })).then(Commands.argument("type", StringArgumentType.word()).executes(c -> {
         SubtitleAPI.resume(StringArgumentType.getString(c, "type"));
         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.resume.one", StringArgumentType.getString(c, "type"));
         return 1;
      })));
      root.then(((LiteralArgumentBuilder)Commands.literal("stop").executes(c -> {
         SubtitleAPI.terminateAll();
         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.stop.all");
         return 1;
      })).then(Commands.argument("type", StringArgumentType.word()).executes(c -> {
         SubtitleAPI.terminate(StringArgumentType.getString(c, "type"));
         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.stop.one", StringArgumentType.getString(c, "type"));
         return 1;
      })));
      root.then(
         Commands.literal("list")
            .executes(
               c -> {
                  Map<String, SubtitleInstance> instances = SubtitleManager.get().getActiveInstances();
                  if (instances.isEmpty()) {
                     success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.list.empty");
                     return 1;
                  } else {
                     success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.list.header", instances.size());

                     for (SubtitleInstance instance : instances.values()) {
                        ((CommandSourceStack)c.getSource())
                           .sendSuccess(
                              () -> Component.translatable(
                                    "cinematic_subtitles.command.list.entry",
                                    new Object[]{
                                       instance.getType(),
                                       String.format("%.2f", instance.getElapsed()),
                                       instance.getTable().getTableId(),
                                       instance.getState().name()
                                    }
                                 ),
                              false
                           );
                     }

                     return 1;
                  }
               }
            )
      );
      root.then(
         Commands.literal("types")
            .executes(
               c -> {
                  success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.types.header", SubtitleTypeRegistry.all().size());

                  for (SubtitleStyleConfig style : SubtitleTypeRegistry.all().values()) {
                     ((CommandSourceStack)c.getSource())
                        .sendSuccess(
                           () -> Component.literal(
                                 " §7- §f"
                                    + style.getType()
                                    + (style.isCredits() ? " §8[credits]" : "")
                                    + " §8font="
                                    + style.getFont().getSource().name().toLowerCase()
                                    + " layout="
                                    + style.getLayout().getMode().name().toLowerCase()
                                    + " entry="
                                    + style.getEntryAnimation().getPreset()
                              ),
                           false
                        );
                  }

                  return 1;
               }
            )
      );
      root.then(Commands.literal("reload").executes(c -> {
         // v0.2.6：一并重建多格式字幕库（分组 / root.json / 玩家偏好 / 资源包覆盖）
         int count = SubtitleAPI.reloadStyles();
         SubtitleCommand.SubtitleRendererAccess.reloadCaches();
         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.reload.done", count);
         return 1;
      }));
      root.then(
         Commands.literal("formats")
            .executes(c -> formats((CommandSourceStack)c.getSource()))
      );
      root.then(
         Commands.literal("prefer")
            .then(
               Commands.argument("id", StringArgumentType.string())
                  .then(
                     Commands.argument("format", StringArgumentType.word())
                        .executes(
                           c -> prefer(
                              (CommandSourceStack)c.getSource(),
                              StringArgumentType.getString(c, "id"),
                              StringArgumentType.getString(c, "format")
                           )
                        )
                  )
            )
      );
      root.then(Commands.literal("credits").executes(c -> {
         SubtitleTable table = SubtitleTable.builder().id("demo_credits").type("credits").build();
         SubtitleAPI.trigger("credits", table);
         success((CommandSourceStack)c.getSource(), "cinematic_subtitles.command.credits.started");
         return 1;
      }));
      // v1.0.0：导出代码注册的样式 / 动画方案为 JSON（支持分开或同时导出）
      LiteralArgumentBuilder<CommandSourceStack> export = Commands.literal("export");
      // 旧用法：export <file> —— 字幕表导出 SRT
      export.then(
         Commands.argument("file", StringArgumentType.string())
            .executes(c -> export((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "file")))
      );
      // export style [id]
      LiteralArgumentBuilder<CommandSourceStack> exportStyle = Commands.literal("style");
      exportStyle.executes(c -> exportStyle((CommandSourceStack)c.getSource(), null));
      exportStyle.then(Commands.argument("id", StringArgumentType.word())
         .executes(c -> exportStyle((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "id"))));
      export.then(exportStyle);
      // export animation [id]
      LiteralArgumentBuilder<CommandSourceStack> exportAnim = Commands.literal("animation");
      exportAnim.executes(c -> exportAnimation((CommandSourceStack)c.getSource(), null));
      exportAnim.then(Commands.argument("id", StringArgumentType.word())
         .executes(c -> exportAnimation((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "id"))));
      export.then(exportAnim);
      // export both <styleId> <animationId>
      LiteralArgumentBuilder<CommandSourceStack> exportBoth = Commands.literal("both");
      exportBoth.then(Commands.argument("styleId", StringArgumentType.word())
         .then(Commands.argument("animationId", StringArgumentType.word())
            .executes(c -> exportBoth(
               (CommandSourceStack)c.getSource(),
               StringArgumentType.getString(c, "styleId"),
               StringArgumentType.getString(c, "animationId")
            ))));
      export.then(exportBoth);
      // v1.0.1：export decoration [id]
      LiteralArgumentBuilder<CommandSourceStack> exportDeco = Commands.literal("decoration");
      exportDeco.executes(c -> exportDecoration((CommandSourceStack)c.getSource(), null));
      exportDeco.then(Commands.argument("id", StringArgumentType.word())
         .executes(c -> exportDecoration((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "id"))));
      export.then(exportDeco);
      // v1.0.2：export fontfx [id]
      LiteralArgumentBuilder<CommandSourceStack> exportFx = Commands.literal("fontfx");
      exportFx.executes(c -> exportFontFx((CommandSourceStack)c.getSource(), null));
      exportFx.then(Commands.argument("id", StringArgumentType.word())
         .executes(c -> exportFontFx((CommandSourceStack)c.getSource(), StringArgumentType.getString(c, "id"))));
      export.then(exportFx);
      root.then(export);

      // v1.0.0：列出全部动画方案
      root.then(Commands.literal("animations").executes(c -> animations((CommandSourceStack)c.getSource())));
      // v1.0.1：列出全部装饰特效
      root.then(Commands.literal("decorations").executes(c -> decorations((CommandSourceStack)c.getSource())));
      // v1.0.2：列出全部字体特效 / 幕布状态
      root.then(Commands.literal("fontfx").executes(c -> fontFxList((CommandSourceStack)c.getSource())));
      root.then(Commands.literal("screens").executes(c -> screens((CommandSourceStack)c.getSource())));
      dispatcher.register(root);
   }

   private static int test(CommandSourceStack source, String type, String text, float duration) {
      // \n 解码统一在渲染层做一次，这里保留原文即可（避免重复解码破坏 \\n 转义）
      SubtitleAPI.trigger(type, SubtitleTable.createSimple(text, (double)duration, type));
      SubtitleStyleConfig style = SubtitleTypeRegistry.get(type);
      if (style == null) {
         source.sendSuccess(() -> Component.translatable("cinematic_subtitles.command.style.fallback", new Object[]{type}), false);
      }

      success(source, "cinematic_subtitles.command.test.success", type, String.format("%.1f", duration));
      return 1;
   }

   /**
    * v1.1.1：世界内投影 3D 特效字幕。命令在世界内触发，坐标默认按世界坐标解释；
    * relative=true 时以命令触发点为基准叠加。选项串由 Command3dfxOptions 纯 Java 解析。
    */
   private static int subtitle3dfx(CommandSourceStack source, String text, String optionsRaw) {
      sfmod.cinematic_subtitles.world3d.Command3dfxOptions o =
         sfmod.cinematic_subtitles.world3d.Command3dfxOptions.parse(optionsRaw);

      // 命令触发点的世界坐标（相对坐标基准）
      net.minecraft.world.phys.Vec3 sp = source.getPosition();
      double[] base = new double[]{sp.x, sp.y, sp.z};

      // 未显式给 pos：默认落在命令触发点前方（相对模式）或触发点本身
      if (o.pos == null) {
         o.pos = new double[]{0.0, 0.0, 0.0};
         o.relative = true;
      }
      String id = "3dfx_" + System.nanoTime();
      sfmod.cinematic_subtitles.world3d.WorldSurface surface = o.toSurface(id, text, base);

      sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry.add(surface);
      source.sendSuccess(() -> Component.literal(
         "§b[CinematicSubtitles]§f 3dfx_subtitle 已添加 §e" + id
            + "§f | 厚度=" + String.format("%.3f", o.thickness)
            + " 擦除=" + o.erase
            + (o.fxId == null ? "" : " 特效=" + o.fxId)
            + (o.motion != null ? " 轨迹帧=" + o.motion.frames().size() : "")), false);
      return 1;
   }

   private static int play(CommandSourceStack source, String file, String type) {
      try {
         SubtitleTable table = SubtitleSourceLoader.load(file, type);
         String triggerType = type != null && !type.isBlank() ? type : table.getDefaultType();
         SubtitleAPI.trigger(triggerType, table);
         success(source, "cinematic_subtitles.command.play.success", file, triggerType, table.getLineCount(), table.getTracks().size());
         return 1;
      } catch (Exception var5) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.play.failed", new Object[]{var5.getMessage()}));
         return 0;
      }
   }

   private static int export(CommandSourceStack source, String file) {
      try {
         SubtitleTable table = SubtitleSourceLoader.load(file, null);
         Path path = table.exportSrt(table.getTableId() + ".srt");
         success(source, "cinematic_subtitles.command.export.done", path.toString());
         return 1;
      } catch (Exception var4) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.export.failed", new Object[]{var4.getMessage()}));
         return 0;
      }
   }

   /** v1.0.0：导出全部已注册样式（或指定 id）到 styles/ 目录。 */
   private static int exportStyle(CommandSourceStack source, String id) {
      try {
         int count = 0;
         if (id != null && !id.isBlank()) {
            SubtitleAPI.exportStyle(id);
            count = 1;
         } else {
            for (String type : SubtitleAPI.registeredTypes()) {
               SubtitleAPI.exportStyle(type);
               count++;
            }
         }
         success(source, "cinematic_subtitles.command.export.style.done", count, StyleConfigLoader.stylesDir().toString());
         return 1;
      } catch (Exception e) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.export.failed", new Object[]{e.getMessage()}));
         return 0;
      }
   }

   /** v1.0.0：导出全部动画方案（或指定 id）到 animations/ 目录。 */
   private static int exportAnimation(CommandSourceStack source, String id) {
      try {
         int count = 0;
         if (id != null && !id.isBlank()) {
            SubtitleAPI.exportAnimationPreset(id);
            count = 1;
         } else {
            for (String preset : SubtitleAPI.animationPresets()) {
               SubtitleAPI.exportAnimationPreset(preset);
               count++;
            }
         }
         success(source, "cinematic_subtitles.command.export.animation.done", count, StyleConfigLoader.animationDir().toString());
         return 1;
      } catch (Exception e) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.export.failed", new Object[]{e.getMessage()}));
         return 0;
      }
   }

   /** v1.0.0：同时导出一个样式与一个动画方案。 */
   private static int exportBoth(CommandSourceStack source, String styleId, String animationId) {
      try {
         Path[] paths = SubtitleAPI.exportStyleAndAnimation(styleId, animationId);
         success(source, "cinematic_subtitles.command.export.both.done", paths[0].toString(), paths[1].toString());
         return 1;
      } catch (Exception e) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.export.failed", new Object[]{e.getMessage()}));
         return 0;
      }
   }

   /** v1.0.0：列出全部动画方案。 */
   private static int animations(CommandSourceStack source) {
      List<String> ids = SubtitleAPI.animationPresets();
      success(source, "cinematic_subtitles.command.animations.header", ids.size());
      for (String id : ids) {
         AnimationPreset preset = AnimationPresetRegistry.get(id);
         String line = " §7- §f" + id
            + (preset == null ? "" : " §8entry=" + preset.getEntry().getPreset()
               + " exit=" + preset.getExit().getPreset()
               + " idle=" + preset.getIdle().getPreset().name().toLowerCase(Locale.ROOT)
               + (preset.getExtendsPreset().isEmpty() ? "" : " §8extends=" + preset.getExtendsPreset()));
         source.sendSuccess(() -> Component.literal(line), false);
      }
      return 1;
   }

   /** v1.0.1：导出全部装饰特效（或指定 id）到 decorations/ 目录。 */
   private static int exportDecoration(CommandSourceStack source, String id) {
      try {
         int count = 0;
         if (id != null && !id.isBlank()) {
            SubtitleAPI.exportDecoration(id);
            count = 1;
         } else {
            for (String deco : SubtitleAPI.decorations()) {
               SubtitleAPI.exportDecoration(deco);
               count++;
            }
         }
         success(source, "cinematic_subtitles.command.export.decoration.done", count, StyleConfigLoader.decorationsDir().toString());
         return 1;
      } catch (Exception e) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.export.failed", new Object[]{e.getMessage()}));
         return 0;
      }
   }

   /** v1.0.1：列出全部装饰特效。 */
   private static int decorations(CommandSourceStack source) {
      List<String> ids = SubtitleAPI.decorations();
      success(source, "cinematic_subtitles.command.decorations.header", ids.size());
      for (String id : ids) {
         sfmod.cinematic_subtitles.config.DecorationEffect d = SubtitleAPI.decoration(id);
         String line = " §7- §f" + id
            + (d == null ? "" : " §8resource=" + d.getPath()
               + " move=" + d.getAmplitudeX() + "," + d.getAmplitudeY()
               + " rot=" + d.getAmplitudeDeg()
               + " scale=" + d.getAmplitudeScale()
               + (d.getExtends().isEmpty() ? "" : " §8extends=" + d.getExtends()));
         source.sendSuccess(() -> Component.literal(line), false);
      }
      return 1;
   }

   /** v1.0.2：列出全部字体特效（shooting_star 等）。 */
   private static int fontFxList(CommandSourceStack source) {
      List<String> ids = SubtitleAPI.fontEffects();
      source.sendSuccess(() -> Component.literal(
         "§b[CinematicSubtitles]§f Font effects: §e" + ids.size()), false);
      for (String id : ids) {
         sfmod.cinematic_subtitles.fontfx.FontEffect fx = SubtitleAPI.fontEffect(id);
         String detail = "";
         if (fx instanceof sfmod.cinematic_subtitles.fontfx.ShootingStarFx star) {
            detail = " §8angle=" + star.angleDeg()
               + " dist=" + star.distancePx()
               + " dur=" + star.duration()
               + " trail=" + star.trailPx() + "px/" + star.trailSegments()
               + " glow=" + star.glow();
         } else if (fx instanceof sfmod.cinematic_subtitles.fontfx.GlitchShiftFx glitch) {
            detail = " §8mode=" + (glitch.shaderMode() ? "shader" : "cpu")
               + " period=" + glitch.period()
               + " burst=" + glitch.burst()
               + " chroma=" + glitch.chroma()
               + " tear=" + glitch.tearPx() + "px/" + glitch.tearCount();
         } else if (fx instanceof sfmod.cinematic_subtitles.fontfx.PerCharFx pc) {
            detail = " §8mode=" + pc.mode().name().toLowerCase()
               + " stagger=" + pc.stagger()
               + " dur=" + pc.duration();
         } else if (fx instanceof sfmod.cinematic_subtitles.fontfx.ExtrudeFx ex) {
            detail = " §8depth=" + ex.depth()
               + " step=" + ex.stepX() + "," + ex.stepY()
               + " pulse=" + ex.glowPulse();
         } else if (fx instanceof sfmod.cinematic_subtitles.fontfx.BloomFx bloom) {
            detail = " §8mode=" + (bloom.shaderMode() ? "shader" : "cpu")
               + " strength=" + bloom.strength()
               + " radius=" + bloom.radius();
         } else if (fx != null) {
            detail = " §8shader=" + (fx.shaderProgram().isEmpty() ? "none" : fx.shaderProgram());
         }
         String line = " §7- §f" + id + " §8(" + (fx == null ? "?" : fx.getClass().getSimpleName()) + ")" + detail;
         source.sendSuccess(() -> Component.literal(line), false);
      }
      return 1;
   }

   /** v1.0.2：列出幕布状态（已知幕布 + 当帧活跃 + 类型绑定）。 */
   private static int screens(CommandSourceStack source) {
      java.util.List<String> declared = SubtitleAPI.declaredScreens();
      java.util.List<sfmod.cinematic_subtitles.screen.CinemaScreen> active = SubtitleAPI.activeScreens();
      source.sendSuccess(() -> Component.literal(
         "§b[CinematicSubtitles]§f Screens declared=§e" + declared.size()
            + "§f active=§e" + active.size()
            + (active.isEmpty() ? " §7(全屏默认：绑定幕布的字幕当前不渲染)" : "")), false);
      for (sfmod.cinematic_subtitles.screen.CinemaScreen screen : active) {
         String line = " §a● §f" + screen + (screen.getLabel().isEmpty() ? "" : " §8" + screen.getLabel());
         source.sendSuccess(() -> Component.literal(line), false);
      }
      for (String id : declared) {
         source.sendSuccess(() -> Component.literal(" §7- §f" + id), false);
      }
      for (java.util.Map.Entry<String, sfmod.cinematic_subtitles.config.SubtitleStyleConfig> e
         : sfmod.cinematic_subtitles.config.SubtitleTypeRegistry.all().entrySet()) {
         if (!e.getValue().getScreenBind().isEmpty()) {
            source.sendSuccess(() -> Component.literal(
               " §bbind§f " + e.getKey() + " §7-> §f" + String.join(", ", e.getValue().getScreenBind())), false);
         }
      }
      return 1;
   }

   /** v1.0.2：导出字体特效到 fontfx/。 */
   private static int exportFontFx(CommandSourceStack source, String id) {
      try {
         java.nio.file.Path path = SubtitleAPI.exportFontEffect(id);
         source.sendSuccess(() -> Component.literal(
            "§b[CinematicSubtitles]§f Font effect exported: §e" + path), false);
         return 1;
      } catch (Exception e) {
         source.sendFailure(Component.literal(
            "§c[CinematicSubtitles]§f Export failed: " + e.getMessage()));
         return 0;
      }
   }

   /** v0.2.6：列出全部已注册字幕、共存的格式与当前首选格式。 */
   private static int formats(CommandSourceStack source) {
      List<SubtitleLibrary.Entry> entries = SubtitleLibrary.snapshot();
      if (entries.isEmpty()) {
         success(source, "cinematic_subtitles.command.formats.empty");
         return 1;
      }
      success(source, "cinematic_subtitles.command.formats.header",
         entries.size(), SubtitleLibrary.preferredFormat(null).key());
      for (SubtitleLibrary.Entry entry : entries) {
         StringBuilder variants = new StringBuilder();
         for (SubtitleFormat format : entry.formats) {
            variants.append(format == entry.preferred ? "§a[" + format.key() + "]§r " : format.key() + " ");
         }
         String sourceName = entry.source == null ? "default" : entry.source.name().toLowerCase(Locale.ROOT);
         String line = " §7- §f" + entry.id + " §8| §7" + variants + "§8| §f"
            + entry.preferred.key() + " §8(" + sourceName + ")";
         source.sendSuccess(() -> Component.literal(line), false);
      }
      return 1;
   }

   /** v0.2.6：玩家修改某条字幕的首选格式（写入 config 目录，可手改文件）。 */
   private static int prefer(CommandSourceStack source, String id, String formatName) {
      SubtitleFormat format = SubtitleFormat.from(formatName);
      if (format == null) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.prefer.invalid", formatName));
         return 0;
      }
      try {
         SubtitleLibraryScanner.writePlayerPreference(StyleConfigLoader.configRoot(), id, format);
         success(source, "cinematic_subtitles.command.prefer.done", id, format.key());
         return 1;
      } catch (Exception e) {
         source.sendFailure(Component.translatable("cinematic_subtitles.command.prefer.failed", e.getMessage()));
         return 0;
      }
   }

   private static void success(CommandSourceStack source, String key, Object... args) {
      source.sendSuccess(() -> Component.translatable(key, args), false);
   }

   private static final class SubtitleRendererAccess {
      static void reloadCaches() {
         TextureRef.clearCache();
         AnimationRegistry.clearCache();
      }
   }
}
