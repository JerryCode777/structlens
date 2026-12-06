package io.github.jerrycode777.structlens.core.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.Foundation.NSData
import platform.Foundation.create

@Composable
actual fun rememberSoundPlayer(): SoundPlayer {
    val player = remember { IosSoundPlayer() }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}

/**
 * Plays each cue with an AVAudioPlayer made once from its samples as a WAV file in memory. The
 * audio session is ambient: the silent switch mutes the game, and music the owner is playing goes on.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosSoundPlayer : SoundPlayer {
    private val players = mutableMapOf<SoundCue, AVAudioPlayer>()

    init {
        AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, null)
    }

    override fun play(cue: SoundCue) {
        val player = players[cue] ?: playerOf(cue)?.also { players[cue] = it } ?: return
        player.currentTime = 0.0
        player.play()
    }

    override fun release() {
        players.values.forEach { it.stop() }
        players.clear()
    }

    private fun playerOf(cue: SoundCue): AVAudioPlayer? {
        val wav = SoundSynth.wav(SoundSynth.samples(cue))
        val data = wav.usePinned { NSData.create(bytes = it.addressOf(0), length = wav.size.toULong()) }
        return AVAudioPlayer(data = data, error = null).takeIf { it.prepareToPlay() }
    }
}
