package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.EditRefusal
import io.github.jerrycode777.structlens.core.game.GameBuild
import io.github.jerrycode777.structlens.core.game.GameLevels
import io.github.jerrycode777.structlens.core.game.GamePart
import io.github.jerrycode777.structlens.core.game.GridPoint
import io.github.jerrycode777.structlens.core.game.PartKind
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.checkPart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a hand does on the grid of a level, without a screen. */
class GameEditingTest {
    private val level = GameLevels.all.first()

    private fun p(
        x: Int,
        y: Int,
    ) = GridPoint(x, y)

    @Test
    fun aColumnStaysUprightAndABeamLevelHoweverTheFingerWanders() {
        val column = proposedPart(PartType.LIGHT_COLUMN, p(0, 0), p(2, 2), "x")
        assertEquals(p(0, 2), column.b)
        val beam = proposedPart(PartType.LIGHT_BEAM, p(0, 2), p(3, 0), "x")
        assertEquals(p(3, 2), beam.b)
    }

    @Test
    fun aColumnOrABeamIsNeverProposedLongerThanItsTypeCanBe() {
        val most = PartType.LIGHT_COLUMN.maxLength
        val up = proposedPart(PartType.LIGHT_COLUMN, p(0, 0), p(0, most + 5), "x")
        assertEquals(p(0, most), up.b)
        val down = proposedPart(PartType.LIGHT_COLUMN, p(0, most + 5), p(0, 0), "x")
        assertEquals(p(0, 5), down.b)
    }

    @Test
    fun aBraceAndAWallGoWhereTheFingerIs() {
        assertEquals(p(3, 2), proposedPart(PartType.BRACE, p(0, 0), p(3, 2), "x").b)
        assertEquals(p(2, 2), proposedPart(PartType.WALL, p(0, 0), p(2, 2), "x").b)
    }

    @Test
    fun aTouchMeansTheNearestPointAndNeverOneOutsideTheGrid() {
        assertEquals(p(1, 2), nearestGridPoint(level, 1.4, 1.6))
        assertEquals(p(0, 0), nearestGridPoint(level, -3.0, -0.6))
        assertEquals(p(level.width, level.height), nearestGridPoint(level, 99.0, 99.0))
    }

    @Test
    fun aPartThatIsBuiltGetsAnIdOfItsOwnAndCanBeUndoneAndRedone() {
        val (one, refusal) = GameEditorState().adding(level, PartType.LIGHT_COLUMN, p(0, 0), p(0, 2))
        assertNull(refusal)
        assertEquals(1, one.build.parts.size)
        assertTrue(one.canUndo)
        assertFalse(one.canRedo)

        val undone = one.undone()
        assertTrue(undone.build.parts.isEmpty())
        assertEquals(one.build, undone.redone().build)

        // An id is never given twice, even to the part that takes the place of an undone one.
        val (again, _) = undone.adding(level, PartType.LIGHT_COLUMN, p(4, 0), p(4, 2))
        val (two, _) = again.adding(level, PartType.LIGHT_COLUMN, p(0, 0), p(0, 2))
        assertEquals(
            2,
            two.build.parts
                .map { it.id }
                .distinct()
                .size,
        )
    }

    @Test
    fun aRefusedPartChangesNothingAndSaysWhy() {
        // No foundation under x = 1 in the first level.
        val start = GameEditorState()
        val (same, refusal) = start.adding(level, PartType.LIGHT_COLUMN, p(1, 0), p(1, 2))
        assertEquals(EditRefusal.NO_FOUNDATION, refusal)
        assertEquals(start, same)
        assertFalse(same.canUndo)
    }

    @Test
    fun removingTakesAPartAwayAndClearingCanBeUndone() {
        val (one, _) = GameEditorState().adding(level, PartType.LIGHT_COLUMN, p(0, 0), p(0, 2))
        val (two, _) = one.adding(level, PartType.LIGHT_COLUMN, p(4, 0), p(4, 2))
        val (removed, refusal) =
            two.removing(
                level,
                two.build.parts
                    .first()
                    .id,
            )
        assertNull(refusal)
        assertEquals(listOf(p(4, 0)), removed.build.parts.map { it.a })

        val (same, missing) = removed.removing(level, "no-such-part")
        assertEquals(EditRefusal.NOT_FOUND, missing)
        assertEquals(removed, same)

        val cleared = two.cleared()
        assertTrue(cleared.build.parts.isEmpty())
        assertEquals(two.build, cleared.undone().build)
    }

    @Test
    fun theLineUnderAFingerIsMeantBeforeTheWallBehindIt() {
        val wall = GamePart("w", p(0, 0), p(2, 2), PartType.WALL)
        val column = GamePart("c", p(0, 0), p(0, 2), PartType.LIGHT_COLUMN)
        val brace = GamePart("b", p(0, 0), p(2, 2), PartType.BRACE)
        val parts = listOf(wall, column, brace)

        assertEquals("c", partAt(parts, 0.1, 1.0, reach = 0.3)?.id)
        assertEquals("b", partAt(parts, 1.05, 1.0, reach = 0.3)?.id)
        // Inside the wall, away from every line: the wall.
        assertEquals(PartKind.WALL, partAt(parts, 1.6, 0.5, reach = 0.3)?.type?.kind)
        assertNull(partAt(parts, 3.5, 1.0, reach = 0.3))
    }

    @Test
    fun theEndsLitFromAStartAreThoseAPartCouldReallyReachAndBeBuilt() {
        val ends = endsFrom(level, p(0, 0), PartType.LIGHT_COLUMN) { checkPart(level, GameBuild(), it) }
        // Straight up from a foundation, as far as a light column goes, and nowhere else.
        assertTrue(ends.isNotEmpty())
        assertTrue(ends.all { it.x == 0 && it.y in 1..PartType.LIGHT_COLUMN.maxLength })
        // From a point with no foundation under it nothing can start.
        assertTrue(endsFrom(level, p(1, 0), PartType.LIGHT_COLUMN) { checkPart(level, GameBuild(), it) }.isEmpty())
    }
}
