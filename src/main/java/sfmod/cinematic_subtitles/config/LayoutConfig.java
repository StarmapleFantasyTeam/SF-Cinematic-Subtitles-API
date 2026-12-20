package sfmod.cinematic_subtitles.config;

public class LayoutConfig {
   private LayoutMode mode = LayoutMode.HORIZONTAL;
   private Anchor anchor = Anchor.BOTTOM_CENTER;
   private int offsetX = 0;
   private int offsetY = 0;
   private int lineSpacing = 8;
   private int charSpacing = 0;

   public LayoutMode getMode() {
      return this.mode;
   }

   public void setMode(LayoutMode mode) {
      this.mode = mode;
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

   public int getLineSpacing() {
      return this.lineSpacing;
   }

   public void setLineSpacing(int lineSpacing) {
      this.lineSpacing = lineSpacing;
   }

   public int getCharSpacing() {
      return this.charSpacing;
   }

   public void setCharSpacing(int charSpacing) {
      this.charSpacing = charSpacing;
   }

   public boolean isVertical() {
      return this.mode == LayoutMode.VERTICAL_LEFT || this.mode == LayoutMode.VERTICAL_RIGHT;
   }

   public LayoutConfig copy() {
      LayoutConfig c = new LayoutConfig();
      c.mode = this.mode;
      c.anchor = this.anchor;
      c.offsetX = this.offsetX;
      c.offsetY = this.offsetY;
      c.lineSpacing = this.lineSpacing;
      c.charSpacing = this.charSpacing;
      return c;
   }
}
