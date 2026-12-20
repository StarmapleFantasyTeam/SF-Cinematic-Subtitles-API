import sfmod.cinematic_subtitles.text.SegmentationSplit;
import sfmod.cinematic_subtitles.text.SegmentationReveal;
import sfmod.cinematic_subtitles.render.GlowLayers;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * v1.1.2 自检（第 17 段）：字幕分段呈现（{segmentation:间隔秒}）拆分 / 门控时序 /
 * 累积延长 / 与打字机协同；发光栅格化去重全局修复；公共版权黑体样本存在性。
 * 全部纯 Java，确定性断言，不依赖 Minecraft。
 */
public class V112SelfTest {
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

   static void checkNear(String name, double actual, double expected, double tol) {
      check(name, Math.abs(actual - expected) <= tol, true);
   }

   public static void main(String[] args) throws Exception {
      // ============ 1. SegmentationSplit 拆分 ============
      System.out.println("=== 1. SegmentationSplit：分段标记解析 ===");
      String line = "我的世界{segmentation:2.5}探索光明的世界";
      checkTrue("含分段标记", SegmentationSplit.hasSegmentation(line));
      check("标记计数 1", SegmentationSplit.count(line), 1);
      List<SegmentationSplit.Segment> segs = SegmentationSplit.split(line);
      check("拆成 2 段", segs.size(), 2);
      check("段1 文本", segs.get(0).text, "我的世界");
      checkNear("段1 delay 0", segs.get(0).delay, 0.0, 1e-9);
      check("段2 文本", segs.get(1).text, "探索光明的世界");
      checkNear("段2 delay 2.5", segs.get(1).delay, 2.5, 1e-9);

      // 多段 + 空格容忍 + 纯等待空段
      String multi = "A{segmentation: 1.0 }B{segmentation:2}{segmentation:3}C";
      List<SegmentationSplit.Segment> m = SegmentationSplit.split(multi);
      check("多段跳过空段后 3 段", m.size(), 3);
      check("多段段1", m.get(0).text, "A");
      check("多段段2", m.get(1).text, "B");
      checkNear("多段段2 delay", m.get(1).delay, 1.0, 1e-9);
      check("多段段3", m.get(2).text, "C");
      checkNear("多段段3 delay = 2+3", m.get(2).delay, 3.0, 1e-9);

      // strip / 无标记
      check("strip", SegmentationSplit.strip(line), "我的世界探索光明的世界");
      checkTrue("无标记 false", !SegmentationSplit.hasSegmentation("普通台词"));
      check("无标记拆 1 段", SegmentationSplit.split("普通台词").size(), 1);
      check("空串拆 1 段", SegmentationSplit.split("").size(), 1);
      checkTrue("null 安全", !SegmentationSplit.hasSegmentation(null) && SegmentationSplit.strip(null).isEmpty());
      // 负数间隔 clamp 到 0
      checkNear("负数间隔 clamp", SegmentationSplit.split("A{segmentation:-5}B").get(1).delay, 0.0, 1e-9);

      // ============ 2. SegmentationReveal 门控时序 ============
      System.out.println("=== 2. SegmentationReveal：延迟 / 逐字 / 累积 ===");
      // 立即整段出现（typeSeconds<=0）
      SegmentationReveal.Reveal r0 = SegmentationReveal.reveal(line, 0.0, 0.0);
      checkTrue("t0 标记识别", r0.segmented);
      check("t0 只显示段1", r0.text, "我的世界");
      check("t0 可见字符 4", r0.visibleChars, 4);
      SegmentationReveal.Reveal r24 = SegmentationReveal.reveal(line, 2.4, 0.0);
      check("t2.4 仍只显示段1", r24.text, "我的世界");
      SegmentationReveal.Reveal r25 = SegmentationReveal.reveal(line, 2.5, 0.0);
      check("t2.5 两段全显示（累积）", r25.text, "我的世界探索光明的世界");
      check("t2.5 可见字符=全文", r25.visibleChars, 11);

      // 逐字出现（typeSeconds=1.0）
      SegmentationReveal.Reveal t0 = SegmentationReveal.reveal(line, 0.0, 1.0);
      check("打字 t0 可见 0 字", t0.visibleChars, 0);
      SegmentationReveal.Reveal t05 = SegmentationReveal.reveal(line, 0.5, 1.0);
      check("打字 t0.5 段1 出 2 字", t05.visibleChars, 2);
      SegmentationReveal.Reveal t10 = SegmentationReveal.reveal(line, 1.0, 1.0);
      check("打字 t1.0 段1 出齐 4 字", t10.visibleChars, 4);
      SegmentationReveal.Reveal t27 = SegmentationReveal.reveal(line, 2.7, 1.0);
      check("打字 t2.7 段2 出 2 字(4+2)", t27.visibleChars, 6);
      check("打字 t2.7 文本已含两段", t27.text, "我的世界探索光明的世界");
      SegmentationReveal.Reveal t35 = SegmentationReveal.reveal(line, 3.5, 1.0);
      check("打字 t3.5 全文可见", t35.visibleChars, 11);

      // 无标记直通
      SegmentationReveal.Reveal plain = SegmentationReveal.reveal("普通台词", 10.0, 1.0);
      checkTrue("无标记 segmented=false", !plain.segmented);
      check("无标记文本直通", plain.text, "普通台词");
      check("无标记 visibleChars UNBOUNDED", plain.visibleChars, Integer.MAX_VALUE);

      // 竖排歌词同款（应完全通用，与横排同一逻辑）
      String lyric = "这是黑暗篇章的终点{segmentation:3}也是光明旅途{segmentation:2}的起点";
      List<SegmentationSplit.Segment> ls = SegmentationSplit.split(lyric);
      check("歌词 3 段", ls.size(), 3);
      check("歌词段2", ls.get(1).text, "也是光明旅途");
      check("歌词段3", ls.get(2).text, "的起点");
      SegmentationReveal.Reveal l0 = SegmentationReveal.reveal(lyric, 0.0, 0.0);
      check("歌词 t0 段1", l0.text, "这是黑暗篇章的终点");
      SegmentationReveal.Reveal l3 = SegmentationReveal.reveal(lyric, 3.0, 0.0);
      check("歌词 t3 段1+段2", l3.text, "这是黑暗篇章的终点也是光明旅途");
      SegmentationReveal.Reveal l5 = SegmentationReveal.reveal(lyric, 5.0, 0.0);
      check("歌词 t5 三段全（追加的起点）", l5.text, "这是黑暗篇章的终点也是光明旅途的起点");

      // 可见字符数：剔除颜色标记与 § 码
      check("剔除行内颜色标记", SegmentationReveal.visibleLength("A{#FF0000}红{-end}B"), 3);
      check("剔除 § 码", SegmentationReveal.visibleLength("A\u00a7lB"), 2);

      // ============ 3. GlowLayers 栅格化去重（全局修复） ============
      System.out.println("=== 3. GlowLayers.rasterize：像素去重杜绝条纹过曝 ===");
      List<GlowLayers.Ring> rings = GlowLayers.plan(6, 1.0F, 1.0F);
      List<GlowLayers.Pixel> pixels = GlowLayers.rasterize(rings);
      checkTrue("栅格化非空", !pixels.isEmpty());
      int rawSamples = GlowLayers.totalSamples(rings);
      checkTrue("去重后像素数 <= 原始采样数", pixels.size() <= rawSamples);
      // 每像素唯一
      boolean unique = true;
      java.util.Set<Long> seen = new java.util.HashSet<>();
      for (GlowLayers.Pixel p : pixels) {
         long key = ((long)p.dx << 32) ^ ((long)p.dy & 0xFFFFFFFFL);
         if (!seen.add(key)) { unique = false; break; }
      }
      checkTrue("像素坐标唯一", unique);
      // 中心像素被排除（由主文字绘制）
      checkTrue("不含中心像素", pixels.stream().noneMatch(p -> p.dx == 0 && p.dy == 0));
      // alpha 合法且内圈不小于外圈（按曼哈顿距离排序后首像素 alpha >= 末像素）
      boolean alphaValid = pixels.stream().allMatch(p -> p.alpha > 0.0F && p.alpha <= 1.0F);
      checkTrue("alpha 在 (0,1]", alphaValid);
      checkTrue("内圈 alpha >= 外圈", pixels.get(0).alpha >= pixels.get(pixels.size() - 1).alpha);
      // 空输入
      checkTrue("空环返回空", GlowLayers.rasterize(java.util.Collections.emptyList()).isEmpty());
      checkTrue("null 返回空", GlowLayers.rasterize(null).isEmpty());

      // ============ 4. 公共版权黑体样本存在性 ============
      System.out.println("=== 4. 黑体 TTF 样本 / OFL 许可 ===");
      java.net.URL resUrl = V112SelfTest.class.getClassLoader().getResource("assets/cinematic_subtitles");
      java.net.URL ttfUrl = V112SelfTest.class.getClassLoader().getResource("assets/cinematic_subtitles/fonts/NotoSansSC-Regular.ttf");
      java.net.URL oflUrl = V112SelfTest.class.getClassLoader().getResource("assets/cinematic_subtitles/fonts/OFL.txt");
      java.net.URL styleUrl = V112SelfTest.class.getClassLoader().getResource("assets/cinematic_subtitles/default_styles/heiti_cn.json");
      checkTrue("资源根目录可达", resUrl != null);
      checkTrue("TTF 在 classpath", ttfUrl != null);
      checkTrue("OFL 在 classpath", oflUrl != null);
      checkTrue("style 样本在 classpath", styleUrl != null);
      checkTrue("TTF 非空", ttfUrl != null && Files.size(Path.of(ttfUrl.toURI())) > 1000000L);
      if (styleUrl != null) {
         String json = Files.readString(Path.of(styleUrl.toURI()));
         checkTrue("style 引用黑体 path", json.contains("NotoSansSC-Regular.ttf"));
         checkTrue("style source=builtin", json.contains("\"source\": \"builtin\""));
         checkTrue("style 用 typewriter", json.contains("typewriter"));
      }

      System.out.println("=== V112 自检完成：通过 " + passed + " / 失败 " + failed + " ===");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
