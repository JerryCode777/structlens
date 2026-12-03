package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.core.domain.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Spanish the engine writes speaks to the owner as the interface does: informally ("pide",
 * "haz", "muestra"), and with the interface's words: "la planta" for the floor plan the owner drew
 * and "planos" for the building's drawings on paper. This is a guard on known slips, not a review
 * of style: a formal command not listed here would pass.
 */
class SpanishRegisterTest {
    private val engine = StructuralRuleEngine()

    /** Everything the engine writes for [language] about every demo case, as one text per case. */
    private fun written(language: Language): Map<String, String> =
        DemoAssessments.all(language).associate { case ->
            val result = engine.evaluate(case, language)
            case.id to
                listOf(
                    result,
                    buildAssessmentReport(case, result, language),
                    inspectionPlanFor(case, language),
                    detectContradictions(case, language),
                    planUnknowns(case, language),
                ).joinToString("\n")
        }

    @Test
    fun theEngineSpeaksInformallyAndUsesTheWordsOfTheInterface() {
        for ((id, text) in written(Language.SPANISH)) {
            for (slip in FORMAL_COMMANDS) {
                assertTrue(Regex("""\b$slip\b""").find(text) == null, "$id says \"$slip\"")
            }
            assertTrue(Regex("""(?i)\busted(es)?\b""").find(text) == null, "$id says \"usted\"")
            assertTrue(Regex("""(?i)croquis""").find(text) == null, "$id calls the plan a \"croquis\"")
        }
    }

    @Test
    fun theNextStepsOfAReportAreAllInTheSameVoice() {
        val actions =
            DemoAssessments.all(Language.SPANISH).flatMap { case ->
                buildAssessmentReport(case, engine.evaluate(case, Language.SPANISH), Language.SPANISH).actions
            }
        assertTrue(actions.size > 20)
        // Each next step opens with an informal command, or with a sentence that states what was found.
        val openings = actions.map { it.action.substringBefore(' ') }.toSet()
        val commands = openings.filter { it in INFORMAL_OPENINGS }
        assertEquals(openings - STATEMENT_OPENINGS, commands.toSet(), "next steps that open in another voice")
    }

    private companion object {
        /** Formal ("usted") commands that have slipped into the engine's Spanish before, or easily could. */
        val FORMAL_COMMANDS =
            listOf(
                "Muestre",
                "Fotografíe",
                "entregue",
                "Pida",
                "Haga",
                "Pregunte",
                "Agregue",
                "Vuelva",
                "Ejecute",
                "Busque",
                "Complete",
                "Dibuje",
                "Manténgase",
                "Quédese",
                "Anote",
                "Mantenga",
                "Aléjese",
                "Contacte",
                "No vaya",
                "No se acerque",
                "No corte",
                "No raspe",
                "No pique",
                "No agregue",
                "No vuelva",
            )

        val INFORMAL_OPENINGS =
            setOf(
                "Pide",
                "Haz",
                "Pregunta",
                "Agrega",
                "Vuelve",
                "Ejecuta",
                "Busca",
                "Completa",
                "Dibuja",
                "Muestra",
                "Fotografía",
            )

        /** Openings of next steps that are a statement followed by what to do, not a command. */
        val STATEMENT_OPENINGS = setOf("Una")
    }
}
