package io.github.jerrycode777.structlens.core.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember

@Composable
actual fun rememberSoundPlayer(): SoundPlayer {
    val player = remember { AndroidSoundPlayer() }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}

/**
 * Plays each cue from a static AudioTrack made once from its samples: a game sound, at the volume
 * of the device's media, with no permission.
 */
private class AndroidSoundPlayer : SoundPlayer {
    private val tracks = mutableMapOf<SoundCue, AudioTrack>()

    override fun play(cue: SoundCue) {
        // A sound that cannot be played is left out; the game goes on without it.
        runCatching {
            val track = tracks.getOrPut(cue) { trackOf(SoundSynth.samples(cue)) }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    override fun release() {
        tracks.values.forEach { runCatching { it.release() } }
        tracks.clear()
    }

    private fun trackOf(samples: ShortArray): AudioTrack {
        val track =
            AudioTrack
                .Builder()
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                ).setAudioFormat(
                    AudioFormat
                        .Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SoundSynth.RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                ).setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
        track.write(samples, 0, samples.size)
        return track
    }
}
