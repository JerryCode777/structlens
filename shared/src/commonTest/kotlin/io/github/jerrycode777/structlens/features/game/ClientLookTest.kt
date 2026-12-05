package io.github.jerrycode777.structlens.features.game

import io.github.jerrycode777.structlens.core.game.BuildingLevels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClientLookTest {
    @Test
    fun aLevelsClientLooksTheSameEveryTimeAndEveryViewCanDrawThem() {
        for (level in BuildingLevels.all) {
            val once = clientLookOf(level.id)
            val again = clientLookOf(level.id)
            assertEquals(
                listOf(once.skin, once.hair, once.shirt, once.hairStyle, once.hat),
                listOf(again.skin, again.hair, again.shirt, again.hairStyle, again.hat),
            )
            assertTrue(once.hairStyle in 0..3, "A hair style the portrait draws")
            assertTrue(once.hat in 0..2, "A hat the portrait draws")
        }
    }
}
