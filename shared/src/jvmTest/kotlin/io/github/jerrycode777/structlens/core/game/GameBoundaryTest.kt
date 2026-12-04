package io.github.jerrycode777.structlens.core.game

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The wall between the game and the screening: the game's sources name nothing of an assessment,
 * and nothing in the rule engine names the game. Checked on the source files themselves.
 */
class GameBoundaryTest {
    private val sources = File("src/commonMain/kotlin/io/github/jerrycode777/structlens")

    private fun kotlinFiles(folder: String) =
        File(sources, folder).walkTopDown().filter { it.extension == "kt" }.toList()

    @Test
    fun theGameReadsNothingOfAnAssessment() {
        val game = kotlinFiles("core/game")
        assertTrue(game.size >= 6, "the game's sources were found: ${game.map { it.name }}")
        // Of the rest of the app the game may use the two languages, and nothing else.
        val allowed =
            setOf(
                "io.github.jerrycode777.structlens.core.domain.Language",
                "io.github.jerrycode777.structlens.core.domain.text",
            )
        val imports =
            game.flatMap { file ->
                file
                    .readLines()
                    .filter {
                        it.startsWith("import io.github.jerrycode777.structlens.")
                    }.map { it.removePrefix("import ") }
            }
        assertEquals(
            emptyList(),
            imports.filter {
                it !in allowed &&
                    !it.startsWith("io.github.jerrycode777.structlens.core.game.")
            },
        )
        val banned =
            listOf(
                "BuildingAssessment",
                "ConfirmedPlan",
                "PlanProposal",
                "BuildingProfile",
                "AssessmentStore",
                "core.assessment",
            )
        for (file in game) {
            val text = file.readText()
            for (name in banned) assertTrue(name !in text, "${file.name} names $name")
        }
    }

    @Test
    fun theRuleEngineAndTheStoredAssessmentsKnowNothingOfTheGame() {
        for (folder in listOf(
            "core/assessment",
            "core/domain",
            "core/storage",
            "core/bundle",
            "core/agent",
            "core/demo",
        )) {
            val files = kotlinFiles(folder)
            assertTrue(files.isNotEmpty(), folder)
            for (file in files) assertTrue("core.game" !in file.readText(), "${file.path} names the game")
        }
    }
}
