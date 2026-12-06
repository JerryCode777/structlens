package io.github.jerrycode777.structlens.core.game

import io.github.jerrycode777.structlens.core.domain.Language
import io.github.jerrycode777.structlens.core.domain.text

/**
 * The lesson of the building level [levelId] in a few words of [language], for a plot on the map
 * once it is passed: "Beams carry the slab". Each one says the same as the level's own lesson in
 * [buildingLevelText], only shorter. Null for the free site, which teaches nothing, and for an id
 * that is no building level.
 */
fun levelLessonShort(
    levelId: String,
    language: Language,
): String? = LESSON_GISTS[levelId]?.let { (english, spanish) -> language.text(english, spanish) }

/** For each building level, the training one too: its lesson in two to five words, English and Spanish. */
private val LESSON_GISTS: Map<String, Pair<String, String>> =
    mapOf(
        BuildingLevels.TRAINING_ID to ("Beams, braces and walls" to "Vigas, diagonales y muros"),
        "first-beam" to ("Long-side beams carry the slab" to "Vigas laterales cargan la losa"),
        "two-storeys" to ("Weight adds up downwards" to "El peso se acumula abajo"),
        "two-rooms" to ("A shared line carries more" to "El eje compartido carga más"),
        "long-rooms" to ("Slabs span the short way" to "La losa trabaja en corto"),
        "big-room" to ("Thick slabs weigh more" to "La losa gruesa pesa más"),
        "first-shake" to ("Braces take the wind" to "Las diagonales toman el viento"),
        "too-much-sway" to ("Strong is not stiff" to "Resistente no es rígido"),
        "long-shed" to ("Cross frames resist the wind" to "Pórticos transversales resisten el viento"),
        "soft-storey" to ("The open storey moves most" to "Piso abierto, más movimiento"),
        "heavy-top" to ("Weight up high pushes hard" to "Peso arriba empuja fuerte"),
        "tall-first-storey" to ("Longer columns bend more" to "Columnas largas se doblan más"),
        "narrow-tower" to ("Narrow towers bend whole" to "La torre angosta se flexiona"),
        "first-wall" to ("Walls take the push" to "Los muros reciben el empuje"),
        "walls-to-the-ground" to ("Walls go to the ground" to "Muros hasta el suelo"),
        "walls-and-frame" to ("Frame carries, walls resist" to "Pórtico carga, muros resisten"),
        "wind-from-two-sides" to ("Each wall, one direction" to "Cada muro, una dirección"),
        "corner-shop" to ("Off-centre walls cause twist" to "Muros descentrados causan torsión"),
        "row-houses" to ("Walls at both ends" to "Muros en ambos extremos"),
        "four-storeys" to ("Strength where forces peak" to "Resistencia donde hay más fuerza"),
    )
