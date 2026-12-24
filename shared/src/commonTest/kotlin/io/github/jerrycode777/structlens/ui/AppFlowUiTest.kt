package io.github.jerrycode777.structlens.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.jerrycode777.structlens.App
import io.github.jerrycode777.structlens.core.agent.AgentReply
import io.github.jerrycode777.structlens.core.agent.FindingExplanationRequest
import io.github.jerrycode777.structlens.core.agent.InterviewRequest
import io.github.jerrycode777.structlens.core.agent.PhotoAnalysisRequest
import io.github.jerrycode777.structlens.core.agent.ScriptedVisionAgent
import io.github.jerrycode777.structlens.core.agent.VisionAgent
import io.github.jerrycode777.structlens.core.assessment.ContextQuestion
import io.github.jerrycode777.structlens.core.assessment.locationContextFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AppearanceColour
import io.github.jerrycode777.structlens.core.domain.BuildingAppearance
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.Countries
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.domain.EvidenceConfidence
import io.github.jerrycode777.structlens.core.domain.EvidenceQuality
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.MemberSizes
import io.github.jerrycode777.structlens.core.domain.PhotoScopeIssue
import io.github.jerrycode777.structlens.core.domain.PlanCell
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanSegment
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.RoofShape
import io.github.jerrycode777.structlens.core.domain.SectionCm
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.domain.StructuralObservation
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.evidence.PhotoImportResult
import io.github.jerrycode777.structlens.core.evidence.PickedPhoto
import io.github.jerrycode777.structlens.core.evidence.TestImages
import io.github.jerrycode777.structlens.core.game.Axis
import io.github.jerrycode777.structlens.core.game.BuildingFixtures
import io.github.jerrycode777.structlens.core.game.BuildingLevels
import io.github.jerrycode777.structlens.core.game.BuildingPart
import io.github.jerrycode777.structlens.core.game.Chapter
import io.github.jerrycode777.structlens.core.game.GameProgress
import io.github.jerrycode777.structlens.core.game.GameProgressStore
import io.github.jerrycode777.structlens.core.game.GameStory
import io.github.jerrycode777.structlens.core.game.LevelRecord
import io.github.jerrycode777.structlens.core.game.PartType
import io.github.jerrycode777.structlens.core.game.PlanNode
import io.github.jerrycode777.structlens.core.game.buildingLevelText
import io.github.jerrycode777.structlens.core.sound.SoundCue
import io.github.jerrycode777.structlens.core.sound.SoundPlayer
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.features.game.GAME_MAP_TAG
import io.github.jerrycode777.structlens.features.game.building.BuildingGuide
import io.github.jerrycode777.structlens.features.game.building.PlanViewKey
import io.github.jerrycode777.structlens.features.game.building.playTheTutorial
import io.github.jerrycode777.structlens.features.game.cell
import io.github.jerrycode777.structlens.features.plan.freehand.PlanFixtures
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.features.settings.AppSettings
import io.github.jerrycode777.structlens.features.settings.SETTINGS_ADVANCED_TAG
import io.github.jerrycode777.structlens.features.settings.SETTINGS_DEMO_ACCESS_TAG
import io.github.jerrycode777.structlens.features.shell.BACK_TO_TOWN_TAG
import io.github.jerrycode777.structlens.features.welcome.DEMO_ACCESS_NOTE_TAG
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Drives the real [App] through its main flows without a window. Nodes are found by the same
 * English and Spanish texts a user reads, so a renamed label breaks the test that depends on it.
 */
@OptIn(ExperimentalTestApi::class)
class AppFlowUiTest {
    // Settings and secrets are kept beside the assessments folder, so each test gets its own parent.
    private val dataDirectory =
        Path(SystemTemporaryDirectory, "structlens-ui-test-${Random.nextLong().toString(16)}", "assessments")

    /**
     * Shows the app in a box of a fixed size, so each test decides which layout it exercises. The
     * default is wide enough for the navigation rail; [NARROW_WIDTH] gives the phone layout.
     */
    private fun ComposeUiTest.launchApp(
        width: Dp = WIDE_WIDTH,
        agent: VisionAgent? = null,
        intoTheScreening: Boolean = true,
        skipTheStory: Boolean = true,
        sounds: SoundPlayer? = null,
        settings: AppSettings = AppSettings(AppLanguage.ENGLISH),
        demoAccessByDefault: Boolean = false,
    ) {
        // A flow of the screening starts as a returning player's would: the tutorial behind them, so Play
        // leads into the town. Progress a test wrote itself is kept.
        if (intoTheScreening && !SystemFileSystem.exists(progressFile())) passed(0)
        setContent {
            Box(Modifier.requiredSize(width, HEIGHT)) {
                App(
                    dataDirectory = dataDirectory.toString(),
                    settings = settings,
                    agentOverride = agent,
                    soundPlayer = sounds,
                    // The screening is tested without a key and without the contest demo access: nothing
                    // a test does may reach the author's server. One test shows the app's default on.
                    demoAccessByDefault = demoAccessByDefault,
                )
            }
        }
        if (skipTheStory) skipTheStory()
        if (intoTheScreening) enterProfessionalModeThroughTheTown()
    }

    /**
     * A new player's first launch opens on the opening story, over the title; a test about something
     * else skips it. The title and the story come together, once the progress is read, so when the
     * title is there the story is too, or will not come.
     */
    private fun ComposeUiTest.skipTheStory() {
        awaitText(GAME_TITLE)
        waitForIdle()
        if (count(hasTestTag("game-story-skip")) > 0) onNodeWithTag("game-story-skip").performClick()
        waitUntil("the story to close", TIMEOUT_MILLIS) { count(hasTestTag("game-story")) == 0 }
    }

    /**
     * The app opens on the title of the game. The screening of a real house is its professional
     * mode, which begins at the player's real home in the town: Play, and then the home. Every flow of
     * the screening starts with this walk, as an owner's would. The tutorial must be behind the player.
     */
    private fun ComposeUiTest.enterProfessionalModeThroughTheTown() {
        playIntoTheTown()
        enterTheRealHome()
        skipTheGuide()
    }

    /** Play, on the title of a player who has had the tutorial: it leads into the town, not into a level. */
    private fun ComposeUiTest.playIntoTheTown() {
        awaitText(GAME_TITLE)
        onNodeWithTag("game-title-play").performClick()
        waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
        assertEquals(0, count(hasTestTag("building-plan")), "Play leads into the town, not into a level")
    }

    /** In the town, the player's real home: the engineer walks there, and professional mode begins. */
    private fun ComposeUiTest.enterTheRealHome() {
        walkToTheRealHome()
        awaitText(WELCOME_TITLE)
    }

    /** In the town, a tap on the player's real home: the engineer walks there and goes to its door. */
    private fun ComposeUiTest.walkToTheRealHome() {
        onNodeWithTag("game-map-place-own-home").performScrollTo().performClick()
        waitForIdle()
    }

    /** A new player's first Play: the name skipped, into the town, where the senior's question is put off. */
    private fun ComposeUiTest.skipTheFirstDayIntoTheTown() {
        firstPlayIntoTheTown()
        click("I'll explore first")
        awaitNoText(TRAINING_QUESTION)
    }

    /** A new player's first Play: the name skipped, and the town, where the firm's senior asks about the training site. */
    private fun ComposeUiTest.firstPlayIntoTheTown() {
        onNodeWithTag("game-title-play").performClick()
        awaitText("What's your name?")
        click("Skip")
        waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
        awaitText(TRAINING_QUESTION)
        assertEquals(0, count(hasTestTag("building-plan")), "the name leads into the town, not into the tutorial")
    }

    /** Yes to the senior: the engineer walks to the training site, and the tutorial opens there. */
    private fun ComposeUiTest.sayYesToTheTrainingSite() {
        click("Yes, show me")
        waitUntil("the tutorial to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
    }

    /**
     * The first visit to professional mode opens on its guide; a test about something else skips it.
     * Once it has been seen it does not open again, so a second visit finds no guide to skip.
     */
    private fun ComposeUiTest.skipTheGuide() {
        runCatching { waitUntil("the guide", GUIDE_MILLIS) { count(hasTestTag("pro-guide-skip")) > 0 } }
        if (count(hasTestTag("pro-guide-skip")) > 0) onNodeWithTag("pro-guide-skip").performClick()
        waitForIdle()
    }

    /**
     * A scripted agent whose interview turn waits until [release] is called, so a test can look at
     * the app while an action is really running. It is synthetic: nothing leaves the test.
     */
    private class SlowAgent : VisionAgent {
        private val gate = CompletableDeferred<Unit>()

        override val isSynthetic: Boolean = true

        fun release() {
            gate.complete(Unit)
        }

        override suspend fun analysePhoto(request: PhotoAnalysisRequest): AgentReply = AgentReply.Proposal()

        override suspend fun continueInterview(request: InterviewRequest): AgentReply {
            gate.await()
            return AgentReply.Proposal(message = "How old is the house?")
        }

        override suspend fun explainFinding(request: FindingExplanationRequest): AgentReply = AgentReply.Proposal()
    }

    /** Creates an assessment and starts an interview turn that stays in progress until the agent is released. */
    private fun ComposeUiTest.startASlowTurn(agent: SlowAgent) {
        launchApp(agent = agent)
        awaitText(WELCOME_TITLE)
        click("My assessments")
        click("New assessment")
        awaitText("Tell us about the building")
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("Busy house")
        click("Continue to photos")
        awaitPhotosStep()
        click("Ask me the next question")
        awaitText("WORKING ON IT")
    }

    private fun ComposeUiTest.awaitEnabled(
        text: String,
        enabled: Boolean,
    ) {
        val matcher = hasText(text) and if (enabled) isEnabled() else isNotEnabled()
        waitUntil("\"$text\" to be ${if (enabled) "enabled" else "disabled"}", TIMEOUT_MILLIS) { count(matcher) > 0 }
    }

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    /** Where the node tagged [tag] stands in the town map, whether scrolled into view or not. */
    private fun ComposeUiTest.inTheMap(tag: String): Rect {
        val node = onNodeWithTag(tag).fetchSemanticsNode()
        return Rect(node.positionInRoot, node.size.toSize())
    }

    /** Waits until [text] is on screen; resources and stored assessments load asynchronously. */
    private fun ComposeUiTest.awaitText(text: String) {
        waitUntil("text \"$text\" to appear", TIMEOUT_MILLIS) { count(hasText(text, substring = true)) > 0 }
    }

    /** Like [awaitText], for content further down a lazy list, which is not composed until scrolled to. */
    private fun ComposeUiTest.scrollToText(text: String) {
        val target = hasText(text, substring = true)
        repeat(count(hasScrollToNodeAction())) { index ->
            runCatching { onAllNodes(hasScrollToNodeAction())[index].performScrollToNode(target) }
        }
        awaitText(text)
    }

    /** Waits for the Photos step: its own row counts the photos, as in "1 / 7 photos". */
    private fun ComposeUiTest.awaitPhotosStep() {
        val count = hasText(" / ", substring = true) and hasText(" photos", substring = true)
        waitUntil("the photos step to appear", TIMEOUT_MILLIS) { count(count) > 0 }
    }

    /**
     * Waits for the AI's proposal. On the way the app asks the typical sizes of what the plan shows;
     * each is answered "I don't know", which is always offered.
     */
    private fun ComposeUiTest.awaitTheProposal() {
        val proposal = hasText("Proposed by the AI from your drawing. Check it before it counts.")
        var card = 1
        while (true) {
            val size = hasText("Size $card of", substring = true)
            waitUntil("size $card or the proposal to appear", TIMEOUT_MILLIS) { count(size) > 0 || count(proposal) > 0 }
            if (count(proposal) > 0) return
            click("I don't know")
            card++
        }
    }

    private fun ComposeUiTest.awaitNoText(text: String) {
        waitUntil("text \"$text\" to disappear", TIMEOUT_MILLIS) { count(hasText(text, substring = true)) == 0 }
    }

    /** Clicks the [index]-th clickable element labelled exactly [text], scrolling to it when it can scroll. */
    private fun ComposeUiTest.click(
        text: String,
        index: Int = 0,
    ) {
        val matcher = hasText(text) and hasClickAction()
        waitUntil("clickable \"$text\" #$index to appear", TIMEOUT_MILLIS) { count(matcher) > index }
        val node = onAllNodes(matcher)[index]
        runCatching { node.performScrollTo() }
        node.performClick()
    }

    /** From a step of an assessment back to the list: to its summary, then back from there. */
    private fun ComposeUiTest.backToTheList(
        summary: String = "Summary",
        back: String = "Back",
    ) {
        click(summary)
        waitUntil("the way back from the summary", TIMEOUT_MILLIS) { count(hasContentDescription(back)) > 0 }
        onAllNodes(hasContentDescription(back)).onFirst().performClick()
    }

    private fun ComposeUiTest.openDemoFromWelcome(width: Dp = WIDE_WIDTH) {
        launchApp(width)
        awaitText(WELCOME_TITLE)
        // "See examples" opens the list on its row of examples; the first of them is the two-storey home.
        click("See examples")
        scrollToText(DEMO_TITLE)
        click(DEMO_TITLE)
        click("Findings")
        awaitText("OVERALL REVIEW PRIORITY")
    }

    @Test
    fun welcomeLeadsToTheAssessmentList() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            awaitText("Preliminary screening and guidance. Not a safety certificate.")
            // The invitation, and nothing asked before drawing.
            awaitText("The floor plan, seen from above. No form first: your first stroke starts it.")
            awaitText("Draw the outline of your house here, then its walls.")
            // A photo is the other way in; the desktop test window has no camera, so it is the library.
            assertEquals(1, count(hasText("Choose a photo") and hasClickAction()))

            click("My assessments")

            awaitText("New assessment")
            awaitText(DEMO_TITLE)
        }

    @Test
    fun theHomeScreenKeepsTheExamplesApartFromTheOwnersAssessments() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            // Nothing saved yet: the examples lead, and the owner's list says how to start.
            awaitText(EXAMPLES_HEADING)
            awaitText("Synthetic cases to explore. They are not real buildings.")
            awaitText(DEMO_TITLE)
            awaitText("DEMO DATA")
            scrollToText("YOUR ASSESSMENTS · 0")
            scrollToText("You have no assessments of your own yet")
        }

    @Test
    fun theOwnersAssessmentsAreCountedWithoutTheExamplesAndComeFirst() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "own-house", title = "Own house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            awaitText("YOUR ASSESSMENTS · 1")
            awaitText("Own house")
            assertEquals(0, count(hasText("You have no assessments of your own yet", substring = true)))

            // The banner's way in to the examples brings them into view.
            click("See an example")
            awaitText(EXAMPLES_HEADING)
            click(DEMO_TITLE)
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
        }

    private val onThePeruvianCoast =
        BuildingProfile(primaryMaterial = ConstructionMaterial.CONFINED_MASONRY, storeys = 2)
            .withPlace(
                BuildingLocation(
                    countryCode = Countries.PERU_CODE,
                    countryName = "Peru",
                    division = "Arequipa",
                    setting = GeographicSetting.COAST,
                ),
            )

    @Test
    fun theDetailsStartWithThePlaceAndAskWhatThePlaceCallsFor() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(
                BuildingAssessment(id = "coast-house", title = "Coast house", profile = onThePeruvianCoast),
            )
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Coast house")
            click("Place and details")

            awaitText("Where is it?")
            awaitText("No address needed. Only the area is saved: never a street, never a GPS position.")
            // Timber and steel are among the materials, and the coast brings its own question.
            scrollToText("Timber")
            scrollToText("Steel")
            val rust = ContextQuestion.RUST_NEAR_THE_SEA.textIn(Language.ENGLISH)
            scrollToText(rust)
            // Answers repeat per question; the one right under the rust question is the fourth "Yes"
            // only if the questions above it are the three of the form, so it is found by its question.
            val yesUnderRust = onAllNodes(hasText("Yes") and hasClickAction())
            val index =
                (0 until count(hasText("Yes") and hasClickAction())).first { candidate ->
                    yesUnderRust[candidate].fetchSemanticsNode().positionInRoot.y >
                        onNode(hasText(rust)).fetchSemanticsNode().positionInRoot.y
                }
            yesUnderRust[index].performScrollTo().performClick()

            // The details are the fourth step of a stored assessment: saving them leads on, not back.
            click("Save and continue")
            waitUntil("the answer to be saved", TIMEOUT_MILLIS) {
                runSavedAssessments()
                    .single()
                    .profile.siteContext.rustNearTheSea == Answer.YES
            }
            // Saving the form keeps the place it was opened with.
            assertEquals(onThePeruvianCoast.declaredPlace, runSavedAssessments().single().profile.declaredPlace)
        }

    @Test
    fun theReportHasALocationBlockThatNamesTheOwnerAsItsSource() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(
                BuildingAssessment(id = "coast-house", title = "Coast house", profile = onThePeruvianCoast),
            )
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Coast house")
            click("Report")

            scrollToText("Location and context")
            val context = locationContextFor(onThePeruvianCoast)
            scrollToText("${context.declared.first().label}: ${context.declared.first().value}")
            // No seismic zone is stated: the report says a professional has to confirm it.
            scrollToText(context.seismicZoneNote)
            scrollToText("BASED ON · Declared by the owner")
        }

    @Test
    fun thePlaceIsAThirdQuickThingAfterTheFirstPhoto() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(crackedWallHouse("quick-place", "Quick place house", EvidenceQuality.SUFFICIENT))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Quick place house")
            click("Photos")

            scrollToText("Where is it? Country and department are enough for now; the rest can wait.")
            assertEquals(0, count(hasText("No address needed", substring = true)))
            click("Choose the place")
            awaitText("No address needed. Only the area is saved: never a street, never a GPS position.")
        }

    @Test
    fun onANarrowWindowTheStepBarNamesTheAssessmentAndLeadsBackToItsSummary() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "named-house", title = "Named house"))
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Named house")
            click("Photos")

            awaitText("Step 3 of 6 · Photos")
            assertTrue(count(hasText("Named house")) > 0)
            onNode(hasContentDescription("Back to the summary")).performClick()
            awaitText("Continue: Your drawing")
        }

    @Test
    fun onTheFindingsTheMissingFactsLeadToTheDetailsWithOneAction() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(crackedWallHouse("lead-house", "Lead house", EvidenceQuality.SUFFICIENT))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Lead house")
            click("Findings")

            awaitText("Tell us two things to complete this")
            // One way on from here, not a form inside the list of findings.
            assertEquals(0, count(hasText("Which one looks like your home or building?")))
            click("Complete the details")
            awaitText("Tell us about the building")
            // The details of a building with a photo and the two facts missing are the step to do now.
            assertTrue(count(hasText("Place and details")) > 0)
        }

    @Test
    fun openingTheFindingsOfAnAssessmentWithoutPhotosLeavesThePhotosAsTheNextStep() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "bare-house", title = "Bare house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Bare house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")

            click("Summary")
            awaitText("Continue: Your drawing")
            assertEquals(0, count(hasText("DONE")))
        }

    @Test
    fun theSettingsAreReachableFromTheWelcomeScreen() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)

            onAllNodes(hasContentDescription("Settings")).onFirst().performClick()

            awaitText("Advanced: use your own AI key")
        }

    @Test
    fun onANarrowWindowTheProfileStaysReachableOnceTheTwoFactsAreKnown() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val known = BuildingProfile(primaryMaterial = ConstructionMaterial.ADOBE, storeys = 1)
            saveBeforeLaunch(
                crackedWallHouse("known-house", "Known house", EvidenceQuality.SUFFICIENT).copy(profile = known),
            )
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Known house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            // Nothing on the findings asks for the two facts any more, so nothing there leads to the form.
            assertEquals(0, count(hasText("Tell us two things to complete this")))

            // The step bar leads to the summary, where every step is one tap away.
            click("Step 5 of 6 · Findings")
            awaitText("Continue: Report")
            click("Place and details")
            awaitText("Tell us about the building")
            awaitText("Step 4 of 6 · Place and details")

            // The first step, which holds the drawing and the sheets, is one tap away on the summary.
            click("Step 4 of 6 · Place and details")
            click("Your drawing")
            awaitText("Do you have the building's drawings on paper?")
            onAllNodes(hasContentDescription("Settings")).onFirst().performClick()
            awaitText("Advanced: use your own AI key")
        }

    @Test
    fun theExampleBuildingsStayOneTapAwayInTheProfileForm() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("New assessment")
            awaitText("Which one looks like your home or building?")

            // "None of these" is not a dead end: it puts the examples away and leaves the questions.
            click("None of these, or not sure")
            awaitNoText("Which one looks like your home or building?")
            awaitText("How many storeys does it have?")

            click("See the examples")
            awaitText("Which one looks like your home or building?")
        }

    @Test
    fun oneAssessmentCanBeDeletedAfterConfirming() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "keep-house", title = "Keep house"))
            saveBeforeLaunch(BuildingAssessment(id = "drop-house", title = "Drop house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Drop house")
            click("Place and details")
            awaitText("Tell us about the building")

            click("Delete this assessment")
            awaitText("Delete this assessment?")
            click("Cancel")
            awaitNoText("Delete this assessment?")
            assertEquals(2, runSavedAssessments().size)

            click("Delete this assessment")
            click("Delete")
            awaitText("YOUR ASSESSMENTS · 1")
            assertEquals(listOf("Keep house"), runSavedAssessments().map { it.title })
        }

    @Test
    fun anExampleSaysItIsReadOnlyOnItsFindingsAndReportAtBothWidths() {
        for (width in listOf(NARROW_WIDTH, WIDE_WIDTH)) {
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                openDemoFromWelcome(width)
                awaitText("Example: read-only. Start your own with a photo.")
                assertEquals(1, count(hasText("Choose a photo") and hasClickAction()))

                // The findings have no report button of their own: the step that follows is offered under them.
                click("Next: Report")
                awaitText("What to verify with a professional")
                awaitText("Example: read-only. Start your own with a photo.")
            }
        }
    }

    @Test
    fun theReportOfAnExampleWithADrawnPlanShowsWhatWasAskedAndTheDeclaredLengths() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("See examples")
            scrollToText("Two-storey home over a shop (synthetic demo)")
            click("Two-storey home over a shop (synthetic demo)")
            click("Report")

            awaitText("What to verify with a professional")
            scrollToText("The drawn plan: questions and declared lengths")
            // The questions are a model's and the answers the owner's; here both are synthetic, like the case.
            awaitText("Is the front of the shop open from side to side, with no wall?")
            awaitText("How many columns stand along that open front?")
            awaitText("LENGTHS THE OWNER DECLARED")
            awaitText("8 m · typed on a measure line of the drawing")
            awaitText("6 m · answered for a wall of the plan")
            // The beams of the plan and the sizes the owner gave, with the one not known kept as that.
            awaitText("The plan shows 3 beams.")
            awaitText("TYPICAL SIZES, AS THE OWNER DECLARED THEM")
            awaitText("Columns: 25 × 25 cm")
            awaitText("Beams: 25 × 40 cm")
            awaitText("? Walls: I don't know")
            awaitText("An AI model asked these questions about the owner's drawing.")
        }

    @Test
    fun demoCaseIsLabelledAsDemoDataInTheList() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            awaitText(DEMO_TITLE)
            awaitText("DEMO DATA")
        }

    @Test
    fun openingTheDemoCaseShowsItsFindingsAndTheSyntheticNotice() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()

            awaitText("Added storeys: no engineering assessment, as declared")
            awaitText("High inspection priority")
            awaitText("This tells you what to verify, not whether the house is safe.")
            awaitText("Demo data. This case is synthetic and was not produced by live AI analysis.")
        }

    @Test
    fun theFindingsShowTheModelAsAPictureAndTheListSelectsTheFinding() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()
            // The model is a picture here: it says what it is and takes no touch.
            awaitText("Schematic · not a survey")
            onAllNodesWithTag("building-model-3d").onFirst().assertExists()
            // The first finding is open: its code is on its row, on its title and in its trace.
            assertEquals(3, count(hasText("F-01")))
            assertEquals(1, count(hasText("F-02")))

            click("Visible deterioration in a column")

            waitUntil("the second finding to be open", TIMEOUT_MILLIS) { count(hasText("F-02")) == 3 }
            assertEquals(1, count(hasText("F-01")))
        }

    @Test
    fun theHouseOnTheInspectionOpensTheFindingOfItsPin() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()
            click("Photos")
            awaitText("STILL NEEDED")
            awaitText(SKETCH_CAPTION)

            onAllNodes(hasContentDescription("Finding 2:", substring = true)).onFirst().performScrollTo().performClick()

            awaitText("OVERALL REVIEW PRIORITY")
            waitUntil("the second finding to be open", TIMEOUT_MILLIS) { count(hasText("F-02")) == 3 }
        }

    @Test
    fun aNewAssessmentStartsAtThePhotosAndTheOptionalStepHoldsTheFloorPlan() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "bare-house", title = "Bare house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Bare house")
            // A new assessment says where to start.
            awaitText("Continue: Your drawing")
            awaitText("START HERE")
            click("Photos")
            awaitText("NEXT PHOTO · FACADE")

            // The first step is the whiteboard itself; the grid of squares is gone.
            click("Your drawing")
            awaitText(
                "Draw the outline of your home, then its walls. Use − and + to zoom the page.",
            )
            assertEquals(0, count(hasText("Adjust on a grid")))
            // The sheets of the building's drawings are one quiet line above the board.
            awaitText("Do you have the building's drawings on paper?")
        }

    @Test
    fun theDemoCaseHasNoFloorPlanSketchToEdit() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()

            assertEquals(0, count(hasText("Floor plan sketch") and hasClickAction()))
        }

    @Test
    fun aHandDrawnPlanIsReadByTheAiConfirmedAndShownAsTheShapeOfTheHouse() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // An L drawn as one closed stroke, already saved; no key is set, so the app tidies it itself.
            val corners =
                listOf(
                    100.0 to 100.0,
                    500.0 to 100.0,
                    500.0 to 300.0,
                    300.0 to 300.0,
                    300.0 to 500.0,
                    100.0 to 500.0,
                    100.0 to 100.0,
                )
            val drawing =
                PlanDrawing(
                    listOf(
                        PlanStroke(
                            corners.map { (x, y) ->
                                PlanPoint(x, y)
                            },
                        ),
                    ),
                    frontMarker = PlanPoint(200.0, 540.0),
                )
            saveBeforeLaunch(
                crackedWallHouse("drawn-plan", "Drawn plan", EvidenceQuality.SUFFICIENT).copy(planDrawing = drawing),
            )
            launchApp(agent = ScriptedVisionAgent.proposingPlan(PlanFixtures.proposal))
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Drawn plan")
            click("Your drawing")
            awaitText("Saved as you draw.")
            assertEquals(0, count(hasText("Tidy my drawing")), "Only the AI reads a drawing")

            click("Interpret my drawing")
            awaitTheProposal()
            assertEquals(null, runSavedAssessments().single().confirmedPlan, "Looking at a proposal stores nothing")

            click("This is my plan")
            awaitText("Your home now has the shape you drew")
            val stored = runSavedAssessments().single()
            assertEquals(PlanProposer.AI_INFERENCE, stored.confirmedPlan?.proposedBy)
            assertEquals(
                6,
                stored.confirmedPlan
                    ?.proposal
                    ?.outline
                    ?.size,
            )
            assertEquals(drawing, stored.planDrawing, "The drawing is kept beside the plan")

            // From the confirmed plan straight on to the model; the board then says the plan is confirmed.
            click("Continue")
            awaitText("Your home, as far as it is known")
            click("Your drawing")
            awaitText("Plan confirmed. The findings use it now.")
        }

    @Test
    fun theAiAsksAboutTheDrawingTheOwnerAnswersAndThePlanKeepsWhatWasDeclared() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val leftSide = PlanSegment(PlanPoint(0.0, 0.0), PlanPoint(0.0, 1.0))
            val agent =
                ScriptedVisionAgent.interviewingAboutPlan(
                    rounds =
                        listOf(
                            listOf(
                                ScriptedVisionAgent.planQuestion("How many columns are there?", PlanQuestionKind.COUNT),
                                ScriptedVisionAgent.planQuestion(
                                    "How long is this wall?",
                                    PlanQuestionKind.LENGTH_METRES,
                                    wall = leftSide,
                                ),
                            ),
                        ),
                    proposal = PlanFixtures.proposal,
                )
            saveBeforeLaunch(BuildingAssessment(id = "asked", title = "Asked", planDrawing = PlanFixtures.drawing))
            launchApp(agent = agent)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Asked")
            click("Your drawing")

            click("Interpret my drawing")
            awaitText("Question 1 of 2")
            awaitText("How many columns are there?")
            // The questions are stored: leaving the screen would not lose them.
            waitUntil("the questions to be saved", TIMEOUT_MILLIS) {
                runSavedAssessments()
                    .single()
                    .planInterview
                    ?.pending
                    ?.size == 2
            }
            click("I don't know")
            awaitText("Question 2 of 2")
            onNode(hasSetTextAction()).performTextInput("7.5")
            click("Confirm")

            // The AI's questions are over. The app asks its own, in its own name: a typical size for
            // each kind of member the plan shows, which here are a column and walls.
            awaitText("Size 1 of 2")
            awaitText("The app asks, to draw your home closer to the real one:")
            awaitText("About how big are the columns? Give the two sides of a typical one.")
            assertEquals(0, count(hasText("The AI asks", substring = true)))
            onAllNodes(hasSetTextAction())[0].performTextInput("25")
            onAllNodes(hasSetTextAction())[1].performTextInput("30")
            click("Confirm")
            awaitText("Size 2 of 2")
            awaitText("About how thick are the walls? Give a typical one.")
            // Metres typed for centimetres: said, and nothing is kept until it is a size.
            onNode(hasSetTextAction()).performTextInput("2")
            awaitText("That is not a size the app can keep. Type whole centimetres from 5 to 150")
            onNode(hasText("Confirm") and hasClickAction()).assertIsNotEnabled()
            onNode(hasSetTextAction()).performTextInput("0")
            click("Confirm")

            awaitTheProposal()
            click("This is my plan")
            awaitText("Your home now has the shape you drew")

            val stored = runSavedAssessments().single()
            val plan = assertNotNull(stored.confirmedPlan)
            assertEquals(null, stored.planInterview, "The interview is over")
            assertEquals(listOf(null, "7.5"), plan.interview?.exchanges?.map { it.answer?.value })
            assertEquals(7.5, plan.declaredLengths.single().metres)
            // The sizes are the owner's declarations: kept with the plan and written to the details.
            assertEquals(listOf("25x30", "20"), plan.interview?.sizes?.map { it.value })
            assertEquals(SectionCm(25, 30), stored.profile.memberSizes.column)
            assertEquals(20, stored.profile.memberSizes.wallThicknessCm)
            assertEquals(null, stored.profile.memberSizes.beam, "No beam in the plan, so no beam was asked about")
            assertEquals(
                setOf(leftSide.a, leftSide.b),
                setOf(plan.declaredLengths.single().a, plan.declaredLengths.single().b),
            )
        }

    @Test
    fun anExampleReplaysTheQuestionsBehindItsPlanStepByStepLabelledAsSynthetic() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // No key and no agent: this is what someone who only opens the app can walk through.
            launchApp()
            awaitText(WELCOME_TITLE)
            click("See examples")
            scrollToText("Two-storey home over a shop (synthetic demo)")
            click("Two-storey home over a shop (synthetic demo)")
            click("Your drawing")
            awaitText("This example is read-only: its photos and answers are synthetic.")

            click("See how this plan was read")

            awaitText("EXAMPLE · synthetic questions and answers, not a live AI analysis")
            awaitText("In this example the AI asked:")
            awaitText("Question 1 of 4")
            awaitText("Is the front of the shop open from side to side, with no wall?")
            awaitText("The answer given: Yes")
            assertEquals(0, count(hasText("I don't know")), "An example is only looked at")
            click("Next")
            awaitText("How many columns stand along that open front?")
            awaitText("The answer given: 4")
            click("Next")
            awaitText("Question 3 of 4")
            click("Next")
            // What holds the house up is asked in plain words, and the stored choice is shown as words.
            awaitText("What holds the house up: columns and beams, or the walls themselves?")
            awaitText("The answer given: Both")
            click("Next")

            // After the AI's questions come the sizes the app asked, in its own name, still marked as
            // an example and still only looked at.
            awaitText("Size 1 of")
            awaitText("The app asks, to draw your home closer to the real one:")
            awaitText("EXAMPLE · synthetic questions and answers, not a live AI analysis")
            awaitText("The answer given:")
            assertEquals(0, count(hasSetTextAction()), "Nothing can be typed into a replay")
            assertEquals(0, count(hasText("The AI asks", substring = true)))
            var size = 1
            while (count(hasText("Size $size of", substring = true)) > 0) {
                click("Next")
                size++
                waitUntil("the next size or the drawing", TIMEOUT_MILLIS) {
                    count(hasText("Size $size of", substring = true)) > 0 ||
                        count(hasText("See how this plan was read")) > 0
                }
            }

            // Back on the drawing, with the plan those answers led to.
            awaitText("See how this plan was read")
            assertEquals(0, count(hasText("Interpret my drawing")))
        }

    @Test
    fun withoutAKeyTheBoardKeepsTheDrawingAndPointsToSettings() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val drawing = PlanFixtures.drawing
            saveBeforeLaunch(BuildingAssessment(id = "no-key", title = "No key", planDrawing = drawing))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("No key")
            click("Your drawing")

            awaitText("Reading your drawing needs the AI, which is not set up. Your drawing is kept.")
            assertEquals(0, count(hasText("Tidy my drawing")))
            assertEquals(0, count(hasText("Interpret my drawing")))
            click("Open Settings")
            awaitText("Advanced: use your own AI key")
            assertEquals(drawing, runSavedAssessments().single().planDrawing)
        }

    @Test
    fun theFloorPlanIsDrawnFreelyOnAScreenOfItsOwnAndSavedAtOnce() {
        for (width in listOf(NARROW_WIDTH, WIDE_WIDTH)) {
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                saveBeforeLaunch(crackedWallHouse("plan-house", "Plan house", EvidenceQuality.SUFFICIENT))
                launchApp(width)
                awaitText(WELCOME_TITLE)
                click("My assessments")
                click("Plan house")
                awaitText("No floor plan sketch yet")
                click("Your drawing")

                assertEquals(null, runSavedAssessments().single().planDrawing)

                onNodeWithTag("plan-whiteboard").performTouchInput {
                    down(center)
                    moveBy(Offset(120f, 0f))
                    moveBy(Offset(0f, 90f))
                    up()
                }
                waitUntil("the drawing to be saved", TIMEOUT_MILLIS) {
                    runSavedAssessments().single().planDrawing !=
                        null
                }
                // Only the drawing was written: the grid plan the rules read is untouched.
                assertEquals(null, runSavedAssessments().single().planSketch)
                assertEquals(1, runSavedAssessments().single().observations.size)

                // The way to the summary: a button on a wide window, the bar's arrow on a narrow one.
                if (width == WIDE_WIDTH) {
                    click("Summary")
                } else {
                    onNode(hasContentDescription("Back to the summary")).performClick()
                }
                awaitText("Drawing started · not interpreted yet")
            }
        }
    }

    @Test
    fun anExampleOffersToSeeItsFloorPlanAndNotToChangeIt() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()
            click("Your drawing")

            assertEquals(0, count(hasText("Adjust on a grid")))
            awaitText("This example is read-only: its photos and answers are synthetic.")
        }

    @Test
    fun aPlanFromTheOldGridIsShownAsItIsWithTheWayToDrawItAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val grid = PlanSketch(cells = setOf(PlanCell(0, 0), PlanCell(1, 0), PlanCell(0, 1)))
            saveBeforeLaunch(BuildingAssessment(id = "grid-house", title = "Grid house", planSketch = grid))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Grid house")
            click("Your drawing")

            awaitText("This plan was drawn on the old grid of squares.")
            assertEquals(0, count(hasText("Tidy my drawing")))

            click("Draw it again by hand")
            awaitText("Draw the outline of your home, then its walls.")
            // Nothing was thrown away: the old plan is still stored, and still read until a new one is confirmed.
            assertEquals(grid, runSavedAssessments().single().planSketch)
        }

    @Test
    fun theFloorPlanIsNamedInSpanishToo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "casa", title = "Casa"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("ES")
            click("Mis evaluaciones")
            click("Casa")
            click("Tu dibujo")
            awaitText(
                "Dibuja el contorno de tu casa y luego sus muros. Con − y + acercas o alejas la hoja.",
            )
            awaitText("¿Tienes los planos del edificio en papel?")
        }

    @Test
    fun theDrawingsOfTheBuildingHaveTheirOwnScreenAndAreListedInTheReport() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val sheet = DrawingSheet(id = "sheet-1", uri = "drawn-house/sheet-1.jpg", kind = DrawingKind.STRUCTURAL)
            saveBeforeLaunch(BuildingAssessment(id = "drawn-house", title = "Drawn house", drawings = listOf(sheet)))
            saveBeforeLaunch(BuildingAssessment(id = "bare-house", title = "Bare house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            // A house without drawings: the profile offers to add them, and the screen says how.
            click("Bare house")
            click("Your drawing")
            awaitText("Do you have the building's drawings on paper?")
            click("Add drawings")
            awaitText("DRAWINGS")
            awaitText("No sheets yet.")
            awaitText("PDF files cannot be added yet.")

            // A house with one sheet: it is counted on the profile, shown on its screen and listed in the report.
            backToTheList()
            click("Drawn house")
            // The summary already says so on the optional third step.
            awaitText("No floor plan sketch yet · 1 sheet of drawings")
            click("Your drawing")
            awaitText("1 sheet is attached.")
            click("See the drawings")
            awaitText("Sheet 1")
            awaitText("What kind of sheet is it?")
            click("Report")
            scrollToText("Structural (Declared by the owner)")
            scrollToText("does not compare the building with them")
        }

    @Test
    fun aMarkOnAPhotoOpensItsFinding() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()
            click("Photos")
            awaitText("STILL NEEDED")
            // The demo's marked illustration stands beside the house, labelled as a drawing.
            awaitText(MARKS_CAPTION)
            awaitText("ILLUSTRATION OF THE SYNTHETIC DEMO · NOT A PHOTO")

            onAllNodes(hasContentDescription("Mark 2", substring = true)).onFirst().performScrollTo().performClick()

            awaitText("OVERALL REVIEW PRIORITY")
            waitUntil("the second finding to be open", TIMEOUT_MILLIS) { count(hasText("F-02")) == 3 }
        }

    @Test
    fun thePhotoViewerShowsWhereTheObservationPoints() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()
            click("Photos")
            awaitText("STILL NEEDED")
            click("Wall")

            awaitText("WHAT WAS OBSERVED · NOT A DIAGNOSIS")
            awaitText(MARKS_CAPTION)
            assertTrue(count(hasContentDescription("Mark 3", substring = true)) > 0)
        }

    @Test
    fun aNewAssessmentKeepsThePhotoRequestOnTopWithoutAnEmptyHouse() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("New assessment")
            awaitText("Tell us about the building")
            click("Continue to photos")
            awaitText("NEXT PHOTO · FACADE")

            assertEquals(0, count(hasText(SKETCH_CAPTION)))
        }

    @Test
    fun reportOfTheDemoCaseOpensAndIsLabelledAsDemoData() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()

            click("Report")

            awaitText("What to verify with a professional")
            awaitText("PRELIMINARY SCREENING REPORT")
            awaitText("DEMO DATA")
            awaitText("Limits of this report")
        }

    private fun ComposeUiTest.fillProfileWithUnassessedExpansion() {
        launchApp()
        awaitText(WELCOME_TITLE)
        click("My assessments")
        click("New assessment")
        awaitText("Tell us about the building")

        onAllNodes(hasSetTextAction()).onFirst().performTextInput("UI test house")
        // "Yes" and "No" repeat per question: the question about water, asked of every building,
        // comes first and the expansion question second; answering that with "Yes" reveals the
        // engineer question right below it.
        click("Yes", index = 1)
        awaitText("Did an engineer check the original structure before adding them?")
        click("No", index = 2)
        click("Continue to photos")
    }

    @Test
    fun profileLeadsToTheInspectionWithTheFirstPhotoToTake() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            fillProfileWithUnassessedExpansion()

            awaitPhotosStep()
            // Before the first photo the step is one thing: the photo to take, and what comes after it.
            awaitText("Take the first photo")
            awaitText("NEXT PHOTO · FACADE")
            awaitText("After it you will see what the photo shows")
            assertEquals(1, count(hasText("Choose a photo") and hasClickAction()))
            for (later in listOf(
                "STILL NEEDED",
                "Tell us two things to complete this",
                "Floor plan sketch (optional)",
                "INTERVIEW",
                "Ask me the next question",
                "No AI provider key is saved",
                "Open settings",
            )) {
                assertEquals(0, count(hasText(later, substring = true)), later)
            }
            awaitNoText("Demo data. This case is synthetic")
        }

    @Test
    fun profileWithAnUnassessedExpansionReachesFindingsWithTheHighPriorityFinding() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            fillProfileWithUnassessedExpansion()
            awaitPhotosStep()

            click("Findings")

            awaitText("OVERALL REVIEW PRIORITY")
            awaitText("Added storeys: no engineering assessment, as declared")
            awaitText("High inspection priority")
            awaitNoText("Demo data. This case is synthetic")

            val saved = runSavedAssessments().single()
            assertEquals("UI test house", saved.title)
            assertEquals(Answer.YES, saved.profile.hasVerticalExpansion)
            assertEquals(Answer.NO, saved.profile.expansionAssessedByEngineer)
        }

    @Test
    fun onAPhoneTheAppStartsOnABoardAndTheFirstStrokeCreatesTheAssessment() = drawFirst(NARROW_WIDTH)

    @Test
    fun onATabletTheAppStartsOnABoardAndTheFirstStrokeCreatesTheAssessment() = drawFirst(WIDE_WIDTH)

    private fun drawFirst(width: Dp) =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(width)
            awaitText(WELCOME_TITLE)
            awaitText("Draw the outline of your house here, then its walls.")
            // Nothing exists and nothing leads on until something is drawn.
            assertEquals(0, runSavedAssessments().size)
            assertEquals(0, count(hasText("Have the AI read my drawing")))
            awaitText("Preliminary screening and guidance. Not a safety certificate.")

            onNodeWithTag("plan-whiteboard").performTouchInput {
                down(center)
                moveBy(Offset(120f, 0f))
                moveBy(Offset(0f, 90f))
                up()
            }
            waitUntil("the first stroke to create the assessment", TIMEOUT_MILLIS) {
                runSavedAssessments().singleOrNull()?.planDrawing != null
            }
            // A second stroke lands on the same assessment.
            onNodeWithTag("plan-whiteboard").performTouchInput {
                down(center + Offset(-80f, 40f))
                moveBy(Offset(80f, 0f))
                moveBy(Offset(80f, 10f))
                up()
            }
            waitUntil("the second stroke to be stored on it", TIMEOUT_MILLIS) {
                runSavedAssessments()
                    .singleOrNull()
                    ?.planDrawing
                    ?.strokes
                    ?.size == 2
            }

            // Reading the drawing is the main action; the model is still one quiet tap away.
            assertEquals(1, count(hasText("Have the AI read my drawing") and hasClickAction()))
            click("Your model")
            awaitText("Your home, as far as it is known")
            click("Next: Photos")
            awaitText("NEXT PHOTO · FACADE")
            if (width == WIDE_WIDTH) {
                click("Summary")
            } else {
                onNode(hasContentDescription("Back to the summary")).performClick()
            }
            awaitText("Drawing started · not interpreted yet")
            awaitText("Continue: Photos")
        }

    @Test
    fun fromTheStartTheAiReadsTheDrawingAsksAndThePlanTheOwnerConfirmsLeadsToTheModel() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val agent =
                ScriptedVisionAgent.interviewingAboutPlan(
                    rounds =
                        listOf(
                            listOf(
                                ScriptedVisionAgent.planQuestion("How many columns are there?", PlanQuestionKind.COUNT),
                            ),
                        ),
                    proposal = PlanFixtures.proposal,
                )
            launchApp(agent = agent)
            awaitText(WELCOME_TITLE)
            drawAHouseOnTheBoard()
            waitUntil("the drawing to create the assessment", TIMEOUT_MILLIS) {
                runSavedAssessments().singleOrNull()?.planDrawing != null
            }
            // With an AI set up there is no need for the example.
            assertEquals(0, count(hasText("See an example being read")))

            // One press: the board of the assessment opens and the reading starts by itself.
            click("Have the AI read my drawing")
            awaitText("Question 1 of 1")
            awaitText("How many columns are there?")
            click("I don't know")
            awaitTheProposal()
            assertEquals(null, runSavedAssessments().single().confirmedPlan, "Looking at a proposal stores nothing")
            click("This is my plan")
            awaitText("Your home now has the shape you drew")
            assertNotNull(runSavedAssessments().single().confirmedPlan)

            // From the confirmed plan straight on to the model.
            click("Continue")
            awaitText("Your home, as far as it is known")
        }

    @Test
    fun comingBackToTheBoardDoesNotSendTheDrawingToBeReadAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val agent = ScriptedVisionAgent.proposingPlan(PlanFixtures.proposal)
            launchApp(agent = agent)
            awaitText(WELCOME_TITLE)
            drawAHouseOnTheBoard()
            waitUntil("the drawing to create the assessment", TIMEOUT_MILLIS) {
                runSavedAssessments().singleOrNull()?.planDrawing != null
            }
            click("Have the AI read my drawing")
            awaitTheProposal()

            // The owner leaves without confirming, and comes back to the board.
            click("Summary")
            awaitText("Continue: Photos")
            click("Your drawing")

            // Nothing was read a second time: the board waits to be asked.
            awaitText("Interpret my drawing")
            assertEquals(0, count(hasText("Proposed by the AI from your drawing. Check it before it counts.")))
        }

    @Test
    fun withoutAnAiTheStartOffersAnExampleBeingReadAndTheBoardPointsToSettings() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            drawAHouseOnTheBoard()
            waitUntil("the drawing to create the assessment", TIMEOUT_MILLIS) {
                runSavedAssessments().singleOrNull()?.planDrawing != null
            }

            click("Have the AI read my drawing")
            awaitText("Reading your drawing needs the AI, which is not set up. Your drawing is kept.")
            assertTrue(count(hasText("Open Settings") and hasClickAction()) > 0)
            assertNotNull(runSavedAssessments().single().planDrawing)

            // The board itself offers the example, beside the way to the settings.
            click("See an example being read")
            awaitText("This example is read-only: its photos and answers are synthetic.")
            assertNotNull(runSavedAssessments().single().planDrawing)
        }

    @Test
    fun withoutAnAiTheExampleOnTheStartIsTheShopWhoseDrawingWasRead() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            drawAHouseOnTheBoard()
            awaitText("Have the AI read my drawing")

            click("See an example being read")
            awaitText("This example is read-only: its photos and answers are synthetic.")
            click("See how this plan was read")
            awaitText("EXAMPLE · synthetic questions and answers, not a live AI analysis")
            awaitText("Is the front of the shop open from side to side, with no wall?")
        }

    @Test
    fun theListOfAssessmentsInvitesToDrawAsTheStartDoes() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            awaitText("Draw your house and get a list of what a professional should check")
            assertEquals(0, count(hasText("Take a photo and get a list", substring = true)))
            assertTrue(count(hasText("Draw a new house") and hasClickAction()) > 0)
        }

    @Test
    fun theFirstVisitToProfessionalModeOpensOnTheSeniorsGuideWhichCanBeSeenAgain() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // On a phone, where the settings have their own way back to the board.
            passed(0)
            launchApp(width = NARROW_WIDTH, intoTheScreening = false)
            playIntoTheTown()
            enterTheRealHome()

            // The guide is told by the firm's senior, a card at a time, and says first what this mode is.
            awaitText("This is professional mode")
            awaitText("Step 1 of 6")
            awaitText("The firm's senior")
            awaitText("It never certifies that a home is safe.")
            // The line that says what StructLens is not stays in sight under it.
            awaitText("Preliminary screening and guidance. Not a safety certificate.")
            onNodeWithTag("pro-guide-skip").assertExists()
            onNodeWithTag("pro-guide-ring").assertDoesNotExist()

            // Each step after it points at the real control it is about, and Skip is always there.
            val titles =
                listOf(
                    "Draw the outline and the walls",
                    "The AI reads your drawing",
                    "Photos and details",
                    "Findings",
                    "The report",
                )
            for ((i, title) in titles.withIndex()) {
                onNodeWithTag("pro-guide-next").performClick()
                awaitText("Step ${i + 2} of 6")
                awaitText(title)
                onNodeWithTag("pro-guide-ring").assertExists()
                // Reading a drawing needs the owner's own key or the demo access; without either, the examples show it.
                if (i == 1) awaitText("It needs your own provider key or the contest demo access, both in Settings.")
                onNodeWithTag("pro-guide-skip").assertExists()
            }
            awaitText("never a certificate of safety")
            click("Got it")
            awaitNoText("Step 6 of 6")

            // Seen once, it does not open by itself again.
            onNode(hasContentDescription("Settings")).performClick()
            waitUntil("the settings", TIMEOUT_MILLIS) { count(hasContentDescription("Back")) > 0 }
            assertEquals(0, count(hasText(WELCOME_TITLE)))
            onNode(hasContentDescription("Back")).performClick()
            awaitText(WELCOME_TITLE)
            assertEquals(0, count(hasTestTag("pro-guide")))

            // It is there to see again from the board, and Skip closes it.
            onNodeWithTag("pro-guide-open").performClick()
            awaitText("Step 1 of 6")
            onNodeWithTag("pro-guide-skip").performClick()
            awaitNoText("Step 1 of 6")
        }

    @Test
    fun goToInTheTownTakesTheEngineerToTheRealHomeAndOnlyEnterGoesIn() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            passed(0)
            launchApp(width = NARROW_WIDTH, intoTheScreening = false)
            playIntoTheTown()
            onNodeWithTag("game-map-go-to").performClick()
            awaitText("Where to?")
            click("Your real home · AI Vision")
            // The engineer is there, and the way in waits to be pressed.
            awaitText("Enter: Your real home")
            assertEquals(0, count(hasText(WELCOME_TITLE)))
            click("Enter: Your real home")
            awaitText("This is professional mode")
        }

    @Test
    fun aNewPlayerMeetsTheOpeningStoryWhichGoesOnToTheirFirstDayAndIsNotShownAgainUnasked() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(width = NARROW_WIDTH, intoTheScreening = false, skipTheStory = false)

            // The first launch opens on the story: a picture and a line at a time, a tap anywhere goes on.
            waitUntil("the story", TIMEOUT_MILLIS) { count(hasTestTag("game-story")) > 0 }
            awaitText("In a town on the hills, families build their homes one storey at a time.")
            onNodeWithTag("game-story-skip").assertExists()
            awaitText("A game with simplified physics. It says nothing about a real building.")
            val lines =
                listOf(
                    "Sometimes the ground shakes, and some houses crack.",
                    "You join Beam & Sway. The firm's senior hands you a hard hat.",
                    "Mrs. Petronila waits with her books. Every building is a promise to someone.",
                    "Let's build!",
                )
            for (line in lines) {
                onNodeWithTag("game-story-tap").performClick()
                awaitText(line)
            }
            // Its end is the first day: the name, then the town, where the senior offers the tutorial.
            onNodeWithTag("game-story-begin").performClick()
            awaitText("What's your name?")
            assertEquals(0, count(hasTestTag("game-story")))
            click("Skip")
            waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
            awaitText(TRAINING_QUESTION)
            sayYesToTheTrainingSite()
            onNode(hasContentDescription("Back")).performClick()
            awaitText("The town")
            onNode(hasContentDescription("Back")).performClick()

            // Seen once, it is not shown again by itself; the title offers it, and Skip leaves it there.
            awaitText("Next: level 1")
            assertEquals(0, count(hasTestTag("game-story")))
            onNodeWithTag("game-title-story").performScrollTo().performClick()
            awaitText("In a town on the hills, families build their homes one storey at a time.")
            onNodeWithTag("game-story-skip").performClick()
            waitUntil("the story to close", TIMEOUT_MILLIS) { count(hasTestTag("game-story")) == 0 }
            awaitText("Next: level 1")
        }

    @Test
    fun skippingTheOpeningStoryLeavesANewPlayerOnTheTitleAndItStaysSkipped() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(intoTheScreening = false, skipTheStory = false)
            waitUntil("the story", TIMEOUT_MILLIS) { count(hasTestTag("game-story")) > 0 }
            onNodeWithTag("game-story-tap").performClick()
            awaitText("Sometimes the ground shakes, and some houses crack.")
            onNodeWithTag("game-story-skip").performClick()
            waitUntil("the story to close", TIMEOUT_MILLIS) { count(hasTestTag("game-story")) == 0 }
            awaitText("First: your first day")
            val store = GameProgressStore(Path(dataDirectory.parent ?: dataDirectory, GameProgressStore.FILE_NAME))
            waitUntil("the story to be kept as seen", TIMEOUT_MILLIS) {
                runTest { store.load() }
                store.progress.value.storySeen
            }
        }

    /** Hears the cues the app asks for, instead of playing them. */
    private class HeardSounds : SoundPlayer {
        val cues = mutableListOf<SoundCue>()

        override fun play(cue: SoundCue) {
            cues += cue
        }

        override fun release() = Unit
    }

    @Test
    fun theGameIsHeardProfessionalModeIsSilentAndTheSoundsCanBeTurnedOff() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val heard = HeardSounds()
            val settings = AppSettings(AppLanguage.ENGLISH)
            launchApp(
                width = NARROW_WIDTH,
                intoTheScreening = false,
                skipTheStory = false,
                sounds = heard,
                settings = settings,
            )

            // The game is heard: skipping its story is a tap like any button of the game.
            waitUntil("the story", TIMEOUT_MILLIS) { count(hasTestTag("game-story")) > 0 }
            onNodeWithTag("game-story-skip").performClick()
            waitForIdle()
            assertEquals(listOf(SoundCue.TAP), heard.cues)

            // The settings turn the game's sounds off, and the game is then silent.
            heard.cues.clear()
            onNode(hasContentDescription("Settings")).performClick()
            waitUntil("the settings", TIMEOUT_MILLIS) { count(hasContentDescription("Back")) > 0 }
            onNodeWithTag("settings-sounds").performScrollTo().performClick()
            waitForIdle()
            assertEquals(false, settings.sounds.value)
            assertEquals(emptyList(), heard.cues, "the settings make no sound")
            onNode(hasContentDescription("Back")).performClick()
            awaitText(GAME_TITLE)
            onNodeWithTag("game-title-story").performScrollTo().performClick()
            awaitText("In a town on the hills, families build their homes one storey at a time.")
            onNodeWithTag("game-story-skip").performClick()
            waitForIdle()
            assertEquals(emptyList(), heard.cues, "with the sounds off, the game is silent")

            // Back on, professional mode is still silent: its guide's buttons are the game's own, and make no sound there.
            onNode(hasContentDescription("Settings")).performClick()
            waitUntil("the settings", TIMEOUT_MILLIS) { count(hasContentDescription("Back")) > 0 }
            onNodeWithTag("settings-sounds").performScrollTo().performClick()
            waitForIdle()
            assertEquals(true, settings.sounds.value)
            onNode(hasContentDescription("Back")).performClick()
            awaitText(GAME_TITLE)
            // Into the town, heard as the game is, and in at the real home: from there on, nothing is heard.
            skipTheFirstDayIntoTheTown()
            enterTheRealHome()
            heard.cues.clear()
            waitUntil("the guide", TIMEOUT_MILLIS) { count(hasTestTag("pro-guide-next")) > 0 }
            onNodeWithTag("pro-guide-next").performClick()
            onNodeWithTag("pro-guide-next").performClick()
            onNodeWithTag("pro-guide-skip").performClick()
            waitForIdle()
            assertEquals(emptyList(), heard.cues, "professional mode makes no sound")
        }

    @Test
    fun aNewPlayerSaysYesInTheTownPlaysTheTutorialToItsEndAndWalksFromTheTrainingSiteToLevelOne() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(intoTheScreening = false)
            awaitText("First: your first day")
            firstPlayIntoTheTown()
            onNodeWithTag("game-map-place-training-site").assertExists()
            sayYesToTheTrainingSite()
            click("Start")
            waitForIdle()
            val first = BuildingLevels.all.first()
            playTheTutorial(BuildingGuide.fromCore(Language.ENGLISH, "")) {
                // Its last Next level leads to the town, where the engineer sets off from the training site.
                onNode(hasText("Next level") and hasClickAction()).performScrollTo()
                mainClock.autoAdvance = false
                onNode(hasText("Next level") and hasClickAction()).performClick()
                var frames = 0
                while (count(hasTestTag("game-map")) == 0 && frames++ < TOWN_FRAMES) mainClock.advanceTimeByFrame()
                assertEquals(0, count(hasTestTag("building-plan")))
                val site = inTheMap("game-map-place-training-site")
                val engineer = inTheMap("game-map-engineer")
                val plot = inTheMap("game-level-${first.id}")
                assertTrue(
                    (engineer.center - site.center).getDistance() < (engineer.center - plot.center).getDistance(),
                    "the engineer starts by the training site: $engineer, site $site, level 1 $plot",
                )
                // The training site stands down the side street, below the main road of the levels: the
                // engineer goes up it to the crossroads, then along the main road.
                val corner = inTheMap("game-map-crossroads")
                assertTrue(corner.bottom < site.top && plot.bottom < site.top, "$corner $site $plot")
                // The senior asks no more: the tutorial is done.
                assertEquals(0, count(hasText(TRAINING_QUESTION)))
                mainClock.autoAdvance = true
            }
            // At the end of the walk level 1 opens by itself.
            waitUntil("level 1 to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
            awaitText(buildingLevelText(first, Language.ENGLISH).title)
            // Back from it is the town.
            onNode(hasContentDescription("Back")).performClick()
            awaitText("The town")
        }

    @Test
    fun aReplayOfTheTutorialEndsBackInTheTownWithoutSendingThePlayerToLevelOne() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // A player who has had the tutorial.
            passed(0)
            launchApp(intoTheScreening = false)
            awaitText(GAME_TITLE)
            onNode(hasText("Replay the tutorial") and hasClickAction()).performClick()
            waitUntil("the tutorial to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
            click("Start")
            waitForIdle()
            playTheTutorial(BuildingGuide.fromCore(Language.ENGLISH, "")) {
                // A replay promises no next level: its way out says it leads back to the town.
                assertEquals(0, count(hasText("Next level") and hasClickAction()))
                onNode(hasText("Back to the town") and hasClickAction()).performScrollTo().performClick()
            }
            waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
            // Long after any walk would have ended, the player is still in the town: level 1 did not open.
            mainClock.advanceTimeBy(REPLAY_WALK_MILLIS)
            waitForIdle()
            assertEquals(0, count(hasTestTag("building-plan")))
            awaitText("The town")
            // The training site in the town plays it again too, and back from it is the town.
            assertEquals(0, count(hasText(TRAINING_QUESTION)), "the senior asks only a new player")
            onNodeWithTag("game-map-place-training-site").performScrollTo().performClick()
            waitUntil("the tutorial to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
            onNode(hasContentDescription("Back")).performClick()
            waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
        }

    @Test
    fun theAppOpensOnTheTitleOfTheGameWithNoModesAndPlayLeadsIntoTheTownWhereEverythingIs() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(intoTheScreening = false)

            // The app starts as a game starts: its name, one big Play, and that it is a game.
            awaitText("Build it, test it")
            // A new player starts with the tutorial, on the training site.
            awaitText("First: your first day")
            assertEquals(0, count(hasText("Replay the tutorial")))
            awaitText("A game with simplified physics. It says nothing about a real building.")
            // No signs of modes: the levels, the free site and the real home are places in the town.
            assertEquals(0, count(hasTestTag("game-mode-levels")))
            assertEquals(0, count(hasTestTag("game-mode-free")))
            assertEquals(0, count(hasTestTag("game-mode-pro")))
            assertEquals(0, count(hasText("Professional mode")))
            // Nothing of the screening on the title, and no rail of it.
            assertEquals(0, count(hasText("Draw your house")))
            assertEquals(0, count(hasText("My assessments")))
            assertEquals(0, count(hasText("Assessments")))

            // Play asks a new player's name first, which can be skipped, and then goes into the town, where the
            // senior offers the tutorial. Put off, it is still to come: the title offers no replay yet.
            skipTheFirstDayIntoTheTown()
            awaitText("The town")
            assertEquals(0, count(hasText("Assessments")), "The town has no rail of the screening")
            onNode(hasContentDescription("Back")).performClick()
            awaitText("First: your first day")
            assertEquals(0, count(hasText("Replay the tutorial")))

            // After the tutorial Play leads into the town, where the player walks to where they want to go.
            playIntoTheTown()
            // The free site waits there for experience, and says how much.
            awaitText("Needs 30 XP · you have 0")

            // The real home is the professional mode: the screening as it was, with no test and no stars.
            awaitText("Draw it, an AI reads it, and you see what an engineer should check. No stars, no test.")
            enterTheRealHome()
            skipTheGuide()
            click("My assessments")
            awaitText("Draw a new house")
            // At any width the list has the way back to the town, where the player's real home stands.
            onNodeWithTag(BACK_TO_TOWN_TAG).performClick()
            waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
        }

    @Test
    fun theTitleSaysWhereThePlayerHasGotToOpensTheFreeSiteAndSpeaksTheLanguageOfTheApp() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // Three levels passed, one star or more each: the free site is open.
            passed(3, tutorialDone = false)
            launchApp(width = NARROW_WIDTH, intoTheScreening = false)

            awaitText("Level 4 · ")
            assertEquals(0, count(hasText("Needs 30 XP", substring = true)))
            // A player who already earned stars is not sent to the tutorial, and can replay it.
            assertEquals(0, count(hasText("First: your first day")))
            onNode(hasText("Replay the tutorial") and hasClickAction()).assertExists()
            playIntoTheTown()
            onNodeWithTag("game-map-place-free-site").performScrollTo().performClick()
            // The free site first asks what to build, then what the test brings, and then the whole building is
            // built on that site, with a way back to change either.
            waitUntil("the free site to open", TIMEOUT_MILLIS) { count(hasTestTag("free-setup")) > 0 }
            awaitText("What do you want to build?")
            onNodeWithTag("free-next").performClick()
            awaitText("What will the test bring?")
            awaitText("What this test asks of your building")
            onNodeWithTag("free-start").performClick()
            waitUntil("the free building", TIMEOUT_MILLIS) { count(hasTestTag("building-free")) > 0 }
            awaitText("Free site · no coins, no stars")
            onNodeWithTag("building-change-setup").performClick()
            awaitText("What do you want to build?")
            onNode(hasContentDescription("Back")).performClick()
            awaitText("The town")
            onNode(hasContentDescription("Back")).performClick()
            awaitText("Build it, test it")

            // The language is changed on the title itself; the settings open on their own, with a way back.
            click("ES")
            awaitText("Un juego con física simplificada. No dice nada sobre un edificio real.")
            onNode(hasContentDescription("Ajustes")).performClick()
            awaitText("La app y el asistente usan este idioma.")
            onNode(hasContentDescription("Atrás")).performClick()
            awaitText("Jugar")
            onNodeWithTag("game-title-play").performClick()
            awaitText("El pueblo")
        }

    @Test
    fun aNewPlayerGivesTheirNameWhichTheTitleShowsAndWhichIsKeptOnThisDeviceOnly() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(width = NARROW_WIDTH, intoTheScreening = false)
            awaitText("Colleague")
            awaitText("Junior engineer")

            onNodeWithTag("game-title-play").performClick()
            awaitText("Kept on this device only. It is never sent anywhere, not even to the AI coach.")
            onNodeWithTag("game-name-field").performTextInput("Ana")
            click("Start")
            // The town opens on the first day at the firm, and the name is kept for the story.
            waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
            awaitText(TRAINING_QUESTION)
            val store = GameProgressStore(Path(dataDirectory.parent ?: dataDirectory, GameProgressStore.FILE_NAME))
            waitUntil("the name to be kept", TIMEOUT_MILLIS) {
                runTest { store.load() }
                store.progress.value.playerName == "Ana"
            }

            // Back on the title the name is there, and it is changed from there.
            onNode(hasContentDescription("Back")).performClick()
            awaitText("Ana")
            onNodeWithTag("game-player").performClick()
            onNodeWithTag("game-name-field").performTextClearance()
            onNodeWithTag("game-name-field").performTextInput("Luz")
            click("Save")
            awaitText("Luz")
            assertEquals(0, count(hasText("What's your name?")))
        }

    /** Where the app keeps the game's progress: beside the assessments folder. */
    private fun progressFile() = Path(dataDirectory.parent ?: dataDirectory, GameProgressStore.FILE_NAME)

    /** Writes the game's progress before the app starts: the first [count] levels passed with two stars. */
    private fun passed(
        count: Int,
        tutorialDone: Boolean = true,
    ) {
        val progress =
            GameProgress(
                levels = BuildingLevels.all.take(count).associate { it.id to LevelRecord(stars = 2, bestCost = 100) },
                tutorialDone = tutorialDone,
            )
        SystemFileSystem.createDirectories(dataDirectory.parent ?: dataDirectory)
        SystemFileSystem
            .sink(progressFile())
            .buffered()
            .use { it.writeString(Json.encodeToString(GameProgress.serializer(), progress)) }
    }

    @Test
    fun theCampaignWaitsOnTheMapUnderItsChaptersAndHoldingItsTitleOpensItForTesting() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            passed(0)
            launchApp(intoTheScreening = false)
            playIntoTheTown()
            awaitText("The town")
            val second = BuildingLevels.all[1]
            val title = buildingLevelText(second, Language.ENGLISH).title

            // The first chapter's card, and the second level behind its fence.
            onNodeWithTag("game-chapter-1").performScrollTo()
            awaitText(GameStory.chapterCard(Chapter.FIRST_JOBS, Language.ENGLISH).title)
            onNodeWithTag("game-level-${second.id}").performScrollTo().performClick()
            assertEquals(0, count(hasTestTag("building-plan")))

            // Held, the map's title opens every level: for the owner's testing, and nothing says so.
            onNodeWithTag("game-map-title").performTouchInput { longClick() }
            onNodeWithTag("game-level-${second.id}").performScrollTo().performClick()
            awaitText(title)
            assertEquals(0, count(hasText("The town")))
            assertEquals(0, count(hasText("Assessments")), "No rail of the screening on it")
            onNode(hasContentDescription("Back")).performClick()
            awaitText("The town")
        }

    @Test
    fun playLeadsIntoTheTownAndThePlayerWalksToTheFirstLevelNotPassedYet() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            passed(4)
            launchApp(intoTheScreening = false)
            val next = BuildingLevels.all[4]
            awaitText("Level ${next.number} · ")
            playIntoTheTown()
            onNodeWithTag("game-level-${next.id}").performScrollTo().performClick()
            awaitText(buildingLevelText(next, Language.ENGLISH).title)
            // Back from it is the town, as from any level.
            onNode(hasContentDescription("Back")).performClick()
            awaitText("The town")
        }

    @Test
    fun theFirstWholeBuildingIsWonOnItsPlanItsStarsAreKeptAndTheNextOneOpens() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val store = GameProgressStore(Path(dataDirectory.parent ?: dataDirectory, GameProgressStore.FILE_NAME))
            val rooms = BuildingLevels.byId("two-rooms")!!
            passed(rooms.number - 1)
            launchApp(intoTheScreening = false)
            awaitText("Level ${rooms.number} · ")
            playIntoTheTown()
            onNodeWithTag("game-level-${rooms.id}").performScrollTo().performClick()
            awaitText(buildingLevelText(rooms, Language.ENGLISH).title)
            onNode(hasText("Take the job")).performClick()
            waitForIdle()

            // The frame its lesson teaches, built tap by tap on the plan: the line between the rooms heavy.
            val build = BuildingFixtures.twoRoomsThatStand(rooms)
            val grid = rooms.grid

            fun at(
                x: Float,
                y: Float,
            ) = onNodeWithTag("building-plan").fetchSemanticsNode().config[PlanViewKey].cell(x, y)

            fun node(node: PlanNode) = at(grid.xs[node.i].toFloat(), grid.ys[node.j].toFloat())

            fun tap(point: Offset) {
                onNodeWithTag("building-plan").performTouchInput { click(point) }
                waitForIdle()
            }

            fun pick(name: String) {
                onNode(hasContentDescription("Build with: $name", substring = true)).performClick()
                waitForIdle()
            }
            val names =
                mapOf(
                    PartType.LIGHT_COLUMN to "Light column",
                    PartType.HEAVY_COLUMN to "Heavy column",
                    PartType.LIGHT_BEAM to "Light beam",
                    PartType.HEAVY_BEAM to "Heavy beam",
                )
            for (part in build.parts.filterIsInstance<BuildingPart.Column>()) {
                pick(names.getValue(part.type))
                tap(node(part.at))
            }
            for (beam in build.parts.filterIsInstance<BuildingPart.Beam>()) {
                pick(names.getValue(beam.type))
                val k = beam.line.index
                val (from, to) =
                    if (beam.line.axis == Axis.X) {
                        PlanNode(beam.bay, k) to PlanNode(beam.bay + 1, k)
                    } else {
                        PlanNode(k, beam.bay) to PlanNode(k, beam.bay + 1)
                    }
                tap(node(from))
                tap(node(to))
            }
            pick("Thin slab")
            for (slab in build.parts.filterIsInstance<BuildingPart.Slab>()) {
                val bay = slab.bay
                tap(at((grid.xs[bay.i] + grid.xs[bay.i + 1]) / 2f, (grid.ys[bay.j] + grid.ys[bay.j + 1]) / 2f))
            }
            onNode(
                hasTestTag("building-plan") and hasContentDescription(", ${build.parts.size} parts", substring = true),
            ).assertExists()

            onNode(hasText("Test it") and hasClickAction()).performClick()
            waitUntil("the three stars to be kept", TIMEOUT_MILLIS) {
                runTest { store.load() }
                store.progress.value.starsOf(rooms.id) == 3
            }
            // What the level taught comes first, in large words; Got it leads on to the stars and Next level.
            awaitText("What you learned")
            onNode(hasText(buildingLevelText(rooms, Language.ENGLISH).lesson)).assertExists()
            assertEquals(0, count(hasText("Next level")))
            // Hide folds the lesson into a small pill so the building shows; a tap on it brings the lesson back.
            onNode(hasText("Hide") and hasClickAction()).performClick()
            waitForIdle()
            assertEquals(0, count(hasText(buildingLevelText(rooms, Language.ENGLISH).lesson)))
            onNode(hasText("What you learned") and hasClickAction()).performClick()
            awaitText(buildingLevelText(rooms, Language.ENGLISH).lesson)
            onNode(hasText("Got it") and hasClickAction()).performClick()
            awaitText("Next level")
            // A pass may be compared with a 3-star solution from the studio.
            onNode(hasText("See the studio's solution") and hasClickAction()).assertExists()
            // The building in 3D takes the frame's place: it passed, so it stands finished, the clients in their
            // rooms, and says it is only for show; its test's exaggerated shape is no longer drawn.
            onNodeWithTag("building-tab-3d").performClick()
            onNodeWithTag("game-view-3d").assertExists()
            onNode(hasContentDescription("The building in three dimensions", substring = true)).assertExists()
            waitUntil("the finished building", TIMEOUT_MILLIS) {
                onAllNodesWithTag("game-3d-finished-note").fetchSemanticsNodes().isNotEmpty()
            }
            onNode(hasText("How the finished space could look", substring = true)).assertExists()
            onNodeWithTag("game-3d-exaggerated").assertDoesNotExist()
            // The next level is open now, and Next level leads into it through the town: the engineer walks
            // there from this plot, which stands finished now, and the level opens when they arrive.
            val next = BuildingLevels.all.single { it.number == rooms.number + 1 }
            onNode(hasText("Next level") and hasClickAction()).performScrollTo()
            mainClock.autoAdvance = false
            onNode(hasText("Next level") and hasClickAction()).performClick()
            // A frame at a time until the town is shown: well before the walk to the next plot is over.
            var frames = 0
            while (count(hasTestTag("game-map")) == 0 && frames++ < TOWN_FRAMES) mainClock.advanceTimeByFrame()
            onNodeWithTag("game-map-engineer").assertExists()
            onNodeWithTag("game-level-${next.id}").assertExists()
            assertEquals(0, count(hasTestTag("building-plan")))
            mainClock.autoAdvance = true
            awaitText(buildingLevelText(next, Language.ENGLISH).title)
            waitUntil("the next level to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
        }

    @Test
    fun theStartLeadsIntoTheGameWhichSaysItIsAGameAndOpensItsLevelsInOrder() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            // The board keeps its title; the game is one button under it.
            onNodeWithTag("start-play").assertIsDisplayed().performClick()

            awaitText("The town")
            awaitText("A game with simplified physics. It says nothing about a real building.")
            // The first level is open and the second waits for the experience a star earns.
            val (first, second) = BuildingLevels.all
            awaitText("XP 0")
            awaitText("Needs 10 XP · you have 0")
            // A tap on it walks the engineer there, opens nothing, and a sign says more experience is needed.
            onNodeWithTag("game-level-${second.id}").performClick()
            waitUntil("the sign of a locked project", TIMEOUT_MILLIS) { count(hasTestTag("game-map-locked")) > 0 }
            assertEquals(0, count(hasTestTag("building-plan")))

            onNodeWithTag("game-level-${first.id}").performClick()
            waitUntil("the level to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
            awaitText(buildingLevelText(first, Language.ENGLISH).title)
            awaitText("A game with simplified physics. It says nothing about a real building.")
            // It is a whole building: no frame drawn as one elevation, and nothing of an assessment.
            assertEquals(0, count(hasTestTag("game-stage")))
            assertEquals(0, count(hasText("Findings")))
            assertEquals(0, count(hasText("My assessments")))
        }

    @Test
    fun aLevelPassedBeforeIsShownWithItsStarsAndOpensTheNextOne() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // The game keeps its progress in a file of its own beside the assessments: one is written before the app starts.
            passed(1)
            launchApp()
            awaitText(WELCOME_TITLE)
            onNodeWithTag("start-play").performClick()

            awaitText("The town")
            waitUntil("the stars of the first level to be shown", TIMEOUT_MILLIS) {
                count(hasContentDescription("2 of 3 stars")) > 0
            }
            // Two stars are twenty experience: the second and third levels are open now, and the fourth waits.
            awaitText("XP 20")
            awaitText("Needs 30 XP · you have 20")
            assertEquals(0, count(hasText("Needs 10 XP", substring = true)))
            assertEquals(0, count(hasText("Needs 20 XP", substring = true)))
            val second = BuildingLevels.all[1]
            onNodeWithTag("game-level-${second.id}").performClick()
            awaitText(buildingLevelText(second, Language.ENGLISH).title)
        }

    @Test
    fun theFirstPlayLeadsToTheTownWhereYesOpensTheTutorialOnAWholeBuilding() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(intoTheScreening = false)
            awaitText(GAME_TITLE)
            firstPlayIntoTheTown()
            // The senior's question, with its two answers, and the training site in the town.
            onNode(hasText("Yes, show me") and hasClickAction()).assertExists()
            onNode(hasText("I'll explore first") and hasClickAction()).assertExists()
            onNodeWithTag("game-map-place-training-site").assertExists()

            // The first day at the firm is played on a whole building, not on a frame drawn as one elevation.
            sayYesToTheTrainingSite()
            awaitText(GameStory.firstDay(Language.ENGLISH, null).title)
            assertEquals(0, count(hasTestTag("game-stage")))
            assertEquals(0, count(hasText("Assessments")), "No rail of the screening on it")
            // The tutorial guides by itself: the senior's "?" waits for the campaign.
            assertEquals(0, count(hasContentDescription("Ask the senior for a hint")))

            // Leaving it early counts it as done: the senior asks no more, and Play leads into the town, where
            // level 1 is entered.
            onNode(hasContentDescription("Back")).performClick()
            awaitText("The town")
            assertEquals(0, count(hasText(TRAINING_QUESTION)))
            onNode(hasContentDescription("Back")).performClick()
            awaitText("Next: level 1")
            playIntoTheTown()
            onNodeWithTag("game-level-${BuildingLevels.all.first().id}").performScrollTo().performClick()
            awaitText(buildingLevelText(BuildingLevels.all.first(), Language.ENGLISH).title)
            // On a level of the campaign the senior's "?" is there from the start.
            onNode(hasContentDescription("Ask the senior for a hint") and hasClickAction()).assertExists()
        }

    @Test
    fun illExploreFirstClosesTheQuestionAndLevelOneIsPlayableWithoutTheTutorial() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(intoTheScreening = false)
            awaitText(GAME_TITLE)
            skipTheFirstDayIntoTheTown()
            // Level 1 needs no experience and no tutorial: it opens.
            val first = BuildingLevels.all.first()
            onNodeWithTag("game-level-${first.id}").performScrollTo().performClick()
            waitUntil("level 1 to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
            awaitText(buildingLevelText(first, Language.ENGLISH).title)
            // Back in the town the senior does not ask again this time, and the training site is there to play.
            onNode(hasContentDescription("Back")).performClick()
            waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
            assertEquals(0, count(hasText(TRAINING_QUESTION)))
            onNodeWithTag("game-map-place-training-site").performScrollTo().performClick()
            waitUntil("the tutorial to open", TIMEOUT_MILLIS) { count(hasTestTag("building-plan")) > 0 }
            awaitText(GameStory.firstDay(Language.ENGLISH, null).title)
        }

    /** The magnification the board shows between its two zoom buttons. */
    private fun ComposeUiTest.boardZoom(): String =
        onNodeWithTag("plan-whiteboard-zoom-level")
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .single()
            .text

    @Test
    fun theBoardOfTheStartZoomsWithItsButtonsAndWithTheWheel() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            assertEquals("100%", boardZoom())

            // Nothing around the board takes the wheel away from it.
            onNodeWithTag("plan-whiteboard").performMouseInput {
                moveTo(center)
                scroll(-1f)
            }
            assertEquals("112%", boardZoom())
            onNodeWithTag("plan-whiteboard").performMouseInput { scroll(1f) }
            assertEquals("100%", boardZoom())

            onNode(hasContentDescription("Zoom in")).performClick()
            assertEquals("126%", boardZoom())
            onNode(hasContentDescription("Zoom out")).performClick()
            assertEquals("100%", boardZoom())
        }

    @Test
    fun theBoardOfTheDrawingStepZoomsOnAPhoneToo() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "drawn", title = "Drawn", planDrawing = PlanFixtures.drawing))
            launchApp(width = NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Drawn")
            click("Your drawing")
            waitUntil("the zoom buttons to appear", TIMEOUT_MILLIS) { count(hasContentDescription("Zoom in")) > 0 }

            // The group under the tools slides on a phone: the button is brought into view and pressed.
            onNode(hasContentDescription("Zoom in")).performScrollTo().performClick()
            assertEquals("126%", boardZoom())
            onNode(hasContentDescription("Zoom out")).performScrollTo().performClick()
            assertEquals("100%", boardZoom())
        }

    private fun ComposeUiTest.drawAHouseOnTheBoard() {
        onNodeWithTag("plan-whiteboard").performTouchInput {
            down(center)
            moveBy(Offset(120f, 0f))
            moveBy(Offset(0f, 90f))
            up()
        }
        waitForIdle()
    }

    @Test
    fun theModelStepExplainsItsPlaceholderAndLeadsToHavingTheDrawingRead() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "drawn", title = "Drawn", planDrawing = PlanFixtures.drawing))
            launchApp(agent = ScriptedVisionAgent.proposingPlan(PlanFixtures.proposal))
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Drawn")
            click("Your model")

            awaitText("Your home, as far as it is known")
            onNodeWithTag("building-model-3d").assertExists()
            awaitText("This shape is only a placeholder: no plan has been read from a drawing yet.")
            // One action, and it does what it says: the board opens with the reading under way.
            click("Have the AI read my drawing")
            awaitTheProposal()
        }

    @Test
    fun theModelTakesTheWholeScreenAndGivesItBack() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()
            click("Your model")
            awaitText("Your home, as far as it is known")

            onNode(hasContentDescription("Full screen")).performClick()
            // Only the model: no header of the step, no step bar, no button to the next step.
            awaitNoText("Your home, as far as it is known")
            assertEquals(0, count(hasText("Next: Photos")))
            onNodeWithTag("building-model-3d").assertExists()

            onNode(hasContentDescription("Close full screen")).performClick()
            awaitText("Your home, as far as it is known")
            assertTrue(count(hasText("Next: Photos")) > 0)
        }

    @Test
    fun theRoofIsAskedOnTheModelAndInTheDetailsAndAnExampleSaysItsColoursAreMadeUp() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val house = crackedWallHouse("roofed", "Roofed house", EvidenceQuality.SUFFICIENT)
            saveBeforeLaunch(house.copy(planSketch = PlanSketch(cells = setOf(PlanCell(1, 1), PlanCell(2, 1)))))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Roofed house")
            click("Your model")

            // Asked where the answer shows; one tap stores it and the question is gone.
            awaitText("What is the roof like?")
            click("Sloped")
            waitUntil("the roof to be stored", TIMEOUT_MILLIS) {
                runSavedAssessments().single().profile.roofShape == RoofShape.SLOPED
            }
            awaitNoText("What is the roof like?")

            // The same answer is in the details, where it can be changed.
            click("Place and details")
            scrollToText("What is the roof like?")
            scrollToText("It only shapes the model. Nothing else reads it.")
        }

    @Test
    fun theDetailsAskWhatHoldsTheBuildingUpAndItsSizesAndKeepUnknownWhatIsNotASize() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "sized", title = "Sized house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Sized house")
            click("Place and details")

            scrollToText("What holds the house up: columns and beams, or the walls themselves?")
            click("Columns and beams")
            scrollToText("Typical sizes of columns, beams and walls, if you know them")
            // Nothing is shown as the owner's before the owner types it.
            onNodeWithTag("member-size-BEAM").performScrollTo().assertTextContains("")
            onNodeWithTag("member-size-BEAM").performTextInput("25 por 40")
            // Metres typed for centimetres are not a size: said on the spot, and nothing is recorded.
            onNodeWithTag("member-size-COLUMN").performScrollTo().performTextInput("0.25")
            scrollToText("Not recorded: write two whole numbers from 5 to 200 cm, like 25x40.")

            click("Save and continue")
            waitUntil("the structure to be saved", TIMEOUT_MILLIS) {
                runSavedAssessments().single().profile.structuralSystem == StructuralSystem.COLUMNS_AND_BEAMS
            }
            val sizes = runSavedAssessments().single().profile.memberSizes
            assertEquals(MemberSizes(beam = SectionCm(25, 40)), sizes)
        }

    @Test
    fun anExampleSaysItsColoursAreExampleData() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("See examples")
            scrollToText("Two-storey home over a shop (synthetic demo)")
            click("Two-storey home over a shop (synthetic demo)")

            awaitText("Coloured (example data)")
            assertEquals(0, count(hasText("Coloured from your photos")))
        }

    @Test
    fun theOtherFloorsAreAskedOnTheModelAndThenTheRoof() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val plan =
                assertNotNull(confirmedPlanOf(PlanFixtures.drawing, PlanFixtures.proposal, PlanProposer.AI_INFERENCE))
            saveBeforeLaunch(
                BuildingAssessment(
                    id = "two-floors",
                    title = "Two floors",
                    profile = BuildingProfile(storeys = 2),
                    planDrawing = PlanFixtures.drawing,
                    confirmedPlan = plan,
                ),
            )
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Two floors")
            click("Your model")

            // One question at a time; the answer is stored at once, as that one answer.
            awaitText("Do the other floors have the same walls as the one you drew?")
            assertEquals(0, count(hasText("What is the roof like?")))
            click("Yes")
            waitUntil("the answer to be stored", TIMEOUT_MILLIS) {
                runSavedAssessments().single().profile.storeysAlike == Answer.YES
            }
            awaitText("What is the roof like?")
            awaitNoText("Do the other floors have the same walls as the one you drew?")
        }

    @Test
    fun withoutAnAssistantTheModelStepOffersAnExampleBesideItsOneAction() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "drawn", title = "Drawn", planDrawing = PlanFixtures.drawing))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Drawn")
            click("Your model")

            awaitText("This shape is only a placeholder: no plan has been read from a drawing yet.")
            assertTrue(count(hasText("Have the AI read my drawing") and hasClickAction()) > 0)
            click("See an example")
            // The example's own model, labelled as what it is.
            awaitText(DEMO_TITLE)
            awaitText("SYNTHETIC DEMO")
        }

    @Test
    fun savingTheDetailsOfAStoredAssessmentLeadsOnToTheFindingsEvenWithoutPhotos() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "bare", title = "Bare"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Bare")
            click("Place and details")
            awaitText("Tell us about the building")

            // Photos come before the details on the path: the button never sends the owner back to them.
            assertEquals(0, count(hasText("Continue to photos")))
            click("Save and continue")
            awaitText("OVERALL REVIEW PRIORITY")
        }

    @Test
    fun theModelStepOfAHomeNobodyDrewLeadsToTheBoard() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "bare", title = "Bare"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Bare")
            click("Your model")

            awaitText("This shape is only a placeholder: no plan has been read from a drawing yet.")
            click("Draw your house")
            awaitText("Do you have the building's drawings on paper?")
        }

    @Test
    fun coloursTakenFromAPhotoAreSaidOnThePhotosAndLeadBackToTheModel() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val house = crackedWallHouse("coloured", "Coloured house", EvidenceQuality.SUFFICIENT)
            val wall = AppearanceColour.seenInPhoto(0xB5533C, house.evidence.first().id)
            saveBeforeLaunch(house.copy(appearance = BuildingAppearance(wallColour = wall)))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Coloured house")
            awaitText("Coloured from your photos")
            click("Photos")

            awaitText("Your photos gave the model its colours.")
            click("See your model with these colours")
            awaitText("Your home, as far as it is known")
        }

    @Test
    fun withAssessmentsTheListLeadsWithDrawingANewHouse() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "old-house", title = "Old house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            awaitText("Old house")

            click("Draw a new house")
            awaitText(WELCOME_TITLE)
            awaitText("Draw the outline of your house here, then its walls.")
            // The examples and the saved assessments are one tap away from the board.
            assertTrue(count(hasText("See examples") and hasClickAction()) > 0)
            assertTrue(count(hasText("My assessments") and hasClickAction()) > 0)
        }

    @Test
    fun languageSwitchesToSpanishAndBack() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)

            click("ES")
            awaitText("Dibuja tu casa")
            awaitNoText(WELCOME_TITLE)

            click("EN")
            awaitText(WELCOME_TITLE)
            awaitNoText("Dibuja tu casa")
        }

    @Test
    fun anExamplesDetailsAreShownInTheAppLanguage() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("ES")
            click("Ver ejemplos")
            scrollToText("Casa familiar de dos pisos (demo sintética)")
            click("Casa familiar de dos pisos (demo sintética)")
            click("Lugar y detalles")

            awaitText("Cuéntanos sobre el edificio")
            // The name in the form is the example's Spanish name, not the English one it is stored under.
            assertTrue(count(hasText("Casa familiar de dos pisos (demo sintética)")) > 0)
            assertEquals(0, count(hasText(DEMO_TITLE)))
        }

    @Test
    fun spanishIsKeptWhenMovingToAnotherScreen() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("ES")

            click("Mis evaluaciones")

            awaitText("DATOS DE DEMOSTRACIÓN")
            assertTrue(count(hasText("DEMO DATA")) == 0)
        }

    @Test
    fun engineTextFollowsTheLanguageOnANewAssessmentAndOnTheDemoCase() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            fillProfileWithUnassessedExpansion()
            awaitText("NEXT PHOTO · FACADE")
            awaitText("Shows the overall shape of the building")

            // Switched while the inspection is open: the photo request is rewritten on the spot.
            click("ES")
            awaitText("PRÓXIMA FOTO · FACHADA")
            awaitText("Muestra la forma general del edificio")
            awaitText("Tómala desde un lugar seguro y accesible")
            awaitNoText("Shows the overall shape of the building")
            awaitNoText("Take it from a safe, accessible place")

            backToTheList(summary = "Resumen", back = "Atrás")
            // With an assessment of their own, the examples come after it.
            scrollToText("EVALUACIONES DE EJEMPLO")
            // The heading can be on screen with its cards still under the edge: the page is slid up to them.
            onAllNodes(hasScrollToNodeAction()).onFirst().performTouchInput { swipeUp() }
            waitForIdle()
            click("Casa familiar de dos pisos (demo sintética)")
            click("Hallazgos")
            awaitText("PRIORIDAD GENERAL DE REVISIÓN")
            awaitText("Pisos agregados: sin evaluación de ingeniería, según lo declarado")
            awaitText("Se agregaron pisos después de la construcción original")
            awaitNoText("Added storeys: no engineering assessment, as declared")
            awaitNoText(DEMO_TITLE)

            // And back: the same screen, the same finding, in English again.
            click("EN")
            awaitText("Added storeys: no engineering assessment, as declared")
            awaitNoText("Pisos agregados: sin evaluación de ingeniería, según lo declarado")
        }

    @Test
    fun declaringARemovedWallWithAFloorAboveReachesTheFindings() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("New assessment")
            awaitText("Tell us about the building")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("House with a new garage")

            // The optional section is closed until opened, and says how much of it is answered.
            val removedQuestion = "Was a wall, a column or a support ever removed"
            scrollToText("Changes and surroundings (optional)")
            awaitText("Nothing answered yet")
            assertEquals(0, count(hasText(removedQuestion, substring = true)))
            click("SHOW")

            // The follow-up appears only after a "yes". Answers repeat per question, so each is found by position.
            waitUntil("the history section", TIMEOUT_MILLIS) { count(hasText(removedQuestion, substring = true)) > 0 }
            assertEquals(0, count(hasText("Is there a floor or a roof above that place?")))
            val yesBefore = count(hasText("Yes") and hasClickAction())
            // Questions in order: water nearby, expansion, open ground floor, foundation, damage, removed
            // support, site, excavation, load.
            click("Yes", index = 5)
            awaitText("Is there a floor or a roof above that place?")
            assertEquals(yesBefore + 1, count(hasText("Yes") and hasClickAction()))
            click("Yes", index = 6)
            click("HIDE")
            awaitText("1 of 5 answered")
            click("Continue to photos")
            awaitPhotosStep()

            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            scrollToText("A wall, column or support was removed or opened, as declared")

            val history = runSavedAssessments().single().profile.history
            assertEquals(Answer.YES, history.supportRemovedOrOpened)
            assertEquals(Answer.YES, history.somethingAboveTheRemoval)
            assertEquals(Answer.UNKNOWN, history.damageNewOrGrowing)
        }

    @Test
    fun demoInspectionShowsThePlanAndTheInterviewLog() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()

            click("Photos")

            awaitText("This example is read-only: its photos and answers are synthetic.")
            awaitText("STILL NEEDED")
            awaitText("INTERVIEW")
            awaitText("Were storeys added after the original construction?")
            awaitText("Yes, we built the second floor some years later.")
            scrollToText("WAITING FOR YOUR ANSWER")
        }

    @Test
    fun demoEvidenceViewerOpensFromTheInspection() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome()
            click("Photos")
            awaitText("STILL NEEDED")

            click("Wall")

            awaitText("WHAT WAS OBSERVED · NOT A DIAGNOSIS")
            // The demo evidence is a drawing and must say so.
            awaitText("ILLUSTRATION OF THE SYNTHETIC DEMO · NOT A PHOTO")
            awaitText("A diagonal crack runs from the window corner towards the floor.")
        }

    @Test
    fun settingsShowTheKeyModelAndPrivacyControls() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            click("Settings")

            // Without a key only the demo access and one status line show; the own key waits behind Advanced.
            awaitText("AI Vision: off · examples only")
            awaitText("Advanced: use your own AI key")
            assertEquals(0, count(hasText("Your AI provider key")))
            assertEquals(0, count(hasText("Model")))

            onNodeWithTag(SETTINGS_ADVANCED_TAG).performScrollTo().performClick()
            awaitText("Your AI provider key")
            awaitText("No key saved · examples only")
            awaitText("Model")
            awaitText("PRIVACY")
            awaitText("Only use providers that do not keep my data")
            awaitText("A photo leaves this device only when you choose to send that photo for analysis.")
            awaitText("With the contest demo access, what is sent passes through the author's server")
        }

    @Test
    fun settingsTurnTheContestDemoAccessOnAndOff() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Settings")
            awaitText("Contest demo access")
            awaitText("Your drawing and photos go through the author's server to the AI; nothing is kept.")

            onNodeWithTag(SETTINGS_DEMO_ACCESS_TAG).performScrollTo().assertIsOff().performClick()
            awaitText("AI Vision: contest demo access")
            onNodeWithTag(SETTINGS_DEMO_ACCESS_TAG).assertIsOn()

            // A key of the owner's own is used instead, and Settings says so.
            onNodeWithTag(SETTINGS_ADVANCED_TAG).performScrollTo().performClick()
            awaitText("No key saved · the contest demo access is used")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("sk-test-not-a-real-key")
            click("Save key")
            awaitText("AI Vision: your own key")
            awaitNoText("AI Vision: contest demo access")
            click("Remove key")
            awaitText("AI Vision: contest demo access")

            onNodeWithTag(SETTINGS_DEMO_ACCESS_TAG).performScrollTo().performClick()
            awaitText("AI Vision: off · examples only")
            awaitText("No key saved · examples only")
            onNodeWithTag(SETTINGS_DEMO_ACCESS_TAG).assertIsOff()
        }

    @Test
    fun wideLayoutHasNoRailAndTheListLeadsBackToTheTown() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome(WIDE_WIDTH)

            // No rail of another app: the steps of the assessment are in its step bar, with the settings.
            for (destination in listOf(
                "Settings",
                "Summary",
                "Your drawing",
                "Your model",
                "Photos",
                "Place and details",
                "Findings",
                "Report",
            )) {
                assertTrue(count(hasText(destination) and hasClickAction()) > 0, destination)
            }
            assertEquals(0, count(hasText("Assessments") and hasClickAction()))
            assertEquals(0, count(hasText("Game") and hasClickAction()))

            // The summary has its own way back to the list, and the list its way back to the town.
            backToTheList()
            awaitText("Back to the town")
            awaitText("Your real home · professional mode")
            onNodeWithTag(BACK_TO_TOWN_TAG).performClick()
            waitUntil("the town", TIMEOUT_MILLIS) { count(hasTestTag(GAME_MAP_TAG)) > 0 }
        }

    @Test
    fun narrowLayoutHasACompactStepBarThatLeadsToTheSummary() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openDemoFromWelcome(NARROW_WIDTH)

            // No rail, and its destinations are along the bottom instead.
            assertEquals(0, count(hasText("Assessments") and hasClickAction()))
            // The step bar says which step this is and offers its neighbours, the summary and the settings.
            awaitText("Step 5 of 6 · Findings")
            assertEquals(1, count(hasContentDescription("Previous step: Place and details")))
            assertEquals(1, count(hasContentDescription("Next: Report")))
            assertTrue(count(hasContentDescription("Settings")) > 0)
            // The step bar is the only bar: the screen under it has no back arrow of its own.
            assertEquals(0, count(hasContentDescription("Back")))
            // One column: the findings sit below the summary and are reached by scrolling.
            scrollToText("Added storeys: no engineering assessment, as declared")

            awaitNoText("OVERALL REVIEW PRIORITY")
            scrollToText("OVERALL REVIEW PRIORITY")
            // The middle of the step bar returns to the summary from any step, and Back from there to the list.
            click("Step 5 of 6 · Findings")
            awaitText("SUMMARY · DEMO DATA")
            // The findings were opened, so the summary now leads on to the report.
            awaitText("Continue: Report")
            onAllNodes(hasContentDescription("Back")).onFirst().performClick()

            awaitText("New assessment")
            assertTrue(count(hasContentDescription("Settings")) > 0)
        }

    @Test
    fun reportedImmediateDangerShowsTheSafetyInterruptInsteadOfPhotoRequests() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(
                BuildingAssessment(
                    id = "leaning-house",
                    title = "Leaning house",
                    observations =
                        listOf(
                            StructuralObservation(
                                id = "o-leaning",
                                indicator = StructuralIndicator.VISIBLE_LEANING,
                                element = ElementType.WHOLE_BUILDING,
                                description = "The owner says the house leans towards the street.",
                                source = InformationSource.OWNER_DECLARED,
                                confidence = EvidenceConfidence.MEDIUM,
                            ),
                        ),
                ),
            )
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Leaning house")
            click("Findings")
            awaitText("Immediate professional attention")

            click("Photos")

            awaitText("Please put your safety first")
            awaitText("INSPECTION PAUSED · IMMEDIATE ATTENTION")
            awaitText("Do not go back inside to take more photos.")
            for (photoRequest in listOf("NEXT PHOTO", "STILL NEEDED", "Take photo", "Choose a photo")) {
                assertEquals(0, count(hasText(photoRequest, substring = true)), photoRequest)
            }
        }

    @Test
    fun clickingTheSelectedProfileRailItemKeepsUnsavedEdits() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "saved-house", title = "Saved house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            // Nothing photographed yet, so the card opens on the inspection.
            click("Saved house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            click("Place and details")
            awaitText("Tell us about the building")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("Edited ")
            awaitText("Edited ")

            click("Place and details")

            waitForIdle()
            awaitText("Tell us about the building")
            awaitText("Edited ")
        }

    @Test
    fun leavingTheProfileWithUnsavedChangesAsksFirst() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "saved-house", title = "Saved house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            // Nothing photographed yet, so the card opens on the inspection.
            click("Saved house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            click("Place and details")
            awaitText("Tell us about the building")

            // Nothing changed yet: leaving needs no question.
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            assertEquals(0, count(hasText("Leave without saving?")))

            click("Place and details")
            awaitText("Tell us about the building")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("Edited ")
            awaitText("Edited ")
            click("Findings")
            awaitText("Leave without saving?")
            click("Keep editing")
            awaitNoText("Leave without saving?")
            awaitText("Edited ")

            click("Findings")
            click("Discard changes")
            awaitText("OVERALL REVIEW PRIORITY")
            assertEquals("Saved house", runSavedAssessments().single().title)
        }

    @Test
    fun theSaveButtonOfTheProfileStaysInViewOnAPhone() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("New assessment")
            awaitText("Tell us about the building")

            // Without scrolling: the button is outside the scrolling part of the form.
            onNode(hasText("Continue to photos") and hasClickAction()).assertIsDisplayed()
            scrollToText("Changes and surroundings (optional)")
            onNode(hasText("Continue to photos") and hasClickAction()).assertIsDisplayed()
        }

    @Test
    fun buildingNameIsCappedAtEightyCharacters() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("New assessment")
            awaitText("Tell us about the building")

            onAllNodes(hasSetTextAction()).onFirst().performTextInput("a".repeat(100))

            waitUntil("the name to be cut to 80 characters", TIMEOUT_MILLIS) { count(hasText("a".repeat(80))) == 1 }
            assertEquals(0, count(hasText("a".repeat(81), substring = true)))
        }

    @Test
    fun safetyInterruptOffersBackOnTheNarrowLayout() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(
                BuildingAssessment(
                    id = "leaning-house",
                    title = "Leaning house",
                    observations =
                        listOf(
                            StructuralObservation(
                                id = "o-leaning",
                                indicator = StructuralIndicator.VISIBLE_LEANING,
                                element = ElementType.WHOLE_BUILDING,
                                description = "The owner says the house leans towards the street.",
                                source = InformationSource.OWNER_DECLARED,
                                confidence = EvidenceConfidence.MEDIUM,
                            ),
                        ),
                ),
            )
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            // A case with nothing photographed opens on its inspection, here the safety screen.
            click("Leaning house")
            click("Photos")
            awaitText("Please put your safety first")
            // The path stays around it: the step bar, and two ways on besides Back.
            awaitText("Step 3 of 6 · Photos")
            scrollToText("Open the report")

            assertTrue(count(hasContentDescription("Back")) > 0)
            onAllNodes(hasContentDescription("Back")).onFirst().performClick()
            // Back from a step is the summary; back from the summary is the list.
            awaitText("Continue: Your drawing")
            onAllNodes(hasContentDescription("Back")).onFirst().performClick()

            awaitText("New assessment")
        }

    @Test
    fun unreadableStorageShowsABannerAndTheAppStillStarts() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // A plain file where the assessments folder should be: nothing can be listed or saved there.
            dataDirectory.parent?.let(SystemFileSystem::createDirectories)
            SystemFileSystem.sink(dataDirectory).buffered().use { it.writeString("not a folder") }
            launchApp()

            awaitText(STORAGE_BANNER)
            awaitText(WELCOME_TITLE)

            click("OK")
            awaitNoText(STORAGE_BANNER)
            click("See examples")
            scrollToText(DEMO_TITLE)
            click(DEMO_TITLE)
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
        }

    @Test
    fun aKeyThatCannotBeStoredIsReportedInSettings() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            // A plain file where the secrets folder should be, so the key cannot be written.
            val parent = checkNotNull(dataDirectory.parent)
            SystemFileSystem.createDirectories(parent)
            SystemFileSystem.sink(Path(parent, "secrets")).buffered().use { it.writeString("not a folder") }
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Settings")
            onNodeWithTag(SETTINGS_ADVANCED_TAG).performScrollTo().performClick()
            awaitText("Your AI provider key")

            onAllNodes(hasSetTextAction()).onFirst().performTextInput("sk-test-not-a-real-key")
            click("Save key")

            awaitText("The setting could not be saved on this device.")
            awaitText("No key saved · examples only")
        }

    @Test
    fun theContestDemoAccessIsOnByDefaultAndTheRealHomeOpensAtOnce() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            passed(0)
            // The app as a judge first opens it: no key, nothing chosen. Nothing here asks an AI model.
            launchApp(intoTheScreening = false, demoAccessByDefault = true)
            playIntoTheTown()
            enterTheRealHome()
            assertEquals(0, count(hasText("How AI Vision reads")), "No card at the door")
            skipTheGuide()

            // The drawing start says, in one small line, where a drawing goes when it is read.
            onNodeWithTag(DEMO_ACCESS_NOTE_TAG).assertExists()
            awaitText("AI Vision reads your drawing through the contest demo access; nothing is kept.")

            // Settings says the demo access is on, and no key was saved.
            click("My assessments")
            click("Settings")
            awaitText("AI Vision: contest demo access")
            onNodeWithTag(SETTINGS_DEMO_ACCESS_TAG).performScrollTo().assertIsOn()
            // A judge needs nothing about an own key: it waits, closed, behind Advanced.
            awaitText("Advanced: use your own AI key")
            assertEquals(0, count(hasText("Your AI provider key")))
        }

    @Test
    fun withoutAKeyOrTheDemoAccessTheRealHomeStillOpensAtOnce() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            passed(0)
            launchApp(intoTheScreening = false)
            playIntoTheTown()
            enterTheRealHome()
            assertEquals(0, count(hasText("How AI Vision reads")), "No card at the door")
            skipTheGuide()
            // Nothing will be sent, so nothing says it would go through the demo access.
            assertEquals(0, count(hasTestTag(DEMO_ACCESS_NOTE_TAG)))
        }

    @Test
    fun aRealHomeWithAnAgentOpensAtOnce() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            passed(0)
            launchApp(agent = SlowAgent(), intoTheScreening = false)
            playIntoTheTown()
            enterTheRealHome()
            skipTheGuide()
            // A test's own agent is not the demo access: nothing says it is.
            assertEquals(0, count(hasTestTag(DEMO_ACCESS_NOTE_TAG)))
        }

    private val stagedExport = Path(checkNotNull(dataDirectory.parent), "export-staging.tmp")

    private fun stageAnExport() {
        dataDirectory.parent?.let(SystemFileSystem::createDirectories)
        SystemFileSystem.sink(stagedExport).buffered().use { it.writeString("answers and photos of an export") }
    }

    @Test
    fun aStagedExportNobodyIsWaitingForIsRemovedWhenTheAppStarts() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            stageAnExport()
            launchApp()
            awaitText(WELCOME_TITLE)

            waitUntil("the staged export to be removed", TIMEOUT_MILLIS) { !SystemFileSystem.exists(stagedExport) }
        }

    @Test
    fun deletingAllAssessmentsAlsoRemovesAStagedExport() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(BuildingAssessment(id = "saved-house", title = "Saved house"))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            awaitText("Saved house")
            click("Settings")
            awaitText("Delete all assessments")
            // Staged only now, after the clean-up that runs when the app starts.
            waitForIdle()
            stageAnExport()

            click("Delete all assessments")
            click("Delete")

            waitUntil("the staged export to be removed", TIMEOUT_MILLIS) { !SystemFileSystem.exists(stagedExport) }
            waitUntil("the assessment file to be removed", TIMEOUT_MILLIS) { runSavedAssessments().isEmpty() }
        }

    /** Stands in for a live provider that finds no home in any photo: the owner is asked before a photo is sent. */
    private class OutOfScopeProvider(
        reason: PhotoScopeIssue,
    ) : VisionAgent by ScriptedVisionAgent.reportingOutOfScope(reason) {
        override val isSynthetic: Boolean = false
    }

    /** Saves an assessment that has one stored photo nobody has reviewed yet, as if it had just been added. */
    private fun saveWithAnUnreviewedFacadePhoto(
        id: String,
        title: String,
    ) = runTest {
        val photo = PickedPhoto(TestImages.jpeg(TestImages.JFIF))
        val imported = EvidencePhotoStore(dataDirectory).import(id, ElementType.FACADE, photo)
        val evidence = assertIs<PhotoImportResult.Imported>(imported).evidence
        FileAssessmentRepository(
            dataDirectory,
        ).save(BuildingAssessment(id = id, title = title, evidence = listOf(evidence)))
    }

    /** Like [OutOfScopeProvider], but the photo turn waits until [release], so the progress can be looked at. */
    private class GatedOutOfScopeProvider : VisionAgent {
        private val gate = CompletableDeferred<Unit>()
        private val scripted = ScriptedVisionAgent.reportingOutOfScope(PhotoScopeIssue.NOT_A_BUILDING)

        override val isSynthetic: Boolean = false

        fun release() {
            gate.complete(Unit)
        }

        override suspend fun analysePhoto(request: PhotoAnalysisRequest): AgentReply {
            gate.await()
            return scripted.analysePhoto(request)
        }

        override suspend fun continueInterview(request: InterviewRequest): AgentReply = AgentReply.Proposal()

        override suspend fun explainFinding(request: FindingExplanationRequest): AgentReply = AgentReply.Proposal()
    }

    @Test
    fun analysingAPhotoNamesItsStepsAndEndsInAResultWithOneTapToTheList() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveWithAnUnreviewedFacadePhoto("first-photo", "First photo house")
            val agent = GatedOutOfScopeProvider()
            launchApp(agent = agent)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("First photo house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            click("Photos")
            // Nothing has been reviewed yet, so there is no result to show.
            assertEquals(0, count(hasText("RESULT · FACADE")))

            click("Send this photo for analysis")
            awaitText("ANALYSING THE PHOTO")
            awaitText("Photo saved on this device")
            awaitText("The assistant is reading the photo")
            awaitText("IN PROGRESS")
            assertEquals(0, count(hasText("WORKING ON IT")))

            agent.release()
            awaitText("RESULT · FACADE")
            awaitNoText("ANALYSING THE PHOTO")
            awaitText("What was seen in this photo")
            awaitText("What it adds to your list")
            awaitText("Nothing new for the list from this photo.")
            awaitText("Take a photo of your home instead.")

            click("See the list")
            awaitText("OVERALL REVIEW PRIORITY")
        }

    @Test
    fun withoutAKeyTheInspectionOffersSettingsAndComesBackToTheSameAssessment() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(crackedWallHouse("no-key-house", "No key house", EvidenceQuality.SUFFICIENT))
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("No key house")
            click("Photos")
            awaitPhotosStep()
            // One quiet line in the stage, with the way to Settings in it; nothing pinned to the bottom.
            scrollToText("No AI provider key is saved")
            assertEquals(0, count(hasText("Ask me the next question")))

            click("Open settings")
            awaitText("Advanced: use your own AI key")
            onAllNodes(hasContentDescription("Back")).onFirst().performClick()

            awaitPhotosStep()
            awaitText("No key house")
        }

    private fun ComposeUiTest.openInspectionOfQuickHouse() {
        saveBeforeLaunch(crackedWallHouse("quick-house", "Quick house", EvidenceQuality.SUFFICIENT))
        launchApp()
        awaitText(WELCOME_TITLE)
        click("My assessments")
        click("Quick house")
        click("Findings")
        awaitText("OVERALL REVIEW PRIORITY")
        // "Insufficient information" comes with its next step, also on the findings.
        awaitText("Tell us two things to complete this")

        click("Photos")
        awaitText("RESULT · WALL")
        awaitText("A diagonal crack runs from the window corner.")
        scrollToText("Possible diagonal crack in a wall")
        scrollToText("Tell us two things about the building, just below.")
        // On the photos step the examples wait behind one button; the two questions are what is shown.
        awaitNoText("Which one looks like your home or building?")
        click("See the examples")
        scrollToText("Which one looks like your home or building?")
        awaitText("Generic sketches to help you choose. They are not examples of safe or unsafe buildings.")
    }

    @Test
    fun choosingAnExampleHomeShowsWhatWillBeRecordedAndSavesOnlyWhatIsConfirmed() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openInspectionOfQuickHouse()

            // The cards scroll sideways in their own row; bring the row into view first.
            onAllNodes(hasText("None of these, or not sure")).onFirst().performScrollTo()
            click("Two storeys, the upper one added later")
            awaitText("This will be recorded as your answer")
            awaitText("Main material: Brick with concrete columns · Storeys: 2 · Storey added later: Yes")
            // Choosing a picture records nothing by itself.
            assertEquals(BuildingProfile(), runSavedAssessments().single().profile)

            onAllNodes(hasContentDescription("One storey more")).onFirst().performScrollTo().performClick()
            awaitText("Main material: Brick with concrete columns · Storeys: 3 · Storey added later: Yes")
            assertEquals(BuildingProfile(), runSavedAssessments().single().profile)

            click("Record this")
            val declared =
                BuildingProfile(
                    primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                    storeys = 3,
                    hasVerticalExpansion = Answer.YES,
                )
            waitUntil("the declaration to be saved", TIMEOUT_MILLIS) {
                runSavedAssessments().single().profile ==
                    declared
            }
            // Both facts are known now, so nothing is left to ask here; the photo's observation is untouched.
            awaitNoText("Tell us two things to complete this")
            assertEquals(1, runSavedAssessments().single().observations.size)
        }

    @Test
    fun theOpenGroundFloorExampleRecordsThatFactOnlyAfterConfirming() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openInspectionOfQuickHouse()
            onAllNodes(hasText("None of these, or not sure")).onFirst().performScrollTo()

            click("Two storeys, a shop or garage on the ground floor")
            awaitText("Main material: Brick with concrete columns · Storeys: 2 · Open ground floor: Yes")
            assertEquals(BuildingProfile(), runSavedAssessments().single().profile)

            click("Record this")
            val declared =
                BuildingProfile(
                    primaryMaterial = ConstructionMaterial.CONFINED_MASONRY,
                    storeys = 2,
                    hasOpenGroundFloor = Answer.YES,
                )
            waitUntil("the declaration to be saved", TIMEOUT_MILLIS) {
                runSavedAssessments().single().profile ==
                    declared
            }
            // A picture is a declared fact about the profile, never an observation.
            assertEquals(1, runSavedAssessments().single().observations.size)
        }

    @Test
    fun theProfileFormAsksAboutAnOpenGroundFloor() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("New assessment")
            awaitText("Tell us about the building")

            scrollToText(
                "Is the ground floor mostly open, like a shop, a garage or columns with few walls between them?",
            )
        }

    @Test
    fun noneOfTheExamplesWritesNothingAndLeadsToTheTwoQuestions() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            openInspectionOfQuickHouse()

            click("None of these, or not sure")
            awaitText("What is it mainly built of?")
            awaitNoText("Which one looks like your home or building?")
            assertEquals(BuildingProfile(), runSavedAssessments().single().profile)

            // The two questions still save each answer at once.
            click("Adobe")
            waitUntil("the material to be saved", TIMEOUT_MILLIS) {
                runSavedAssessments().single().profile.primaryMaterial == ConstructionMaterial.ADOBE
            }
            onAllNodes(hasContentDescription("One storey more")).onFirst().performScrollTo().performClick()
            waitUntil("the storeys to be saved", TIMEOUT_MILLIS) { runSavedAssessments().single().profile.storeys == 1 }
            awaitNoText("Tell us two things to complete this")
            assertEquals(Answer.UNKNOWN, runSavedAssessments().single().profile.hasVerticalExpansion)
        }

    @Test
    fun aPhotoThatIsNotOfAHomeIsSaidSoAndStillAskedFor() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveWithAnUnreviewedFacadePhoto("bridge-photo", "Bridge photo house")
            launchApp(agent = OutOfScopeProvider(PhotoScopeIssue.NOT_A_BUILDING))
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Bridge photo house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            click("Photos")
            awaitText("PHOTO NOT REVIEWED · FACADE")

            click("Send this photo for analysis")

            awaitText(
                "StructLens screens homes only. This photo does not appear to show a home, so it was not analysed.",
            )
            awaitText("It appears to show something that is not a building.")
            awaitText("Not a home · not analysed")
            // The core's English sentence is shown only through the translated notice, never as the assistant's note.
            assertEquals(1, count(hasText("StructLens screens homes only", substring = true)))
            // The photo does not count as a photograph of the facade, so the plan still asks for one.
            awaitText("FACADE")
            assertEquals(0, count(hasText("PHOTO NOT REVIEWED", substring = true)))

            val stored = runSavedAssessments().single()
            assertEquals(PhotoScopeIssue.NOT_A_BUILDING, stored.evidence.single().scopeIssue)
            assertTrue(stored.observations.isEmpty())
        }

    @Test
    fun aPhotoMarkedAsNotAHomeKeepsItsLabelAfterARestart() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            runTest {
                val marked =
                    Evidence(
                        id = "p-1",
                        subject = ElementType.FACADE,
                        uri = "marked-house/p-1.jpg",
                        quality = EvidenceQuality.INSUFFICIENT,
                        scopeIssue = PhotoScopeIssue.NOT_A_REAL_STRUCTURE,
                    )
                FileAssessmentRepository(dataDirectory)
                    .save(BuildingAssessment(id = "marked-house", title = "Marked house", evidence = listOf(marked)))
            }
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")
            // The photo is kept and shown, but it is not counted as a photo of the building.
            awaitText("0 photos")
            click("Marked house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            assertEquals(0, count(hasText("1 photo", substring = true)))
            click("Photos")

            awaitText("Not a home · not analysed")
            assertEquals(0, count(hasText("· insufficient", substring = true)))
            awaitText("0 / ")
            assertEquals(0, count(hasText("1 / ", substring = true)))
        }

    private fun crackedWallHouse(
        id: String,
        title: String,
        quality: EvidenceQuality,
    ) = BuildingAssessment(
        id = id,
        title = title,
        evidence = listOf(Evidence("p-wall", ElementType.WALL, "$id/p-wall.jpg", quality)),
        observations =
            listOf(
                StructuralObservation(
                    id = "o-crack",
                    indicator = StructuralIndicator.DIAGONAL_CRACK,
                    element = ElementType.WALL,
                    description = "A diagonal crack runs from the window corner.",
                    source = InformationSource.AI_VISUAL_ANALYSIS,
                    confidence = EvidenceConfidence.MEDIUM,
                    evidenceIds = listOf("p-wall"),
                ),
            ),
    )

    @Test
    fun aFindingBackedOnlyByAnUnclearPhotoSaysSoInTheListAndTheReport() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(crackedWallHouse("unclear-house", "Unclear photo house", EvidenceQuality.UNCLEAR))
            saveBeforeLaunch(crackedWallHouse("clear-house", "Clear photo house", EvidenceQuality.SUFFICIENT))
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            click("Clear photo house")

            click("Findings")

            awaitText("OVERALL REVIEW PRIORITY")
            assertEquals(0, count(hasText(UNCLEAR_PHOTO_MARKER)))
            click("Report")
            awaitText("What to verify with a professional")
            assertEquals(0, count(hasText(UNCLEAR_PHOTO_MARKER)))

            backToTheList()
            scrollToText("Unclear photo house")
            click("Unclear photo house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            awaitText(UNCLEAR_PHOTO_MARKER)
            click("Report")
            awaitText("What to verify with a professional")
            scrollToText(UNCLEAR_PHOTO_MARKER)
        }

    @Test
    fun theUnclearPhotoMarkerIsAlsoShownOnTheFindingOpenedOnAPhone() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            saveBeforeLaunch(crackedWallHouse("unclear-house", "Unclear photo house", EvidenceQuality.UNCLEAR))
            launchApp(NARROW_WIDTH)
            awaitText(WELCOME_TITLE)
            click("My assessments")
            click("Unclear photo house")
            click("Findings")

            // On a phone the first finding is shown open, without its collapsed row.
            scrollToText("Possible diagonal crack in a wall")
            scrollToText(UNCLEAR_PHOTO_MARKER)
        }

    private fun saveBeforeLaunch(assessment: BuildingAssessment) {
        runTest { FileAssessmentRepository(dataDirectory).save(assessment) }
    }

    @Test
    fun aSentenceStoredAsTheRegionIsNotShownInTheListOrTheReport() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            runTest {
                FileAssessmentRepository(dataDirectory).save(
                    BuildingAssessment(
                        id = "verdict-as-region",
                        title = "Region check house",
                        profile = BuildingProfile(country = "Peru", region = "The building is structurally safe"),
                    ),
                )
            }
            launchApp()
            awaitText(WELCOME_TITLE)
            click("My assessments")

            awaitText("Region check house")
            awaitText("Peru")
            assertEquals(0, count(hasText("structurally safe", substring = true)))

            // Nothing photographed yet, so the card opens on the inspection.
            click("Region check house")
            click("Findings")
            awaitText("OVERALL REVIEW PRIORITY")
            click("Report")
            awaitText("What to verify with a professional")
            awaitText("Peru")
            assertEquals(0, count(hasText("structurally safe", substring = true)))
        }

    @Test
    fun theProfileIsReadOnlyWhileAnActionOfItsAssessmentRuns() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val agent = SlowAgent()
            startASlowTurn(agent)

            click("Place and details")

            awaitText("An analysis of this assessment is in progress")
            awaitEnabled("Save and continue", enabled = false)
            // Edits are ignored too: the stepper still says "Not sure" after pressing plus.
            onNode(hasContentDescription("One storey more")).performClick()
            waitForIdle()
            awaitText("Not sure")
            assertEquals(null, runSavedAssessments().single().profile.storeys)

            agent.release()

            awaitNoText("An analysis of this assessment is in progress")
            awaitEnabled("Save and continue", enabled = true)
        }

    @Test
    fun deletingAssessmentsIsDisabledWhileAnActionRuns() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val agent = SlowAgent()
            startASlowTurn(agent)

            click("Settings")

            scrollToText("An analysis is in progress. You can delete assessments when it finishes.")
            awaitEnabled("Delete all assessments", enabled = false)

            agent.release()

            awaitNoText("An analysis is in progress")
            awaitEnabled("Delete all assessments", enabled = true)
            // The turn finished after the owner left the screen and its question was stored.
            assertEquals(
                "How old is the house?",
                runSavedAssessments()
                    .single()
                    .interview
                    .single()
                    .question,
            )
        }

    private fun runSavedAssessments() =
        buildList {
            runTest { addAll(FileAssessmentRepository(dataDirectory).loadAll()) }
        }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TOWN_FRAMES = 20

        /** Longer than the engineer's walk from home to level 1. */
        const val REPLAY_WALK_MILLIS = 8_000L
        const val STORAGE_BANNER = "That could not be saved on this device."

        /** How long a visit to professional mode waits for its guide before taking it as seen. */
        const val GUIDE_MILLIS = 2_000L

        /** Above the 840 dp threshold of the wide layout and inside the default test surface. */
        val WIDE_WIDTH = 1000.dp
        val NARROW_WIDTH = 400.dp
        val HEIGHT = 740.dp
        const val UNCLEAR_PHOTO_MARKER = "Based on an unclear photo"
        const val SKETCH_CAPTION = "A sketch of what is known. Not a survey or a structural model."
        const val MARKS_CAPTION = "Marks show where the assistant pointed in this photo. They are approximate."

        // However many example cases the catalogue holds, they are counted apart from the owner's.
        val EXAMPLES_HEADING = "EXAMPLE ASSESSMENTS · ${DemoAssessments.all.size}"

        // The overline of the inspection screen: the step itself is named by the step bar around it.
        const val WELCOME_TITLE = "Draw your house"
        const val GAME_TITLE = "Build it, test it"

        /** The firm's senior, in the town on a new player's first day. */
        const val TRAINING_QUESTION = "Your first day! Want to learn the basics on the training site?"
        const val DEMO_TITLE = "Two-storey family home (synthetic demo)"
    }
}
