import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import sfmod.cinematic_subtitles.config.InlineImage;
import sfmod.cinematic_subtitles.render.InlineImageLayout;
import sfmod.cinematic_subtitles.render.LineGrouping;
import sfmod.cinematic_subtitles.text.ImageAnchor;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.InlineImageParser;
import sfmod.cinematic_subtitles.text.RichText;

/** v0.2.4 自检：{img:...} 解析、锚点变换、行内流布局、.sfst 多样式分组。 */
public final class InlineImageSelfTest {
   private static int passed;
   private static int failed;

   private static void check(String name, Object actual, Object expected) {
      boolean ok = Objects.equals(String.valueOf(actual), String.valueOf(expected));
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("[FAIL] " + name + " -> 实际=" + actual + " 期望=" + expected);
      }
   }

   private static void num(String name, double actual, double expected) {
      boolean ok = Math.abs(actual - expected) < 1e-6;
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("[FAIL] " + name + " -> 实际=" + actual + " 期望=" + expected);
      }
   }

   private static void yes(String name, boolean cond) {
      check(name, cond, true);
   }

   private static final InlineImageLayout.Metrics METRICS = new InlineImageLayout.Metrics() {
      @Override
      public double textAdvance(RichText part) {
         return part.charCount() * 10.0;
      }

      @Override
      public double textCross(RichText part) {
         return 12.0;
      }

      @Override
      public int[] imageSource(InlineImage image) {
         return new int[]{40, 20};
      }
   };

   public static void main(String[] args) {
      System.out.println("=== v0.2.4 {img:...} / 锚点 / 流布局 / 分组自检 ===");

      // ---------- 1) 语法解析 ----------
      InlineImageParser.Parsed file = InlineImageParser.parse("file:C:/cg/logo.png|w=20%|h=auto|fit=cover|fps=12|alpha=0.8|gap=6");
      check("file 来源", file.image.getSource(), InlineImage.Source.FILE);
      check("file 路径（含盘符冒号）", file.image.getPath(), "C:/cg/logo.png");
      check("file 宽度", file.image.getWidth(), "20%");
      check("file 高度", file.image.getHeight(), "auto");
      check("file fit", file.image.fit(), InlineImage.Fit.COVER);
      num("file fps", file.image.getFps(), 12.0);
      num("file alpha", file.image.getAlpha(), 0.8);
      num("file gap", file.gap, 6.0);

      InlineImageParser.Parsed res = InlineImageParser.parse("resource:cinematic_subtitles:textures/demo_badge.gif|w=96|h=54");
      check("resource 来源", res.image.getSource(), InlineImage.Source.RESOURCE);
      check("resource namespace:path 完整保留", res.image.getPath(), "cinematic_subtitles:textures/demo_badge.gif");
      check("resource 宽度 px", res.image.getWidth(), "96");
      check("resource 高度 px", res.image.getHeight(), "54");

      InlineImageParser.Parsed resShort = InlineImageParser.parse("res:textures/a.png");
      check("res: 简写来源", resShort.image.getSource(), InlineImage.Source.RESOURCE);
      check("res: 简写路径", resShort.image.getPath(), "textures/a.png");

      InlineImageParser.Parsed auto = InlineImageParser.parse("demo_badge.png|w=0.25");
      check("无前缀 = AUTO", auto.image.getSource(), InlineImage.Source.AUTO);
      check("小数比例宽", auto.image.getWidth(), "0.25");

      InlineImageParser.Parsed alt = InlineImageParser.parse("path=foo.png|src=resource|h=25%h|align=left|x=5|y=-3");
      check("path/src 参数形式", alt.image.getPath(), "foo.png");
      check("src 参数来源", alt.image.getSource(), InlineImage.Source.RESOURCE);
      check("高度屏高比例", alt.image.getHeight(), "25%h");
      num("x 偏移", alt.image.getOffsetX(), 5.0);
      num("y 偏移", alt.image.getOffsetY(), -3.0);

      check("空 body 无效", InlineImageParser.parse(""), null);
      check("只有参数无路径无效", InlineImageParser.parse("|w=100"), null);
      yes("isImageToken 大写兼容", InlineImageParser.isImageToken("IMG:file:a.png"));
      yes("普通色值 token 不是图片", !InlineImageParser.isImageToken("#FF0000"));

      // ---------- 2) 零宽解析与锚点索引 ----------
      RichText basic = InlineColorParser.parse("AB{img:x|w=40}CD", 0xFFFFFFFF);
      check("img 零宽：纯文本", basic.plain(), "ABCD");
      check("img 零宽：字符数", basic.charCount(), 4);
      check("锚点数量", basic.images().size(), 1);
      num("锚点索引（C 之前）", basic.images().get(0).charIndex, 2.0);
      check("stripMarkers 去掉 img", InlineColorParser.stripMarkers("A{img:x}B{-end}C"), "ABC");
      check("转义花括号不被当成标记", InlineColorParser.parse("{{img:x}}", 0xFFFFFFFF).plain(), "{img:x}");

      RichText multi = InlineColorParser.parse("{img:a}A{img:b}B{img:c}", 0xFFFFFFFF);
      check("多图纯文本", multi.plain(), "AB");
      check("多图锚点数", multi.images().size(), 3);
      num("句首锚点", multi.images().get(0).charIndex, 0.0);
      num("中间锚点", multi.images().get(1).charIndex, 1.0);
      num("句末锚点", multi.images().get(2).charIndex, 2.0);
      yes("纯图片行不为空", !InlineColorParser.parse("{img:only}", 0xFFFFFFFF).isEmpty());

      RichText withFmt = InlineColorParser.parse("A{mc:c}{img:x}B{-end}§lC", 0xFFFFFFFF);
      check("与格式码混用纯文本", withFmt.plain(), "ABC");
      check("与格式码混用锚点数", withFmt.images().size(), 1);
      num("格式码不占索引", withFmt.images().get(0).charIndex, 1.0);

      // ---------- 3) 锚点随变换重映射 ----------
      RichText nl = InlineColorParser.parse("AB{img:a}C\nD{img:b}E", 0xFFFFFFFF);
      List<RichText> rows = nl.splitLines();
      check("换行拆出行数", rows.size(), 2);
      check("第 1 行文本", rows.get(0).plain(), "ABC");
      check("第 2 行文本", rows.get(1).plain(), "DE");
      check("第 1 行锚点数", rows.get(0).images().size(), 1);
      num("第 1 行锚点重映射", rows.get(0).images().get(0).charIndex, 2.0);
      check("第 2 行锚点数", rows.get(1).images().size(), 1);
      num("第 2 行锚点重映射", rows.get(1).images().get(0).charIndex, 1.0);

      RichText nlEdge = InlineColorParser.parse("A{img:a}\nB", 0xFFFFFFFF);
      List<RichText> edgeRows = nlEdge.splitLines();
      check("紧贴换行的图片归上一行", edgeRows.get(0).images().size(), 1);
      num("归上一行且落在行尾", edgeRows.get(0).images().get(0).charIndex, 1.0);
      check("下一行无锚点", edgeRows.get(1).images().size(), 0);

      RichText nlStart = InlineColorParser.parse("A\n{img:a}B", 0xFFFFFFFF);
      List<RichText> startRows = nlStart.splitLines();
      check("换行后的图片归下一行", startRows.get(1).images().size(), 1);
      num("归下一行且落在行首", startRows.get(1).images().get(0).charIndex, 0.0);

      check("打字机 limit(2) 文本", basic.limit(2).plain(), "AB");
      check("打字机 limit(2) 保留边界图片", basic.limit(2).images().size(), 1);
      check("打字机 limit(1) 裁掉图片", basic.limit(1).images().size(), 0);
      check("打字机 limit(MAX) 原样", basic.limit(Integer.MAX_VALUE).images().size(), 1);

      RichText pureImg = InlineColorParser.parse("{img:a}", 0xFFFFFFFF);
      check("纯图片行 limit(0) 文本为空", pureImg.limit(0).plain(), "");
      check("纯图片行 limit(0) 仍保留图片", pureImg.limit(0).images().size(), 1);

      RichText sliced = basic.slice(1, 3);
      check("slice 文本", sliced.plain(), "BC");
      check("slice 保留区间内锚点", sliced.images().size(), 1);
      num("slice 锚点重映射", sliced.images().get(0).charIndex, 1.0);
      RichText slicedAll = basic.slice(0, 4);
      check("slice 全段保留锚点", slicedAll.images().size(), 1);
      num("slice 重映射", slicedAll.images().get(0).charIndex, 2.0);

      RichText tinted = basic.withCharTint(i -> 0xFF00FF00);
      check("炫光着色保留文本", tinted.plain(), "ABCD");
      check("炫光着色保留锚点", tinted.images().size(), 1);
      num("炫光着色锚点不变", tinted.images().get(0).charIndex, 2.0);

      // ---------- 4) 行内流布局：图片顶开后续文字 ----------
      InlineImageLayout.Result flow = InlineImageLayout.layout(basic, METRICS, 1920, 1080, false);
      check("横排 Piece 数", flow.pieces.size(), 3);
      yes("横排含图片", flow.hasImages());
      check("Piece1 类型", flow.pieces.get(0).kind, InlineImageLayout.Kind.TEXT);
      num("Piece1 偏移", flow.pieces.get(0).offset, 0.0);
      num("Piece1 长度", flow.pieces.get(0).advance, 20.0);
      check("Piece2 类型", flow.pieces.get(1).kind, InlineImageLayout.Kind.IMAGE);
      num("图片左留白后起点", flow.pieces.get(1).offset, 22.0);
      num("图片主方向长度", flow.pieces.get(1).advance, 40.0);
      num("图片交叉方向高度", flow.pieces.get(1).cross, 20.0);
      num("后续文字被顶开", flow.pieces.get(2).offset, 64.0);
      num("整行总长", flow.totalAdvance, 84.0);
      num("整行最大高度", flow.maxCross, 20.0);

      InlineImageLayout.Result vflow = InlineImageLayout.layout(basic, METRICS, 1920, 1080, true);
      num("竖排图片沿 y 占 boxH", vflow.pieces.get(1).advance, 20.0);
      num("竖排图片沿 x 占 boxW", vflow.pieces.get(1).cross, 40.0);
      num("竖排后续文字起点", vflow.pieces.get(2).offset, 44.0);

      InlineImageLayout.Result onlyImage = InlineImageLayout.layout(pureImg, METRICS, 1920, 1080, false);
      check("纯图片行只有 1 个 Piece", onlyImage.pieces.size(), 1);
      check("纯图片行 Piece 是图片", onlyImage.pieces.get(0).kind, InlineImageLayout.Kind.IMAGE);
      num("纯图片行总长 = gap + 图 + gap", onlyImage.totalAdvance, 44.0);

      InlineImageLayout.Result multiFlow = InlineImageLayout.layout(multi, METRICS, 1920, 1080, false);
      check("多图行 Piece 数 = 2 文字 + 3 图片", multiFlow.pieces.size(), 5);
      num("多图行总长", multiFlow.totalAdvance, 2 * 10.0 + 3 * (2.0 + 40.0 + 2.0));

      InlineImageLayout.Result plainFlow = InlineImageLayout.layout(
         RichText.single("HELLO", 0xFFFFFFFF), METRICS, 1920, 1080, false);
      check("无图片行等价旧行为：1 段", plainFlow.pieces.size(), 1);
      num("无图片行宽度", plainFlow.totalAdvance, 50.0);
      num("无图片行高度", plainFlow.maxCross, 12.0);

      // ---------- 5) .sfst 多样式 CG：布局分组 ----------
      LineGrouping.Key narrator = new LineGrouping.Key(false, "TOP_CENTER", 0, 48, 10, 1);
      LineGrouping.Key dialogue = new LineGrouping.Key(false, "BOTTOM_CENTER", 0, -40, 10, 0);
      LineGrouping.Key lyric = new LineGrouping.Key(true, "CENTER_LEFT", 48, 0, 18, 4);

      List<LineGrouping.Key> same = List.of(narrator, narrator, narrator);
      check("全同布局 = 1 组（旧行为不变）", LineGrouping.group(same).size(), 1);
      check("全同布局组范围", LineGrouping.group(same).get(0)[1], 3);

      List<LineGrouping.Key> mixed = List.of(narrator, narrator, dialogue, lyric);
      List<int[]> g1 = LineGrouping.group(mixed);
      check("混合布局 = 3 组", g1.size(), 3);
      check("组1 [0,2)", g1.get(0)[0] + "," + g1.get(0)[1], "0,2");
      check("组2 [2,3)", g1.get(1)[0] + "," + g1.get(1)[1], "2,3");
      check("组3 [3,4)", g1.get(2)[0] + "," + g1.get(2)[1], "3,4");

      List<LineGrouping.Key> abab = List.of(narrator, dialogue, narrator, dialogue);
      check("交替布局按连续段分 4 组", LineGrouping.group(abab).size(), 4);
      check("竖排与横排不同组", narrator.equals(lyric), false);
      check("空列表 0 组", LineGrouping.group(List.of()).size(), 0);

      // 模拟 demo_cg.sfst 的样式序列：narrator / system / dialogue / lyric_cn / narrator / dialogue / system
      LineGrouping.Key system = new LineGrouping.Key(false, "TOP_CENTER", 0, 24, 8, 1);
      List<LineGrouping.Key> cg = List.of(narrator, system, dialogue, lyric, narrator, dialogue, system);
      yes("一个 CG 内确实存在多种布局", LineGrouping.group(cg).size() >= 5);

      System.out.println();
      System.out.println("结果：" + passed + " 通过 / " + failed + " 失败");
      if (failed > 0) {
         throw new AssertionError(failed + " 项自检失败");
      }
   }
}
