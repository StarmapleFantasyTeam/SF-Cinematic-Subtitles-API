package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;

import java.util.Map;

/**
 * 模块 06：颜色标签与行内着色
 *
 * <p>演示：注册全局颜色标签、在台词里用 {标签}内容{-end} 行内着色、解析各种色值写法、
 * 去掉行内标记取纯文本。用于让不同角色 / 情绪的台词有不同颜色。</p>
 */
public final class ColorTagExample {

   public static void demo() {
      // ---- 1. 注册全局颜色标签（色值支持 #RRGGBB / 0xRRGGBB / 十进制）----
      SubtitleAPI.registerColorTag("hero", "#FFD700");
      SubtitleAPI.registerColorTag("villain", 0xFFFF1493);   // ARGB 整数
      SubtitleAPI.registerColorTag("system", "0x00FFCC");

      // ---- 2. 查询标签色值 ----
      Integer heroColor = SubtitleAPI.colorTag("hero");
      System.out.println("hero 色值: " + Integer.toHexString(heroColor == null ? 0 : heroColor));
      Map<String, Integer> all = SubtitleAPI.colorTags();
      System.out.println("全部标签: " + all.keySet());

      // ---- 3. 在台词里用行内着色 ----
      // 渲染时 {hero}...{-end} 之间的文字会用 hero 标签的颜色
      String line = "{hero}勇者啊{-end}，你终于来了。{villain}我等这一天很久了。{-end}";
      SubtitleAPI.triggerFromSrtString("my_dialogue", "color_demo",
         "1\n00:00:00,000 --> 00:00:04,000\n" + line + "\n");

      // ---- 4. 解析任意色值写法为 ARGB（带 0xFF alpha）----
      int c1 = SubtitleAPI.parseColor("#1E90FF");
      int c2 = SubtitleAPI.parseColor("0x1E90FF");
      int c3 = SubtitleAPI.parseColor("16711680");   // 十进制
      System.out.println("解析结果一致: " + (c1 == c2 && c2 == c3));

      // ---- 5. 去掉行内标记取纯文本（用于比较 / 导出）----
      String plain = SubtitleAPI.stripInlineColors(line);
      System.out.println("纯文本: " + plain);   // 勇者啊，你终于来了。我等这一天很久了。
   }
}
