package io.github.jerrycode777.structlens.core.voice

import androidx.compose.runtime.Composable

/** Desktop has no speech recogniser that works on every operating system. */
@Composable
actual fun rememberSpeechInput(): SpeechInput = UnavailableSpeechInput

/** Desktop has no speech engine that works on every operating system. */
@Composable
actual fun rememberSpeechOutput(): SpeechOutput = UnavailableSpeechOutput
