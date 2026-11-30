package io.github.jerrycode777.structlens.features.shell

/**
 * How the platform should draw its own status and navigation bar icons over the current screen.
 * The shared UI decides, because only it knows what is behind the bars; the launcher just applies it.
 */
enum class SystemBarAppearance {
    /** Light icons, for an ink or dark screen. */
    LIGHT_ICONS,

    /** Dark icons, for a light screen. */
    DARK_ICONS,
}
