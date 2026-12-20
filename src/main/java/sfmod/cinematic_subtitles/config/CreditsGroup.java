package sfmod.cinematic_subtitles.config;

import java.util.ArrayList;
import java.util.List;

/**
 * 一个片尾字幕分组（标题 + 若干正文段）。
 *
 * <p>v0.2.3：新增与 {@link #members} 一一对应的 {@link #images} 平行列表，
 * 每条正文段都可以携带一张 {@link InlineImage}（可为 null）。保持 {@code members} 仍是
 * {@code List<String>}，因此远程加载 / 旧配置 / 调用方全部向后兼容。</p>
 */
public class CreditsGroup {
   private String title = "";
   private final List<String> members = new ArrayList<>();
   private final List<InlineImage> images = new ArrayList<>();
   private SubtitleStyleConfig bodyStyleOverride;

   public CreditsGroup() {
   }

   public CreditsGroup(String title, List<String> members) {
      this.title = title;
      if (members != null) {
         for (String m : members) {
            addMember(m, null);
         }
      }
   }

   public String getTitle() {
      return this.title;
   }

   public void setTitle(String title) {
      this.title = title == null ? "" : title;
   }

   public List<String> getMembers() {
      return this.members;
   }

   /** 与 members 等长的图片列表，元素可为 null。 */
   public List<InlineImage> getImages() {
      return this.images;
   }

   /** 追加一条正文段（无图片）。 */
   public void addMember(String text) {
      addMember(text, null);
   }

   /** 追加一条正文段并附上图片；图片可为 null。 */
   public void addMember(String text, InlineImage image) {
      this.members.add(text == null ? "" : text);
      this.images.add(image);
   }

   /** 保证 images 与 members 等长（供直接操作 getMembers() 的旧代码调用）。 */
   public void syncImages() {
      while (this.images.size() < this.members.size()) {
         this.images.add(null);
      }
      while (this.images.size() > this.members.size()) {
         this.images.remove(this.images.size() - 1);
      }
   }

   public SubtitleStyleConfig getBodyStyleOverride() {
      return this.bodyStyleOverride;
   }

   public void setBodyStyleOverride(SubtitleStyleConfig bodyStyleOverride) {
      this.bodyStyleOverride = bodyStyleOverride;
   }
}
