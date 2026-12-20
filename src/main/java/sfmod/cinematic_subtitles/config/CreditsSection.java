package sfmod.cinematic_subtitles.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * v0.2.5：片尾字幕的「节」—— 可<b>多层嵌套</b>的子标题树，取代/并存于旧的
 * {@link CreditsGroup}（平铺的 标题+正文 列表）。
 *
 * <p>每节的 {@code items} 按书写顺序混合三种元素：</p>
 * <ul>
 *   <li>{@link String} —— 一条正文；</li>
 *   <li>{@link InlineImage} —— 一张参与正文流的图片（纯图片节 = 只放图片）；</li>
 *   <li>{@link CreditsSection} —— 嵌套子节（子标题可继续嵌套）。</li>
 * </ul>
 *
 * <p>因此纯文本节、纯图片节、图文混排节都允许；整份 credits 至少要有一条
 * 正文内容（文字或图片），由 {@link CreditsConfig#hasContent()} 校验。</p>
 *
 * <p>样式解析优先级：{@code style_override}（内联样式）&gt; {@code style}
 * （已注册样式名）&gt; 继承父节的正文样式（顶层则回落 credits 默认样式）。
 * 每一层子标题都可以独立指定样式。</p>
 *
 * <pre>
 * "sections": [
 *   { "title": "出品", "style_override": {...},
 *     "items": [ "星辰大海制作委员会", { "image": { "path": "...", "width": "18%" } } ] },
 *   { "title": "主创团队", "items": [
 *       "导演 · 林深",
 *       { "section": { "title": "配音组", "items": [ "主角 · 苏离" ] } }
 *   ] }
 * ]
 * </pre>
 *
 * <p>纯 Java 实现，不依赖 Minecraft / Forge。</p>
 */
public class CreditsSection {
   /** 本节标题（可空 = 无标题节）。 */
   private String title = "";
   /** 引用已注册样式名（渲染层通过回调在 SubtitleTypeRegistry 中解析）。 */
   private String styleName = "";
   /** 内联样式（优先级最高）。 */
   private SubtitleStyleConfig styleOverride;
   /** 混合元素列表：String | InlineImage | CreditsSection。 */
   private final List<Object> items = new ArrayList<>();

   public String getTitle() {
      return this.title;
   }

   public void setTitle(String title) {
      this.title = title == null ? "" : title;
   }

   public String getStyleName() {
      return this.styleName;
   }

   public void setStyleName(String styleName) {
      this.styleName = styleName == null ? "" : styleName;
   }

   public SubtitleStyleConfig getStyleOverride() {
      return this.styleOverride;
   }

   public void setStyleOverride(SubtitleStyleConfig styleOverride) {
      this.styleOverride = styleOverride;
   }

   public List<Object> getItems() {
      return Collections.unmodifiableList(this.items);
   }

   /** 追加一条正文（空文本会被忽略）。 */
   public void addText(String text) {
      if (text != null && !text.isEmpty()) {
         this.items.add(text);
      }
   }

   /** 追加一张图片。 */
   public void addImage(InlineImage image) {
      if (image != null) {
         this.items.add(image);
      }
   }

   /** 追加一个嵌套子节。 */
   public void addSection(CreditsSection child) {
      if (child != null) {
         this.items.add(child);
      }
   }

   /**
    * 解析本节自己的样式：内联样式 &gt; 注册样式名 &gt; {@code null}（回落继承）。
    */
   public SubtitleStyleConfig resolveStyle(Function<String, SubtitleStyleConfig> registry) {
      if (this.styleOverride != null) {
         return this.styleOverride;
      }
      if (!this.styleName.isBlank() && registry != null) {
         return registry.apply(this.styleName);
      }
      return null;
   }

   /** 本节（含嵌套子节）是否有可渲染内容。 */
   public boolean hasContent() {
      if (!this.title.isBlank()) {
         return true;
      }
      for (Object item : this.items) {
         if (item instanceof String && !((String)item).isBlank()) {
            return true;
         }
         if (item instanceof InlineImage && !((InlineImage)item).isBlank()) {
            return true;
         }
         if (item instanceof CreditsSection && ((CreditsSection)item).hasContent()) {
            return true;
         }
      }
      return false;
   }

   /** 统计本节（含嵌套）正文条数（文字与图片都算）。 */
   public int bodyCount() {
      int n = 0;
      for (Object item : this.items) {
         if (item instanceof String && !((String)item).isBlank()) {
            n++;
         } else if (item instanceof InlineImage && !((InlineImage)item).isBlank()) {
            n++;
         } else if (item instanceof CreditsSection) {
            n += ((CreditsSection)item).bodyCount();
         }
      }
      return n;
   }
}
