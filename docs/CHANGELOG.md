# Changelog

## TouchFx 0.5.0 (2026-12-27)

- **Click through effects:** **Previous** and **Next** below a light's effect switch straight to
  the effect before or after it, in the order of the effect list and keeping its filter chips
  (such as Favourites). The effect list now opens where the current effect is, not at the top.
- **Several hold-to-play scenes at once:** hold two or more with several fingers, for example
  two strobes on different lights. Where they share a light the last one pressed shows, and
  letting go of it brings back the one underneath; after the last one, everything is as before.
  Before, pressing a second one let go of the first.
- **Landscape:** turned sideways (and on tablets), the tabs move to a rail on the left, light
  cards sit side by side, a light's screen shows preview and effect next to its settings, and the
  XY pad and touch screens put the pad beside their controls. Buttons no longer end up under the
  system's navigation buttons or the camera cutout.
- **Smaller light cards:** on the Lights tab, a light's effect and colours are now a line under
  its name (with a dot showing the palette) instead of two large buttons that only opened the
  light. Effects that use their own colours show just the effect. Lights that are switched off
  or offline leave out their preview, so the cards are shorter still.
- **The Lights and Scenes tabs stay where you were:** coming back from a light's screen (or
  another tab) no longer jumps to the top.
- **Compact scene tiles:** each scene is now one line, with a dot in the colours of its lights,
  its name, a hand for hold-to-play and a tick on the active scene, instead of a stack of colour
  bars and a "3 lights · 7 off" line. Many more scenes fit on the screen, also in landscape.
- **Crawler and Lava lamp stay smooth however long they run.** The bass changed their speed in a
  way that made the picture jump further the longer TouchFx had run; after an hour Crawler was
  noise. Crawler's **Chop** now also does what it says: the bright bands move over all the
  colours, so Crawler looks more colourful than before (as in LedFx).
- **WLED's own page in the app:** its settings menu no longer collapses to nothing on some
  phones, settings pages keep their layout whatever the system font size (pinch to zoom), the
  phone's dark mode no longer hides text, and the keyboard no longer covers the field you type in.
  Thanks to LedFx Mobile, where these fixes come from.
- **Audio: Reactivity instead of Sensitivity.** The old Sensitivity slider did little, because
  the automatic gain undid it. **Reactivity** now sets how far loud bands stand out from quiet ones,
  the way LedFx does (its middle is LedFx's default), so effects show more contrast than before.
  New **Fixed sensitivity** switch: a set level instead of the automatic gain, so background noise
  isn't raised to full. Energy's bars are no longer stretched 1.6 times (they filled the strip
  too easily). Thanks to LedFx Mobile 0.4.4, where this comes from.
- **Effect fixes from LedFx:** **Fire** is orange with white tips and brighter, as in LedFx (it
  was drawn at half its brightness). **Equalizer2d** is dark in silence (its bottom row stayed lit)
  and its bars are as tall as their volume, no longer one row taller. **Concentric** with a
  Gradient scale below 1 repeats its rings instead of showing one colour. **Scan Multi** without
  Bounce goes on where a round ends instead of jumping back to the start. **Bands, Bands Matrix
  and Equalizer** show levels on lights with only a few LEDs: the LED at the end of a band is as
  bright as the band reaches into it.
- **New settings from LedFx:** **Faster roll with bass** on every music effect with a gradient
  roll: while the bass is loud the colours roll up to 1 + this many times as fast (needs Gradient
  roll above 0). **Bar: Swap the two halves**, so two Bars started together move against each
  other. On lights with fewer than 50 LEDs, gradient roll is now as slow as on one with 50, so it
  doesn't flicker through the colours.
- **Strobe does it all:** choose what fires its large flash and its small white flashes, each on
  its own: **Jump in the bass** (as before), **Each beat**, **Any hit** or **Steady rate**, with
  the flashes per second. So a steady strobe in the palette's colours no longer needs Random
  Flash, which keeps its own Fixed rate as before. LedFx's presets with kick, snare or hi-hat
  triggers use the nearest TouchFx hears.
- **Texter animations:** besides scrolling (now also left to right) the text can be a
  **Carousel** (the words on a turning ring, the front one largest), **Pulse** (one word at a time,
  growing with the bass) or **Fade** (one word at a time, fading into the next), as in LedFx.
  **Turn of each word** sets how long each word has.
- **New effects from LedFx:** **Twinklefox** (strip: LEDs twinkle in random colours, more and
  faster with the bass; 4 presets), **Waterfall** (matrix: the sound from bass to treble falling
  down as time passes; 4 presets) and **Bleep** (matrix: a scrolling graph of the bass, as points,
  lines or filled; 1 preset).
- **Five more matrix effects from LedFx:** **Digital Rain** (falling lines of code, faster with
  the music; 5 presets), **Game of Life** (Conway's cells, stepping faster with the sound, new
  shapes on each kick; starts again when it dies or repeats), **Flame** (flames in three colours
  for bass, mids and highs; 6 presets), **Noise** (soft drifting clouds of colour that zoom with
  the bass; 3 presets) and **Smoke** (the same with finer, smoky detail; 4 presets).
- **27 matrix effects from WLED:** Black Hole, Colored Bursts, Crazy Bees, Distortion Waves, DNA,
  DNA Spiral, Drift, Drift Rose, Firenoise, Frizzles, Ghost Rider, Hiphotic, Julia, Lissajous,
  Metaballs, Plasma Ball, Polar Lights, Pulser, Rotozoomer, Sindots, Spaceships, Squared Swirl,
  Sun Radiation and Waving Cell, and the sound-reactive Swirl, Waverly and Funky Plank, with
  WLED's sliders and options. **Blobs** now follows Palette shift on the XY pad.
- **Effect preview online:** a web page plays all 105 effects on a simulated strip or matrix, made
  from the app's own effect code: <https://dvrsy.github.io/touchfx/effects/>. The documentation
  is now a website too, at <https://dvrsy.github.io/touchfx/>.

## TouchFx 0.4.0 (2026-12-10)

- **Sound Sync only:** under **⋮ → Sound Sync only…**, pick all or some WLEDs to
  get the phone's audio instead of TouchFx effects (WLED Audio Sync), so they play their own
  sound-reactive effects. Saved with each device and in backups.
- **Lights that stop answering no longer make the others stutter.** Before, a WLED that was
  switched off or dropped off the Wi-Fi while getting effects could freeze all lights for over a
  second at a time. Offline lights now get nothing and are checked every 2 seconds, so they pick
  up again within seconds of coming back.
- **XY pad:** with one light running, the line under the axis menus now reads "the one running
  light" instead of "all 1 running lights".

## TouchFx 0.3.0 (2026-12-08)

- **Segment Chase: new Pattern mode**, like a drum machine. Each device of a group (or part of a
  strip) is a track; a grid of up to 16 steps says which tracks light up on each step, loud or
  soft. Tap **Edit pattern** to change it while the light plays it. Speed, Step on, Order and
  Trail work as in the other modes, and so does the XY pad. The pattern is part of the effect's
  settings, so presets, scenes and backups keep it; the editor saves either directly.
- **New matrix effect Touch Plasma**, played live: tap **Play by touch** and drag on a picture
  of the light; the plasma's rings spread from under your finger, up to three fingers at once.
  When you let go the centres stay or drift slowly. It flows on its own, not on the beat; the
  volume can push it if you like. **Record** counts in 3, 2, 1, keeps what your fingers do for 1 to
  16 bars and plays it as a loop that follows the tempo; presets and scenes keep the loop.
- **More effects played by touch**, each with Play by touch and loop recording: **Paint** (matrix
  and strip; brushes paint, erase to black or wipe back to the base; the painting is kept with the
  settings, so presets and scenes keep it), **Ink** (swirling liquid your fingers stir),
  **Lava Lamp 2d** (touching heats the wax), **Touch Spotlight** (circles of light show another
  effect), **Touch Plasma** for strips and **Flick** (swipe to shoot comets along a strip).
- **Touch effects have their own group**, at the top of the effect list. Their names end in
  **1d** (for strips) or **2d** (for matrices).
- **Effect list with search and filters:** chips for Favourites, Touch, 1d / 2d (on matrices),
  On the beat, Music and No music narrow the list together; a search field finds effects by name
  or description. Long-press an effect to star it as a favourite.
- **Lights are only sent over the local network:** frames go only to devices on a network the
  phone is directly connected to (Wi-Fi, Ethernet or its own hotspot), so streaming can no longer
  use mobile data when you're away from home. Address lookups moved off the render loop, so a
  device that's switched off can't make the other lights stutter.
- **Offline devices are marked:** a device that doesn't answer shows **Offline** on the Devices
  tab, and its lights (or groups) say so on the Lights tab.
- **Effect Chase: Pattern mode** too. The tracks show effects instead of a colour: each track its
  own effect (*Per part*), or the next effect with every step (*Each step*).

## TouchFx 0.2.0 (2026-11-27)

- **Fixed:** scenes stopped working after groups were made or their segments changed: a newer
  group stayed on and covered the scene's lights. Playing a scene now switches off lights that
  share LEDs with its lights, as turning a light on by hand does; a held scene brings them back
  when released, and a scene card is only highlighted when nothing covers it
  ([#1](https://github.com/dvrsy/touchfx/issues/1)).
- **XY pad** ([#2](https://github.com/dvrsy/touchfx/issues/2)):
  - The axis menus only offer what works on at least one light that is on, with "(1 of 3)" when it
    works on only some. A saved choice that doesn't work right now does nothing until it does.
  - Overall speed now works on effects that follow the beat (Bar, Multicolor Bar, BPM Strobe,
    Segment Chase, Effect Chase: quarter, half, double or quadruple time) and on effects that move
    a step per frame (Scroll, Water, PlasmaWled2d). It is no longer offered for effects that only
    follow the sound, where it did nothing.
  - Palette shift is only offered for effects that draw from the palette.
  - Colours glides through the palettes sorted by colour, blending one into the next, instead of
    jumping through them in list order.
  - Finer control: nothing changes close to the centre, and small moves change less.
  - New: **Saturation** (grey to full colour) and **Strobe** (a steady rate from slow to fast, or
    1, 2, 4 or 8 flashes per beat), for every light.

## TouchFx 0.1.0 (2026-11-26)

First public version, an early preview.

- **62 effects:** LedFx's strip and matrix effects, 10 from WLED, and TouchFx's own Segment Chase,
  Effect Chase and Blend; 110 LedFx presets.
- **Lights:** WLED devices and parts of them, groups across several devices, matrices with
  side-by-side or stacked panels.
- **Scenes:** normal, hold-to-play and playlists (in order or shuffled, time per scene).
- **XY pad** to change speed, size, intensity, colours, hue, palette, brightness and overall speed
  of the running effects live, for all lights or one.
- **Audio:** microphone, phone audio or tap tempo (with simulated sound); silence threshold; kick
  and tempo tracking.
- **WLED:** automatic discovery, DDP streaming, the WLED web page inside the app.
- Backup and restore of everything as a JSON file; dark, mixer-style interface.

The full list is in [FEATURES.md](FEATURES.md).
