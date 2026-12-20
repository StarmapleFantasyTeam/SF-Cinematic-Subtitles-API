package sfmod.cinematic_subtitles.client;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import sfmod.cinematic_subtitles.screen.CinemaScreen;
import sfmod.cinematic_subtitles.screen.ScreenProvider;
import sfmod.cinematic_subtitles.screen.ScreenStage;

/**
 * v1.0.2：Unbound 摄像机画面桥（可选依赖，纯反射，不编译依赖 unbound）。
 *
 * <p>Unbound（{@code unbound}，1.20.1 Forge）的 HUD 有七种"画面"（{@code HudLayout.Mode}）：
 * WALK / BOSS / SHIP / FLIGHT / OBSERVE / MOMENT / SCREEN。桥接后每种画面成为一块
 * <b>全屏主画面幕布</b>（id 形如 {@code unbound:flight}），于是字幕可以直接用
 * {@code screen_bind:["unbound:moment"]} 之类只在对应画面上显示——
 * 例如 BOSS 系统层字幕不在行走画面出现、运镜时刻字幕只在 MOMENT 画面出现。</p>
 *
 * <p><b>零编译依赖</b>：Forge / unbound 的类全部经反射探测（{@code ModList} /
 * {@code FMLEnvironment.dist} / {@code HudLayout.mode()}），本类保持纯 Java，
 * 可脱离 MC 编译与自检；探测失败一律静默降级（不影响字幕渲染）。</p>
 */
public final class UnboundScreens {
   public static final String MODID = "unbound";
   private static volatile Method modeMethod;
   private static volatile boolean environmentChecked = false;
   private static volatile boolean environmentUsable = false;

   private UnboundScreens() {
   }

   /** 客户端启动时调用：安装了 unbound 则注册幕布提供者。 */
   public static void init() {
      if (!environmentOk() || !modLoaded(MODID)) {
         return;
      }
      try {
         Class<?> hudLayout = Class.forName("me.moltea.unbound.client.hud.HudLayout");
         modeMethod = hudLayout.getMethod("mode");
      } catch (Throwable t) {
         // unbound 版本变化导致入口缺失：静默降级
         modeMethod = null;
         return;
      }
      ScreenStage.registerProvider(new UnboundProvider());
   }

   /** 反射探测客户端环境（等价 FMLEnvironment.dist == CLIENT，纯 Java 无 Forge 编译依赖）。 */
   private static boolean environmentOk() {
      if (!environmentChecked) {
         try {
            Class<?> env = Class.forName("net.minecraftforge.fml.loading.FMLEnvironment");
            Object dist = env.getField("dist").get(null);
            Class<?> distClass = Class.forName("net.minecraftforge.api.distmarker.Dist");
            environmentUsable = "CLIENT".equals(String.valueOf(dist))
               || distClass.getField("CLIENT").get(null).equals(dist);
         } catch (Throwable t) {
            // 非 Forge 环境（自检等）：跳过 unbound 桥
            environmentUsable = false;
         }
         environmentChecked = true;
      }
      return environmentUsable;
   }

   /** 反射探测 mod 是否已加载（等价 ModList.isLoaded，纯 Java 无 Forge 编译依赖）。 */
   private static boolean modLoaded(String modid) {
      try {
         Class<?> modList = Class.forName("net.minecraftforge.fml.ModList");
         Object list = modList.getMethod("get").invoke(null);
         return (Boolean) list.getClass().getMethod("isLoaded", String.class).invoke(list, modid);
      } catch (Throwable t) {
         return false;
      }
   }

   /** @return 当前 unbound 画面名（小写，如 flight）；不可用返回 null。 */
   public static String currentMode() {
      Method method = modeMethod;
      if (method == null) {
         return null;
      }
      try {
         Object mode = method.invoke(null);
         return mode == null ? null : mode.toString().toLowerCase(java.util.Locale.ROOT);
      } catch (Throwable ignored) {
         return null;
      }
   }

   /** 幕布提供者：把 unbound 当前画面映射成一块全屏主画面幕布。 */
   private static final class UnboundProvider implements ScreenProvider {
      @Override
      public List<CinemaScreen> snapshot() {
         String mode = UnboundScreens.currentMode();
         if (mode == null || mode.isBlank()) {
            return List.of();
         }
         List<CinemaScreen> screens = new ArrayList<>(1);
         screens.add(CinemaScreen.fullscreen(MODID + ":" + mode));
         return screens;
      }
   }
}
