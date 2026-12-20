package sfmod.cinematic_subtitles.config;

public enum LayoutMode {
   HORIZONTAL,
   VERTICAL_LEFT,
   VERTICAL_RIGHT,
   SCROLL_UP;

   public static LayoutMode from(String raw, LayoutMode fallback) {
      if (raw == null) {
         return fallback;
      } else {
         String var2 = raw.trim().toLowerCase();
         switch (var2) {
            case "horizontal":
               return HORIZONTAL;
            case "vertical_left":
               return VERTICAL_LEFT;
            case "vertical_right":
               return VERTICAL_RIGHT;
            case "scroll_up":
               return SCROLL_UP;
            default:
               return fallback;
         }
      }
   }
}
