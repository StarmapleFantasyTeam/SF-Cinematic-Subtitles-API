package sfmod.cinematic_subtitles.render;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * GIF 动图解码与帧时间轴。
 *
 * <p>v0.2.3 新增。Minecraft 只会把资源包里的静态 PNG 当纹理，不认识 GIF，
 * 所以这里用 JDK 自带的 {@code ImageIO} 把 GIF 逐帧解码、按 disposal 方式合成为
 * 完整的 {@link BufferedImage} 序列，再由 {@link ImageTexture} 逐帧注册成 MC 纹理。</p>
 *
 * <p>同时支持静态图片：传入非 GIF 字节时返回单帧结果，这样渲染侧只需要一条路径。</p>
 *
 * <p>纯 Java 实现（只依赖 JDK 的 ImageIO / Java2D），不依赖 Minecraft / Forge，可独立自检。</p>
 */
public final class GifFrames {
   /** GIF 帧延迟为 0 时，浏览器普遍按 100ms 处理。 */
   public static final int DEFAULT_DELAY_MS = 100;

   private GifFrames() {
   }

   /** 按魔数判断是否为 GIF。 */
   public static boolean isGif(byte[] data) {
      if (data == null || data.length < 6) {
         return false;
      }
      return (data[0] == 'G' && data[1] == 'I' && data[2] == 'F')
         && (data[3] == '8')
         && ((data[4] == '7' || data[4] == '9'))
         && (data[5] == 'a');
   }

   public static final class Result {
      /** 已按 disposal 合成好的完整帧（均为逻辑屏幕尺寸、TYPE_INT_ARGB）。 */
      public final List<BufferedImage> frames;
      /** 每帧显示时长（毫秒）。 */
      public final int[] delaysMs;
      public final int width;
      public final int height;
      public final long totalMs;

      Result(List<BufferedImage> frames, int[] delaysMs, int width, int height, long totalMs) {
         this.frames = frames;
         this.delaysMs = delaysMs;
         this.width = width;
         this.height = height;
         this.totalMs = totalMs;
      }

      public boolean isAnimated() {
         return this.frames.size() > 1;
      }

      public int frameCount() {
         return this.frames.size();
      }
   }

   /** 解码任意图片字节：GIF 逐帧合成，其它格式交给 ImageIO 读成单帧。 */
   public static Result decode(byte[] data) throws IOException {
      if (data == null || data.length == 0) {
         throw new IOException("Empty image data");
      }
      if (!isGif(data)) {
         BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
         if (img == null) {
            throw new IOException("Unsupported image format");
         }
         return single(img);
      }
      return decodeGif(data);
   }

   public static Result single(BufferedImage img) {
      BufferedImage argb = toArgb(img);
      List<BufferedImage> frames = List.of(argb);
      int[] delays = new int[]{DEFAULT_DELAY_MS};
      return new Result(frames, delays, argb.getWidth(), argb.getHeight(), DEFAULT_DELAY_MS);
   }

   private static Result decodeGif(byte[] data) throws IOException {
      Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
      if (!readers.hasNext()) {
         throw new IOException("No GIF ImageReader available");
      }
      ImageReader reader = readers.next();
      try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
         reader.setInput(iis, false);
         int count = reader.getNumImages(true);
         if (count <= 0) {
            throw new IOException("GIF contains no frames");
         }

         int screenW = 0;
         int screenH = 0;
         try {
            IIOMetadata streamMeta = reader.getStreamMetadata();
            Node root = streamMeta.getAsTree("javax_imageio_gif_stream_1.0");
            screenW = Integer.parseInt(attr(root, "LogicalScreenDescriptor", "logicalScreenWidth", "0"));
            screenH = Integer.parseInt(attr(root, "LogicalScreenDescriptor", "logicalScreenHeight", "0"));
         } catch (Exception ignored) {
            // 某些 GIF 没有流元数据，回退到首帧尺寸
         }
         if (screenW <= 0) {
            screenW = reader.getWidth(0);
         }
         if (screenH <= 0) {
            screenH = reader.getHeight(0);
         }
         screenW = Math.max(1, screenW);
         screenH = Math.max(1, screenH);

         BufferedImage master = new BufferedImage(screenW, screenH, BufferedImage.TYPE_INT_ARGB);
         Graphics2D g = master.createGraphics();
         g.setComposite(AlphaComposite.SrcOver);

         List<BufferedImage> frames = new ArrayList<>(count);
         int[] delays = new int[count];
         BufferedImage restore = null;
         int prevDisposal = 0;
         int prevX = 0;
         int prevY = 0;
         int prevW = screenW;
         int prevH = screenH;

         for (int i = 0; i < count; i++) {
            FrameMeta meta = readFrameMeta(reader, i, screenW, screenH);

            // 先应用上一帧的 disposal
            if (i > 0) {
               if (prevDisposal == 2) { // restoreToBackgroundColor
                  clearRect(g, prevX, prevY, prevW, prevH);
               } else if (prevDisposal == 3 && restore != null) { // restoreToPrevious
                  g.setComposite(AlphaComposite.Src);
                  g.drawImage(restore, 0, 0, null);
                  g.setComposite(AlphaComposite.SrcOver);
               }
            }
            // 当前帧若是 restoreToPrevious，先保存「绘制本帧之前」的画面
            if (meta.disposal == 3) {
               restore = copy(master);
            }

            ImageReadParam param = reader.getDefaultReadParam();
            BufferedImage frame = reader.read(i, param);
            // JDK 的 GIF reader 通常返回逻辑屏幕尺寸；少数文件返回帧子矩形，此时按元数据偏移贴回
            int dx = frame.getWidth() == screenW && frame.getHeight() == screenH ? 0 : meta.left;
            int dy = frame.getWidth() == screenW && frame.getHeight() == screenH ? 0 : meta.top;
            g.drawImage(frame, dx, dy, null);

            frames.add(copy(master));
            int delay = meta.delayUnits > 0 ? meta.delayUnits * 10 : DEFAULT_DELAY_MS;
            delays[i] = Math.max(10, delay);

            prevDisposal = meta.disposal;
            prevX = dx;
            prevY = dy;
            prevW = frame.getWidth();
            prevH = frame.getHeight();
         }

         g.dispose();
         long total = 0L;
         for (int d : delays) {
            total += d;
         }
         return new Result(frames, delays, screenW, screenH, total);
      } finally {
         reader.dispose();
      }
   }

   private static final class FrameMeta {
      int left;
      int top;
      int delayUnits;
      int disposal;
   }

   private static FrameMeta readFrameMeta(ImageReader reader, int index, int screenW, int screenH) {
      FrameMeta m = new FrameMeta();
      m.delayUnits = 10;
      try {
         IIOMetadata meta = reader.getImageMetadata(index);
         Node root = meta.getAsTree("javax_imageio_gif_image_1.0");
         m.left = parseInt(attr(root, "ImageDescriptor", "imageLeftPosition", "0"), 0);
         m.top = parseInt(attr(root, "ImageDescriptor", "imageTopPosition", "0"), 0);
         m.delayUnits = parseInt(attr(root, "GraphicControlExtension", "delayTime", "10"), 10);
         String disposal = attr(root, "GraphicControlExtension", "disposalMethod", "none");
         switch (disposal) {
            case "restoreToBackgroundColor": m.disposal = 2; break;
            case "restoreToPrevious": m.disposal = 3; break;
            case "doNotDispose": m.disposal = 1; break;
            case "none": default: m.disposal = 0; break;
         }
      } catch (Exception ignored) {
         // 元数据缺失时按「不处理 disposal、100ms」播放
      }
      m.left = Math.max(0, Math.min(screenW - 1, m.left));
      m.top = Math.max(0, Math.min(screenH - 1, m.top));
      return m;
   }

   private static String attr(Node root, String tag, String name, String fallback) {
      if (!(root instanceof Element)) {
         return fallback;
      }
      NodeList list = ((Element)root).getElementsByTagName(tag);
      if (list.getLength() == 0) {
         return fallback;
      }
      Node n = list.item(0).getAttributes().getNamedItem(name);
      return n == null ? fallback : n.getNodeValue();
   }

   private static int parseInt(String raw, int fallback) {
      try {
         return Integer.parseInt(raw.trim());
      } catch (Exception e) {
         return fallback;
      }
   }

   private static void clearRect(Graphics2D g, int x, int y, int w, int h) {
      g.setComposite(AlphaComposite.Src);
      g.setColor(new Color(0, 0, 0, 0));
      g.fillRect(x, y, w, h);
      g.setComposite(AlphaComposite.SrcOver);
   }

   private static BufferedImage copy(BufferedImage src) {
      BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = out.createGraphics();
      g.setComposite(AlphaComposite.Src);
      g.drawImage(src, 0, 0, null);
      g.dispose();
      return out;
   }

   private static BufferedImage toArgb(BufferedImage src) {
      if (src.getType() == BufferedImage.TYPE_INT_ARGB) {
         return src;
      }
      BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = out.createGraphics();
      g.drawImage(src, 0, 0, null);
      g.dispose();
      return out;
   }

   /** 一帧循环的总时长（毫秒）。 */
   public static long totalMillis(int[] delaysMs) {
      if (delaysMs == null) {
         return 0L;
      }
      long total = 0L;
      for (int d : delaysMs) {
         total += Math.max(1, d);
      }
      return total;
   }

   /**
    * 按已播放时间取当前帧下标。
    *
    * @param delaysMs     每帧时长；null / 空 / 单帧都返回 0
    * @param elapsedSeconds 字幕已显示时间（秒）
    * @param fpsOverride  &gt; 0 时忽略 GIF 自带延迟，按固定帧率播放
    */
   public static int frameIndexAt(int[] delaysMs, double elapsedSeconds, double fpsOverride) {
      if (delaysMs == null || delaysMs.length <= 1) {
         return 0;
      }
      double t = Math.max(0.0, elapsedSeconds);
      int n = delaysMs.length;
      if (fpsOverride > 0.0) {
         return (int)Math.floor(t * fpsOverride) % n;
      }
      long total = totalMillis(delaysMs);
      if (total <= 0L) {
         return 0;
      }
      long ms = (long)(t * 1000.0) % total;
      long acc = 0L;
      for (int i = 0; i < n; i++) {
         acc += Math.max(1, delaysMs[i]);
         if (ms < acc) {
            return i;
         }
      }
      return n - 1;
   }
}
