package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.ui.graphics.Color
import io.github.jerrycode777.structlens.core.game.FreeSiteUse

/*
 * How a building that passed looks when it is finished: the space its client asked for, dressed for
 * its use, with the client in it. One small entry for each level, by its id, read from the client's
 * request in the story (GameStory); a level without one gets a plain home. Decoration only: it is
 * drawn after the test and changes nothing in it. Every look is the game's own, of no real house.
 */

/** What a room is used for, which decides what stands in it. */
internal enum class RoomUse {
    /** Shelves of books on every wall but the windows, an armchair and a lamp. */
    READING,

    /** A piano and its bench. */
    MUSIC,

    /** Small round tables with chairs. */
    CAFE,

    /** An open floor with a mirror and a barre. */
    DANCE,

    /** A counter and stacks of newspapers. */
    KIOSK,

    /** A workbench and clocks: a tall one on the floor and round ones on the wall. */
    CLOCKS,

    /** A counter of bread and an oven. */
    BAKERY,

    /** A bus, in a garage tall enough for it. */
    GARAGE,

    /** Mats on an open floor, and plants. */
    YOGA,

    /** Shelves of shoes and stands of hats. */
    SHOP,

    /** Rows of seats before a little stage with its curtain. */
    THEATRE,

    /** A telescope on its legs, and a bench to wait on. */
    LOOKOUT,

    /** A sofa, a table and a plant: a home. */
    HOME,

    /** Stacks of sacks behind a wide door: a store. */
    STORE,
}

/** What stands under the first floor. */
internal enum class GroundFloor {
    /** A garden, with beds of flowers and a bench: the room is above it. */
    GARDEN,

    /** A room of its own, walled, with a door at the front. */
    ROOM,
}

/** The colours of a finished building: its walls, the frames round its windows and doors, and its roof. */
internal enum class Palette(
    val walls: Color,
    val trim: Color,
    val roof: Color,
) {
    CREAM(Color(0xFFF1E2C4), Color(0xFF7A5236), Color(0xFFB8573A)),
    TERRACOTTA(Color(0xFFE2A27E), Color(0xFF5E3B2A), Color(0xFF8E4630)),
    SAGE(Color(0xFFC9D8B6), Color(0xFF4F6B45), Color(0xFF6E5A48)),
    SKY(Color(0xFFC4DCEB), Color(0xFF39597A), Color(0xFF5F6F80)),
    ROSE(Color(0xFFF0C9C4), Color(0xFF7D4553), Color(0xFF9A5049)),
    SAND(Color(0xFFE8D39A), Color(0xFF6A5326), Color(0xFF7F6A4A)),
    LILAC(Color(0xFFD8CBE6), Color(0xFF59477A), Color(0xFF6A5A78)),
}

/** Which room the client stands in, and the camera looks into. */
internal enum class ClientPlace {
    /** The lowest room on a floor. */
    FIRST_FLOOR,

    /** The highest room. */
    TOP_FLOOR,

    /** The room on the ground. */
    GROUND,
}

/**
 * How one level looks finished. [use] is what the rooms on its floors are for; [besideUse], when given,
 * the room beside the first on the same floor; [groundUse] what is on the ground when [ground] is a room. [clientIn] is
 * where its client is, [seated] whether they sit, and [roofTank] puts a water tank on the roof.
 * [flatRoof] makes the top slab the roof, with no room on it: a building of one storey on the ground,
 * whose second room there, when [besideUse] is given, is for that. Without [withClient] the client's room
 * is still the one the camera looks into, with nobody in it.
 */
internal data class FinishedLook(
    val use: RoomUse,
    val palette: Palette,
    val ground: GroundFloor = GroundFloor.ROOM,
    val groundUse: RoomUse = use,
    val besideUse: RoomUse? = null,
    val clientIn: ClientPlace = ClientPlace.FIRST_FLOOR,
    val seated: Boolean = false,
    val roofTank: Boolean = false,
    val flatRoof: Boolean = false,
    val withClient: Boolean = true,
)

/** The finished look of the level with [levelId]: its own, or a plain home. */
internal fun finishedLookOf(levelId: String): FinishedLook = FINISHED_LOOKS[levelId] ?: DEFAULT_LOOK

/** A level without a look of its own: a home, cream walls, the client in the first room. */
internal val DEFAULT_LOOK = FinishedLook(RoomUse.HOME, Palette.CREAM)

/** Each level's finished look, by its id: from what its client asks for in the story. */
internal val FINISHED_LOOKS: Map<String, FinishedLook> =
    mapOf(
        // A reading room over her garden, wall to wall with books; she reads in it.
        "first-beam" to FinishedLook(RoomUse.READING, Palette.CREAM, GroundFloor.GARDEN, seated = true),
        // Three floors, a piano on each.
        "two-storeys" to FinishedLook(RoomUse.MUSIC, Palette.LILAC, groundUse = RoomUse.MUSIC),
        // A café and a dance studio side by side, under one roof.
        "two-rooms" to FinishedLook(RoomUse.CAFE, Palette.TERRACOTTA, GroundFloor.GARDEN, besideUse = RoomUse.DANCE),
        // A kiosk with a roof to shout from.
        "first-shake" to
            FinishedLook(RoomUse.KIOSK, Palette.SAND, groundUse = RoomUse.KIOSK, clientIn = ClientPlace.GROUND),
        // Clocks upstairs, customers below.
        "too-much-sway" to FinishedLook(RoomUse.CLOCKS, Palette.SKY, groundUse = RoomUse.SHOP),
        // A family upstairs and a bakery on the ground, its front open.
        "soft-storey" to
            FinishedLook(RoomUse.HOME, Palette.ROSE, groundUse = RoomUse.BAKERY, clientIn = ClientPlace.GROUND),
        // A home with a very big water tank on its roof.
        "heavy-top" to FinishedLook(RoomUse.HOME, Palette.SKY, roofTank = true, seated = true),
        // A garage for a tall bus, a flat above it.
        "tall-first-storey" to FinishedLook(RoomUse.HOME, Palette.SAND, groundUse = RoomUse.GARAGE),
        // A yoga studio on two floors.
        "first-wall" to FinishedLook(RoomUse.YOGA, Palette.SAGE, groundUse = RoomUse.YOGA),
        // Two shops below, two flats above.
        "walls-to-the-ground" to
            FinishedLook(RoomUse.HOME, Palette.ROSE, groundUse = RoomUse.SHOP, clientIn = ClientPlace.GROUND),
        // A puppet theatre, open from floor to roof.
        "walls-and-frame" to
            FinishedLook(
                RoomUse.THEATRE,
                Palette.TERRACOTTA,
                groundUse = RoomUse.THEATRE,
                clientIn = ClientPlace.GROUND,
            ),
        // A lookout tower, glass on every side; he watches from the top.
        "wind-from-two-sides" to
            FinishedLook(RoomUse.LOOKOUT, Palette.SKY, groundUse = RoomUse.HOME, clientIn = ClientPlace.TOP_FLOOR),
        // A hardware shop on the corner, the cousins' flat above.
        "corner-shop" to
            FinishedLook(RoomUse.HOME, Palette.SAND, groundUse = RoomUse.SHOP, clientIn = ClientPlace.GROUND),
        // Four storeys of flats, the courtyard below.
        "four-storeys" to FinishedLook(RoomUse.HOME, Palette.SAGE, GroundFloor.GARDEN),
        // Three workshops side by side, each with its window on the street.
        "long-rooms" to
            FinishedLook(
                RoomUse.SHOP,
                Palette.TERRACOTTA,
                groundUse = RoomUse.SHOP,
                clientIn = ClientPlace.GROUND,
                flatRoof = true,
            ),
        // A small office, and the chess hall beside it: tables and chairs.
        "big-room" to
            FinishedLook(
                RoomUse.CAFE,
                Palette.LILAC,
                groundUse = RoomUse.READING,
                besideUse = RoomUse.CAFE,
                clientIn = ClientPlace.GROUND,
                flatRoof = true,
            ),
        // A store for potatoes behind a big door.
        "long-shed" to
            FinishedLook(
                RoomUse.STORE,
                Palette.SAND,
                groundUse = RoomUse.STORE,
                clientIn = ClientPlace.GROUND,
                flatRoof = true,
            ),
        // A tower with a telescope at the top.
        "narrow-tower" to
            FinishedLook(RoomUse.LOOKOUT, Palette.SKY, groundUse = RoomUse.HOME, clientIn = ClientPlace.TOP_FLOOR),
        // Shops below, homes above.
        "row-houses" to FinishedLook(RoomUse.HOME, Palette.ROSE, groundUse = RoomUse.SHOP, seated = true),
    )

/**
 * The free site's looks, one for each use its builder may choose there: what they said they were
 * building, finished, when it stands: rooms only within the storeys the player built, the top slab
 * their roof. Nobody is in it, as the free site has no client.
 */
internal object FreeSiteLooks {
    /** A home: the plain one. */
    val HOME: FinishedLook = DEFAULT_LOOK.copy(flatRoof = true, withClient = false)

    /** A shop on the ground, a home above it. */
    val SHOP: FinishedLook = free(RoomUse.HOME, Palette.ROSE, RoomUse.SHOP)

    /** A library: books wall to wall on the ground, and tables to read at on the floors above. */
    val LIBRARY: FinishedLook = free(RoomUse.CAFE, Palette.SAGE, RoomUse.READING)

    /** Offices: desks and chairs on every floor. */
    val OFFICE: FinishedLook = free(RoomUse.CAFE, Palette.SKY, RoomUse.CAFE)

    /** A hall: rows of seats before a stage on the ground, open floors to dance on above. */
    val HALL: FinishedLook = free(RoomUse.DANCE, Palette.TERRACOTTA, RoomUse.THEATRE)

    /** All five. */
    val all: List<FinishedLook> = listOf(HOME, SHOP, LIBRARY, OFFICE, HALL)

    private fun free(
        use: RoomUse,
        palette: Palette,
        ground: RoomUse,
    ) = FinishedLook(
        use,
        palette,
        groundUse = ground,
        clientIn = ClientPlace.GROUND,
        flatRoof = true,
        withClient = false,
    )
}

/** The finished look of a free building the player said is for [use]. */
internal fun finishedLookOfUse(use: FreeSiteUse): FinishedLook =
    when (use) {
        FreeSiteUse.HOME -> FreeSiteLooks.HOME
        FreeSiteUse.OFFICE -> FreeSiteLooks.OFFICE
        FreeSiteUse.SHOP -> FreeSiteLooks.SHOP
        FreeSiteUse.LIBRARY -> FreeSiteLooks.LIBRARY
        FreeSiteUse.HALL -> FreeSiteLooks.HALL
    }
