# Credits and licences

TouchFx is licensed under the **GNU General Public License v3.0** ([LICENSE](https://github.com/dvrsy/touchfx/blob/main/LICENSE)).

## LedFx Mobile

TouchFx is a fork of [LedFx Mobile](https://github.com/mahatosourav00/ledfx-mobile) by Sourav
Mahato, a native Android port of LedFx (forked at its version 0.3.0, November 2026). TouchFx is a
modified version of it, changed from November 2026 on.

## LedFx

Effects, setting names and ranges, gradients and the built-in presets are adapted from
[LedFx](https://github.com/LedFx/LedFx) by the LedFx developers, licensed under the GPL-3.0. The
presets are generated from LedFx's `presets.py` (`tools/convert_ledfx_presets.py`).

Twinklefox follows LedFx's own version, which is inspired by Mark Kriegsman's TwinkleFOX for
FastLED and WLED's `twinklefox_base`.

## FastNoiseLite

Noise and Smoke use a Kotlin port of part of [FastNoiseLite](https://github.com/Auburn/FastNoiseLite)
(OpenSimplex2 in 3D and fractal octaves, `effects/FastNoise.kt`) by Jordan Peck and contributors,
licensed under the MIT License, the same library LedFx uses through pyfastnoiselite.

## Techniques

Ink's liquid follows the method of Jos Stam's paper "Stable Fluids" (SIGGRAPH 1999); the code is
TouchFx's own.

## WLED

The 37 WLED effects (Blink, Blink Rainbow, Bpm, Lightning, Gravfreq, Puddlepeak and the matrix
effects listed below) and their helper functions (`effects/Wled.kt`) are ported from [WLED](https://github.com/wled/WLED),
© 2016-present Christian Schwinne and individual WLED contributors, licensed under the EUPL v. 1.2
or later and used here under the GPL-3.0 via the EUPL's compatibility clause. Effect authors as
WLED credits them:

| Effect | Authors |
|---|---|
| Gravfreq, Puddlepeak | Andrew Tuline |
| Blobs | Stepko, adapted by Blaz Kristan |
| Octopus | Stepko and Sutaburosu, adapted by @blazoncek |
| Soap | Stepko (idea by Stefan Petrick), adapted by @blazoncek, optimised by @dedehai |
| Tartan | Elliott Kember, modified by Andrew Tuline |
| Black Hole, Drift, Frizzles, Plasma Ball | Stepko, modified by Andrew Tuline (Plasma Ball optimised by softhack007) |
| Colored Bursts, DNA Spiral, Hiphotic, Pulser, Sindots, Sun Radiation | ldirko, modified by Andrew Tuline |
| DNA | ldirko, updated by Preyy, WLED conversion by Andrew Tuline |
| Firenoise, Julia, Lissajous | Andrew Tuline |
| Metaballs | Stefan Petrick, adapted by Andrew Tuline |
| Polar Lights | Kostyantyn Matviyevskyy, modified by Andrew Tuline and @dedehai |
| Squared Swirl, Swirl | Mark Kriegsman, modified by Andrew Tuline |
| Waverly | Stepko, modified by Andrew Tuline |
| Spaceships, Ghost Rider | stepko, adapted by Blaz Kristan |
| Crazy Bees, Drift Rose | stepko, adapted by Blaz Kristan, improved by @dedehai |
| Rotozoomer | ldirko, adapted by Blaz Kristan |
| Distortion Waves | ldirko |
| Waving Cell | Stepko, adapted by @blazoncek, improved by @dedehai |
| Funky Plank | adapted by Will Tatam |
| Blink, Blink Rainbow, Bpm, Lightning | WLED contributors |

Many of the matrix effects first appeared on the Soulmate Lights editor
(editor.soulmatelights.com). `wu_pixel` (soft pixels) is by u/sutaburosu.

The Audio Sync packets (`engine/AudioSync.kt`) follow the packet layout and frequency channels
of WLED's AudioReactive usermod (`audio_reactive.h`); the code is TouchFx's own.

## FastLED

WLED's beat, easing and scaling helpers used by these effects derive from
[FastLED](https://github.com/FastLED/FastLED):

```
The MIT License (MIT)

Copyright (c) 2013 FastLED modified by @dedehai

Permission is hereby granted, free of charge, to any person obtaining a copy of
this software and associated documentation files (the "Software"), to deal in
the Software without restriction, including without limitation the rights to
use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
the Software, and to permit persons to whom the Software is furnished to do so,
subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER
IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

## TouchFx's own

The pixel font (`effects/PixelFont.kt`), the icons, Segment Chase, Effect Chase, Blend's layer modes,
scenes, playlists, tap tempo and the XY pad were written for this project.
