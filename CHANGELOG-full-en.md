# Cinematic Subtitles — Full Changelog (0.2.1 – 1.0.4)

**Requires:** Minecraft 1.20.1 · Forge 47.x · Java 17

Based on the decompiled 0.2.0 release. All changes below are cumulative through **1.0.3**.

---


## 1.0.4 — Standalone fx style + new sfst params + credits enhancements + adaptive multi-screen

- **Standalone fx style**: effect text is fully separated from normal style — `style_type` keeps the existing 2D subtitle pipeline; texture / 3D extrusion effects are configured only in fx mode. fontfx JSON gains a `"style"` block (size / color / source / path / oversample / shift / fallback_external — full 1.0.3 font capabilities). With `fx_font` enabled the line renders purely as effect text: glyphs come from the fx style; outline / glow / shadow / decoration / particles / idle layers are skipped.
- **New sfst entry params** (`style` / `timeline` / `text` unchanged): `fx_effect` (effect id independent from style; absent → normal style rendering), `fx_font:true` (pure effect text), `pos:[int,int]` (screen-relative position offset from center; default center; different pos values group separately).
- **Credits enhancements**: `scale` (0.05..8) shrinks fonts / line heights / spacings / paddings / images together; `title_decor` wraps titles with dashed bars (enabled / char / count / gap, boolean and char shorthands supported); `clip:{x,y,w,h}` scissor-clips content, overlays and particles inside the box while the background still fills the screen.
- **Adaptive multi-screen**: non-fullscreen screen windows render the full-screen layout scaled by `min(winW/screenW, winH/screenH)`, moved into the window at the same relative position (centered letterbox on aspect mismatch), still clipped inside.
- **Fix**: fontfx JSON ids now thread through correctly (since 1.0.2 a custom id was silently replaced by the factory parent id, clobbering builtins); exports keep the right id too.
- Self-test **14 segments, 1193 assertions passing** (new segment 14, 67 assertions); ForgeGradle 1.20.1 full build verified (incl. reobfJar).

## 1.0.3 — Font trio: OTF support / oversample sharpening / missing-glyph fallback chain

- **OTF support**: `.ttf` / `.otf` / `.ttc` (first face) load through one pipeline — verified that stb_truetype shipped with LWJGL 3.3.1 (the 1.20.1 version) fully supports CFF/OTTO outlines (validated with Source Sans 3 in a standalone JVM test); **custom fonts work with the full Shooting Star effect set unchanged**.
- **Oversample sharpening**: `font.oversample` (default 2.0, clamped 1..4) rasterizes glyphs at `size × oversample` and scales back on draw — layout unchanged, only sharpness improves; plus `font.shift_x` / `font.shift_y` tuning.
- **Missing-glyph fallback chain**: `font.fallback_external` falls back per glyph through ordered font files, then the **game native font** (reflection delegation, no tofu); caches rebuild after F3+T.
- Misc: exports write keys only when non-default, lossless round-trip; self-test **13 segments, 1125 assertions passing** (new segment 13, 51 assertions).

## 1.0.2

- **Cinema screens (screen_bind)**: subtitles render fullscreen by default; with a screen whitelist bound they only render on bound viewports.
  - Multi-screen correctness: with dual cameras / multi-viewports nothing renders on non-whitelisted tiles, and subtitles always stack above the base frame of non-whitelisted tiles (`order` sequences multi-windows).
  - Three granularities: type-level `bindTypeToScreen`, style-level `screen_bind`, per-line `.sfst` `screen_bind` (line > style).
  - Windowed screens: `CinemaScreen.window(id,x,y,w,h)` clips into any region (split-screen / PiP); `fullscreen(id)` is a fullscreen master.
  - Host API: `ScreenStage.declare/undeclare/setActive/clearActive/registerProvider` (active snapshot with 600 ms TTL — a missed frame doesn't flicker); `SubtitleAPI.bindTypeToScreen / declaredScreens / activeScreens / boundScreens`.
  - Wildcards: `"*"` / empty whitelist = unbound; undeclared ids ignored; `bindTypeToScreen` returns false for unregistered types.
  - Unbound soft-dep bridge: with unbound installed its 7 HUD modes map to `unbound:<mode>` fullscreen screens (pure reflection, zero overhead / zero logs when absent).
  - Command: `/subtitles screens`.
- **Font effect system (fontfx)**: a staging layer separate from animation presets; style `font_fx`, line `font_fx_override`; dedicated `fontfx/*.json` directory; `extends` inheritance; third-party registration & export.
  - glitch_shift (system-line专用 / boss system layer): RGB chromatic ghosting + periodic glitch waves (tear jumps / jitter / alpha flicker / glow lift), deterministic hashing; 3 CPU tiers + 1 shader tier. **Shader mode** = offscreen FBO + built-in GLSL core shader `cinematic_subtitles:fontfx_post` with per-pixel band tearing; automatic CPU fallback on failure.
  - per_char animations: typewriter slam / glyph wave / scatter disintegration; per-char dx/scale/rotation/alpha/color override, globally indexed across inline-image runs.
  - extrude: layered darkening extrusion copies for 3D thickness, tilt wobble + glow pulse; `extrude_boss` heavy tier.
  - bloom (shader): true additive glow via 8-direction neighborhood sampling; strength / radius / pulse tunable.
  - Font texture smoothing: runtime LINEAR filtering on font textures (zero-intrusion GlyphFilterMixin equivalent) — smooth pxScale upscaling; toggle via `SubtitleAPI.setFontSmoothing`.
  - 14 built-in presets released with the jar; `/subtitles fontfx` and `/subtitles export fontfx [id]`.
  - API: `registerFontEffect / unregisterFontEffect / fontEffect / fontEffects / exportFontEffect`; third-party shader hooks via `FontFxRenderHook` and custom core shaders via `shaderProgram()`.
- **Performance principles**: zero participation when unbound (sample never called, no objects); lazy FBOs (no VRAM when idle); one-shot CPU fallback on GL failure (no retries, no log spam); fully deterministic pure-function evaluation.
- **Verification**: self-tests extended to twelve stages, 1074 assertions all passing / 0 failures (new stage 12, 115 checks); real 1.20.1 ForgeGradle build verified (ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 + Forge 47.3.0, incl. reobf, `BUILD SUCCESSFUL`), artifact `cinematic_subtitles-1.0.2.jar` (class major 61).

## 1.0.1 — Blur in/out animations, standalone decoration effects (decorates), configuration function

- **Blur animations**: added `blur_in` (blur-fade-in entrance, out-of-focus/translucent → sharp, blur 1→0 with envelope tail convergence, no flicker) and `blur_fade_out` (blur-fade-out exit, sharp → blurred/transparent, ending at alpha=0 without rebound). Parameter `radius` (default 4px). Both work with `animations/*.json` and per-line `animation:"id"` like existing animations.
- **Blur sampler `BlurField`**: pure-Java concentric sampler turning blur strength into alpha-weighted offset copies; converges to a single crisp copy at strength 0 (zero overhead), more/spread copies at higher strength, capped sample budget (25).
- **Standalone decoration effects (`decorates`)**: new `DecorationEffect` — one decoration = a PNG/GIF plus motion parameters, drawn around the subtitle box. Source `auto`/`file`/`resource`, GIF frames by `fps`; size in pixels or as a ratio of the subtitle box.
- **Move/rotate/scale**: each with configurable amplitude + speed — `move` (amplitude_x/y, speed_x/y, wave: sine/triangle/saw), `rotate` (amplitude_deg, speed_deg; amplitude 0 + non-zero speed = constant spin), `scale` (amplitude, speed, wave).
- **Standalone config & export**: decorations live in `config/cinematic_subtitles/decorations/*.json` (plural, alongside styles/animations) with 3 bundled presets `spin_runes`/`float_sparkles`/`pulse_halo`; `/subtitles export decoration [id]` exports separately, `/subtitles decorations` lists them.
- **Attach to styles**: styles gain `decorate_ref` (or `decorate`), API `attachDecoration(type, id)`; `front:false` draws behind the subtitle.
- **Third-party extensibility & config function**: `customParams` written back verbatim, `extends` to derive from built-ins; new APIs `registerDecoration` / `registerDecoration(id, json)` / `decoration(id)` / `decorations()` / `exportDecoration(id)`, plus `registerDecorationMotion(id, config function)` to fully program motion (with `unregisterDecorationMotion`).
- **Verification**: self-tests extended to eleven stages, 959 assertions all passing / 0 failures. Also completed a full 1.20.1 / Forge 47.3.0 build with ForgeGradle 6.x + Gradle 8.1.1 + JDK 17 (incl. reobf, `BUILD SUCCESSFUL`, class major 61); fixed two compile defects — `ParticlePainter` factor imports switched to `GlStateManager` nested enums, and `SubtitleRenderer` decoration anchor 4th arg `0.0F`→`0`; the temporarily removed foojay plugin was restored after building.

## 1.0.0 — New .sfst object-block format, style/animation separation, standalone animation presets, third-party registration & export

### Major Change (.sfst rework)

- **`.sfst` reworked into object blocks**: the old `.sfst` looked too much like `.srt` and was hard to read with many lines. Each entry is now a `{ ... }` object with free field order and case-insensitive keys: `style:"style-id"`, `timeline:[start - (optional) end]`, `text:"content (all escapes preserved, \n for newline)"`, optional `animation:"animation-id"`. `text` preserves `{#color}` / `{time}` / `{mc:...}` / bare `§` / `{img:...}` / `{lang:...}` / `\n`; `timeline` accepts `HH:MM:SS,mmm` / `MM:SS.xx` / `[MM:SS.xx]` / plain seconds with the end optional (auto-filled to the next start); blank lines and `#` / `//` comments are ignored, and inline `{tags}` no longer confuse block boundaries. **Legacy three-line blocks still work**: automatic fallback when no object block is found, so old subtitles need no migration.
- **Per-line animation override**: a line's own `animation:"id"` takes priority over the style's animation preset; unregistered ids fall back safely to the style's built-in animation.

### Added (style / animation separation)

- **Glyph style and animation fully separated**: `style` covers only the glyph layer — color, size, layout, outline, text decoration (glow, ornaments), font style; animations independently cover **entry / exit / idle** effects (neon flicker, shake, shimmer, typewriter, glitch, scale-pop, particle dissolve, etc.).
- **Standalone `AnimationPreset`**: configured via independent JSON (`config/cinematic_subtitles/animations/*.json`) or code, alongside the `styles/` glyph-style directory (both plural for clarity). A preset holds `entry` / `exit` / `idle` segments (each with `preset` / `duration` / `params`) plus a `custom` section for third-party parameters. Five ready-to-use presets ship with the mod: `neon_intro` / `typewriter_reveal` / `pop_shake` / `glitch_cut` / `soft_blink`. Styles reference a preset via `"animation_ref": "id"`.
- **`extends` inheritance**: styles / presets can derive a new flavor from a built-in base, overriding only a few parameters; animation inheritance merges per parameter — unset segments fully inherit the base, and same-preset `params` are merged key by key.

### Added (third-party registration & export)

- **Register brand-new styles / animations**: new API — `registerAnimationPreset(...)` / `registerAnimationPreset(id, json)` / `registerStyle(id, json)` / `styleTemplate(id)` / `animationPreset(id)`. Third parties can fully register with their own scheme, copy a built-in style, or derive with `extends`.
- **Custom parameter passthrough on export**: styles and presets both carry `customParams`; arbitrary values (number / boolean / string / Map / List) are written back verbatim on export.
- **Export commands**: `/subtitles export style [id]` / `export animation [id]` / `export both <styleId> <animationId>` write into `styles/` (existing directory) and `animations/` (new directory) respectively; omit id to export all. Added `/subtitles animations`. API counterparts: `exportStyle` / `exportAnimationPreset` / `exportStyleAndAnimation`. Exported styles write only an `animation_ref` and no longer embed animations.

### Improvements & verification

- Added `demo_v1.sfst` demonstrating the object-block format, shipped automatically. Self-tests extended to ten sections, **873 passed / 0 failed**. Full `javac` review: all errors are missing external dependencies; new code has zero syntax / signature errors.

---

## 0.2.7 — Outline gradient glow, hidden old_glow, flicker fixes

### Fixed

- **Glow is no longer "ghosted text".** The old glow drew the whole line eight times at a *single* radius in eight directions, all at the same low opacity — visually eight discrete copies of the glyphs with hard edges. It is now an **outline gradient glow**: several concentric outline rings with increasing radius and decreasing per-ring opacity (bright inside, fading outward), with sample counts growing with circumference so the band stays continuous. The result is a soft light falloff from the glyph edge outward, close to a Gaussian bloom, instead of equally-bright duplicated glyphs.
- **Fixed "text sometimes flashes once before appearing".** Entry presets such as `neon_flicker` can still land on a dark frame at the very end of their window, but the old code applied the animation only while `time < start + entry_duration` (an open interval) and stopped applying it afterwards — so `RenderParams.alpha` jumped straight from a dark-frame value back to the default `1.0`. Whether the last frame lands on a bright or dark step depends on frame rate, hence "sometimes". The entry window now **converges smoothly back to neutral** (smoothstep) at its tail, so the seam at window close is continuous.
- **Fixed "a sudden flash after fading out, then it disappears".** Same root cause, but more visible on short lines (line shorter than the entry duration): the entry and exit windows overlap, and the entry window used to snap closed during the fade-out, pulling alpha from a dark frame back to `1.0`. With tail convergence the fade-out stays monotonic and no longer rebounds.
- **Fixed exit animation drifting out of sync with the visibility end.** `compose` received a `visibleEnd` argument but never used it; the exit was normalized against `entry.getEnd() + fixed duration`, while the subtitle actually disappears at `visibleEnd` (which can be truncated by the next line's start). This caused "fading that never finishes before the line vanishes / a rebound at the boundary". The exit window now ends at `visibleEnd`, so the fade always reaches zero exactly when the line is removed and stays at zero (no rebound) afterwards.

### Added

- **Gradient glow layer planner** `GlowLayers` (pure Java): larger `glow_radius` gives more rings (2–6), and the total sample count is budget-capped (96) so a single line is never copied hundreds of times. `intensity > 1` now genuinely brightens the rings instead of being clamped away early. Breathing pulse / animated glow multipliers still stack on top.
- **Hidden `old_glow` toggle (legacy ghosting kept).** To switch back to the old "single-radius, 8-direction, equally-bright ghosting" for comparison or regression testing, add `"old_glow": true` (or `"glow_mode": "old"`, aliases `legacy` / `classic`) to the `font` or `glow_effect` section. Off by default (i.e. the new gradient glow is the default). Enabling it in either `font` or `glow_effect` is enough. This is a hidden option and is not written into the shipped style templates.
- **Animation window continuity envelope** `AnimationEnvelope` (pure Java, deterministic): centralizes entry progress, tail convergence weight, and the `visibleEnd`-anchored exit window / terminal hold, guaranteeing a frame-by-frame continuous alpha sequence with no isolated spikes across pause / resume / time jumps.
- New example style `glow_gradient_demo.json` (gradient glow + breathing pulse, with a comment documenting the hidden `old_glow` toggle), shipped automatically with the mod.

### Changed

- Self-tests extended to eight stages, **810 passing / 0 failing** (new stage 8: 92 checks covering ring radius / opacity monotonicity and sample budget, all three `old_glow` config forms, `AnimationEnvelope` convergence and terminal continuity, and frame-by-frame flicker-free `compose` — using an inline reimplementation of the **legacy logic as a control**, plus a custom "dark-but-not-convergent, no inherent stepping" animation to precisely prove the window-close jump is gone).
- Full `javac` review: all 100 errors are missing MC / Forge / Gson / slf4j external dependencies; no syntax or signature errors in the new code; all 24 JSON files valid.

## 0.2.6 — Coexisting formats, preferred format, {lang:} localization, LRC end timestamps

### Added

- **Multiple formats can coexist for one subtitle.** A single logical subtitle id may ship `.srt`, `.sfst`, `.lrc` and `.json` (key-value) files at the same time, plus one **code-embedded** table; playback picks one according to the preferred format. Added the pure-Java `SubtitleLibrary` (variant registry, layered preferences, fallback) and the `SubtitleFormat` enum (aliases such as `subrip` / `kv` / `code`, fixed fallback order `srt → sfst → lrc → json → inline`).
- **Per-group `root.json`.** Drop a `root.json` into `config/cinematic_subtitles/subtitles/<group>/` to set that group's preferred format with `default_format` (**defaults to srt**), override individual subtitles with `preferred`, and optionally set a default subtitle style with `type`. Legacy flat files in `subtitles/` still work (a root-level `root.json` acts as the default group).
- **Addon-specified defaults.** `SubtitleAPI.setDefaultSubtitleFormat("lrc")` sets a global default; `registerEmbeddedSubtitle(id, table)` / `registerEmbeddedSubtitle(id, format, content)` embed subtitles directly in code, coexisting with file variants under the same id and surviving `/subtitles reload`.
- **Player-editable per-subtitle preference.** `/subtitles prefer <id> <format>` writes to `config/cinematic_subtitles/subtitle_preferences.json` (also hand-editable); the `PLAYER` layer has the highest priority.
- **Resource-pack overrides.** Ship `assets/cinematic_subtitles/subtitle_formats.json` in any resource pack to override the preferred format of every registered subtitle via `preferred` (per id), `groups` (whole group) or `default_format` (global). It is re-read on every playback, so **F3+T resource reload takes effect immediately**.
- **Priority rules:** explicit per-subtitle preferences `PLAYER > RESOURCE_PACK > GROUP_ROOT`; default formats `PLAYER > RESOURCE_PACK > GROUP_ROOT (group root.json) > API_GLOBAL (addon code) > built-in srt`. An explicit preference always beats any default. If the preferred format has no variant for that id, the library falls back to the first available one in `srt → sfst → lrc → json → inline` order.
- **`{lang:key}` vanilla localization.** Any source (`.sfst` / `.srt` / `.lrc` / `.json`, commands, API, credits) can write `{lang:cinematic_subtitles.demo.greeting}` and it is expanded through the vanilla language file (`I18n`) before rendering. Expansion happens before newline decoding and inline color parsing, so translated text may still contain `{#hex}`, `{mc:}`, bare `§`, `{img:}` and `\n`, and the resulting glyphs take part in the typewriter animation normally. Aliases `{lang=...}`, `{translate:...}`, `{i18n:...}`, `{tr:...}` work; `{{` escaping is respected; results are not recursively expanded (self-reference safe). SRT exports expand the tags too.
- **Native localization format in JSON, no `{lang:}` tag required.** An entry may replace `text` with `lang` (or `lang_key` / `translatable`), use `{"text":{"lang":"key"}}`, or `"text":"key" + "translatable":true`. Array elements can be plain localization-key strings, and a whole table can be `{"lang":["key1","key2",...]}` (3 seconds per line). Legacy `key` / `translation` / `i18n` fields stay compatible.
- **Optional trailing `[end timestamp]` in LRC.** Append one `[MM:SS.xx]` at the end of a line to get SRT / SFST-style ranges, e.g. `[00:01.00]Lyrics[00:04.50]` = 1.00s–4.50s. Without it, classic LRC behaviour is unchanged (lasts until the next line, +3 s for the final one), byte-for-byte compatible with existing files. Multiple leading timestamps plus a trailing end stamp are supported (same line shown at several times, one shared end), and an end earlier than the start is clamped.
- **Commands:** `/subtitles play <id>` without an extension plays a registered subtitle id (automatic format selection); with an extension it still loads that exact file (legacy behaviour). Added `/subtitles formats` listing registered subtitles, coexisting formats, current preference and its source; `/subtitles reload` now rebuilds the library too.
- Added samples: the `demo_pack/` group (4 formats of the same `intro` + `root.json`), `demo_lang.sfst` / `demo_lang.json` / `demo_lang_keys.json` (localization reference), `demo_lrc_range.lrc` (end timestamps), player-preference and resource-pack-override examples, and bilingual demo language keys.

### Changed

- Self-tests expanded to seven suites, **718 assertions passing, 0 failures** (new suite 7 with 198 assertions: `{lang:}` expansion / zero-width / escaping / recursion guard / export, LRC ranges / multi-timestamps / clamping / legacy compatibility, all four JSON lang forms and the pure-localization format, format enum, `SubtitleLibrary` priority / fallback / embedded variants, `root.json` and preference-file parsing, directory scanning, and end-to-end parsing of a coexisting group).
- Full `javac` review: all 100 errors are missing external MC / Forge / Gson / slf4j dependencies; no syntax or signature errors in the new code.

## 0.2.5 — Keyframes, particles, glow, nested credits

### Added

- **Editor-style keyframe animation.** A top-level `keyframes` array in any style JSON animates subtitle text with move / scale / rotate / fade. Fields: `time` (seconds since that line appeared), `dx` / `dy`, `scale`, `rotation`, `alpha`, `easing`. Sampling matches a video editor: hold the first frame before it starts, hold the last frame after it ends, interpolate between frames with an easing curve, and **carry forward any channel that a frame omits**. Easings: `linear`, `ease_in`, `ease_out`, `ease_in_out`, `step`. Offset and alpha are added directly; scale and rotation are applied around the line's bounding-box center so layout is untouched.

  ```json
  "keyframes": [
    { "time": 0,   "dy": 24, "scale": 0.6, "rotation": -6, "alpha": 0, "easing": "ease_out" },
    { "time": 0.8, "dy": 0,  "scale": 1,   "rotation": 0,  "alpha": 1 },
    { "time": 3,   "dx": 14, "alpha": 0 }
  ]
  ```

- **Keyframes on images.** `InlineImage` accepts the same `keyframes` in JSON, or the compact inline form `kf=`, e.g. `{img:file:a.png|kf=0@0,20,0.6,-6,0;0.8@0,0,1,0,1;3@14}`. Works in horizontal and vertical layout, in subtitle text, and in the credits scrolling flow.
- **Resource-based particles via `particles`.** Any registered image / GIF can be used as particles around a subtitle (GIFs make particles change frames over time). Style-level `particles` follow the subtitle's bounding box; credits-level `particles` use the whole screen. Full parameter set: `path`, `count`, `size` / `jitter`, `lifetime`, `speed`, `direction` (`up` / `down` / `outward` radial / custom angle), `angle_jitter`, `gravity`, `drift_x`, `alpha`, `fade_in` / `fade_out`, `spin`, `tint`, `additive` blending, `front` (behind / in front of text) and `margin`. The particle field is a **deterministic** pure-Java evaluation: the same time input always yields the same output, so pausing or seeking never causes a jump.
- **Custom glow via `glow_effect`.** `color`, `radius`, `intensity`, `pulse_period` (breathing pulse), `pulse_min` / `pulse_max`. Rendering overrides the halo color and radius and scales intensity by a sine pulse; effective in horizontal layout, vertical per-glyph layout and credits.
- **Nested credits sections via `sections`.** A section's `items` can mix **String text / InlineImage / nested sub-sections**, so text-only, image-only and mixed sections are all valid. Sub-sections nest to any depth and **each level can pick its own style** (`style` references a registered style name, or `style_override` supplies an inline style; otherwise the parent / default style is inherited). `hasContent()` enforces "at least one text line" and warns when a section has none. The legacy `groups` config remains fully backwards compatible. Credits elements also support style-level keyframes, image keyframes and glow.
- Added samples `keyframes_demo.json`, `particle_glow_demo.json`, `credits_nested.json` (with a two-level nested cast group) and `demo_keyframes.sfst`; all are extracted automatically.

### Changed

- Self-tests expanded to six suites, **520 assertions passing, 0 failures** (new suite 6 with 103 assertions: easing curves, keyframe sampling and compact syntax, particle determinism / gravity / lifetime envelope, glow pulse, nested section expansion and style inheritance, JSON / SFST parsing).
- Full `javac` review: every compile error is caused by missing external MC / Forge / Gson dependencies; no syntax or signature errors in the new code.

## 0.2.4 — Inline `{img:...}` and multi-style `.sfst` CGs

### Added

- **Inline images / GIFs anywhere in subtitle text with `{img:file:...}` / `{img:resource:...}`.** The image is inserted at the marker's position and pushes following text aside; an image-only line is valid too.
  - `file:` searches external files only (absolute paths, or paths relative to `config/cinematic_subtitles/`, its `images/` subfolder, or the game directory) and skips silently when missing. `resource:` / `res:` searches MC resource packs only (`namespace:path`, or this mod's `textures/` shorthand). With no prefix, `AUTO` tries files first and falls back to resource packs.
  - Parameters are separated by `|`: `w` / `h` (px, screen fractions, `auto`), `fit` (`stretch` / `cover` / `contain` / `native`), `fps` (override GIF frame rate), `alpha`, `gap` (spacing to adjacent text), `align`, `x` / `y`. `path=` / `src=` can carry the locator inside the parameters, e.g. `{img:path=foo.png|src=resource}`.
- **Zero-width anchors.** Image markers share the same parser as `{#hex}`, `{mc:...}` and bare `§`: fully consumed, no visible character, absent from plain text, no typewriter budget. Each image is bound to a plain-text code point index, and `splitLines()` / `limit()` / `slice()` / `withCharTint()` all carry and remap those anchors — so `\n` breaks, typewriter truncation and shimmer tinting never displace or drop an image. Images beyond the typing progress are clipped together with the text that has not appeared yet.
- **Space-reserving flow layout.** `InlineImageLayout` splits a line into alternating TEXT / IMAGE pieces; the image takes space along the main axis and grows the line height / column width. Horizontal layout pushes the following glyphs, vertical layout pushes the following glyph cells. Stacks with inline coloring, `{-end}`, `{mc:}`, `§`, `\n`, all three idle animations, rotation, dissolve and outline. SRT exports strip image markers automatically.
- **Multiple styles in one `.sfst` CG.** Each block in a file may name a different style, yet all blocks go into one `SubtitleTable` → one `SubtitleInstance` → one timeline, playing in order with unified pause / stop / interrupt. A single CG can therefore combine a top narration, bottom dialogue, left-side vertical lyrics and a centered title.
- Added `demo_inline_images.sfst` (syntax reference) and `demo_cg.sfst` (7 blocks, 4 styles, inline images); `/subtitles play demo_cg.sfst` plays the whole sequence. Writing `{img:...}` directly in credits text or group titles also works and is equivalent to the structured `image` / `images` config on `credits.json` `members`; both forms can be mixed.

### Fixed

- **Mixed styles no longer collapse into one layout.** Previously `renderLines()` always took the `LayoutConfig` of the table's default type, so `typeOverride` only changed font / color / animation while anchor, orientation, line spacing and offset were unified — every line landed in the same spot and horizontal / vertical could not coexist. Now each `VisualLine` carries **its own** `LayoutConfig`, and `LineGrouping` groups consecutive lines with identical layout signatures so each group positions itself with its own anchor, orientation, spacing and offset. Lines with identical layouts still form one group, producing byte-for-byte the same output as before (no regression).
- `ImageTexture.resolve(path, source)` now explicitly distinguishes `FILE` / `RESOURCE` / `AUTO` and includes the source in the cache key, so identical paths from different sources can no longer cross-contaminate.

### Changed

- Self-tests expanded to five suites, **417 assertions passing, 0 failures** (new suite 2 with 103 assertions covering syntax, zero-width behavior, anchor remapping, flow layout and grouping). The integration suite uses the real `SfstParser` on `demo_cg.sfst`: 7 blocks, 4 styles, increasing timeline, all on a single table / single track instead of being split into mutually interrupting instances.

## 0.2.3 — Credits images & GIFs, vanilla `§` formatting, idle animations

### Added

- **Inline images and GIFs in credits.** Each entry of `groups[].members` can carry an `image` object, or be paired with an `images` array; image-only entries are supported too. Images **take part in the scrolling flow layout**: they reserve vertical space and push subsequent text down instead of overlapping it. Sizes accept screen pixels (`320`, `"320px"`), screen fractions (`"30%"`, `0.3`, `"25%w"`, `"25%h"`) and `"auto"` derived from the source aspect ratio. `fit` offers `stretch`, `cover` (scale to fill, center-crop), `contain` (fit with letterboxing, default) and `native` (source pixels). Also available: `align`, `position` (`after` / `before`), `spacing_above` / `spacing_below`, `offset_x` / `offset_y`, `alpha` and `fps`.
- **Image sources and GIF playback.** `path` accepts absolute paths, paths relative to `config/cinematic_subtitles/`, its `images/` subfolder, or the game directory, and finally falls back to MC resource packs (`namespace:path`, or this mod's `textures/` shorthand). GIFs are decoded frame-by-frame with JDK `ImageIO`, composited according to disposal methods, registered as `DynamicTexture`s and advanced by elapsed display time (`fps > 0` overrides the built-in frame delays). `background.fit` and `overlay_images` use the same texture source, so they support GIFs and fit modes as well. `demo_badge.png` / `.gif` are included and ready to use.
- **Vanilla `§` formatting in subtitle text.** Both `{mc:vanilla-color-or-§-style}` and bare `§` codes are supported: the 16 legacy colors, color names (`red`, `dark_red`, `gold`), direct `#RRGGBB` values, style codes or names (bold / italic / underline / strikethrough / obfuscated), `reset`, combinations (`§c§l`), and 1.16+ `§x§F§F§5§5§A§A` custom RGB. Three color layers stack: `{-end}` restores the line's base color, while `§r` only clears the bare-`§` layer and falls back to the tag layer.
- **Per-type idle animations via `idle_animation`**, set at the top level of any style JSON. They run for the whole time a subtitle stays on screen, independently of one-shot entry / exit animations.
  - `shake` — `amplitude_x` / `amplitude_y` (pixels), `speed` (cycles per second); two sine frequencies are combined for X / Y jitter.
  - `blink` — `period` (ms per light/dark cycle), `min_alpha` (0..1); a triangle wave loops between 1.0 and the minimum.
  - `shimmer` — `band_width` (highlight band in glyph cells), `color`, `gap` (cells between bands), `speed_tick` (cells per tick); a highlight band sweeps across the text.
- Added three ready-to-use styles (`idle_shake.json`, `idle_blink.json`, `idle_shimmer.json`), the `demo_mc_format.sfst` sample, and API methods `clearImageCache()`, `setIdleAnimation(type, config)`, `idleAnimation(type)`. `reloadStyles()` now releases the texture cache automatically.

### Fixed

- Bare `§` codes and their following code characters were previously drawn as visible garbage and incorrectly counted toward width and typewriter progress. Format codes are now **zero-width markers**: no visible character, absent from plain text, no typewriter budget — they only attach color and style to the following segment.
- Font style bits (bold, etc.) no longer vanish during per-glyph drawing: segments are converted to MC `Style` so every glyph carries its style, and bold's extra advance is added to the segment cursor.

### Changed

- Idle animation evaluation is a **deterministic pure function** of elapsed display time (no RNG, no system clock), so pausing and resuming never causes a visual jump. Shimmer is applied after typewriter truncation, affecting only visible glyphs, and works in vertical per-glyph layout too.
- Remote credits JSON accepts the same image syntax; SRT exports strip format codes. All sources (LRC / SRT / JSON / SFST, commands, API, localization, credits) are covered automatically.

## 0.2.2 — `.sfst` format and `\n` manual line breaks

### Added

- **`.sfst`, a custom subtitle format.** Each entry is a three-line block: style name, timeline, then text. The style name becomes that line's `typeOverride`, so **every line can pick its own subtitle style**. `type: dialogue` / `type=dialogue` are also accepted, and the line may be omitted to fall back to the table's default type.
- **Flexible timelines.** SRT-style `00:00:01 - 00:00:04`, milliseconds `00:00:05.500` (`.` or `,`), LRC-style `[01:23.45] - [01:27.00]` (brackets optional), or plain seconds `15 - 18`. Separators `-`, `-->`, `~`, `至`, `到` all work (the last two are the Chinese word for "to"). Leave the end time blank (or `-` / `?`) and it is filled to the next entry's start; the last entry gets +3 seconds.
- **Manual line breaks with `\n`.** A literal `\n` (backslash + n) in any line breaks it without splitting the entry. `\N` / `\r` / `\R` work too, `\\n` prints a literal `\n`, `\\` prints one backslash, and other sequences (e.g. `C:\path`) are left untouched. Real newlines / CRLF in the file are normalized.
- **API and command:** `SubtitleAPI.triggerFromSfst(...)`, `triggerFromSfstString(...)`, `triggerFromFile(...)` handle `.sfst`, `decodeNewlines(String)` decodes early, and `/subtitles play demo_styles.sfst [fallbackType]` plays it. `demo_styles.sfst` is extracted to `config/cinematic_subtitles/subtitles/` on first launch.

### Changed

- Newline decoding happens at a **single point in the render layer**, before color markers are parsed. That makes LRC / SRT / JSON / SFST, localization keys, commands, the API, and credits titles & member lists all support it automatically, and it stacks with inline coloring. A break counts as one character for the typewriter effect.
- `.sfst` blocks are split on **timeline lines**: blank lines between entries are optional, multi-line text is not swallowed by the next style line, and lines starting with `#` or `//` are comments.
- `/subtitles export` writes manual breaks as standard SRT `\N` and strips inline color markers, so exported files remain valid for other players.
- Removed the command's old `replace("\\n", "\n")`, which double-decoded and broke `\\n` escaping.

## 0.2.1 — Color conversion and inline coloring

### Added

- **Automatic hex ↔ decimal color conversion.** Style JSON now accepts `#RRGGBB`, `0xRRGGBB`, plain decimal integers (e.g. `16777215`), 3-digit shorthand `#F0F`, and 8-digit ARGB values. Values without an alpha channel are padded to `0xFF`; 8-digit values are read as ARGB so explicit transparency is preserved.
- **Inline coloring with `{tag or color}text{-end}`.** Switch colors mid-line and restore the line's base color with `{-end}` (also `{reset}`, `{end}`, `{-}`, `{/}`). Markers accept `{#5c668e}`, `{0x5c668e}`, `{16777215}`, `{time}`, etc. `{{` / `}}` escape literal braces, and unknown tags are silently consumed while their text is kept. Example: `{#5c668e}Starry Sea{time}11:45:14{-end}Hello World`.
- **Color tag tables.** A global `config/cinematic_subtitles/color_tags.json` is shipped on first launch (`time = #00662c`); a `color_tags` object at the top level of any style overrides it, and `SubtitleAPI.registerColorTag(...)` registers tags from code. Precedence: per-style > global.
- Added the `demo_inline_colors.json` sample set and color/tag utility methods on `SubtitleAPI`.

### Fixed

- **Pure white no longer disappears.** `0xFFFFFFFF` equals `-1` as a Java int, and the painter used `-1` as a "skip drawing" sentinel, so `#FFFFFF` / `0xffffff` / `16777215` rendered as fully transparent and the whole line vanished. The sentinel is gone; drawing is now gated by alpha.
- Decimal color values were previously read as 8-digit hex (`16777215` → `0x16777215`, alpha `0x16`, nearly invisible). They are now interpreted as decimal numbers.

### Changed

- Inline markers are **zero-width for the typewriter effect**: colors survive character-by-character truncation, horizontal layout accumulates segment widths precisely, and vertical layout samples color per glyph. `char_spacing`, outline, glow, rotation and dissolve keep working.
- Parsing happens in a single place at render time, so LRC / SRT / JSON tables, localization keys, `SubtitleAPI.trigger*`, commands and credits all support the syntax automatically.
- SRT exports and animation inputs use plain text; markers are never written out.

## 0.2.0

The original upstream release, used as the decompilation baseline. None of the enhancements above are present.
