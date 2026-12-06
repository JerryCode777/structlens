package io.github.jerrycode777.structlens.core.game

/*
 * Experience (XP): what a player has learned on the building sites, earned with the stars of the
 * campaign's levels. It is never stored: it is read from the stars of [GameProgress], so a file written
 * before experience existed holds it already. Every project (a level, or the free site) asks for some
 * before it opens. Game values, chosen so a player can never be stuck: one star in each earlier level
 * is always enough for the next, and a building that earns more stars opens later projects sooner.
 */

/** The experience one star earns. */
const val XP_PER_STAR = 10

/** How many stars' worth of experience open the free site. A site with no lesson comes after a few levels. */
const val FREE_SITE_STARS = 3

/** The experience the free site needs before it opens. */
const val FREE_SITE_XP = FREE_SITE_STARS * XP_PER_STAR

/** The experience [stars] earn; none for no stars. */
fun xpOfStars(stars: Int): Int = stars.coerceAtLeast(0) * XP_PER_STAR

/** The experience a player has: what the stars of the campaign's levels ([GameProgress.totalStars]) earn. */
fun xpOf(progress: GameProgress): Int = xpOfStars(progress.totalStars)

/**
 * The experience the level numbered [number] needs before it opens: none for the first, and as much as
 * one star in each level before it for any other.
 */
fun requiredXp(number: Int): Int = (number - 1).coerceAtLeast(0) * XP_PER_STAR

/** The experience [level] needs before it opens, by its number (see [requiredXp]). */
fun requiredXp(level: BuildingLevel): Int = requiredXp(level.number)

/** True once [progress] holds enough experience to open the free site. */
fun opensFreeSite(progress: GameProgress): Boolean = xpOf(progress) >= FREE_SITE_XP
