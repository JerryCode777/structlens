package io.github.jerrycode777.structlens.features.game.building

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.game.BuildingBuild
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevel
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingRun
import io.github.jerrycode777.structlens.core.game.FreeSiteSize
import io.github.jerrycode777.structlens.core.game.RunOutcome
import io.github.jerrycode777.structlens.core.game.StudioSolutions
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.game.costIn
import io.github.jerrycode777.structlens.core.game.placeHintOf
import io.github.jerrycode777.structlens.core.game.simulateBuilding
import io.github.jerrycode777.structlens.features.game.CLIENT_DIALOGUE_TAG
import io.github.jerrycode777.structlens.features.game.GAME_TEST_TAG
import io.github.jerrycode777.structlens.features.game.LESSON_GOT_IT_TAG
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/**
 * The senior helps a stuck player as a puzzle game does: after a failed test, hints one by one, the
 * idea, the place and the studio's solution, which caps the visit at one star; after a pass, the
 * studio's solution to compare costs with.
 */
@OptIn(ExperimentalTestApi::class)
class BuildingHintsUiTest {
    private val level = assertNotNull(BuildingLevels.byId("first-beam"))
    private val results = mutableListOf<BuildingRun>()

    private fun ComposeUiTest.show(
        build: BuildingBuild,
        on: BuildingLevel = level,
        language: AppLanguage = AppLanguage.ENGLISH,
    ) {
        val words = buildingLevelText(on, language.content)
        setContentIn(language) {
            Box(Modifier.requiredSize(1000.dp, 760.dp)) {
                BuildingPlanScreen(
                    on,
                    words.title,
                    onBack = {},
                    lesson = words.lesson.takeIf { on.scored },
                    onResult = { results += it },
                    initialBuild = build,
                    reducedMotion = true,
                )
            }
        }
        waitForIdle()
        if (on.scored) {
            onNode(hasTestTag(CLIENT_DIALOGUE_TAG)).assertExists()
            onNode(
                hasText(
                    if (language ==
                        AppLanguage.SPANISH
                    ) {
                        "Aceptar el encargo"
                    } else {
                        "Take the job"
                    },
                ),
            ).performClick()
            waitForIdle()
        }
    }

    private fun ComposeUiTest.test() {
        onNode(hasTestTag(GAME_TEST_TAG)).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.press(tag: String) {
        onNode(hasTestTag(tag)).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.has(tag: String) = onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun afterAFailedTestTheSeniorOffersHintsOneByOneAndTheStudiosSolutionCapsThePassAtOneStar() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(BuildingFixtures.frame(level))
            test()
            assertEquals(RunOutcome.COLLAPSES, results.last().outcome)
            onNode(hasTestTag(HINT_OFFER_TAG) and hasAnyDescendant(hasText("Want a hint?"))).assertExists()
            assertEquals(false, has(HINT_IDEA_TAG))

            // Hint 1: the idea, the level's lesson.
            press(HINT_OFFER_TAG)
            onNode(
                hasTestTag(HINT_IDEA_TAG) and hasText(buildingLevelText(level, Language.ENGLISH).lesson),
            ).assertExists()
            assertEquals(false, has(HINT_PLACE_TAG))
            onNode(hasTestTag(HINT_OFFER_TAG) and hasAnyDescendant(hasText("Another hint"))).assertExists()

            // Hint 2: where it broke, and what helps there.
            press(HINT_OFFER_TAG)
            onNode(hasTestTag(HINT_PLACE_TAG) and hasText("try a heavy beam there", substring = true)).assertExists()
            // The frame of the line it points at is the one shown.
            val failing = BuildingFixtures.frame(level)
            val place = assertNotNull(placeHintOf(level, failing, simulateBuilding(level, failing)))
            onNode(hasTestTag(BUILDING_LINE_TAG + place.line!!.id)).assertIsSelected()
            assertEquals(false, has(HINT_STUDIO_TAG))
            onNode(
                hasTestTag(HINT_OFFER_TAG) and hasAnyDescendant(hasText("See how the senior would build it")),
            ).assertExists()

            // Hint 3: the studio's solution, drawn faint on the plan, with the way to copy it.
            press(HINT_OFFER_TAG)
            onNode(hasTestTag(HINT_STUDIO_TAG) and hasText("A 3-star solution from the studio", substring = true))
                .assertExists()
            assertEquals(false, has(HINT_OFFER_TAG), "no hint after the third")
            onNode(hasTestTag(PLAN_STAGE_TAG) and hasContentDescription("studio's solution", substring = true))
                .assertExists()

            // Copied, it is the build; tested, it stands, and this visit gives one star.
            press(HINT_COPY_TAG)
            val solution = StudioSolutions.of(level.id)!!
            onNode(
                hasTestTag(BUILDING_BUDGET_TAG) and
                    hasContentDescription(
                        "Coins left: ${level.budget - solution.costIn(level.grid)} of ${level.budget}",
                    ),
            ).assertExists()
            onNode(hasTestTag(STUDIO_GHOST_TAG)).assertExists()
            test()
            val passed = results.last()
            assertEquals(RunOutcome.STANDS, passed.outcome)
            assertEquals(1, passed.stars, "seeing the studio's solution caps the visit at one star")
            press(LESSON_GOT_IT_TAG)
            onNode(hasTestTag(HINT_CAPPED_TAG)).assertExists()
        }

    @Test
    fun aPassOffersTheStudiosSolutionWithItsCostBesideThePlayers() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(StudioSolutions.of(level.id)!!)
            test()
            assertEquals(3, results.last().stars)
            press(LESSON_GOT_IT_TAG)
            assertEquals(false, has(HINT_OFFER_TAG), "no hint after a pass")
            onNode(hasTestTag(STUDIO_SEE_TAG) and hasAnyDescendant(hasText("See the studio's solution"))).assertExists()
            press(STUDIO_SEE_TAG)
            onNode(hasTestTag(STUDIO_COMPARE_TAG)).assertExists()
            onNode(hasText("Yours cost the same as the studio's.")).assertExists()
            // This pass was tested before the solution was seen: it keeps its three stars, and says nothing of a cap.
            assertEquals(false, has(HINT_CAPPED_TAG))
            assertEquals(3, results.last().stars)
            onNode(hasTestTag(PLAN_STAGE_TAG) and hasContentDescription("studio's solution", substring = true))
                .assertExists()
        }

    @Test
    fun theHintsSpeakSpanish() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            show(BuildingFixtures.frame(level), language = AppLanguage.SPANISH)
            test()
            onNode(hasTestTag(HINT_OFFER_TAG) and hasAnyDescendant(hasText("¿Una pista?"))).assertExists()
            press(HINT_OFFER_TAG)
            press(HINT_OFFER_TAG)
            onNode(hasTestTag(HINT_PLACE_TAG) and hasText("viga gruesa", substring = true)).assertExists()
            onNode(
                hasTestTag(HINT_OFFER_TAG) and hasAnyDescendant(hasText("Mira cómo lo construiría el sénior")),
            ).assertExists()
            press(HINT_OFFER_TAG)
            onNode(hasTestTag(HINT_COPY_TAG) and hasAnyDescendant(hasText("Cópiala"))).assertExists()
        }

    @Test
    fun theFreeSiteGivesNoHints() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val free = BuildingLevels.freeSite(FreeSiteSize.entries.first(), shake = 1.0)
            show(BuildingFixtures.frame(free), on = free)
            test()
            assertNotEquals(RunOutcome.STANDS, results.last().outcome, "the free building falls")
            assertEquals(false, has(HINT_OFFER_TAG))
            assertEquals(false, has(STUDIO_SEE_TAG))
        }
}
