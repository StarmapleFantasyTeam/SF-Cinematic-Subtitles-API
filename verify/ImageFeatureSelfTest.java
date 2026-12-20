import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import sfmod.cinematic_subtitles.animation.IdleAnimation;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.CreditsGroup;
import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.render.CreditsLayout;
import sfmod.cinematic_subtitles.render.GifFrames;
import sfmod.cinematic_subtitles.render.ImageSizing;

/** 自检：图片尺寸/比例/fit、GIF 解码、credits 流布局、JSON 配置解析。 */
public class ImageFeatureSelfTest {
   private static int passed = 0;
   private static int failed = 0;

   private static void check(String name, Object actual, Object expected) {
      boolean ok = actual == null ? expected == null : actual.equals(expected);
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " -> 实际=" + actual + " 期望=" + expected);
      }
   }

   private static void check(String name, boolean condition) {
      check(name, condition, true);
   }

   private static void near(String name, double actual, double expected) {
      check(name + " (≈" + expected + ")", Math.abs(actual - expected) < 1e-6, true);
   }

   private static String read(Path p) throws Exception {
      return Files.readString(p, StandardCharsets.UTF_8);
   }

   public static void main(String[] args) throws Exception {
      Path gif = Path.of(args[0]);
      Path styles = Path.of(args[1]);
      Path png = Path.of(args[2]);
      int sw = 1920;
      int sh = 1080;

      System.out.println("=== 1. ImageSizing：px 与屏幕比例换算 ===");
      near("320 绝对像素", ImageSizing.pixels("320", sw, sh, true), 320.0);
      near("320px", ImageSizing.pixels("320px", sw, sh, true), 320.0);
      near("30% 按默认轴(宽)", ImageSizing.pixels("30%", sw, sh, true), 576.0);
      near("30% 按默认轴(高)", ImageSizing.pixels("30%", sw, sh, false), 324.0);
      near("0.3 小数比例", ImageSizing.pixels("0.3", sw, sh, true), 576.0);
      near("25%h 显式取屏高", ImageSizing.pixels("25%h", sw, sh, true), 270.0);
      near("25%w 显式取屏宽", ImageSizing.pixels("25%w", sw, sh, false), 480.0);
      near("0.3w 小数+轴", ImageSizing.pixels("0.3w", sw, sh, false), 576.0);
      near("0.5v", ImageSizing.pixels("0.5v", sw, sh, true), 960.0);
      near("auto 交给另一侧推算", ImageSizing.pixels("auto", sw, sh, true), 0.0);
      near("null", ImageSizing.pixels(null, sw, sh, true), 0.0);
      near("非法表达式", ImageSizing.pixels("abc", sw, sh, true), 0.0);

      System.out.println("=== 2. ImageSizing：拉伸 / 裁剪 / 完整显示 ===");
      InlineImage contain = new InlineImage();
      contain.setWidth("25%");
      contain.setFit("contain");
      ImageSizing.Placement p1 = ImageSizing.resolve(contain, sw, sh, 160, 90);
      near("宽度 25% = 480", p1.boxW, 480.0);
      near("高度按原图比例推算", p1.boxH, 270.0);
      near("contain 绘制宽", p1.drawW, 480.0);
      near("contain 绘制高", p1.drawH, 270.0);
      near("contain UV 全图", p1.uWidth, 160.0);
      near("contain UV 全图高", p1.vHeight, 90.0);

      InlineImage stretch = new InlineImage();
      stretch.setWidth("320px");
      stretch.setHeight("320px");
      stretch.setFit("stretch");
      ImageSizing.Placement p2 = ImageSizing.resolve(stretch, sw, sh, 160, 90);
      near("stretch 拉伸宽", p2.drawW, 320.0);
      near("stretch 拉伸高", p2.drawH, 320.0);
      near("stretch UV 不裁剪", p2.uOffset, 0.0);

      InlineImage cover = new InlineImage();
      cover.setWidth("320px");
      cover.setHeight("320px");
      cover.setFit("cover");
      ImageSizing.Placement p3 = ImageSizing.resolve(cover, sw, sh, 160, 90);
      near("cover 绘制宽填满框", p3.drawW, 320.0);
      near("cover 绘制高填满框", p3.drawH, 320.0);
      near("cover 居中裁剪 U 起点", p3.uOffset, 35.0);
      near("cover 居中裁剪区域宽", p3.uWidth, 90.0);
      near("cover V 无需裁剪", p3.vOffset, 0.0);

      InlineImage contain2 = new InlineImage();
      contain2.setWidth("320px");
      contain2.setHeight("320px");
      contain2.setFit("contain");
      ImageSizing.Placement p4 = ImageSizing.resolve(contain2, sw, sh, 160, 90);
      near("contain 等比缩小宽", p4.drawW, 320.0);
      near("contain 等比缩小高", p4.drawH, 180.0);
      near("contain 垂直居中偏移", p4.offsetY, 70.0);

      InlineImage nativeFit = new InlineImage();
      nativeFit.setFit("native");
      ImageSizing.Placement p5 = ImageSizing.resolve(nativeFit, sw, sh, 160, 90);
      near("native 用原图宽", p5.drawW, 160.0);
      near("native 用原图高", p5.drawH, 90.0);
      near("两侧 auto 时框=原图", ImageSizing.resolve(new InlineImage(), sw, sh, 160, 90).boxH, 90.0);

      System.out.println("=== 3. GifFrames：真实多帧 GIF 解码 ===");
      byte[] gifBytes = Files.readAllBytes(gif);
      byte[] pngBytes = Files.readAllBytes(png);
      check("GIF 魔数识别", GifFrames.isGif(gifBytes), true);
      check("PNG 不是 GIF", GifFrames.isGif(pngBytes), false);
      GifFrames.Result decoded = GifFrames.decode(gifBytes);
      check("帧数", decoded.frameCount(), 3);
      check("画布宽", decoded.width, 24);
      check("画布高", decoded.height, 16);
      check("是否动图", decoded.isAnimated(), true);
      check("帧0 延迟", decoded.delaysMs[0], 100);
      check("帧1 延迟", decoded.delaysMs[1], 200);
      check("帧2 延迟", decoded.delaysMs[2], 300);
      check("循环总时长", decoded.totalMs, 600L);
      check("帧0 为红底", decoded.frames.get(0).getRGB(10, 8) & 0xFFFFFF, 0xFF0000);
      check("帧1 为绿底", decoded.frames.get(1).getRGB(10, 8) & 0xFFFFFF, 0x00FF00);
      check("帧2 为蓝底", decoded.frames.get(2).getRGB(10, 8) & 0xFFFFFF, 0x0000FF);
      GifFrames.Result still = GifFrames.decode(pngBytes);
      check("静态图单帧", still.frameCount(), 1);
      check("静态图非动图", still.isAnimated(), false);

      System.out.println("=== 4. GifFrames：帧时间轴 / fps 覆盖 ===");
      int[] delays = decoded.delaysMs;
      check("t=0 第0帧", GifFrames.frameIndexAt(delays, 0.0, 0), 0);
      check("t=0.15s 第1帧", GifFrames.frameIndexAt(delays, 0.15, 0), 1);
      check("t=0.35s 第2帧", GifFrames.frameIndexAt(delays, 0.35, 0), 2);
      check("t=0.65s 循环回第0帧", GifFrames.frameIndexAt(delays, 0.65, 0), 0);
      check("fps=10 覆盖自带延迟", GifFrames.frameIndexAt(delays, 1.0, 10), 1);
      check("单帧恒为0", GifFrames.frameIndexAt(new int[]{100}, 99.0, 0), 0);
      check("totalMillis", GifFrames.totalMillis(delays), 600L);

      System.out.println("=== 5. CreditsLayout：图片占位顶开后续正文 ===");
      CreditsConfig cfg = new CreditsConfig();
      cfg.setLineSpacing(10);
      cfg.setGroupSpacing(20);
      CreditsGroup group = new CreditsGroup();
      group.setTitle("标题");
      group.addMember("正文A", null);
      InlineImage inline = new InlineImage();
      inline.setPath("textures/demo_badge.png");
      inline.setWidth("25%");
      inline.setFit("contain");
      group.addMember("带图正文B", inline);
      group.addMember("正文C", null);
      cfg.setGroups(List.of(group));

      List<CreditsLayout.Item> items = CreditsLayout.build(
         cfg, sw, sh, style -> 10.0, path -> new int[]{160, 90}
      );
      check("元素数（含图片）", items.size(), 5);
      check("第4项是图片", items.get(3).isImage(), true);
      check("图片 srcW", items.get(3).srcW, 160);
      check("图片占位高度", items.get(3).height, 270.0F);
      check("图片 y", items.get(3).y, 60.0F);
      check("图片前的正文B y", items.get(2).y, 40.0F);
      check("下一条正文C 被顶到图片外", items.get(4).y, 340.0F);
      check("正文C 文本", items.get(4).text, "正文C");
      near("contentHeight", CreditsLayout.contentHeight(items), 350.0);

      // 图片放在正文之前
      inline.setPosition("before");
      List<CreditsLayout.Item> before = CreditsLayout.build(
         cfg, sw, sh, style -> 10.0, path -> new int[]{160, 90}
      );
      check("BEFORE：图片排在文本前", before.get(2).isImage(), true);
      check("BEFORE：带图正文在图片之后", before.get(3).text, "带图正文B");

      // 图片不可用时跳过，不留空洞
      List<CreditsLayout.Item> noImage = CreditsLayout.build(
         cfg, sw, sh, style -> 10.0, path -> null
      );
      check("图片加载失败时跳过占位", noImage.size(), 4);
      check("图片失败后正文C 紧跟", noImage.get(3).text, "正文C");
      check("图片失败后正文C 的 y", noImage.get(3).y, 60.0F);

      // \n 手动换行仍然生效
      group.getMembers().set(0, "第一行\n第二行");
      List<CreditsLayout.Item> lines = CreditsLayout.build(
         cfg, sw, sh, style -> 10.0, path -> new int[]{160, 90}
      );
      check("换行拆成两行", lines.get(1).text + "|" + lines.get(2).text, "第一行|第二行");

      // v0.2.4：credits 正文里直接写 {img:...} 也会变成独立图片块并顶开后续文字
      CreditsConfig inlineCfg = new CreditsConfig();
      inlineCfg.setLineSpacing(10);
      CreditsGroup inlineGroup = new CreditsGroup();
      inlineGroup.addMember("前文{img:resource:textures/demo_badge.gif|w=80|h=45|fit=cover}后文", null);
      inlineCfg.setGroups(List.of(inlineGroup));
      List<CreditsLayout.Item> inlineItems = CreditsLayout.build(
         inlineCfg, sw, sh, style -> 10.0, path -> new int[]{160, 90}
      );
      check("credits {img} 元素数 = 文字/图片/文字", inlineItems.size(), 3);
      check("credits {img} 第1段文字", inlineItems.get(0).text, "前文");
      check("credits {img} 第2项是图片", inlineItems.get(1).isImage(), true);
      check("credits {img} 图片来源", inlineItems.get(1).image.getSource(), InlineImage.Source.RESOURCE);
      check("credits {img} 第3段文字", inlineItems.get(2).text, "后文");
      check("credits {img} 后文被顶到图片之外",
         inlineItems.get(2).y >= inlineItems.get(1).y + inlineItems.get(1).height, true);

      System.out.println("=== 6. JSON 配置解析：credits 图片段 / idle_animation ===");
      JsonObject creditsJson = JsonParser.parseString(read(styles.resolve("credits.json"))).getAsJsonObject();
      CreditsConfig parsed = StyleConfigLoader.parseCredits(creditsJson);
      check("分组数", parsed.getGroups().size(), 5);
      CreditsGroup visual = parsed.getGroups().get(1);
      check("视觉设计标题", visual.getTitle(), "视觉设计");
      check("正文段数", visual.getMembers().size(), 2);
      check("第1段文本", visual.getMembers().get(0), "概念设定图");
      check("第1段图片路径", visual.getImages().get(0).getPath(), "textures/demo_badge.png");
      check("第1段宽度比例", visual.getImages().get(0).getWidth(), "25%");
      check("第1段 fit", visual.getImages().get(0).getFit(), "contain");
      check("第1段 spacing_below", visual.getImages().get(0).getSpacingBelow(), 24);
      check("第2段是 GIF", visual.getImages().get(1).getPath().endsWith(".gif"), true);
      check("第2段高度按屏高比例", visual.getImages().get(1).getHeight(), "12%h");
      check("第2段 fit=cover", visual.getImages().get(1).getFit(), "cover");
      check("无图段为 null", parsed.getGroups().get(0).getImages().get(0) == null, true);

      JsonObject bodyNode = creditsJson.getAsJsonObject("body_style");
      SubtitleStyleConfig body = StyleConfigLoader.parseStyle(bodyNode, "credits_body");
      check("body_style 常驻动画默认 none", body.getIdleAnimation().getPreset(), IdleAnimationConfig.Preset.NONE);

      JsonObject shakeJson = JsonParser.parseString(read(styles.resolve("idle_shake.json"))).getAsJsonObject();
      SubtitleStyleConfig shakeStyle = StyleConfigLoader.parseStyle(shakeJson, "idle_shake");
      check("shake preset", shakeStyle.getIdleAnimation().getPreset(), IdleAnimationConfig.Preset.SHAKE);
      near("shake amplitude_x", shakeStyle.getIdleAnimation().getAmplitudeX(), 3.0);
      near("shake speed", shakeStyle.getIdleAnimation().getSpeed(), 6.0);
      check("shake 求值非中性", IdleAnimation.evaluate(shakeStyle.getIdleAnimation(), 0.2).offsetX != 0.0F, true);

      JsonObject blinkJson = JsonParser.parseString(read(styles.resolve("idle_blink.json"))).getAsJsonObject();
      SubtitleStyleConfig blinkStyle = StyleConfigLoader.parseStyle(blinkJson, "idle_blink");
      check("blink preset", blinkStyle.getIdleAnimation().getPreset(), IdleAnimationConfig.Preset.BLINK);
      check("blink period", blinkStyle.getIdleAnimation().getPeriod(), 1000);
      near("blink min_alpha", blinkStyle.getIdleAnimation().getMinAlpha(), 0.3);

      JsonObject shineJson = JsonParser.parseString(read(styles.resolve("idle_shimmer.json"))).getAsJsonObject();
      SubtitleStyleConfig shineStyle = StyleConfigLoader.parseStyle(shineJson, "idle_shimmer");
      check("shimmer preset", shineStyle.getIdleAnimation().getPreset(), IdleAnimationConfig.Preset.SHIMMER);
      check("shimmer band_width", shineStyle.getIdleAnimation().getBandWidth(), 3);
      check("shimmer gap", shineStyle.getIdleAnimation().getGap(), 8);
      near("shimmer speed_tick", shineStyle.getIdleAnimation().getSpeedTick(), 0.25);
      check("shimmer color", shineStyle.getIdleAnimation().getColor(), "#FFFFFF");

      JsonObject numeric = JsonParser.parseString("{\"width\":0.3,\"height\":320,\"path\":\"a.png\"}").getAsJsonObject();
      InlineImage numericImage = StyleConfigLoader.parseInlineImage(numeric);
      check("JSON 小数宽度转比例", numericImage.getWidth(), "0.3");
      check("JSON 整数高度转 px", numericImage.getHeight(), "320");
      check("JSON 缺省 alpha", numericImage.getAlpha(), 1.0F);

      System.out.println();
      System.out.println("结果：" + passed + " 通过 / " + failed + " 失败");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
