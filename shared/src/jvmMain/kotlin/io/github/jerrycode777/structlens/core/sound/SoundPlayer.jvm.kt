package io.github.jerrycode777.structlens.core.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip

@Composable
actual fun rememberSoundPlayer(): SoundPlayer {
    val player = remember { if (System.getProperty(SILENT_PROPERTY) == "off") SilentSoundPlayer else JvmSoundPlayer() }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}

/** Set to "off" to keep the desktop silent; the test runs set it, so tests make no sound. */
const val SILENT_PROPERTY = "structlens.sounds"

/**
 * Plays each cue from a javax.sound Clip made once from its samples. Clips are opened and started
 * on a thread of their own, so a slow sound device never holds up a frame; a machine without one is
 * simply silent.
 */
private class JvmSoundPlayer : SoundPlayer {
    private val clips = mutableMapOf<SoundCue, Clip>()
    private val worker: ExecutorService =
        Executors.newSingleThreadExecutor { task -> Thread(task, "structlens-sounds").apply { isDaemon = true } }

    override fun play(cue: SoundCue) {
        worker.execute {
            runCatching {
                val clip = clips.getOrPut(cue) { clipOf(SoundSynth.samples(cue)) }
                clip.stop()
                clip.framePosition = 0
                clip.start()
            }
        }
    }

    override fun release() {
        worker.execute {
            clips.values.forEach { runCatching { it.close() } }
            clips.clear()
        }
        worker.shutdown()
    }

    private fun clipOf(samples: ShortArray): Clip {
        val bytes = SoundSynth.pcmBytes(samples)
        val format = AudioFormat(SoundSynth.RATE.toFloat(), 16, 1, true, false)
        return AudioSystem.getClip().apply { open(format, bytes, 0, bytes.size) }
    }
}
