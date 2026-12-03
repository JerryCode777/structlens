package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.DrawingContent
import io.github.jerrycode777.structlens.core.domain.DrawingKind
import io.github.jerrycode777.structlens.core.domain.DrawingSheet
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.text
import kotlinx.serialization.Serializable

/** The sheets said to be structural, by the owner or, failing that, by an AI reading. */
internal fun BuildingAssessment.structuralSheets(): List<DrawingSheet> =
    drawings.filter { it.effectiveKind == DrawingKind.STRUCTURAL }

/**
 * Structural drawings that are said to exist but that this screening could not count on: none is
 * attached, or the ones attached could not be read.
 *
 * It is a finding about documents, not about the building. Drawings that are attached and readable
 * produce no finding at all: the report then lists them for the professional. Nothing here, or
 * anywhere else, compares the building with its drawings.
 */
object DrawingsNotSeenRule : AssessmentRule {
    override val id = "drawings-not-seen"

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val structural = assessment.structuralSheets()
        if (structural.any { it.isReadable }) return emptyList()
        val declared = assessment.profile.hasStructuralDrawings == Answer.YES
        if (structural.isEmpty() && !declared) return emptyList()
        val unreadable = structural.isNotEmpty()
        return listOf(
            AssessmentFinding(
                id = id,
                ruleId = id,
                title =
                    if (unreadable) {
                        language.text(
                            english = "The attached structural drawings could not be read",
                            spanish = "Los planos estructurales adjuntos no se pudieron leer",
                        )
                    } else {
                        language.text(
                            english = "Structural drawings declared but not attached",
                            spanish = "Planos estructurales declarados pero no adjuntos",
                        )
                    },
                description =
                    if (unreadable) {
                        language.text(
                            english =
                                "${structural.size} sheet(s) of structural drawings are attached, and the AI " +
                                    "reading found none of them readable in the image.",
                            spanish =
                                "Hay ${structural.size} lámina(s) de planos estructurales adjuntas, y la lectura " +
                                    "de IA no encontró ninguna legible en la imagen.",
                        )
                    } else {
                        language.text(
                            english =
                                "The owner declares that structural drawings exist. No sheet of structural " +
                                    "drawings is attached, so this screening did not see them.",
                            spanish =
                                "El propietario declara que existen planos estructurales. No hay ninguna lámina " +
                                    "de planos estructurales adjunta, así que esta evaluación no los vio.",
                        )
                    },
                priority = InspectionPriority.INSUFFICIENT_INFORMATION,
                element = ElementType.WHOLE_BUILDING,
                sources =
                    setOfNotNull(
                        InformationSource.OWNER_DECLARED.takeIf {
                            declared ||
                                structural.any { it.kind == DrawingKind.STRUCTURAL }
                        },
                        InformationSource.AI_VISUAL_ANALYSIS.takeIf { unreadable },
                        InformationSource.RULE_ENGINE,
                    ),
                technicalBasis =
                    language.text(
                        english =
                            "Structural drawings tell a professional what was meant to be built: where the " +
                                "columns, walls and foundations are and how they were detailed. That is " +
                                "something photographs cannot show. Drawings help only if the professional " +
                                "can actually read them.",
                        spanish =
                            "Los planos estructurales le dicen a un profesional qué se quiso construir: dónde " +
                                "están las columnas, los muros y la cimentación y cómo se detallaron. Eso no " +
                                "lo pueden mostrar las fotografías. Los planos solo ayudan si el profesional " +
                                "puede leerlos de verdad.",
                    ),
                hypotheses =
                    language.text(
                        english =
                            listOf(
                                "The drawings may exist on paper and simply not have been photographed yet.",
                                "The drawings may be of another kind, such as architectural ones.",
                                "The building may differ from its drawings, as often happens after changes.",
                            ),
                        spanish =
                            listOf(
                                "Los planos pueden existir en papel y simplemente no haberse fotografiado todavía.",
                                "Los planos pueden ser de otro tipo, por ejemplo de arquitectura.",
                                "El edificio puede diferir de sus planos, como suele pasar después de cambios.",
                            ),
                    ),
                limitations = listOf(DRAWINGS_LIMITATION[language]),
                missingInformation =
                    listOf(
                        language.text(
                            english = "Readable images of the structural drawings.",
                            spanish = "Imágenes legibles de los planos estructurales.",
                        ),
                    ),
                recommendedVerification =
                    language.text(
                        english =
                            "Photograph each sheet of the structural drawings flat, in good light and whole, " +
                                "and give the drawings themselves to the professional who reviews the building.",
                        spanish =
                            "Fotografíe cada lámina de los planos estructurales extendida, con buena luz y " +
                                "completa, y entregue los planos mismos al profesional que revise el edificio.",
                    ),
            ),
        )
    }
}

internal val DRAWINGS_LIMITATION =
    Localized(
        english =
            "StructLens does not read what the drawings say and does not compare the building with them. A " +
                "building often differs from its drawings.",
        spanish =
            "StructLens no lee lo que dicen los planos ni compara el edificio con ellos. Un edificio suele " +
                "diferir de sus planos.",
    )

/** One sheet of drawings as a report lists it: what it is, who said so, and what an AI reading saw on it. */
@Serializable
data class ReportDrawing(
    val kind: DrawingKind,
    /** Who said what kind of sheet it is, or null when nobody has. */
    val kindSource: InformationSource?,
    /** True or false when an AI reading said so; null when no reading was made. */
    val isLegible: Boolean?,
    /** What an AI reading saw on the sheet. Always AI visual analysis. */
    val shows: Set<DrawingContent>,
    /** The owner's own note about the sheet. */
    val note: String?,
)

internal fun BuildingAssessment.reportDrawings(): List<ReportDrawing> =
    drawings.map { sheet ->
        ReportDrawing(
            kind = sheet.effectiveKind,
            kindSource = sheet.kindSource,
            isLegible = sheet.reading?.isLegible,
            shows = sheet.reading?.shows.orEmpty(),
            note = DrawingSheet.noteOf(sheet.note),
        )
    }

/**
 * What a report says about the attached drawings as a whole, or null when none is attached. It
 * states what is available to a professional and that nothing was checked against it.
 */
internal fun BuildingAssessment.drawingsNote(language: Language): String? {
    if (drawings.isEmpty()) return null
    val readable = structuralSheets().count { it.isReadable }
    val available =
        if (readable > 0) {
            language.text(
                english =
                    "$readable sheet(s) of structural drawings are attached and are available to the " +
                        "professional who reviews the building.",
                spanish =
                    "Hay $readable lámina(s) de planos estructurales adjuntas, disponibles para el profesional " +
                        "que revise el edificio.",
            )
        } else {
            language.text(
                english = "No readable sheet of structural drawings is among the ${drawings.size} attached.",
                spanish = "Entre las ${drawings.size} láminas adjuntas no hay ninguna de planos estructurales legible.",
            )
        }
    return "$available ${DRAWINGS_LIMITATION[language]}"
}
