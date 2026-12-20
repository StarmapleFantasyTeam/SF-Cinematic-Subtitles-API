package sfmod.cinematic_subtitles.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import sfmod.cinematic_subtitles.subtitle.SubtitleText;
import sfmod.cinematic_subtitles.text.LangTagExpander;

public final class ClientText {
   private ClientText() {
   }

   /** v0.2.6：查原版语言文件；供 {@link LangTagExpander} 注入使用。 */
   public static String translate(String key) {
      return I18n.get(key, new Object[0]);
   }

   /**
    * 渲染层唯一的文本解析入口。v0.2.6：先展开 {@code {lang:键名}}，再交给渲染层做
    * 换行解码 / 行内着色解析。整句是本地化键（translatable）时同样展开一次，
    * 这样语言文件里的文本也能写 {@code {lang:}} / {@code {#色值}} 等标记。
    */
   public static String resolve(SubtitleText text) {
      if (text == null) {
         return "";
      } else if (!text.isTranslatable()) {
         return LangTagExpander.expand(text.getLiteral(), ClientText::translate);
      } else {
         String key = text.getTranslationKey();
         return key.isEmpty() ? "" : LangTagExpander.expand(ClientText.translate(key), ClientText::translate);
      }
   }

   public static String currentLanguage() {
      try {
         return Minecraft.getInstance().getLanguageManager().getSelected();
      } catch (Exception var1) {
         return "en_us";
      }
   }
}
