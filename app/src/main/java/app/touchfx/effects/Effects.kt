package app.touchfx.effects

import app.touchfx.effects.EffectCategory.AMBIENT
import app.touchfx.effects.EffectCategory.ATMOSPHERIC
import app.touchfx.effects.EffectCategory.BANDS
import app.touchfx.effects.EffectCategory.BPM
import app.touchfx.effects.EffectCategory.CLASSIC
import app.touchfx.effects.EffectCategory.EXTRA
import app.touchfx.effects.EffectCategory.MATRIX
import app.touchfx.effects.EffectCategory.WLED
import app.touchfx.effects.EffectCategory.SIMPLE
import app.touchfx.effects.EffectCategory.TOUCH

/**
 * The effect catalogue. Ids and setting keys follow LedFx so its presets apply directly.
 * Implementations live in EffectsClassic.kt, EffectsAtmospheric.kt, EffectsMore.kt, Effects2D.kt and Wled.kt.
 */
object Effects {
    private val roll = FloatParam("gradient_roll", "Gradient roll", 0f, 10f, 0f)
    /** LedFx #2511: the gradient rolls up to 1 + this times as fast while the bass is loud. */
    private val rollBass = FloatParam("gradient_roll_bass", "Faster roll with bass", 0f, 10f, 0f)
    private val modulation = listOf(
        BoolParam("modulate", "Modulate", false),
        ChoiceParam("modulation_effect", "Modulation", listOf("sine", "breath"), "sine"),
        FloatParam("modulation_speed", "Modulation speed", 0.01f, 1f, 0.5f),
    )
    private fun range(default: String = "Lows (beat+bass)") =
        ChoiceParam("frequency_range", "Frequency range", FREQUENCY_RANGES, default)
    private val easing = listOf("ease_in_out", "ease_in", "ease_out", "linear")
    private const val PLASMA_HINT = "Touch and drag: the plasma's rings spread from under your finger. Up to three " +
        "fingers make three centres whose waves run through each other. Let go and they stay or drift."
    private const val PAINT_HINT = "Paint with your finger, several at once if you like. Choose the brush and the " +
        "base below. The painting is kept with the light's settings after each stroke, so presets and scenes keep it."
    val STROBE_FREQUENCIES = listOf("1/1 (.,. )", "1/2 (.-. )", "1/4 (.o. )", "1/8 (◉◡◉ )", "1/16 (◉﹏◉ )", "1/32 (⊙▃⊙ )")

    val all: List<EffectInfo> = listOf(
        // ---------------------------------------------------------------- Classic
        EffectInfo("energy", "Energy", CLASSIC, "Bass, mids and highs grow as coloured bars", listOf(
            ColorParam("color_lows", "Lows colour", 0xFF0000),
            ColorParam("color_mids", "Mids colour", 0x00FF00),
            ColorParam("color_high", "Highs colour", 0x0000FF),
            FloatParam("sensitivity", "Sensitivity", 0.3f, 0.99f, 0.6f),
            ChoiceParam("mixing_mode", "Mixing", listOf("additive", "overlap"), "additive"),
            BoolParam("color_cycler", "New colours on beats", false),
        ) + commonParams(blur = 4f, mirror = true), usesGradient = false) { Energy() },
        EffectInfo("spectrum", "Spectrum", CLASSIC, "Each colour channel shows a different view of the spectrum", listOf(
            IntParam("rgb_mix", "Colour mix", 0, 5, 0),
        ) + commonParams(), usesGradient = false) { Spectrum() },
        EffectInfo("wavelength", "Wavelength", CLASSIC, "Gradient lit up by the frequencies under each LED",
            listOf(roll, rollBass) + commonParams(blur = 3f)) { Wavelength() },
        EffectInfo("scroll", "Scroll", CLASSIC, "Lows, mids and highs scroll down the strip", listOf(
            IntParam("speed", "Speed", 1, 10, 3),
            FloatParam("decay", "Decay", 0.8f, 1f, 0.97f),
            FloatParam("threshold", "Threshold", 0f, 1f, 0f),
            ColorParam("color_lows", "Lows colour", 0xFF0000),
            ColorParam("color_mids", "Mids colour", 0x00FF00),
            ColorParam("color_high", "Highs colour", 0x0000FF),
        ) + commonParams(blur = 3f, mirror = true), usesGradient = false) { Scroll() },
        EffectInfo("scroll_plus", "Scroll+", CLASSIC, "Smoother, time-based Scroll", listOf(
            FloatParam("scroll_per_sec", "Scroll speed", 0.01f, 2f, 0.7f),
            FloatParam("decay_per_sec", "Decay", 0f, 2f, 0.5f),
            FloatParam("threshold", "Threshold", 0f, 1f, 0f),
            ColorParam("color_lows", "Lows colour", 0xFF0000),
            ColorParam("color_mids", "Mids colour", 0x00FF00),
            ColorParam("color_high", "Highs colour", 0x0000FF),
        ) + commonParams(blur = 3f, mirror = true), usesGradient = false) { ScrollPlus() },
        EffectInfo("power", "Power", CLASSIC, "Spectrum background, bass bar and sparks on hits", listOf(
            ColorParam("sparks_color", "Sparks colour", 0xFFFFFF),
            FloatParam("bass_decay_rate", "Bass decay", 0f, 1f, 0.05f),
            FloatParam("sparks_decay_rate", "Sparks decay", 0f, 1f, 0.15f),
            roll, rollBass,
        ) + commonParams(mirror = true)) { Power() },
        EffectInfo("magnitude", "Magnitude", CLASSIC, "Whole gradient brightens with one frequency range",
            listOf(range(), roll, rollBass) + commonParams()) { Magnitude() },
        EffectInfo("pitchSpectrum", "Pitch Spectrum", CLASSIC, "Colour follows the musical note being played", listOf(
            FloatParam("fade_rate", "Fade rate", 0f, 1f, 0.15f),
            FloatParam("responsiveness", "Responsiveness", 0f, 1f, 0.15f),
            roll, rollBass,
        ) + commonParams(blur = 1f, mirror = true)) { PitchSpectrum() },
        EffectInfo("blade_power_plus", "Blade Power+", CLASSIC, "Rainbow bar that shoots up with the music", listOf(
            FloatParam("decay", "Decay", 0f, 1f, 0.7f),
            FloatParam("multiplier", "Multiplier", 0f, 1f, 0.5f),
            ColorParam("background_color", "Background", 0x000000),
            range(), roll, rollBass,
        ) + commonParams(blur = 2f)) { BladePowerPlus() },
        EffectInfo("rain", "Rain", CLASSIC, "Drops fall where lows, mids and highs hit", listOf(
            ColorParam("lows_color", "Lows colour", 0xFFFFFF),
            ColorParam("mids_color", "Mids colour", 0xFF0000),
            ColorParam("high_color", "Highs colour", 0x0000FF),
            ChoiceParam("pulse_strip", "Pulse whole strip on", listOf("Off", "Lows", "Mids", "Highs"), "Off"),
            FloatParam("lows_sensitivity", "Lows sensitivity", 0.03f, 0.3f, 0.1f),
            FloatParam("mids_sensitivity", "Mids sensitivity", 0.03f, 0.3f, 0.05f),
            FloatParam("high_sensitivity", "Highs sensitivity", 0.03f, 0.3f, 0.1f),
        ) + commonParams(mirror = true), usesGradient = false) { Rain() },
        EffectInfo("real_strobe", "Strobe", CLASSIC, "Whole-light flashes plus white strobes, on the bass, the beat, hits or at a steady rate", listOf(
            FloatParam("color_step", "Colour step", 0f, 0.25f, 0.0625f),
            FloatParam("bass_strobe_decay_rate", "Bass strobe decay", 0f, 1f, 0.5f),
            ColorParam("strobe_color", "Strobe colour", 0xFFFFFF),
            IntParam("strobe_width", "Strobe width (LEDs)", 0, 1000, 10),
            FloatParam("strobe_decay_rate", "Strobe decay", 0f, 1f, 0.5f),
            FloatParam("color_shift_delay", "Colour shift delay (s)", 0f, 1f, 1f),
            ChoiceParam("bass_strobe_trigger", "Large flash on", RealStrobe.TRIGGERS, "volume beat", RealStrobe.TRIGGER_LABELS),
            ChoiceParam("strobe_trigger", "Small flashes on", RealStrobe.TRIGGERS, "onset", RealStrobe.TRIGGER_LABELS),
            FloatParam("strobe_rate", "Steady rate (flashes per second)", 0.5f, 25f, 4f),
        ) + commonParams()) { RealStrobe() },
        EffectInfo("scan", "Scan", CLASSIC, "Blocks sweep back and forth, pushed by the music", listOf(
            BoolParam("bounce", "Bounce", true),
            IntParam("scan_width", "Width (%)", 1, 100, 30),
            IntParam("speed", "Speed", 0, 100, 50),
            ColorParam("color_scan", "Colour", 0xFF0000),
            range(),
            FloatParam("multiplier", "Multiplier", 0f, 5f, 3f),
            BoolParam("color_intensity", "Brightness follows music", true),
            BoolParam("use_grad", "Use gradient", false),
            BoolParam("full_grad", "Full gradient", false),
            IntParam("count", "Count", 1, 10, 1),
        ) + commonParams(blur = 3f)) { Scan(false) },
        EffectInfo("scan_and_flare", "Scan and Flare", CLASSIC, "Scan that throws off white flares on peaks", listOf(
            BoolParam("bounce", "Bounce", true),
            IntParam("scan_width", "Width (%)", 1, 100, 30),
            IntParam("speed", "Speed", 0, 100, 50),
            IntParam("sparkles_max", "Max flares", 1, 20, 10),
            FloatParam("sparkles_size", "Flare size", 0.01f, 0.3f, 0.1f),
            FloatParam("sparkles_time", "Flare time (s)", 0.01f, 2f, 1f),
            FloatParam("sparkles_threshold", "Flare threshold", 0.1f, 0.9f, 0.6f),
            ColorParam("color_scan", "Colour", 0xFF0000),
            range(),
            FloatParam("multiplier", "Multiplier", 0f, 5f, 3f),
            BoolParam("color_intensity", "Brightness follows music", true),
            BoolParam("use_grad", "Use gradient", false),
        ) + commonParams(blur = 3f)) { Scan(true) },
        EffectInfo("scan_multi", "Scan Multi", CLASSIC, "Three scanners for lows, mids and highs", listOf(
            BoolParam("bounce", "Bounce", true),
            IntParam("scan_width", "Width (%)", 1, 100, 30),
            IntParam("speed", "Speed", 0, 100, 50),
            ColorParam("color_low", "Lows colour", 0xFF0000),
            ColorParam("color_mid", "Mids colour", 0x00FF00),
            ColorParam("color_high", "Highs colour", 0x0000FF),
            FloatParam("multiplier", "Multiplier", 0f, 5f, 3f),
            BoolParam("color_intensity", "Brightness follows music", true),
            BoolParam("use_grad", "Use gradient", false),
            ChoiceParam("input_source", "Input", listOf("Power", "Melbank"), "Power"),
            FloatParam("attack", "Attack", 0.01f, 0.99f, 0.9f),
            FloatParam("decay", "Decay", 0.01f, 0.99f, 0.7f),
            BoolParam("filter", "Smooth input", false),
        ) + commonParams(blur = 3f)) { ScanMulti() },
        EffectInfo("spotlight", "Spotlight", CLASSIC, "Club-style spots that pop up with the music", listOf(
            FloatParam("spot_width", "Spot width (%)", 0.5f, 100f, 8f),
            FloatParam("fade_time", "Fade time (s)", 0.05f, 8f, 0.8f),
            IntParam("max_active_spots", "Max spots", 1, 128, 28),
            BoolParam("use_gradient", "Use gradient", true),
            FloatParam("gradient_speed", "Gradient speed", 0f, 3f, 0.12f),
            FloatParam("spot_color_span", "Colour spread", 0f, 1f, 0.08f),
            ColorParam("center_color", "Centre colour", 0xFFFFFF),
            ColorParam("edge_color", "Edge colour", 0x4AA3FF),
        ) + commonParams()) { Spotlight() },

        // ---------------------------------------------------------------- Beat synced
        EffectInfo("bar", "Bar", BPM, "A bar wipes or bounces in time with the beat", listOf(
            ChoiceParam("mode", "Mode", listOf("bounce", "wipe", "in-out"), "wipe"),
            ChoiceParam("ease_method", "Easing", easing, "ease_out"),
            FloatParam("color_step", "Colour step", 0.0625f, 0.5f, 0.125f),
            ChoiceParam("beat_skip", "Skip beats", listOf("none", "odds", "even"), "none"),
            FloatParam("beat_offset", "Beat offset", 0f, 1f, 0f),
            ChoiceParam("skip_every", "Skip every", listOf("1", "2"), "1"),
            BoolParam("invert", "Swap the two halves", false),
            roll, rollBass,
        ) + commonParams()) { Bar() },
        EffectInfo("multiBar", "Multicolor Bar", BPM, "Colours wipe across the strip each beat", listOf(
            ChoiceParam("mode", "Mode", listOf("cascade", "wipe"), "wipe"),
            ChoiceParam("ease_method", "Easing", easing, "linear"),
            FloatParam("color_step", "Colour step", 0.0625f, 0.5f, 0.125f),
            roll, rollBass,
        ) + commonParams()) { MultiBar() },
        EffectInfo("strobe", "BPM Strobe", BPM, "Strobe locked to the tempo", listOf(
            ChoiceParam("strobe_frequency", "Frequency", STROBE_FREQUENCIES, STROBE_FREQUENCIES[1]),
            FloatParam("strobe_decay", "Strobe decay", 1f, 10f, 1.5f),
            FloatParam("beat_decay", "Beat decay", 0f, 10f, 2f),
            ChoiceParam("strobe_pattern", "Pattern", listOf("****", "*.*.", ".*.*", "*...", "...*"), "****"),
            roll, rollBass,
        ) + commonParams()) { BpmStrobe() },
        EffectInfo("segment_chase", "Segment Chase", BPM,
            "Lights a group's devices (or parts of a strip) one after another, in time with the beat", listOf(
            ChoiceParam("mode", "Mode", listOf("Chase", "Fill", "Colour shift", "Pattern"), "Chase"),
            PatternParam("pattern", "Pattern"),
            ChoiceParam("step_on", "Step on", SegmentChase.STEP_ON, "Tempo"),
            ChoiceParam("speed", "Speed", SegmentChase.SPEEDS.keys.toList(), "1 per beat"),
            FloatParam("cycle_length", "Cycle length in beats (\"runs a cycle\")", 0.1f, 2f, 0.5f),
            ChoiceParam("order", "Order", listOf("Forward", "Backward", "Bounce", "Random"), "Forward"),
            FloatParam("trail", "Trail (fade out)", 0f, 1f, 0.3f),
            BoolParam("one_color", "One colour instead of the gradient", false),
            ColorParam("color", "Colour", 0xFF0050),
            IntParam("parts", "Parts on a single strip", 2, 16, 4),
            roll, rollBass,
        )) { SegmentChase() },
        EffectInfo("effect_chase", "Effect Chase", BPM,
            "Like Segment Chase, but the parts show other effects instead of a colour", listOf(
            EffectListParam("effects", "Effects shown in the parts", "rainbow,fire"),
            ChoiceParam("effect_per", "Which effect a part shows", listOf("Each step", "Per part"), "Each step"),
            ChoiceParam("mode", "Mode", listOf("Chase", "Fill", "Effect shift", "Pattern"), "Chase"),
            PatternParam("pattern", "Pattern"),
            ChoiceParam("step_on", "Step on", SegmentChase.STEP_ON, "Tempo"),
            ChoiceParam("speed", "Speed", SegmentChase.SPEEDS.keys.toList(), "1 per beat"),
            FloatParam("cycle_length", "Cycle length in beats (\"runs a cycle\")", 0.1f, 2f, 0.5f),
            ChoiceParam("order", "Order", listOf("Forward", "Backward", "Bounce", "Random"), "Forward"),
            FloatParam("trail", "Trail (fade out)", 0f, 1f, 0.3f),
            IntParam("parts", "Parts on a single strip", 2, 16, 4),
        ), composite = true) { EffectChase() },

        // ---------------------------------------------------------------- Atmospheric
        EffectInfo("fire", "Fire", ATMOSPHERIC, "Flames fed by the bass", listOf(
            FloatParam("speed", "Speed", 0.00001f, 0.5f, 0.04f),
            FloatParam("color_shift", "Colour shift", 0f, 1f, 0.15f),
            IntParam("intensity", "Intensity", 1, 30, 8),
            FloatParam("fade_chance", "Fade chance", 0.05f, 1f, 0.5f),
            roll, rollBass,
        ) + commonParams()) { Fire() },
        EffectInfo("block_reflections", "Block Reflections", ATMOSPHERIC, "Shifting reflected blocks of colour", listOf(
            FloatParam("speed", "Speed", 0.00001f, 1f, 0.5f),
            FloatParam("reactivity", "Reactivity", 0.00001f, 1f, 0.5f), roll, rollBass,
        ) + commonParams()) { BlockReflections() },
        EffectInfo("crawler", "Crawler", ATMOSPHERIC, "Crawling, swaying waves", listOf(
            FloatParam("speed", "Speed", 0.00001f, 1f, 0.5f),
            FloatParam("reactivity", "Reactivity", 0.00001f, 1f, 0.25f),
            FloatParam("sway", "Sway", 0.00001f, 50f, 20f),
            FloatParam("chop", "Chop", 0.00001f, 100f, 30f),
            FloatParam("stretch", "Stretch", 0.00001f, 10f, 2.5f), roll, rollBass,
        ) + commonParams()) { Crawler() },
        EffectInfo("energy2", "Energy 2", ATMOSPHERIC, "Pulsing waves pushed by the bass", listOf(
            FloatParam("speed", "Speed", 0.00001f, 1f, 0.1f),
            FloatParam("reactivity", "Reactivity", 0.00001f, 1f, 0.2f), roll, rollBass,
        ) + commonParams()) { Energy2() },
        EffectInfo("glitch", "Glitch", ATMOSPHERIC, "Jittery digital patterns", listOf(
            FloatParam("speed", "Speed", 0.00001f, 10f, 0.5f),
            FloatParam("reactivity", "Reactivity", 0.00001f, 1f, 0.2f),
            FloatParam("saturation_threshold", "Saturation", 0f, 1f, 1f), roll, rollBass,
        ) + commonParams()) { Glitch() },
        EffectInfo("lava_lamp", "Lava lamp", ATMOSPHERIC, "Slow blobs of colour", listOf(
            FloatParam("speed", "Speed", 0.1f, 15f, 7f),
            FloatParam("contrast", "Contrast", 0f, 1f, 0.6f),
            FloatParam("reactivity", "Reactivity", 0.00001f, 0.9f, 0.3f), roll, rollBass,
        ) + commonParams()) { LavaLamp() },
        EffectInfo("marching", "Marching", ATMOSPHERIC, "Bands of colour marching along", listOf(
            FloatParam("speed", "Speed", 0.00001f, 1f, 0.1f),
            FloatParam("reactivity", "Reactivity", 0.00001f, 1f, 0.2f), roll, rollBass,
        ) + commonParams()) { Marching() },
        EffectInfo("melt", "Melt", ATMOSPHERIC, "Melting, flowing colour", listOf(
            FloatParam("speed", "Speed", 0.001f, 1f, 0.5f),
            FloatParam("reactivity", "Reactivity", 0.0001f, 1f, 0.5f), roll, rollBass,
        ) + commonParams()) { Melt() },
        EffectInfo("melt_and_sparkle", "Melt and Sparkle", ATMOSPHERIC, "Melt with strobe sparkles on hits", listOf(
            FloatParam("speed", "Speed", 0.001f, 1f, 0.5f),
            FloatParam("reactivity", "Reactivity", 0.0001f, 1f, 0.5f),
            FloatParam("bg_bright", "Background brightness", 0f, 1f, 0.4f),
            FloatParam("lava_width", "Lava width", 0f, 1f, 0.5f),
            FloatParam("strobe_threshold", "Strobe threshold", 0f, 1f, 0.75f),
            FloatParam("strobe_rate", "Strobe rate", 0f, 1f, 0.75f),
            FloatParam("strobe_width", "Strobe width", 0f, 1f, 0.3f),
            FloatParam("strobe_decay_rate", "Strobe decay", 0f, 1f, 0.25f),
            FloatParam("strobe_blur", "Strobe blur", 0f, 10f, 3.5f), roll, rollBass,
        ) + commonParams()) { MeltAndSparkle() },
        EffectInfo("water", "Water", ATMOSPHERIC, "Ripples on water, dropped in by the music", listOf(
            FloatParam("speed", "Speed", 1f, 3f, 1f),
            FloatParam("vertical_shift", "Vertical shift", -0.2f, 1f, 0.12f),
            FloatParam("bass_size", "Bass drop size", 0f, 15f, 8f),
            FloatParam("mids_size", "Mids drop size", 0f, 15f, 6f),
            FloatParam("high_size", "Highs drop size", 0f, 15f, 3f),
            FloatParam("viscosity", "Viscosity", 2f, 12f, 6f), roll, rollBass,
        ) + commonParams()) { Water() },
        EffectInfo("twinklefox", "Twinklefox", ATMOSPHERIC, "LEDs that twinkle in random colours, more and faster with the bass", listOf(
            FloatParam("speed", "Speed", 0f, 1f, 0.25f),
            FloatParam("phase_peak", "Brightest moment (0 = flash on, 1 = fade in)", 0f, 1f, 0.33f),
            FloatParam("density", "Share of LEDs lit in silence", 0.00001f, 1f, 0.3f),
            range(),
            FloatParam("speed_reactivity", "Faster with the sound", 0f, 1f, 0.25f),
            FloatParam("density_reactivity", "More LEDs with the sound", 0f, 1f, 0.8f),
            roll, rollBass,
        ) + commonParams()) { Twinklefox() },

        // ---------------------------------------------------------------- Simple
        EffectInfo("filter", "Filter", SIMPLE, "Whole strip glows with one frequency range", listOf(
            ColorParam("color", "Colour", 0xFF0000),
            range(),
            BoolParam("use_gradient", "Use gradient", false),
            FloatParam("roll_speed", "Gradient cycle speed", 0f, 1f, 0f),
            FloatParam("boost", "Boost", 0f, 1f, 0f),
        ) + commonParams()) { Filter() },
        EffectInfo("hierarchy", "Hierarchy", SIMPLE, "Bass wins, then mids, then highs pick the colour", listOf(
            ColorParam("color_lows", "Lows colour", 0xFF0000),
            ColorParam("color_mids", "Mids colour", 0x00FF00),
            ColorParam("color_high", "Highs colour", 0x0000FF),
            FloatParam("brightness_boost", "Brightness boost", 0f, 1f, 0f),
            FloatParam("threshold_lows", "Lows threshold", 0f, 1f, 0.05f),
            FloatParam("threshold_mids", "Mids threshold", 0f, 1f, 0.05f),
            FloatParam("switch_time", "Switch time (s)", 0f, 1f, 0.1f),
        ) + commonParams(), usesGradient = false) { Hierarchy() },
        EffectInfo("vumeter", "VU Meter", SIMPLE, "Classic volume meter with peak markers", listOf(
            FloatParam("peak_decay", "Peak decay", 0.01f, 0.3f, 0.1f),
            ColorParam("color_min", "Low colour", 0x0000FF),
            ColorParam("color_mid", "Mid colour", 0x00FF00),
            ColorParam("color_max", "High colour", 0xFF0000),
            ColorParam("color_peak", "Peak colour", 0xFFFFFF),
            IntParam("peak_percent", "Peak size (%)", 0, 5, 1),
            FloatParam("max_volume", "Red zone from", 0f, 1f, 0.8f),
        ) + commonParams(), usesGradient = false) { VuMeter() },

        // ---------------------------------------------------------------- Bands
        EffectInfo("bands", "Bands", BANDS, "Strip split into bands that fill with their frequencies", listOf(
            IntParam("band_count", "Bands", 1, 16, 6),
            ChoiceParam("align", "Align", listOf("left", "right", "invert", "center"), "left"), roll, rollBass,
        ) + commonParams()) { Bands() },
        EffectInfo("bands_matrix", "Bands Matrix", BANDS, "Bands with a gradient inside each, alternating direction", listOf(
            IntParam("band_count", "Bands", 1, 16, 6),
            BoolParam("flip_gradient", "Flip gradient", false),
            BoolParam("flip_horizontal", "Flip band order", false), roll, rollBass,
        ) + commonParams()) { BandsMatrix() },
        EffectInfo("blocks", "Blocks", BANDS, "Coloured blocks that pulse with their part of the spectrum", listOf(
            IntParam("block_count", "Blocks", 1, 10, 4), roll, rollBass,
        ) + commonParams()) { Blocks() },
        EffectInfo("equalizer", "Equalizer", BANDS, "Graphic equalizer across the gradient", listOf(
            ChoiceParam("align", "Align", listOf("left", "right", "invert", "center"), "left"),
            IntParam("gradient_repeat", "Sections", 1, 16, 6), roll, rollBass,
        ) + commonParams()) { Equalizer() },

        // ---------------------------------------------------------------- No audio
        EffectInfo("gradient", "Gradient", AMBIENT, "Static or rolling gradient",
            listOf(roll) + modulation + commonParams()) { GradientFx() },
        EffectInfo("fade", "Fade", AMBIENT, "Whole strip fades through the gradient", listOf(
            FloatParam("speed", "Speed", 0.1f, 10f, 0.5f), roll,
        ) + commonParams()) { Fade() },
        EffectInfo("rainbow", "Rainbow", AMBIENT, "Classic moving rainbow", listOf(
            FloatParam("speed", "Speed", 0.1f, 20f, 1f),
            FloatParam("frequency", "Frequency", 0.1f, 64f, 1f),
        ) + commonParams(), usesGradient = false) { Rainbow() },
        EffectInfo("singleColor", "Single Color", AMBIENT, "One solid colour", listOf(
            ColorParam("color", "Colour", 0xFF0000),
        ) + modulation + commonParams(), usesGradient = false) { SingleColor() },
        EffectInfo("random_flash", "Random Flash", AMBIENT, "Random lightning-like flashes, or a steady strobe", listOf(
            ChoiceParam("timing", "Timing", listOf("Random", "Fixed rate"), "Random"),
            FloatParam("strobe_rate", "Strobe rate (flashes per second, Fixed rate)", 0.5f, 25f, 4f),
            ColorParam("hit_color", "Flash colour", 0xFFFFFF),
            FloatParam("hit_duration", "Flash duration (s)", 0.02f, 5f, 0.5f),
            FloatParam("hit_probability_per_sec", "Flash chance (Random)", 0.01f, 1f, 0.1f),
            IntParam("hit_relative_size", "Flash size (%)", 1, 100, 10),
        ) + commonParams(), usesGradient = false) { RandomFlash() },

        // ---------------------------------------------------------------- Extras (not in LedFx)
        EffectInfo("touch_plasma", "Touch Plasma 1d", TOUCH, "A flowing plasma you move live along the strip",
            touchPlasmaParams() + roll + rollBass + commonParams(), audioReactive = false,
            touchHint = PLASMA_HINT + " On a strip only how far along you touch counts.") { TouchPlasma() },
        EffectInfo("touch_paint", "Paint 1d", TOUCH, "Paint the strip with your finger", paintParams() + roll + rollBass + commonParams(),
            audioReactive = false, touchHint = PAINT_HINT + " On a strip only how far along you touch counts.") { Paint() },
        EffectInfo("touch_flick", "Flick 1d", TOUCH, "Swipe to shoot comets along the strip", listOf(
            FloatParam("speed", "Throw (how fast a swipe sends a comet)", 0f, 1f, 0.4f),
            FloatParam("slowing", "Slowing", 0f, 1f, 0.2f),
            FloatParam("tail", "Tail length", 0f, 1f, 0.4f),
            FloatParam("fade", "Fade", 0f, 1f, 0.2f),
            ChoiceParam("ends", "At the ends", Flick.ENDS, "Bounce"),
            BoolParam("music_comets", "Comets on kicks", true),
            PathParam("path", "Recorded loop"),
            roll, rollBass,
        ) + commonParams(), touchHint = "Swipe along the strip: a comet shoots off the way you swiped, as fast as your " +
            "finger. A tap without moving makes a flash. Several fingers at once work.") { Flick() },
        EffectInfo("ripples", "Ripples", EXTRA, "Beats send out expanding ripples", listOf(
            FloatParam("speed", "Speed", 0f, 1f, 0.5f),
            FloatParam("glow", "Background glow", 0f, 1f, 0.5f), roll, rollBass,
        ) + commonParams()) { Ripples() },
        EffectInfo("blend", "Blend", EXTRA, "Puts one effect over another (e.g. text over a plasma)", listOf(
            EffectListParam("background", "Background effect", "rainbow", maxCount = 1),
            EffectListParam("foreground", "Foreground effect", "ripples", maxCount = 1),
            ChoiceParam("mode", "Blend mode", Blend.MODES, "Over"),
            FloatParam("amount", "Amount (how strongly the foreground shows)", 0f, 1f, 1f),
            EffectListParam("mask", "Mask (Over mode)", "", maxCount = 1, emptyLabel = "The foreground's own brightness"),
            FloatParam("mask_cutoff", "Mask cutoff (1 = soft, lower = hard edge)", 0.01f, 1f, 1f),
            BoolParam("swap", "Swap foreground and background", false),
        ), composite = true) { Blend() },
        EffectInfo("sparkle", "Sparkle", EXTRA, "Twinkles driven by the highs", listOf(
            FloatParam("density", "Density", 0f, 1f, 0.5f),
            FloatParam("decay", "Decay speed", 0f, 1f, 0.5f), roll, rollBass,
        ) + commonParams()) { Sparkle() },

        // ---------------------------------------------------------------- From WLED (Wled.kt)
        EffectInfo("wled_blink", "Blink", WLED, "WLED: the palette blinks on and off", wledParams(
            intensity = "Duty cycle") + commonParams(), audioReactive = false) { WledStrip(WledBlink(rainbow = false)) },
        EffectInfo("wled_blink_rainbow", "Blink Rainbow", WLED, "WLED: blinks, moving through the palette's colours", wledParams(
            speed = "Frequency", intensity = "Blink duration") + commonParams(), audioReactive = false) { WledStrip(WledBlink(rainbow = true)) },
        EffectInfo("wled_bpm", "Bpm", WLED, "WLED: palette stripes pulsing at a set BPM", wledParams(
            speed = "Speed (BPM)", sx = 64) + commonParams(), audioReactive = false) { WledStrip(WledBpm()) },
        EffectInfo("wled_lightning", "Lightning", WLED, "WLED: leader flash, then bright strikes, then a pause", wledParams(
            speed = "Speed (shorter pauses)", intensity = "Flashes per strike") + commonParams(), audioReactive = false) { WledStrip(WledLightning()) },
        EffectInfo("wled_gravfreq", "Gravfreq", WLED, "WLED: volume bar from the centre with falling peaks, coloured by pitch", wledParams(
            speed = "Rate of fall", intensity = "Sensitivity") + commonParams()) { WledStrip(WledGravfreq()) },
        EffectInfo("wled_puddlepeak", "Puddlepeak", WLED, "WLED: a splash of colour on each beat peak", wledParams(
            speed = "Fade rate", intensity = "Puddle size", custom2 = "Volume (min)", c2 = 0) + commonParams()) { WledStrip(WledPuddlepeak()) },

        // ---------------------------------------------------------------- Matrix (2D)
        EffectInfo("wled_blobs", "Blobs", MATRIX, "WLED: soft blobs that grow, shrink and bounce", wledParams(
            intensity = "# blobs", custom1 = "Blur", custom2 = "Trail", c1 = 8) + twodParams(),
            audioReactive = false) { WledMatrix(WledBlobs()) },
        EffectInfo("wled_octopus", "Octopus", MATRIX, "WLED: swirling tentacles from a centre", wledParams(
            custom1 = "Offset X", custom2 = "Offset Y", custom3 = "Legs") + twodParams(),
            audioReactive = false) { WledMatrix(WledOctopus()) },
        EffectInfo("wled_soap", "Soap", MATRIX, "WLED: flowing soap-film colours", wledParams(
            intensity = "Smoothness", custom1 = "Density") + twodParams(),
            audioReactive = false) { WledMatrix(WledSoap()) },
        EffectInfo("wled_tartan", "Tartan", MATRIX, "WLED: woven, drifting plaid", wledParams(
            speed = "X scale", intensity = "Y scale", custom3 = "Sharpness") + twodParams(),
            audioReactive = false) { WledMatrix(WledTartan()) },
        EffectInfo("wled_black_hole", "Black Hole", MATRIX, "WLED: dots circling a white centre, leaving trails", wledParams(
            speed = "Fade rate", intensity = "Outer Y freq.", custom1 = "Outer X freq.", custom2 = "Inner X freq.",
            custom3 = "Inner Y freq.", check3 = "Blur") + twodParams(), audioReactive = false) { WledMatrix(WledBlackHole()) },
        EffectInfo("wled_colored_bursts", "Colored Bursts", MATRIX, "WLED: lines of colour sweeping across", wledParams(
            intensity = "# of lines", custom3 = "Blur", check1 = "Gradient", check2 = "Smear", check3 = "Dots") + twodParams(),
            audioReactive = false) { WledMatrix(WledColoredBursts()) },
        EffectInfo("wled_dna", "DNA", MATRIX, "WLED: a turning double helix", wledParams(
            speed = "Scroll speed", intensity = "Blur", check1 = "Smear", ix = 0) + twodParams(),
            audioReactive = false) { WledMatrix(WledDna()) },
        EffectInfo("wled_dna_spiral", "DNA Spiral", MATRIX, "WLED: a spiral of rungs, like DNA", wledParams(
            speed = "Scroll speed", intensity = "Y frequency", custom1 = "Blur", check1 = "Smear", c1 = 0) + twodParams(),
            audioReactive = false) { WledMatrix(WledDnaSpiral()) },
        EffectInfo("wled_drift", "Drift", MATRIX, "WLED: a spinning spiral of colour", wledParams(
            speed = "Rotation speed", intensity = "Blur", check1 = "Twin", check2 = "Smear", ix = 0) + twodParams(),
            audioReactive = false) { WledMatrix(WledDrift()) },
        EffectInfo("wled_firenoise", "Firenoise", MATRIX, "WLED: flickering fire from noise", wledParams(
            speed = "X scale", intensity = "Y scale", check1 = "Use the palette") + twodParams(),
            audioReactive = false, usesGradient = false) { WledMatrix(WledFirenoise()) },
        EffectInfo("wled_frizzles", "Frizzles", MATRIX, "WLED: dots weaving soft trails", wledParams(
            speed = "X frequency", intensity = "Y frequency", custom1 = "Blur", check1 = "Smear") + twodParams(),
            audioReactive = false) { WledMatrix(WledFrizzles()) },
        EffectInfo("wled_hiphotic", "Hiphotic", MATRIX, "WLED: waves of colour flowing through each other", wledParams(
            speed = "X scale", intensity = "Y scale", custom3 = "Slowness") + twodParams(),
            audioReactive = false) { WledMatrix(WledHiphotic()) },
        EffectInfo("wled_julia", "Julia", MATRIX, "WLED: a changing Julia set fractal", wledParams(
            speed = null, intensity = "Detail (max steps)", custom1 = "Drift left/right", custom2 = "Drift up/down",
            custom3 = "Zoom out/in", check1 = "Blur", ix = 24) + twodParams(), audioReactive = false) { WledMatrix(WledJulia()) },
        EffectInfo("wled_lissajous", "Lissajous", MATRIX, "WLED: a turning Lissajous curve", wledParams(
            speed = "X frequency", intensity = "Fade rate", custom1 = "Blur", custom3 = "Speed", check1 = "Smear", c1 = 0) + twodParams(),
            audioReactive = false) { WledMatrix(WledLissajous()) },
        EffectInfo("wled_metaballs", "Metaballs", MATRIX, "WLED: three blobs that melt into each other", wledParams() + twodParams(),
            audioReactive = false) { WledMatrix(WledMetaballs()) },
        EffectInfo("wled_plasma_ball", "Plasma Ball", MATRIX, "WLED: wobbling lines like a plasma lamp", wledParams(
            custom1 = "Fade", custom2 = "Blur") + twodParams(), audioReactive = false) { WledMatrix(WledPlasmaBall()) },
        EffectInfo("wled_polar_lights", "Polar Lights", MATRIX, "WLED: northern lights drifting across", wledParams(
            intensity = "Scale", check1 = "Flip palette") + twodParams(), audioReactive = false) { WledMatrix(WledPolarLights()) },
        EffectInfo("wled_pulser", "Pulser", MATRIX, "WLED: a dot drawing a heartbeat line", wledParams(
            intensity = "Blur") + twodParams(), audioReactive = false) { WledMatrix(WledPulser()) },
        EffectInfo("wled_sindots", "Sindots", MATRIX, "WLED: dots running on sine paths", wledParams(
            intensity = "Dot distance", custom1 = "Fade rate", custom2 = "Blur", check1 = "Smear") + twodParams(),
            audioReactive = false) { WledMatrix(WledSindots()) },
        EffectInfo("wled_squared_swirl", "Squared Swirl", MATRIX, "WLED: three dots swirling with soft trails", wledParams(
            speed = null, intensity = "Fade", custom3 = "Blur") + twodParams(), audioReactive = false) { WledMatrix(WledSquaredSwirl()) },
        EffectInfo("wled_sun_radiation", "Sun Radiation", MATRIX, "WLED: a glowing, bumpy sun in fire colours", wledParams(
            speed = "Variance", intensity = "Brightness") + twodParams(), audioReactive = false, usesGradient = false) { WledMatrix(WledSunRadiation()) },
        EffectInfo("wled_spaceships", "Spaceships", MATRIX, "WLED: dots flying one way, leaving trails", wledParams(
            intensity = "Blur", check1 = "Smear") + twodParams(), audioReactive = false) { WledMatrix(WledSpaceships()) },
        EffectInfo("wled_crazy_bees", "Crazy Bees", MATRIX, "WLED: bees flying from flower to flower", wledParams(
            intensity = "Blur", check1 = "Smear", ix = 0) + twodParams(), audioReactive = false) { WledMatrix(WledCrazyBees()) },
        EffectInfo("wled_ghost_rider", "Ghost Rider", MATRIX, "WLED: a white rider trailing coloured sparks", wledParams(
            speed = "Fade rate", intensity = "Blur") + twodParams(), audioReactive = false) { WledMatrix(WledGhostRider()) },
        EffectInfo("wled_drift_rose", "Drift Rose", MATRIX, "WLED: a pulsing rose of dots", wledParams(
            speed = "Fade", intensity = "Blur", check1 = "Smear") + twodParams(), audioReactive = false) { WledMatrix(WledDriftRose()) },
        EffectInfo("wled_rotozoomer", "Rotozoomer", MATRIX, "WLED: a turning, zooming plasma", wledParams(
            intensity = "Scale", check1 = "Alt") + twodParams(), audioReactive = false) { WledMatrix(WledRotozoomer()) },
        EffectInfo("wled_distortion_waves", "Distortion Waves", MATRIX, "WLED: rippling colour from three moving centres", wledParams(
            intensity = "Scale", check1 = "Fill", check2 = "Zoom", check3 = "Alt") +
            BoolParam("own_colours", "WLED's own colours (no palette)", false) + twodParams(),
            audioReactive = false) { WledMatrix(WledDistortionWaves()) },
        EffectInfo("wled_waving_cell", "Waving Cell", MATRIX, "WLED: waving bands of colour", wledParams(
            intensity = "Blur", custom1 = "Amplitude 1", custom2 = "Amplitude 2", custom3 = "Amplitude 3", check2 = "Flow", ix = 0) +
            twodParams(), audioReactive = false) { WledMatrix(WledWavingCell()) },
        EffectInfo("wled_swirl", "Swirl", MATRIX, "WLED: mirrored dots swirling, brighter when it is louder", wledParams(
            intensity = "Sensitivity", custom1 = "Blur", ix = 64) + twodParams()) { WledMatrix(WledSwirl()) },
        EffectInfo("wled_waverly", "Waverly", MATRIX, "WLED: noise bars from top and bottom that grow with the volume", wledParams(
            speed = "Amplification", intensity = "Sensitivity", check3 = "Blur", ix = 64) + twodParams()) { WledMatrix(WledWaverly()) },
        EffectInfo("wled_funky_plank", "Funky Plank", MATRIX, "WLED: the frequency bands scroll down the matrix", wledParams(
            speed = "Scroll speed", custom1 = "# of bands") + twodParams(), usesGradient = false) { WledMatrix(WledFunkyPlank()) },

        EffectInfo("touch_plasma2d", "Touch Plasma 2d", TOUCH, "A flowing plasma you move live with your fingers",
            touchPlasmaParams() + roll + rollBass + twodParams(), audioReactive = false, touchHint = PLASMA_HINT, is2d = true) { TouchPlasma2d() },
        EffectInfo("touch_paint2d", "Paint 2d", TOUCH, "Paint on the matrix with your fingers", paintParams() + roll + rollBass + twodParams(),
            audioReactive = false, touchHint = PAINT_HINT, is2d = true) { Paint2d() },
        EffectInfo("touch_ink2d", "Ink 2d", TOUCH, "Coloured ink swirling in liquid; your fingers stir it", listOf(
            FloatParam("push", "Push (how hard your finger moves the ink)", 0f, 1f, 0.5f),
            FloatParam("brush_size", "Finger size", 0f, 1f, 0.35f),
            FloatParam("current", "Current (the liquid's own swirl)", 0f, 1f, 0.3f),
            FloatParam("fade", "Fade", 0f, 1f, 0.2f),
            BoolParam("idle", "Idle ink (a wandering drop when nobody touches)", true),
            FloatParam("music", "Music (kicks stir the ink)", 0f, 1f, 0f),
            PathParam("path", "Recorded loop"),
        ) + twodParams(), audioReactive = false, touchHint = "Drag through the light to push the liquid and pour in " +
            "ink; it curls, stretches and mixes. Several fingers pour different colours.", is2d = true) { Ink2d() },
        EffectInfo("touch_lava2d", "Lava Lamp 2d", TOUCH, "Blobs of wax rising and sinking; touching heats them", listOf(
            IntParam("blobs", "Blobs", 1, 16, 6),
            FloatParam("blob_size", "Blob size", 0f, 1f, 0.4f),
            FloatParam("speed", "Speed", 0f, 1f, 0.35f),
            FloatParam("glow", "Background glow", 0f, 1f, 0.3f),
            FloatParam("music", "Music (the bass heats the lamp)", 0f, 1f, 0f),
            PathParam("path", "Recorded loop"),
            roll, rollBass,
        ) + twodParams(), audioReactive = false, touchHint = "Touch the wax to heat it: blobs under your finger swell " +
            "and rise from there, then cool and sink again.", is2d = true) { LavaLamp2d() },
        EffectInfo("touch_spotlight2d", "Touch Spotlight 2d", TOUCH, "Circles of light under your fingers show another effect", listOf(
            EffectListParam("effect", "Effect in the light", "plasma2d", maxCount = 1),
            FloatParam("radius", "Circle size", 0f, 1f, 0.3f),
            FloatParam("softness", "Soft edge", 0f, 1f, 0.6f),
            FloatParam("background", "Background (how much shows outside the circles)", 0f, 1f, 0.1f),
            ChoiceParam("let_go", "When you let go", TouchSpotlight.LET_GO, "Fade out"),
            FloatParam("fade", "Fade out time", 0f, 1f, 0.3f),
            PathParam("path", "Recorded loop"),
        ), composite = true, touchHint = "Touch to light up the effect under your finger; several fingers make " +
            "several circles. Choose the effect in the settings below.", is2d = true) { TouchSpotlight() },
        EffectInfo("plasma2d", "Plasma2d", MATRIX, "Flowing plasma that zooms with the music", listOf(
            range(),
            FloatParam("density_vertical", "Vertical density", 0.01f, 0.3f, 0.1f),
            FloatParam("twist", "Twist", 0.01f, 0.3f, 0.07f),
            FloatParam("radius", "Radius", 0.01f, 1f, 0.2f),
            FloatParam("density", "Density", 0.001f, 2f, 0.5f),
            FloatParam("lower", "Lower density", 0.01f, 1f, 0.01f),
        ) + twodParams()) { Plasma2d() },
        EffectInfo("concentric", "Concentric", MATRIX, "Rings of colour flowing from the centre", listOf(
            range(),
            BoolParam("invert", "Flow inwards", false),
            FloatParam("power_multiplier", "Music push", 0f, 1f, 0.5f),
            FloatParam("gradient_scale", "Gradient scale", 0.1f, 10f, 1f),
            FloatParam("stretch_height", "Stretch vertically", 0.1f, 5f, 1f),
            FloatParam("center_smoothing", "Soften the centre", 0f, 5f, 0.5f),
            FloatParam("idle_speed", "Idle speed", 0f, 1f, 1f),
            roll, rollBass,
        ) + twodParams()) { Concentric2d() },
        EffectInfo("plasmawled", "PlasmaWled2d", MATRIX, "WLED's classic plasma, sized and sped by the music", listOf(
            range(),
            IntParam("speed", "Speed divider (higher = slower)", 0, 255, 128),
            IntParam("stretch_horizontal", "Stretch rows", 0, 255, 128),
            IntParam("stretch_vertical", "Stretch columns", 0, 255, 128),
            FloatParam("size_multiplication", "Music to size", 0f, 1f, 0.4f),
            FloatParam("speed_multiplication", "Music to speed (0 = steady clock)", 0f, 1f, 0.4f),
        ) + twodParams()) { PlasmaWled2d() },
        EffectInfo("texter2d", "Texter", MATRIX, "Text that scrolls, turns as a carousel, pulses or fades word by word", listOf(
            TextParam("text", "Text", "Your text here"),
            ChoiceParam("text_effect", "Animation", Texter2d.EFFECTS, "Side Scroll"),
            FloatParam("speed_option_1", "Scroll speed (0 = still, centred)", 0f, 3f, 1f),
            ChoiceParam("scroll_direction", "Scroll direction", listOf("Right to Left", "Left to Right"), "Right to Left"),
            FloatParam("value_option_1", "Turn of each word (Carousel, Pulse, Fade; 1 = 5 s)", 0f, 1f, 0.5f),
            IntParam("height_percent", "Text size (% of height)", 10, 150, 100),
            ColorParam("text_color", "Text colour", 0xFFFFFF),
            BoolParam("use_gradient", "Colour words from the gradient", false),
            BoolParam("option_1", "Faster on the bass (scrolling, or shorter turns)", false),
            BoolParam("alpha", "Pulse brightness with the bass", false),
            FloatParam("multiplier", "Bass strength", 0f, 10f, 1f),
            FloatParam("impulse_decay", "Bass decay", 0.01f, 0.3f, 0.1f),
            roll, rollBass,
        ) + twodParams()) { Texter2d() },
        EffectInfo("equalizer2d", "Equalizer2d", MATRIX, "Frequency bars across the matrix, or a ring of bands", listOf(
            IntParam("bands", "Bands", 1, 64, 16),
            BoolParam("center", "Bars from the middle", false),
            BoolParam("ring", "Ring instead of bars", false),
            BoolParam("spin", "Spin the ring with the music", false),
            ChoiceParam("power_gradient", "Bar colours", listOf("Off", "Solid", "Progressive", "Stretch"), "Off"),
            BoolParam("max_vs_mean", "Bar height from the loudest value (not the average)", false),
            BoolParam("peak_marks", "Peak markers", false),
            ColorParam("peak_color", "Peak colour", 0xFFFFFF),
            IntParam("peak_percent", "Peak size (% of height)", 0, 5, 1),
            FloatParam("peak_decay", "Peak decay", 0.01f, 0.1f, 0.03f),
            ChoiceParam("frequency_range", "Spin: frequency range", FREQUENCY_RANGES, "Lows (beat+bass)"),
            FloatParam("spin_multiplier", "Spin: strength", 0f, 5f, 1f),
            FloatParam("spin_decay", "Spin: decay", 0.01f, 0.3f, 0.1f),
            BoolParam("filtered", "Smoothed levels", true),
            roll, rollBass,
        ) + twodParams()) { Equalizer2d() },
        EffectInfo("waterfall2d", "Waterfall", MATRIX, "The sound from bass to treble, falling down the matrix as time passes", listOf(
            BoolParam("center", "Fall from the middle", false),
            BoolParam("max_vs_mean", "Colour from the loudest value (not the average)", false),
            IntParam("bands", "Bands", 1, 64, 16),
            FloatParam("drop_secs", "Time to fall (s)", 0.1f, 10f, 3f),
            FloatParam("fade_out", "Fade as it falls", 0f, 1f, 0f),
            roll, rollBass,
        ) + twodParams()) { Waterfall2d() },
        EffectInfo("digitalrain2d", "Digital Rain", MATRIX, "Lines of code that fall down the matrix, faster with the music", listOf(
            FloatParam("count", "Lines (× the width)", 0.01f, 4f, 1.9f),
            FloatParam("add_speed", "New lines per second", 0.1f, 30f, 30f),
            IntParam("width", "Line width (% of the width)", 1, 30, 1),
            FloatParam("run_seconds", "Time to fall in silence (s)", 1f, 10f, 2f),
            IntParam("tail", "Tail length (% of the height)", 1, 100, 67),
            IntParam("tail_segments", "Tail steps", 2, 30, 10),
            FloatParam("impulse_decay", "Music decay", 0.01f, 0.3f, 0.01f),
            FloatParam("multiplier", "Faster with the music", 0f, 10f, 10f),
        ) + twodParams()) { DigitalRain2d() },
        EffectInfo("game_of_life", "Game of Life", MATRIX, "Cells that live and die by simple rules, faster with the bass, with new ones on the beat", listOf(
            ChoiceParam("health_checks", "Start again when it", listOf("All", "Dead", "Oscillating", "None"), "All",
                mapOf("All" to "Dies or repeats", "Dead" to "Dies", "Oscillating" to "Repeats", "None" to "Never")),
            IntParam("base_game_speed", "Steps per second (loudest)", 1, 60, 30),
            IntParam("health_check_interval", "Check every (s)", 1, 30, 5),
            range(),
            BoolParam("beat_inject", "New cells on the beat", true),
            FloatParam("impulse_decay", "Music decay (lowest = always full speed)", 0.01f, 0.1f, 0.05f),
        ) + twodParams(), usesGradient = false) { GameOfLife2d() },
        EffectInfo("flame2d", "Flame", MATRIX, "Flames in three colours that rise from the bottom and sway more with bass, mids and highs", listOf(
            FloatParam("spawn_rate", "Flames", 0f, 1f, 0.5f),
            FloatParam("velocity", "Rise speed (trips to the top per second)", 0.1f, 1f, 0.3f),
            FloatParam("intensity", "Sway with the music", 0f, 1f, 0.5f),
            IntParam("blur_amount", "Blur (LEDs)", 0, 5, 2),
            ColorParam("low_band", "Bass colour", 0xFF0000),
            ColorParam("mid_band", "Mids colour", 0x00FF00),
            ColorParam("high_band", "Highs colour", 0x0000FF),
        ) + twodParams(), usesGradient = false) { Flame2d() },
        EffectInfo("noise2d", "Noise", MATRIX, "Soft clouds of colour that drift by themselves and zoom with the bass", listOf(
            FloatParam("speed", "Speed", 0f, 5f, 1f),
            IntParam("intensity", "Smoothness (keeps of the last frame)", 0, 255, 128),
            FloatParam("stretch", "Contrast", 0.5f, 1.5f, 1.5f),
            FloatParam("zoom", "Zoom (more = finer)", 0.5f, 20f, 2f),
            FloatParam("impulse_decay", "Bass decay", 0.01f, 0.3f, 0.06f),
            FloatParam("multiplier", "Zoom with the bass", 0f, 4f, 2f),
        ) + twodParams()) { Noise2d(smoke = false) },
        EffectInfo("smoke2d", "Smoke", MATRIX, "Smoke that drifts by itself and zooms with the bass", listOf(
            FloatParam("speed", "Speed", 0f, 5f, 1f),
            FloatParam("stretch", "Contrast", 0.5f, 3f, 1.5f),
            FloatParam("zoom", "Zoom (more = finer)", 0.1f, 15f, 2f),
            FloatParam("impulse_decay", "Bass decay", 0.01f, 0.3f, 0.06f),
            FloatParam("multiplier", "Zoom with the bass", 0f, 4f, 2f),
        ) + twodParams()) { Noise2d(smoke = true) },
        EffectInfo("bleep", "Bleep", MATRIX, "A graph that scrolls across the matrix and shows how loud the bass just was", listOf(
            BoolParam("mirror_effect", "Grow from the middle", false),
            BoolParam("grad_power", "Colours by loudness (not along the time)", false),
            FloatParam("scroll_time", "Time across the picture (s)", 0.1f, 5f, 1f),
            range(),
            ChoiceParam("draw", "Graph", listOf("Points", "Lines", "Fill"), "Lines"),
            IntParam("points", "Points", 2, 64, 64),
            IntParam("size", "Line width (LEDs)", 1, 8, 1),
        ) + twodParams()) { Bleep() },
        EffectInfo("radial", "Radial", MATRIX, "Wraps a strip effect around a centre: circles, polygons, stars", listOf(
            EffectListParam("source", "Source (a strip effect)", "gradient", maxCount = 1),
            IntParam("source_pixels", "Source strip length (pixels)", 8, 300, 64),
            IntParam("edges", "Edges (0 = circle, 1 = bar, 2 = oval, 3+ = polygon)", 0, 8, 0),
            BoolParam("polygon", "Polygon (off = round lobes)", true),
            FloatParam("star", "Star shape", -1f, 1f, 0f),
            FloatParam("twist", "Twist", -4f, 4f, 0f),
            FloatParam("rotation", "Rotation", -0.5f, 0.5f, 0f),
            FloatParam("spin", "Spin with the music", -1f, 1f, 0f),
            range(),
            FloatParam("x_offset", "Centre X", 0f, 1f, 0.5f),
            FloatParam("y_offset", "Centre Y", 0f, 1f, 0.5f),
        ) + twodParams(), composite = true) { Radial2d() },
        EffectInfo("matrix_test", "Matrix test", MATRIX,
            "Frame and corner lines (red top-left, blue top-right) to check rows, wiring and rotation",
            twodParams(), usesGradient = false, audioReactive = false) { MatrixTest() },
    )

    private val byId = all.associateBy { it.id }
    fun info(id: String): EffectInfo = byId[id] ?: all[0]
    fun exists(id: String) = byId.containsKey(id)
}
