# TouchFx architecture

## The render loop

```
Mic / phone audio / tap ─► AudioCapture ─► AudioAnalyzer ─► AudioFrame (bands, beats, tempo, …)
                                                               │  60 fps
                                                               ▼
LightEngine: for each light (virtual) ─► its effect (+ XY pad overlay) ─► blur / mirror / flip /
             brightness / grouping ─► mapped onto device pixels (span, copy, panels, serpentine)
                                                               │
                                        on-screen previews ◄───┴───► DDP over UDP ─► WLED
```

WLEDs set to **Sound Sync only** (`DeviceConfig.audioSync`) get no DDP; instead
`AudioSyncSender` (`net/`) sends each of them the frame's `AudioFrame` as a WLED Audio Sync packet
(UDP port 11988), encoded by `engine/AudioSync.kt`.

`LightEngine` (`engine/LightEngine.kt`) runs the loop on its own thread at 60 fps and holds the
app's state as `StateFlow`s that the Compose UI observes.

The loop never waits for the network. `DeviceMonitor` (`net/`), started and stopped with the
engine, looks up the devices' addresses on its own thread and hands the loop only those that lie on
a network the phone is directly connected to (Wi-Fi, Ethernet, its own hotspot; never mobile data),
so frames can't leak out over mobile data away from home. It also asks each WLED for
`/json/info` every 10 seconds; `LightEngine.deviceStatus` shows the result on the Devices and Lights
tabs. The rules (subnets, when a device counts as offline, the warning texts) are in
`engine/DeviceReach.kt`.

**Any light may stop answering at any time and come back seconds or minutes later; that must never
make the loop stutter.** So nothing in the loop may wait:
- Name lookups and status checks happen only in `DeviceMonitor`.
- Sending goes through `net/UdpChannels`: one non-blocking UDP socket per device. A device that
  doesn't answer fills only its own socket's buffer (while the phone looks for it on the Wi-Fi);
  its packets are then dropped, and the next frame follows 16 ms later. With one shared,
  blocking socket, one missing light once froze every light for 1.4 s at a time.
- On top of that, a device that counts as offline (two missed checks) leaves
  `DeviceMonitor.targets` and gets nothing. Offline devices, and devices that missed one answer,
  are checked every 2 seconds instead of 10, so a device that is back gets frames again within
  seconds. The loop closes the sockets of devices that leave `targets`.

Screens that play a light live talk to the loop directly: the touch screen (effects with a
`touchHint`, e.g. Touch Plasma or Paint) sets the fingers with `LightEngine.setTouches`, which every frame hands
to that light's effect as `RenderContext.touches` (2D effects turn them into image coordinates with
`Effect2D.imagePoint`); the pattern editor reads the step being played with
`LightEngine.patternStep` (effects playing a pattern implement `PatternPlayer`). Patterns are plain
text settings of their effect, so presets, scenes and backups carry them unchanged. Paint's picture works the
same way: the effect publishes it after each stroke (`CanvasHolder`, `LightEngine.painting`) and the
touch screen writes it into the `canvas` setting.

## Data model

- **Device** (`DeviceConfig`): a physical output: WLED controller (host, LED count, whether it gets
  only the sound) or preview strip.
- **Light** (`VirtualConfig`, LedFx's "virtual"): what an effect renders onto. Segments
  `(device, start, end, invert)`, mapping span/copy, grouping, rows / serpentine / rotate / panel
  layout for matrices, on/off, and `EffectSettings` (effect, palette, brightness, settings per effect).
  Every device has its own light with the **same id**; groups are lights with several segments.
  Turning on a light switches off conflicting ones (LedFx rule).
- **Scene** (`Scene`): per light an action (activate with a look / ignore / stop); kinds NORMAL,
  HOLD (hold to play) and PLAYLIST (`Playlist` of scene ids with seconds, in order or shuffled).
- **Saved data:** SharedPreferences `engine`, schema 2. Backups (`engine/Backup.kt`): JSON with
  `app` (`touchfx`), `format` 1, `schema` (the same data model version), devices, virtuals, scenes,
  presets, settings.

## Code map (`app/src/main/java/app/touchfx/`)

| Path | Contents |
|---|---|
| `audio/` | Capture (mic, playback capture), FFT, `AudioAnalyzer` (bands, silence gate, kicks, tempo grid, tap tempo, simulated sound) |
| `effects/Effects.kt` | The effect catalogue: id, name, category, settings for each effect |
| `effects/` | Implementations: LedFx 1D ports (`EffectsClassic/Atmospheric/More.kt`), 2D (`Effects2D.kt`, `EffectsLedFx2D.kt`, `EffectsLedFxMatrix.kt` with `FastNoise.kt` for Noise and Smoke, `Texter.kt`), WLED (`Wled.kt`), `SegmentChase.kt` (with `Pattern.kt`, its drum-machine pattern), effects played by touch (`TouchInput.kt`: fingers, recorded loops via `PlasmaPath.kt`, finger tracking; `TouchPlasma.kt`, `Paint.kt`, `Ink.kt`, `LavaLamp2d.kt`, `TouchSpotlight.kt`, `Flick.kt`), `EffectChase.kt`, `Blend.kt`, `ChildEffects.kt`, `PixelFont.kt`, palettes, presets |
| `engine/` | `LightEngine` plus pure, unit-tested logic: `VirtualLogic`, `PixelMapper`, `SceneLogic`, `PlaylistLogic`, `XyPad`, `EffectClock` (the pad's Overall speed per effect), `BeatClock` (steady beat position for recorded loops), `ViewFilters`, `EffectFilters` (the effect list's chips and search), `DeviceReach` (which devices get frames, offline warnings), `AudioSync` (WLED Audio Sync packets), `Backup` |
| `model/` | `DeviceConfig`, `VirtualConfig`, `Segment`, `EffectSettings`, `Scene`, `Playlist` |
| `net/` | DDP and Audio Sync senders (`UdpChannels`: one non-blocking socket per device), WLED discovery (mDNS) and JSON API, `DeviceMonitor` (addresses, reachability) |
| `service/` | Foreground service, phone-audio consent screen |
| `ui/` | Jetpack Compose: Lights, Scenes, Audio, Devices tabs; light, group, playlist and XY pad screens; theme. Wide screens (`isWide()`, 600 dp and more, in `Components.kt`) get a navigation rail and side-by-side panes (`TwoPane`) |

## Adding an effect

Write a class extending `Effect` (strip) or `Effect2D` (matrix) in `effects/`, and register an
`EffectInfo` (id, name, category, settings; `is2d` for effects that need a matrix, set by itself for the Matrix group) in `Effects.all`; the settings screen is built from it.
Use LedFx's setting keys when porting, so its presets apply. Add the effect to `XyPad.MACROS` if it
has a speed, size or intensity setting, to `XyPad.TIMING` if it follows the beat, moves a step per
frame or only follows the sound, and to `XyPad.NO_PALETTE_SHIFT` if it ignores the palette
position. Effects take random numbers from `FxRandom.source`, so tests can seed it. The generic
tests then render it at every size and check that it reacts to the palette; `PadEffectsTest` checks
the pad marks against what the effect really does.
