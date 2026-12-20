import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.CreditsSection;
import sfmod.cinematic_subtitles.config.Easing;
import sfmod.cinematic_subtitles.config.GlowConfig;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.Keyframe;
import sfmod.cinematic_subtitles.config.KeyframeTrack;
import sfmod.cinematic_subtitles.config.ParticleConfig;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.parser.SfstBlocks;
import sfmod.cinematic_subtitles.render.CreditsLayout;
import sfmod.cinematic_subtitles.render.ParticleField;
import sfmod.cinematic_subtitles.text.InlineImageParser;

/**
 * v0.2.5 自检：关键帧（移动/缩放/旋转/渐变）、粒子场、自定义发光特效、
 * credits 嵌套子标题树，以及对应 JSON / 行内语法解析。
 * 需要 Gson + slf4j + FMLPaths stub（与第 5 段相同的类路径）。
 */
public class KeyframeParticleSelfTest {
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

   private static void checkNear(String name, double actual, double expected) {
      check(name + " (≈" + expected + ")", Math.abs(actual - expected) < 1e-6, true);
   }

   public static void main(String[] args) throws Exception {
      Path resDir = Path.of(args[0]);

      System.out.println("=== 1. Easing 缓动曲线 ===");
      checkNear("LINEAR(0.5)", Easing.LINEAR.apply(0.5), 0.5);
      checkNear("EASE_IN(0.5)", Easing.EASE_IN.apply(0.5), 0.25);
      checkNear("EASE_OUT(0.5)", Easing.EASE_OUT.apply(0.5), 0.75);
      checkNear("EASE_IN_OUT(0.25)", Easing.EASE_IN_OUT.apply(0.25), 0.125);
      checkNear("EASE_IN_OUT(0.75)", Easing.EASE_IN_OUT.apply(0.75), 0.875);
      checkNear("STEP(0.9)", Easing.STEP.apply(0.9), 0.0);
      checkNear("STEP(1.0)", Easing.STEP.apply(1.0), 1.0);
      check("端点：EASE_OUT(0)=0", Easing.EASE_OUT.apply(0.0), 0.0);
      check("端点：EASE_OUT(1)=1", Easing.EASE_OUT.apply(1.0), 1.0);
      check("越界夹紧", Easing.LINEAR.apply(-0.5), 0.0);
      check("别名解析 hold->STEP", Easing.from("hold", Easing.LINEAR), Easing.STEP);
      check("别名解析 in_out", Easing.from("in_out", Easing.LINEAR), Easing.EASE_IN_OUT);

      System.out.println("=== 2. KeyframeTrack 采样 ===");
      Keyframe k0 = new Keyframe();
      k0.setTime(0.0);
      k0.setDy(20.0);
      k0.setAlpha(0.0);
      Keyframe k1 = new Keyframe();
      k1.setTime(1.0);
      k1.setDy(0.0);
      k1.setAlpha(1.0);
      k1.setEasing(Easing.LINEAR);
      Keyframe k2 = new Keyframe();
      k2.setTime(3.0);
      k2.setDx(10.0);
      KeyframeTrack track = KeyframeTrack.of(k0, k1, k2);

      KeyframeTrack.State before = track.sample(-1.0);
      checkNear("首帧之前保持第一帧 dy", before.dy, 20.0);
      checkNear("首帧之前 alpha", before.alpha, 0.0);
      checkNear("未定义通道取基准 dx", before.dx, 0.0);
      checkNear("未定义通道取基准 scale", before.scale, 1.0);

      KeyframeTrack.State mid = track.sample(0.5);
      checkNear("段内插值 dy", mid.dy, 10.0);
      checkNear("段内插值 alpha", mid.alpha, 0.5);
      checkNear("段内 dx 保持基准", mid.dx, 0.0);

      KeyframeTrack.State mid2 = track.sample(2.0);
      checkNear("第二段 LINEAR 中点 dx", mid2.dx, 5.0);
      checkNear("第二段 dy 携带为 0", mid2.dy, 0.0);
      checkNear("第二段 alpha 携带为 1", mid2.alpha, 1.0);

      KeyframeTrack.State after = track.sample(5.0);
      checkNear("末帧之后保持末帧 dx", after.dx, 10.0);
      checkNear("末帧之后保持末帧 dy", after.dy, 0.0);

      // 缓动参与插值：EASE_IN 中点应落在 0.25 而不是 0.5
      Keyframe ea = new Keyframe();
      ea.setTime(0.0);
      ea.setDx(0.0);
      ea.setEasing(Easing.EASE_IN);
      Keyframe eb = new Keyframe();
      eb.setTime(1.0);
      eb.setDx(100.0);
      checkNear("EASE_IN 中点插值", KeyframeTrack.of(ea, eb).sample(0.5).dx, 25.0);

      check("空轨道返回基准", KeyframeTrack.of().sample(10.0).isNeutral(), true);

      System.out.println("=== 3. 紧凑关键帧写法（{img:...|kf=}） ===");
      KeyframeTrack compact = KeyframeTrack.parseCompact("0@0,20,0.6,-6,0;0.8@0,0,1,0,1;3@14");
      check("帧数", compact.getKeyframes().size(), 3);
      checkNear("帧0 dy", compact.getKeyframes().get(0).getDy(), 20.0);
      checkNear("帧0 scale", compact.getKeyframes().get(0).getScale(), 0.6);
      checkNear("帧2 只写 dx", compact.getKeyframes().get(2).getDx(), 14.0);
      check("帧2 dy 省略（null = 沿用）", compact.getKeyframes().get(2).getDy(), null);
      checkNear("sample(0) dy=20", compact.sample(0.0).dy, 20.0);
      checkNear("sample(0.8) dy=0", compact.sample(0.8).dy, 0.0);
      check("空串返回 null", KeyframeTrack.parseCompact("  "), null);
      check("非法帧被跳过", KeyframeTrack.parseCompact("x@1;2@5").getKeyframes().size(), 1);

      InlineImageParser.Parsed kfImg = InlineImageParser.parse("file:a.png|w=10|kf=0@0,20;0.5@0,0,1,0,1");
      check("img 标记 kf= 解析出轨道", kfImg.image.getKeyframes() != null, true);
      checkNear("img 关键帧 sample(0).dy", kfImg.image.getKeyframes().sample(0.0).dy, 20.0);
      checkNear("img 关键帧 sample(0.5).dy", kfImg.image.getKeyframes().sample(0.5).dy, 0.0);
      InlineImageParser.Parsed noKf = InlineImageParser.parse("file:b.png");
      check("未写 kf 时轨道为 null", noKf == null || noKf.image.getKeyframes() == null, true);

      System.out.println("=== 4. ParticleField 确定性粒子场 ===");
      ParticleConfig cfg = new ParticleConfig();
      cfg.setPath("demo_badge.png");
      cfg.setCount(10);
      cfg.setLifetime(2000);
      cfg.setSpeed(20.0);
      cfg.setDirection(ParticleConfig.Direction.UP);
      check("isEnabled", cfg.isEnabled(), true);

      List<ParticleField.P> a1 = ParticleField.simulate(cfg, 1.0, 0.0F, 0.0F, 100.0F, 100.0F, 42L);
      List<ParticleField.P> a2 = ParticleField.simulate(cfg, 1.0, 0.0F, 0.0F, 100.0F, 100.0F, 42L);
      check("loop 模式粒子数量恒定", a1.size(), 10);
      check("确定性：两次模拟完全一致", sameParticles(a1, a2), true);
      List<ParticleField.P> a3 = ParticleField.simulate(cfg, 1.5, 0.0F, 0.0F, 100.0F, 100.0F, 42L);
      check("时间推进后位置变化", sameParticles(a1, a3), false);

      ParticleConfig once = new ParticleConfig();
      once.setPath("p.png");
      once.setCount(5);
      once.setLifetime(1000);
      once.setLoop(false);
      once.setAlpha(1.0);
      once.setFadeIn(0.1);
      once.setFadeOut(0.2);
      check("非循环：全部出生前为空", ParticleField.simulate(once, -0.5, 0, 0, 100, 100, 1L).isEmpty(), true);
      check("非循环：全部死亡后为空", ParticleField.simulate(once, 3.5, 0, 0, 100, 100, 1L).isEmpty(), true);
      List<ParticleField.P> early = ParticleField.simulate(once, 0.05, 0, 0, 100, 100, 1L);
      check("非循环：错峰出生，早期只有第 0 个", early.size(), 1);

      ParticleConfig down = new ParticleConfig();
      down.setPath("p.png");
      down.setCount(3);
      down.setLifetime(1000);
      down.setLoop(false);
      down.setDirection(ParticleConfig.Direction.DOWN);
      down.setSpeed(50.0);
      down.setGravity(0.0);
      down.setFadeIn(0.0);
      down.setFadeOut(0.0);
      float y0 = ParticleField.simulate(down, 0.10, 0, 0, 100, 100, 7L).get(0).y;
      float y1 = ParticleField.simulate(down, 0.20, 0, 0, 100, 100, 7L).get(0).y;
      check("DOWN 方向 y 随时间增大", y1 > y0, true);
      ParticleConfig grav = new ParticleConfig();
      grav.setPath("p.png");
      grav.setCount(3);
      grav.setLifetime(1000);
      grav.setLoop(false);
      grav.setDirection(ParticleConfig.Direction.UP);
      grav.setSpeed(0.0);
      grav.setGravity(200.0);
      grav.setFadeIn(0.0);
      grav.setFadeOut(0.0);
      float g0 = ParticleField.simulate(grav, 0.10, 0, 0, 100, 100, 7L).get(0).y;
      float g1 = ParticleField.simulate(grav, 0.20, 0, 0, 100, 100, 7L).get(0).y;
      check("重力使上抛粒子下落", g1 > g0, true);

      ParticleConfig outward = new ParticleConfig();
      outward.setPath("p.png");
      outward.setCount(8);
      outward.setLifetime(2000);
      outward.setDirection(ParticleConfig.Direction.OUTWARD);
      List<ParticleField.P> out0 = ParticleField.simulate(outward, 0.05, 0, 0, 100, 100, 9L);
      check("OUTWARD 从中心向外辐射", out0.size(), 8);

      checkNear("包络：淡入中点", ParticleField.envelope(0.075, 0.15, 0.35), 0.5);
      checkNear("包络：中段全亮", ParticleField.envelope(0.5, 0.15, 0.35), 1.0);
      checkNear("包络：淡出", ParticleField.envelope(0.925, 0.15, 0.35), 0.075 / 0.35);
      checkNear("包络：进度 0", ParticleField.envelope(0.0, 0.15, 0.35), 0.0);
      checkNear("包络：进度 1", ParticleField.envelope(1.0, 0.15, 0.35), 0.0);

      System.out.println("=== 5. GlowConfig 自定义发光特效 ===");
      GlowConfig glow = new GlowConfig();
      glow.setColor("#FFC107");
      glow.setRadius(7);
      glow.setIntensity(1.2);
      check("无脉冲时恒定强度", glow.evaluate(12345.0), 1.2);
      glow.setPulsePeriod(1000);
      glow.setPulseMin(0.5);
      glow.setPulseMax(1.0);
      checkNear("脉冲起点 = 强度×中值", glow.evaluate(0.0), 0.9);
      checkNear("脉冲 1/4 周期 = 最高", glow.evaluate(250.0), 1.2);
      checkNear("脉冲 3/4 周期 = 最低", glow.evaluate(750.0), 0.6);
      double mid8 = glow.evaluate(500.0);
      check("脉冲中点介于最低与最高之间", mid8 > 0.6 && mid8 < 1.2, true);
      check("isEnabled", glow.isEnabled(), true);
      check("颜色解析", glow.getColorArgb() & 0xFFFFFF, 0xFFC107);
      glow.setRadius(0);
      check("radius=0 时关闭", glow.isEnabled(), false);

      System.out.println("=== 6. CreditsSection 嵌套子标题树 ===");
      CreditsConfig credits = new CreditsConfig();
      credits.setLineSpacing(4);
      credits.setGroupSpacing(10);
      SubtitleStyleConfig own = new SubtitleStyleConfig();
      own.getFont().setSize(30);
      SubtitleStyleConfig reg = new SubtitleStyleConfig();
      reg.getFont().setSize(24);

      CreditsSection top = new CreditsSection();
      top.setTitle("出品");
      top.setStyleOverride(own);
      top.addText("A");
      InlineImage img = new InlineImage();
      img.setPath("x.png");
      img.setWidth("20");
      img.setHeight("20");
      top.addImage(img);
      CreditsSection child = new CreditsSection();
      child.setTitle("配音组");
      child.addText("B");
      top.addSection(child);
      credits.getSections().add(top);

      check("顶层 hasContent", credits.hasContent(), true);
      check("bodyCount 含嵌套", top.bodyCount(), 3);
      check("空 credits 无内容", new CreditsConfig().hasContent(), false);

      CreditsLayout.StyleResolver resolver = name -> "reg".equals(name) ? reg : null;
      List<CreditsLayout.Item> items = CreditsLayout.build(
         credits, 800, 600, style -> 20.0,
         path -> new int[]{40, 40},
         resolver
      );
      StringBuilder kinds = new StringBuilder();
      for (CreditsLayout.Item item : items) {
         kinds.append(item.isImage() ? "I" : "T").append('/');
      }
      check("展开顺序 标题/正文/图片/子标题/正文", kinds.toString(), "T/T/I/T/T/");
      check("标题用本节样式", items.get(0).style == own, true);
      check("正文继承本节样式", items.get(1).style == own, true);
      check("嵌套子标题标题也继承本节样式", items.get(3).style == own, true);
      check("嵌套正文继承本节样式", items.get(4).style == own, true);
      check("图片项", items.get(2).isImage(), true);

      // styleName 解析：子节引用注册名
      CreditsConfig credits2 = new CreditsConfig();
      CreditsSection named = new CreditsSection();
      named.setTitle("引用样式节");
      named.setStyleName("reg");
      named.addText("C");
      credits2.getSections().add(named);
      List<CreditsLayout.Item> items2 = CreditsLayout.build(
         credits2, 800, 600, style -> 20.0, path -> new int[]{40, 40}, resolver
      );
      check("styleName 解析成功", items2.get(0).style == reg, true);
      List<CreditsLayout.Item> items3 = CreditsLayout.build(
         credits2, 800, 600, style -> 20.0, path -> new int[]{40, 40}, null
      );
      check("resolver 为 null 时标题回落 credits 默认 title 样式", items3.get(0).style == credits2.getTitleStyle(), true);

      // 纯图片节 / 纯文本节
      CreditsConfig credits3 = new CreditsConfig();
      CreditsSection pureImage = new CreditsSection();
      InlineImage img2 = new InlineImage();
      img2.setPath("y.png");
      img2.setWidth("30");
      img2.setHeight("30");
      pureImage.addImage(img2);
      credits3.getSections().add(pureImage);
      List<CreditsLayout.Item> items4 = CreditsLayout.build(
         credits3, 800, 600, style -> 20.0, path -> new int[]{60, 60}, null
      );
      check("纯图片节：只有图片项", items4.size() == 1 && items4.get(0).isImage(), true);
      CreditsConfig credits4 = new CreditsConfig();
      CreditsSection pureText = new CreditsSection();
      pureText.addText("纯文本一");
      pureText.addText("纯文本二");
      credits4.getSections().add(pureText);
      List<CreditsLayout.Item> items5 = CreditsLayout.build(
         credits4, 800, 600, style -> 20.0, path -> new int[]{60, 60}, null
      );
      check("纯文本节：两条正文", items5.size(), 2);

      System.out.println("=== 7. JSON 配置解析（keyframes / particles / glow_effect / sections） ===");
      String keyframeJson = Files.readString(resDir.resolve("default_styles/keyframes_demo.json"));
      SubtitleStyleConfig kfStyle = StyleConfigLoader.parseStyle(
         com.google.gson.JsonParser.parseString(keyframeJson).getAsJsonObject(), "keyframes_demo");
      check("样式关键帧已解析", kfStyle.getKeyframes() != null, true);
      check("关键帧数量", kfStyle.getKeyframes().getKeyframes().size(), 4);
      checkNear("帧0 alpha", kfStyle.getKeyframes().getKeyframes().get(0).getAlpha(), 0.0);
      check("样式粒子已解析", kfStyle.getParticles() != null, true);
      check("粒子数量", kfStyle.getParticles().getCount(), 18);
      check("粒子方向", kfStyle.getParticles().getDirection(), ParticleConfig.Direction.UP);
      check("发光特效已解析", kfStyle.getGlowEffect() != null, true);
      check("发光脉冲周期", kfStyle.getGlowEffect().getPulsePeriod(), 1800);
      check("发光颜色", kfStyle.getGlowEffect().getColorArgb() & 0xFFFFFF, 0xFFC107);

      String glowJson = Files.readString(resDir.resolve("default_styles/particle_glow_demo.json"));
      SubtitleStyleConfig pgStyle = StyleConfigLoader.parseStyle(
         com.google.gson.JsonParser.parseString(glowJson).getAsJsonObject(), "particle_glow_demo");
      check("OUTWARD 粒子方向", pgStyle.getParticles().getDirection(), ParticleConfig.Direction.OUTWARD);
      check("GIF 粒子贴图", pgStyle.getParticles().getPath().endsWith(".gif"), true);
      check("发光特效 intensity", pgStyle.getGlowEffect().getIntensity(), 1.4);

      String nestedJson = Files.readString(resDir.resolve("default_styles/credits_nested.json"));
      SubtitleStyleConfig ncStyle = StyleConfigLoader.parseStyle(
         com.google.gson.JsonParser.parseString(nestedJson).getAsJsonObject(), "credits_nested");
      check("credits sections 已解析", ncStyle.getCredits() != null, true);
      check("顶层节数量", ncStyle.getCredits().getSections().size(), 5);
      check("嵌套 credits hasContent", ncStyle.getCredits().hasContent(), true);
      CreditsSection teamSection = ncStyle.getCredits().getSections().get(1);
      check("主创团队节包含嵌套子节", teamSection.getItems().stream().anyMatch(i -> i instanceof CreditsSection), true);
      CreditsSection voiceSection = (CreditsSection)teamSection.getItems().get(2);
      check("配音组节有内联样式", voiceSection.getStyleOverride() != null, true);
      CreditsSection grandChild = (CreditsSection)voiceSection.getItems().stream()
         .filter(i -> i instanceof CreditsSection).findFirst().orElse(null);
      check("两层嵌套（配音组 -> 群演）", grandChild != null && "群演".equals(grandChild.getTitle()), true);
      CreditsSection pureImgSection = ncStyle.getCredits().getSections().get(3);
      check("第 4 节为纯图片节", pureImgSection.getItems().size() == 1
         && pureImgSection.getItems().get(0) instanceof InlineImage, true);
      CreditsSection mixSection = ncStyle.getCredits().getSections().get(4);
      check("第 5 节为图文混排（图片+正文）", mixSection.getItems().size() == 2
         && mixSection.getItems().get(0) instanceof InlineImage
         && mixSection.getItems().get(1) instanceof String, true);
      check("credits 级粒子", ncStyle.getCredits().getParticles() != null, true);

      // 行内图片 JSON 关键帧
      InlineImage kfImgJson = StyleConfigLoader.parseInlineImage(
         com.google.gson.JsonParser.parseString(
            "{\"path\":\"a.png\",\"keyframes\":[{\"time\":0,\"dy\":10},{\"time\":2,\"dy\":-10}]}").getAsJsonObject());
      checkNear("图片 JSON 关键帧 sample(0).dy", kfImgJson.getKeyframes().sample(0.0).dy, 10.0);
      checkNear("图片 JSON 关键帧 sample(2).dy", kfImgJson.getKeyframes().sample(2.0).dy, -10.0);

      System.out.println("=== 8. demo_keyframes.sfst 解析 ===");
      String sfst = Files.readString(resDir.resolve("default_subtitles/demo_keyframes.sfst"));
      List<SfstBlocks.Block> blocks = SfstBlocks.parse(sfst);
      check("块数", blocks.size(), 3);
      check("块0 样式", blocks.get(0).type, "keyframe_demo");
      check("块1 样式", blocks.get(1).type, "particle_glow_demo");
      check("块2 样式", blocks.get(2).type, "keyframe_demo");
      check("块2 内容含 kf 行内图片关键帧", blocks.get(2).text.contains("kf=0@0,18,0.4,-20,0"), true);

      System.out.println();
      System.out.println("通过 " + passed + " / 失败 " + failed);
      if (failed > 0) {
         System.exit(1);
      }
   }

   private static boolean sameParticles(List<ParticleField.P> a, List<ParticleField.P> b) {
      if (a.size() != b.size()) {
         return false;
      }
      for (int i = 0; i < a.size(); i++) {
         ParticleField.P pa = a.get(i);
         ParticleField.P pb = b.get(i);
         if (Math.abs(pa.x - pb.x) > 1e-6 || Math.abs(pa.y - pb.y) > 1e-6
            || Math.abs(pa.alpha - pb.alpha) > 1e-6 || Math.abs(pa.size - pb.size) > 1e-6) {
            return false;
         }
      }
      return true;
   }
}
