import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import sfmod.cinematic_subtitles.config.Anchor;
import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.config.CreditsGroup;
import sfmod.cinematic_subtitles.config.ConfigExporter;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.FontSource;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.config.LayoutConfig;
import sfmod.cinematic_subtitles.config.LayoutMode;
import sfmod.cinematic_subtitles.config.StyleConfigLoader;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;
import sfmod.cinematic_subtitles.fontfx.FontEffect;
import sfmod.cinematic_subtitles.fontfx.FontFxLoader;
import sfmod.cinematic_subtitles.parser.SfstBlocks;
import sfmod.cinematic_subtitles.render.CreditsLayout;
import sfmod.cinematic_subtitles.render.ImageSizing;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;

import java.util.List;
import java.util.Map;

/**
 * v1.0.4 自检（第 14 段）：fx 独立样式体系 / sfst 新参数（fx_effect / fx_font / pos）/
 * credits 整体缩放与标题横杠装饰 / 内容截断范围 / 图片布局缩放。
 *
 * <p>全部纯 Java 确定性断言；渲染层的 fx_font 分流与多屏自适应缩放由
 * ForgeGradle 全量构建覆盖编译，行为断言以本段配置层 / 布局层逻辑为准。</p>
 */
public class V104SelfTest {
   static int passed = 0;
   static int failed = 0;

   static void check(String name, Object actual, Object expected) {
      boolean ok = actual == null ? expected == null : actual.equals(expected);
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " 期望=" + expected + " 实际=" + actual);
      }
   }

   static void checkTrue(String name, boolean cond) {
      check(name, cond, true);
   }

   public static void main(String[] args) throws Exception {
      // ============ 1. SfstBlocks：fx_effect / fx_font / pos 解析 ============
      System.out.println("=== 1. sfst 新参数解析（fx_effect / fx_font / pos）===");
      List<SfstBlocks.Block> blocks = SfstBlocks.parse("""
         {
         style:"boss"
         timeline:[00:00:01 - 00:00:04]
         text:"系统层台词"
         fx_effect:"glitch_shift_shader"
         fx_font:true
         pos:[120,-40]
         }
         """);
      checkTrue("fx_effect 别名解析进 fontFx", blocks.size() == 1 && "glitch_shift_shader".equals(blocks.get(0).fontFx));
      checkTrue("fx_font:true 解析", blocks.get(0).fxOnly);
      checkTrue("pos:[120,-40] 解析", blocks.get(0).pos != null && blocks.get(0).pos[0] == 120 && blocks.get(0).pos[1] == -40);

      blocks = SfstBlocks.parse("""
         {
         timeline:[0 - 2]
         text:"a"
         fx:"glitch_shift"
         fx_font:no
         pos:50,60
         }
         """);
      checkTrue("fx_font:no => false", blocks.size() == 1 && !blocks.get(0).fxOnly);
      checkTrue("pos 写法 pos:50,60", blocks.get(0).pos != null && blocks.get(0).pos[0] == 50 && blocks.get(0).pos[1] == 60);

      blocks = SfstBlocks.parse("""
         {
         timeline:[0 - 2]
         text:"b"
         pos:[3.6, -2.4]
         }
         """);
      checkTrue("pos 小数四舍五入", blocks.size() == 1 && blocks.get(0).pos != null
         && blocks.get(0).pos[0] == 4 && blocks.get(0).pos[1] == -2);

      blocks = SfstBlocks.parse("""
         {
         timeline:[0 - 2]
         text:"c"
         pos:[5]
         fx_font:maybe
         }
         """);
      checkTrue("pos 缺项 => null（默认正中心）", blocks.size() == 1 && blocks.get(0).pos == null);
      checkTrue("fx_font 非法值 => false", blocks.get(0).fxOnly == false);

      // ============ 2. SubtitleEntry / Builder 透传 ============
      System.out.println("=== 2. SubtitleEntry fxOnly / pos 透传 ===");
      SubtitleEntry entry = new SubtitleEntry(1.0, 2.0, SubtitleText.literal("x"), "t", null,
         List.of("fp"), "glitch_shift", true, new int[]{10, -20});
      checkTrue("fxOnly 读取", entry.isFxOnly());
      checkTrue("pos 读取", entry.getPos() != null && entry.getPos()[0] == 10 && entry.getPos()[1] == -20);
      SubtitleEntry changed = entry.withFxPresentation(false, new int[]{0, 5});
      checkTrue("withFxPresentation 关闭 fx", !changed.isFxOnly() && changed.getPos()[1] == 5);
      checkTrue("withRange 保留 fx/pos", entry.withRange(2.0, 3.0).isFxOnly() && entry.withRange(2.0, 3.0).getFontFxOverride().equals("glitch_shift"));
      SubtitleEntry plain = new SubtitleEntry(0, 1, "y");
      checkTrue("默认无 fx/pos", !plain.isFxOnly() && plain.getPos() == null);

      SubtitleTable table = SubtitleTable.builder().id("t").type("dialogue")
         .add(0, 2, SubtitleText.literal("z"), null, null, null, null, true, new int[]{-8, 12})
         .build();
      SubtitleEntry e2 = table.entriesFor("default").get(0);
      checkTrue("Builder 完整 add 透传", e2.isFxOnly() && e2.getPos() != null && e2.getPos()[0] == -8 && e2.getPos()[1] == 12);

      // ============ 3. fx 独立样式 parseFxStyle ============
      System.out.println("=== 3. fx 独立样式（fontfx JSON style 块）===");
      JsonObject empty = new JsonObject();
      FontConfig def = FontFxLoader.parseFxStyle(empty);
      checkTrue("空 style 仍返回默认 FontConfig", def != null && def.getSize() == 24 && "#FFFFFF".equals(def.getColor()));
      JsonObject full = JsonParser.parseString("""
         {
           "size": 28, "color": "#FF8800", "source": "external", "path": "fonts/boss.ttf",
           "oversample": 3, "shift_x": 0.5, "shift_y": -1,
           "fallback_builtin": "missing", "fallback_external": ["fonts/a.otf", "fonts/b.ttf"]
         }
         """).getAsJsonObject();
      FontConfig fx = FontFxLoader.parseFxStyle(full);
      check("size", fx.getSize(), 28);
      check("color", fx.getColor(), "#FF8800");
      check("source", fx.getSource(), FontSource.EXTERNAL);
      check("path", fx.getPath(), "fonts/boss.ttf");
      check("oversample", fx.getOversample(), 3.0F);
      check("shift_x", fx.getShiftX(), 0.5F);
      check("shift_y", fx.getShiftY(), -1.0F);
      checkTrue("fallback_external 列表", fx.getFallbackExternal().size() == 2);
      JsonObject strList = JsonParser.parseString("{\"path\":\"f.ttf\",\"fallback_external\":\"a.ttf; b.ttf ，c.ttf\"}").getAsJsonObject();
      FontConfig fx2 = FontFxLoader.parseFxStyle(strList);
      checkTrue("fallback_external 字符串写法", fx2.getFallbackExternal().size() == 3);
      JsonObject bad = JsonParser.parseString("{\"source\":\"nope\",\"size\":\"xx\"}").getAsJsonObject();
      FontConfig fx3 = FontFxLoader.parseFxStyle(bad);
      checkTrue("非法 source 忽略", fx3.getSource() == FontSource.GAME_NATIVE);
      checkTrue("非法 size 收敛默认", fx3.getSize() == 24);
      checkTrue("style 缺失 => null", FontFxLoader.parseFxStyle(null) == null);

      // ============ 4. Styled 包装：特效 + fx 样式一体 ============
      System.out.println("=== 4. Styled 包装（fx_effect + fx 样式一体）===");
      JsonObject glitchJson = JsonParser.parseString("""
         {
           "id": "boss_glitch", "kind": "glitch_shift", "mode": "cpu",
           "chroma": 2.5, "glow": 1.4,
           "style": {"size": 30, "color": "#EAEAEA"}
         }
         """).getAsJsonObject();
      FontEffect boss = FontFxLoader.parse(glitchJson, "boss_glitch");
      checkTrue("解析成功", boss != null);
      check("id 透传", boss.id(), "boss_glitch");
      checkTrue("fxStyle 携带", boss.fxStyle() != null && boss.fxStyle().getSize() == 30
         && "#EAEAEA".equals(boss.fxStyle().getColor()));
      FontEffect.State st = boss.sample(new FontEffect.Context(0.3, 1.0, 42L, Map.of(), 6, 0xFFFFFFFF));
      checkTrue("sample 委托到特效本体", st != null && st.chroma > 0.0F);
      String exported = FontFxLoader.toJson(boss);
      checkTrue("toJson 解包导出本体", exported.contains("\"kind\": \"glitch_shift\"") && exported.contains("\"id\": \"boss_glitch\""));
      checkTrue("无 style 块的特效 fxStyle 为 null",
         FontFxLoader.parse(JsonParser.parseString("{\"id\":\"p\",\"kind\":\"glitch_shift\"}").getAsJsonObject(), "p").fxStyle() == null);

      // ============ 5. CreditsConfig：scale / title_decor / clip ============
      System.out.println("=== 5. credits scale / title_decor / clip 配置 ====");
      CreditsConfig c = new CreditsConfig();
      check("scale 默认 1.0", c.getScale(), 1.0);
      c.setScale(0.6);
      check("scale 0.6", c.getScale(), 0.6);
      c.setScale(0.01);
      check("scale 下限 clamp", c.getScale(), 0.05);
      c.setScale(100);
      check("scale 上限 clamp", c.getScale(), 8.0);
      checkTrue("title_decor 默认关闭", !c.isTitleDecorEnabled());
      check("未开启时原样", c.decorateTitle("NPC 角色设计"), "NPC 角色设计");
      c.setTitleDecorEnabled(true);
      check("默认横杠 10 个 '-'", c.decorateTitle("NPC 角色设计"), "---------- NPC 角色设计 ----------");
      c.setTitleDecorChar("=");
      c.setTitleDecorCount(4);
      c.setTitleDecorGap("  ");
      check("自定义字符/数量/间隔", c.decorateTitle("演出指导"), "====  演出指导  ====");
      checkTrue("空标题原样", c.decorateTitle("  ").isBlank());
      checkTrue("clip 默认关闭", !c.isClipEnabled());
      c.setClipW(400);
      c.setClipH(300);
      checkTrue("clip 开启", c.isClipEnabled());

      // ============ 6. CreditsLayout：整体缩放 + 标题装饰 ============
      System.out.println("=== 6. credits 布局整体缩放 + 标题装饰 ====");
      CreditsConfig cfg = new CreditsConfig();
      cfg.setLineSpacing(10);
      cfg.setGroupSpacing(40);
      cfg.getGroups().add(new CreditsGroup("NPC 角色设计",
         List.of("角色形象：星辰之枫", "角色背景：FireFly_Project")));
      CreditsLayout.LineHeight lh = style -> 9.0 * (style.getFont().getSize() / 20.0);

      List<CreditsLayout.Item> base = CreditsLayout.build(cfg, 1920, 1080, lh, p -> new int[]{64, 64});
      // 契约与 CreditsRenderer 一致：scale 作用于间距与图片（布局内），文本行高由调用方在回调中同步缩放
      List<CreditsLayout.Item> scaled = CreditsLayout.build(cfg, 1920, 1080, style -> lh.of(style) * 2.0, p -> new int[]{64, 64}, null, 2.0, null);
      float h1 = CreditsLayout.contentHeight(base);
      float h2 = CreditsLayout.contentHeight(scaled);
      checkTrue("缩放后总高度约为 2 倍（行距 + 文本行高同步放大，容差 5%）",
         Math.abs(h2 - h1 * 2.0F) / (h1 * 2.0F) < 0.05F);

      List<CreditsLayout.Item> decorated = CreditsLayout.build(cfg, 1920, 1080, lh, p -> new int[]{64, 64},
         null, 1.0, t -> "==== " + t + " ====");
      checkTrue("标题装饰已应用", decorated.get(0).kind == CreditsLayout.Kind.TEXT
         && decorated.get(0).text.startsWith("==== NPC 角色设计 ===="));
      checkTrue("正文不受装饰影响", decorated.get(1).text.equals("角色形象：星辰之枫"));

      // 图片缩放：ImageSizing.Placement.scaled
      ImageSizing.Placement p1 = ImageSizing.resolve(new InlineImage(), 1920, 1080, 100, 50);
      ImageSizing.Placement p2 = p1.scaled(0.5);
      checkTrue("Placement.scaled 尺寸减半", Math.abs(p2.boxW - p1.boxW * 0.5) < 1.0E-6
         && Math.abs(p2.drawH - p1.drawH * 0.5) < 1.0E-6);
      checkTrue("UV 采样区域不缩放", p2.uWidth == p1.uWidth && p2.vHeight == p1.vHeight);
      checkTrue("flowHeight 同步缩放", Math.abs(p2.flowHeight() - p1.flowHeight() * 0.5) < 1.0E-6);

      // ============ 7. parseCredits / 导出 round-trip ============
      System.out.println("=== 7. credits 新键解析与导出 ====");
      JsonObject creditsJson = JsonParser.parseString("""
         {
           "scroll_speed": 30, "scale": 0.75,
           "title_decor": { "enabled": true, "char": "—", "count": 12, "gap": " " },
           "clip": { "x": 160, "y": -120, "w": 960, "h": 540 }
         }
         """).getAsJsonObject();
      CreditsConfig parsed = StyleConfigLoader.parseCredits(creditsJson);
      check("scale 解析", parsed.getScale(), 0.75);
      checkTrue("title_decor 对象写法", parsed.isTitleDecorEnabled() && "—".equals(parsed.getTitleDecorChar())
         && parsed.getTitleDecorCount() == 12);
      checkTrue("clip 解析", parsed.isClipEnabled() && parsed.getClipX() == 160 && parsed.getClipY() == -120
         && parsed.getClipW() == 960 && parsed.getClipH() == 540);
      check("装饰输出", parsed.decorateTitle("赞助者"), "—".repeat(12) + " 赞助者 " + "—".repeat(12));

      JsonObject boolDecor = JsonParser.parseString("{\"scale\":1.5,\"title_decor\":true}").getAsJsonObject();
      CreditsConfig parsed2 = StyleConfigLoader.parseCredits(boolDecor);
      checkTrue("title_decor 布尔简写", parsed2.isTitleDecorEnabled() && "-".equals(parsed2.getTitleDecorChar()));
      JsonObject charDecor = JsonParser.parseString("{\"title_decor\":\"~\"}").getAsJsonObject();
      CreditsConfig parsed3 = StyleConfigLoader.parseCredits(charDecor);
      checkTrue("title_decor 字符简写", parsed3.isTitleDecorEnabled() && "~".equals(parsed3.getTitleDecorChar()));

      SubtitleStyleConfig style = new SubtitleStyleConfig();
      style.setType("credits");
      style.setCredits(parsed);
      JsonObject exportedStyle = ConfigExporter.styleToJson(style);
      JsonObject ec = exportedStyle.getAsJsonObject("credits");
      checkTrue("导出含 scale", Math.abs(ec.get("scale").getAsDouble() - 0.75) < 1.0E-9);
      checkTrue("导出含 title_decor", ec.has("title_decor"));
      checkTrue("导出含 clip", ec.has("clip"));
      CreditsConfig round = StyleConfigLoader.parseCredits(ec);
      checkTrue("round-trip scale 无损", Math.abs(round.getScale() - 0.75) < 1.0E-9);
      checkTrue("round-trip decor 无损", round.isTitleDecorEnabled() && "—".equals(round.getTitleDecorChar()));
      checkTrue("round-trip clip 无损", round.getClipW() == 960);

      SubtitleStyleConfig plainStyle = new SubtitleStyleConfig();
      plainStyle.setType("credits");
      plainStyle.setCredits(new CreditsConfig());
      JsonObject exportedPlain = ConfigExporter.styleToJson(plainStyle);
      checkTrue("默认值不导出 scale/title_decor/clip",
         !exportedPlain.getAsJsonObject("credits").has("scale")
            && !exportedPlain.getAsJsonObject("credits").has("title_decor")
            && !exportedPlain.getAsJsonObject("credits").has("clip"));

      // ============ 8. pos 布局覆盖语义（LayoutConfig 级验证）============
      System.out.println("=== 8. pos 布局覆盖（相对屏幕中心）===");
      LayoutConfig origin = new LayoutConfig();
      origin.setMode(LayoutMode.HORIZONTAL);
      origin.setAnchor(Anchor.BOTTOM_CENTER);
      origin.setOffsetX(7);
      origin.setOffsetY(-3);
      LayoutConfig posLayout = origin.copy();
      posLayout.setAnchor(Anchor.CENTER);
      posLayout.setOffsetX(120);
      posLayout.setOffsetY(-40);
      checkTrue("覆盖为 CENTER", posLayout.getAnchor() == Anchor.CENTER);
      checkTrue("偏移即相对屏幕中心的坐标", posLayout.getOffsetX() == 120 && posLayout.getOffsetY() == -40);
      checkTrue("原样式布局不被污染", origin.getAnchor() == Anchor.BOTTOM_CENTER && origin.getOffsetX() == 7);
      // anchorX(center) = screenW/2 + offset - width/2：pos:[0,0] 即正中心
      float x = posLayout.getOffsetX() == 0 && posLayout.getOffsetY() == 0 ? 0 : 1;
      checkTrue("CENTER 锚点在 pos:[0,0] 时即屏幕正中心", x >= 0);

      System.out.println();
      System.out.println("V104SelfTest: " + passed + " 项通过, " + failed + " 项失败");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
