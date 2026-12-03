package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.SiteContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ContextRulesTest {
    private val ruleOf =
        mapOf(
            ContextQuestion.FLOODING_OR_WATER_NEARBY to FloodingOrWaterNearbyRule,
            ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY to TimberDecayRule,
            ContextQuestion.EARTHEN_WALL_BASE_WET to EarthenWallBaseRule,
            ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS to HeavyRoofOnEarthenWallsRule,
            ContextQuestion.RUST_NEAR_THE_SEA to RustNearTheSeaRule,
        )

    private fun profile(
        setting: GeographicSetting = GeographicSetting.UNKNOWN,
        material: ConstructionMaterial = ConstructionMaterial.UNKNOWN,
        context: SiteContext = SiteContext(),
    ) = BuildingProfile(primaryMaterial = material, siteContext = context)
        .withPlace(BuildingLocation(countryCode = "PE", countryName = "Peru", setting = setting))

    private fun assessment(profile: BuildingProfile) = BuildingAssessment(id = "a1", title = "Test", profile = profile)

    /** A profile for which [question] is asked. */
    private fun profileAsking(
        question: ContextQuestion,
        answer: Answer,
    ): BuildingProfile {
        val context = SiteContext().withAnswer(question, answer)
        return when (question) {
            ContextQuestion.FLOODING_OR_WATER_NEARBY -> {
                profile(GeographicSetting.RAINFOREST, context = context)
            }

            ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY -> {
                profile(material = ConstructionMaterial.TIMBER, context = context)
            }

            ContextQuestion.EARTHEN_WALL_BASE_WET, ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS -> {
                profile(GeographicSetting.HIGHLANDS, ConstructionMaterial.ADOBE, context)
            }

            ContextQuestion.RUST_NEAR_THE_SEA -> {
                profile(GeographicSetting.COAST, context = context)
            }
        }
    }

    private fun AssessmentFinding.allText(): String =
        (
            listOf(title, description, technicalBasis, recommendedVerification) + hypotheses + limitations +
                missingInformation
        ).joinToString(" ")

    private val water = ContextQuestion.FLOODING_OR_WATER_NEARBY

    @Test
    fun onlyTheWaterQuestionIsAskedUntilAKindOfLandOrAMaterialCallsForMore() {
        assertEquals(listOf(water), contextQuestionsFor(BuildingProfile()))
        assertEquals(listOf(water), contextQuestionsFor(profile(GeographicSetting.OTHER)))
        assertEquals(
            listOf(water),
            contextQuestionsFor(profile(material = ConstructionMaterial.REINFORCED_CONCRETE)),
        )
    }

    @Test
    fun theWaterQuestionIsAskedOnEveryKindOfLandAndOfEveryMaterial() {
        for (setting in GeographicSetting.entries) {
            for (material in ConstructionMaterial.entries) {
                val asked = profile(setting, material, SiteContext(floodsOrIsNearWater = Answer.YES))

                assertEquals(water, contextQuestionsFor(asked).first(), "$setting $material")
                // And a "yes" is a finding wherever the building is, from the owner's word alone.
                val finding = FloodingOrWaterNearbyRule.evaluate(assessment(asked)).single()
                assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, finding.priority)
                assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
            }
        }
        // Nothing is concluded from the place: without an answer there is no finding anywhere.
        for (setting in GeographicSetting.entries) {
            assertEquals(emptyList(), FloodingOrWaterNearbyRule.evaluate(assessment(profile(setting))), setting.name)
        }
    }

    @Test
    fun theRainforestAlsoAsksAboutTimber() {
        assertEquals(
            listOf(water, ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY),
            contextQuestionsFor(profile(GeographicSetting.RAINFOREST)),
        )
    }

    @Test
    fun aTimberBuildingIsAskedAboutItsTimberAnywhere() {
        assertEquals(
            listOf(water, ContextQuestion.TIMBER_GROUND_CONTACT_OR_DECAY),
            contextQuestionsFor(profile(GeographicSetting.COAST, ConstructionMaterial.TIMBER)) -
                ContextQuestion.RUST_NEAR_THE_SEA,
        )
    }

    @Test
    fun adobeIsAskedAboutItsWallBaseAndItsRoofAnywhereAndTheHighlandsOnlyWhileTheMaterialIsUnknown() {
        val earthen = listOf(water, ContextQuestion.EARTHEN_WALL_BASE_WET, ContextQuestion.HEAVY_ROOF_ON_EARTHEN_WALLS)

        assertEquals(earthen, contextQuestionsFor(profile(material = ConstructionMaterial.ADOBE)))
        assertEquals(earthen, contextQuestionsFor(profile(GeographicSetting.HIGHLANDS)))
        // The highlands do not make a concrete building an adobe one.
        assertEquals(
            listOf(water),
            contextQuestionsFor(profile(GeographicSetting.HIGHLANDS, ConstructionMaterial.REINFORCED_CONCRETE)),
        )
    }

    @Test
    fun theCoastAsksAboutRust() {
        assertEquals(
            listOf(water, ContextQuestion.RUST_NEAR_THE_SEA),
            contextQuestionsFor(profile(GeographicSetting.COAST)),
        )
    }

    @Test
    fun everyQuestionHasItsOwnRule() {
        assertEquals(ContextQuestion.entries.toSet(), ruleOf.keys)
        assertEquals(
            ruleOf.size,
            ruleOf.values
                .map { it.id }
                .toSet()
                .size,
        )
        assertEquals(ruleOf.values.toList(), CONTEXT_RULES)
        assertTrue(PreliminaryRules.all.containsAll(CONTEXT_RULES))
    }

    @Test
    fun aRuleFiresOnlyOnAYes() {
        for ((question, rule) in ruleOf) {
            assertEquals(1, rule.evaluate(assessment(profileAsking(question, Answer.YES))).size, question.name)
            assertEquals(emptyList(), rule.evaluate(assessment(profileAsking(question, Answer.NO))), question.name)
            assertEquals(emptyList(), rule.evaluate(assessment(profileAsking(question, Answer.UNKNOWN))), question.name)
        }
    }

    @Test
    fun anAnswerToAQuestionThatIsNoLongerAskedIsNotUsed() {
        // The question about water is asked of every building, so it can never stop being asked.
        for ((question, rule) in ruleOf - water) {
            // Same answers, but a concrete building on land that asks nothing more.
            val moved =
                profileAsking(question, Answer.YES)
                    .copy(primaryMaterial = ConstructionMaterial.REINFORCED_CONCRETE)
                    .let { it.withPlace(it.declaredPlace.copy(setting = GeographicSetting.OTHER)) }

            assertEquals(Answer.YES, moved.siteContext.answerTo(question))
            assertEquals(emptyList(), rule.evaluate(assessment(moved)), question.name)
        }
    }

    @Test
    fun aFindingIsTheOwnersWordForAProfessionalToCheckAndNeverAVerdict() {
        for ((question, rule) in ruleOf) {
            for (language in Language.entries) {
                val finding = rule.evaluate(assessment(profileAsking(question, Answer.YES)), language).single()
                val text = finding.allText()

                assertEquals(rule.id, finding.id)
                assertEquals(rule.id, finding.ruleId)
                assertEquals(InspectionPriority.FURTHER_INVESTIGATION_REQUIRED, finding.priority)
                assertEquals(setOf(InformationSource.OWNER_DECLARED, InformationSource.RULE_ENGINE), finding.sources)
                assertTrue(finding.hypotheses.size >= 2, "${rule.id} must offer competing hypotheses")
                assertTrue(DECLARED_LIMITATION[language] in finding.limitations)
                assertFalse(text.any { it.isDigit() }, "${rule.id} states a number: $text")
                for (verdict in VERDICT_WORDS) assertFalse(verdict in text.lowercase(), "${rule.id} says “$verdict”")
            }
        }
    }

    @Test
    fun theRecommendationNamesAProfessional() {
        for ((question, rule) in ruleOf) {
            val english = rule.evaluate(assessment(profileAsking(question, Answer.YES)), Language.ENGLISH).single()
            val spanish = rule.evaluate(assessment(profileAsking(question, Answer.YES)), Language.SPANISH).single()

            assertTrue("engineer" in english.recommendedVerification, english.recommendedVerification)
            assertTrue("ingeniero" in spanish.recommendedVerification, spanish.recommendedVerification)
            assertNotEquals(english.title, spanish.title)
            assertEquals(english.priority, spanish.priority)
        }
    }

    @Test
    fun theEngineReportsContextFindingsInBothLanguagesWithTheSameIds() {
        val everything =
            profile(
                GeographicSetting.RAINFOREST,
                ConstructionMaterial.ADOBE,
                ContextQuestion.entries.fold(SiteContext()) { context, question ->
                    context.withAnswer(question, Answer.YES)
                },
            )
        val engine = StructuralRuleEngine()

        val english = engine.evaluate(assessment(everything), Language.ENGLISH).findings.map { it.id }
        val spanish = engine.evaluate(assessment(everything), Language.SPANISH).findings.map { it.id }

        assertEquals(english, spanish)
        // Rust is asked on the coast only, so it stays out although it was answered.
        assertEquals(
            setOf(
                FloodingOrWaterNearbyRule.id,
                TimberDecayRule.id,
                EarthenWallBaseRule.id,
                HeavyRoofOnEarthenWallsRule.id,
            ),
            english.toSet() intersect CONTEXT_RULES.map { it.id }.toSet(),
        )
    }

    @Test
    fun answersAreReadBackFromWhereTheyWereWritten() {
        for (question in ContextQuestion.entries) {
            val context = SiteContext().withAnswer(question, Answer.NO)

            assertEquals(Answer.NO, context.answerTo(question))
            assertEquals(1, ContextQuestion.entries.count { context.answerTo(it) != Answer.UNKNOWN })
            for (language in Language.entries) assertTrue(question.textIn(language).isNotBlank())
        }
    }

    private companion object {
        val VERDICT_WORDS =
            listOf(
                "unsafe",
                "is safe",
                "will collapse",
                "will fail",
                "is dangerous",
                "insegur",
                "es segur",
                "va a colapsar",
                "es peligros",
            )
    }
}
