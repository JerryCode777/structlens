package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class InspectionPlanMaterialsTest {
    private val ownWords = setOf(ElementType.COLUMN, ElementType.BEAM, ElementType.WALL, ElementType.JOINT)

    private fun planFor(
        material: ConstructionMaterial,
        language: Language = Language.ENGLISH,
    ) = inspectionPlanFor(
        BuildingAssessment(id = "a1", title = "Test", profile = BuildingProfile(primaryMaterial = material)),
        language,
    )

    private fun InspectionPlan.textOf(subject: ElementType): String =
        requests.single { it.subject == subject }.let { "${it.purpose} ${it.guidance}" }

    private fun InspectionPlan.allText(): String =
        requests.joinToString(" ") { "${it.purpose} ${it.guidance}" }.lowercase()

    @Test
    fun timberAndSteelAreAskedForTheSamePartsAsAnyFramedBuilding() {
        val framed = planFor(ConstructionMaterial.REINFORCED_CONCRETE).requests.map { it.subject }

        assertEquals(framed, planFor(ConstructionMaterial.TIMBER).requests.map { it.subject })
        assertEquals(framed, planFor(ConstructionMaterial.STEEL).requests.map { it.subject })
    }

    @Test
    fun aTimberPlanTalksAboutPostsConnectionsAndTheRoofAndNotAboutMasonryOrConcrete() {
        val plan = planFor(ConstructionMaterial.TIMBER)

        assertTrue("base" in plan.textOf(ElementType.COLUMN) && "ground" in plan.textOf(ElementType.COLUMN))
        assertTrue("post" in plan.textOf(ElementType.COLUMN))
        assertTrue("roof" in plan.textOf(ElementType.BEAM))
        assertTrue("connections" in plan.textOf(ElementType.JOINT))
        assertTrue("brace" in plan.textOf(ElementType.WALL))
        for (word in listOf("masonry", "brick", "concrete", "exposed steel", "confined")) {
            assertFalse(word in plan.allText(), "a timber plan mentions $word")
        }
    }

    @Test
    fun aTimberPlanInSpanishHasItsOwnWordsToo() {
        val plan = planFor(ConstructionMaterial.TIMBER, Language.SPANISH)

        assertTrue("poste" in plan.textOf(ElementType.COLUMN))
        assertTrue("techo" in plan.textOf(ElementType.BEAM))
        assertTrue("uniones" in plan.textOf(ElementType.JOINT))
        for (word in listOf("albañilería", "ladrillo", "concreto", "acero expuesto")) {
            assertFalse(word in plan.allText(), "a timber plan mentions $word")
        }
    }

    @Test
    fun aSteelPlanTalksAboutBoltsWeldsAndRustAndNotAboutMasonryOrConcrete() {
        val plan = planFor(ConstructionMaterial.STEEL)

        assertTrue("bolts" in plan.textOf(ElementType.COLUMN))
        assertTrue("rust" in plan.textOf(ElementType.BEAM))
        assertTrue("weld" in plan.textOf(ElementType.JOINT))
        assertTrue("brace" in plan.textOf(ElementType.WALL))
        for (word in listOf("masonry", "brick", "concrete", "confined")) {
            assertFalse(word in plan.allText(), "a steel plan mentions $word")
        }
        val spanish = planFor(ConstructionMaterial.STEEL, Language.SPANISH)
        assertTrue("pernos" in spanish.textOf(ElementType.COLUMN))
        assertFalse("albañilería" in spanish.allText() || "concreto" in spanish.allText())
    }

    @Test
    fun onlyTheStructuralPartsAreRewordedAndEveryRequestStillSaysWhereToStand() {
        val general = planFor(ConstructionMaterial.UNKNOWN)
        for (material in listOf(ConstructionMaterial.TIMBER, ConstructionMaterial.STEEL)) {
            val plan = planFor(material)
            for (request in plan.requests) {
                val generalRequest = general.requests.single { it.subject == request.subject }
                if (request.subject in ownWords) {
                    assertNotEquals(generalRequest.purpose, request.purpose, "$material ${request.subject}")
                } else {
                    assertEquals(generalRequest, request, "$material ${request.subject}")
                }
                assertTrue(request.guidance.startsWith("Take it from a safe, accessible place"), request.guidance)
                assertFalse(request.purpose.any { it.isDigit() } || request.guidance.any { it.isDigit() })
            }
        }
    }

    @Test
    fun theOtherMaterialsKeepTheirPlan() {
        val general = planFor(ConstructionMaterial.UNKNOWN)

        assertEquals(general, planFor(ConstructionMaterial.REINFORCED_CONCRETE))
        assertEquals(general, planFor(ConstructionMaterial.CONFINED_MASONRY))
        for (material in listOf(ConstructionMaterial.ADOBE, ConstructionMaterial.UNREINFORCED_MASONRY)) {
            val subjects = planFor(material).requests.map { it.subject }
            assertFalse(ElementType.COLUMN in subjects || ElementType.BEAM in subjects || ElementType.JOINT in subjects)
            assertTrue("the walls carry the weight" in planFor(material).textOf(ElementType.WALL))
        }
    }
}
