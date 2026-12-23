#!/usr/bin/env bash
# 独立验证全部功能：只编译纯 Java 核心类 + 最小 stub，不需要 Minecraft / Forge 依赖。
# 用法：bash verify/run.sh
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(dirname "$HERE")"
OUT="$HERE/out"
OUT2="$HERE/out2"
TOOLS="/root/.codebuddy/artifact/2f8a7d30-9c21-4f0b-1d6a-47dcb60a3000/tools"
GSON="$TOOLS/gson.jar"
SLF4J="$TOOLS/slf4j-api.jar"
J="$ROOT/src/main/java/sfmod/cinematic_subtitles"
RES="$ROOT/src/main/resources/assets/cinematic_subtitles"
rm -rf "$OUT" "$OUT2" && mkdir -p "$OUT" "$OUT2"

# 全部可脱离 MC 独立编译的纯 Java 类
PURE=(
  "$J/config/FontSource.java"
  "$J/config/FontConfig.java"
  "$J/config/ColorTagRegistry.java"
  "$J/config/Anchor.java"
  "$J/config/LayoutMode.java"
  "$J/config/LayoutConfig.java"
  "$J/config/AnimationConfig.java"
  "$J/config/SubtitleStyleConfig.java"
  "$J/config/SubtitleTypeRegistry.java"
  "$J/config/AnimationPreset.java"
  "$J/config/AnimationPresetRegistry.java"
  "$J/config/IdleAnimationConfig.java"
  "$J/config/InlineImage.java"
  "$J/config/CreditsConfig.java"
  "$J/config/CreditsGroup.java"
  "$J/config/CreditsSection.java"
  "$J/config/Easing.java"
  "$J/config/Keyframe.java"
  "$J/config/KeyframeTrack.java"
  "$J/config/ParticleConfig.java"
  "$J/config/GlowConfig.java"
  "$J/config/OverlayImage.java"
  "$J/config/DecorationEffect.java"
  "$J/config/DecorationRegistry.java"
  "$J/text/RichText.java"
  "$J/text/ImageAnchor.java"
  "$J/text/InlineImageParser.java"
  "$J/text/InlineColorParser.java"
  "$J/text/TextEscapes.java"
  "$J/text/SegmentationSplit.java"
  "$J/text/SegmentationReveal.java"
  "$J/text/LegacyFormat.java"
  "$J/text/LangTagExpander.java"
  "$J/animation/IdleAnimation.java"
  "$J/animation/RenderParams.java"
  "$J/animation/AnimationEnvelope.java"
  "$J/animation/DecorationMotion.java"
  "$J/animation/StyleComposer.java"
  "$J/render/GlowLayers.java"
  "$J/render/BlurField.java"
  "$J/render/ImageSizing.java"
  "$J/render/InlineImageLayout.java"
  "$J/render/LineGrouping.java"
  "$J/render/GifFrames.java"
  "$J/render/CreditsLayout.java"
  "$J/render/ParticleField.java"
  "$J/parser/SfstBlocks.java"
  "$J/screen/CinemaScreen.java"
  "$J/screen/ScreenProvider.java"
  "$J/screen/ScreenStage.java"
  "$J/fontfx/FontEffect.java"
  "$J/fontfx/FontEffectRegistry.java"
  "$J/fontfx/GlitchShiftFx.java"
  "$J/fontfx/PerCharFx.java"
  "$J/fontfx/ExtrudeFx.java"
  "$J/fontfx/BloomFx.java"
  "$J/fontfx/ShootingStarFx.java"
  "$J/client/UnboundScreens.java"
)

echo "--- 1/8 核心自检（色值 / 行内着色 / 换行 / .sfst）---"
javac -encoding UTF-8 -d "$OUT" "${PURE[@]}" \
  "$HERE/ColorFeatureSelfTest.java" "$HERE/FormatAndIdleSelfTest.java" "$HERE/InlineImageSelfTest.java"
java -cp "$OUT" ColorFeatureSelfTest

echo
echo "--- 2/8 行内图片 / 锚点变换 / 流布局 / 多样式分组（v0.2.4）---"
java -cp "$OUT" InlineImageSelfTest

echo
echo "--- 3/8 原版格式与常驻动画自检（{mc:} / 裸 § / 抖动 / 闪烁 / 炫光）---"
java -cp "$OUT" FormatAndIdleSelfTest

echo
echo "--- 4/8 集成自检（SfstParser -> SubtitleTable -> toSrt，使用最小 stub）---"
javac -encoding UTF-8 -d "$OUT2" \
  "$HERE/stubs/sfmod/cinematic_subtitles/CinematicSubtitles.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/config/CreditsConfig.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/config/StyleConfigLoader.java" \
  "$J/config/FontSource.java" \
  "$J/config/FontConfig.java" \
  "$J/config/ColorTagRegistry.java" \
  "$J/config/Anchor.java" \
  "$J/config/Easing.java" \
  "$J/config/Keyframe.java" \
  "$J/config/KeyframeTrack.java" \
  "$J/config/InlineImage.java" \
  "$J/text/RichText.java" \
  "$J/text/ImageAnchor.java" \
  "$J/text/InlineImageParser.java" \
  "$J/text/InlineColorParser.java" \
  "$J/text/TextEscapes.java" \
  "$J/text/LegacyFormat.java" \
  "$J/text/LangTagExpander.java" \
  "$J/parser/SfstBlocks.java" \
  "$J/parser/SfstParser.java" \
  "$J/subtitle/SubtitleText.java" \
  "$J/subtitle/SubtitleEntry.java" \
  "$J/subtitle/WorldHint.java" \
  "$J/subtitle/SubtitleTable.java" \
  "$HERE/IntegrationSelfTest.java"

java -cp "$OUT2" IntegrationSelfTest \
  "$RES/default_subtitles/demo_styles.sfst" \
  "$RES/default_subtitles/demo_mc_format.sfst" \
  "$RES/default_subtitles/demo_inline_images.sfst" \
  "$RES/default_subtitles/demo_cg.sfst"

echo
echo "--- 5/8 图片 / GIF / credits 流布局 / JSON 配置自检 ---"
if [ ! -f "$GSON" ] || [ ! -f "$SLF4J" ]; then
  echo "缺少自检依赖 $GSON / $SLF4J"; exit 1
fi
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "${PURE[@]}" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$HERE/ImageFeatureSelfTest.java"

java -Djava.awt.headless=true -cp "$OUT:$GSON:$SLF4J" ImageFeatureSelfTest \
  "$HERE/testdata/demo.gif" \
  "$RES/default_styles" \
  "$RES/textures/demo_badge.png"

echo
echo "--- 6/8 关键帧 / 粒子 / 发光 / credits 嵌套子标题（v0.2.5）---"
javac -encoding UTF-8 -cp "$OUT:$GSON:$SLF4J" -d "$OUT" "$HERE/KeyframeParticleSelfTest.java"
java -Djava.awt.headless=true -cp "$OUT:$GSON:$SLF4J" KeyframeParticleSelfTest "$RES"


echo
echo "--- 7/8 {lang:} 本地化 / 多格式共存 / 首选格式 / LRC 结束时间轴（v0.2.6）---"
OUT3="$HERE/out3"
rm -rf "$OUT3" && mkdir -p "$OUT3"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT3" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/CinematicSubtitles.java" \
  "${PURE[@]}" \
  "$J/config/SubtitleFormat.java" \
  "$J/config/GroupRoot.java" \
  "$J/config/SubtitleLibraryScanner.java" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/parser/SfstParser.java" "$J/parser/SrtParser.java" "$J/parser/LrcParser.java" "$J/parser/JsonTableParser.java" \
  "$J/subtitle/SubtitleText.java" "$J/subtitle/SubtitleEntry.java" "$J/subtitle/SubtitleTable.java" "$J/subtitle/SubtitleLibrary.java" \
  "$J/subtitle/WorldHint.java" \
  "$HERE/LocalizationLibrarySelfTest.java"
java -Djava.awt.headless=true -cp "$OUT3:$GSON:$SLF4J" LocalizationLibrarySelfTest "$RES"


echo
echo "--- 8/8 描边渐变发光 / old_glow / 动画窗口连续性（v0.2.7）---"
OUT4="$HERE/out4"
rm -rf "$OUT4" && mkdir -p "$OUT4"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT4" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/CinematicSubtitles.java" \
  "${PURE[@]}" \
  "$J/animation/SubtitleAnimation.java" "$J/animation/AnimationPhase.java" "$J/animation/PresetAnimations.java" \
  "$J/animation/AnimationRegistry.java" \
  "$J/subtitle/SubtitleText.java" "$J/subtitle/SubtitleEntry.java" \
  "$J/subtitle/WorldHint.java" \
  "$J/config/StyleConfigLoader.java" "$J/config/AnimationPresetLoader.java" "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$HERE/GlowFlickerSelfTest.java"
java -Djava.awt.headless=true -cp "$OUT4:$GSON:$SLF4J" GlowFlickerSelfTest

echo
echo "--- 9/10 全新 .sfst 对象块格式（v1.0.0）---"
OUT5="$HERE/out5"
rm -rf "$OUT5" && mkdir -p "$OUT5"
javac -encoding UTF-8 -d "$OUT5" \
  "$J/parser/SfstBlocks.java" \
  "$HERE/SfstV1SelfTest.java"
java -cp "$OUT5" SfstV1SelfTest "$ROOT/src/main/resources/assets/cinematic_subtitles/default_subtitles"

echo
echo "--- 10/10 样式/动画分离、继承、第三方注册与导出（v1.0.0）---"
OUT6="$HERE/out6"
rm -rf "$OUT6" && mkdir -p "$OUT6"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT6" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "${PURE[@]}" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$HERE/StyleAnimationSelfTest.java"
java -Djava.awt.headless=true -cp "$OUT6:$GSON:$SLF4J" StyleAnimationSelfTest

echo
echo "--- 11/11 模糊渐显/渐隐 + 独立装饰特效 + 配置函数（v1.0.1）---"
OUT7="$HERE/out7"
rm -rf "$OUT7" && mkdir -p "$OUT7"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT7" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "${PURE[@]}" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$J/animation/AnimationPhase.java" \
  "$J/animation/SubtitleAnimation.java" \
  "$J/animation/PresetAnimations.java" \
  "$J/subtitle/SubtitleText.java" \
  "$J/subtitle/SubtitleEntry.java" \
  "$J/subtitle/WorldHint.java" \
  "$HERE/V101SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT7:$GSON:$SLF4J" V101SelfTest

echo
echo "--- 12/13 虚拟幕布绑定 + 字体特效系统（v1.0.2）---"
OUT8="$HERE/out8"
rm -rf "$OUT8" && mkdir -p "$OUT8"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT8" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "${PURE[@]}" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$HERE/V102SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT8:$GSON:$SLF4J:$ROOT/src/main/resources" V102SelfTest

echo
echo "--- 13/13 字体三项：OTF 通路 / oversample 高清化 / 缺字回退链（v1.0.3）---"
OUT9="$HERE/out9"
rm -rf "$OUT9" && mkdir -p "$OUT9"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT9" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "${PURE[@]}" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$HERE/V103SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT9:$GSON:$SLF4J:$ROOT/src/main/resources" V103SelfTest

echo
echo "--- 14/14 fx 独立样式 / sfst 新参数 / credits 缩放装饰截断（v1.0.4）---"
OUT10="$HERE/out10"
rm -rf "$OUT10" && mkdir -p "$OUT10"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT10" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "${PURE[@]}" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$J/subtitle/SubtitleText.java" \
  "$J/subtitle/SubtitleEntry.java" \
  "$J/subtitle/WorldHint.java" \
  "$J/subtitle/SubtitleTable.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/CinematicSubtitles.java" \
  "$HERE/V104SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT10:$GSON:$SLF4J:$ROOT/src/main/resources" V104SelfTest

echo
echo "--- 15/15 世界空间投影字幕 / 遮挡擦除 / 标签替换 / 多style合并 / Credits时长方向（v1.1.0）---"
OUT11="$HERE/out11"
rm -rf "$OUT11" && mkdir -p "$OUT11"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT11" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/CinematicSubtitles.java" \
  "${PURE[@]}" \
  "$J/config/OverlayImage.java" \
  "$J/config/InlineImage.java" \
  "$J/config/AnimationConfig.java" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontEffect.java" \
  "$J/fontfx/FontEffectRegistry.java" \
  "$J/fontfx/ShootingStarFx.java" \
  "$J/fontfx/GlitchShiftFx.java" \
  "$J/fontfx/PerCharFx.java" \
  "$J/fontfx/ExtrudeFx.java" \
  "$J/fontfx/BloomFx.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/text/InlineImageParser.java" \
  "$J/subtitle/SubtitleText.java" \
  "$J/subtitle/SubtitleEntry.java" \
  "$J/subtitle/WorldHint.java" \
  "$J/subtitle/SubtitleTable.java" \
  "$J/world3d/WorldSurface.java" \
  "$J/world3d/TextMaskRegistry.java" \
  "$J/world3d/ErasureState.java" \
  "$J/world3d/WorldSurfaceRegistry.java" \
  "$J/world3d/ScriptTransform.java" \
  "$J/world3d/MotionEase.java" \
  "$J/world3d/WorldMotionTrack.java" \
  "$J/world3d/Command3dfxOptions.java" \
  "$J/world3d/WorldTextFxAdapter.java" \
  "$J/render/CreditsTiming.java" \
  "$J/parser/SfstBlocks.java" \
  "$J/parser/SfstParser.java" \
  "$HERE/V110SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT11:$GSON:$SLF4J:$ROOT/src/main/resources" V110SelfTest

echo
echo "--- 16/16 3D字体运动轨道/旋转轴/厚度/shooting star特效/3dfx命令（v1.1.1）---"
OUT12="$HERE/out12"
rm -rf "$OUT12" && mkdir -p "$OUT12"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT12" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/CinematicSubtitles.java" \
  "${PURE[@]}" \
  "$J/config/OverlayImage.java" \
  "$J/config/InlineImage.java" \
  "$J/config/AnimationConfig.java" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontEffect.java" \
  "$J/fontfx/FontEffectRegistry.java" \
  "$J/fontfx/ShootingStarFx.java" \
  "$J/fontfx/GlitchShiftFx.java" \
  "$J/fontfx/PerCharFx.java" \
  "$J/fontfx/ExtrudeFx.java" \
  "$J/fontfx/BloomFx.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/text/InlineImageParser.java" \
  "$J/subtitle/SubtitleText.java" \
  "$J/subtitle/SubtitleEntry.java" \
  "$J/subtitle/WorldHint.java" \
  "$J/subtitle/SubtitleTable.java" \
  "$J/world3d/WorldSurface.java" \
  "$J/world3d/TextMaskRegistry.java" \
  "$J/world3d/ErasureState.java" \
  "$J/world3d/WorldSurfaceRegistry.java" \
  "$J/world3d/ScriptTransform.java" \
  "$J/world3d/MotionEase.java" \
  "$J/world3d/WorldMotionTrack.java" \
  "$J/world3d/Command3dfxOptions.java" \
  "$J/world3d/WorldTextFxAdapter.java" \
  "$J/render/CreditsTiming.java" \
  "$J/parser/SfstBlocks.java" \
  "$J/parser/SfstParser.java" \
  "$HERE/V111SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT12:$GSON:$SLF4J:$ROOT/src/main/resources" V111SelfTest

# ============ 17/17 V1.1.2 分段呈现 / 发光栅格化修复 / 黑体样本 ============
echo "--- 17/17 V1.1.2 自检（分段呈现 / 发光修复 / 黑体字体）---"
OUT17="$HERE/out17"
rm -rf "$OUT17" && mkdir -p "$OUT17"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT17" \
  "${PURE[@]}" \
  "$HERE/V112SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT17:$GSON:$SLF4J:$ROOT/src/main/resources" V112SelfTest

# ============ 18/18 V1.2.0 Credits 裁剪边界渐显/渐隐 ============
echo "--- 18/18 V1.2.0 自检（Credits 裁剪边界渐显 / 渐隐）---"
OUT18="$HERE/out18"
rm -rf "$OUT18" && mkdir -p "$OUT18"
javac -encoding UTF-8 -cp "$GSON:$SLF4J" -d "$OUT18" \
  "$HERE/stubs2/net/minecraftforge/fml/loading/FMLPaths.java" \
  "${PURE[@]}" \
  "$J/config/StyleConfigLoader.java" \
  "$J/config/AnimationPresetLoader.java" \
  "$J/config/DecorationLoader.java" \
  "$J/fontfx/FontFxLoader.java" \
  "$J/config/ConfigExporter.java" \
  "$J/subtitle/SubtitleText.java" \
  "$J/subtitle/SubtitleEntry.java" \
  "$J/subtitle/WorldHint.java" \
  "$J/subtitle/SubtitleTable.java" \
  "$J/render/CreditsClipFade.java" \
  "$HERE/stubs/sfmod/cinematic_subtitles/CinematicSubtitles.java" \
  "$HERE/V120SelfTest.java"
java -Djava.awt.headless=true -cp "$OUT18:$GSON:$SLF4J:$ROOT/src/main/resources" V120SelfTest
