# TouchFx features

## Effects (105)

All 40 of LedFx's strip effects, its VU Meter and 13 of its matrix effects are ported from LedFx's
source; 37 effects come from WLED; the rest are TouchFx's own. The
[effect preview](https://dvrsy.github.io/touchfx/effects/) shows them all playing.

| Category | Effects |
|---|---|
| Touch (shown first; 1d = strip, 2d = matrix) | Touch Plasma 1d, Paint 1d, Flick 1d, Touch Plasma 2d, Paint 2d, Ink 2d, Lava Lamp 2d, Touch Spotlight 2d |
| Classic | Energy, Spectrum, Wavelength, Scroll, Scroll+, Power, Magnitude, Pitch Spectrum, Blade Power+, Rain, Strobe, Scan, Scan and Flare, Scan Multi, Spotlight |
| Beat synced | Bar, Multicolor Bar, BPM Strobe, Segment Chase, Effect Chase |
| Atmospheric | Fire, Block Reflections, Crawler, Energy 2, Glitch, Lava lamp, Marching, Melt, Melt and Sparkle, Water, Twinklefox |
| Simple | Filter, Hierarchy, VU Meter |
| Bands | Bands, Bands Matrix, Blocks, Equalizer |
| No audio | Gradient, Fade, Rainbow, Single Color, Random Flash (random or fixed-rate strobe) |
| Extras | Ripples, Sparkle, Blend |
| From WLED | Blink, Blink Rainbow, Bpm, Lightning, Gravfreq, Puddlepeak |
| Matrix (2D) | Plasma2d, PlasmaWled2d, Concentric, Texter, Equalizer2d, Radial, Waterfall, Bleep, Digital Rain, Game of Life, Flame, Noise, Smoke, Matrix test; from WLED: Blobs, Octopus, Soap, Tartan, Black Hole, Colored Bursts, Crazy Bees, Distortion Waves, DNA, DNA Spiral, Drift, Drift Rose, Firenoise, Frizzles, Funky Plank, Ghost Rider, Hiphotic, Julia, Lissajous, Metaballs, Plasma Ball, Polar Lights, Pulser, Rotozoomer, Sindots, Spaceships, Squared Swirl, Sun Radiation, Swirl, Waverly, Waving Cell |

- **Strobe** fires its whole-light flash and its small flashes on a jump in the bass, each beat,
  any hit or at a steady rate (flashes per second), each chosen on its own.
- **Settings as in LedFx:** each ported effect has LedFx's options, defaults and ranges, plus blur,
  mirror, reverse and gradient roll (faster with the bass if you like). Each light remembers its settings per effect.
- **Presets:** 137 from LedFx built in; save your own.
- **Colours:** LedFx's 13 gradients, 8 extra palettes, a colour picker. Effects that use their own
  colour (Scan, Filter, Texter, …) switch to the gradient when you pick a palette.
- **Segment Chase:** lights a group's devices (or parts of a strip) one after another on the beat:
  chase, fill or colour shift; on tempo, kicks, or one full cycle per kick or beat. **Pattern**
  mode works like a drum machine: a grid of tracks (devices or parts) and up to 16 steps, each
  off, soft or loud, edited on its own screen while the light plays it.
- **Effect Chase:** the same, but the parts show other effects (one per step or per part), also
  in Pattern mode.
- **Effects played by touch**, in their own Touch group at the top of the effect list, named
  1d (strip) or 2d (matrix) (Play by touch shows the light; several fingers at once):
  - **Touch Plasma** (matrix and strip): the plasma's rings follow your fingers.
  - **Paint** (matrix and strip): paint, erase to black or wipe back to a base of a colour, the
    palette, black or a moving palette; fade back, pulse with the bass. The painting is kept with
    the settings, so presets and scenes keep it.
  - **Ink** (matrix): coloured ink in a swirling liquid that your fingers push and stir.
  - **Lava Lamp 2d** (matrix): rising and sinking wax; touching heats it.
  - **Touch Spotlight** (matrix): circles of light under your fingers show another effect.
  - **Flick** (strip): swipe to shoot comets that bounce, come round or run out.
  - All can record 1 to 16 bars of finger moves (after a 3, 2, 1 count-in) as a loop that plays in
    time with the music and follows the tempo.
- **Blend:** one effect over another (e.g. text over a plasma), like LedFx's Blender: Over (mask),
  Mix, Add, Screen, Multiply, Lighten, Darken, with an amount.
- **Radial:** wraps a strip effect around a centre (circles, polygons, stars, twist, spin).
- **Texter:** text in a built-in pixel font (with German umlauts and €) that scrolls either way,
  turns as a carousel of words, or shows one word at a time that pulses with the bass or fades
  into the next.

## Lights, groups and matrices

- **Devices:** WLED controllers found on your Wi‑Fi (mDNS) or added by IP; preview strips shown on
  the phone. Pixels are sent with DDP; long strips are split across packets.
- **Only over the local network:** frames go only to devices on a network the phone is directly
  connected to (Wi-Fi, Ethernet, its own hotspot), never over mobile data. Devices that don't
  answer are marked **Offline** on the Devices and Lights tabs; there the Lights tab leaves out their
  preview, as it does for lights that are switched off.
- **Lights may come and go:** any light can stop answering at any time without the others
  stuttering. Offline lights get nothing and are checked every 2 seconds; they pick up again by
  themselves within seconds of coming back.
- **Lights:** each device has its own light; **groups** combine devices or parts of them (span or
  copy, reversed segments, several LEDs per pixel). A device shows one light at a time, as in LedFx.
- **Matrices:** rows, zig-zag wiring and rotation per light; groups of panels side by side or stacked.
- **Sound Sync only** (⋮ menu): all or chosen WLEDs get the phone's audio as WLED
  Audio Sync (volume, beat and 16 frequency channels, about 60 times a second) instead of effects,
  and play their own sound-reactive effects. Sent to each device directly, so the local-network
  rule still applies.
- **The WLED web page opens inside the app**; streaming to that device pauses meanwhile.
- **Brightness:** a master slider and one per light.

## Scenes and live control

- **Scenes** recall the look of several lights in one tap; lights left out aren't changed, unless
  they share LEDs with the scene's lights (then they are switched off, e.g. groups made later).
- **Hold to play:** a scene that runs only while pressed, then the previous look returns (strobes).
  Several can be held at once; on a light they share, the last one pressed wins.
- **Playlists:** scenes played in order or at random, each for its own time; a hold-to-play scene
  pauses the playlist, which then carries on.
- **XY pad:** drag to change the running effects live, for all lights (Scenes or Lights tab) or one
  light (its screen). Targets: Speed, Size or Intensity (each effect's own setting), Colours (glides
  through the palettes sorted by colour, also for effects with their own colours), Overall speed
  (0.25× to 4×; beat effects switch to ¼, ½, 2× or 4× time), Hue, Palette shift, Brightness,
  Saturation (grey to full colour), Strobe (steady rate, or 1–8 flashes per beat). The
  menus only offer what works on the lights that are on. The centre is the saved value, with finer
  control near it; nothing is saved.
- **Filters** on the Lights tab (lights / groups) and Scenes tab (normal / hold / playlists).
- **Effect list** with search and filters (favourites, touch, 1d / 2d, on the beat, music / no
  music); long-press an effect to star it. It opens at the current effect, and **Previous** /
  **Next** on the light's screen step through the effects it shows.

## Audio

- **Sources:** microphone, phone audio (music from other apps; some DRM-protected apps block it),
  or **tap tempo** with optional simulated sound (a drum pattern from your beat).
- **Analysis:** 32-band spectrum, bass/mid/high, kick and onset detection, tempo tracking, pitch.
- **Silence threshold** per source (LedFx's `min_volume`); the tempo pauses in silence.
- **Reactivity** (contrast between loud and quiet bands, as LedFx's peak isolation) and an
  optional **fixed sensitivity** instead of the automatic gain.

## Everything else

- **Backup and restore** of all devices, lights, groups, scenes, own presets and settings as JSON.
- **Background mode:** runs as a foreground service with the screen off, with a Stop button.
- **Look:** dark, mixer-style: blue for active controls, orange for peaks, LED dot meters.
- **Landscape and tablets:** on a wide screen the tabs move to the left side, light cards sit
  side by side, a light's screen shows its controls next to its settings, and the XY pad and touch
  screens put the pad next to their controls.
