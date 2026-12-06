package io.github.jerrycode777.structlens.features.game

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.core.sound.SoundPlayer

/** What the game says with sounds. Screens of the game play cues; everything else stays silent. */
interface GameSounds {
    /** False while the owner has the game's sounds off: then there is no vibration either. */
    val enabled: Boolean

    fun play(cue: SoundCue)
}

/** No sound: outside the game, in professional mode, and wherever nothing was provided. */
object SilentGameSounds : GameSounds {
    override val enabled: Boolean = false

    override fun play(cue: SoundCue) = Unit
}

/**
 * The game's sounds where a screen of the game is shown. The app provides them only to the screens of
 * the game; professional mode never gets them, so it is silent whatever the setting.
 */
val LocalGameSounds = staticCompositionLocalOf<GameSounds> { SilentGameSounds }

/** The sounds of the app: [player]'s, while [enabled] says the owner wants them. */
internal class SwitchableGameSounds(
    private val player: SoundPlayer,
) : GameSounds {
    override var enabled by mutableStateOf(true)

    override fun play(cue: SoundCue) {
        if (enabled) player.play(cue)
    }
}

/**
 * Plays a cue of the game, with a light vibration at the two moments that earn one: a part put in
 * place, and a building that falls. Both follow the game's sounds setting.
 */
@Composable
internal fun rememberGameFeedback(): (SoundCue) -> Unit {
    val sounds = LocalGameSounds.current
    val haptics = LocalHapticFeedback.current
    return remember(sounds, haptics) {
        { cue ->
            sounds.play(cue)
            if (sounds.enabled) {
                when (cue) {
                    SoundCue.PLACE -> haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    SoundCue.COLLAPSE -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    else -> Unit
                }
            }
        }
    }
}
