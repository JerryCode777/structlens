package io.github.jerrycode777.structlens.core.demo

import io.github.jerrycode777.structlens.core.domain.ConfirmedPlan
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.OpeningKind
import io.github.jerrycode777.structlens.core.domain.PlanAnswer
import io.github.jerrycode777.structlens.core.domain.PlanDimension
import io.github.jerrycode777.structlens.core.domain.PlanDrawing
import io.github.jerrycode777.structlens.core.domain.PlanQuestionKind
import io.github.jerrycode777.structlens.core.domain.PlanQuestionSubject
import io.github.jerrycode777.structlens.core.domain.text

/*
 * The floor plans of the demo cases that were given one for the 3D sketch: seven different homes,
 * each written once in metres (see DemoHome) and each with the few questions its story would have
 * raised. Synthetic like everything else in a demo case: nobody drew these, no model asked or read
 * anything, and the sizes are invented. Sides of an outline are numbered from its first corner,
 * which is always the back left one, going round by the back.
 */

/** An opening in a wall that runs from [start] to [end] along one axis, covering [a] to [b] of that axis, in metres. */
private fun opening(
    wall: Int,
    start: Double,
    end: Double,
    a: Double,
    b: Double,
    kind: OpeningKind,
): DemoOpening {
    val one = (a - start) / (end - start)
    val other = (b - start) / (end - start)
    return DemoOpening(wall, minOf(one, other), maxOf(one, other), kind)
}

// The family home whose upper storey was added: a plain rectangle, 8 m of front and 11 m deep.

private val familyHome =
    DemoHome(
        corners = listOf(0.0 to 0.0, 8.0 to 0.0, 8.0 to 11.0, 0.0 to 11.0),
        insideWalls =
            listOf(
                (0.0 to 4.0) to (8.0 to 4.0),
                (0.0 to 7.5) to (8.0 to 7.5),
                (4.0 to 0.0) to (4.0 to 4.0),
            ),
        openings =
            listOf(
                opening(2, 8.0, 0.0, 3.0, 4.0, OpeningKind.DOOR),
                opening(2, 8.0, 0.0, 5.5, 7.0, OpeningKind.WINDOW),
                opening(0, 0.0, 8.0, 1.0, 2.5, OpeningKind.WINDOW),
                opening(0, 0.0, 8.0, 5.5, 7.0, OpeningKind.WINDOW),
                opening(4, 0.0, 8.0, 3.0, 3.9, OpeningKind.DOOR),
                opening(5, 0.0, 8.0, 5.0, 5.9, OpeningKind.DOOR),
            ),
        stairs = 6.9 to 5.7,
        withRectangleTool = true,
    )

private fun familyLabels(language: Language) =
    listOf(
        language.text(english = "living room", spanish = "sala") to (2.0 to 9.3),
        language.text(english = "kitchen", spanish = "cocina") to (2.0 to 5.8),
    )

internal fun familyPlanDrawing(language: Language): PlanDrawing = familyHome.drawing(language, familyLabels(language))

/** The story: the added storey covers the whole floor, and the owner knows how deep the lot is. */
internal fun familyConfirmedPlan(language: Language): ConfirmedPlan =
    familyHome.confirmed(language, familyLabels(language)) { proposal ->
        listOf(
            demoQuestion(
                language,
                id = "upper-storey",
                kind = PlanQuestionKind.YES_NO,
                english = "Does the storey that was added later cover this whole floor?",
                spanish = "¿El piso que se agregó después cubre toda esta planta?",
            ) to PlanAnswer.YES,
            demoQuestion(
                language,
                id = "side-wall",
                kind = PlanQuestionKind.LENGTH_METRES,
                english = "About how long is this side wall, from the street to the back?",
                spanish = "¿Cuánto mide más o menos este muro lateral, de la calle al fondo?",
                proposal = proposal,
                wall = 3,
            ) to "11",
        )
    }

// The adobe home: a long room along the street and a kitchen that sticks out at the back.

private val adobeHome =
    DemoHome(
        corners = listOf(0.0 to 0.0, 4.0 to 0.0, 4.0 to 1.5, 10.0 to 1.5, 10.0 to 7.0, 0.0 to 7.0),
        insideWalls = listOf((4.0 to 1.5) to (4.0 to 7.0)),
        openings =
            listOf(
                opening(4, 10.0, 0.0, 6.0, 7.0, OpeningKind.DOOR),
                opening(4, 10.0, 0.0, 1.5, 2.5, OpeningKind.WINDOW),
                opening(3, 1.5, 7.0, 3.6, 4.6, OpeningKind.WINDOW),
                opening(6, 1.5, 7.0, 4.4, 5.3, OpeningKind.DOOR),
            ),
    )

private fun adobeLabels(language: Language) =
    listOf(language.text(english = "kitchen", spanish = "cocina") to (1.2 to 3.0))

internal fun adobePlanDrawing(language: Language): PlanDrawing = adobeHome.drawing(language, adobeLabels(language))

/** The story: the part at the back is the kitchen, and the owner does not know the length of the back wall. */
internal fun adobeConfirmedPlan(language: Language): ConfirmedPlan =
    adobeHome.confirmed(language, adobeLabels(language)) { proposal ->
        val kitchen = language.text(english = "The kitchen", spanish = "La cocina")
        listOf(
            demoQuestion(
                language,
                id = "back-part",
                kind = PlanQuestionKind.CHOICE,
                english = "What is the part that sticks out at the back, on the left?",
                spanish = "¿Qué es la parte que sobresale al fondo, a la izquierda?",
                choices =
                    listOf(
                        kitchen,
                        language.text(english = "A storeroom", spanish = "Un depósito"),
                        language.text(english = "It is not part of the home", spanish = "No es parte de la casa"),
                    ),
            ) to kitchen,
            demoQuestion(
                language,
                id = "back-wall",
                kind = PlanQuestionKind.LENGTH_METRES,
                english = "About how long is this wall at the back?",
                spanish = "¿Cuánto mide más o menos este muro del fondo?",
                proposal = proposal,
                wall = 2,
            ) to null,
        )
    }

// The timber home on posts: one rectangle, nine posts under it and the steps up from the river side.

private val timberHome =
    DemoHome(
        corners = listOf(0.0 to 0.0, 7.0 to 0.0, 7.0 to 5.0, 0.0 to 5.0),
        insideWalls = listOf((3.5 to 0.0) to (3.5 to 5.0)),
        openings =
            listOf(
                opening(2, 7.0, 0.0, 4.6, 5.5, OpeningKind.DOOR),
                opening(2, 7.0, 0.0, 1.2, 2.3, OpeningKind.WINDOW),
                // Between the posts, never across one.
                opening(1, 0.0, 5.0, 0.7, 1.9, OpeningKind.WINDOW),
                opening(3, 5.0, 0.0, 3.1, 4.3, OpeningKind.WINDOW),
                opening(4, 0.0, 5.0, 3.2, 4.1, OpeningKind.DOOR),
            ),
        columns = listOf(0.0, 3.5, 7.0).flatMap { x -> listOf(0.0, 2.5, 5.0).map { y -> x to y } },
        // The steps up to the raised floor, outside the walls: on the drawing, not in the plan.
        stairs = 5.05 to 5.45,
        stairsOutside = true,
        withRectangleTool = true,
    )

internal fun timberPlanDrawing(language: Language): PlanDrawing = timberHome.drawing(language)

/** The story: nine posts hold the floor up, and the owner knows the depth of the house. */
internal fun timberConfirmedPlan(language: Language): ConfirmedPlan =
    timberHome.confirmed(language) { proposal ->
        listOf(
            demoQuestion(
                language,
                id = "posts",
                kind = PlanQuestionKind.COUNT,
                english = "How many posts hold the house up, counting the ones under the middle?",
                spanish = "¿Cuántos postes sostienen la casa, contando los que están debajo del centro?",
            ) to "9",
            demoQuestion(
                language,
                id = "side-wall",
                kind = PlanQuestionKind.LENGTH_METRES,
                english = "About how long is this side wall?",
                spanish = "¿Cuánto mide más o menos este muro lateral?",
                proposal = proposal,
                wall = 1,
            ) to "5",
        )
    }

// The brick home with a wall taken out: the wall between the two front rooms is now mostly a gap.

private val brickHome =
    DemoHome(
        corners = listOf(0.0 to 0.0, 7.0 to 0.0, 7.0 to 10.0, 0.0 to 10.0),
        insideWalls =
            listOf(
                (0.0 to 3.5) to (7.0 to 3.5),
                // The wall that was taken out: only its two ends are left.
                (0.0 to 7.0) to (7.0 to 7.0),
                (3.5 to 0.0) to (3.5 to 3.5),
            ),
        openings =
            listOf(
                opening(2, 7.0, 0.0, 0.8, 1.7, OpeningKind.DOOR),
                opening(2, 7.0, 0.0, 3.6, 5.4, OpeningKind.WINDOW),
                opening(0, 0.0, 7.0, 1.0, 2.2, OpeningKind.WINDOW),
                opening(0, 0.0, 7.0, 4.8, 6.0, OpeningKind.WINDOW),
                opening(4, 0.0, 7.0, 4.2, 5.1, OpeningKind.DOOR),
                opening(5, 0.0, 7.0, BRICK_GAP_FROM, BRICK_GAP_TO, OpeningKind.WIDE_OPENING),
            ),
        stairs = 6.1 to 5.2,
        withRectangleTool = true,
    )

private const val BRICK_GAP_FROM = 1.0
private const val BRICK_GAP_TO = 6.0
private const val BRICK_REMOVED_WALL = 1

private fun brickLabels(language: Language) =
    listOf(
        language.text(english = "living room", spanish = "sala") to (2.4 to 8.6),
        language.text(english = "dining room", spanish = "comedor") to (2.4 to 5.3),
    )

internal fun brickPlanDrawing(language: Language): PlanDrawing = brickHome.drawing(language, brickLabels(language))

/** The story: the gap is where the wall was taken out, and the owner measured the opening that was left. */
internal fun brickConfirmedPlan(language: Language): ConfirmedPlan =
    brickHome.confirmed(language, brickLabels(language)) { proposal ->
        listOf(
            demoQuestion(
                language,
                id = "removed-wall",
                kind = PlanQuestionKind.YES_NO,
                english = "Is this the wall that was taken out, with only its two ends left standing?",
                spanish = "¿Este es el muro que se quitó, del que solo quedan en pie los dos extremos?",
                proposal = proposal,
                wall = brickHome.insideWall(BRICK_REMOVED_WALL),
            ) to PlanAnswer.YES,
            demoQuestion(
                language,
                id = "opening-width",
                kind = PlanQuestionKind.LENGTH_METRES,
                english = "About how wide is the opening that was left where the wall was?",
                spanish = "¿Cuánto mide más o menos de ancho la abertura que quedó donde estaba el muro?",
            ) to "5",
        )
    }

// The building that grew floor by floor: a narrow, deep lot with a small light well on one side.

private val narrowHome =
    DemoHome(
        corners =
            listOf(
                0.0 to 0.0,
                6.0 to 0.0,
                6.0 to 6.0,
                4.8 to 6.0,
                4.8 to 8.0,
                6.0 to 8.0,
                6.0 to 15.0,
                0.0 to 15.0,
            ),
        insideWalls =
            listOf(
                (0.0 to 4.0) to (6.0 to 4.0),
                (0.0 to 11.0) to (6.0 to 11.0),
                (3.0 to 11.0) to (3.0 to 15.0),
            ),
        openings =
            listOf(
                opening(6, 6.0, 0.0, 0.5, 1.5, OpeningKind.DOOR),
                opening(6, 6.0, 0.0, 3.6, 5.2, OpeningKind.WINDOW),
                opening(0, 0.0, 6.0, 2.2, 3.8, OpeningKind.WINDOW),
                opening(3, 6.0, 8.0, 6.5, 7.5, OpeningKind.WINDOW),
                opening(8, 0.0, 6.0, 0.6, 1.5, OpeningKind.DOOR),
                opening(9, 0.0, 6.0, 0.6, 1.5, OpeningKind.DOOR),
            ),
        stairs = 3.9 to 7.0,
    )

internal fun narrowPlanDrawing(language: Language): PlanDrawing = narrowHome.drawing(language)

/** The story: the gap in the side is a light well, and nobody knows whether the floors above repeat this plan. */
internal fun narrowConfirmedPlan(language: Language): ConfirmedPlan =
    narrowHome.confirmed(language) { proposal ->
        val lightWell = language.text(english = "A light well", spanish = "Un pozo de luz")
        listOf(
            demoQuestion(
                language,
                id = "side-gap",
                kind = PlanQuestionKind.CHOICE,
                english = "What is the small gap in the right side of the outline?",
                spanish = "¿Qué es el pequeño hueco en el lado derecho del contorno?",
                choices =
                    listOf(
                        lightWell,
                        language.text(english = "A slip of the pen", spanish = "Un error al dibujar"),
                    ),
            ) to lightWell,
            demoQuestion(
                language,
                id = "floors-above",
                kind = PlanQuestionKind.YES_NO,
                english = "Do the floors above have the same walls in the same places?",
                spanish = "¿Los pisos de arriba tienen los mismos muros en los mismos lugares?",
                answers = PlanQuestionSubject.STOREYS_ALIKE,
            ) to null,
            demoQuestion(
                language,
                id = "side-wall",
                kind = PlanQuestionKind.LENGTH_METRES,
                english = "About how long is this side wall, from the street to the back?",
                spanish = "¿Cuánto mide más o menos este muro lateral, de la calle al fondo?",
                proposal = proposal,
                wall = 7,
            ) to "15",
        )
    }

// The building over shops: a grid of columns, two shop fronts open to the street and the stairs at the back.

private val shopsHome =
    DemoHome(
        corners = listOf(0.0 to 0.0, 12.0 to 0.0, 12.0 to 16.0, 0.0 to 16.0),
        insideWalls =
            listOf(
                (0.0 to 11.0) to (12.0 to 11.0),
                (6.0 to 11.0) to (6.0 to 16.0),
                (8.0 to 0.0) to (8.0 to 5.0),
                (8.0 to 5.0) to (12.0 to 5.0),
            ),
        openings =
            listOf(
                opening(2, 12.0, 0.0, 0.8, 5.2, OpeningKind.WIDE_OPENING),
                opening(2, 12.0, 0.0, 6.8, 11.2, OpeningKind.WIDE_OPENING),
                opening(0, 0.0, 12.0, 1.5, 3.5, OpeningKind.WINDOW),
                opening(4, 0.0, 12.0, 2.5, 3.5, OpeningKind.DOOR),
                opening(4, 0.0, 12.0, 8.5, 9.5, OpeningKind.DOOR),
                opening(7, 8.0, 12.0, 8.6, 9.6, OpeningKind.DOOR),
            ),
        columns = listOf(0.0, 4.0, 8.0, 12.0).flatMap { x -> listOf(0.0, 5.0, 11.0, 16.0).map { y -> x to y } },
        stairs = 10.2 to 2.5,
        withRectangleTool = true,
    )

private fun shopsLabels(language: Language) =
    listOf(
        language.text(english = "shop", spanish = "tienda") to (2.2 to 13.6),
        language.text(english = "shop", spanish = "tienda") to (8.2 to 13.6),
        language.text(english = "parking", spanish = "cochera") to (2.6 to 7.6),
    )

internal fun shopsPlanDrawing(language: Language): PlanDrawing = shopsHome.drawing(language, shopsLabels(language))

/** The story: both shop fronts are open between columns, there are sixteen columns, and the lot is 16 m deep. */
internal fun shopsConfirmedPlan(language: Language): ConfirmedPlan =
    shopsHome.confirmed(language, shopsLabels(language)) { proposal ->
        listOf(
            demoQuestion(
                language,
                id = "shop-fronts",
                kind = PlanQuestionKind.YES_NO,
                english = "Are both shop fronts open from column to column, with a roller door and no wall?",
                spanish =
                    "¿Los dos frentes de tienda están abiertos de columna a columna, con puerta enrollable y sin " +
                        "muro?",
            ) to PlanAnswer.YES,
            demoQuestion(
                language,
                id = "columns",
                kind = PlanQuestionKind.COUNT,
                english = "How many columns are there on the ground floor?",
                spanish = "¿Cuántas columnas hay en el primer piso?",
            ) to "16",
            demoQuestion(
                language,
                id = "side-wall",
                kind = PlanQuestionKind.LENGTH_METRES,
                english = "About how long is this side wall, from the street to the back?",
                spanish = "¿Cuánto mide más o menos este muro lateral, de la calle al fondo?",
                proposal = proposal,
                wall = 1,
            ) to "16",
        )
    }

// The home with its papers in order: an entrance porch cut out of the front corner, walls both ways, columns marked.

/** A second measure line, drawn beside the right wall with its 10 m typed on it. */
private val tidySideLine = PlanDimension(demoCanvasPoint(9.9 to 0.0), demoCanvasPoint(9.9 to 10.0), metres = 10.0)

private val tidyHome =
    DemoHome(
        corners = listOf(0.0 to 0.0, 9.0 to 0.0, 9.0 to 10.0, 2.0 to 10.0, 2.0 to 8.5, 0.0 to 8.5),
        insideWalls =
            listOf(
                (0.0 to 5.0) to (9.0 to 5.0),
                (4.5 to 0.0) to (4.5 to 5.0),
                (5.0 to 5.0) to (5.0 to 10.0),
            ),
        openings =
            listOf(
                opening(4, 2.0, 0.0, 0.5, 1.5, OpeningKind.DOOR),
                opening(2, 9.0, 2.0, 6.2, 7.8, OpeningKind.WINDOW),
                opening(2, 9.0, 2.0, 2.8, 4.2, OpeningKind.WINDOW),
                opening(0, 0.0, 9.0, 1.4, 3.0, OpeningKind.WINDOW),
                opening(0, 0.0, 9.0, 6.0, 7.6, OpeningKind.WINDOW),
                opening(1, 0.0, 10.0, 2.0, 3.2, OpeningKind.WINDOW),
                opening(6, 0.0, 9.0, 2.4, 3.3, OpeningKind.DOOR),
                opening(6, 0.0, 9.0, 6.2, 7.1, OpeningKind.DOOR),
            ),
        columns =
            listOf(
                0.0 to 0.0,
                4.5 to 0.0,
                9.0 to 0.0,
                0.0 to 5.0,
                4.5 to 5.0,
                9.0 to 5.0,
                0.0 to 8.5,
                2.0 to 10.0,
                5.0 to 10.0,
                9.0 to 10.0,
            ),
        stairs = 7.6 to 6.4,
        extraMeasureLines = listOf(tidySideLine),
    )

private fun tidyLabels(language: Language) =
    listOf(
        language.text(english = "entrance", spanish = "entrada") to (0.3 to 9.4),
        language.text(english = "bedroom", spanish = "dormitorio") to (1.4 to 2.4),
    )

internal fun tidyPlanDrawing(language: Language): PlanDrawing = tidyHome.drawing(language, tidyLabels(language))

/** The story: the drawing is the ground floor, copied from the home's own drawings; nothing is left unanswered. */
internal fun tidyConfirmedPlan(language: Language): ConfirmedPlan =
    tidyHome.confirmed(language, tidyLabels(language)) {
        val ground = language.text(english = "The ground floor", spanish = "El primer piso")
        listOf(
            demoQuestion(
                language,
                id = "which-floor",
                kind = PlanQuestionKind.CHOICE,
                english = "Which floor does the drawing show?",
                spanish = "¿Qué piso muestra el dibujo?",
                choices = listOf(ground, language.text(english = "The upper floor", spanish = "El segundo piso")),
            ) to ground,
            demoQuestion(
                language,
                id = "porch",
                kind = PlanQuestionKind.YES_NO,
                english = "Is the corner cut out of the front an open entrance porch?",
                spanish = "¿La esquina recortada del frente es un porche de entrada abierto?",
            ) to PlanAnswer.YES,
        )
    }
