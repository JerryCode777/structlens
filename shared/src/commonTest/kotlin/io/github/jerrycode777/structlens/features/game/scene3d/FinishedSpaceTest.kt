package io.github.jerrycode777.structlens.features.game.scene3d

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.FreeSiteSpec
import io.github.jerrycode777.structlens.core.game.FreeSiteUse
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.building.scene3d.Viewpoint
import io.github.jerrycode777.structlens.features.game.clientLookOf
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A building that passed, finished as its client asked: the rooms, their use, and the client in theirs. */
@OptIn(ExperimentalTestApi::class)
class FinishedSpaceTest {
    private val first = BuildingLevels.byId("first-beam")!!

    private fun finished(levelId: String) =
        BuildingLevels.byId(levelId)!!.let { level ->
            finishedSpace(level, BuildingFixtures.frame(level), finishedLookOf(level.id), clientLookOf(level.id))
        }

    @Test
    fun mrsPetronilaReadsInHerRoomOfBooksOverHerGarden() {
        val space = finished("first-beam")
        val solids = space.pieces.map { it.solid }
        // She is there, sitting: her head below a standing person's.
        val figure = solids.filter { it.kind == SolidKind.FIGURE }
        assertTrue(figure.size >= 6, "the client is drawn: ${figure.size} pieces")
        val floor = first.grid.heightOf(1).toFloat()
        val blocks = figure.filterIsInstance<GameSolid.Block>()
        val tall = blocks.maxOf { it.y1 } - blocks.minOf { it.y0 }
        assertTrue(blocks.minOf { it.y0 } > floor, "in her room, on the first floor")
        assertTrue(tall > 1f && tall < 1.6f, "seated: ${'$'}tall tall")
        // The room is on the first floor, walled, and lined with books of many colours.
        val room = assertNotNull(space.clientRoom)
        assertTrue(room.y > floor)
        assertTrue(solids.any { it.kind == SolidKind.ENCLOSURE && it.room == room })
        val colours =
            solids
                .filter {
                    it.kind == SolidKind.FINISH && it.y0OrNull()?.let { y ->
                        y > floor
                    } == true
                }.mapNotNull { it.tint }
                .toSet()
        assertTrue(colours.size >= 8, "books in many colours: ${colours.size}")
        // Below it, the garden: no walls on the ground.
        val ground = space.pieces.filter { it.order == 0 }.map { it.solid }
        assertTrue(ground.isNotEmpty() && ground.none { it.kind == SolidKind.ENCLOSURE })
    }

    @Test
    fun theGroundComesFirstThenFloorByFloorAndTheClientLast() {
        for (level in BuildingLevels.all) {
            val space = finished(level.id)
            if (space.pieces.isEmpty()) continue
            val last =
                space.pieces
                    .filter { it.order == space.steps - 1 }
                    .map { it.solid.kind }
                    .toSet()
            assertEquals(setOf(SolidKind.FIGURE), last, level.id)
            assertTrue(space.pieces.none { it.solid.kind == SolidKind.FIGURE && it.order < space.steps - 1 }, level.id)
            // Nothing finished is a part: a tap still chooses the frame.
            assertTrue(space.pieces.all { it.solid.partId == null }, level.id)
        }
    }

    @Test
    fun withNoSlabThatCarriesAFloorThereIsNothingToFinish() {
        val columnsOnly =
            BuildingFixtures.frame(first).let { b -> b.copy(parts = b.parts.filterNot { it is BuildingPart.Slab }) }
        val space = finishedSpace(first, columnsOnly, finishedLookOf(first.id), clientLookOf(first.id))
        assertTrue(space.pieces.isEmpty())
        assertEquals(null, space.clientRoom)
    }

    @Test
    fun roomsSideBySideShareNoWallButEachHasItsFrontAndBack() {
        // Two rooms along X: the front and the back of each are walled, the line between them is not.
        val level = BuildingLevels.byId("two-rooms")!!
        val space = finished(level.id)
        val grid = level.grid
        val panels =
            space.pieces.map { it.solid }.filterIsInstance<GameSolid.Panel>().filter {
                it.kind ==
                    SolidKind.ENCLOSURE
            }

        fun on(
            x0: Float,
            x1: Float,
            z: Float,
        ) = panels.any { p ->
            p.corners.all { kotlin.math.abs(it.z - z) < 0.05f } &&
                p.corners.all { it.x > x0 - EDGE && it.x < x1 + EDGE }
        }
        for (i in 0 until grid.xs.size - 1) {
            val x0 = grid.xs[i].toFloat()
            val x1 = grid.xs[i + 1].toFloat()
            assertTrue(on(x0, x1, 0f), "front of bay $i")
            assertTrue(on(x0, x1, -grid.ys.last().toFloat()), "back of bay $i")
        }
        val middle = grid.xs[1].toFloat()
        assertTrue(
            panels.none { p ->
                p.corners.all { kotlin.math.abs(it.x - middle) < 0.05f }
            },
            "no wall between the rooms",
        )
    }

    @Test
    fun aBayKeptOpenStaysOpen() {
        for (level in BuildingLevels.all.filter { it.keepOpen.isNotEmpty() }) {
            val space = finished(level.id)
            val grid = level.grid
            for (open in level.keepOpen) {
                // The plane of the open bay, between its ends and in its storey.
                val ends = grid.along(open.line)
                val from = ends[open.bay].toFloat() + 0.3f
                val to = ends[open.bay + 1].toFloat() - 0.3f
                val y0 = grid.heightOf(open.storey).toFloat() + 0.5f
                val y1 = grid.heightOf(open.storey + 1).toFloat() - 0.5f
                val at =
                    if (open.line.axis ==
                        Axis.X
                    ) {
                        -grid.ys[open.line.index].toFloat()
                    } else {
                        grid.xs[open.line.index].toFloat()
                    }
                val closing =
                    space.pieces
                        .map { it.solid }
                        .filterIsInstance<GameSolid.Panel>()
                        .filter {
                            it.kind ==
                                SolidKind.ENCLOSURE
                        }.filter { panel ->
                            val c = panel.corners
                            val along = c.map { if (open.line.axis == Axis.X) it.x else -it.z }
                            val across = c.map { if (open.line.axis == Axis.X) it.z else it.x }
                            across.all { kotlin.math.abs(it - at) < 0.05f } &&
                                along.min() < to && along.max() > from &&
                                c.minOf { it.y } < y1 && c.maxOf { it.y } > y0
                        }
                assertTrue(closing.isEmpty(), "${level.id}: $open is closed by $closing")
            }
        }
    }

    @Test
    fun everyLookIsOfALevelOfTheCampaignAndEveryLevelFinishesCheaply() {
        val ids = BuildingLevels.all.map { it.id }.toSet()
        assertTrue(FINISHED_LOOKS.keys.all { it in ids }, "${FINISHED_LOOKS.keys - ids}")
        assertEquals(DEFAULT_LOOK, finishedLookOf("a-level-without-a-look"))
        for (level in BuildingLevels.all) {
            val space = finished(level.id)
            val mesh = buildGameMesh(finishedScene(level, BuildingFixtures.frame(level), space, space.steps))
            assertTrue(mesh.polygons <= FINISHED_BUDGET, "${level.id}: ${mesh.polygons} polygons")
            // The blocks that stood for the weight give way to the furniture.
            assertTrue(mesh.scene.solids.none { it.kind == SolidKind.FURNITURE }, level.id)
        }
    }

    @Test
    fun eachUseOfTheFreeSiteFinishesAsItselfWithNobodyInItAndTheWholeBuildingInFrame() {
        assertEquals(5, FreeSiteLooks.all.toSet().size, "five looks, each its own")
        for (level in BuildingLevels.all) {
            val build = BuildingFixtures.frame(level)
            val client = clientLookOf(level.id)
            val withClient = finishedSpace(level, build, finishedLookOf(level.id), client)
            val clientsOwn = withClient.pieces.filter { it.solid.kind == SolidKind.FIGURE }
            assertTrue(clientsOwn.isNotEmpty(), "${level.id}: a campaign level has its client")
            assertTrue(withClient.roomFocus.isNotEmpty(), "${level.id}: the camera comes in to see the client")
            val spaces =
                FreeSiteLooks.all.map { look ->
                    val space = finishedSpace(level, build, look, client)
                    val mesh = buildGameMesh(finishedScene(level, build, space, space.steps))
                    assertTrue(mesh.polygons <= FINISHED_BUDGET, "${level.id} $look: ${mesh.polygons} polygons")
                    assertTrue(space.pieces.none { it.solid.kind == SolidKind.FIGURE }, "${level.id} $look")
                    // Nobody stands there: the camera keeps the whole building in frame, not coming into a room.
                    assertTrue(space.roomFocus.isEmpty(), "${level.id} $look")
                    space.pieces.map { it.solid }
                }
            // What stands in the rooms, and their colours, tell the uses apart.
            assertEquals(spaces.size, spaces.toSet().size, "${level.id}: two uses finish the same")
        }
    }

    @Test
    fun aFreeBuildingFinishesAsItsUseAndAddsNoMoreThanTheBudgetAtAnySize() {
        assertEquals(
            FreeSiteUse.entries.size,
            FreeSiteUse.entries
                .map { finishedLookOfUse(it) }
                .toSet()
                .size,
        )
        assertEquals(RoomUse.READING, finishedLookOfUse(FreeSiteUse.LIBRARY).groundUse)
        assertEquals(RoomUse.SHOP, finishedLookOfUse(FreeSiteUse.SHOP).groundUse)
        assertEquals(RoomUse.THEATRE, finishedLookOfUse(FreeSiteUse.HALL).groundUse)
        // Every level of the campaign keeps every room furnished.
        for (level in BuildingLevels.all) {
            val grid = level.grid
            val most = (grid.xs.size - 1) * (grid.ys.size - 1) * (grid.levels + 1)
            assertTrue(most <= FURNISHED_ROOMS, "${level.id}: $most rooms")
        }
        val spans = FreeSiteSpec.SPANS.last
        for (bx in 1..FreeSiteSpec.MAX_BAYS) {
            for (by in 1..FreeSiteSpec.MAX_BAYS) {
                for (storeys in listOf(1, 2, 4)) {
                    val spec = FreeSiteSpec(bx, by, spans, spans, storeys, FreeSiteSpec.STOREY_HEIGHTS.last)
                    val level = BuildingLevels.freeSite(spec)
                    val build = BuildingFixtures.frame(level)
                    for (use in FreeSiteUse.entries) {
                        val space = finishedSpace(level, build, finishedLookOfUse(use), clientLookOf(level.id))
                        assertTrue(space.pieces.isNotEmpty(), "$spec $use")
                        // Rooms only within the storeys built: nothing stands on the top slab, which is the roof.
                        val roof = level.grid.heightOf(level.grid.levels).toFloat()
                        assertTrue(
                            space.top <= roof,
                            "${bx}x${by}x$storeys $use: finished up to ${space.top}, roof at $roof",
                        )
                        // The frame is what the player built, drawn anyway; the finish is what is added to it.
                        val frame = buildGameMesh(finishedScene(level, build, space, 0)).polygons
                        val finished = buildGameMesh(finishedScene(level, build, space, space.steps)).polygons
                        assertTrue(
                            finished - frame <= FINISHED_BUDGET,
                            "${bx}x${by}x$storeys $use: +${finished - frame}",
                        )
                    }
                }
            }
        }
    }

    @Test
    fun theWallsOfTheClientsRoomThatFaceTheEyeAreCutAwayAndTheOthersStand() {
        val space = finished("first-beam")
        val room = assertNotNull(space.clientRoom)
        val walls =
            space.pieces.map { it.solid }.filterIsInstance<GameSolid.Panel>().filter {
                it.kind ==
                    SolidKind.ENCLOSURE
            }
        val front = walls.filter { panel -> panel.corners.all { it.z > room.z + 1f } }
        val back = walls.filter { panel -> panel.corners.all { it.z < room.z - 1f } }
        assertTrue(front.isNotEmpty() && back.isNotEmpty())
        val view = Viewpoint()
        val scene = finishedScene(first, BuildingFixtures.frame(first), space, space.steps)
        place(view, scene, GameCamera(pitch = 0.3f), 800f, 500f)
        assertTrue(front.all { hidesTheRoom(it, view) }, "the front is cut away")
        assertTrue(back.none { hidesTheRoom(it, view) }, "the back stands")
    }

    @Test
    fun aPassedBuildingIsShownFinishedAndSaysItIsOnlyForShow() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val finished = mutableStateOf(false)
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(400.dp, 300.dp)) {
                        GameBuilding3D(
                            level = first,
                            build = BuildingFixtures.frame(first),
                            selectedPartId = null,
                            onSelect = {},
                            description = "The building in three dimensions",
                            modifier = Modifier.fillMaxSize(),
                            reducedMotion = true,
                            finished = finished.value,
                            client = clientLookOf(first.id),
                        )
                    }
                }
            }
            onNodeWithTag(GAME_3D_FINISHED_NOTE_TAG).assertDoesNotExist()
            finished.value = true
            waitForIdle()
            onNodeWithTag(GAME_3D_FINISHED_NOTE_TAG).assertExists()
            // Built again, it is the frame again.
            finished.value = false
            waitForIdle()
            onNodeWithTag(GAME_3D_FINISHED_NOTE_TAG).assertDoesNotExist()
        }

    @Test
    fun aFinishedBuildingKeepsTurningAllTheWayThroughADrag() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            setContentIn(AppLanguage.ENGLISH) {
                StructLensTheme {
                    Box(Modifier.requiredSize(400.dp, 300.dp)) {
                        GameBuilding3D(
                            level = first,
                            build = BuildingFixtures.frame(first),
                            selectedPartId = null,
                            onSelect = {},
                            description = "The building in three dimensions",
                            modifier = Modifier.fillMaxSize(),
                            reducedMotion = true,
                            finished = true,
                            client = clientLookOf(first.id),
                        )
                    }
                }
            }
            waitForIdle()
            val view = onNodeWithTag(GAME_VIEW_3D_TAG)
            view.performTouchInput {
                down(center)
                moveBy(
                    androidx.compose.ui.geometry
                        .Offset(40f, 0f),
                )
                moveBy(
                    androidx.compose.ui.geometry
                        .Offset(40f, 0f),
                )
            }
            waitForIdle()
            val early = view.captureToImage().toPixelMap()
            // Still the same finger, further on: the building has turned further.
            view.performTouchInput {
                moveBy(
                    androidx.compose.ui.geometry
                        .Offset(60f, 0f),
                )
                moveBy(
                    androidx.compose.ui.geometry
                        .Offset(60f, 0f),
                )
            }
            waitForIdle()
            val later = view.captureToImage().toPixelMap()
            view.performTouchInput { up() }
            var differ = 0
            for (x in 0 until early.width step 2) {
                for (y in 0 until early.height step 2) {
                    if (early[x, y] !=
                        later[x, y]
                    ) {
                        differ++
                    }
                }
            }
            assertTrue(differ > 200, "the drag kept turning it: $differ pixels changed")
        }

    private fun GameSolid.y0OrNull(): Float? =
        when (this) {
            is GameSolid.Block -> y0
            is GameSolid.Panel -> corners.minOf { it.y }
            is GameSolid.Bar -> minOf(a.y, b.y)
        }

    private companion object {
        /** The most polygons a finished building may take, frame and site included: a mid-range tablet draws it. */
        const val FINISHED_BUDGET = 1_600

        /** How far a top room's wall runs past its bay, to close the corner. */
        const val EDGE = 0.1f
    }
}
