package io.github.jerrycode777.structlens.core.sound

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The game's sounds are made here, and are short, quiet and clean whatever plays them. */
class GameSoundTest {
    private fun peakOf(samples: ShortArray): Double = samples.maxOf { abs(it.toInt()) } / Short.MAX_VALUE.toDouble()

    private fun secondsOf(samples: ShortArray): Double = samples.size.toDouble() / SoundSynth.RATE

    @Test
    fun everyCueIsShortAndNeverLouderThanTheCeiling() {
        for (cue in SoundCue.entries) {
            val samples = SoundSynth.samples(cue)
            assertTrue(samples.isNotEmpty(), "$cue")
            assertTrue(secondsOf(samples) <= 1.0, "$cue lasts ${secondsOf(samples)} s")
            assertTrue(peakOf(samples) <= SoundSynth.CEILING + 0.001, "$cue peaks at ${peakOf(samples)}")
            assertTrue(peakOf(samples) > 0.02, "$cue is heard at all")
        }
    }

    @Test
    fun theGustsAndRumblesOfATestStayInTheBackground() {
        for (cue in listOf(SoundCue.WIND, SoundCue.SHAKE)) {
            val samples = SoundSynth.samples(cue)
            assertTrue(peakOf(samples) <= SoundSynth.BACKGROUND_CEILING + 0.001, "$cue peaks at ${peakOf(samples)}")
            // Short, so a test is heard now and then, never as one continuous noise.
            assertTrue(secondsOf(samples) < 0.5, "$cue lasts ${secondsOf(samples)} s")
        }
        // The chime of a building that stands is the loudest of the cheerful ones; a tap barely there.
        assertTrue(peakOf(SoundSynth.samples(SoundCue.TAP)) < peakOf(SoundSynth.samples(SoundCue.STANDS)))
    }

    @Test
    fun everyCueStartsAndEndsInSilenceSoItNeverClicks() {
        for (cue in SoundCue.entries) {
            val samples = SoundSynth.samples(cue)
            val edge = Short.MAX_VALUE * 0.01
            assertTrue(abs(samples.first().toInt()) <= edge, "$cue starts at ${samples.first()}")
            assertTrue(abs(samples.last().toInt()) <= edge, "$cue ends at ${samples.last()}")
        }
    }

    @Test
    fun aCueSoundsTheSameEveryTime() {
        for (cue in SoundCue.entries) {
            assertTrue(SoundSynth.samples(cue).contentEquals(SoundSynth.samples(cue)), "$cue")
        }
    }

    @Test
    fun aCueAsAWavFileHasTheHeaderAPlayerReads() {
        val samples = SoundSynth.samples(SoundCue.PLACE)
        val wav = SoundSynth.wav(samples)

        fun text(at: Int) = wav.copyOfRange(at, at + 4).decodeToString()

        fun int(at: Int) = (0 until 4).sumOf { k -> (wav[at + k].toInt() and 0xFF) shl (8 * k) }

        fun short(at: Int) = (wav[at].toInt() and 0xFF) or ((wav[at + 1].toInt() and 0xFF) shl 8)
        assertEquals("RIFF", text(0))
        assertEquals(wav.size - 8, int(4))
        assertEquals("WAVE", text(8))
        assertEquals("fmt ", text(12))
        assertEquals(1, short(20), "PCM")
        assertEquals(1, short(22), "one channel")
        assertEquals(SoundSynth.RATE, int(24))
        assertEquals(16, short(34), "16-bit")
        assertEquals("data", text(36))
        assertEquals(samples.size * 2, int(40))
        // The samples follow, little-endian, as the raw players take them too.
        assertTrue(SoundSynth.pcmBytes(samples).contentEquals(wav.copyOfRange(44, wav.size)))
    }
}
