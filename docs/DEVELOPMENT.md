# Developing TouchFx

## Toolchain

- **JDK 17–21** (Gradle 8.11 does not run on newer Java). If your default Java is newer,
  point Gradle to a JDK 21 with `org.gradle.java.home=/path/to/jdk-21` in
  `~/.gradle/gradle.properties`.
- **Android SDK** with platform 35 and build-tools 35.0.0; `local.properties` (not in git) holds
  `sdk.dir=…`.

## Build and test

```bash
./gradlew testDebugUnitTest      # all unit tests (engine, effects, scenes, backups, …)
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk  (app.touchfx.debug)
./gradlew assembleRelease        # signed if keystore.properties exists       (app.touchfx)
```

Debug builds are a separate app (`app.touchfx.debug`, "TouchFx (debug)"), so they install next to
the release. Logic that can live outside Android goes into pure Kotlin under `engine/` and
`effects/` with unit tests; the UI has no automated tests, so every change is also tried on a phone.

## Testing on a phone

1. Enable USB debugging and connect; check with `adb devices`.
2. Back up the app's settings first (debug builds only):
   `adb exec-out run-as app.touchfx.debug cat shared_prefs/engine.xml > engine-backup.xml`.
   Never write into an app's data without looking at what is there.
3. `adb install -r app/build/outputs/apk/debug/app-debug.apk`, start it, check
   `adb logcat -b crash`.

## Releases

1. Raise `versionCode` (always) and `versionName` in `app/build.gradle.kts`.
2. Update [CHANGELOG.md](CHANGELOG.md), commit, merge into `main`, tag `vX.Y.Z`.
3. `./gradlew assembleRelease`, copy the APK to `dist/TouchFx-X.Y.Z.apk` (`dist/` is not in git),
   check it with `apksigner verify --print-certs`, install with `adb install -r`.

**Signing:** `keystore.properties` in the project root (not in git) points to the release key
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Every update of `app.touchfx` must be
signed with the **same key**, or Android refuses it: keep the keystore and `keystore.properties`
backed up. (The key's certificate is named "LedFx Mobile"; that is invisible to
users.)

**Publishing:** if you give the APK to others, the GPL-3.0 requires that they can get the source
code too (e.g. a public repository of this fork). Before a store release: check that the name
"TouchFx" is free, and provide a privacy policy (the app records audio, but only analyses it on the
phone and sends only LED colours to your controllers).

## Documentation website

GitHub Pages serves the `docs` folder from `main` (Settings → Pages → Deploy from a branch →
`main`, `/docs`) at <https://dvrsy.github.io/touchfx/>. [index.md](index.md) is the start page and
`_config.yml` sets the title; Markdown links between the documents work on GitHub and on the site.
Links to files outside `docs` need a full GitHub address. Markdown must not contain two opening
curly braces in a row, or an opening curly brace followed by a percent sign: Jekyll reads both as
template code and the site fails to build.

## Tools and reference sources

- **Effect preview page** ([docs/effects](effects/), online at
  <https://dvrsy.github.io/touchfx/effects/>): plays every effect on a simulated strip or matrix
  with its default settings, the Rainbow palette and a piece of music. The frames come from
  the effect code itself. After adding or changing effects, write them again and commit
  `docs/effects/effects.js` (the list of effects) and `docs/effects/fx/` (one file of frames per
  effect, about 2.3 MB in all, so only when effects change, for example before a release):
  `TOUCHFX_PREVIEW=1 ./gradlew testDebugUnitTest --tests app.touchfx.EffectPreviewExport --rerun`.
  For real music, add `TOUCHFX_PREVIEW_AUDIO=/path/to/track.flac` (any file ffmpeg reads) and
  `TOUCHFX_PREVIEW_START=90` (seconds into the track, 60 if left out); without them the exporter
  makes up a 120 BPM beat. Only what the analyser hears goes into the page, never the sound, and
  the track stays out of the repository.
  The page loads an effect's file only when its card comes into view. Each file holds the frames
  as a palette of at most 256 colours and one byte per pixel (exact for effects with 256 colours
  or fewer, otherwise a close match). The page opens straight from the disk too. The exporter
  applies blur, mirror, reverse direction and gradient roll like the engine; it doesn't show the XY
  pad, brightness or segment layouts.
- **LedFx presets:** `python3 -I tools/convert_ledfx_presets.py <LedFx>/ledfx/presets.py app/src/main/java/app/touchfx/effects/LedFxPresets.kt`
  (keeps presets of effects listed in the script's `APP_EFFECTS`).
- **LedFx:** `git clone --depth 1 https://github.com/LedFx/LedFx` (ported from `28ad9d5`, brought up to `66d701b`, LedFx 2.2).
- **WLED:** `git clone --depth 1 https://github.com/wled/WLED` (ported from `57d6788` and `2596f20`; effects in
  `wled00/FX.cpp`, helpers in `util.cpp`, `wled_math.cpp`, `FX_fcn.cpp`, `FX_2Dfcn.cpp`). Keep the
  effect authors' credits in `effects/Wled.kt` and [CREDITS.md](CREDITS.md).
- **FastNoiseLite:** `effects/FastNoise.kt` ports its OpenSimplex2 and FBm from the Java version
  (<https://github.com/Auburn/FastNoiseLite>); a test checks it against values from the original.
