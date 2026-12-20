package sfmod.cinematic_subtitles.subtitle;

public final class SubtitleText {
   private final String literal;
   private final String translationKey;

   private SubtitleText(String literal, String translationKey) {
      this.literal = literal;
      this.translationKey = translationKey;
   }

   public static SubtitleText literal(String text) {
      return new SubtitleText(text == null ? "" : text, null);
   }

   public static SubtitleText translatable(String key) {
      return new SubtitleText(null, key == null ? "" : key);
   }

   public boolean isTranslatable() {
      return this.translationKey != null;
   }

   public String getLiteral() {
      return this.literal == null ? "" : this.literal;
   }

   public String getTranslationKey() {
      return this.translationKey == null ? "" : this.translationKey;
   }

   public String raw() {
      return this.isTranslatable() ? this.getTranslationKey() : this.getLiteral();
   }

   @Override
   public String toString() {
      return this.raw();
   }
}
