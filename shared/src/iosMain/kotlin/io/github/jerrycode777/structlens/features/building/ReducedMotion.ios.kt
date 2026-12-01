package io.github.jerrycode777.structlens.features.building

import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

/** The "Reduce Motion" accessibility setting of iOS. */
internal actual fun systemPrefersReducedMotion(): Boolean = UIAccessibilityIsReduceMotionEnabled()
