import java.util.List;
import sfmod.cinematic_subtitles.animation.IdleAnimation;
import sfmod.cinematic_subtitles.config.IdleAnimationConfig;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.LegacyFormat;
import sfmod.cinematic_subtitles.text.RichText;

/** 自检：{mc:...} / 裸 § 原版格式兼容 + 三种显示时常驻动画。纯 Java，无需 MC。 */
public class FormatAndIdleSelfTest {
   private static int passed = 0;
   private static int failed = 0;
   private static final int BASE = 0xFFE0E0E0;

   private static void check(String name, Object actual, Object expected) {
      boolean ok = actual == null ? expected == null : actual.equals(expected);
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " -> 实际=" + show(actual) + " 期望=" + show(expected));
      }
   }

   private static void check(String name, boolean condition) {
      check(name, condition, true);
   }

   private static String show(Object o) {
      if (o instanceof Integer) {
         return String.format("0x%08X", (Integer)o);
      }
      return String.valueOf(o);
   }

   private static RichText parse(String s) {
      return InlineColorParser.parse(s, BASE);
   }

   public static void main(String[] args) {
      System.out.println("=== 1. LegacyFormat 原版码表 ===");
      check("§c = 原版红", LegacyFormat.colorOf('c'), 0xFFFF5555);
      check("§0 = 黑", LegacyFormat.colorOf('0'), 0xFF000000);
      check("§f = 白", LegacyFormat.colorOf('f'), 0xFFFFFFFF);
      check("§C 大小写不敏感", LegacyFormat.colorOf('C'), 0xFFFF5555);
      check("非颜色码", LegacyFormat.colorOf('z'), LegacyFormat.NONE);
      check("§l = 粗体位", LegacyFormat.styleBitOf('l'), RichText.BOLD);
      check("§k = 混淆字位", LegacyFormat.styleBitOf('k'), RichText.OBFUSCATED);
      check("§n = 下划线位", LegacyFormat.styleBitOf('n'), RichText.UNDERLINE);
      check("§r 重置", LegacyFormat.isReset('r'), true);
      int[] hex = LegacyFormat.hexSequence("§x§F§F§5§5§A§A", 1);
      check("§x hex 序列长度", hex[0], 13);
      check("§x hex 颜色 #FF55AA", hex[1], 0xFFFF55AA);
      check("非法 hex 序列", LegacyFormat.hexSequence("§x§Z§Z§Z§Z§Z§Z", 1) == null, true);
      check("mcToken(red)", LegacyFormat.mcToken("red")[0], 0xFFFF5555);
      check("mcToken(dark_red)", LegacyFormat.mcToken("dark_red")[0], 0xFFAA0000);
      check("mcToken(§c§l) 颜色", LegacyFormat.mcToken("§c§l")[0], 0xFFFF5555);
      check("mcToken(§c§l) 样式", LegacyFormat.mcToken("§c§l")[1], RichText.BOLD);
      check("mcToken(bold)", LegacyFormat.mcToken("bold")[1], RichText.BOLD);
      check("mcToken(reset)", LegacyFormat.mcToken("reset")[2], 1);
      check("mcToken(#FF00FF)", LegacyFormat.mcToken("#FF00FF")[0], 0xFFFF00FF);
      check("strip 裸格式码", LegacyFormat.strip("§c红§l粗§r蓝"), "红粗蓝");
      check("strip 保留非法码", LegacyFormat.strip("§z文字"), "§z文字");

      System.out.println("=== 2. 裸 § 在正文中零宽解析 ===");
      RichText bare = parse("§c红§l粗§r蓝");
      check("plain 不含 §", bare.plain(), "红粗蓝");
      check("charCount 只看可见字符", bare.charCount(), 3);
      check("§c 段颜色", bare.colorAt(0), 0xFFFF5555);
      check("§l 段仍是红色", bare.colorAt(1), 0xFFFF5555);
      check("§l 段带粗体", bare.flagsAt(1), RichText.BOLD);
      check("§r 段回到基础色", bare.colorAt(2), BASE);
      check("§r 段清除样式", bare.flagsAt(2), 0);
      check("打字机 limit(1) 不拆开 §", bare.limit(1).plain(), "红");
      check("打字机 limit(2) 保留粗体", bare.limit(2).flagsAt(1), RichText.BOLD);
      check("stripMarkers 去掉 §", InlineColorParser.stripMarkers("§c红§l粗"), "红粗");
      check("containsMarkers 识别 §", InlineColorParser.containsMarkers("§c红"), true);

      System.out.println("=== 3. {mc:...} 与标签逻辑一致 ===");
      RichText mc = parse("{mc:c}红{mc:§l}粗{-end}蓝");
      check("{mc:} plain", mc.plain(), "红粗蓝");
      check("{mc:c} 颜色", mc.colorAt(0), 0xFFFF5555);
      check("{mc:§l} 粗体", mc.flagsAt(1), RichText.BOLD);
      check("{mc:§l} 不改色", mc.colorAt(1), 0xFFFF5555);
      check("{-end} 还原基础色", mc.colorAt(2), BASE);
      check("{-end} 清除样式", mc.flagsAt(2), 0);
      check("{mc:颜色名}", parse("{mc:dark_red}暗").colorAt(0), 0xFFAA0000);
      check("{mc:#色值}", parse("{mc:#FF00FF}紫").colorAt(0), 0xFFFF00FF);
      check("{mc:§x hex}", parse("{mc:§x§F§F§5§5§A§A}彩").colorAt(0), 0xFFFF55AA);
      check("未知 mc 标记静默忽略", parse("{mc:unknown}文字").plain(), "文字");
      check("未知 mc 标记不改色", parse("{mc:unknown}文字").colorAt(0), BASE);
      check("{mc:reset} 重置", parse("{mc:c}红{mc:reset}蓝").colorAt(1), BASE);

      System.out.println("=== 4. {标签} / {mc:} / 裸 § 三层叠加 ===");
      RichText mix = parse("{#5c668e}星§c红§r蓝{-end}尾");
      check("混合 plain", mix.plain(), "星红蓝尾");
      check("{#色值} 生效", mix.colorAt(0), 0xFF5C668E);
      check("裸 § 覆盖标签色", mix.colorAt(1), 0xFFFF5555);
      check("§r 回到 {} 标签层颜色", mix.colorAt(2), 0xFF5C668E);
      check("{-end} 回到整句基础色", mix.colorAt(3), BASE);
      RichText combo = parse("{#5c668e}星{mc:§l}粗{-end}尾");
      check("标签色 + mc 样式", combo.colorAt(1), 0xFF5C668E);
      check("标签色 + mc 样式 flags", combo.flagsAt(1), RichText.BOLD);

      System.out.println("=== 5. 转义 / 非法码 / 拆行 ===");
      check("{{ }} 转义", parse("{{a}}").plain(), "{a}");
      check("非法 § 码按 MC 保留可见", parse("§z文字").plain(), "§z文字");
      check("孤立 § 结尾", parse("你好§").plain(), "你好§");
      List<RichText> lines = parse("§c红\n§l蓝").splitLines();
      check("splitLines 行数", lines.size(), 2);
      check("splitLines 保留 flags", lines.get(1).flagsAt(0), RichText.BOLD);
      check("splitLines 保留颜色", lines.get(0).colorAt(0), 0xFFFF5555);

      System.out.println("=== 6. 常驻动画：抖动 ===");
      IdleAnimationConfig shake = new IdleAnimationConfig();
      shake.setPreset("shake");
      shake.withParam("amplitude_x", 3).withParam("amplitude_y", 2).withParam("speed", 1);
      IdleAnimation.Effect s0 = IdleAnimation.evaluate(shake, 0.0);
      IdleAnimation.Effect s1 = IdleAnimation.evaluate(shake, 0.37);
      check("抖动 X 不超幅度", Math.abs(s0.offsetX) <= 3.0001, true);
      check("抖动 Y 不超幅度", Math.abs(s0.offsetY) <= 2.0001, true);
      check("抖动随时间变化", Math.abs(s0.offsetX - s1.offsetX) > 1e-6, true);
      float d1 = IdleAnimation.evaluate(shake, 1.234).offsetX;
      float d2 = IdleAnimation.evaluate(shake, 1.234).offsetX;
      check("抖动确定性（同时间结果相同）", d1, d2);
      check("抖动不改 alpha", s0.alpha, 1.0F);
      check("未启用时中性", IdleAnimation.evaluate(new IdleAnimationConfig(), 5.0).alpha, 1.0F);

      System.out.println("=== 7. 常驻动画：半透明循环闪烁 ===");
      IdleAnimationConfig blink = new IdleAnimationConfig();
      blink.setPreset("blink");
      blink.withParam("period", 1000).withParam("min_alpha", 0.25);
      check("闪烁 t=0 为最低透明度", Math.abs(IdleAnimation.evaluate(blink, 0.0).alpha - 0.25F) < 1e-5, true);
      check("闪烁 t=0.5s 最亮", Math.abs(IdleAnimation.evaluate(blink, 0.5).alpha - 1.0F) < 1e-5, true);
      check("闪烁一个周期后回到最低", Math.abs(IdleAnimation.evaluate(blink, 1.0).alpha - 0.25F) < 1e-5, true);
      check("闪烁不产生偏移", IdleAnimation.evaluate(blink, 0.3).offsetX, 0.0F);

      System.out.println("=== 8. 常驻动画：炫光 ===");
      IdleAnimationConfig shine = new IdleAnimationConfig();
      shine.setPreset("shimmer");
      shine.withParam("band_width", 2).withParam("gap", 6).withParam("speed_tick", 0).withColor("#FFFFFF");
      RichText text = RichText.single("ABCDEFGHIJ", 0xFF000000);
      RichText lit = IdleAnimation.applyShimmer(text, shine, 0.0);
      check("炫光不改变纯文本", lit.plain(), "ABCDEFGHIJ");
      check("炫光不改变字符数", lit.charCount(), 10);
      check("炫光中心被点亮", lit.colorAt(1) != 0xFF000000, true);
      check("炫光带外保持原色", lit.colorAt(6), 0xFF000000);
      check("炫光中心接近炫光色", lit.colorAt(1), 0xFFFFFFFF);
      check("非 shimmer 返回同一对象", IdleAnimation.applyShimmer(text, shake, 1.0) == text, true);
      check("炫光周期秒数", Math.abs(IdleAnimation.shimmerCycleSeconds(shine) - 0.0) < 1e-9, true);
      shine.withParam("speed_tick", 0.5);
      check("炫光周期 = 字格/(速度*20)", Math.abs(IdleAnimation.shimmerCycleSeconds(shine) - 0.8) < 1e-9, true);
      RichText moved = IdleAnimation.applyShimmer(text, shine, 1.0);
      check("炫光随时间移动", moved.colorAt(1) != lit.colorAt(1), true);

      System.out.println();
      System.out.println("结果：" + passed + " 通过 / " + failed + " 失败");
      if (failed > 0) {
         System.exit(1);
      }
   }
}
