import sfmod.cinematic_subtitles.config.CreditsConfig;
import sfmod.cinematic_subtitles.parser.SfstParser;
import sfmod.cinematic_subtitles.render.CreditsTiming;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;
import sfmod.cinematic_subtitles.subtitle.WorldHint;
import sfmod.cinematic_subtitles.world3d.ErasureState;
import sfmod.cinematic_subtitles.world3d.ScriptTransform;
import sfmod.cinematic_subtitles.world3d.TextMaskRegistry;
import sfmod.cinematic_subtitles.world3d.WorldSurface;
import sfmod.cinematic_subtitles.world3d.WorldSurfaceRegistry;

import java.util.List;

/**
 * v1.1.0 自检（第 15 段）：世界空间投影字幕 / 贴花 + 遮挡擦除 + 标签替换 +
 * 多 style 合并 + Credits 总时长换算与竖排横排。全部纯 Java，确定性断言。
 */
public class V110SelfTest {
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
      // ============ 1. WorldSurface 参数模型 ============
      System.out.println("=== 1. WorldSurface：绑定 / 画幅 / 裁剪 / 擦除 / 样式 / 标签 ===");
      WorldSurface.Frame frame = WorldSurface.percentFrame(1920, 1080, WorldSurface.CropMode.CROP, 0.75);
      check("画幅宽", frame.width, 1920);
      check("裁剪模式", frame.crop, WorldSurface.CropMode.CROP);
      check("非自动填充", frame.autoFill, false);
      checkNear("缩放百分比", frame.scalePercent, 0.75, 1e-9);

      WorldSurface.Frame full = WorldSurface.fullFrame(WorldSurface.CropMode.FIT);
      checkTrue("默认自动填充", full.autoFill);
      check("默认裁剪 FIT", full.crop, WorldSurface.CropMode.FIT);

      WorldSurface.Erasure er = new WorldSurface.Erasure(true, true, 300, 500);
      checkTrue("擦除启用", er.enabled);
      checkTrue("完全擦除删除", er.removeWhenFullyMasked);
      check("入场动画时长", er.enterMs, 300);
      check("退场动画时长", er.exitMs, 500);

      WorldSurface s = WorldSurface.builder()
         .id("boss_text")
         .time(1.0, 5.0)
         .text("先驱者系统")
         .style("system")
         .bindEntity("boss_uuid_001")
         .placement(WorldSurface.Placement.FACE)
         .frame(frame)
         .erasure(er)
         .tags("sys", "plot4")
         .build();
      check("surface id", s.getId(), "boss_text");
      check("内容类型", s.getKind(), WorldSurface.Kind.TEXT);
      check("绑定类型", s.getBindType(), WorldSurface.BindType.ENTITY);
      check("绑定 id", s.getBindId(), "boss_uuid_001");
      check("投影几何", s.getPlacement(), WorldSurface.Placement.FACE);
      check("样式 id", s.getStyleId(), "system");
      checkTrue("时间轴可见", s.isVisibleAt(3.0));
      checkTrue("时间轴外不可见", !s.isVisibleAt(6.0));
      checkTrue("标签 sys", s.hasTag("sys"));
      checkTrue("标签 plot4 大小写不敏感", s.hasTag("PLOT4"));
      checkTrue("无标签 xyz", !s.hasTag("xyz"));
      System.out.println();

      // ============ 2. 绑定类型构造 ============
      System.out.println("=== 2. WorldSurface：世界 / 方块 / 元素 绑定 ===");
      WorldSurface ws = WorldSurface.builder().id("w").bindWorld(1, 2, 3).build();
      check("世界绑定类型", ws.getBindType(), WorldSurface.BindType.WORLD);
      check("世界坐标 x", ws.getBindCoord()[0], 1.0);
      WorldSurface bs = WorldSurface.builder().id("b").bindBlock(4, 5, 6, 3).build();
      check("方块绑定类型", bs.getBindType(), WorldSurface.BindType.BLOCK);
      check("方块面", bs.getBindCoord()[3], 3.0);
      WorldSurface es = WorldSurface.builder().id("e").bindElement("fake_level_01").build();
      check("元素绑定类型", es.getBindType(), WorldSurface.BindType.ELEMENT);
      check("元素 id", es.getBindId(), "fake_level_01");
      System.out.println();

      // ============ 3. 擦除状态机：removeWhenFullyMasked=true 完全擦除即停 ============
      System.out.println("=== 3. ErasureState：完全擦除后删除 + 立即停止 ===");
      ErasureState st = new ErasureState(3, new WorldSurface.Erasure(true, true, 0, 0));
      boolean[] all = new boolean[]{true, true, true};
      st.advance(1.0, all, true); // 瞬间退场
      checkTrue("全部永久擦除", st.isFullyErased());
      check("擦除计数", st.erasedCount(), 3);
      checkTrue("无可见单元", !st.hasVisibleUnit());
      check("单元 alpha", st.alphaAt(0), 0.0f);
      // 元素离开也不恢复（永久）
      st.advance(1000.0, new boolean[]{false, false, false}, true);
      checkTrue("永久擦除不恢复", !st.hasVisibleUnit());
      System.out.println();

      // ============ 4. 擦除状态机：removeWhenFullyMasked=false 暂态遮挡可恢复 ============
      System.out.println("=== 4. ErasureState：暂态遮挡离开后重新露出 ===");
      ErasureState tmp = new ErasureState(2, new WorldSurface.Erasure(true, false, 500, 500));
      tmp.advance(1000.0, new boolean[]{true, true}, true); // 全部遮挡
      check("全部遮挡 alpha0", tmp.alphaAt(0), 0.0f);
      checkTrue("暂态模式不删除", !tmp.isFullyErased());
      checkTrue("暂态仍有单元(逻辑)", !tmp.isFullyErased());
      tmp.advance(1000.0, new boolean[]{false, false}, true); // 元素离开
      check("离开后恢复 alpha1", tmp.alphaAt(0), 1.0f);
      check("擦除计数为0", tmp.erasedCount(), 0);
      System.out.println();

      // ============ 5. 擦除出入场动画 ============
      System.out.println("=== 5. ErasureState：出入场动画线性过渡 ===");
      ErasureState anim = new ErasureState(1, new WorldSurface.Erasure(true, false, 1000, 1000));
      anim.advance(500.0, new boolean[]{true}, true); // 退场 halfway
      checkNear("退场半程 alpha", anim.alphaAt(0), 0.5, 1e-6);
      anim.advance(500.0, new boolean[]{true}, true); // 退场完成
      checkNear("退场完成 alpha", anim.alphaAt(0), 0.0, 1e-6);
      anim.advance(250.0, new boolean[]{false}, true); // 入场 1/4
      checkNear("入场四分之一 alpha", anim.alphaAt(0), 0.25, 1e-6);
      System.out.println();

      // ============ 6. text_mask 白名单 ============
      System.out.println("=== 6. TextMaskRegistry：text_mask 白名单 ===");
      TextMaskRegistry.clear();
      TextMaskRegistry.mark("entity_a");
      TextMaskRegistry.mark("element_b");
      checkTrue("entity_a 已标记", TextMaskRegistry.isMarked("entity_a"));
      checkTrue("element_b 已标记", TextMaskRegistry.isMarked("element_b"));
      checkTrue("未标记元素", !TextMaskRegistry.isMarked("entity_c"));
      check("标记数量", TextMaskRegistry.size(), 2);
      TextMaskRegistry.unmark("entity_a");
      checkTrue("移除标记", !TextMaskRegistry.isMarked("entity_a"));
      TextMaskRegistry.clear();
      check("清空", TextMaskRegistry.size(), 0);
      System.out.println();

      // ============ 7. WorldSurfaceRegistry 标签提取替换 ============
      System.out.println("=== 7. WorldSurfaceRegistry：注册 / 标签提取 / 替换 ===");
      WorldSurfaceRegistry.clear();
      WorldSurfaceRegistry.add(WorldSurface.builder().id("s1").text("A").tags("boss").build());
      WorldSurfaceRegistry.add(WorldSurface.builder().id("s2").text("B").tags("boss").build());
      WorldSurfaceRegistry.add(WorldSurface.builder().id("s3").text("C").tags("npc").build());
      check("注册表数量", WorldSurfaceRegistry.size(), 3);
      check("按标签 boss 提取", WorldSurfaceRegistry.byTag("boss").size(), 2);
      check("按绑定未命中", WorldSurfaceRegistry.byBinding("nobody").size(), 0);
      WorldSurface rep = WorldSurface.builder().id("replacement").text("替换台词").tags("boss").build();
      int replaced = WorldSurfaceRegistry.replaceByTag("boss", rep);
      check("替换数量", replaced, 2);
      check("替换后数量", WorldSurfaceRegistry.size(), 2); // s3 + replacement
      checkTrue("替换对象存在", WorldSurfaceRegistry.get("replacement") != null);
      checkTrue("s1 已删除", WorldSurfaceRegistry.get("s1") == null);
      WorldSurfaceRegistry.clear();
      System.out.println();

      // ============ 8. 标签 {tag="..."} 提取 ============
      System.out.println("=== 8. ScriptTransform：{tag=...} 提取 / 匹配 ===");
      List<String> tags = ScriptTransform.extractTags("普通文本{tag=\"boss\"}中间{tag='phase2'}结尾");
      check("标签数量", tags.size(), 2);
      check("标签1", tags.get(0), "boss");
      check("标签2", tags.get(1), "phase2");
      List<String> noTag = ScriptTransform.extractTags("没有标签的文本");
      check("无标签", noTag.size(), 0);
      System.out.println();

      // ============ 9. 字幕表标签替换 ============
      System.out.println("=== 9. ScriptTransform：字幕表标签批量替换 ===");
      SubtitleTable.Builder tb = SubtitleTable.builder().id("main").type("normal");
      tb.add(0, 1, SubtitleText.literal("甲{tag=\"boss\"}"), "dialogue");
      tb.add(1, 2, SubtitleText.literal("乙"), "dialogue");
      tb.add(2, 3, SubtitleText.literal("丙{tag=\"boss\"}"), "dialogue");
      SubtitleTable table = tb.build();
      check("原表条目数", table.primaryEntries().size(), 3);
      check("提取 boss 标签行", ScriptTransform.extractTagged(table, "boss").size(), 2);
      SubtitleTable.Builder rb = SubtitleTable.builder().id("rep").type("normal");
      rb.add(10, 11, SubtitleText.literal("替换"), "dialogue");
      ScriptTransform.ReplaceResult rr = ScriptTransform.replaceTagged(table, "boss", rb.build());
      check("替换行数", rr.replaced, 2);
      check("新表条目数", rr.table.primaryEntries().size(), 2); // 乙 + 替换
      checkTrue("原表未被修改", table.primaryEntries().size() == 3);
      System.out.println();

      // ============ 10. 多 style 合并：同 style 重叠整条删除 ============
      System.out.println("=== 10. ScriptTransform：同 style 重叠整条删除 ===");
      SubtitleTable.Builder mb = SubtitleTable.builder().id("merge").type("normal");
      mb.add(0, 5, SubtitleText.literal("长句A"), "same");
      mb.add(2, 4, SubtitleText.literal("长句B"), "same"); // 与 A 重叠，style 相同
      SubtitleTable mt = mb.build();
      ScriptTransform.MergeResult mr = ScriptTransform.mergeStyles(mt, null);
      check("同 style 重叠删除数", mr.removedBySameStyleOverlap, 1);
      check("合并后条目数", mr.tracks.get("default").size(), 1);
      check("保留的是后一条", mr.tracks.get("default").get(0).getText().raw(), "长句B");
      System.out.println();

      // ============ 11. 多 style 合并：异 style 并行保留 ============
      System.out.println("=== 11. ScriptTransform：异 style 并行渲染 ===");
      SubtitleTable.Builder db = SubtitleTable.builder().id("diff").type("normal");
      db.add(0, 5, SubtitleText.literal("字幕甲"), "styleA");
      db.add(2, 4, SubtitleText.literal("字幕乙"), "styleB"); // 重叠但 style 不同
      SubtitleTable dt = db.build();
      ScriptTransform.MergeResult dr = ScriptTransform.mergeStyles(dt, null);
      check("异 style 删除数", dr.removedBySameStyleOverlap, 0);
      check("异 style 并行保留", dr.tracks.get("default").size(), 2);
      System.out.println();

      // ============ 12. 时间轴重叠判定 ============
      System.out.println("=== 12. ScriptTransform：时间轴重叠判定 ===");
      SubtitleEntry a1 = new SubtitleEntry(0, 3, "a");
      SubtitleEntry a2 = new SubtitleEntry(2, 5, "b");
      SubtitleEntry a3 = new SubtitleEntry(3, 6, "c");
      checkTrue("重叠 [0,3)&[2,5)", ScriptTransform.overlaps(a1, a2));
      checkTrue("端点衔接不重叠", !ScriptTransform.overlaps(a1, a3));
      checkTrue("自身重叠", ScriptTransform.overlaps(a1, a1));
      System.out.println();

      // ============ 13. Credits 总时长换算 ============
      System.out.println("=== 13. CreditsTiming：总时长 -> 速度换算 ===");
      double travel = CreditsTiming.travel(1000, 1080, 40);
      checkNear("行程", travel, 2120.0, 1e-6);
      // speed 显式优先
      checkNear("speed 优先", CreditsTiming.resolveSpeed(100, true, 10, travel, 40), 100.0, 1e-6);
      // 总时长模式
      checkNear("总时长换算", CreditsTiming.resolveSpeed(40, false, 20, travel, 40), travel / 20.0, 1e-6);
      // 都未设置用默认
      checkNear("默认速度", CreditsTiming.resolveSpeed(0, false, 0, travel, 40), 40.0, 1e-6);
      checkNear("反推时长", CreditsTiming.durationOf(100, 1000), 10.0, 1e-6);
      System.out.println();

      // ============ 14. Credits 配置新字段 ============
      System.out.println("=== 14. CreditsConfig：总时长 / 方向 / speed 显式 ===");
      CreditsConfig cc = new CreditsConfig();
      check("默认横排", cc.getOrientation(), CreditsConfig.Orientation.HORIZONTAL);
      check("默认非竖排", cc.isVertical(), false);
      cc.setOrientation(CreditsConfig.Orientation.VERTICAL);
      check("设置竖排", cc.isVertical(), true);
      check("竖排枚举解析", CreditsConfig.Orientation.from("vertical", CreditsConfig.Orientation.HORIZONTAL),
         CreditsConfig.Orientation.VERTICAL);
      check("竖排中文", CreditsConfig.Orientation.from("竖排", CreditsConfig.Orientation.HORIZONTAL),
         CreditsConfig.Orientation.VERTICAL);
      cc.setTotalDuration(12.5);
      checkNear("总时长小数", cc.getTotalDuration(), 12.5, 1e-9);
      checkTrue("默认 speed 未显式", !cc.isSpeedExplicit());
      cc.setScrollSpeed(60);
      checkTrue("设置后 speed 显式", cc.isSpeedExplicit());
      check("speed 值", cc.getScrollSpeed(), 60);
      System.out.println();

      // ============ 15. .sfst world 字段解析 ============
      System.out.println("=== 15. .sfst：world / bind / tag / erase 字段解析 ===");
      String sfst = "{ style:\"system\"\n timeline:[00:00:01 - 00:00:05]\n text:\"先驱者降临\"\n"
         + " world:true\n bind:\"entity\"\n target:\"boss_001\"\n placement:\"face\"\n"
         + " crop:\"crop\"\n erase:true\n remove_when_masked:true\n"
         + " erase_enter:300\n erase_exit:500\n tag:[\"sys\",\"plot4\"]\n }\n";
      SubtitleTable parsed = SfstParser.parse("sfst_world", "normal", sfst);
      check("解析条目数", parsed.primaryEntries().size(), 1);
      SubtitleEntry pe = parsed.primaryEntries().get(0);
      WorldHint wh = pe.getWorldHint();
      checkTrue("WorldHint 存在", wh != null);
      checkTrue("world 启用", wh.enabled);
      check("bind", wh.bind, "entity");
      check("target", wh.target, "boss_001");
      check("placement", wh.placement, "face");
      check("crop", wh.crop, "crop");
      checkTrue("erase 启用", wh.erase);
      checkTrue("完全擦除删除", wh.removeWhenFullyMasked);
      check("erase_enter", wh.eraseEnterMs, 300);
      check("erase_exit", wh.eraseExitMs, 500);
      check("标签数量", wh.tags.size(), 2);
      checkTrue("含 tag sys", wh.hasTag("sys"));
      System.out.println();

      // ============ 16. 普通字幕无 WorldHint ============
      System.out.println("=== 16. 普通 .sfst 字幕不携带 WorldHint ===");
      String plain = "{ style:\"dialogue\"\n timeline:[0-2]\n text:\"普通台词\"\n }\n";
      SubtitleTable pt = SfstParser.parse("plain", "normal", plain);
      checkTrue("普通字幕 WorldHint 为 null", pt.primaryEntries().get(0).getWorldHint() == null);
      System.out.println();

      System.out.println("结果：" + passed + " 通过，" + failed + " 失败");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
