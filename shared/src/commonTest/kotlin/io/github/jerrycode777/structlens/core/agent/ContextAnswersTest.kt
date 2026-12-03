package io.github.jerrycode777.structlens.core.agent

import io.github.jerrycode777.structlens.core.assessment.ContextQuestion
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.Countries
import io.github.jerrycode777.structlens.core.domain.GeographicSetting
import io.github.jerrycode777.structlens.core.domain.ProfileField
import io.github.jerrycode777.structlens.core.domain.SettlementKind
import io.github.jerrycode777.structlens.core.domain.SiteContext
import io.github.jerrycode777.structlens.core.storage.applyChanges
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The kind of land and the context questions as the interview may record them, and nothing more about the place. */
class ContextAnswersTest {
    private val toolbox = InspectionToolbox(newId = { "obs-1" })
    private val ownerAnswered = TurnScope.Interview(hasOwnerAnswer = true)

    private val cusco =
        BuildingLocation(
            countryCode = Countries.PERU_CODE,
            countryName = "Peru",
            division = "Cusco",
            subdivision = "Anta",
        )

    private fun assessment(profile: BuildingProfile = BuildingProfile()) =
        BuildingAssessment(id = "a", title = "Home", profile = profile)

    private fun answer(
        field: String,
        value: String,
        state: BuildingAssessment = assessment(),
        scope: TurnScope = ownerAnswered,
    ): ToolExecution =
        toolbox.execute(
            ToolCall(
                "call-1",
                InspectionToolbox.UPDATE_PROFILE_ANSWER,
                JsonObject(mapOf("field" to JsonPrimitive(field), "value" to JsonPrimitive(value))),
            ),
            state,
            scope,
        )

    private fun assertRejected(
        expected: ToolRejection,
        execution: ToolExecution,
        unchanged: BuildingAssessment,
    ) {
        assertEquals(expected, assertIs<ToolOutcome.Rejected>(execution.outcome).reason)
        assertEquals(unchanged, execution.assessment, "A rejected call must not change the assessment")
    }

    private fun status(state: BuildingAssessment): JsonObject = inspectionStatus(state).getValue("place").jsonObject

    private fun JsonObject.names(key: String): List<String> = getValue(key).jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun theKindOfLandAndOfSettlementAreRecordedAsTheOwnerDescribesThem() {
        val execution = answer("GEOGRAPHIC_SETTING", "rainforest")

        assertIs<ToolOutcome.Accepted>(execution.outcome)
        assertEquals(ProfileField.GEOGRAPHIC_SETTING, execution.changedProfileField)
        assertEquals(GeographicSetting.RAINFOREST, execution.assessment.profile.declaredPlace.setting)
        // Nothing else about the place was made up from it.
        val place = execution.assessment.profile.declaredPlace
        assertNull(place.countryName)
        assertNull(place.division)
        assertNull(place.subdivision)
        assertEquals(SettlementKind.UNKNOWN, place.settlement)

        val rural = answer("SETTLEMENT_KIND", "RURAL", execution.assessment).assessment.profile.declaredPlace
        assertEquals(SettlementKind.RURAL, rural.settlement)
        assertEquals(GeographicSetting.RAINFOREST, rural.setting)
    }

    @Test
    fun recordingTheKindOfLandKeepsThePlaceTheOwnerPicked() {
        val picked = assessment(BuildingProfile(storeys = 1).withPlace(cusco))

        val profile = answer("GEOGRAPHIC_SETTING", "HIGHLANDS", picked).assessment.profile

        assertEquals(cusco.copy(setting = GeographicSetting.HIGHLANDS), profile.declaredPlace)
        assertEquals("Peru", profile.country)
        assertEquals("Cusco", profile.region)
        assertEquals(1, profile.storeys)
    }

    @Test
    fun theOwnerMayNotKnowTheKindOfLand() {
        val known = assessment(BuildingProfile().withPlace(cusco.copy(setting = GeographicSetting.HIGHLANDS)))

        val cleared = answer("GEOGRAPHIC_SETTING", "UNKNOWN", known).assessment.profile.declaredPlace

        assertEquals(GeographicSetting.UNKNOWN, cleared.setting)
        assertEquals("Cusco", cleared.division)
    }

    @Test
    fun aKindOfLandOutsideTheListOrAPlaceNameInItsPlaceIsRejected() {
        val state = assessment()
        assertRejected(ToolRejection.INVALID_VALUE, answer("GEOGRAPHIC_SETTING", "Cusco", state), state)
        assertRejected(ToolRejection.INVALID_VALUE, answer("GEOGRAPHIC_SETTING", "DESERT", state), state)
        assertRejected(ToolRejection.INVALID_VALUE, answer("SETTLEMENT_KIND", "SUBURB", state), state)
        assertRejected(ToolRejection.INVALID_VALUE, answer("SETTLEMENT_KIND", "YES", state), state)
        // There is no field for a department or a province: those are picked in the app.
        for (field in listOf("DIVISION", "SUBDIVISION", "PROVINCE", "DEPARTMENT", "PLACE", "LOCATION")) {
            assertRejected(ToolRejection.INVALID_VALUE, answer(field, "Anta", state), state)
        }
        assertTrue(ProfileField.entries.none { "DIVISION" in it.name || "PROVINCE" in it.name })
    }

    @Test
    fun aContextAnswerIsRecordedWhileItsQuestionIsAsked() {
        val timber = assessment(BuildingProfile(primaryMaterial = ConstructionMaterial.TIMBER))

        val execution = answer("TIMBER_TOUCHES_GROUND_OR_DECAYS", "YES", timber)

        assertIs<ToolOutcome.Accepted>(execution.outcome)
        assertEquals(ProfileField.TIMBER_TOUCHES_GROUND_OR_DECAYS, execution.changedProfileField)
        assertEquals(
            SiteContext(timberTouchesGroundOrDecays = Answer.YES),
            execution.assessment.profile.siteContext,
        )
        // The model recorded an answer; the finding comes from the rule, with the owner as its source.
        val finding =
            StructuralRuleEngine()
                .evaluate(execution.assessment)
                .findings
                .single { it.ruleId == "timber-ground-contact-or-decay" }
        assertFalse(VerdictLanguage.containsVerdict(finding.title + " " + finding.description))

        val no = answer("TIMBER_TOUCHES_GROUND_OR_DECAYS", "no", execution.assessment).assessment
        assertEquals(Answer.NO, no.profile.siteContext.timberTouchesGroundOrDecays)
        val unsure = answer("TIMBER_TOUCHES_GROUND_OR_DECAYS", "UNKNOWN", no).assessment
        assertEquals(SiteContext(), unsure.profile.siteContext)
    }

    @Test
    fun everyContextQuestionHasItsOwnField() {
        assertEquals(ContextQuestion.entries.toSet(), CONTEXT_FIELDS.values.toSet())
        assertEquals(ContextQuestion.entries.size, CONTEXT_FIELDS.size)
        for (question in ContextQuestion.entries) assertEquals(question, CONTEXT_FIELDS.getValue(fieldOf(question)))
    }

    @Test
    fun aContextAnswerToAQuestionThatIsNotAskedIsRejected() {
        val concreteOnTheCoast =
            assessment(
                BuildingProfile(primaryMaterial = ConstructionMaterial.REINFORCED_CONCRETE)
                    .withPlace(BuildingLocation(setting = GeographicSetting.COAST)),
            )

        for (field in listOf(
            "TIMBER_TOUCHES_GROUND_OR_DECAYS",
            "EARTHEN_WALL_BASE_GETS_WET",
            "HEAVY_ROOF_ON_EARTHEN_WALLS",
        )) {
            assertRejected(ToolRejection.INVALID_VALUE, answer(field, "YES", concreteOnTheCoast), concreteOnTheCoast)
        }
        assertIs<ToolOutcome.Accepted>(answer("RUST_NEAR_THE_SEA", "YES", concreteOnTheCoast).outcome)
        // With nothing declared only the question about water exists, so only it can be answered.
        val nothing = assessment()
        for (field in CONTEXT_FIELDS.keys - ProfileField.FLOODS_OR_IS_NEAR_WATER) {
            assertRejected(ToolRejection.INVALID_VALUE, answer(field.name, "YES", nothing), nothing)
        }
        val flooded = answer("FLOODS_OR_IS_NEAR_WATER", "YES", nothing)
        assertIs<ToolOutcome.Accepted>(flooded.outcome)
        assertEquals(Answer.YES, flooded.assessment.profile.siteContext.floodsOrIsNearWater)
    }

    @Test
    fun contextAnswersTakeOnlyYesNoOrUnknownAndOnlyFromTheOwner() {
        val adobe = assessment(BuildingProfile(primaryMaterial = ConstructionMaterial.ADOBE))

        assertRejected(ToolRejection.INVALID_VALUE, answer("EARTHEN_WALL_BASE_GETS_WET", "A LITTLE", adobe), adobe)
        assertRejected(ToolRejection.INVALID_VALUE, answer("HEAVY_ROOF_ON_EARTHEN_WALLS", "clay tiles", adobe), adobe)
        assertRejected(
            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
            answer("EARTHEN_WALL_BASE_GETS_WET", "YES", adobe, TurnScope.Interview(hasOwnerAnswer = false)),
            adobe,
        )
        assertRejected(
            ToolRejection.NOT_ALLOWED_IN_THIS_TURN,
            answer("GEOGRAPHIC_SETTING", "COAST", adobe, TurnScope.PhotoAnalysis("photo-1")),
            adobe,
        )
    }

    @Test
    fun theStatusListsWhatIsUnknownAboutThePlace() {
        val nothing = status(assessment())
        assertEquals("UNKNOWN", nothing.getValue("country").jsonPrimitive.content)
        assertEquals(
            listOf(
                "COUNTRY",
                "DEPARTMENT_OR_STATE",
                "GEOGRAPHIC_SETTING",
                "SETTLEMENT_KIND",
                "FLOODS_OR_IS_NEAR_WATER",
            ),
            nothing.names("still_unknown"),
        )
        // The question about water is asked of every building, whatever is known about it.
        assertEquals(1, nothing.getValue("context_questions").jsonArray.size)

        // A department in Peru without its province, on land the owner has not described yet.
        val partly = status(assessment(BuildingProfile().withPlace(cusco.copy(subdivision = null))))
        assertEquals(
            listOf("PROVINCE", "GEOGRAPHIC_SETTING", "SETTLEMENT_KIND", "FLOODS_OR_IS_NEAR_WATER"),
            partly.names("still_unknown"),
        )
        assertEquals("CHOSEN", partly.getValue("department_or_state").jsonPrimitive.content)
    }

    @Test
    fun theStatusListsTheContextQuestionsThatApplyWithTheirAnswers() {
        val profile =
            BuildingProfile(
                primaryMaterial = ConstructionMaterial.TIMBER,
                siteContext = SiteContext(floodsOrIsNearWater = Answer.YES),
            ).withPlace(
                cusco.copy(setting = GeographicSetting.RAINFOREST, settlement = SettlementKind.RURAL),
            )
        val state = assessment(profile)
        val whole = inspectionStatus(state)
        val place = whole.getValue("place").jsonObject

        assertEquals(
            "RAINFOREST",
            whole
                .getValue("profile")
                .jsonObject
                .getValue("GEOGRAPHIC_SETTING")
                .jsonPrimitive.content,
        )
        assertEquals(
            "RURAL",
            whole
                .getValue("profile")
                .jsonObject
                .getValue("SETTLEMENT_KIND")
                .jsonPrimitive.content,
        )
        assertEquals(listOf("TIMBER_TOUCHES_GROUND_OR_DECAYS"), place.names("still_unknown"))
        val questions = place.getValue("context_questions").jsonArray.map { it.jsonObject }
        assertEquals(
            listOf("FLOODS_OR_IS_NEAR_WATER" to "YES", "TIMBER_TOUCHES_GROUND_OR_DECAYS" to "UNKNOWN"),
            questions.map { it.getValue("field").jsonPrimitive.content to it.getValue("answer").jsonPrimitive.content },
        )
        assertEquals(
            ContextQuestion.FLOODING_OR_WATER_NEARBY.textIn(
                io.github.jerrycode777.structlens.core.domain.Language.ENGLISH,
            ),
            questions
                .first()
                .getValue("question")
                .jsonPrimitive.content,
        )
        // Every listed field is one the tool accepts for this building.
        for (question in questions) {
            val field = question.getValue("field").jsonPrimitive.content
            assertIs<ToolOutcome.Accepted>(answer(field, "NO", state).outcome, field)
        }
        // Still nothing of the rule engine in what the model reads.
        assertFalse("priority" in whole.toString().lowercase())
        assertFalse("finding" in whole.toString().lowercase())
    }

    @Test
    fun whatAnInterviewRecordedAboutThePlaceSurvivesALaterSave() {
        val before = assessment(BuildingProfile(primaryMaterial = ConstructionMaterial.TIMBER).withPlace(cusco))
        val turn =
            answer(
                "TIMBER_TOUCHES_GROUND_OR_DECAYS",
                "YES",
                answer("GEOGRAPHIC_SETTING", "RAINFOREST", before).assessment,
            ).assessment
        // Meanwhile the owner changed something else.
        val latest = before.copy(profile = before.profile.copy(storeys = 1))

        val merged = applyChanges(before, turn, latest)

        assertEquals(1, merged.profile.storeys)
        assertEquals(GeographicSetting.RAINFOREST, merged.profile.declaredPlace.setting)
        assertEquals("Anta", merged.profile.declaredPlace.subdivision)
        assertEquals(Answer.YES, merged.profile.siteContext.timberTouchesGroundOrDecays)
    }
}
