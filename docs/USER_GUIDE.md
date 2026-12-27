# TouchFx user guide

How to set up your lights and use the app. The full list of effects and options is in
[FEATURES.md](FEATURES.md).

The app has four tabs: **Lights**, **Scenes**, **Audio** and **Devices**. At the top right are
**Start / Stop** (the engine that listens and drives the lights) and **⋮** (backup and restore).

## 1. Add your LEDs

1. Make sure the phone and your WLED controllers are on the **same Wi‑Fi**.
2. Open the **Devices** tab and tap **Add device**.
   - Controllers found on the Wi‑Fi are listed: tap **Add**.
   - Not listed? Enter its address under **Add by IP address** and tap **Connect**.
   - No hardware yet? **Add a preview strip** shows LEDs on the phone screen.
3. Tap **Start**. Each device now has its own light on the **Lights** tab.

The number of LEDs is read from WLED. To change it, tap the pencil next to the device (or use
**Number of LEDs** on the light's screen; **From WLED** reads it again). The globe
button opens the WLED web page inside the app.

**Only the sound:** to use WLED's own sound-reactive effects with the phone as the microphone,
open **⋮ → Sound Sync only…** and tick **All WLED devices** or just the ones you want. In
each of those WLEDs, open **Config → Usermods → AudioReactive**, set **Sync** mode to **Receive**
(port 11988) and pick a sound-reactive effect there. They then get no TouchFx effects (their
lights say "Sound Sync only"); the other WLEDs and preview strips carry on as usual. The sound source
and silence threshold on the **Audio** tab apply as usual.

## 2. Matrices (LED panels)

A new device is treated as a strip. If it is a matrix, tell TouchFx its shape:

1. On the **Lights** tab, tap the light.
2. Scroll down to **Matrix** and enter the number of **Rows**. TouchFx shows the result, e.g.
   "16 × 8 matrix".
3. If your panel is wired zig-zag (every second row runs backwards), switch on **Zig-zag wiring**.
   Leave it off if WLED itself is already set up as a 2D matrix.
4. Use **Rotate the matrix** if the picture is on its side or upside down.

Pick the **Matrix test** effect to check: red should start top-left and blue top-right.

## 3. Groups

A group plays one effect across several devices, or parts of them.

1. On the **Lights** tab, tap **New group**.
2. Add segments with **Add segment**: choose a device and the LEDs to use (**From LED**, **To LED**).
   **Reverse** runs that segment backwards. While the engine runs, tapping a segment lights it up
   white so you can see which LEDs it is.
3. Choose how the effect is laid out:
   - **Span:** one effect runs across all segments, in the order shown.
   - **Copy:** every segment shows the whole effect.
4. **LEDs per effect pixel** makes effects chunkier on dense strips.

**Panels as one matrix:** make a group of your panels with **Span**, open it and set **Rows** as
above. Then choose **Panels: Side by side** (each segment is one panel, left to right) or
**Stacked** (one above the other). A reversed segment is a panel turned by 180°.

A device shows **one light at a time**: turning on a group switches off the device's own light,
and the other way round.

## 4. Effects, presets and colours

Tap a light to open its screen:

- **Effect:** tap the effect name to choose another one. The list opens where the current effect
  is. To try one effect after another, use **Previous** and **Next** below the effect name: they
  go through the effects in the list's order and only those the filter chips leave (for example
  only your favourites); the count between them shows where you are. To see what the effects look
  like first, browse the [effect preview](https://dvrsy.github.io/touchfx/effects/). The list has a search field and filter
  chips: **Favourites**, **Touch**, **1d** / **2d** (strip or matrix effects; only on a matrix),
  **On the beat** (effects that follow the tempo), **Music** and **No music**. Chips that are on
  all have to match; each shows how many effects it would leave. Long-press an effect to star it
  as a favourite (long-press again to unstar). The chips and stars are remembered, but they are not
  part of backups.
- **Presets:** ready-made looks from LedFx. **Save current** keeps your own.
- **Colours:** pick a palette or your own colours.
- **Brightness** and the effect's own settings follow below. Each light remembers its settings for
  every effect.

The switch on each light turns it on or off; the slider at the top of the Lights tab dims all
lights at once.

**Strobes:** **Strobe** is the one to start with. Its large flash (the whole light, in the
palette's colours) and its small white flashes each have their own trigger: **Jump in the bass**,
**Each beat**, **Any hit** or **Steady rate** (set the flashes per second below). **BPM Strobe**
flashes in fixed parts of the beat with patterns; **Random Flash** gives random flashes in one
colour, or the same at a fixed rate. The XY pad's **Strobe** flashes any effect.

## 5. Chase and Blend

These effects are made for groups and for combining effects:

- **Segment Chase** lights the parts of a group one after another, in time with the music
  (on a single strip it splits the strip into **Parts**).
  - **Mode:** *Chase* (one part at a time), *Fill* (parts light up one after another, then it starts over),
    *Colour shift* (all parts lit, colours move along) or *Pattern* (see below).
  - **Step on:** *Tempo* (steps on the beat), *Kicks* (steps on every bass kick), or *Kick runs a
    cycle* / *Beat runs a cycle*: each kick or beat runs once through all parts, taking **Cycle
    length in beats**.
  - **Speed:** how many steps per beat (e.g. 1 per beat, 4 per beat, or only every 2nd beat).
  - **Order:** forward, backward, bounce or random. **Trail** lets parts fade out.
  - **Pattern** mode works like a drum machine. Tap **Edit pattern**: each row is a track (a
    device of the group, or a part of the strip) and each column a step, up to 16. Tap a step to
    make it loud, again for soft, and once more to switch it off. The light plays the pattern
    while you edit, and a blue frame shows the step it is on. Speed, Step on, Order and Trail
    decide how the steps play; with *Kick runs a cycle* each kick plays the pattern once.
    **Save as preset** keeps the effect's settings with the pattern; **Save as scene** keeps the
    look of your lights, pattern included.
- **Effect Chase** works the same, but the parts show other effects instead of a colour. Choose
  them under **Effects shown in the parts**; they use each light's own saved settings. In Pattern
  mode, **Which effect a part shows** set to *Per part* gives every track its own effect (track 1
  the first, track 2 the second, …); *Each step* brings the next effect with every step.
- **Blend** puts one effect over another, e.g. *Texter* (scrolling text) over a plasma. Choose a
  **Background effect** and a **Foreground effect**, a **Blend mode** and the **Amount**.

## 6. Effects played by touch

Some effects are played with your fingers. They have their own group, **Touch**, at the top of
the effect list. Names ending in **1d** are for strips (Touch Plasma, Paint, Flick), names ending
in **2d** for matrices (Touch Plasma, Paint, Ink, Lava Lamp, Touch Spotlight); a matrix light
offers both. Choose one and tap
**Play by touch**: the screen shows the light as it looks now. Touch it, with several fingers at
once if you like; the effect's settings are below the picture, so you can change them while
playing. On a strip only how far along you touch counts.

- **Touch Plasma:** the plasma's rings spread from under your finger; up to three fingers make
  three centres whose waves run through each other. **Follow** sets how quickly the centres catch
  up; **When you let go** keeps them (*Stay*) or lets them wander (*Drift*). **Speed**, **Rings**
  and **Background flow** shape it; it flows on its own, not on the beat, and **Music** lets the
  volume pack the rings closer.
- **Paint:** paint with your finger. **Brush**: *Paint*, *Erase to black* or *Wipe back to the
  base*; **Brush colour** from the palette where you paint, changing over time, or one colour;
  **Brush size** and **Soft edge**. The **Base** under the paint is the palette, a colour, black
  or a moving palette. **Start covered in black** makes the light start black, and wiping uncovers
  the base. **Fade back** lets the painting melt away (0 keeps it); **Music** makes it pulse with
  the bass. The painting is kept with the light's settings after every stroke, so **Save current**
  (presets) and **Save scene** keep it; **Clear painting** starts again.
- **Ink:** drag through the light to push the liquid and pour in ink; it curls and mixes. **Push**,
  **Finger size**, **Current** (the liquid's own swirl) and **Fade**; **Idle ink** keeps a drop
  wandering when nobody touches, **Music** lets kicks stir it.
- **Lava Lamp 2d:** wax heated at the bottom rises, cools and sinks. Touching heats the wax under
  your finger so it swells and rises from there; **Music** lets the bass heat the lamp. **Blobs**,
  **Blob size**, **Speed**, **Background glow**.
- **Touch Spotlight:** the light stays dark except circles under your fingers that show another
  effect (choose it under **Effect in the light**; it uses the light's own settings for it).
  **Circle size**, **Soft edge**, **Background** (how much shows outside), and whether a circle
  fades out or stays when you let go.
- **Flick:** swipe along the strip and a comet shoots off the way you swiped, as fast as your
  finger; a tap makes a flash. **Throw**, **Slowing**, **Tail length**, **Fade**, and **At the
  ends**: bounce, come round the other end, or run out. **Comets on kicks** throws comets in from
  the ends on the beat.
- **Record a loop:** choose how many **Bars** (1 to 16) and tap **Record**. The next beats count
  in **3, 2, 1** over the picture; recording starts on the beat after "1" and stops by itself
  after that many bars; then the effect plays what your fingers did
  as a loop, in time with the music, faster or slower as the tempo changes. Touch the light to take
  over; let go and the loop carries on. **Stop** while recording brings back the previous loop,
  **Clear** removes it. Without music, use tap tempo (Audio tab), or the recording waits for a beat.
- **Save current** (presets) and scenes keep the loop with the other settings.


## 7. Scenes and playlists

A scene saves the look of several lights and brings it back with one tap.

1. Set up your lights, open the **Scenes** tab and tap **Save scene**.
2. Choose which lights belong to the scene. Lights left out aren't changed when you play it,
   except that lights sharing LEDs with the scene's lights are switched off, just as when you turn
   a light on by hand. So a group you make later doesn't cover the scene's lights.
3. Switch on **Hold to play** for a scene that only runs while you press it; letting go brings back
   the previous look. Good for strobes. You can hold several at once with several fingers, for
   example two strobe scenes on different lights. Where they share a light, the one pressed last
   shows; let go of it and the other one shows again.

Tap a scene to switch to it. Each scene is one line: a dot with the colours of the lights it turns
on, its name, a hand for hold-to-play scenes and a tick on the scene that is playing. With **⋮** on
a scene you can rename it, update it from the current lights, change it between tap and hold, or
delete it.

**Playlists** play scenes one after another: tap **Playlist** on the Scenes tab, add scenes, set
the seconds for each and choose **In order** or **Random**. A running playlist shows the current
scene with Skip and Stop. Pressing a hold-to-play scene pauses the playlist; it carries on when you
let go of the last one.

The filter chips at the top show only normal scenes, hold-to-play scenes or playlists (on the
Lights tab: only lights or only groups).

## 8. XY pad

The XY pad changes the running effects live by dragging a finger. Open it from:

- the **Scenes** tab: **XY pad** button (works on all lights),
- the **Lights** tab: **XY pad** next to the filter (all lights),
- a light's screen: the four-arrow button at the top (only that light).

Choose what each axis changes under **X ↔** and **Y ↕**:

- **Speed, Size, Intensity:** each effect's own setting, for effects that have one.
- **Colours:** glides through the palettes, sorted by colour, blending from one into the next.
- **Overall speed:** runs effects 0.25× to 4×. Effects that follow the beat (such as Bar) switch to
  quarter, half, double or quadruple time, so they stay on the beat. Effects that only follow the
  sound (meters, bands, spectrum) can't be sped up.
- **Hue** and **Brightness:** work on every light.
- **Saturation:** left takes the colour out (grey at the edge), right makes colours stronger.
- **Strobe:** flashes the lights. Left of the centre at a steady rate, from slow to fast; right of
  it on the beat, with 1, 2, 4 or 8 flashes per beat.
- **Palette shift:** slides the colours along the palette, for effects that draw from it.

The menus only offer what works on at least one light that is on; "(1 of 3)" means it works on one
of three. If a choice doesn't work on the lights that are on now (say, Speed while only Energy
runs), that axis does nothing, and your choice comes back once it works again.

The centre leaves everything as saved. Close to the centre nothing changes, small moves change a
little, and towards the edges a setting goes to its minimum or maximum. Lifting your finger
returns to normal unless **Hold position** is on. Nothing is saved.

## 9. Audio

On the **Audio** tab, choose what the lights listen to:

- **Mic:** sound in the room.
- **Phone:** music playing on this phone (Spotify, YouTube, …). Android asks for permission once;
  some apps block it.
- **Tap:** you tap the beat (4 or more taps). Beat effects follow your taps; with **Simulate sound**
  the other effects move to a made-up drum pattern.

**Silence threshold:** lights stay dark while the level is below the marker. Set it just above the
background noise. **Reactivity:** higher makes loud parts stand out more against quiet ones (and
more kicks and hits count); lower gives calmer, fuller light. **Fixed sensitivity:** normally
TouchFx adjusts to how loud the music is, so even quiet music lights up fully. Switch it on and
set **Sensitivity** if background noise or quiet passages should stay dim.

## 10. Backup and restore

**⋮ → Back up to file…** saves all devices, lights, groups, scenes, your presets and settings as
one JSON file. **⋮ → Restore from file…** loads it again (it replaces the current setup).

## Tips

- **Nothing happens:** tap **Start**; check that the light is switched on and the Audio tab shows
  "Listening", not "Silence" (lower the silence threshold).
- **WLED not found:** same Wi‑Fi? Add it by IP address (shown in the WLED app or your router).
- **"Offline" under a device or light:** the WLED controller doesn't answer: is it switched on,
  and is its address still right? The warning appears after two missed checks, about 10 to 20
  seconds. Meanwhile the other lights carry on without stuttering. When it answers again, it
  gets the effect back within a few seconds by itself; there's no need to restart.
- **"Not on this network · nothing is sent":** the phone isn't connected to the network that
  device is on (for example you're away from home on mobile data). TouchFx then sends it nothing,
  so it doesn't use mobile data. It works over Wi-Fi, Ethernet and the phone's own hotspot.
- **Matrix looks scrambled:** check **Rows**, **Zig-zag wiring** and, for groups, **Side by side** /
  **Stacked**, using the Matrix test effect.
- **Landscape:** turn the phone sideways and TouchFx uses the width: the tabs move down the
  left side (with **New group**, **Save scene** or **Add device** at the top), a light's preview
  and effect sit on the left and its settings on the right, and the XY pad and touch screens put
  the pad on the left. On a tablet this is the normal layout.
- **Running in the background:** TouchFx keeps running with the screen off and shows a
  notification with a Stop button.
