package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Localized

/*
 * The photograph requests of a timber and of a steel building. They ask for the same parts as any
 * framed building, so nothing changes in what counts as covered; only the words do, because a
 * request that talks about brick walls framed by concrete columns means nothing to the owner of a
 * timber house. They describe where to point the camera, never what a good or a bad result is.
 */

internal val TIMBER_SUBJECTS: List<PlannedSubject> =
    listOf(
        PlannedSubject(
            subject = ElementType.COLUMN,
            purpose =
                Localized(
                    english =
                        "In a timber building the posts carry the weight down to the ground. Their base, " +
                            "where the timber meets the ground or its support, is where damp, rot and " +
                            "insect damage are often found.",
                    spanish =
                        "En un edificio de madera los postes llevan el peso hasta el suelo. Su base, donde " +
                            "la madera se encuentra con el suelo o con su apoyo, es donde a menudo se " +
                            "encuentran la humedad, la pudrición y el daño de insectos.",
                ),
            guidance =
                Localized(
                    english =
                        "$SAFE_PLACE, showing a post from its base to the top, and its base up close where " +
                            "it meets the ground or its support.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando un poste desde la base hasta arriba, y su base de cerca " +
                            "donde se encuentra con el suelo o con su apoyo.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.BEAM,
            purpose =
                Localized(
                    english =
                        "Beams and roof timbers carry the floors and the roof to the posts; sagging, splits " +
                            "and decay show there.",
                    spanish =
                        "Las vigas y la madera del techo llevan el peso de los pisos y del techo a los " +
                            "postes; ahí se notan las deflexiones, las rajaduras y el deterioro.",
                ),
            guidance =
                Localized(
                    english =
                        "$SAFE_PLACE, from below, showing the roof structure or a floor beam along its length.",
                    spanish =
                        "$SAFE_PLACE_ES, desde abajo, mostrando la estructura del techo o una viga de piso " +
                            "a lo largo.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.WALL,
            purpose =
                Localized(
                    english =
                        "Walls and diagonal braces help keep a timber building from leaning sideways. The photo " +
                            "shows what closes the space between the posts and whether there are braces.",
                    spanish =
                        "Los muros y las piezas diagonales ayudan a que un edificio de madera no se incline " +
                            "hacia un lado. La foto muestra qué cierra el espacio entre los postes y si " +
                            "hay piezas diagonales.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing a whole wall between two posts, with any diagonal piece.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando un muro completo entre dos postes, con cualquier pieza diagonal.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.JOINT,
            purpose =
                Localized(
                    english =
                        "The connections between posts, beams and roof timbers hold a timber building " +
                            "together; loose, split or missing connections show there.",
                    spanish =
                        "Las uniones entre postes, vigas y madera del techo mantienen unido un edificio de " +
                            "madera; ahí se notan las uniones flojas, rajadas o faltantes.",
                ),
            guidance =
                Localized(
                    english =
                        "$SAFE_PLACE, showing closely where a beam or a roof timber meets a post, with the " +
                            "nails, bolts, straps or notches that join them.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando de cerca el punto donde una viga o una pieza del techo se " +
                            "une con un poste, con los clavos, pernos, amarres o encajes que los unen.",
                ),
        ),
    )

internal val STEEL_SUBJECTS: List<PlannedSubject> =
    listOf(
        PlannedSubject(
            subject = ElementType.COLUMN,
            purpose =
                Localized(
                    english =
                        "In a steel building the columns carry the weight down to the ground. Their base, " +
                            "with its plate and bolts, is where rust and loose or missing bolts show.",
                    spanish =
                        "En un edificio de acero las columnas llevan el peso hasta el suelo. En su base, con " +
                            "su plancha y sus pernos, es donde se notan el óxido y los pernos flojos o " +
                            "faltantes.",
                ),
            guidance =
                Localized(
                    english =
                        "$SAFE_PLACE, showing a ground-floor column from base to top, and its base up close.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando una columna del primer piso desde la base hasta arriba, y " +
                            "su base de cerca.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.BEAM,
            purpose =
                Localized(
                    english =
                        "Beams carry the floors and the roof to the columns; rust, bent pieces and sagging " +
                            "show there.",
                    spanish =
                        "Las vigas llevan el peso de los pisos y del techo a las columnas; ahí se notan el " +
                            "óxido, las piezas dobladas y las deflexiones.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing a beam along its length and where it meets a column.",
                    spanish = "$SAFE_PLACE_ES, mostrando una viga a lo largo y el punto donde se une con una columna.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.WALL,
            purpose =
                Localized(
                    english =
                        "Walls and diagonal braces between the columns help keep a steel building from leaning " +
                            "sideways. The photo shows what fills the space between columns and whether " +
                            "there are braces.",
                    spanish =
                        "Los muros y las piezas diagonales entre las columnas ayudan a que un edificio de " +
                            "acero no se incline hacia un lado. La foto muestra qué llena el espacio entre " +
                            "columnas y si hay piezas diagonales.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing a whole wall between two columns, with any diagonal piece.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando un muro completo entre dos columnas, con cualquier pieza " +
                            "diagonal.",
                ),
        ),
        PlannedSubject(
            subject = ElementType.JOINT,
            purpose =
                Localized(
                    english =
                        "The bolted or welded connections between beams and columns hold a steel building " +
                            "together; rust, missing bolts and cracked welds show there.",
                    spanish =
                        "Las uniones con pernos o soldadura entre vigas y columnas mantienen unido un " +
                            "edificio de acero; ahí se notan el óxido, los pernos faltantes y las " +
                            "soldaduras agrietadas.",
                ),
            guidance =
                Localized(
                    english = "$SAFE_PLACE, showing closely where a beam meets a column, with its bolts or welds.",
                    spanish =
                        "$SAFE_PLACE_ES, mostrando de cerca el punto donde una viga se une con una columna, " +
                            "con sus pernos o soldaduras.",
                ),
        ),
    )
