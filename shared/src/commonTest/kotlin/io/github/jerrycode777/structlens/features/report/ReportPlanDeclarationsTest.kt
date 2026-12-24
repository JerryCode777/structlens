package io.github.jerrycode777.structlens.features.report

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.PlanDeclarations
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.assessment.buildAssessmentReport
import io.github.jerrycode777.structlens.core.assessment.planDeclarationsFor
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.PlanAnswer
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanInterview
import io.github.jerrycode777.structlens.core.domain.PlanPoint
import io.github.jerrycode777.structlens.core.domain.PlanProposal
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanQuestion
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanStroke
import io.github.jerrycode777.structlens.core.domain.ProposedWall
import io.github.jerrycode777.structlens.core.domain.WallKind
import io.github.jerrycode777.structlens.core.domain.confirmedPlanOf
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.ui.UI_TEST_TIMEOUT
import io.github.jerrycode777.structlens.ui.setContentIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The plan block of the report, on the screen and on the exported page, in both languages. */
@OptIn(ExperimentalTestApi::class)
class ReportPlanDeclarationsTest {
    private val engine = StructuralRuleEngine()

    private fun p(
        x: Double,
        y: Double,
    ) = PlanPoint(x, y)

    private val asked =
        listOf(
            PlanQuestion("side", "How long is the <b>side</b> wall?", PlanQuestionKind.LENGTH_METRES, wallIndex = 1),
            PlanQuestion("columns", "How many columns are there?", PlanQuestionKind.COUNT),
            PlanQuestion("second", "Is there a second storey?", PlanQuestionKind.YES_NO),
            PlanQuestion("back", "How long is the back wall?", PlanQuestionKind.LENGTH_METRES, wallIndex = 0),
            PlanQuestion("note", "Anything else?", PlanQuestionKind.FREE_TEXT),
        )

    /** A plan asked five questions: three answered, one "I don't know", one left without a reply. */
    private fun assessment(sideMetres: String): BuildingAssessment {
        val ink =
            PlanStroke(listOf(p(100.0, 100.0), p(500.0, 100.0), p(500.0, 300.0), p(100.0, 300.0), p(100.0, 100.0)))
        val drawing =
            PlanDrawing(
                strokes = listOf(ink),
                dimensions = listOf(PlanDimension(p(100.0, 320.0), p(500.0, 320.0), metres = 8.0)),
            )
        val proposal =
            PlanProposal(
                outline = listOf(p(0.0, 0.0), p(1.0, 0.0), p(1.0, 0.5), p(0.0, 0.5)),
                walls =
                    listOf(
                        ProposedWall(p(0.0, 0.0), p(1.0, 0.0), WallKind.EXTERIOR),
                        ProposedWall(p(1.0, 0.0), p(1.0, 0.5), WallKind.EXTERIOR),
                    ),
            )
        var interview = PlanInterview()
        asked.forEach { interview = assertNotNull(interview.asking(it)) }
        interview =
            assertNotNull(
                interview
                    .answering("side", sideMetres)
                    ?.answering("columns", "6")
                    ?.answering("second", PlanAnswer.YES)
                    ?.answering("back", null),
            )
        val plan = assertNotNull(confirmedPlanOf(drawing, proposal, PlanProposer.AI_INFERENCE, interview))
        return BuildingAssessment(id = "a", title = "Asked", planDrawing = drawing, confirmedPlan = plan)
    }

    private fun ComposeUiTest.count(matcher: SemanticsMatcher): Int = onAllNodes(matcher).fetchSemanticsNodes().size

    private val inBlock = hasAnyAncestor(hasTestTag(PLAN_DECLARATIONS_TAG))
    private val inUnknownAnswer = hasAnyAncestor(hasTestTag(PLAN_UNKNOWN_ANSWER_TAG))

    private fun ComposeUiTest.show(
        declarations: PlanDeclarations,
        language: AppLanguage,
        width: Int,
    ) {
        setContentIn(language) {
            StructLensTheme { Box(Modifier.requiredWidth(width.dp)) { PlanDeclarationsPanel(declarations) } }
        }
        waitForIdle()
    }

    @Test
    fun theBlockShowsQuestionsAnswersLengthsAndItsNoteAtEveryWidth() {
        val declarations = assertNotNull(planDeclarationsFor(assessment("4,25")))
        for (width in listOf(400, 800, 1400)) {
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                show(declarations, AppLanguage.ENGLISH, width)

                assertEquals(1, count(hasText("The drawn plan: questions and declared lengths")), "width $width")
                for (question in asked) assertEquals(1, count(hasText(question.text) and inBlock), question.id)
                for (answer in listOf("4.25 m", "6", "Yes")) {
                    assertEquals(1, count(hasText(answer) and inBlock), answer)
                    assertEquals(0, count(hasText(answer) and inUnknownAnswer), "$answer is a given answer")
                }
                // Not knowing and not having replied are set apart from a given answer, each with its mark.
                assertEquals(2, count(hasTestTag(PLAN_UNKNOWN_ANSWER_TAG)))
                assertEquals(1, count(hasText("I don't know") and inUnknownAnswer))
                assertEquals(1, count(hasText("Not answered") and inUnknownAnswer))
                assertEquals(2, count(hasText(UNKNOWN_ANSWER_MARK) and inUnknownAnswer))

                assertEquals(1, count(hasText("LENGTHS THE OWNER DECLARED")))
                assertEquals(1, count(hasText("8 m · typed on a measure line of the drawing")))
                assertEquals(1, count(hasText("4.25 m · answered for a wall of the plan")))
                assertEquals(1, count(hasText(declarations.note)))
                assertEquals(0, count(hasText("do not fit the proportions", substring = true)))
            }
        }
    }

    @Test
    fun theBlockIsInSpanishWhenTheAppIs() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val declarations = assertNotNull(planDeclarationsFor(assessment("4,25"), Language.SPANISH))
            show(declarations, AppLanguage.SPANISH, 400)

            assertEquals(1, count(hasText("La planta dibujada: preguntas y longitudes declaradas")))
            assertEquals(1, count(hasText("LONGITUDES QUE DECLARÓ EL PROPIETARIO")))
            assertEquals(1, count(hasText("4,25 m") and inBlock))
            assertEquals(1, count(hasText("Sí") and inBlock))
            assertEquals(1, count(hasText("No lo sé") and inUnknownAnswer))
            assertEquals(1, count(hasText("Sin responder") and inUnknownAnswer))
            assertEquals(1, count(hasText("8 m · escrita en una línea de medida del dibujo")))
            assertEquals(1, count(hasText(declarations.note)))
        }

    @Test
    fun lengthsThatDoNotFitAreSaidSoAndBothAreStillShown() =
        runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
            val declarations = assertNotNull(planDeclarationsFor(assessment("40")))
            show(declarations, AppLanguage.ENGLISH, 400)

            assertEquals(1, count(hasText(assertNotNull(declarations.disagreement))))
            assertEquals(1, count(hasText("8 m · typed on a measure line of the drawing")))
            assertEquals(1, count(hasText("40 m · answered for a wall of the plan")))
        }

    @Test
    fun theReportScreenShowsTheBlockOnlyWhenThePlanCameWithQuestionsOrLengths() {
        for (wide in listOf(false, true)) {
            for ((case, expected) in listOf(assessment("4") to 1, BuildingAssessment(id = "b", title = "Bare") to 0)) {
                runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                    setContentIn {
                        StructLensTheme { ReportScreen(case, engine.evaluate(case), wide = wide, onBack = {}) }
                    }
                    waitForIdle()

                    assertEquals(1, count(hasText("What to verify with a professional")))
                    assertEquals(expected, count(hasTestTag(PLAN_DECLARATIONS_TAG)), "${case.title}, wide $wide")
                    assertEquals(expected, count(hasText("How many columns are there?")))
                }
            }
        }
    }

    @Test
    fun aDemoCaseWithADrawnPlanShowsItsSyntheticInterviewInBothLanguages() {
        for ((app, language) in listOf(
            AppLanguage.ENGLISH to Language.ENGLISH,
            AppLanguage.SPANISH to Language.SPANISH,
        )) {
            val shop = DemoAssessments.all(language).first { it.id == "demo-open-ground-floor" }
            val declarations = assertNotNull(planDeclarationsFor(shop, language))
            runComposeUiTest(testTimeout = UI_TEST_TIMEOUT) {
                setContentIn(app) {
                    StructLensTheme { ReportScreen(shop, engine.evaluate(shop, language), wide = false, onBack = {}) }
                }
                waitForIdle()

                for (exchange in declarations.exchanges) {
                    assertEquals(
                        1,
                        count(hasText(exchange.question)),
                        exchange.question,
                    )
                }
                assertEquals(1, count(hasText(declarations.note)))
            }
        }
    }

    // The exported page

    private val labels =
        ReportHtmlLabels(
            languageTag = "en",
            overline = "PRELIMINARY SCREENING REPORT",
            heading = "What to verify with a professional",
            untitled = "Untitled building",
            demoLabel = "DEMO DATA",
            demoNotice = "Demo data.",
            overallPriority = "Overall review priority",
            findings = "Findings",
            whyItMatters = "Why it matters",
            possibleExplanations = "Possible explanations",
            whatWeDoNotKnow = "What we do not know",
            whatToDoNext = "What to do next",
            limitsOfScreening = "Limits of this screening",
            basedOn = "BASED ON",
            basedOnUnclearPhoto = "Based on an unclear photo",
            nextSteps = "NEXT STEPS",
            stillUnknown = "What is still unknown",
            limitsOfReport = "Limits of this report",
            disclaimer = "Not a certification.",
            generatedBy = "Generated by StructLens",
            findingCode = { "F-0$it" },
            priority = { it.name },
            source = { it.name },
            planDeclarations = "The drawn plan: questions and declared lengths",
            declaredLengths = "LENGTHS THE OWNER DECLARED",
        )

    private fun page(
        assessment: BuildingAssessment,
        language: Language = Language.ENGLISH,
    ): String {
        val result = engine.evaluate(assessment, language)
        return renderReportHtml(buildAssessmentReport(assessment, result, language), result.findings, "", labels)
    }

    @Test
    fun thePageOfTheShopExamplePrintsItsBeamsAndTheSizesItsOwnerGave() {
        val shop = DemoAssessments.all.first { it.id == "demo-open-ground-floor" }
        val html = page(shop)

        assertTrue("<p>The plan shows 3 beams.</p>" in html)
        assertTrue("<p class=\"mono\">TYPICAL SIZES, AS THE OWNER DECLARED THEM</p>" in html)
        assertTrue("<li>Columns: 25 × 25 cm</li>\n<li>Beams: 25 × 40 cm</li>" in html)
        assertTrue("<li class=\"unknown\">? Walls: I don&#39;t know</li>" in html)
        assertTrue("no size was compared with a requirement" in html)
        // What holds the house up is printed in words, not as a stored name.
        assertTrue("<dd>Both columns with beams and the walls</dd>" in html)
        assertFalse("COLUMNS_AND_BEAMS" in html || "BOTH" in html)
    }

    @Test
    fun thePageHasTheBlockWithUnknownAnswersMarkedAndEveryTextEscaped() {
        val html = page(assessment("4,25"))

        assertTrue("<h4>The drawn plan: questions and declared lengths</h4>" in html)
        // A question is a model's words: its markup is shown as text, never run.
        assertTrue("<dt>How long is the &lt;b&gt;side&lt;/b&gt; wall?</dt>\n<dd>4.25 m</dd>" in html)
        assertFalse("<b>side</b>" in html)
        assertTrue("<dt>How many columns are there?</dt>\n<dd>6</dd>" in html)
        assertTrue("<dt>Is there a second storey?</dt>\n<dd>Yes</dd>" in html)
        assertTrue("<dt>How long is the back wall?</dt>\n<dd class=\"unknown\">? I don&#39;t know</dd>" in html)
        assertTrue("<dt>Anything else?</dt>\n<dd class=\"unknown\">? Not answered</dd>" in html)
        assertTrue("<p class=\"mono\">LENGTHS THE OWNER DECLARED</p>" in html)
        assertTrue("<li>8 m · typed on a measure line of the drawing</li>" in html)
        assertTrue("<li>4.25 m · answered for a wall of the plan</li>" in html)
        assertTrue("An AI model asked these questions" in html && "nothing was measured" in html)
        assertFalse("class=\"differ\"" in html)
        // Still one self-contained page.
        assertFalse("<script" in html || "http" in html)
    }

    @Test
    fun thePageSaysWhenLengthsDoNotFitAndIsInSpanishWhenTheReportIs() {
        val apart = page(assessment("40"))
        assertTrue("<p class=\"differ\">Two of the declared lengths, 8 m and 40 m, do not fit" in apart)
        assertTrue("<li>40 m · answered for a wall of the plan</li>" in apart)

        val spanish = page(assessment("4,25"), Language.SPANISH)
        assertTrue("<dd>4,25 m</dd>" in spanish && "<dd>Sí</dd>" in spanish)
        assertTrue("<dd class=\"unknown\">? No lo sé</dd>" in spanish)
        assertTrue("<dd class=\"unknown\">? Sin responder</dd>" in spanish)
        assertTrue("<li>8 m · escrita en una línea de medida del dibujo</li>" in spanish)
    }

    @Test
    fun aPageWithoutPlanQuestionsOrLengthsHasNoBlock() {
        val html = page(BuildingAssessment(id = "b", title = "Bare"))
        assertFalse("The drawn plan" in html || "class=\"asked\"" in html)
    }
}
