package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.StructuralIndicator

/*
 * Spanish names for the parts of a building, as the rules need them inside a sentence. English gets
 * by with one word per element; Spanish needs the article that agrees with the noun.
 */

/** The element with an indefinite article, as in "en una columna". */
internal fun ElementType.spanishWithIndefiniteArticle(): String =
    when (this) {
        ElementType.FACADE -> "una fachada"
        ElementType.COLUMN -> "una columna"
        ElementType.BEAM -> "una viga"
        ElementType.WALL -> "un muro"
        ElementType.SLAB -> "una losa"
        ElementType.JOINT -> "una unión viga-columna"
        ElementType.FOUNDATION -> "la cimentación"
        ElementType.EXPANSION -> "los pisos agregados"
        ElementType.ADJACENT_BUILDING -> "un edificio vecino"
        ElementType.NON_STRUCTURAL -> "un elemento no estructural"
        ElementType.WHOLE_BUILDING -> "el edificio en general"
    }

/** The element with a definite article, as in "la columna". */
internal fun ElementType.spanishWithDefiniteArticle(): String =
    when (this) {
        ElementType.FACADE -> "la fachada"
        ElementType.COLUMN -> "la columna"
        ElementType.BEAM -> "la viga"
        ElementType.WALL -> "el muro"
        ElementType.SLAB -> "la losa"
        ElementType.JOINT -> "la unión viga-columna"
        ElementType.FOUNDATION -> "la cimentación"
        ElementType.EXPANSION -> "los pisos agregados"
        ElementType.ADJACENT_BUILDING -> "el edificio vecino"
        ElementType.NON_STRUCTURAL -> "el elemento no estructural"
        ElementType.WHOLE_BUILDING -> "el edificio en general"
    }

/** The element after "de", contracting "de el" into "del": "de la columna", "del muro". */
internal fun ElementType.spanishAfterOf(): String {
    val named = spanishWithDefiniteArticle()
    return if (named.startsWith("el ")) "del ${named.removePrefix("el ")}" else "de $named"
}

/** The Spanish name of a crack indicator, as in "grieta diagonal". Other indicators have fixed titles. */
internal fun StructuralIndicator.spanishCrackName(): String =
    when (this) {
        StructuralIndicator.DIAGONAL_CRACK -> "grieta diagonal"
        StructuralIndicator.VERTICAL_CRACK -> "grieta vertical"
        StructuralIndicator.HORIZONTAL_CRACK -> "grieta horizontal"
        else -> "grieta"
    }
