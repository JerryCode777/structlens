package io.github.jerrycode777.structlens.features.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The town's two roads: the main road of the levels and the side street of the player's places. */
class TownRoadsTest {
    // The home 0 and the free site 1 down the side street; the crossroads 2; along the main road a
    // chapter's sign 3 and the levels 4, 5 and 6.
    private val roads = TownRoads(main = listOf(3, 4, 5, 6), side = listOf(0, 1), crossroads = 2, signs = setOf(3))

    @Test
    fun aWalkBetweenTheRoadsGoesThroughTheCrossroads() {
        assertEquals(listOf(0, 2, 3, 4, 5), roads.route(0, 5))
        assertEquals(listOf(6, 5, 4, 3, 2, 0, 1), roads.route(6, 1))
        assertEquals(listOf(2, 0), roads.route(2, 0))
    }

    @Test
    fun aWalkAlongOneRoadStaysOnIt() {
        assertEquals(listOf(4, 5, 6), roads.route(4, 6))
        assertEquals(listOf(6, 5, 4), roads.route(6, 4))
        assertEquals(listOf(1, 0), roads.route(1, 0))
        assertEquals(listOf(5), roads.route(5, 5))
    }

    @Test
    fun fromTheCrossroadsTheWaysAreAlongTheMainRoadAndIntoTheSideStreet() {
        assertEquals(4, roads.next(2, TownWay.MAIN_FORWARD), "past the chapter's sign")
        assertEquals(0, roads.next(2, TownWay.SIDE_IN))
        assertNull(roads.next(2, TownWay.MAIN_BACK))
        assertNull(roads.next(2, TownWay.SIDE_OUT))
    }

    @Test
    fun alongEachRoadTheWaysAreBackToTheCrossroadsAndOn() {
        assertEquals(2, roads.next(4, TownWay.MAIN_BACK), "past the chapter's sign")
        assertEquals(5, roads.next(4, TownWay.MAIN_FORWARD))
        assertNull(roads.next(6, TownWay.MAIN_FORWARD))
        assertNull(roads.next(4, TownWay.SIDE_IN), "the side street does not leave the main road there")
        assertEquals(2, roads.next(0, TownWay.SIDE_OUT))
        assertEquals(1, roads.next(0, TownWay.SIDE_IN))
        assertNull(roads.next(1, TownWay.SIDE_IN))
        assertNull(roads.next(0, TownWay.MAIN_FORWARD))
    }

    @Test
    fun withNoSideStreetTheMainRoadStartsAtItsFirstStop() {
        val street = TownRoads(main = listOf(0, 1, 2), side = emptyList(), crossroads = null)
        assertNull(street.next(0, TownWay.MAIN_BACK))
        assertNull(street.next(0, TownWay.SIDE_IN))
        assertEquals(1, street.next(0, TownWay.MAIN_FORWARD))
        assertEquals(listOf(2, 1, 0), street.route(2, 0))
    }

    @Test
    fun theArrowKeysWalkTheWayTheyPointOnTheScreen() {
        // A street that runs to the right, the side street going down from it.
        assertEquals(TownWay.MAIN_FORWARD, townWayOf(Key.DirectionRight, lying = true))
        assertEquals(TownWay.MAIN_BACK, townWayOf(Key.DirectionLeft, lying = true))
        assertEquals(TownWay.SIDE_IN, townWayOf(Key.DirectionDown, lying = true))
        assertEquals(TownWay.SIDE_OUT, townWayOf(Key.DirectionUp, lying = true))
        // A road that climbs, the side street going to the right of it.
        assertEquals(TownWay.MAIN_FORWARD, townWayOf(Key.DirectionUp, lying = false))
        assertEquals(TownWay.MAIN_BACK, townWayOf(Key.DirectionDown, lying = false))
        assertEquals(TownWay.SIDE_IN, townWayOf(Key.DirectionRight, lying = false))
        assertEquals(TownWay.SIDE_OUT, townWayOf(Key.DirectionLeft, lying = false))
        assertNull(townWayOf(Key.Enter, lying = true))
        // And each arrow on the screen points the way its key does.
        assertEquals(ARROW_DOWN, TownWay.SIDE_IN.degrees(lying = true))
        assertEquals(ARROW_RIGHT, TownWay.SIDE_IN.degrees(lying = false))
        assertEquals(ARROW_UP, TownWay.MAIN_FORWARD.degrees(lying = false))
    }

    @Test
    fun theScrollAcrossTheRoadsGoesAlongWithTheWalk() {
        val points = listOf(Offset(0f, 0f), Offset(0f, 30f), Offset(10f, 30f))
        assertEquals(0f, walkValue(points, listOf(0f, 100f, 100f), 0f))
        assertEquals(50f, walkValue(points, listOf(0f, 100f, 100f), 0.375f))
        assertEquals(100f, walkValue(points, listOf(0f, 100f, 100f), 0.9f))
        assertEquals(7f, walkValue(listOf(Offset.Zero), listOf(7f), 0.5f))
    }
}
