import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import sfmod.cinematic_subtitles.config.GroupRoot;
import sfmod.cinematic_subtitles.config.SubtitleFormat;
import sfmod.cinematic_subtitles.config.SubtitleLibraryScanner;
import sfmod.cinematic_subtitles.parser.JsonTableParser;
import sfmod.cinematic_subtitles.parser.LrcParser;
import sfmod.cinematic_subtitles.parser.SrtParser;
import sfmod.cinematic_subtitles.parser.SfstParser;
import sfmod.cinematic_subtitles.subtitle.SubtitleEntry;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary;
import sfmod.cinematic_subtitles.subtitle.SubtitleLibrary.PreferenceSource;
import sfmod.cinematic_subtitles.subtitle.SubtitleTable;
import sfmod.cinematic_subtitles.text.InlineColorParser;
import sfmod.cinematic_subtitles.text.LangTagExpander;
import sfmod.cinematic_subtitles.text.TextEscapes;

/**
 * v0.2.6 自检：{lang:键名} 本地化展开、LRC 行尾结束时间轴、JSON 的 lang 字段、
 * 多格式共存的 SubtitleLibrary（优先级 / 回落 / 内嵌）、分组 root.json 扫描与端到端解析。
 *
 * 需要 Gson + slf4j + FMLPaths / CinematicSubtitles stub（与第 5 段相同的类路径）。
 */
public class LocalizationLibrarySelfTest {
   private static int passed = 0;
   private static int failed = 0;

   private static void check(String name, Object actual, Object expected) {
      boolean ok = actual == null ? expected == null : actual.equals(expected);
      if (ok) {
         passed++;
      } else {
         failed++;
         System.out.println("  [FAIL] " + name + " -> 实际=" + actual + " 期望=" + expected);
      }
   }

   private static void check(String name, boolean condition) {
      check(name, condition, true);
   }

   private static void checkNear(String name, double actual, double expected) {
      check(name + " (≈" + expected + ")", Math.abs(actual - expected) < 1e-6, true);
   }

   private static final Function<String, String> TR = k -> {
      switch (k) {
         case "greet": return "欢迎，旅人";
         case "line1": return "第一行翻译";
         case "line2": return "第二行 {#FFE082}带颜色{-end}";
         case "self": return "{lang:self}";
         case "nested": return "前缀 {lang:greet} 后缀";
         // 随附示例字幕使用的真实语言键（模拟 assets/.../lang/zh_cn.json）
         case "cinematic_subtitles.demo.greeting": return "欢迎来到霜原星，旅人。";
         case "cinematic_subtitles.demo.line1": return "第一行：由原版语言文件提供";
         case "cinematic_subtitles.demo.line2": return "第二行：翻译文本里也能写颜色标记";
         case "cinematic_subtitles.demo.line3": return "第三行：切换游戏语言即可看到不同文本";
         default: return null;
      }
   };

   public static void main(String[] args) throws Exception {
      Path resDir = Path.of(args[0]);
      Path subtitles = resDir.resolve("default_subtitles");

      System.out.println("=== 1. {lang:键名} 展开器 ===");
      langTags();

      System.out.println("=== 2. LRC 行尾 [结束时间轴] ===");
      lrcRange(subtitles);

      System.out.println("=== 3. JSON 的 lang 字段 / 纯本地化格式 ===");
      jsonLang(subtitles);

      System.out.println("=== 4. SubtitleFormat 枚举 ===");
      formatEnum();

      System.out.println("=== 5. SubtitleLibrary 优先级 / 回落 / 内嵌 ===");
      library();

      System.out.println("=== 6. root.json / 偏好文件 / 目录扫描 ===");
      scanner(resDir);

      System.out.println("=== 7. 端到端：共存分组按首选格式解析 ===");
      endToEnd(subtitles);

      System.out.println();
      System.out.println("结果: " + passed + " 通过 / " + failed + " 失败");
      if (failed > 0) {
         System.exit(1);
      }
   }

   // ---------------------------------------------------------------- 1

   private static void langTags() {
      check("基本展开", LangTagExpander.expand("你好 {lang:greet}！", TR), "你好 欢迎，旅人！");
      check("多个标记", LangTagExpander.expand("{lang:greet}/{lang:line1}", TR), "欢迎，旅人/第一行翻译");
      check("别名 lang=", LangTagExpander.expand("{lang=greet}", TR), "欢迎，旅人");
      check("别名 translate:", LangTagExpander.expand("{translate:greet}", TR), "欢迎，旅人");
      check("别名 i18n:", LangTagExpander.expand("{i18n:greet}", TR), "欢迎，旅人");
      check("别名 tr:", LangTagExpander.expand("{tr:greet}", TR), "欢迎，旅人");
      check("键名两侧空白", LangTagExpander.expand("{ lang: greet }", TR), "欢迎，旅人");
      check("大小写前缀", LangTagExpander.expand("{LANG:greet}", TR), "欢迎，旅人");
      check("转义花括号不展开", LangTagExpander.expand("{{lang:greet}}", TR), "{{lang:greet}}");
      check("标记与转义混用", LangTagExpander.expand("{{a}}{lang:greet}{{b}}", TR), "{{a}}欢迎，旅人{{b}}");

      // 展开结果里的其它标记保持原样，交给后续解析器
      String withColor = LangTagExpander.expand("{lang:line2}", TR);
      check("翻译结果保留颜色标记", withColor, "第二行 {#FFE082}带颜色{-end}");
      check("翻译结果再 stripMarkers", InlineColorParser.stripMarkers(withColor), "第二行 带颜色");
      check("翻译结果里的换行", LangTagExpander.expand("{lang:line1}\\n下一行", TR), "第一行翻译\\n下一行");
      check("翻译结果里的 img 标记", LangTagExpander.expand("{lang:line1}{img:file:a.png|w=20}", TR),
         "第一行翻译{img:file:a.png|w=20}");

      // 只扫描一轮：自引用不死循环
      check("自引用不递归", LangTagExpander.expand("{lang:self}", TR), "{lang:self}");
      check("翻译结果里的 lang 标记不再展开", LangTagExpander.expand("{lang:nested}", TR), "前缀 {lang:greet} 后缀");
      check("翻译器返回 null 退化为键名", LangTagExpander.expand("{lang:missing}", TR), "missing");
      check("无翻译器退化为键名", LangTagExpander.expand("{lang:greet}", null), "greet");
      check("普通花括号原样", LangTagExpander.expand("{unknown}文字", TR), "{unknown}文字");
      check("空原文", LangTagExpander.expand("", TR), "");
      check("null 原文", LangTagExpander.expand(null, TR), null);

      check("hasLangTags 真", LangTagExpander.hasLangTags("a{lang:x}b"), true);
      check("hasLangTags 假", LangTagExpander.hasLangTags("a{#FFF}b"), false);
      check("hasLangTags 转义", LangTagExpander.hasLangTags("{{lang:x}}"), false);
      check("isLangToken", LangTagExpander.isLangToken("lang:abc"), true);
      check("isLangToken 否", LangTagExpander.isLangToken("#FF0000"), false);
      check("langKey", LangTagExpander.langKey("lang:abc"), "abc");

      // 静态默认翻译器（渲染层 / credits / 导出层用无参 expand）
      LangTagExpander.setDefaultTranslator(TR);
      check("无参 expand 用默认翻译器", LangTagExpander.expand("{lang:greet}"), "欢迎，旅人");
      check("defaultTranslator 可读取", LangTagExpander.defaultTranslator() == TR, true);

      // 与换行解码 + 行内着色的完整顺序
      String raw = "{lang:line1}\\n{#FFE082}{lang:greet}{-end}";
      String expanded = LangTagExpander.expand(raw);
      String decoded = TextEscapes.decodeNewlines(expanded);
      check("展开后换行解码", decoded.contains("\n"), true);
      check("展开后 stripMarkers 纯文本", InlineColorParser.stripMarkers(expanded), "第一行翻译\\n欢迎，旅人");

      // 导出 SRT 时也要展开
      SubtitleTable table = SubtitleTable.builder().id("lang_export").type("normal")
         .add(0.0, 2.0, "{lang:greet}")
         .build();
      check("toSrt 展开 lang 标签", table.toSrt().contains("欢迎，旅人"), true);
      check("toSrt 不留 lang 标签", table.toSrt().contains("{lang:"), false);

      SubtitleTable translatable = SubtitleTable.builder().id("trans_export").type("normal")
         .addTranslation(0.0, "greet")
         .build();
      check("toSrt 翻译整句 translatable", translatable.toSrt().contains("欢迎，旅人"), true);
   }

   // ---------------------------------------------------------------- 2

   private static void lrcRange(Path dir) throws Exception {
      // 带结束时间轴：精确区间
      SubtitleTable t1 = LrcParser.parse("t1", "normal",
         "[00:01.00]第一句[00:04.50]\n[00:06.00]第二句[00:09.25]");
      List<SubtitleEntry> e1 = t1.primaryEntries();
      check("区间：两条", e1.size(), 2);
      checkNear("区间：第 1 条 start", e1.get(0).getStart(), 1.0);
      checkNear("区间：第 1 条 end", e1.get(0).getEnd(), 4.5);
      check("区间：第 1 条文本", e1.get(0).getText().raw(), "第一句");
      checkNear("区间：第 2 条 start", e1.get(1).getStart(), 6.0);
      checkNear("区间：第 2 条 end", e1.get(1).getEnd(), 9.25);
      check("区间：第 2 条文本", e1.get(1).getText().raw(), "第二句");

      // 不带结束时间轴：LRC 默认，持续到下一行开始
      SubtitleTable t2 = LrcParser.parse("t2", "normal",
         "[00:01.00]A\n[00:06.22]B\n[00:12.44]C");
      List<SubtitleEntry> e2 = t2.primaryEntries();
      check("默认：三条", e2.size(), 3);
      checkNear("默认：A end = B start", e2.get(0).getEnd(), 6.22);
      checkNear("默认：B end = C start", e2.get(1).getEnd(), 12.44);
      checkNear("默认：末条 +3s", e2.get(2).getEnd(), 15.44);

      // 混合：一句有区间、一句没有
      SubtitleTable t3 = LrcParser.parse("t3", "normal",
         "[00:01.00]A[00:03.00]\n[00:05.00]B\n[00:10.00]C");
      List<SubtitleEntry> e3 = t3.primaryEntries();
      checkNear("混合：A 用显式结束", e3.get(0).getEnd(), 3.0);
      checkNear("混合：B 持续到 C", e3.get(1).getEnd(), 10.0);
      checkNear("混合：C 末条 +3s", e3.get(2).getEnd(), 13.0);

      // 多个开始时间戳 + 一个结束戳：同一句在两个时刻显示，统一结束
      SubtitleTable t4 = LrcParser.parse("t4", "normal",
         "[00:02.00][00:05.00]重复歌词[00:08.00]");
      List<SubtitleEntry> e4 = t4.primaryEntries();
      check("多开始戳：两条", e4.size(), 2);
      checkNear("多开始戳：第 1 条 start", e4.get(0).getStart(), 2.0);
      checkNear("多开始戳：第 2 条 start", e4.get(1).getStart(), 5.0);
      checkNear("多开始戳：统一 end", e4.get(0).getEnd(), 8.0);
      checkNear("多开始戳：统一 end(2)", e4.get(1).getEnd(), 8.0);
      check("多开始戳：文本", e4.get(0).getText().raw(), "重复歌词");

      // 行首多时间戳（旧 LRC 写法）不应被误判成结束戳
      SubtitleTable t5 = LrcParser.parse("t5", "normal", "[00:01.00][00:04.00]旧写法歌词");
      check("旧写法仍解析为两个开始点", t5.primaryEntries().size(), 2);
      checkNear("旧写法第 1 条 end = 第 2 条 start", t5.primaryEntries().get(0).getEnd(), 4.0);

      // 结束时间早于开始 → clamp
      SubtitleTable t6 = LrcParser.parse("t6", "normal", "[00:10.00]倒挂[00:05.00]");
      checkNear("倒挂区间 clamp 到 start", t6.primaryEntries().get(0).getEnd(), 10.0);

      // LRC 的第三段是小数（[MM:SS.xx]），冒号与点都按分数位解析
      SubtitleTable t7 = LrcParser.parse("t7", "normal", "[01:02.03]文本[01:05.07]");
      checkNear("分秒百分秒 start", t7.primaryEntries().get(0).getStart(), 62.03);
      checkNear("分秒百分秒 end", t7.primaryEntries().get(0).getEnd(), 65.07);

      // 元数据与空行忽略
      SubtitleTable t8 = LrcParser.parse("t8", "normal",
         "[ti:标题]\n[ar:作者]\n[offset:0]\n[00:01.00]A[00:02.00]\n\n[00:31.10]");
      check("元数据不产生条目", t8.primaryEntries().size(), 1);
      checkNear("空结束行不影响区间", t8.primaryEntries().get(0).getEnd(), 2.0);

      // 真实示例文件：旧 demo_lyric.lrc 不带结束戳，行为不变
      String oldLrc = Files.readString(dir.resolve("demo_lyric.lrc"), StandardCharsets.UTF_8);
      SubtitleTable t9 = LrcParser.parse("demo_lyric", "normal", oldLrc);
      check("旧 lrc 仍为 5 条", t9.primaryEntries().size(), 5);
      checkNear("旧 lrc 第 1 条 end = 第 2 条 start", t9.primaryEntries().get(0).getEnd(), 6.22);

      // 新的带区间示例文件
      String newLrc = Files.readString(dir.resolve("demo_lrc_range.lrc"), StandardCharsets.UTF_8);
      SubtitleTable t10 = LrcParser.parse("demo_lrc_range", "normal", newLrc);
      List<SubtitleEntry> e10 = t10.primaryEntries();
      checkNear("示例：第 1 条显式结束", e10.get(0).getEnd(), 4.5);
      checkNear("示例：两条开始时间点的第 1 个", e10.stream()
         .filter(e -> e.getText().raw().contains("两个开始时间点")).findFirst().get().getStart(), 22.0);
   }

   // ---------------------------------------------------------------- 3

   private static void jsonLang(Path dir) throws Exception {
      String json = "{\n"
         + "  \"id\": \"j1\", \"type\": \"dialogue\",\n"
         + "  \"entries\": [\n"
         + "    { \"start\": 0, \"end\": 2, \"lang\": \"greet\" },\n"
         + "    { \"start\": 2, \"end\": 4, \"lang_key\": \"line1\" },\n"
         + "    { \"start\": 4, \"end\": 6, \"text\": { \"lang\": \"line2\" } },\n"
         + "    { \"start\": 6, \"end\": 8, \"text\": \"greet\", \"translatable\": true },\n"
         + "    { \"start\": 8, \"end\": 10, \"key\": \"old.key\" },\n"
         + "    { \"start\": 10, \"end\": 12, \"translation\": \"old.translation\" },\n"
         + "    { \"start\": 12, \"end\": 14, \"i18n\": \"old.i18n\" },\n"
         + "    { \"start\": 14, \"end\": 16, \"text\": \"普通正文 {lang:greet}\" }\n"
         + "  ]\n"
         + "}";
      SubtitleTable t = JsonTableParser.parse(json, "fallback");
      List<SubtitleEntry> e = t.primaryEntries();
      check("json lang：8 条", e.size(), 8);
      check("lang 字段 -> translatable", e.get(0).getText().isTranslatable(), true);
      check("lang 字段的键", e.get(0).getText().getTranslationKey(), "greet");
      check("lang_key 字段", e.get(1).getText().getTranslationKey(), "line1");
      check("text 对象 lang", e.get(2).getText().getTranslationKey(), "line2");
      check("text + translatable:true", e.get(3).getText().getTranslationKey(), "greet");
      check("旧 key 字段兼容", e.get(4).getText().getTranslationKey(), "old.key");
      check("旧 translation 字段兼容", e.get(5).getText().getTranslationKey(), "old.translation");
      check("旧 i18n 字段兼容", e.get(6).getText().getTranslationKey(), "old.i18n");
      check("普通 text 不是 translatable", e.get(7).getText().isTranslatable(), false);
      check("普通 text 里可写 {lang:}", e.get(7).getText().raw(), "普通正文 {lang:greet}");

      // 字符串条目（json 键值化 / 纯本地化格式）
      String strJson = "{\"id\":\"j2\",\"entries\":[\"greet\",\"line1\",\"line2\"]}";
      SubtitleTable t2 = JsonTableParser.parse(strJson, "j2");
      check("字符串条目 3 条", t2.primaryEntries().size(), 3);
      check("字符串条目 -> translatable", t2.primaryEntries().get(0).getText().isTranslatable(), true);
      checkNear("字符串条目 start=0", t2.primaryEntries().get(0).getStart(), 0.0);
      checkNear("字符串条目 start=3", t2.primaryEntries().get(1).getStart(), 3.0);
      checkNear("字符串条目 start=6", t2.primaryEntries().get(2).getStart(), 6.0);
      checkNear("字符串条目 end 补到下一句", t2.primaryEntries().get(0).getEnd(), 3.0);

      // 顶层 lang 数组（整表替换为本地化格式，无需 {lang:} 标签）
      String langJson = "{\"id\":\"j3\",\"type\":\"narrator\",\"lang\":[\"greet\",\"line1\",\"line2\"]}";
      SubtitleTable t3 = JsonTableParser.parse(langJson, "j3");
      check("顶层 lang 数组 3 条", t3.primaryEntries().size(), 3);
      check("顶层 lang 数组第 1 键", t3.primaryEntries().get(0).getText().getTranslationKey(), "greet");
      check("顶层 lang 数组 type", t3.getDefaultType(), "narrator");

      // tracks 里也可以放纯字符串数组
      String trackJson = "{\"id\":\"j4\",\"tracks\":{\"default\":[\"greet\",\"line1\"]}}";
      check("tracks 字符串数组", JsonTableParser.parse(trackJson, "j4").primaryEntries().size(), 2);

      // 真实示例文件
      String demoLang = Files.readString(dir.resolve("demo_lang.json"), StandardCharsets.UTF_8);
      SubtitleTable t4 = JsonTableParser.parse(demoLang, "demo_lang");
      check("demo_lang.json default 轨 5 条", t4.getTracks().get("default").size(), 5);
      check("demo_lang.json lang_only 轨 3 条", t4.getTracks().get("lang_only").size(), 3);
      check("demo_lang.json 首选 track 是 default", t4.primaryEntries().size(), 5);
      String demoKeys = Files.readString(dir.resolve("demo_lang_keys.json"), StandardCharsets.UTF_8);
      check("demo_lang_keys.json 3 条", JsonTableParser.parse(demoKeys, "x").primaryEntries().size(), 3);

      // 分组里的 intro.json（含 lang 字段 + text 对象 + {lang:} 标签）
      String intro = Files.readString(dir.resolve("demo_pack/intro.json"), StandardCharsets.UTF_8);
      SubtitleTable t5 = JsonTableParser.parse(intro, "intro");
      check("intro.json 3 条", t5.primaryEntries().size(), 3);
      check("intro.json 第 1 条 lang", t5.primaryEntries().get(0).getText().isTranslatable(), true);
      check("intro.json 第 2 条 lang", t5.primaryEntries().get(1).getText().isTranslatable(), true);
      check("intro.json 第 3 条含 {lang:}", t5.primaryEntries().get(2).getText().raw().contains("{lang:"), true);
   }

   // ---------------------------------------------------------------- 4

   private static void formatEnum() {
      check("from srt", SubtitleFormat.from("srt"), SubtitleFormat.SRT);
      check("from .SFST", SubtitleFormat.from(".SFST"), SubtitleFormat.SFST);
      check("from subrip 别名", SubtitleFormat.from("subrip"), SubtitleFormat.SRT);
      check("from kv 别名", SubtitleFormat.from("kv"), SubtitleFormat.JSON);
      check("from code 别名", SubtitleFormat.from("code"), SubtitleFormat.INLINE);
      check("from embedded 别名", SubtitleFormat.from("embedded"), SubtitleFormat.INLINE);
      check("from 未知返回 null", SubtitleFormat.from("avi"), null);
      check("from null", SubtitleFormat.from(null), null);
      check("fromOrDefault", SubtitleFormat.fromOrDefault("???", SubtitleFormat.LRC), SubtitleFormat.LRC);
      check("fromExtension", SubtitleFormat.fromExtension("lrc"), SubtitleFormat.LRC);
      check("fromFileName", SubtitleFormat.fromFileName("intro.srt"), SubtitleFormat.SRT);
      check("fromFileName 无扩展名", SubtitleFormat.fromFileName("intro"), null);
      check("SRT 是文件格式", SubtitleFormat.SRT.isFileFormat(), true);
      check("INLINE 不是文件格式", SubtitleFormat.INLINE.isFileFormat(), false);
      check("SRT 扩展名", SubtitleFormat.SRT.extension(), "srt");
      check("INLINE 无扩展名", SubtitleFormat.INLINE.extension(), "");
      check("回落顺序首项 srt", SubtitleFormat.FALLBACK_ORDER[0], SubtitleFormat.SRT);
      check("回落顺序含 inline", SubtitleFormat.FALLBACK_ORDER[4], SubtitleFormat.INLINE);
   }

   // ---------------------------------------------------------------- 5

   private static void library() {
      SubtitleLibrary.clear();
      check("初始内置默认 srt", SubtitleLibrary.preferredFormat("anything"), SubtitleFormat.SRT);

      String srt = "1\n00:00:01,000 --> 00:00:02,000\n[SRT]A\n";
      String sfst = "normal\n00:00:01 - 00:00:02\n[SFST]A\n";
      String lrc = "[00:01.00][LRC]A[00:02.00]\n";
      String js = "{\"entries\":[{\"start\":1,\"end\":2,\"text\":\"[JSON]A\"}]}";
      SubtitleLibrary.registerContent("pack/intro", SubtitleFormat.SRT, srt);
      SubtitleLibrary.registerContent("pack/intro", SubtitleFormat.SFST, sfst);
      SubtitleLibrary.registerContent("pack/intro", SubtitleFormat.LRC, lrc);
      SubtitleLibrary.registerContent("pack/intro", SubtitleFormat.JSON, js);
      check("4 种格式共存", SubtitleLibrary.availableFormats("pack/intro").size(), 4);
      check("含 srt", SubtitleLibrary.availableFormats("pack/intro").contains(SubtitleFormat.SRT), true);
      check("含 json", SubtitleLibrary.availableFormats("pack/intro").contains(SubtitleFormat.JSON), true);
      check("库里 1 条字幕", SubtitleLibrary.size(), 1);
      check("默认选 srt", SubtitleLibrary.resolve("pack/intro").format, SubtitleFormat.SRT);
      check("默认选中的内容是 srt", SubtitleLibrary.resolve("pack/intro").content, srt);
      check("没有回落", SubtitleLibrary.resolve("pack/intro").fromFallback, false);
      check("短名可解析", SubtitleLibrary.resolve("intro").format, SubtitleFormat.SRT);
      check("带扩展名引用可解析", SubtitleLibrary.resolve("intro.srt").format, SubtitleFormat.SRT);
      check("未知 id", SubtitleLibrary.resolve("nope"), null);

      // 逐条显式偏好：来源优先级
      SubtitleLibrary.setPreferred("pack/intro", PreferenceSource.GROUP_ROOT, SubtitleFormat.SFST);
      check("GROUP_ROOT 生效", SubtitleLibrary.resolve("pack/intro").format, SubtitleFormat.SFST);
      check("explicitSource = GROUP_ROOT", SubtitleLibrary.explicitSource("pack/intro"), PreferenceSource.GROUP_ROOT);
      SubtitleLibrary.setPreferred("pack/intro", PreferenceSource.RESOURCE_PACK, SubtitleFormat.LRC);
      check("RESOURCE_PACK 覆盖 GROUP_ROOT", SubtitleLibrary.resolve("pack/intro").format, SubtitleFormat.LRC);
      SubtitleLibrary.setPreferred("pack/intro", PreferenceSource.PLAYER, SubtitleFormat.JSON);
      check("PLAYER 覆盖 RESOURCE_PACK", SubtitleLibrary.resolve("pack/intro").format, SubtitleFormat.JSON);
      check("PLAYER 的内容", SubtitleLibrary.resolve("pack/intro").content, js);

      // 全局默认层的优先级
      SubtitleLibrary.clear();
      SubtitleLibrary.setDefaultFormat(PreferenceSource.API_GLOBAL, SubtitleFormat.LRC);
      check("API_GLOBAL 默认 lrc", SubtitleLibrary.preferredFormat("x"), SubtitleFormat.LRC);
      SubtitleLibrary.setDefaultFormat(PreferenceSource.GROUP_ROOT, SubtitleFormat.SFST);
      check("GROUP_ROOT 默认 > API_GLOBAL", SubtitleLibrary.preferredFormat("x"), SubtitleFormat.SFST);
      SubtitleLibrary.setDefaultFormat(PreferenceSource.RESOURCE_PACK, SubtitleFormat.JSON);
      check("RESOURCE_PACK 默认 > GROUP_ROOT", SubtitleLibrary.preferredFormat("x"), SubtitleFormat.JSON);
      SubtitleLibrary.setDefaultFormat(PreferenceSource.PLAYER, SubtitleFormat.SRT);
      check("PLAYER 默认最高", SubtitleLibrary.preferredFormat("x"), SubtitleFormat.SRT);
      // 显式偏好优先于任何默认
      SubtitleLibrary.setPreferred("x", PreferenceSource.GROUP_ROOT, SubtitleFormat.LRC);
      check("显式偏好 > 全局默认", SubtitleLibrary.preferredFormat("x"), SubtitleFormat.LRC);
      SubtitleLibrary.clearSource(PreferenceSource.PLAYER);
      check("清 PLAYER 层后回落 RESOURCE_PACK", SubtitleLibrary.preferredFormat("y"), SubtitleFormat.JSON);

      // 首选格式缺失 -> 回落
      SubtitleLibrary.clear();
      SubtitleLibrary.registerContent("only", SubtitleFormat.SFST, "sfst content");
      SubtitleLibrary.registerContent("only", SubtitleFormat.LRC, "lrc content");
      SubtitleLibrary.setPreferred("only", PreferenceSource.PLAYER, SubtitleFormat.JSON);
      SubtitleLibrary.Resolution r = SubtitleLibrary.resolve("only");
      check("首选 json 不存在 -> 回落 srt/sfst", r.format, SubtitleFormat.SFST);
      check("回落标记", r.fromFallback, true);
      check("回落内容是 sfst", r.content, "sfst content");

      // 代码内嵌（INLINE）
      SubtitleLibrary.clear();
      SubtitleTable embeddedTable = SubtitleTable.builder().id("code").type("normal")
         .add(0.0, 2.0, "来自代码").build();
      SubtitleLibrary.registerEmbedded("code_only", embeddedTable);
      check("内嵌变体存在", SubtitleLibrary.availableFormats("code_only"), Set.of(SubtitleFormat.INLINE));
      SubtitleLibrary.Resolution er = SubtitleLibrary.resolve("code_only");
      check("内嵌回落选中 inline", er.format, SubtitleFormat.INLINE);
      check("内嵌表可取回", er.embeddedTable == embeddedTable, true);
      check("内嵌回落标记", er.fromFallback, true);

      // 文件与内嵌共存，明确指定 inline 时优先内嵌
      SubtitleLibrary.registerContent("code_only", SubtitleFormat.SRT, "file content");
      SubtitleLibrary.setPreferred("code_only", PreferenceSource.PLAYER, SubtitleFormat.INLINE);
      check("显式 inline 优先", SubtitleLibrary.resolve("code_only").embeddedTable == embeddedTable, true);

      // clearFileVariants 保留内嵌
      SubtitleLibrary.clearFileVariants();
      check("清文件变体后内嵌仍在", SubtitleLibrary.availableFormats("code_only").contains(SubtitleFormat.INLINE), true);
      check("清文件变体后文件没了", SubtitleLibrary.availableFormats("code_only").contains(SubtitleFormat.SRT), false);
      SubtitleLibrary.removeEmbedded("code_only");
      check("移除内嵌后无变体", SubtitleLibrary.resolve("code_only"), null);

      // snapshot
      SubtitleLibrary.clear();
      SubtitleLibrary.registerContent("b/one", SubtitleFormat.SRT, "1");
      SubtitleLibrary.registerContent("a/two", SubtitleFormat.LRC, "2");
      List<SubtitleLibrary.Entry> snap = SubtitleLibrary.snapshot();
      check("snapshot 数量", snap.size(), 2);
      check("snapshot 按 id 排序", snap.get(0).id, "a/two");
      check("snapshot 含格式", snap.get(1).formats.contains(SubtitleFormat.SRT), true);
   }

   // ---------------------------------------------------------------- 6

   private static void scanner(Path resDir) throws Exception {
      // root.json 解析
      GroupRoot root = SubtitleLibraryScanner.parseGroupRoot(
         "{\"default_format\":\"lrc\",\"type\":\"narrator\",\"preferred\":{\"intro\":\"sfst\",\"bad\":\"???\"}}");
      check("root default_format", root.getDefaultFormat(), SubtitleFormat.LRC);
      check("root type", root.getType(), "narrator");
      check("root preferred intro", root.getPreferred().get("intro"), SubtitleFormat.SFST);
      check("root 忽略非法格式", root.getPreferred().containsKey("bad"), false);
      GroupRoot emptyRoot = SubtitleLibraryScanner.parseGroupRoot("{}");
      check("空 root 的 default 为 null", emptyRoot.getDefaultFormat(), null);

      // 偏好文件解析
      SubtitleLibraryScanner.PreferenceFile pf = SubtitleLibraryScanner.parsePreferenceFile(
         "{\"default_format\":\"json\",\"preferred\":{\"a/one\":\"sfst\"},\"groups\":{\"pack\":\"lrc\"}}");
      check("prefs default", pf.defaultFormat, SubtitleFormat.JSON);
      check("prefs preferred", pf.preferred.get("a/one"), SubtitleFormat.SFST);
      check("prefs groups", pf.groups.get("pack"), SubtitleFormat.LRC);
      check("非法 json 返回 null", SubtitleLibraryScanner.parsePreferenceFile("not json"), null);

      // 真实资源文件
      String realRoot = Files.readString(resDir.resolve("default_subtitles/demo_pack/root.json"), StandardCharsets.UTF_8);
      GroupRoot real = SubtitleLibraryScanner.parseGroupRoot(realRoot);
      check("真实 root.json 默认 srt", real.getDefaultFormat(), SubtitleFormat.SRT);
      check("真实 root.json type", real.getType(), "dialogue");
      String prefs = Files.readString(resDir.resolve("subtitle_preferences.json"), StandardCharsets.UTF_8);
      check("玩家模板不写 default_format", SubtitleLibraryScanner.parsePreferenceFile(prefs).defaultFormat, null);
      String packPrefs = Files.readString(resDir.resolve("subtitle_formats.json"), StandardCharsets.UTF_8);
      check("资源包示例含 preferred", SubtitleLibraryScanner.parsePreferenceFile(packPrefs)
         .preferred.get("demo_pack/intro"), SubtitleFormat.SRT);

      // 目录扫描：临时目录里造一个分组（4 种格式 + root.json）和一个平铺文件
      Path temp = Files.createTempDirectory("cs_lib_scan_");
      Path sub = temp.resolve("subtitles");
      Path group = sub.resolve("pack");
      Files.createDirectories(group);
      Files.writeString(group.resolve("root.json"),
         "{\"default_format\":\"srt\",\"type\":\"dialogue\",\"preferred\":{\"ending\":\"lrc\"}}");
      Files.writeString(group.resolve("intro.srt"), "SRT-INTRO");
      Files.writeString(group.resolve("intro.sfst"), "SFST-INTRO");
      Files.writeString(group.resolve("intro.lrc"), "[00:01.00]LRC-INTRO[00:02.00]");
      Files.writeString(group.resolve("intro.json"), "{\"entries\":[{\"text\":\"JSON-INTRO\"}]}");
      Files.writeString(group.resolve("ending.srt"), "SRT-ENDING");
      Files.writeString(group.resolve("ending.lrc"), "[00:01.00]LRC-ENDING[00:02.00]");
      Files.writeString(sub.resolve("flat.srt"), "FLAT-SRT");
      Files.writeString(sub.resolve("flat.lrc"), "[00:01.00]FLAT-LRC");
      Files.writeString(sub.resolve("root.json"), "{\"default_format\":\"lrc\"}");
      Files.writeString(temp.resolve("subtitle_preferences.json"),
         "{\"preferred\":{\"pack/intro\":\"sfst\"}}");

      SubtitleLibrary.clear();
      int count = SubtitleLibraryScanner.scan(sub, temp);
      check("扫描到 3 条字幕", count, 3);
      check("分组 intro 4 格式", SubtitleLibrary.availableFormats("pack/intro").size(), 4);
      check("玩家偏好生效", SubtitleLibrary.preferredFormat("pack/intro"), SubtitleFormat.SFST);
      check("玩家偏好来源", SubtitleLibrary.explicitSource("pack/intro"), PreferenceSource.PLAYER);
      check("分组 preferred ending -> lrc", SubtitleLibrary.preferredFormat("pack/ending"), SubtitleFormat.LRC);
      check("分组默认 srt 应用到 intro", SubtitleLibraryScanner.typeFor("pack/intro"), "dialogue");
      check("根 root.json 默认 lrc 应用到平铺", SubtitleLibrary.preferredFormat("flat"), SubtitleFormat.LRC);
      check("平铺文件也注册了 lrc", SubtitleLibrary.availableFormats("flat").contains(SubtitleFormat.LRC), true);
      check("root.json 不是字幕", SubtitleLibrary.has("root"), false);

      // 资源包覆盖（含 groups 与 PLAYER 保护）
      SubtitleLibraryScanner.applyPreferenceFile(
         "{\"preferred\":{\"pack/intro\":\"json\",\"pack/ending\":\"srt\"},\"groups\":{\"pack\":\"lrc\"}}",
         PreferenceSource.RESOURCE_PACK);
      check("资源包逐条覆盖 intro 但玩家更优先", SubtitleLibrary.preferredFormat("pack/intro"), SubtitleFormat.SFST);
      check("资源包 groups 覆盖 ending", SubtitleLibrary.preferredFormat("pack/ending"), SubtitleFormat.LRC);
      // PLAYER 优先级最高，分组覆盖不应改它
      check("资源包 groups 不覆盖玩家", SubtitleLibrary.explicitSource("pack/intro"), PreferenceSource.PLAYER);

      // 写回玩家偏好
      SubtitleLibraryScanner.writePlayerPreference(temp, "flat", SubtitleFormat.SRT);
      check("写回后 flat 首选 srt", SubtitleLibrary.preferredFormat("flat"), SubtitleFormat.SRT);
      check("写回文件含 srt", Files.readString(temp.resolve("subtitle_preferences.json")).contains("\"srt\""), true);
      check("重新解析写回文件", SubtitleLibraryScanner.parsePreferenceFile(
         Files.readString(temp.resolve("subtitle_preferences.json"))).preferred.get("flat"), SubtitleFormat.SRT);

      // clean
      SubtitleLibrary.clear();
   }

   // ---------------------------------------------------------------- 7

   private static void endToEnd(Path dir) throws Exception {
      // 直接把随附的 demo_pack 当成一个分组扫描
      Path temp = Files.createTempDirectory("cs_e2e_");
      Path sub = temp.resolve("subtitles");
      Path group = sub.resolve("demo_pack");
      Files.createDirectories(group);
      for (String name : new String[]{"root.json", "intro.srt", "intro.sfst", "intro.lrc", "intro.json"}) {
         Files.copy(dir.resolve("demo_pack/" + name), group.resolve(name));
      }
      SubtitleLibrary.clear();
      SubtitleLibraryScanner.scan(sub, temp);
      check("端到端：注册 intro", SubtitleLibrary.has("demo_pack/intro"), true);
      check("端到端：4 格式共存", SubtitleLibrary.availableFormats("demo_pack/intro").size(), 4);
      check("端到端：默认 srt", SubtitleLibrary.preferredFormat("demo_pack/intro"), SubtitleFormat.SRT);

      // 按当前首选格式解析成表
      for (SubtitleFormat format : new SubtitleFormat[]{
         SubtitleFormat.SRT, SubtitleFormat.SFST, SubtitleFormat.LRC, SubtitleFormat.JSON}) {
         SubtitleLibrary.setPreferred("demo_pack/intro", PreferenceSource.PLAYER, format);
         SubtitleLibrary.Resolution r = SubtitleLibrary.resolve("demo_pack/intro");
         check("端到端：首选 " + format.key() + " 选中同一格式", r.format, format);
         SubtitleTable table = parseLikeClient(r);
         check("端到端：" + format.key() + " 解析出 3 条", table.primaryEntries().size(), 3);
         String joined = String.join("|", table.primaryEntries().stream()
            .map(e -> e.getText().raw()).toList());
         check("端到端：" + format.key() + " 内容带格式标识", joined.contains(format.key().toUpperCase()), true);
      }

      // LRC 那份用了行尾结束时间轴
      SubtitleLibrary.setPreferred("demo_pack/intro", PreferenceSource.PLAYER, SubtitleFormat.LRC);
      SubtitleTable lrcTable = parseLikeClient(SubtitleLibrary.resolve("demo_pack/intro"));
      checkNear("端到端：LRC 第 1 条显式结束", lrcTable.primaryEntries().get(0).getEnd(), 3.5);

      // {lang:} 示例字幕
      String sfst = Files.readString(dir.resolve("demo_lang.sfst"), StandardCharsets.UTF_8);
      SubtitleTable langTable = SfstParser.parse("demo_lang", "dialogue", sfst);
      check("demo_lang.sfst 3 块", langTable.primaryEntries().size(), 3);
      check("含 lang 标签", langTable.primaryEntries().get(0).getText().raw().contains("{lang:"), true);
      String expanded = LangTagExpander.expand(langTable.primaryEntries().get(0).getText().raw());
      check("展开后不再是标记", expanded.contains("{lang:"), false);
      check("展开后是中文文本", expanded.contains("欢迎"), true);

      // SRT / SFST 旧格式仍可独立解析（回归）
      check("SRT 回归", SrtParser.parse("x", "normal", "1\n00:00:01,000 --> 00:00:02,000\nA\n")
         .primaryEntries().size(), 1);
      check("SFST 回归", SfstParser.parse("x", "normal", "normal\n00:00:01 - 00:00:02\nA\n")
         .primaryEntries().size(), 1);

      SubtitleLibrary.clear();
   }

   /** 复刻 client 层 SubtitleLibraryLoader.parse 的分派逻辑（不含 MC 依赖）。 */
   private static SubtitleTable parseLikeClient(SubtitleLibrary.Resolution r) {
      switch (r.format) {
         case SRT:
            return SrtParser.parse(r.id, "dialogue", "default", r.content);
         case SFST:
            return SfstParser.parse(r.id, "dialogue", "default", r.content);
         case LRC:
            return LrcParser.parse(r.id, "dialogue", "default", r.content);
         case JSON:
            return JsonTableParser.parse(r.content, r.id);
         default:
            throw new IllegalArgumentException("unexpected format " + r.format);
      }
   }
}
