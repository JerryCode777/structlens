package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.PlanSketch
import io.github.jerrycode777.structlens.core.domain.text
import kotlin.math.roundToInt

/**
 * Three things worth a professional's look that can be read from the plan the owner drew: a plan
 * with a large inward corner, far fewer walls in one direction than in the other, and walls
 * gathered on one side.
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

    const val INWARD_CORNERS_ID = "plan-sketch:inward-corners"
    const val WALL_BALANCE_ID = "plan-sketch:wall-balance"
    const val WALL_POSITION_ID = "plan-sketch:wall-position"

    private const val TOLERANCE = 1e-9

    override fun evaluate(
        assessment: BuildingAssessment,
        language: Language,
    ): List<AssessmentFinding> {
        val sketch = assessment.planSketch ?: return emptyList()
        val reading = readPlan(sketch)
        if (reading.shape == PlanShape.EMPTY || reading.shape == PlanShape.IN_SEVERAL_PARTS) return emptyList()
        return listOfNotNull(
            inwardCorners(reading, language),
            wallBalance(reading, language),
            wallPosition(reading, language),
        )
    }

    private fun inwardCorners(
        reading: PlanReading,
        language: Language,
    ): AssessmentFinding? {
        val notch =
            reading.notches.firstOrNull { it.widthShare >= NOTCH_SHARE && it.heightShare >= NOTCH_SHARE } ?: return null
        val width = PlanLength(notch.columns, reading.unit?.let { notch.columns * it }).worded(language)
        val depth = PlanLength(notch.rows, reading.unit?.let { notch.rows * it }).worded(language)
        val widthShare = percent(notch.widthShare)
        val depthShare = percent(notch.heightShare)
        return finding(
            id = INWARD_CORNERS_ID,
            reading = reading,
            language = language,
            title =
                language.text(
                    english = "Plan with inward corners, as drawn",
                    spanish = "Planta con esquinas entrantes, según el croquis",
                ),
            description =
                language.text(
                    english =
                        "The plan the owner drew is not a full rectangle. A part measuring $width along the " +
                            "front by $depth from front to back is missing from its outline: $widthShare% of " +
                            "the width and $depthShare% of the depth of the plan. The outline has " +
                            "${reading.inwardCorners} inward corner(s).",
                    spanish =
                        "La planta que dibujó el propietario no es un rectángulo completo. A su contorno le " +
                            "falta una parte de $width a lo largo del frente por $depth de frente a fondo: " +
                            "$widthShare % del ancho y $depthShare % del fondo de la planta. El contorno tiene " +
                            "${reading.inwardCorners} esquina(s) entrante(s).",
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
        reading: PlanReading,
        language: Language,
    ): AssessmentFinding? {
        val balance = reading.wallBalance?.takeIf { it < WALL_BALANCE } ?: return null
        val along = reading.wallsAlongFront.worded(language)
        val across = reading.wallsFrontToBack.worded(language)
        val share = percent(balance)
        return finding(
            id = WALL_BALANCE_ID,
            reading = reading,
            language = language,
            title =
                language.text(
                    english = "Far fewer walls in one direction, as drawn",
                    spanish = "Muchos menos muros en una dirección, según el croquis",
                ),
            description =
                language.text(
                    english =
                        "The sketch has $along of wall along the front and $across of wall from front to " +
                            "back. The direction with less has $share% of the length of the other.",
                    spanish =
                        "El croquis tiene $along de muro a lo largo del frente y $across de muro de frente a " +
                            "fondo. La dirección con menos tiene $share % de la longitud de la otra.",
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
        reading: PlanReading,
        language: Language,
    ): AssessmentFinding? {
        val along = reading.offsetOfWallsAlongFront?.takeIf { it >= WALL_OFFSET - TOLERANCE }
        val across = reading.offsetOfWallsFrontToBack?.takeIf { it >= WALL_OFFSET - TOLERANCE }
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
            reading = reading,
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

    private fun finding(
        id: String,
        reading: PlanReading,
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
        sources = DECLARED_SOURCES,
        technicalBasis = technicalBasis,
        hypotheses = hypotheses,
        limitations = listOf(SKETCH_LIMITATION[language], ONE_STOREY_LIMITATION[language]),
        missingInformation = planSketchUnknowns(reading, language),
        recommendedVerification = SKETCH_VERIFICATION[language],
    )

    private val PlanReading.unit: Double?
        get() = widthAlongFront.metres?.let { it / widthAlongFront.cells }

    private fun percent(share: Double): Int = (share * PERCENT).roundToInt()

    private const val PERCENT = 100
}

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

private fun planSketchUnknowns(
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
