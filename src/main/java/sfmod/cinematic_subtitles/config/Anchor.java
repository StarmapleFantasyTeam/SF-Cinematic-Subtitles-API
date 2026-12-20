package sfmod.cinematic_subtitles.config;

public enum Anchor {
   TOP_LEFT,
   TOP_CENTER,
   TOP_RIGHT,
   CENTER,
   CENTER_LEFT,
   CENTER_RIGHT,
   BOTTOM_LEFT,
   BOTTOM_CENTER,
   BOTTOM_RIGHT;

   public static Anchor from(String raw, Anchor fallback) {
      if (raw == null) {
         return fallback;
      } else {
         String key = raw.trim().toLowerCase();
         switch (key) {
            case "top_left":
            case "left_top":
               return TOP_LEFT;
            case "top_center":
            case "top":
            case "center_top":
               return TOP_CENTER;
            case "top_right":
            case "right_top":
               return TOP_RIGHT;
            case "center":
            case "center_center":
            case "middle":
               return CENTER;
            case "center_left":
            case "left_center":
            case "left":
               return CENTER_LEFT;
            case "center_right":
            case "right_center":
            case "right":
               return CENTER_RIGHT;
            case "bottom_left":
            case "left_bottom":
               return BOTTOM_LEFT;
            case "bottom_center":
            case "bottom":
            case "center_bottom":
               return BOTTOM_CENTER;
            case "bottom_right":
            case "right_bottom":
               return BOTTOM_RIGHT;
            default:
               return fallback;
         }
      }
   }

   public boolean isLeft() {
      return this == TOP_LEFT || this == CENTER_LEFT || this == BOTTOM_LEFT;
   }

   public boolean isRight() {
      return this == TOP_RIGHT || this == CENTER_RIGHT || this == BOTTOM_RIGHT;
   }

   public boolean isTop() {
      return this == TOP_LEFT || this == TOP_CENTER || this == TOP_RIGHT;
   }

   public boolean isBottom() {
      return this == BOTTOM_LEFT || this == BOTTOM_CENTER || this == BOTTOM_RIGHT;
   }
}
