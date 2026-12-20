package sfmod.cinematic_subtitles.render;

import java.util.function.Consumer;
import java.util.function.BooleanSupplier;

/**
 * v1.0.2：字体纹理平滑的「纯 Java 桥」——让 {@code SubtitleAPI.setFontSmoothing}
 * 不直接依赖 @OnlyIn(CLIENT) 的 {@link FontSmoothing}（专用服务器上调用也不会崩）。
 * 客户端启动时由 ClientSetup 安装真实实现；未安装时静默空操作。
 */
public final class FontSmoothingBridge {
   private FontSmoothingBridge() {
   }

   private static volatile BooleanSupplier state = () -> true;
   private static volatile Consumer<Boolean> setter = value -> {
   };

   /** 由客户端启动时安装（传 FontSmoothing 的读写钩子）。 */
   public static void install(BooleanSupplier enabledState, Consumer<Boolean> setEnabled) {
      state = enabledState == null ? () -> true : enabledState;
      setter = setEnabled == null ? value -> {
      } : setEnabled;
   }

   /** 当前字体纹理平滑开关状态（未安装客户端实现时默认 true）。 */
   public static boolean enabled() {
      return state.getAsBoolean();
   }

   /** 切换字体纹理平滑（未安装客户端实现时静默空操作）。 */
   public static void setEnabled(boolean value) {
      setter.accept(value);
   }
}
