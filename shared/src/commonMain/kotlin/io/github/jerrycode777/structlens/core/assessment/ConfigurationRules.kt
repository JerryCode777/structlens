package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.core.domain.Localized
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator
import io.github.jerrycode777.structlens.core.knowledge.KnowledgeCatalogue

/*
 * Rules about the shape and layout of the building. A configuration seen in a photo is only a
 * possibility: what looks open, short or interrupted may be solved by elements that are not visible.
 */

private val CONFIGURATION_REFERENCES =
    listOf(
        KnowledgeCatalogue.RAPID_VISUAL_SCREENING,
        KnowledgeCatalogue.SEISMIC_EVALUATION_OF_EXISTING_BUILDINGS,
    )

/** A storey that looks much more open than the storeys above it. */
object SoftStoreyRule : AssessmentRule by IndicatorRule(
    id = "soft-storey",
    indicator = StructuralIndicator.SOFT_STOREY,
    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
    title =
        Localized(
            english = "A storey that looks more open than the ones above",
            spanish = "Un piso que se ve más abierto que los de arriba",
        ),
    technicalBasis =
        Localized(
            english =
                "When one storey has far fewer walls or much larger openings than the storeys above it, " +
                    "lateral deformation during an earthquake can concentrate in that storey. Whether this " +
                    "happens depends on elements that a photograph does not show. Engineers call the " +
                    "two possibilities a soft storey (more flexible) and a weak storey (less strong).",
            spanish =
                "Cuando un piso tiene muchos menos muros o aberturas mucho más grandes que los pisos de " +
                    "arriba, la deformación lateral durante un sismo puede concentrarse en ese piso. Que " +
                    "esto ocurra depende de elementos que una fotografía no muestra. Los ingenieros llaman " +
                    "a las dos posibilidades piso blando (más flexible) y piso débil (menos resistente).",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The open storey may be noticeably more flexible than the storeys above.",
                    "The open storey may be noticeably weaker than the storeys above.",
                    "Walls or frames that are not visible in the photographs may provide the missing stiffness.",
                    "The structure may have been designed for this configuration.",
                ),
            spanish =
                listOf(
                    "El piso abierto puede ser notablemente más flexible que los pisos de arriba.",
                    "El piso abierto puede ser notablemente más débil que los pisos de arriba.",
                    "Muros o pórticos que no se ven en las fotografías pueden aportar la rigidez que falta.",
                    "La estructura puede haber sido diseñada para esta configuración.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Which walls are structural and whether they continue down to the ground.",
                    "Layout of columns and walls in the open storey, in both directions.",
                    "Whether the building was designed by an engineer for this configuration.",
                ),
            spanish =
                listOf(
                    "Qué muros son estructurales y si continúan hasta el suelo.",
                    "Distribución de columnas y muros en el piso abierto, en ambas direcciones.",
                    "Si un ingeniero diseñó el edificio para esta configuración.",
                ),
        ),
    recommendedVerification =
        Localized(
            english = "Ask a structural engineer to review the lateral system of the open storey on site.",
            spanish = "Pide a un ingeniero estructural que revise en el lugar el sistema lateral del piso abierto.",
        ),
    references = CONFIGURATION_REFERENCES,
)

/** A column that seems restrained over part of its height. */
object ShortColumnRule : AssessmentRule by IndicatorRule(
    id = "short-column",
    indicator = StructuralIndicator.SHORT_COLUMN,
    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
    title =
        Localized(
            english = "Possible short column condition",
            spanish = "Posible condición de columna corta",
        ),
    technicalBasis =
        Localized(
            english =
                "A column that is restrained over part of its height, for example by a partial-height wall, " +
                    "is stiffer than its neighbours and can attract a larger share of the lateral force " +
                    "over its free length. Whether the wall actually restrains the column cannot be seen.",
            spanish =
                "Una columna restringida en parte de su altura, por ejemplo por un muro de altura parcial, " +
                    "es más rígida que las columnas vecinas y puede atraer una parte mayor de la fuerza " +
                    "lateral en su tramo libre. No se puede ver si el muro realmente restringe a la columna.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "A partial-height wall may be restraining the column and shortening its free length.",
                    "The wall may be separated from the column by a joint, so the column works over its full height.",
                    "The column may have been designed and detailed for this condition.",
                ),
            spanish =
                listOf(
                    "Un muro de altura parcial puede estar restringiendo a la columna y acortando su tramo libre.",
                    "El muro puede estar separado de la columna por una junta, de modo que la columna trabaja " +
                        "en toda su altura.",
                    "La columna puede haber sido diseñada y detallada para esta condición.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Whether the wall is in contact with the column or separated from it.",
                    "Reinforcement detailing of the column.",
                    "How many columns in the building show the same condition.",
                ),
            spanish =
                listOf(
                    "Si el muro está en contacto con la columna o separado de ella.",
                    "Detalle del refuerzo de la columna.",
                    "Cuántas columnas del edificio presentan la misma condición.",
                ),
        ),
    recommendedVerification =
        Localized(
            english = "Have a structural engineer inspect the column and the adjoining wall on site.",
            spanish = "Haz que un ingeniero estructural inspeccione en el lugar la columna y el muro contiguo.",
        ),
    references = CONFIGURATION_REFERENCES,
)

/** A column or structural wall that seems not to continue down to the ground. */
object VerticalDiscontinuityRule : AssessmentRule by IndicatorRule(
    id = "vertical-discontinuity",
    indicator = StructuralIndicator.VERTICAL_DISCONTINUITY,
    priority = InspectionPriority.HIGH_INSPECTION_PRIORITY,
    title =
        Localized(
            english = "Possible interruption of a vertical element",
            spanish = "Posible interrupción de un elemento vertical",
        ),
    technicalBasis =
        Localized(
            english =
                "Loads need a continuous path to the foundation. When a column or structural wall does not " +
                    "continue to the ground, its load has to be transferred through other elements, and " +
                    "those elements must have been intended for it.",
            spanish =
                "Las cargas necesitan un recorrido continuo hasta la cimentación. Cuando una columna o un " +
                    "muro estructural no continúa hasta el suelo, su carga tiene que transferirse a través " +
                    "de otros elementos, y esos elementos tienen que haber sido previstos para ello.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "A column or wall may stop above the ground and rest on a beam or slab.",
                    "The element may continue behind finishes or be offset to a position that is not visible.",
                    "A transfer element may have been designed to carry the interrupted load.",
                ),
            spanish =
                listOf(
                    "Una columna o un muro puede terminar por encima del suelo y apoyarse en una viga o una losa.",
                    "El elemento puede continuar detrás de los acabados o estar desplazado a una posición " +
                        "que no se ve.",
                    "Puede haberse diseñado un elemento de transferencia para llevar la carga interrumpida.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Position of columns and structural walls on every storey.",
                    "What supports the interrupted element.",
                    "Structural drawings, if they exist.",
                ),
            spanish =
                listOf(
                    "Posición de las columnas y los muros estructurales en cada piso.",
                    "Qué sostiene al elemento interrumpido.",
                    "Planos estructurales, si existen.",
                ),
        ),
    recommendedVerification =
        Localized(
            english = "Ask a structural engineer to trace the load path of the interrupted element on site.",
            spanish =
                "Pide a un ingeniero estructural que siga en el lugar el recorrido de la carga del elemento " +
                    "interrumpido.",
        ),
    references = CONFIGURATION_REFERENCES,
)

/** An irregular plan shape or an unbalanced layout of walls. */
object PlanIrregularityRule : AssessmentRule by IndicatorRule(
    id = "plan-irregularity",
    indicator = StructuralIndicator.PLAN_IRREGULARITY,
    priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
    title =
        Localized(
            english = "Possible irregular plan shape",
            spanish = "Posible forma irregular en planta",
        ),
    technicalBasis =
        Localized(
            english =
                "Buildings with an irregular plan, or with walls concentrated on one side, can twist during " +
                    "an earthquake, which loads some elements more than others. The plan shape and the wall " +
                    "layout cannot be established from a few photographs.",
            spanish =
                "Los edificios con planta irregular, o con los muros concentrados en un lado, pueden torcerse " +
                    "durante un sismo, lo que carga a unos elementos más que a otros. La forma en planta y " +
                    "la distribución de los muros no se pueden establecer con unas pocas fotografías.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The layout of walls and columns may be unbalanced and lead to twisting.",
                    "Interior walls that are not visible may balance the layout.",
                    "Joints may divide the building into regular, independent parts.",
                ),
            spanish =
                listOf(
                    "La distribución de muros y columnas puede estar desbalanceada y producir torsión.",
                    "Muros interiores que no se ven pueden equilibrar la distribución.",
                    "Puede haber juntas que dividan el edificio en partes regulares e independientes.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Plan shape of the building and position of its structural walls.",
                    "Whether structural joints divide the building.",
                ),
            spanish =
                listOf(
                    "Forma en planta del edificio y posición de sus muros estructurales.",
                    "Si hay juntas estructurales que dividen el edificio.",
                ),
        ),
    recommendedVerification =
        Localized(
            english = "Sketch the plan with the position of walls and columns and have a professional review it.",
            spanish =
                "Dibuja un croquis de la planta con la posición de muros y columnas y haz que un profesional " +
                    "lo revise.",
        ),
    references = CONFIGURATION_REFERENCES,
)

/** Little or no visible separation from a neighbouring building. */
object PoundingGapRule : AssessmentRule by IndicatorRule(
    id = "pounding-gap",
    indicator = StructuralIndicator.POUNDING_GAP,
    priority = InspectionPriority.FURTHER_INVESTIGATION_REQUIRED,
    title =
        Localized(
            english = "Little or no separation from a neighbouring building",
            spanish = "Poca o ninguna separación con un edificio vecino",
        ),
    technicalBasis =
        Localized(
            english =
                "Neighbouring buildings sway differently during an earthquake. Without enough separation " +
                    "they can hit each other, and the effect is more unfavourable when their floors are at " +
                    "different heights. The actual separation cannot be measured from a photograph.",
            spanish =
                "Los edificios vecinos se mueven de forma distinta durante un sismo. Sin suficiente " +
                    "separación pueden golpearse entre sí, y el efecto es más desfavorable cuando sus pisos " +
                    "están a alturas diferentes. La separación real no se puede medir en una fotografía.",
        ),
    hypotheses =
        Localized(
            english =
                listOf(
                    "The buildings may be close enough to hit each other during strong shaking.",
                    "A separation joint may exist but be hidden by finishes or flashing.",
                    "The floors of both buildings may be aligned, which is a less unfavourable case.",
                ),
            spanish =
                listOf(
                    "Los edificios pueden estar lo bastante cerca como para golpearse durante un movimiento fuerte.",
                    "Puede existir una junta de separación oculta por los acabados o por un tapajuntas.",
                    "Los pisos de ambos edificios pueden estar alineados, que es un caso menos desfavorable.",
                ),
        ),
    missingInformation =
        Localized(
            english =
                listOf(
                    "Actual separation between the buildings along their height.",
                    "Whether the floor levels of both buildings are aligned.",
                    "Height and structural system of the neighbouring building.",
                ),
            spanish =
                listOf(
                    "Separación real entre los edificios a lo largo de su altura.",
                    "Si los niveles de piso de ambos edificios están alineados.",
                    "Altura y sistema estructural del edificio vecino.",
                ),
        ),
    recommendedVerification =
        Localized(
            english =
                "Have a professional check the separation and the floor alignment with the neighbouring " +
                    "building.",
            spanish =
                "Haz que un profesional verifique la separación y la alineación de los pisos con el edificio vecino.",
        ),
    extraLimitation =
        Localized(
            english = "The neighbouring building is outside this screening and was not assessed.",
            spanish = "El edificio vecino queda fuera de esta evaluación y no fue revisado.",
        ),
    references = CONFIGURATION_REFERENCES,
)
