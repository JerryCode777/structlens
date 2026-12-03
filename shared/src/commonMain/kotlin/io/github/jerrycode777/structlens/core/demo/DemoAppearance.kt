package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.AppearanceFinish
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.WallFinish

/*
 * What a few demo buildings look like, for colouring their 3D sketch. Synthetic like the rest of a
 * demo case: "taken from a photo" names one of the case's drawings standing in for photographs, and
 * no model looked at anything. Slots left out are unknown on purpose, so an example also shows the
 * sketch keeping its neutral colour where nothing is known.
 */

private const val DEMO_FACADE = "photo-facade"

/** The home over a shop: plastered below, bare brick above, a metal shutter the owner picked. The roof is unknown. */
internal val shopAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0xC9B79C, DEMO_FACADE),
        wallFinish = AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, DEMO_FACADE),
        doorColour = AppearanceColour.chosenByOwner(0x6E7B85),
        storeyWallColours = mapOf(2 to AppearanceColour.seenInPhoto(0xB5533C, DEMO_FACADE)),
        storeyWallFinishes = mapOf(2 to AppearanceFinish.seenInPhoto(WallFinish.EXPOSED_BRICK, DEMO_FACADE)),
    )

/** The home on the slope: bare brick, with window frames the owner picked. Door and roof are unknown. */
internal val slopeAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0xB5533C, DEMO_FACADE),
        wallFinish = AppearanceFinish.seenInPhoto(WallFinish.EXPOSED_BRICK, DEMO_FACADE),
        windowFrameColour = AppearanceColour.chosenByOwner(0x2F4F6F),
    )

/** The timber home on posts: the colour of its boards and of its sheet roof. No wall finish applies. */
internal val timberAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0x8B6B4A, DEMO_FACADE),
        roofColour = AppearanceColour.seenInPhoto(0x7A8288, DEMO_FACADE),
        doorColour = AppearanceColour.chosenByOwner(0x3F6B4F),
    )
