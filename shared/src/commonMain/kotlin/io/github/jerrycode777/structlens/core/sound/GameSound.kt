package io.github.jerrycode777.structlens.core.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * THE SOUNDS OF THE GAME. A handful of short cues, made here in Kotlin from sine waves and a little
 * noise, so there are no sound files, no licences and nothing recorded: every platform only plays the
 * samples this file computes. They are kept quiet on purpose. None is louder than [SoundSynth.CEILING]
 * of full scale, each starts and ends at silence so it never clicks, and none says anything about a
 * real building: a building that stands gets a game's chime, one that falls a soft cartoon thud.
 */

/** Something the game says with a sound. */
enum class SoundCue {
    /** A button of the game is pressed. */
    TAP,

    /** A part is put on the building. */
    PLACE,

    /** The test begins. */
    TEST_START,

    /** A gust, while the wind of a test plays: soft, and only now and then. */
    WIND,

    /** A rumble, while the ground of a test shakes: low, and only now and then. */
    SHAKE,

    /** The building stood the test: a friendly chime. */
    STANDS,

    /** One star appears. */
    STAR,

    /** The building fell or swayed too far: a soft, cartoon thud. */
    COLLAPSE,

    /** The opening story ends and the game begins. */
    STORY_START,
}

/** Plays the cues of the game on one platform. */
interface SoundPlayer {
    /** Starts [cue] now, over anything still sounding. Never blocks and never throws. */
    fun play(cue: SoundCue)

    /** Lets go of what the platform holds for playing; nothing plays after it. */
    fun release()
}

/** A player that plays nothing: for tests, and where a platform has no sound. */
object SilentSoundPlayer : SoundPlayer {
    override fun play(cue: SoundCue) = Unit

    override fun release() = Unit
}

/** Makes the samples of each cue: 16-bit, one channel, [RATE] samples a second. */
object SoundSynth {
    const val RATE = 22_050

    /** The loudest any cue may be, as a share of full scale: about -12 dB, so nothing startles. */
    const val CEILING = 0.25

    /** The loudest the gusts and rumbles may be: they come during a test and stay in the back. */
    const val BACKGROUND_CEILING = 0.1

    /** The samples of [cue], from silence to silence. */
    fun samples(cue: SoundCue): ShortArray =
        when (cue) {
            SoundCue.TAP -> tap()
            SoundCue.PLACE -> place()
            SoundCue.TEST_START -> notes(listOf(C5, G5), NOTE_SHORT, 0.16)
            SoundCue.WIND -> wind()
            SoundCue.SHAKE -> rumble()
            SoundCue.STANDS -> notes(listOf(C5, E5, G5, C6), NOTE_CHIME, 0.2)
            SoundCue.STAR -> star()
            SoundCue.COLLAPSE -> thud()
            SoundCue.STORY_START -> notes(listOf(G4, C5, E5), NOTE_SHORT, 0.18)
        }

    /** [samples] as a WAV file in memory, for players that take a file. */
    fun wav(samples: ShortArray): ByteArray {
        val data = samples.size * 2
        val out = ByteArray(WAV_HEADER + data)
        var at = 0

        fun text(s: String) {
            for (c in s) out[at++] = c.code.toByte()
        }

        fun int(value: Int) {
            for (k in 0 until 4) out[at++] = (value shr (8 * k)).toByte()
        }

        fun short(value: Int) {
            out[at++] = value.toByte()
            out[at++] = (value shr 8).toByte()
        }
        text("RIFF")
        int(WAV_HEADER - 8 + data)
        text("WAVE")
        text("fmt ")
        int(16)
        short(1) // PCM
        short(1) // one channel
        int(RATE)
        int(RATE * 2)
        short(2)
        short(16)
        text("data")
        int(data)
        littleEndian(samples, out, at)
        return out
    }

    /** [samples] as little-endian bytes, as the platforms' raw players take them. */
    fun pcmBytes(samples: ShortArray): ByteArray = ByteArray(samples.size * 2).also { littleEndian(samples, it, 0) }

    private fun littleEndian(
        samples: ShortArray,
        out: ByteArray,
        from: Int,
    ) {
        var at = from
        for (s in samples) {
            out[at++] = s.toInt().toByte()
            out[at++] = (s.toInt() shr 8).toByte()
        }
    }

    // ---- The cues ----

    private fun tap(): ShortArray =
        render(0.035, 0.09) { t, _ ->
            sin(2 * PI * 880 * t) * exp(-t * 90)
        }

    /** A knock of wood on wood: two low partials dying fast, and a breath of noise at the start. */
    private fun place(): ShortArray {
        val noise = Noise(7)
        return render(0.09, 0.18) { t, _ ->
            val body = 0.7 * sin(2 * PI * 210 * t) + 0.3 * sin(2 * PI * 430 * t)
            body * exp(-t * 45) + 0.25 * noise.next() * exp(-t * 160)
        }
    }

    /** Bell-like notes one after another, each ringing on under the next. */
    private fun notes(
        pitches: List<Double>,
        each: Double,
        loudness: Double,
    ): ShortArray {
        val ring = each * 2.5
        return render(each * (pitches.size - 1) + ring, loudness) { t, _ ->
            var sum = 0.0
            pitches.forEachIndexed { i, f ->
                val local = t - i * each
                if (local >= 0) {
                    sum += (sin(2 * PI * f * local) + 0.25 * sin(2 * PI * f * 2 * local)) * exp(-local * 4.5 / ring)
                }
            }
            sum / 1.6
        }
    }

    /** A gust: noise, smoothed until only its low hiss is left, swelling and fading. */
    private fun wind(): ShortArray {
        val noise = Noise(11)
        var low = 0.0
        return render(0.45, 0.07) { t, length ->
            low += (noise.next() - low) * 0.06
            low * 3 * sin(PI * t / length)
        }
    }

    /** A rumble: two low tones that beat, and some dark noise, swelling and fading. */
    private fun rumble(): ShortArray {
        val noise = Noise(23)
        var low = 0.0
        return render(0.4, 0.09) { t, length ->
            low += (noise.next() - low) * 0.02
            (0.5 * sin(2 * PI * 55 * t) + 0.4 * sin(2 * PI * 62 * t) + low * 4) * sin(PI * t / length)
        }
    }

    /** A pop that rises: a short sweep upwards. */
    private fun star(): ShortArray {
        var phase = 0.0
        return render(0.12, 0.16) { t, length ->
            val f = 700 + 900 * (t / length)
            phase += 2 * PI * f / RATE
            sin(phase) * exp(-t * 18)
        }
    }

    /** A soft cartoon thud: a low tone that drops, and a little crumble after it. */
    private fun thud(): ShortArray {
        val noise = Noise(31)
        var low = 0.0
        var phase = 0.0
        return render(0.6, CEILING) { t, _ ->
            val f = 90 - 50 * (t / 0.6)
            phase += 2 * PI * f / RATE
            low += (noise.next() - low) * 0.08
            val crumble = if (t > CRUMBLE_AFTER) low * 2.2 * exp(-(t - CRUMBLE_AFTER) * 6) else 0.0
            sin(phase) * exp(-t * 7) + crumble
        }
    }

    /**
     * Samples [seconds] of [wave] (given the time and the length), scaled so its loudest point is
     * [peak] of full scale, with short fades in and out so it starts and ends at silence.
     */
    private fun render(
        seconds: Double,
        peak: Double,
        wave: (t: Double, length: Double) -> Double,
    ): ShortArray {
        val count = (seconds * RATE).roundToInt()
        val raw = DoubleArray(count) { i -> wave(i.toDouble() / RATE, seconds) }
        val fade = (FADE_SECONDS * RATE).roundToInt().coerceAtMost(count / 2)
        for (i in 0 until fade) {
            val share = i.toDouble() / fade
            raw[i] *= share
            raw[count - 1 - i] *= share
        }
        val loudest = raw.maxOf { abs(it) }.takeIf { it > 0 } ?: 1.0
        val scale = peak.coerceAtMost(CEILING) * Short.MAX_VALUE / loudest
        return ShortArray(count) { i -> (raw[i] * scale).roundToInt().toShort() }
    }

    /** White noise from a fixed seed, so a cue sounds the same every time. */
    private class Noise(
        seed: Int,
    ) {
        private var state = seed.toLong()

        fun next(): Double {
            state = (state * 1_103_515_245L + 12_345L) and 0x7FFF_FFFFL
            return state.toDouble() / 0x3FFF_FFFF - 1.0
        }
    }

    private const val WAV_HEADER = 44
    private const val CRUMBLE_AFTER = 0.08
    private const val FADE_SECONDS = 0.004
    private const val NOTE_SHORT = 0.09
    private const val NOTE_CHIME = 0.12
    private const val G4 = 392.0
    private const val C5 = 523.25
    private const val E5 = 659.25
    private const val G5 = 783.99
    private const val C6 = 1046.5
}
