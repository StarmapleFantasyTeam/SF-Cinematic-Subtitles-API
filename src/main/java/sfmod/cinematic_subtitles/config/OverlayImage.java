package sfmod.cinematic_subtitles.config;

public class OverlayImage {
   private String path = "";
   private Anchor anchor = Anchor.CENTER;
   private int offsetX = 0;
   private int offsetY = 0;
   private int width = 0;
   private int height = 0;
   private boolean followScroll = false;
   private String entryAnimation = "";
   private int entryDuration = 500;

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path == null ? "" : path;
   }

   public Anchor getAnchor() {
      return this.anchor;
   }

   public void setAnchor(Anchor anchor) {
      this.anchor = anchor;
   }

   public int getOffsetX() {
      return this.offsetX;
   }

   public void setOffsetX(int offsetX) {
      this.offsetX = offsetX;
   }

   public int getOffsetY() {
      return this.offsetY;
   }

   public void setOffsetY(int offsetY) {
      this.offsetY = offsetY;
   }

   public int getWidth() {
      return this.width;
   }

   public void setWidth(int width) {
      this.width = width;
   }

   public int getHeight() {
      return this.height;
   }

   public void setHeight(int height) {
      this.height = height;
   }

   public boolean isFollowScroll() {
      return this.followScroll;
   }

   public void setFollowScroll(boolean followScroll) {
      this.followScroll = followScroll;
   }

   public String getEntryAnimation() {
      return this.entryAnimation;
   }

   public void setEntryAnimation(String entryAnimation) {
      this.entryAnimation = entryAnimation == null ? "" : entryAnimation;
   }

   public int getEntryDuration() {
      return this.entryDuration;
   }

   public void setEntryDuration(int entryDuration) {
      this.entryDuration = entryDuration;
   }
}
