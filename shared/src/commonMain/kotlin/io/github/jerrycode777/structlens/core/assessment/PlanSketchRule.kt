package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InformationSource
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.PlanProposer
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.roundToInt

/**
 * Four things worth a professional's look that can be read from the plan the owner drew: a plan
 * with a large inward corner, far fewer walls in one direction than in the other, walls gathered on
 * one side, and a side of the outline that is mostly without wall.
 *
 * The plan is the one the owner confirmed from a freehand drawing when there is one, and otherwise
 * the grid sketch. Both are reduced to the same [PlanMeasures], counts and shares that do not depend
 * on how large the plan was drawn, and the rule looks only at those: the same shape gives the same
 * findings whichever way it was drawn.
 *
 * The thresholds below are StructLens's own screening heuristics. They are round numbers chosen to
 * catch only clear cases; they are not taken from any building code, they have not been validated
 * by structural engineers, and passing them means nothing: when no finding is produced the rule is
 * silent, it does not call the plan regular. A sketch with nothing drawn, or one drawn in several
 * separate pieces, produces no finding.
 */
object PlanSketchRule : AssessmentRule {
    override val id = "plan-sketch"

    /** A missing part counts when it takes at least this share of the plan in both directions. */
    const val NOTCH_SHARE = 0.25

    /** The walls are far fewer in one direction when it has less than this share of the other's length. */
    const val WALL_BALANCE = 0.5

    /** Walls are gathered on one side when their average position is this share of the plan off its middle. */
    const val WALL_OFFSET = 0.2

    /** A side is mostly open when at least this share of its outline has no wall. */
    const val OPEN_SIDE_SHARE = 0.5

    const val INWARD_CORNERS_ID = "plan-sketch:inward-corners"
    const val WALL_BALANCE_ID = "plan-sketch:wall-balance"
    const val WALL_POSITION_ID = "plan-sketch:wall-position"
    const val OPEN_SIDE_ID = "plan-sketch:open-side"

    private const val TOLERANCE = 1e-9

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val plan = planFactsOf(assessment, language) ?: return emptyList()
        return listOfNotNull(
            inwardCorners(plan, language),
            wallBalance(plan, language),
            wallPosition(plan, language),
            openSide(plan, language),
        )
    }

    private fun inwardCorners(
        plan: PlanFacts,
        language: Language,
    ): AssessmentFinding? {
        val measures = plan.measures
        val index =
            measures.missingParts
                .indexOfFirst { it.widthShare >= NOTCH_SHARE - TOLERANCE && it.depthShare >= NOTCH_SHARE - TOLERANCE }
                .takeIf { it >= 0 } ?: return null
        val part = measures.missingParts[index]
        val widthShare = percent(part.widthShare)
        val depthShare = percent(part.depthShare)
        // A grid sketch also knows the size of the part, in squares or metres; a freehand plan is not to scale.
        val size =
            plan.grid?.let { reading ->
                val notch = reading.notches[index]
                val width = PlanLength(notch.columns, reading.unit?.let { notch.columns * it }).worded(language)
                val depth = PlanLength(notch.rows, reading.unit?.let { notch.rows * it }).worded(language)
                language.text(
                    english = "A part measuring $width along the front by $depth from front to back is missing",
                    spanish =
                        "A su contorno le falta una parte de $width a lo largo del frente por $depth de frente a fondo",
                )
            }
        return finding(
            id = INWARD_CORNERS_ID,
            plan = plan,
            language = language,
            title =
                language.text(
                    english = "Plan with inward corners, as drawn",
                    spanish = "Planta con esquinas entrantes, según el croquis",
                ),
            description =
                language.text(
                    english =
                        "The plan the owner drew is not a full rectangle. " +
                            "${size ?: "A part is missing"} from its outline: $widthShare% of " +
                            "the width and $depthShare% of the depth of the plan. The outline has " +
                            "${measures.inwardCorners} inward corner(s).",
                    spanish =
                        "La planta que dibujó el propietario no es un rectángulo completo. " +
                            "${size ?: "A su contorno le falta una parte"}: " +
                            "$widthShare % del ancho y $depthShare % del fondo de la planta. El contorno tiene " +
                            "${measures.inwardCorners} esquina(s) entrante(s).",
                ),
            technicalBasis =
                language.text(
                    english =
                        "When a building is shaken, the parts on either side of an inward corner tend to move " +
                            "differently, and the corner where they meet is pulled and pushed between them. " +
                            "How much this matters depends on how the floors and walls tie the parts together, " +
                            "which a drawing does not show. StructLens points this out when the missing part " +
                            "takes at least a quarter of the plan in both directions. That figure is this " +
                            "app's own screening threshold, not a limit taken from a building code.",
                    spanish =
                        "Cuando un edificio se sacude, las partes a cada lado de una esquina entrante tienden a " +
                            "moverse de forma distinta, y la esquina donde se unen queda tironeada entre " +
                            "ellas. Cuánto importa depende de cómo los pisos y los muros amarran las partes " +
                            "entre sí, algo que un dibujo no muestra. StructLens lo señala cuando la parte que " +
                            "falta ocupa al menos una cuarta parte de la planta en ambas direcciones. Esa " +
                            "cifra es un umbral de revisión propio de esta aplicación, no un límite tomado " +
                            "de una norma de construcción.",
                ),
            hypotheses =
                language.text(
                    english =
                        listOf(
                            "The floors and walls may tie the parts of the plan together well.",
                            "Movement may concentrate at the inward corner.",
                            "The parts may be separated by a joint and behave as independent buildings.",
                        ),
                    spanish =
                        listOf(
                            "Los pisos y los muros pueden amarrar bien las partes de la planta.",
                            "El movimiento puede concentrarse en la esquina entrante.",
                            "Las partes pueden estar separadas por una junta y comportarse como edificios " +
                                "independientes.",
                        ),
                ),
        )
    }

    private fun wallBalance(
        plan: PlanFacts,
        language: Language,
    ): AssessmentFinding? {
        val balance = plan.measures.wallBalance?.takeIf { it < WALL_BALANCE - TOLERANCE } ?: return null
        val share = percent(balance)
        // A grid sketch can say how much wall there is each way; a freehand plan only which way has less.
        val amounts =
            plan.grid?.let { reading ->
                val along = reading.wallsAlongFront.worded(language)
                val across = reading.wallsFrontToBack.worded(language)
                language.text(
                    english = "The sketch has $along of wall along the front and $across of wall from front to back.",
                    spanish =
                        "El croquis tiene $along de muro a lo largo del frente y $across de muro de frente a fondo.",
                )
            } ?: if (plan.measures.lessWallAlongFront == true) {
                language.text(
                    english = "The plan has less wall along the front than from front to back.",
                    spanish = "La planta tiene menos muro a lo largo del frente que de frente a fondo.",
                )
            } else {
                language.text(
                    english = "The plan has less wall from front to back than along the front.",
                    spanish = "La planta tiene menos muro de frente a fondo que a lo largo del frente.",
                )
            }
        return finding(
            id = WALL_BALANCE_ID,
            plan = plan,
            language = language,
            title =
                language.text(
                    english = "Far fewer walls in one direction, as drawn",
                    spanish = "Muchos menos muros en una dirección, según el croquis",
                ),
            description =
                language.text(
                    english = "$amounts The direction with less has $share% of the length of the other.",
                    spanish = "$amounts La dirección con menos tiene $share % de la longitud de la otra.",
                ),
            technicalBasis =
                language.text(
                    english =
                        "A wall resists sideways movement mainly along its own length. A building with many " +
                            "walls in one direction and few in the other has less to resist movement in the " +
                            "direction with few. Whether what is there is enough depends on the material, " +
                            "thickness, openings and connections of the walls, and on columns and beams, none " +
                            "of which the sketch shows. StructLens points this out when one direction has " +
                            "less than half the wall length of the other. That figure is this app's own " +
                            "screening threshold, not a limit taken from a building code.",
                    spanish =
                        "Un muro resiste el movimiento lateral sobre todo a lo largo de su propia longitud. Un " +
                            "edificio con muchos muros en una dirección y pocos en la otra tiene menos con " +
                            "qué resistir el movimiento en la dirección con pocos. Si lo que hay alcanza " +
                            "depende del material, el espesor, los vanos y las uniones de los muros, y de las " +
                            "columnas y vigas, nada de lo cual muestra el croquis. StructLens lo señala cuando " +
                            "una dirección tiene menos de la mitad de la longitud de muro de la otra. Esa " +
                            "cifra es un umbral de revisión propio de esta aplicación, no un límite tomado " +
                            "de una norma de construcción.",
                ),
            hypotheses =
                language.text(
                    english =
                        listOf(
                            "The direction with fewer walls may have columns and beams that the sketch does not show.",
                            "Some of the walls drawn may be light partitions that do not brace the building.",
                            "The building may have less to resist sideways movement in the direction with fewer walls.",
                        ),
                    spanish =
                        listOf(
                            "La dirección con menos muros puede tener columnas y vigas que el croquis no muestra.",
                            "Algunos de los muros dibujados pueden ser tabiques livianos que no arriostran el " +
                                "edificio.",
                            "El edificio puede tener menos con qué resistir el movimiento lateral en la dirección " +
                                "con menos muros.",
                        ),
                ),
        )
    }

    private fun wallPosition(
        plan: PlanFacts,
        language: Language,
    ): AssessmentFinding? {
        val along = plan.measures.offsetOfWallsAlongFront?.takeIf { it >= WALL_OFFSET - TOLERANCE }
        val across = plan.measures.offsetOfWallsFrontToBack?.takeIf { it >= WALL_OFFSET - TOLERANCE }
        if (along == null && across == null) return null
        val sentences =
            listOfNotNull(
                along?.let {
                    language.text(
                        english =
                            "The walls that run along the front sit, on average, ${percent(it)}% of the plan's " +
                                "depth away from its middle.",
                        spanish =
                            "Los muros que van a lo largo del frente están, en promedio, a ${percent(it)} % del " +
                                "fondo de la planta respecto de su centro.",
                    )
                },
                across?.let {
                    language.text(
                        english =
                            "The walls that run from front to back sit, on average, ${percent(it)}% of the " +
                                "plan's width away from its middle.",
                        spanish =
                            "Los muros que van de frente a fondo están, en promedio, a ${percent(it)} % del " +
                                "ancho de la planta respecto de su centro.",
                    )
                },
            )
        return finding(
            id = WALL_POSITION_ID,
            plan = plan,
            language = language,
            title =
                language.text(
                    english = "Walls gathered on one side, as drawn",
                    spanish = "Muros concentrados en un lado, según el croquis",
                ),
            description = sentences.joinToString(" "),
            technicalBasis =
                language.text(
                    english =
                        "When most of the walls in one direction are on one side of the plan, as when a side " +
                            "is left open for a shop front or a garage, a building that is shaken tends to " +
                            "turn around the side with the walls, and the open side moves more. The sketch " +
                            "counts every wall segment the same, whatever its material or thickness. " +
                            "StructLens points this out when the average position of the walls is at least a " +
                            "fifth of the plan away from its middle. That figure is this app's own screening " +
                            "threshold, not a limit taken from a building code.",
                    spanish =
                        "Cuando la mayoría de los muros de una dirección está en un lado de la planta, como " +
                            "cuando un lado se deja abierto para una tienda o una cochera, un edificio que se " +
                            "sacude tiende a girar alrededor del lado con muros, y el lado abierto se mueve " +
                            "más. El croquis cuenta igual cada tramo de muro, sea cual sea su material o " +
                            "espesor. StructLens lo señala cuando la posición promedio de los muros está al " +
                            "menos a una quinta parte de la planta respecto de su centro. Esa cifra es un " +
                            "umbral de revisión propio de esta aplicación, no un límite tomado de una norma " +
                            "de construcción.",
                ),
            hypotheses =
                language.text(
                    english =
                        listOf(
                            "The side with few walls may have columns and beams that the sketch does not show.",
                            "The building may tend to twist when it is shaken, with the open side moving more.",
                            "Walls that were not drawn may balance the plan.",
                        ),
                    spanish =
                        listOf(
                            "El lado con pocos muros puede tener columnas y vigas que el croquis no muestra.",
                            "El edificio puede tender a torcerse al sacudirse, y el lado abierto moverse más.",
                            "Muros que no se dibujaron pueden equilibrar la planta.",
                        ),
                ),
        )
    }

    private fun openSide(
        plan: PlanFacts,
        language: Language,
    ): AssessmentFinding? {
        val open =
            PlanFacing.entries.mapNotNull { facing ->
                plan.measures.openShare[facing]
                    ?.takeIf { it >= OPEN_SIDE_SHARE - TOLERANCE }
                    ?.let { facing to it }
            }
        if (open.isEmpty()) return null
        val sentences =
            open.map { (facing, share) ->
                language.text(
                    english = "On ${facing.named(Language.ENGLISH)}, ${percent(share)}% of the outline has no wall.",
                    spanish =
                        "En ${facing.named(Language.SPANISH)}, el ${percent(share)} % del contorno no tiene muro.",
                )
            }
        return finding(
            id = OPEN_SIDE_ID,
            plan = plan,
            language = language,
            title =
                language.text(
                    english = "A side that is mostly open, as drawn",
                    spanish = "Un lado mayormente abierto, según el croquis",
                ),
            description = sentences.joinToString(" "),
            technicalBasis =
                language.text(
                    english =
                        "A side of a building with little wall has less to resist sideways movement along " +
                            "that side, as with a shop front, a garage door or a row of wide windows. " +
                            "Whether columns and beams frame the opening, and whether wall continues below " +
                            "or above it, cannot be read from a plan. StructLens points this out when at " +
                            "least half of a side of the outline has no wall. That figure is this app's own " +
                            "screening threshold, not a limit taken from a building code.",
                    spanish =
                        "Un lado de un edificio con poco muro tiene menos con qué resistir el movimiento " +
                            "lateral a lo largo de ese lado, como en el frente de una tienda, una puerta de " +
                            "cochera o una fila de ventanas anchas. Si hay columnas y vigas que enmarcan el " +
                            "vano, y si el muro continúa debajo o encima de él, no se puede leer en una " +
                            "planta. StructLens lo señala cuando al menos la mitad de un lado del contorno " +
                            "no tiene muro. Esa cifra es un umbral de revisión propio de esta aplicación, no " +
                            "un límite tomado de una norma de construcción.",
                ),
            hypotheses =
                language.text(
                    english =
                        listOf(
                            "Columns and beams that the plan does not show may frame the open side.",
                            "Wall may continue below or above the openings, or may simply not have been drawn.",
                            "The building may have less to resist sideways movement on that side and tend to twist.",
                        ),
                    spanish =
                        listOf(
                            "Columnas y vigas que la planta no muestra pueden enmarcar el lado abierto.",
                            "El muro puede continuar debajo o encima de los vanos, o simplemente no haberse dibujado.",
                            "El edificio puede tener menos con qué resistir el movimiento lateral en ese lado y " +
                                "tender a torcerse.",
                        ),
                ),
        )
    }

    private fun PlanFacing.named(language: Language): String =
        when (this) {
            PlanFacing.FRONT -> language.text(english = "the front", spanish = "el frente")
            PlanFacing.BACK -> language.text(english = "the back", spanish = "el fondo")
            PlanFacing.LEFT -> language.text(english = "the left side", spanish = "el lado izquierdo")
            PlanFacing.RIGHT -> language.text(english = "the right side", spanish = "el lado derecho")
        }

    private fun finding(
        id: String,
        plan: PlanFacts,
        language: Language,
        title: String,
        description: String,
        technicalBasis: String,
        hypotheses: List<String>,
    ) = AssessmentFinding(
        id = id,
        ruleId = this.id,
        title = title,
        description = description,
        priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
        element = ElementType.WHOLE_BUILDING,
        sources = plan.sources,
        technicalBasis = technicalBasis,
        hypotheses = hypotheses,
        limitations = listOf(plan.limitation, ONE_STOREY_LIMITATION[language]),
        missingInformation = plan.unknowns,
        recommendedVerification = SKETCH_VERIFICATION[language],
    )

    private val PlanReading.unit: Double?
        get() = widthAlongFront.metres?.let { it / widthAlongFront.cells }

    private fun percent(share: Double): Int = (share * PERCENT).roundToInt()

    private const val PERCENT = 100
}

/** The plan the rule reads, reduced to what it needs, with what to say about where it came from. */
internal class PlanFacts(
    val measures: PlanMeasures,
    /** The reading of the grid sketch when the plan is one: it also knows sizes in squares or metres. */
    val grid: PlanReading?,
    val sources: Set<InformationSource>,
    val limitation: String,
    val unknowns: List<String>,
)

/**
 * The plan of [assessment] as the rule reads it: the confirmed freehand plan when there is a usable
 * one, otherwise the grid sketch; null when there is neither, or nothing to read in it.
 */
internal fun planFactsOf(
    assessment: BuildingAssessment,
    language: Language,
): PlanFacts? {
    val confirmed = assessment.confirmedPlan
    val read = confirmed?.let(::readConfirmedPlan)
    if (confirmed != null && read != null) {
        val byModel = confirmed.proposedBy == PlanProposer.AI_INFERENCE
        return PlanFacts(
            measures = read.measures,
            grid = null,
            // The drawing and its confirmation are the owner's; a model's reading of it is named as such.
            sources = if (byModel) DECLARED_SOURCES + InformationSource.AI_INFERENCE else DECLARED_SOURCES,
            limitation = drawnPlanLimitation(confirmed.proposedBy, language),
            unknowns = confirmedPlanUnknowns(read, language),
        )
    }
    val sketch = assessment.planSketch ?: return null
    val reading = readPlan(sketch)
    val measures = reading.measures() ?: return null
    return PlanFacts(
        measures = measures,
        grid = reading,
        sources = DECLARED_SOURCES,
        limitation = SKETCH_LIMITATION[language],
        unknowns = planSketchUnknowns(reading, language),
    )
}

private fun drawnPlanLimitation(
    proposedBy: PlanProposer,
    language: Language,
): String {
    val reader =
        when (proposedBy) {
            PlanProposer.AI_INFERENCE -> {
                language.text(
                    english = "An AI model read the drawing into an outline, walls and openings",
                    spanish = "Un modelo de IA leyó el dibujo como un contorno, muros y vanos",
                )
            }

            PlanProposer.LOCAL_TIDY -> {
                language.text(
                    english = "The app straightened the drawing into an outline, walls and openings, without any AI",
                    spanish = "La aplicación enderezó el dibujo como un contorno, muros y vanos, sin ninguna IA",
                )
            }

            PlanProposer.OWNER_EDIT -> {
                language.text(
                    english = "The owner corrected the outline, walls and openings read from the drawing",
                    spanish = "El propietario corrigió el contorno, los muros y los vanos leídos del dibujo",
                )
            }
        }
    return language.text(
        english =
            "The plan was drawn freehand by the owner, from memory. $reader, and the owner confirmed that " +
                "reading. It is not a survey: it is not drawn to scale, and walls have no thickness or material.",
        spanish =
            "La planta la dibujó el propietario a mano alzada, de memoria. $reader, y el propietario confirmó " +
                "esa lectura. No es un levantamiento: no está dibujada a escala, y los muros no tienen espesor ni " +
                "material.",
    )
}

/** What a confirmed plan still does not say. */
internal fun confirmedPlanUnknowns(
    read: ConfirmedPlanReading,
    language: Language,
): List<String> =
    listOfNotNull(
        language
            .text(
                english =
                    "Which side of the drawn plan faces the street: the bottom of the drawing was taken as " +
                        "the front.",
                spanish =
                    "Qué lado de la planta dibujada da a la calle: se tomó la parte de abajo del dibujo como " +
                        "el frente.",
            ).takeIf { !read.frontMarked },
        language
            .text(
                english = "Where the walls are: the drawn plan has an outline and no wall.",
                spanish = "Dónde están los muros: la planta dibujada tiene un contorno y ningún muro.",
            ).takeIf { !read.hasWalls },
        language
            .text(
                english = "Which sides of the drawn plan have walls on the outside: none is marked on its outline.",
                spanish =
                    "Qué lados de la planta dibujada tienen muros exteriores: no hay ninguno marcado en su " +
                        "contorno.",
            ).takeIf { read.hasWalls && !read.hasExteriorWalls },
    )

internal val SKETCH_LIMITATION =
    Localized(
        english =
            "The plan was drawn by the owner on a grid, from memory. It is not a survey: sizes are rounded to " +
                "whole squares, and walls have no thickness, material or openings.",
        spanish =
            "La planta la dibujó el propietario sobre una cuadrícula, de memoria. No es un levantamiento: las " +
                "medidas están redondeadas a cuadros enteros, y los muros no tienen espesor, material ni vanos.",
    )

private val ONE_STOREY_LIMITATION =
    Localized(
        english = "The sketch shows one storey only. Other storeys may have a different outline and different walls.",
        spanish = "El croquis muestra un solo piso. Otros pisos pueden tener otro contorno y otros muros.",
    )

private val SKETCH_VERIFICATION =
    Localized(
        english =
            "Show the plan to a structural engineer, who can measure the building and look at how its shape, " +
                "walls, columns and floors work together.",
        spanish =
            "Muestre la planta a un ingeniero estructural, que puede medir el edificio y ver cómo trabajan juntos " +
                "su forma, sus muros, sus columnas y sus pisos.",
    )

/** A length in the words of a finding: metres when the square size is known, squares otherwise. */
private fun PlanLength.worded(language: Language): String {
    val metres = metres ?: return language.text(english = "$cells square(s)", spanish = "$cells cuadro(s)")
    val tenths = (metres * TENTHS).roundToInt()
    return if (tenths % TENTHS == 0) "${tenths / TENTHS} m" else "${tenths / TENTHS}.${tenths % TENTHS} m"
}

private const val TENTHS = 10

/**
 * What a sketch that was started still does not say. Goes to the report's list of unknowns and to
 * the missing information of the sketch's findings. An absent or empty sketch asks for nothing:
 * drawing the plan is optional.
 */
internal fun planSketchUnknowns(
    sketch: PlanSketch?,
    language: Language,
): List<String> = if (sketch == null || sketch.isEmpty) emptyList() else planSketchUnknowns(readPlan(sketch), language)

/**
 * What the plan of [assessment] still does not say, for the report: of the confirmed freehand plan
 * when the rule reads that one, otherwise of the grid sketch.
 */
internal fun planUnknowns(
    assessment: BuildingAssessment,
    language: Language,
): List<String> {
    val read = assessment.confirmedPlan?.let(::readConfirmedPlan)
    if (read != null) return confirmedPlanUnknowns(read, language)
    return planSketchUnknowns(assessment.planSketch, language)
}

internal fun planSketchUnknowns(
    reading: PlanReading,
    language: Language,
): List<String> =
    listOfNotNull(
        language
            .text(
                english = "How the separate parts of the sketched plan are joined: it was drawn in several pieces.",
                spanish = "Cómo se unen las partes separadas de la planta dibujada: se dibujó en varios pedazos.",
            ).takeIf { PlanGap.NOT_ONE_PIECE in reading.gaps },
        language
            .text(
                english = "Where the walls are: the plan sketch has none drawn.",
                spanish = "Dónde están los muros: el croquis de la planta no tiene ninguno dibujado.",
            ).takeIf { PlanGap.NO_WALLS in reading.gaps },
        language
            .text(
                english =
                    "Whether the sides of the sketched plan that have no wall drawn are open or were left " +
                        "undrawn.",
                spanish =
                    "Si los lados de la planta dibujada que no tienen muro están abiertos o quedaron sin " +
                        "dibujar.",
            ).takeIf { PlanGap.OUTLINE_NOT_CLOSED in reading.gaps },
        language
            .text(
                english = "The size of one square of the plan sketch, so its lengths are known in squares only.",
                spanish =
                    "El tamaño de un cuadro del croquis de la planta, así que sus medidas se conocen solo en " +
                        "cuadros.",
            ).takeIf { PlanGap.CELL_SIZE_UNKNOWN in reading.gaps },
    )
