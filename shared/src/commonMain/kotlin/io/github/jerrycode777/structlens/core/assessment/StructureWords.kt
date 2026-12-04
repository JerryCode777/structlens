package io.github.jerrycode777.structlens.core.assessment

import io.github.jerrycode777.structlens.core.domain.DoubleLineMeaning
import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.MemberKind
import io.github.jerrycode777.structlens.core.domain.StructuralSystem
import io.github.jerrycode777.structlens.core.domain.text

/*
 * The plain words for what holds a building up and for the sizes of its members, in one place, so
 * that a report, a contradiction and a question say them the same way. They are words for an owner:
 * none of them is an engineering term that needs explaining.
 */

/** The question about what holds the building up, in words anyone can answer. */
fun structuralSystemQuestion(language: Language): String =
    language.text(
        english = "What holds the house up: columns and beams, or the walls themselves?",
        spanish = "¿Qué sostiene la casa: columnas y vigas, o los propios muros?",
    )

/** A stored [StructuralSystem] in the words of [language], in lower case; anything else comes back as it is. */
fun structuralSystemWord(
    stored: String,
    language: Language,
): String =
    when (stored) {
        StructuralSystem.COLUMNS_AND_BEAMS.name -> {
            language.text(english = "columns and beams", spanish = "columnas y vigas")
        }

        StructuralSystem.BEARING_WALLS.name -> {
            language.text(english = "the walls themselves", spanish = "los propios muros")
        }

        StructuralSystem.BOTH.name -> {
            language.text(
                english = "both columns with beams and the walls",
                spanish = "tanto columnas con vigas como los muros",
            )
        }

        else -> {
            stored
        }
    }

/** A stored [DoubleLineMeaning] in the words of [language], in lower case; anything else comes back as it is. */
fun doubleLineWord(
    stored: String,
    language: Language,
): String =
    when (stored) {
        DoubleLineMeaning.WALL.name -> {
            language.text(english = "walls", spanish = "muros")
        }

        DoubleLineMeaning.BEAM.name -> {
            language.text(english = "beams", spanish = "vigas")
        }

        DoubleLineMeaning.WALL_WITH_BEAM.name -> {
            language.text(english = "walls with a beam on top", spanish = "muros con una viga encima")
        }

        else -> {
            stored
        }
    }

/** The members of [kind] with their article, in lower case: "the columns", "las columnas". */
fun memberWord(
    kind: MemberKind,
    language: Language,
): String =
    when (kind) {
        MemberKind.COLUMN -> language.text(english = "the columns", spanish = "las columnas")
        MemberKind.BEAM -> language.text(english = "the beams", spanish = "las vigas")
        MemberKind.WALL -> language.text(english = "the walls", spanish = "los muros")
    }

/**
 * A stored size of a member of [kind] as an owner would write it: "25 × 40 cm" for a section,
 * "15 cm" for the thickness of a wall. The same in every language.
 */
fun sizeText(
    kind: MemberKind,
    stored: String,
): String =
    when (kind) {
        MemberKind.COLUMN, MemberKind.BEAM -> stored.replace("x", " × ") + " cm"
        MemberKind.WALL -> "$stored cm"
    }
