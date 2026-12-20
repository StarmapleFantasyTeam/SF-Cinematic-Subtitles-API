package sfmod.cinematic_subtitles.animation;

public final class RenderParams {
   public float alpha = 1.0F;
   public float offsetX = 0.0F;
   public float offsetY = 0.0F;
   public float scale = 1.0F;
   public float rotationDeg = 0.0F;
   public int colorOverride = 0;
   public int visibleChars = Integer.MAX_VALUE;
   public float dissolve = 0.0F;
   public float glowMultiplier = 1.0F;
   /** v1.0.1：模糊强度 0..1（0 = 清晰）。blur_in / blur_fade_out 写入，渲染层据此做多次错位采样。 */
   public float blur = 0.0F;
   /** v1.0.1：模糊半径（像素），0 = 用默认。 */
   public float blurRadius = 0.0F;
   public long seed = 0L;

   public RenderParams reset() {
      this.alpha = 1.0F;
      this.offsetX = 0.0F;
      this.offsetY = 0.0F;
      this.scale = 1.0F;
      this.rotationDeg = 0.0F;
      this.colorOverride = 0;
      this.visibleChars = Integer.MAX_VALUE;
      this.dissolve = 0.0F;
      this.glowMultiplier = 1.0F;
      this.blur = 0.0F;
      this.blurRadius = 0.0F;
      this.seed = 0L;
      return this;
   }

   public void merge(RenderParams other) {
      if (other != null) {
         this.alpha = this.alpha * other.alpha;
         this.offsetX = this.offsetX + other.offsetX;
         this.offsetY = this.offsetY + other.offsetY;
         this.scale = this.scale * other.scale;
         this.rotationDeg = this.rotationDeg + other.rotationDeg;
         this.visibleChars = Math.min(this.visibleChars, other.visibleChars);
         this.dissolve = Math.max(this.dissolve, other.dissolve);
         this.glowMultiplier = this.glowMultiplier * other.glowMultiplier;
         // 模糊取较强者，半径取较大者（与 dissolve 同语义：任一动画要求模糊即生效）
         this.blur = Math.max(this.blur, other.blur);
         this.blurRadius = Math.max(this.blurRadius, other.blurRadius);
         if (other.colorOverride != 0) {
            this.colorOverride = other.colorOverride;
         }

         this.seed = this.seed ^ other.seed;
      }
   }

   public RenderParams copy() {
      RenderParams p = new RenderParams();
      p.alpha = this.alpha;
      p.offsetX = this.offsetX;
      p.offsetY = this.offsetY;
      p.scale = this.scale;
      p.rotationDeg = this.rotationDeg;
      p.colorOverride = this.colorOverride;
      p.visibleChars = this.visibleChars;
      p.dissolve = this.dissolve;
      p.glowMultiplier = this.glowMultiplier;
      p.blur = this.blur;
      p.blurRadius = this.blurRadius;
      p.seed = this.seed;
      return p;
   }
}
