package io.github.jerrycode777.structlens.features.building

/**
 * True when the person asked the system for less motion and the platform lets an app know. The
 * sketch then shows every change at once instead of animating it.
 */
internal expect fun systemPrefersReducedMotion(): Boolean
