<p align="center"><img src="docs/images/touchfx-logo.svg" alt="TouchFx logo" width="128"></p>

<h1 align="center">TouchFx</h1>

<p align="center"><b>Music-reactive LED light shows, made on your Android phone.</b></p>

TouchFx listens to music through the microphone or from apps playing on the phone, or follows a
beat you tap. It turns that into real-time effects and streams them over Wi‑Fi to
[WLED](https://kno.wled.ge/) controllers at 60 frames per second: LED strips, groups of devices and
LED matrices. No PC needed.

### Why a phone?

LedFx setups usually need a Raspberry Pi, a mini PC or a laptop running next to the lights. I
built TouchFx because a spare phone does the job more easily: it already has a microphone, Wi‑Fi,
a battery and a touch screen to play the lights with, and it fits on a shelf or a DJ desk. Any old
phone with Android 10 or newer will do; it can stay plugged in and run TouchFx with the screen off.

> Unofficial project, not affiliated with or endorsed by the LedFx or WLED teams.

<p align="center">
  <img src="docs/images/screen-lights.png" alt="Lights tab with live previews of a strip and a matrix" width="250">
  <img src="docs/images/screen-light.png" alt="A light's screen: preview, effect, presets and colours" width="250">
  <img src="docs/images/screen-effects.png" alt="Choosing an effect, with search and filters" width="250">
</p>
<p align="center">
  <img src="docs/images/screen-scenes.png" alt="Scenes: a hold-to-play Strobe scene held down, next to normal scenes and a playlist" width="250">
  <img src="docs/images/screen-xypad.png" alt="XY pad: colours across, strobe up and down" width="250">
  <img src="docs/images/screen-audio.png" alt="Audio tab: live spectrum, kick and tempo" width="250">
</p>

### Play your lights by touch

<p align="center">
  <img src="docs/images/touch-ink.gif" alt="Ink 2d: two fingers stir coloured ink on a matrix" width="300">
  <img src="docs/images/touch-paint.gif" alt="Paint 2d: painting a star on a matrix" width="300">
</p>
<p align="center">
  <img src="docs/images/touch-flick.gif" alt="Flick 1d: swipes shoot comets along a strip" width="608">
</p>

Drag through the light on the phone and the LEDs follow your fingers: stir ink, paint, heat a lava
lamp, shoot comets along a strip. Record a few bars of finger moves and they play as a loop in time
with the music.

### Program a chase like a drum machine

<p align="center">
  <img src="docs/images/chase-pattern.gif" alt="Segment Chase: tapping steps into a pattern grid, then the group plays it" width="300">
</p>

In Segment Chase's Pattern mode each device of a group is a track. Tap the steps that should light
up (once for loud, twice for soft) and the group plays the pattern in time with the beat while you
edit.

## Highlights

- **105 effects:** LedFx's strip and matrix effects, 37 from WLED, and TouchFx's own (Segment Chase,
  Effect Chase, Blend), with **137 LedFx presets**. [See them all playing](https://dvrsy.github.io/touchfx/effects/).
- **Played by touch:** Paint, Ink, Lava Lamp, Touch Spotlight, Touch Plasma and Flick, with loop
  recording.
- **Groups and matrices:** combine devices or parts of them into one light; side-by-side panels.
- **Scenes, hold-to-play scenes and playlists**, plus an **XY pad** to change running effects live.
- **Audio:** microphone, phone audio or **tap tempo**; silence threshold; kick and tempo tracking.
- **WLED:** automatic discovery, DDP streaming, the WLED web page inside the app; **Sound Sync
  only** sends just the sound to WLEDs that play their own sound-reactive effects.
- **Backup and restore** of everything as a JSON file.
- A dark, mixer-style interface.

The full list is in [docs/FEATURES.md](docs/FEATURES.md); how to use it is in the
[user guide](docs/USER_GUIDE.md).

## Install

Install `TouchFx-<version>.apk` on a phone with **Android 10 or newer** (allow installing from that
source when Android asks).

## Quick start

1. Open TouchFx and allow the **microphone** and **notification** permissions.
2. On the **Lights** tab, the *Phone preview* strip already reacts to sound.
3. On the **Devices** tab, tap **Add device** to find WLED controllers on your Wi‑Fi, or enter an IP.
4. Tap a light to pick an **effect**, **presets**, **colours** and **settings**.
5. On the **Audio** tab, choose **Mic**, **Phone** (music playing on the phone) or **Tap**.

## Documentation

| | |
|---|---|
| [User guide](docs/USER_GUIDE.md) | Setting up lights, matrices, groups, scenes, XY pad |
| [Features](docs/FEATURES.md) | Everything TouchFx can do, all effects |
| [Architecture](docs/ARCHITECTURE.md) | How it works, data model, code map |
| [Development](docs/DEVELOPMENT.md) | Building, testing, releasing, signing, tools |
| [Changelog](docs/CHANGELOG.md) | What changed in each version |
| [Credits and licences](docs/CREDITS.md) | LedFx, WLED, LedFx Mobile, FastLED |
| [AGENTS.md](AGENTS.md) | Notes for coding agents and contributors |

## Building

JDK 17–21 and the Android SDK (platform 35): `./gradlew testDebugUnitTest assembleDebug`.
Details, release signing and the preset tool are in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Credits and licence

TouchFx stands on three projects:

- [**LedFx Mobile**](https://github.com/mahatosourav00/ledfx-mobile) by Sourav Mahato: the native
  Android app TouchFx is a fork of.
- [**LedFx**](https://github.com/LedFx/LedFx) by the LedFx developers (GPL-3.0): effects, setting
  names and built-in presets.
- [**WLED**](https://github.com/wled/WLED) by Christian Schwinne and the WLED contributors
  (EUPL-1.2): ten ported effects; its helpers derive from [FastLED](https://github.com/FastLED/FastLED) (MIT).

TouchFx is licensed under the **GNU General Public License v3.0**, see [LICENSE](LICENSE). Details,
effect authors and licence notices: [docs/CREDITS.md](docs/CREDITS.md).
