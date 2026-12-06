package io.github.jerrycode777.structlens.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.jerrycode777.structlens.core.game.GameProgress
import io.github.jerrycode777.structlens.core.game.GameProgressStore
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.writeString
import kotlinx.serialization.json.Json

/*
 * Professional mode begins at the player's real home in the town, not on the title: Play leads into the
 * town, and the home is one of its places. Tests of the screening get there as a returning player does.
 */

/**
 * Before the app starts on [dataDirectory]: a player who has had the tutorial, so Play leads into the
 * town. Progress a test wrote itself is kept.
 */
internal fun tutorialBehind(dataDirectory: Path) {
    val folder = dataDirectory.parent ?: dataDirectory
    val file = Path(folder, GameProgressStore.FILE_NAME)
    if (SystemFileSystem.exists(file)) return
    SystemFileSystem.createDirectories(folder)
    SystemFileSystem.sink(file).buffered().use {
        it.writeString(Json.encodeToString(GameProgress.serializer(), GameProgress(tutorialDone = true)))
    }
}

/**
 * From the title: Play, which leads into the town, and in at the player's real home, where professional
 * mode begins. The engineer walks there first.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.walkIntoTheRealHome(timeoutMillis: Long) {
    waitUntil(
        "the title of the game",
        timeoutMillis,
    ) { onAllNodes(hasTestTag(PLAY)).fetchSemanticsNodes().isNotEmpty() }
    waitForIdle()
    // A new player's first launch opens on the opening story, over the title; these tests skip it.
    if (onAllNodes(hasTestTag(STORY_SKIP)).fetchSemanticsNodes().isNotEmpty()) onNodeWithTag(STORY_SKIP).performClick()
    waitForIdle()
    onNodeWithTag(PLAY).performClick()
    waitUntil("the town", timeoutMillis) { onAllNodes(hasTestTag(TOWN)).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithTag(REAL_HOME).performScrollTo().performClick()
    waitForIdle()
}

private const val PLAY = "game-title-play"
private const val STORY_SKIP = "game-story-skip"
private const val TOWN = "game-map"
private const val REAL_HOME = "game-map-place-own-home"
