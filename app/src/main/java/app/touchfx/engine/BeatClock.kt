package app.touchfx.engine

import app.touchfx.audio.AudioFrame
import kotlin.math.floor

/**
 * A steady beat position for loops that must play back exactly where they were recorded (Touch
 * Plasma). The tempo tracker's own beat count can jump: a kick off its grid re-anchors it and
 * counts a whole beat, and over time a loop timed by it drifts against the music. This clock
 * counts beats itself at the current tempo and only steers its phase gently towards the detected
 * beat, so it never jumps and never runs backwards. It pauses while the input is silent, as the
 * tempo grid does. One clock is shared by recording and playback, so both see the same position.
 */
class BeatClock {
    /** Beats counted so far, with the fraction of the current beat. */
    var position = 0.0
        private set

    /** Advances by one frame of [dt] seconds with [audio]; returns the new [position]. */
    fun update(audio: AudioFrame, dt: Float): Double {
        if (audio.silent || audio.bpm <= 0f) return position
        val predicted = position + dt * audio.bpm / 60.0
        // How far the detected beat's phase is from ours, folded to -0.5..0.5 of a beat.
        var err = audio.beatPhase - (predicted - floor(predicted))
        err -= floor(err + 0.5)
        val steer = (dt * LOCK_PER_SECOND).coerceAtMost(1f)
        position = maxOf(position, predicted + err * steer)
        return position
    }

    companion object {
        /** How quickly the phase follows the detected beat (about a quarter of a second). */
        const val LOCK_PER_SECOND = 4f
    }
}
