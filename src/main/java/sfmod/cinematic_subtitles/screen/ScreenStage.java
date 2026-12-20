package sfmod.cinematic_subtitles.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * v1.0.2：虚拟幕布中枢 —— 注册、每帧活跃快照、白名单匹配与字幕类型绑定。
 *
 * <p><b>活跃快照</b>：宿主模组（CG 系统 / 多屏模组）在渲染前调用
 * {@link #setActive(List)} 声明"本帧哪些幕布在画面上、各占哪块区域"；渲染字幕时用
 * {@link #activeSnapshot()} 读取。快照带 TTL：超过 {@link #ACTIVE_TTL_MS} 未刷新即视为
 * 过期（宿主崩溃 / 忘记清除也不会让字幕永久卡在已消失的画面上）。</p>
 *
 * <p><b>匹配语义</b>：字幕绑定白名单（{@code bindTypeToScreen} / .sfst 的
 * {@code screen:"id"} / 样式 {@code screen_bind}）后：</p>
 * <ul>
 *   <li>白名单为空 / 含 {@code *}：不绑定 —— 全屏渲染（所有画面之上，只渲染一次）；</li>
 *   <li>白名单非空：只渲染在<b>当前活跃且在白名单内</b>的幕布上；全屏幕布按整屏渲染，
 *       画幅窗按窗内区域渲染并裁剪；一个都不匹配则整句不渲染。</li>
 * </ul>
 *
 * <p>纯 Java，线程安全（渲染线程读、宿主任意线程写）。</p>
 */
public final class ScreenStage {
   /** 活跃快照有效期（毫秒）。宿主至少每个客户端 tick 刷新一次即不会过期。 */
   public static final long ACTIVE_TTL_MS = 600L;
   /** 通配符：白名单含 {@code *} 等价于不绑定（全屏）。 */
   public static final String ANY = "*";

   private static final Map<String, CinemaScreen> DECLARED = new LinkedHashMap<>();
   private static final List<ScreenProvider> PROVIDERS = new CopyOnWriteArrayList<>();
   private static volatile List<CinemaScreen> active = Collections.emptyList();
   private static volatile long activeAt = 0L;

   private ScreenStage() {
   }

   // ------------------------------------------------------------------
   // 注册（已知幕布，供展示与校验）
   // ------------------------------------------------------------------

   /** 注册一块已知幕布（供 {@code /subtitles screens} 列出与白名单校验提示）。 */
   public static void declare(CinemaScreen screen) {
      if (screen != null && !screen.getId().isBlank()) {
         DECLARED.put(screen.getId().toLowerCase(), screen);
      }
   }

   /** 注册一块全屏主画面幕布。 */
   public static void declare(String id) {
      declare(CinemaScreen.fullscreen(id));
   }

   /** 注销已知幕布。 */
   public static void undeclare(String id) {
      if (id != null) {
         DECLARED.remove(id.trim().toLowerCase());
      }
   }

   /** @return 已知幕布 id 列表（按声明顺序）。 */
   public static List<String> declaredIds() {
      return Collections.unmodifiableList(new ArrayList<>(DECLARED.keySet()));
   }

   public static boolean isDeclared(String id) {
      return id != null && DECLARED.containsKey(id.trim().toLowerCase());
   }

   // ------------------------------------------------------------------
   // 提供者 SPI
   // ------------------------------------------------------------------

   /** 注册第三方幕布提供者（每帧并入活跃快照）。 */
   public static void registerProvider(ScreenProvider provider) {
      if (provider != null) {
         PROVIDERS.add(provider);
      }
   }

   /** 注销第三方幕布提供者。 */
   public static void unregisterProvider(ScreenProvider provider) {
      if (provider != null) {
         PROVIDERS.remove(provider);
      }
   }

   public static List<ScreenProvider> providers() {
      return Collections.unmodifiableList(new ArrayList<>(PROVIDERS));
   }

   // ------------------------------------------------------------------
   // 活跃快照（宿主每帧声明）
   // ------------------------------------------------------------------

   /**
    * 声明本帧活跃幕布（覆盖上一帧快照）。宿主每帧调用；
    * 幕布按 order 升序渲染，字幕作为覆盖层叠在所有底层画幅之上。
    */
   public static void setActive(List<CinemaScreen> screens) {
      if (screens == null || screens.isEmpty()) {
         active = Collections.emptyList();
      } else {
         List<CinemaScreen> copy = new ArrayList<>(screens);
         copy.sort(Comparator.comparingInt(CinemaScreen::getOrder));
         active = Collections.unmodifiableList(copy);
      }
      activeAt = System.currentTimeMillis();
      for (CinemaScreen screen : active) {
         declare(screen);
      }
   }

   /** 声明本帧活跃幕布（便捷重载）。 */
   public static void setActive(CinemaScreen... screens) {
      List<CinemaScreen> list = new ArrayList<>();
      Collections.addAll(list, screens);
      setActive(list);
   }

   /** 清空活跃快照（宿主演出结束 / 幕布关闭时调用）。 */
   public static void clearActive() {
      active = Collections.emptyList();
      activeAt = System.currentTimeMillis();
   }

   /**
    * @return 当帧活跃幕布（含 provider 快照，按 order 升序）；
    * 快照过期或从未声明时返回空列表 —— 绑定幕布的字幕一律不渲染。
    */
   public static List<CinemaScreen> activeSnapshot() {
      List<CinemaScreen> snapshot = new ArrayList<>(active);
      if (System.currentTimeMillis() - activeAt > ACTIVE_TTL_MS) {
         snapshot.clear();
      }
      for (ScreenProvider provider : PROVIDERS) {
         try {
            List<CinemaScreen> provided = provider.snapshot();
            if (provided != null) {
               snapshot.addAll(provided);
               for (CinemaScreen screen : provided) {
                  declare(screen);
               }
            }
         } catch (Throwable ignored) {
            // 第三方 provider 异常不能拖垮字幕渲染
         }
      }
      if (snapshot.size() > 1) {
         snapshot.sort(Comparator.comparingInt(CinemaScreen::getOrder));
      }
      return snapshot;
   }

   /** @return 快照是否有效（宿主在 TTL 内刷新过）。 */
   public static boolean hasActiveSnapshot() {
      return System.currentTimeMillis() - activeAt <= ACTIVE_TTL_MS && !active.isEmpty();
   }

   // ------------------------------------------------------------------
   // 白名单匹配
   // ------------------------------------------------------------------

   /**
    * 匹配白名单。
    *
    * @param whitelist 幕布白名单（null / 空 / 仅 {@code *} = 未绑定）
    * @return 未绑定返回 {@code null}（全屏渲染一次）；
    *         绑定但当前无匹配幕布返回空列表（不渲染）；
    *         绑定且匹配返回按 order 升序的幕布列表（逐幕布渲染）。
    */
   public static List<CinemaScreen> match(List<String> whitelist) {
      if (whitelist == null || whitelist.isEmpty()) {
         return null;
      }
      boolean any = false;
      List<String> wanted = new ArrayList<>();
      for (String id : whitelist) {
         if (id == null) {
            continue;
         }
         String trimmed = id.trim();
         if (trimmed.isEmpty()) {
            continue;
         }
         if (ANY.equalsIgnoreCase(trimmed)) {
            any = true;
            break;
         }
         wanted.add(trimmed.toLowerCase());
      }
      if (any || wanted.isEmpty()) {
         return null;
      }
      List<CinemaScreen> matched = new ArrayList<>();
      for (CinemaScreen screen : activeSnapshot()) {
         if (wanted.contains(screen.getId().toLowerCase())) {
            matched.add(screen);
         }
      }
      return matched;
   }

   /** @return 白名单是否"未绑定"（全屏语义）。 */
   public static boolean isUnbound(List<String> whitelist) {
      return match(whitelist) == null;
   }

   // ------------------------------------------------------------------
   // 字幕类型绑定（bindTypeToScreen）
   // ------------------------------------------------------------------

   /**
    * 把字幕类型绑定到幕布白名单（etbw2 分镜表约定的 {@code bindTypeToScreen}）。
    * 修改 {@code SubtitleTypeRegistry} 中该类型配置的白名单；传 null / 空数组解除绑定。
    *
    * @param type   字幕类型名（如 {@code sys}）
    * @param screens 幕布 id 白名单（可变参数，如 {@code "plot4_harbinger_fp"}）
    * @return 是否修改成功（类型未注册返回 false）
    */
   public static boolean bindTypeToScreen(String type, String... screens) {
      sfmod.cinematic_subtitles.config.SubtitleStyleConfig config =
         sfmod.cinematic_subtitles.config.SubtitleTypeRegistry.get(type);
      if (config == null) {
         return false;
      }
      List<String> whitelist = new ArrayList<>();
      if (screens != null) {
         for (String screen : screens) {
            if (screen != null && !screen.isBlank()) {
               whitelist.add(screen.trim());
            }
         }
      }
      config.setScreenBind(whitelist);
      return true;
   }

   /** 查询字幕类型当前绑定的幕布白名单（未绑定返回空列表；类型未注册返回 null）。 */
   public static List<String> boundScreens(String type) {
      sfmod.cinematic_subtitles.config.SubtitleStyleConfig config =
         sfmod.cinematic_subtitles.config.SubtitleTypeRegistry.get(type);
      return config == null ? null : config.getScreenBind();
   }

   // ------------------------------------------------------------------
   // 测试 / 热重载
   // ------------------------------------------------------------------

   /** 清空全部状态（自检 / 资源重载）。 */
   public static void reset() {
      DECLARED.clear();
      PROVIDERS.clear();
      active = Collections.emptyList();
      activeAt = 0L;
   }
}
