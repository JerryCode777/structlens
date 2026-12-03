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

/** The family home: plastered below, and the storey that was added later still in bare brick. Roof and windows are unknown. */
internal val familyAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0xD8C7A8, DEMO_FACADE),
        wallFinish = AppearanceFinish.seenInPhoto(WallFinish.PLASTERED, DEMO_FACADE),
        doorColour = AppearanceColour.chosenByOwner(0x5B3A1E),
        storeyWallColours = mapOf(2 to AppearanceColour.seenInPhoto(0xB5533C, DEMO_FACADE)),
        storeyWallFinishes = mapOf(2 to AppearanceFinish.seenInPhoto(WallFinish.EXPOSED_BRICK, DEMO_FACADE)),
    )

/** The adobe home: earth-coloured walls and the new clay tiles. No listed finish is adobe, so the finish is unknown. */
internal val adobeAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0xC2A27C, DEMO_FACADE),
        roofColour = AppearanceColour.seenInPhoto(0xA9522F, DEMO_FACADE),
        doorColour = AppearanceColour.chosenByOwner(0x2F5D62),
    )

/** The brick home: bare brick, with the white window frames the owner picked. Door and roof are unknown. */
internal val brickAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0xA9523A, DEMO_FACADE),
        wallFinish = AppearanceFinish.seenInPhoto(WallFinish.EXPOSED_BRICK, DEMO_FACADE),
        windowFrameColour = AppearanceColour.chosenByOwner(0xF4F1EA),
    )

/** The building that grew: plastered and painted below, each later storey left in brick. The roof is unknown. */
internal val narrowAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0xE3D9C6, DEMO_FACADE),
        wallFinish = AppearanceFinish.seenInPhoto(WallFinish.PAINTED, DEMO_FACADE),
        doorColour = AppearanceColour.chosenByOwner(0x3C4A57),
        storeyWallColours =
            mapOf(
                3 to AppearanceColour.seenInPhoto(0xB5533C, DEMO_FACADE),
                4 to AppearanceColour.seenInPhoto(0xB5533C, DEMO_FACADE),
            ),
        storeyWallFinishes =
            mapOf(
                3 to AppearanceFinish.seenInPhoto(WallFinish.EXPOSED_BRICK, DEMO_FACADE),
                4 to AppearanceFinish.seenInPhoto(WallFinish.EXPOSED_BRICK, DEMO_FACADE),
            ),
    )

/** The building over shops: painted, with dark window frames. Door and roof are unknown. */
internal val shopsAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0x9FB4C7, DEMO_FACADE),
        wallFinish = AppearanceFinish.seenInPhoto(WallFinish.PAINTED, DEMO_FACADE),
        windowFrameColour = AppearanceColour.seenInPhoto(0x3A3F45, DEMO_FACADE),
    )

/** The home with its papers in order: painted, with the roof and door its owner picked. Window frames are unknown. */
internal val tidyAppearance =
    BuildingAppearance(
        wallColour = AppearanceColour.seenInPhoto(0xF2EFE6, DEMO_FACADE),
        wallFinish = AppearanceFinish.seenInPhoto(WallFinish.PAINTED, DEMO_FACADE),
        roofColour = AppearanceColour.chosenByOwner(0x6B6F73),
        doorColour = AppearanceColour.chosenByOwner(0x6B4226),
    )
