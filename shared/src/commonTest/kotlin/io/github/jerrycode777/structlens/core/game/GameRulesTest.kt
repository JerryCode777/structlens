package io.github.jerrycode777.structlens.core.game

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What may be built in a level, and why a part is refused. */
class GameRulesTest {
    private val level =
        GameLevel(
            id = "rules",
            number = 99,
            width = 6,
            height = 5,
            foundations = listOf(GridPoint(0, 0), GridPoint(2, 0), GridPoint(4, 0)),
            given = listOf(GamePart("given", GridPoint(0, 0), GridPoint(0, 2), PartType.LIGHT_COLUMN)),
            floors = listOf(FloorLoad(y = 2, fromX = 0, toX = 4, weightPerCell = 5.0)),
            keepOpen = listOf(GridArea(GridPoint(2, 0), GridPoint(4, 2))),
            allowed = PartType.entries.toSet() - PartType.HEAVY_BEAM,
            budget = 100,
            stars = StarRule(thriftyCost = 80, calmUse = 0.5),
        )

    private fun part(
        type: PartType,
        ax: Int,
        ay: Int,
        bx: Int,
        by: Int,
        id: String = "new",
    ) = GamePart(id, GridPoint(ax, ay), GridPoint(bx, by), type)

    private fun refusal(
        part: GamePart,
        build: GameBuild = GameBuild(),
    ) = checkPart(level, build, part)

    @Test
    fun aPartThatFitsIsAccepted() {
        assertNull(refusal(part(PartType.LIGHT_COLUMN, 2, 0, 2, 2)))
        assertNull(refusal(part(PartType.LIGHT_BEAM, 0, 2, 4, 2)))
        assertNull(refusal(part(PartType.BRACE, 0, 0, 2, 2)))
        assertNull(refusal(part(PartType.WALL, 0, 2, 2, 4)))
        // Written from either end, it is the same part.
        assertNull(refusal(part(PartType.LIGHT_COLUMN, 2, 2, 2, 0)))
    }

    @Test
    fun everyReasonToRefuseAPartIsNamed() {
        assertEquals(EditRefusal.OUTSIDE_THE_GRID, refusal(part(PartType.LIGHT_BEAM, 4, 2, 7, 2)))
        assertEquals(EditRefusal.OUTSIDE_THE_GRID, refusal(part(PartType.LIGHT_COLUMN, 2, -1, 2, 2)))
        assertEquals(EditRefusal.TYPE_NOT_ALLOWED, refusal(part(PartType.HEAVY_BEAM, 0, 2, 4, 2)))
        assertEquals(EditRefusal.NO_LENGTH, refusal(part(PartType.LIGHT_COLUMN, 2, 2, 2, 2)))
        assertEquals(EditRefusal.WRONG_SHAPE, refusal(part(PartType.LIGHT_COLUMN, 2, 0, 3, 2)))
        assertEquals(EditRefusal.WRONG_SHAPE, refusal(part(PartType.LIGHT_BEAM, 0, 2, 4, 3)))
        assertEquals(EditRefusal.WRONG_SHAPE, refusal(part(PartType.BRACE, 0, 2, 4, 2)))
        assertEquals(EditRefusal.WRONG_SHAPE, refusal(part(PartType.WALL, 0, 2, 0, 4)))
        assertEquals(EditRefusal.TOO_LONG, refusal(part(PartType.LIGHT_COLUMN, 2, 0, 2, 5)))
        assertEquals(EditRefusal.TOO_LONG, refusal(part(PartType.WALL, 0, 2, 6, 4)))
        assertEquals(EditRefusal.NO_FOUNDATION, refusal(part(PartType.LIGHT_COLUMN, 3, 0, 3, 2)))
        assertEquals(EditRefusal.NO_FOUNDATION, refusal(part(PartType.BRACE, 1, 0, 2, 2)))
        // Along the level's own column, wholly or for a part of it.
        assertEquals(EditRefusal.OVERLAPS_ANOTHER, refusal(part(PartType.HEAVY_COLUMN, 0, 0, 0, 2)))
        assertEquals(EditRefusal.OVERLAPS_ANOTHER, refusal(part(PartType.LIGHT_COLUMN, 0, 1, 0, 3)))
        assertEquals(EditRefusal.IN_AN_OPEN_AREA, refusal(part(PartType.BRACE, 2, 0, 4, 2)))
        assertEquals(EditRefusal.IN_AN_OPEN_AREA, refusal(part(PartType.WALL, 2, 0, 4, 2)))
        assertEquals(EditRefusal.ID_TAKEN, refusal(part(PartType.LIGHT_COLUMN, 2, 0, 2, 2, id = "given")))
    }

    @Test
    fun whatIsAlreadyBuiltCountsToo() {
        val beam = part(PartType.LIGHT_BEAM, 0, 2, 4, 2, id = "beam")
        val built = GameBuild(listOf(beam))
        assertEquals(EditRefusal.OVERLAPS_ANOTHER, refusal(part(PartType.LIGHT_BEAM, 2, 2, 6, 2), built))
        // End to end is not along each other, and a column may cross a beam.
        assertNull(refusal(part(PartType.LIGHT_BEAM, 4, 2, 6, 2), built))
        assertNull(refusal(part(PartType.LIGHT_COLUMN, 2, 0, 2, 4), built))
        assertEquals(EditRefusal.ID_TAKEN, refusal(part(PartType.LIGHT_COLUMN, 2, 0, 2, 2, id = "beam"), built))

        val brace = part(PartType.BRACE, 0, 0, 2, 2, id = "brace")
        assertEquals(EditRefusal.OVERLAPS_ANOTHER, refusal(part(PartType.BRACE, 2, 2, 0, 0), GameBuild(listOf(brace))))
        // The other diagonal of the same bay crosses it without lying along it.
        assertNull(refusal(part(PartType.BRACE, 2, 0, 0, 2), GameBuild(listOf(brace))))
        val wall = part(PartType.WALL, 0, 2, 2, 4, id = "wall")
        assertEquals(EditRefusal.OVERLAPS_ANOTHER, refusal(part(PartType.WALL, 1, 3, 3, 5), GameBuild(listOf(wall))))
        assertNull(refusal(part(PartType.WALL, 2, 2, 4, 4), GameBuild(listOf(wall))))
    }

    @Test
    fun theBudgetIsNeverPassedAndTheLevelsOwnPartsAreFree() {
        // 40 for the beam, 20 for a column: three more columns of 20 would make 120.
        var build = GameBuild()
        val wanted =
            listOf(
                part(PartType.LIGHT_BEAM, 0, 2, 4, 2, id = "beam"),
                part(PartType.LIGHT_COLUMN, 2, 0, 2, 2, id = "c1"),
                part(PartType.LIGHT_COLUMN, 4, 0, 4, 2, id = "c2"),
                part(PartType.LIGHT_COLUMN, 0, 2, 0, 4, id = "c3"),
            )
        for (next in wanted) {
            assertNull(checkEdit(level, build, BuildEdit.Add(next)), next.id)
            build = build.applying(BuildEdit.Add(next))
        }
        assertEquals(100, build.cost)
        assertEquals(EditRefusal.OVER_BUDGET, refusal(part(PartType.BRACE, 0, 2, 2, 4, id = "one-more"), build))
        // Prices: a column or a beam by its length, a brace by its slanted length rounded up, a wall by its area.
        assertEquals(20, part(PartType.LIGHT_COLUMN, 2, 0, 2, 2).cost)
        assertEquals(44, part(PartType.HEAVY_COLUMN, 2, 0, 2, 2).cost)
        assertEquals(17, part(PartType.BRACE, 0, 0, 2, 2).cost)
        assertEquals(28, part(PartType.WALL, 0, 2, 2, 4).cost)
    }

    @Test
    fun removingIsOnlyForThePlayersOwnParts() {
        val build = GameBuild(listOf(part(PartType.LIGHT_COLUMN, 2, 0, 2, 2, id = "mine")))
        assertNull(checkEdit(level, build, BuildEdit.Remove("mine")))
        assertEquals(GameBuild(), build.applying(BuildEdit.Remove("mine")))
        assertEquals(EditRefusal.GIVEN_BY_THE_LEVEL, checkEdit(level, build, BuildEdit.Remove("given")))
        assertEquals(EditRefusal.NOT_FOUND, checkEdit(level, build, BuildEdit.Remove("nothing")))
    }

    @Test
    fun aBuildThatBreaksARuleIsNotTestedHoweverItWasMade() {
        // Written by hand, past the validator: a wall in the shop front and a heavy beam the level does not offer.
        val build =
            GameBuild(
                listOf(
                    part(PartType.LIGHT_COLUMN, 4, 0, 4, 2, id = "c"),
                    part(PartType.HEAVY_BEAM, 0, 2, 4, 2, id = "beam"),
                    part(PartType.WALL, 2, 0, 4, 2, id = "wall"),
                ),
            )
        val run = simulate(level, build)
        assertEquals(RunOutcome.NOT_READY, run.outcome)
        val refused = run.gaps.filter { it.kind == BuildGapKind.PART_REFUSED }.associate { it.partId to it.refusal }
        val expected: Map<String?, EditRefusal?> =
            mapOf("beam" to EditRefusal.TYPE_NOT_ALLOWED, "wall" to EditRefusal.IN_AN_OPEN_AREA)
        assertEquals(expected, refused)
        assertTrue(run.steps.isEmpty() && run.stars == 0)
    }

    @Test
    fun everyStoredBuildOfTheGameIsOneTheValidatorAccepts() {
        for (level in GameLevels.all) {
            val played = GameSolutions.byLevel.getValue(level.id)
            for (build in listOfNotNull(played.naive, played.solution, played.best)) {
                var soFar = GameBuild()
                for (next in build.parts) {
                    assertNull(checkEdit(level, soFar, BuildEdit.Add(next)), "${level.id}: ${next.id}")
                    soFar = soFar.applying(BuildEdit.Add(next))
                }
                assertTrue(gapsOf(level, build).isEmpty(), level.id)
            }
        }
    }
}
