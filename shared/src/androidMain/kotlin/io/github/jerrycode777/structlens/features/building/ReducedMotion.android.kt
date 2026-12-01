package io.github.jerrycode777.structlens.features.building

/**
 * Android has no flag to read here: "remove animations" sets the system animator scale to zero, and
 * Compose applies that scale to every animation by itself, so they already finish at once.
 */
internal actual fun systemPrefersReducedMotion(): Boolean = false
