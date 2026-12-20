package sfmod.cinematic_subtitles_examples;

import sfmod.cinematic_subtitles.api.SubtitleAPI;
import sfmod.cinematic_subtitles.config.FontConfig;
import sfmod.cinematic_subtitles.config.FontSource;
import sfmod.cinematic_subtitles.config.SubtitleStyleConfig;

import java.nio.file.Path;
import java.util.List;

/**
 * 模块 01：样式注册与主题
 *
 * <p>演示如何：用 JSON 一行注册样式、用配置对象手工构建样式、基于已有样式模板扩展、
 * 以及把样式导出到配置文件。样式（style）决定字幕的颜色 / 字体 / 发光 / 布局等外观，
 * 是其它所有功能的基础。</p>
 */
public final class StyleAndThemeExample {

   /** 一个最小可用的样式 JSON。type 可省略（用注册时的 id 填充）。 */
   private static final String STYLE_JSON = "{"
      + "\"font\":{\"size\":20,\"color\":\"#FFFFFF\",\"glow\":true,\"glowColor\":\"#8A2BE2\",\"glowRadius\":4},"
      + "\"perLineDuration\":3000"
      + "}";

   public static void demo() throws Exception {
      // ---- 1. 用 JSON 文本注册一个全新样式（第三方最常用）----
      SubtitleAPI.registerStyle("my_dialogue", STYLE_JSON);
      System.out.println("已注册? " + SubtitleAPI.hasStyle("my_dialogue"));

      // ---- 2. 取出样式模板，基于它改造成自己的样式再注册 ----
      SubtitleStyleConfig style = SubtitleAPI.styleTemplate("lyric_cn");
      if (style != null) {
         style.setType("my_lyric");
         FontConfig font = style.getFont();
         font.setSize(26);
         font.setColor("#FFD700");
         font.setGlow(true);
         font.setGlowRadius(5);
         style.setFont(font);
         SubtitleAPI.registerStyle(style);   // 以配置对象注册
      }

      // ---- 3. 纯代码从零构建一个样式（不依赖 JSON）----
      SubtitleStyleConfig fresh = new SubtitleStyleConfig();
      fresh.setType("my_system");
      FontConfig fc = new FontConfig();
      fc.setSource(FontSource.BUILTIN);
      fc.setSize(18);
      fc.setColor("#00FFCC");
      fc.setShadow(true);
      fresh.setFont(fc);
      SubtitleAPI.registerStyle(fresh);

      // ---- 4. 查询与列出 ----
      SubtitleStyleConfig got = SubtitleAPI.getStyle("my_dialogue");
      if (got != null) {
         System.out.println("字体大小: " + got.getFont().getSize());
      }
      List<String> all = SubtitleAPI.registeredTypes();
      System.out.println("全部类型: " + all);

      // ---- 5. 导出样式到 config 目录（返回文件路径）----
      Path exported = SubtitleAPI.exportStyle("my_dialogue");
      System.out.println("导出到: " + exported);

      // ---- 6. 重载配置（会同步刷新图片缓存与字幕库）----
      int count = SubtitleAPI.reloadStyles();
      System.out.println("重载样式数: " + count);
   }
}
