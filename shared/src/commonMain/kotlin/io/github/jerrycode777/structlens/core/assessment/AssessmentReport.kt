package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.BuildingUse
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable

/** One thing to do next. Findings that recommend the same verification share a single action. */
@Serializable
data class ReportAction(
    val priority: InspectionPriority,
    val action: String,
    val findingIds: List<String>,
)

/**
 * A printable summary of a screening. It only rearranges what the rule engine produced: it adds no
 * judgement of its own, no score and no statement about safety.
 */
@Serializable
data class AssessmentReport(
    val assessmentId: String,
    val title: String,
    /** True for synthetic demo cases; a report of demo data must be labelled as such. */
    val isDemo: Boolean,
    val overallPriority: InspectionPriority,
    val requiresSafetyInterrupt: Boolean,
    /** Number of findings per priority, most urgent first. Priorities without findings are present with 0. */
    val findingCounts: Map<InspectionPriority, Int>,
    /** Next steps, most urgent first. */
    val actions: List<ReportAction>,
    /** Everything that is still not known: unanswered profile questions first, then what findings miss. */
    val unknowns: List<String>,
    /** What this screening cannot tell. Never empty. */
    val limitations: List<String>,
    /**
     * "Region, Country" as declared, or null. Only text that reads as a place name gets here, so a
     * blank value or a sentence stored in those fields is never printed in a report.
     */
    val location: String? = null,
    /** The attached sheets of drawings, in the order they were added. Empty when none is attached. */
    val drawings: List<ReportDrawing> = emptyList(),
    /** What is available to a professional among [drawings], and that nothing was checked against it. */
    val drawingsNote: String? = null,
    /**
     * The "Location and context" block: the place, the kind of land and what the owner answered
     * about the conditions there. Null only in reports built before the block existed.
     */
    val locationContext: LocationContext? = null,
    /**
     * What a model asked about the owner's drawing, what the owner replied and the lengths they
     * declared. Null when the confirmed plan came with neither, or there is no confirmed plan.
     */
    val planDeclarations: PlanDeclarations? = null,
)

/**
 * Builds the report for [assessment] from the [result] the rule engine produced for it. Pure and deterministic.
 *
 * [language] is the language of the report's own sentences and should be the one [result] was
 * evaluated in, because the findings' text is taken from [result] as it is. [regionalStrategies] are
 * the ones whose seismic zone tables the location block may consult.
 */
fun buildAssessmentReport(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    language: Language = Language.ENGLISH,
    regionalStrategies: List<RegionalAssessmentStrategy> = RegionalStrategies.all,
): AssessmentReport {
    val findings = result.findings
    val actions =
        findings
            .groupBy { it.recommendedVerification }
            .map { (action, sameAction) ->
                ReportAction(
                    priority = sameAction.minOf { it.priority },
                    action = action,
                    findingIds = sameAction.map { it.id },
                )
            }.sortedBy { it.priority }
    return AssessmentReport(
        assessmentId = assessment.id,
        title = assessment.title,
        isDemo = assessment.isDemo,
        overallPriority = result.overallPriority,
        requiresSafetyInterrupt = result.requiresSafetyInterrupt,
        findingCounts =
            InspectionPriority.entries
                .filter { it != InspectionPriority.NO_CONCERNING_INDICATORS }
                .associateWith { priority -> findings.count { it.priority == priority } },
        actions = actions,
        unknowns =
            (
                assessment.profile.unknownFacts(language) +
                    assessment.profile.unknownContext(language) +
                    planUnknowns(assessment, language) +
                    findings.flatMap { it.missingInformation }
            ).distinct(),
        limitations =
            (
                listOfNotNull(
                    SCREENING_LIMITATION[language],
                    NO_FINDING_LIMITATION[language],
                    DEMO_LIMITATION[language].takeIf { assessment.isDemo },
                ) +
                    findings.flatMap { it.limitations }
            ).distinct(),
        location = assessment.profile.location,
        drawings = assessment.reportDrawings(),
        drawingsNote = assessment.drawingsNote(language),
        locationContext = locationContextFor(assessment.profile, language, regionalStrategies),
        planDeclarations = planDeclarationsFor(assessment, language),
    )
}

internal val SCREENING_LIMITATION =
    Localized(
        english =
            "This is a preliminary screening based on photographs and the owner's answers. It is not an " +
                "inspection, it does not certify that the building is safe or unsafe, and it does not replace " +
                "an on-site evaluation by a qualified structural engineer.",
        spanish =
            "Esta es una evaluación preliminar basada en fotografías y en las respuestas del propietario. " +
                "No es una inspección, no certifica que el edificio sea seguro ni inseguro, y no reemplaza " +
                "una evaluación en el lugar hecha por un ingeniero estructural calificado.",
    )

internal val NO_FINDING_LIMITATION =
    Localized(
        english =
            "The absence of a finding does not mean the absence of a problem: only what was photographed and " +
                "declared could be screened.",
        spanish =
            "Que no haya un hallazgo no significa que no haya un problema: solo se pudo revisar lo que se " +
                "fotografió y se declaró.",
    )

internal val DEMO_LIMITATION =
    Localized(
        english =
            "This report is built from synthetic demo data. It does not describe a real building or a live " +
                "AI analysis.",
        spanish =
            "Este informe está hecho con datos sintéticos de demostración. No describe un edificio real ni " +
                "un análisis de IA en vivo.",
    )

private fun BuildingProfile.unknownFacts(language: Language): List<String> =
    listOfNotNull(
        language
            .text(
                english = "Location of the building (country and region).",
                spanish = "Ubicación del edificio (país y región).",
            ).takeIf { countryName == null || regionName == null },
        language
            .text(english = "Number of storeys.", spanish = "Número de pisos.")
            .takeIf { storeys == null },
        language
            .text(english = "Approximate age of the building.", spanish = "Antigüedad aproximada del edificio.")
            .takeIf { approximateAgeYears == null },
        language
            .text(english = "Primary construction material.", spanish = "Material principal de construcción.")
            .takeIf { primaryMaterial == ConstructionMaterial.UNKNOWN },
        language
            .text(english = "Use of the building.", spanish = "Uso del edificio.")
            .takeIf { use == BuildingUse.UNKNOWN },
        language
            .text(
                english = "Whether storeys were added after the original construction.",
                spanish = "Si se agregaron pisos después de la construcción original.",
            ).takeIf { hasVerticalExpansion == Answer.UNKNOWN },
        language
            .text(
                english = "Whether an engineer assessed the added storeys.",
                spanish = "Si un ingeniero evaluó los pisos agregados.",
            ).takeIf { hasVerticalExpansion != Answer.NO && expansionAssessedByEngineer == Answer.UNKNOWN },
        language
            .text(english = "Whether structural drawings exist.", spanish = "Si existen planos estructurales.")
            .takeIf { hasStructuralDrawings == Answer.UNKNOWN },
        language
            .text(
                english = "Whether the building was built with professional supervision.",
                spanish = "Si el edificio se construyó con supervisión profesional.",
            ).takeIf { builtWithProfessionalSupervision == Answer.UNKNOWN },
        language
            .text(
                english = "Whether any information about the foundation is available.",
                spanish = "Si hay alguna información disponible sobre la cimentación.",
            ).takeIf { hasFoundationInformation == Answer.UNKNOWN },
        language
            .text(
                english = "Whether any damage is new or growing.",
                spanish = "Si algún daño es nuevo o está creciendo.",
            ).takeIf { history.damageNewOrGrowing == Answer.UNKNOWN },
        language
            .text(
                english = "Whether a wall, a column or a support was removed, or an opening made later.",
                spanish = "Si se quitó un muro, una columna o un apoyo, o si se abrió un vano después.",
            ).takeIf { history.supportRemovedOrOpened == Answer.UNKNOWN },
        language
            .text(
                english = "Whether the building is on a slope, at the edge of a cut or on filled ground.",
                spanish = "Si el edificio está en una ladera, al borde de un corte del terreno o sobre relleno.",
            ).takeIf { history.onSlopeCutOrFill == Answer.UNKNOWN },
        language
            .text(
                english = "Whether there is a recent excavation or lost ground next to the building.",
                spanish = "Si hay una excavación reciente o terreno perdido al lado del edificio.",
            ).takeIf { history.excavationOrLostGroundBeside == Answer.UNKNOWN },
        language
            .text(
                english = "Whether something heavy was added or a floor is now used for storage.",
                spanish = "Si se agregó algo pesado o si algún piso se usa ahora como depósito.",
            ).takeIf { history.heavyLoadAdded == Answer.UNKNOWN },
        language
            .text(
                english = "Whether the ground floor is mostly open, such as a shop or a garage.",
                spanish = "Si el primer piso es mayormente abierto, como una tienda o una cochera.",
            ).takeIf { hasOpenGroundFloor == Answer.UNKNOWN },
    )
