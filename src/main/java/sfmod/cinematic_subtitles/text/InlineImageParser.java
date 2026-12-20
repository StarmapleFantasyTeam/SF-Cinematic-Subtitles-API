package sfmod.cinematic_subtitles.text;

import java.util.Locale;
import sfmod.cinematic_subtitles.config.Anchor;
import sfmod.cinematic_subtitles.config.InlineImage;

/**
 * {@code {img:...}} 行内图片标记的解析器（纯 Java，不依赖 Minecraft / Forge）。
 *
 * <p>语法（与普通颜色标签一致，都用花括号包住，参数用 {@code |} 分隔）：</p>
 *
 * <pre>
 *   {img:file:logo.png}                         外部文件（相对 config/cinematic_subtitles/）
 *   {img:file:C:/cg/art/badge.png|w=20%|h=auto}
 *   {img:resource:cinematic_subtitles:textures/demo_badge.gif|w=120|h=68|fit=cover}
 *   {img:demo_badge.png|w=0.25|fit=contain|fps=12|alpha=0.9|gap=4}
 * </pre>
 *
 * <p>定位串前缀严格区分两种来源：</p>
 * <ul>
 *   <li>{@code file:} —— 只按外部文件路径查找（绝对路径，或相对
 *       {@code config/cinematic_subtitles/}、其 {@code images/} 子目录、游戏目录）；</li>
 *   <li>{@code resource:}（也可写 {@code res:}）—— 只按 MC 资源定位查找，
 *       {@code namespace:path} 或本 mod 的 {@code textures/} 简写；</li>
 *   <li>不写前缀 —— {@code AUTO}，先找外部文件，找不到再回落资源包（兼容 credits 旧配置）。</li>
 * </ul>
 *
 * <p>支持参数：{@code w/width}、{@code h/height}、{@code fit}、{@code fps}、
 * {@code alpha}、{@code gap}（图片左右留白，像素）、{@code align}、{@code x/y} 偏移、
 * {@code src/source}（也可在此显式指定来源）。宽高写法与 credits 一致：
 * {@code 120}（px）、{@code "20%"}（屏宽/屏高比例）、{@code 0.25}、{@code "25%h"}、{@code auto}。</p>
 *
 * <p>解析失败（空路径）返回 {@code null}，调用方会像未知标签一样静默吞掉该标记，
 * 不会把标记文本显示到屏幕上。</p>
 */
public final class InlineImageParser {
   public static final double DEFAULT_GAP = 2.0;

   private InlineImageParser() {
   }

   /** 一次解析结果：图片配置 + 左右留白。 */
   public static final class Parsed {
      public final InlineImage image;
      public final double gap;

      Parsed(InlineImage image, double gap) {
         this.image = image;
         this.gap = gap;
      }
   }

   /** token 是否是一个 {@code img:} 标记（大小写不敏感）。 */
   public static boolean isImageToken(String token) {
      return token != null && token.regionMatches(true, 0, "img:", 0, 4);
   }

   /**
    * @param body 去掉 {@code img:} 前缀后的内容，例如
    *             {@code "resource:cinematic_subtitles:textures/a.gif|w=120|fit=cover"}
    */
   public static Parsed parse(String body) {
      if (body == null || body.isBlank()) {
         return null;
      }
      String[] parts = body.split("\\|", -1);
      String locator = parts[0].trim();
      // 允许把定位串整体写进参数：{img:path=foo.png|src=resource}
      // 此时第一段含 '='，应作为参数解析而不是当作路径。
      boolean firstIsParam = locator.indexOf('=') >= 0;
      if (firstIsParam) {
         locator = "";
      }
      double gap = DEFAULT_GAP;
      String explicitPath = null;
      String explicitSource = null;

      InlineImage image = new InlineImage();
      for (int i = firstIsParam ? 0 : 1; i < parts.length; i++) {
         String param = parts[i].trim();
         if (param.isEmpty()) {
            continue;
         }
         int eq = param.indexOf('=');
         String key = (eq < 0 ? param : param.substring(0, eq)).trim().toLowerCase(Locale.ROOT);
         String value = eq < 0 ? "" : param.substring(eq + 1).trim();
         switch (key) {
            case "w": case "width":
               image.setWidth(value);
               break;
            case "h": case "height":
               image.setHeight(value);
               break;
            case "fit": case "mode":
               image.setFit(value);
               break;
            case "fps": case "frame_rate":
               image.setFps(parseDouble(value, 0.0));
               break;
            case "alpha": case "opacity":
               image.setAlpha((float)parseDouble(value, 1.0));
               break;
            case "gap": case "padding":
               gap = parseDouble(value, DEFAULT_GAP);
               break;
            case "align":
               image.setAlign(value);
               break;
            case "x": case "offset_x": case "dx":
               image.setOffsetX((int)parseDouble(value, 0.0));
               break;
            case "y": case "offset_y": case "dy":
               image.setOffsetY((int)parseDouble(value, 0.0));
               break;
            case "path": case "p":
               explicitPath = value;
               break;
            case "src": case "source": case "from":
               explicitSource = value;
               break;
            case "kf": case "keyframes": case "keys":
               // v0.2.5：紧凑关键帧 —— kf=0@0,20,0.6,-6,0;0.8@0,0,1,0,1;3@14
               image.setKeyframes(sfmod.cinematic_subtitles.config.KeyframeTrack.parseCompact(value));
               break;
            default:
               break;
         }
      }

      String path = locator;
      InlineImage.Source source = InlineImage.Source.AUTO;
      String lower = locator.toLowerCase(Locale.ROOT);
      if (lower.startsWith("file:")) {
         source = InlineImage.Source.FILE;
         path = locator.substring(5).trim();
      } else if (lower.startsWith("resource:")) {
         source = InlineImage.Source.RESOURCE;
         path = locator.substring(9).trim();
      } else if (lower.startsWith("res:")) {
         source = InlineImage.Source.RESOURCE;
         path = locator.substring(4).trim();
      } else if (lower.startsWith("assets:")) {
         source = InlineImage.Source.RESOURCE;
         path = locator.substring(7).trim();
      }

      if (explicitPath != null && !explicitPath.isBlank()) {
         path = explicitPath;
      }
      if (explicitSource != null) {
         InlineImage.Source parsed = InlineImage.Source.from(explicitSource, null);
         if (parsed != null) {
            source = parsed;
         } else {
            // 也允许 src=file:xxx 把定位串整体写在参数里
            String el = explicitSource.toLowerCase(Locale.ROOT);
            if (el.startsWith("file:")) {
               source = InlineImage.Source.FILE;
               path = explicitSource.substring(5).trim();
            } else if (el.startsWith("resource:") || el.startsWith("res:")) {
               source = InlineImage.Source.RESOURCE;
               path = explicitSource.substring(explicitSource.indexOf(':') + 1).trim();
            }
         }
      }

      if (path.isBlank()) {
         return null;
      }
      image.setPath(path);
      image.setSource(source);
      // 行内图片默认按「跟随文字」对齐，避免沿用 credits 的整行居中语义
      image.setAlign(image.getAlign() == null ? Anchor.CENTER : image.getAlign());
      return new Parsed(image, Math.max(0.0, gap));
   }

   private static double parseDouble(String raw, double fallback) {
      try {
         return Double.parseDouble(raw);
      } catch (NumberFormatException e) {
         return fallback;
      }
   }
}
