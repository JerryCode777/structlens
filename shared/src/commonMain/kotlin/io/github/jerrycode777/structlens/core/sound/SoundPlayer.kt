package io.github.jerrycode777.structlens.core.sound

import androidx.compose.runtime.Composable

/**
 * The platform's player for the game's cues, kept for as long as the caller stays composed and
 * released after it. Android plays them with AudioTrack, iOS with AVAudioPlayer under an ambient
 * audio session (the silent switch mutes it, and the owner's music keeps playing), the desktop with
 * javax.sound. None needs a permission or a library.
 */
@Composable
expect fun rememberSoundPlayer(): SoundPlayer
