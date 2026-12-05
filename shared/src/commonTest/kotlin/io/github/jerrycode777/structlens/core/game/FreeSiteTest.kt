package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The free building site, set up by the player before they build. */
class FreeSiteTest {
    @Test
    fun theDefaultIsATwoStoreyHomeOfTwoBaysShakenLightlyBothWays() {
        val spec = FreeSiteSpec()
        assertEquals(spec, spec.normalized())
        val site = BuildingLevels.freeSite(spec)
        assertEquals(BuildingGrid(xs = listOf(0, 4, 8), ys = listOf(0, 4), storeys = listOf(3, 3)), site.grid)
        assertEquals(BuildingLevels.FREE_SITE_ID, site.id)
        assertFalse(site.scored)
        assertEquals(PartType.entries.toSet(), site.allowed)
        assertEquals(SlabType.entries.toSet(), site.slabs)
        assertEquals(site.grid.xs.size * site.grid.ys.size, site.foundations.size)
        assertEquals(listOf(1, 2), site.loads.map { it.level })
        assertTrue(site.loads.all { it.dead == FreeSiteUse.HOME.dead && it.people == FreeSiteUse.HOME.people })
        assertEquals(0.0, site.wind)
        assertEquals(BuildingLevels.FREE_DEFAULT_SHAKE, site.shake)
        assertEquals(listOf(Axis.X, Axis.Y), site.shakeAlong)
    }

    @Test
    fun theSpecSetsTheGridTheFloorsAndTheTest() {
        val spec =
            FreeSiteSpec(
                baysAlongX = 3,
                baysAlongY = 2,
                spanAlongX = 4,
                spanAlongY = 6,
                storeys = 3,
                storeyHeight = 4,
                use = FreeSiteUse.LIBRARY,
                people = false,
                wind = 5.0,
                windAlong = listOf(Axis.Y),
                shake = 0.0,
                shakeAlong = listOf(Axis.X),
            )
        val site = BuildingLevels.freeSite(spec)
        assertEquals(BuildingGrid(listOf(0, 4, 8, 12), listOf(0, 6, 12), listOf(4, 4, 4)), site.grid)
        assertEquals(listOf(1, 2, 3), site.loads.map { it.level })
        assertTrue(site.loads.all { it.dead == FreeSiteUse.LIBRARY.dead && it.people == 0.0 && it.bays == null })
        assertEquals(5.0, site.wind)
        assertEquals(listOf(Axis.Y), site.windAlong)
        assertEquals(0.0, site.shake)
        // Every use is its own row of the table.
        assertEquals(
            FreeSiteUse.entries.size,
            FreeSiteUse.entries
                .map { it.dead to it.people }
                .toSet()
                .size,
        )
        assertTrue(FreeSiteUse.entries.all { it.dead > 0.0 && it.people > 0.0 })
    }

    @Test
    fun aSpecOutOfRangeIsBroughtIntoIt() {
        val wild =
            FreeSiteSpec(
                baysAlongX = 0,
                baysAlongY = 9,
                spanAlongX = 1,
                spanAlongY = 6,
                storeys = 7,
                storeyHeight = 4,
                wind = 99.0,
                windAlong = listOf(Axis.Y, Axis.Y),
                shake = -1.0,
                shakeAlong = emptyList(),
            ).normalized()
        assertEquals(1, wild.baysAlongX)
        assertEquals(FreeSiteSpec.MAX_BAYS, wild.baysAlongY)
        assertEquals(FreeSiteSpec.SPANS.first, wild.spanAlongX)
        // Four bays of six would not fit the site: the span comes down to the longest that does.
        assertEquals(3, wild.spanAlongY)
        assertEquals(BuildingLevel.MAX_STOREYS, wild.storeys)
        assertEquals(3, wild.storeyHeight)
        assertEquals(BuildingLevels.FREE_WIND.endInclusive, wild.wind)
        assertEquals(listOf(Axis.Y), wild.windAlong)
        assertEquals(0.0, wild.shake)
        assertEquals(listOf(Axis.X), wild.shakeAlong)
        assertEquals(wild, wild.normalized())

        val notNumbers = FreeSiteSpec(wind = Double.NaN, shake = Double.POSITIVE_INFINITY).normalized()
        assertEquals(0.0, notNumbers.wind)
        assertEquals(BuildingLevels.FREE_DEFAULT_SHAKE, notNumbers.shake)
        assertEquals(4, FreeSiteSpec(baysAlongX = 3, spanAlongX = 6).normalized().spanAlongX)

        assertEquals(listOf(6, 6, 4, 3), (1..4).map { FreeSiteSpec.maxSpan(it) })
        assertEquals(listOf(4, 4, 4, 3), (1..4).map { FreeSiteSpec.maxStoreyHeight(it) })
    }

    @Test
    fun everySpecInRangeMakesALevelWhosePlainFrameCanBeTested() {
        var levels = 0
        for (bx in 1..FreeSiteSpec.MAX_BAYS) {
            for (by in 1..FreeSiteSpec.MAX_BAYS) {
                for (storeys in 1..BuildingLevel.MAX_STOREYS) {
                    for (sx in FreeSiteSpec.SPANS.first..FreeSiteSpec.maxSpan(bx)) {
                        for (sy in FreeSiteSpec.SPANS.first..FreeSiteSpec.maxSpan(by)) {
                            for (height in FreeSiteSpec.STOREY_HEIGHTS.first..FreeSiteSpec.maxStoreyHeight(storeys)) {
                                val spec = FreeSiteSpec(bx, by, sx, sy, storeys, height)
                                assertEquals(spec, spec.normalized(), "$spec")
                                val site = BuildingLevels.freeSite(spec)
                                assertTrue(site.grid.isWellFormed, "$spec")
                                val frame = BuildingFixtures.frame(site)
                                assertTrue(frame.parts.size <= BuildingLevel.MAX_PARTS, "$spec: ${frame.parts.size}")
                                assertEquals(emptyList(), buildingGapsOf(site, frame), "$spec")
                                levels++
                            }
                        }
                    }
                }
            }
        }
        assertTrue(levels > 500, "$levels")
        // The largest of each shape, with the heaviest use, people, the strongest wind and shaking both
        // ways: its plain frame is tested to the end, whatever it does.
        for (bx in 1..FreeSiteSpec.MAX_BAYS) {
            for (by in 1..FreeSiteSpec.MAX_BAYS) {
                for (storeys in 1..BuildingLevel.MAX_STOREYS) {
                    val spec =
                        FreeSiteSpec(
                            baysAlongX = bx,
                            baysAlongY = by,
                            spanAlongX = FreeSiteSpec.maxSpan(bx),
                            spanAlongY = FreeSiteSpec.maxSpan(by),
                            storeys = storeys,
                            storeyHeight = FreeSiteSpec.maxStoreyHeight(storeys),
                            use = FreeSiteUse.LIBRARY,
                            wind = BuildingLevels.FREE_WIND.endInclusive,
                            windAlong = listOf(Axis.X, Axis.Y),
                            shake = BuildingLevels.FREE_SHAKE.endInclusive,
                        )
                    val site = BuildingLevels.freeSite(spec)
                    val run = simulateBuilding(site, BuildingFixtures.frame(site))
                    assertTrue(run.outcome != RunOutcome.NOT_READY, "$spec")
                    assertEquals(0, run.stars, "$spec")
                }
            }
        }
    }

    @Test
    fun aGentleHomeOnItsPlainFrameStandsAndAHarderTestWorksItHarder() {
        val calm = FreeSiteSpec(people = false, shake = 0.0)
        val site = BuildingLevels.freeSite(calm)
        val frame = BuildingFixtures.frame(site, PartType.HEAVY_COLUMN, PartType.HEAVY_BEAM)
        val still = simulateBuilding(site, frame)
        assertEquals(RunOutcome.STANDS, still.outcome)
        val busy = simulateBuilding(BuildingLevels.freeSite(calm.copy(people = true)), frame)
        val crowded = simulateBuilding(BuildingLevels.freeSite(calm.copy(people = true, use = FreeSiteUse.HALL)), frame)
        assertTrue(still.hardestUse < busy.hardestUse && busy.hardestUse < crowded.hardestUse)
    }

    @Test
    fun theReadySizesAreSpecsOfSquareBaysForAHome() {
        for (size in FreeSiteSize.entries) {
            val site = BuildingLevels.freeSite(size)
            assertEquals(size.grid, site.grid, "$size")
            assertTrue(site.loads.all { it.dead == FreeSiteUse.HOME.dead && it.people == FreeSiteUse.HOME.people })
        }
    }

    @Test
    fun aBuildKeepsWhatStillFitsWhenTheSiteIsSetUpSmaller() {
        val big = BuildingLevels.freeSite(FreeSiteSpec(baysAlongX = 3, storeys = 3))
        val small = BuildingLevels.freeSite(FreeSiteSpec(baysAlongX = 2, storeys = 2))
        val built = BuildingFixtures.frame(big)
        val kept = built.keptFor(small)
        assertTrue(kept.parts.size < built.parts.size)
        assertTrue(kept.parts.all { checkBuildingPart(small, kept.copy(parts = kept.parts - it), it) == null })
        assertEquals(
            BuildingFixtures
                .frame(small)
                .parts
                .map { it.id }
                .toSet(),
            kept.parts.map { it.id }.toSet(),
        )
        assertTrue(simulateBuilding(small, kept).outcome != RunOutcome.NOT_READY)
        // Bays grown past the thin slab's reach: its slabs are dropped and the floors must be laid again.
        val wide = BuildingLevels.freeSite(FreeSiteSpec(spanAlongX = 6, spanAlongY = 6))
        val thin = BuildingFixtures.frame(BuildingLevels.freeSite(FreeSiteSpec()))
        assertTrue(thin.keptFor(wide).parts.none { it is BuildingPart.Slab })
        assertEquals(thin, thin.keptFor(BuildingLevels.freeSite(FreeSiteSpec())))
    }

    @Test
    fun aSpecIsKeptAndReadBackAsJson() {
        val json = Json { ignoreUnknownKeys = true }
        val spec =
            FreeSiteSpec(
                baysAlongX = 4,
                baysAlongY = 3,
                spanAlongX = 3,
                spanAlongY = 4,
                storeys = 4,
                storeyHeight = 3,
                use = FreeSiteUse.HALL,
                people = false,
                wind = 7.5,
                windAlong = listOf(Axis.Y, Axis.X),
                shake = 0.4,
                shakeAlong = listOf(Axis.Y),
            )
        assertEquals(
            spec,
            json.decodeFromString(FreeSiteSpec.serializer(), json.encodeToString(FreeSiteSpec.serializer(), spec)),
        )
        assertEquals(FreeSiteSpec(), json.decodeFromString(FreeSiteSpec.serializer(), "{}"))
    }

    @Test
    fun theNeedsReadTheTestBeforeAnythingIsBuilt() {
        assertEquals(listOf(FreeSiteNeed.STIFF_BOTH_WAYS), freeSiteNeeds(FreeSiteSpec()))
        assertEquals(listOf(FreeSiteNeed.WEIGHT_ONLY), freeSiteNeeds(FreeSiteSpec(shake = 0.0)))
        assertEquals(
            listOf(FreeSiteNeed.STIFF_ALONG_Y),
            freeSiteNeeds(FreeSiteSpec(shake = 0.0, wind = 4.0, windAlong = listOf(Axis.Y))),
        )
        assertEquals(
            listOf(FreeSiteNeed.STIFF_ALONG_X),
            freeSiteNeeds(FreeSiteSpec(shakeAlong = listOf(Axis.X))),
        )
        assertEquals(
            listOf(FreeSiteNeed.STIFF_BOTH_WAYS),
            freeSiteNeeds(FreeSiteSpec(wind = 4.0, windAlong = listOf(Axis.Y), shakeAlong = listOf(Axis.X))),
        )
        val calm = FreeSiteSpec(shake = 0.0)
        assertTrue(FreeSiteNeed.THICK_SLAB in freeSiteNeeds(calm.copy(spanAlongX = 5, spanAlongY = 5)))
        assertFalse(FreeSiteNeed.THICK_SLAB in freeSiteNeeds(calm.copy(spanAlongX = 6, spanAlongY = 4)))
        assertTrue(FreeSiteNeed.ONE_WAY_SLABS in freeSiteNeeds(calm.copy(spanAlongX = 6, spanAlongY = 3)))
        assertTrue(FreeSiteNeed.HEAVY_FLOORS in freeSiteNeeds(calm.copy(use = FreeSiteUse.LIBRARY)))
        assertTrue(FreeSiteNeed.CROWD in freeSiteNeeds(calm.copy(use = FreeSiteUse.HALL)))
        assertFalse(FreeSiteNeed.CROWD in freeSiteNeeds(calm.copy(use = FreeSiteUse.HALL, people = false)))
        assertTrue(FreeSiteNeed.TALL_AND_PUSHED in freeSiteNeeds(FreeSiteSpec(storeys = 3)))
        assertFalse(FreeSiteNeed.TALL_AND_PUSHED in freeSiteNeeds(calm.copy(storeys = 4)))
        // A spec out of range is read as it will be built.
        assertFalse(FreeSiteNeed.THICK_SLAB in freeSiteNeeds(calm.copy(baysAlongX = 4, spanAlongX = 6, spanAlongY = 6)))
    }

    @Test
    fun everyNeedAndUseIsSaidInBothLanguages() {
        for (language in Language.entries) {
            val needs = FreeSiteNeed.entries.map { freeSiteNeedText(it, language) }
            assertEquals(needs.size, needs.toSet().size, "$language")
            assertTrue(needs.all { it.isNotBlank() && it.endsWith(".") }, "$language")
            val uses = FreeSiteUse.entries.map { freeSiteUseName(it, language) }
            assertEquals(uses.size, uses.toSet().size, "$language")
        }
        assertTrue(
            FreeSiteNeed.entries.all {
                freeSiteNeedText(
                    it,
                    Language.ENGLISH,
                ) != freeSiteNeedText(it, Language.SPANISH)
            },
        )
    }

    /**
     * The README's walkthrough: one bay, one storey, the ground shaking "very strong" (the top third of the
     * slider). For every use, the light frame falls in the shaking, and the same frame in heavy parts stands.
     */
    @Test
    fun aOneBayOneStoreyLightFrameFallsInVeryStrongShakingAndStandsInHeavyParts() {
        val top = BuildingLevels.FREE_SHAKE.endInclusive
        for (use in FreeSiteUse.entries) {
            for (shake in listOf(top * 2 / 3, top * 5 / 6, top)) {
                val site =
                    BuildingLevels.freeSite(
                        FreeSiteSpec(baysAlongX = 1, baysAlongY = 1, storeys = 1, use = use, shake = shake),
                    )
                val light = BuildingFixtures.frame(site)
                assertEquals(9, light.parts.size, "four columns, four beams and a slab")
                val fell = simulateBuilding(site, light)
                assertEquals(RunOutcome.COLLAPSES, fell.outcome, "$use at $shake")
                assertEquals(RunPhase.QUAKE, fell.firstBreak?.phase, "$use at $shake")
                val heavy = BuildingFixtures.frame(site, PartType.HEAVY_COLUMN, PartType.HEAVY_BEAM)
                assertEquals(RunOutcome.STANDS, simulateBuilding(site, heavy).outcome, "$use at $shake")
            }
        }
    }
}
