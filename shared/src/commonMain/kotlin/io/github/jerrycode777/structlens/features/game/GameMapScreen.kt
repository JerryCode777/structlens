package io.github.jerrycode777.structlens.features.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.game.GameLevel
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.back
import io.github.jerrycode777.structlens.resources.game_level_locked
import io.github.jerrycode777.structlens.resources.game_level_number
import io.github.jerrycode777.structlens.resources.game_map_subtitle
import io.github.jerrycode777.structlens.resources.game_name
import org.jetbrains.compose.resources.stringResource

internal const val GAME_LEVEL_CARD_TAG = "game-level-"

/**
 * The levels of the game, each as a plot with its site drawn on it, its stars, and whether it is
 * open yet. A level opens with one star in the one before it; a locked one says so and does nothing.
 *
 * @param titleOf the name of a level, or null while it has none.
 * @param starsOf the most stars a level was ever passed with; zero when it never was.
 * @param isOpen whether a level can be played.
 * @param onBack the way out of the game, shown where no rail offers one; null hides it.
 */
@Composable
fun GameMapScreen(
    levels: List<GameLevel>,
    titleOf: (GameLevel) -> String?,
    starsOf: (GameLevel) -> Int,
    isOpen: (GameLevel) -> Boolean,
    onOpen: (GameLevel) -> Unit,
    onBack: (() -> Unit)?,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val edge = if (wide) Spacing.Section else Spacing.Lg
    Column(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 240.dp),
            contentPadding = PaddingValues(horizontal = edge, vertical = if (wide) 28.dp else Spacing.Lg),
            horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            modifier = Modifier.weight(1f),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                ) {
                    if (onBack != null) BackButton(stringResource(Res.string.back), onBack)
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xxs)) {
                        Text(
                            text = stringResource(Res.string.game_name),
                            style =
                                if (wide) {
                                    MaterialTheme.typography.displaySmall
                                } else {
                                    MaterialTheme.typography.headlineMedium
                                },
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(Res.string.game_map_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(levels, key = { it.id }) { level ->
                LevelCard(level, titleOf(level), starsOf(level), isOpen(level)) { onOpen(level) }
            }
        }
        GameNoticeLine()
    }
}

@Composable
private fun LevelCard(
    level: GameLevel,
    title: String?,
    stars: Int,
    open: Boolean,
    onOpen: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    StructLensCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(
                    GAME_LEVEL_CARD_TAG + level.id,
                ).alpha(if (open) 1f else LOCKED_ALPHA),
        onClick = onOpen.takeIf { open },
    ) {
        Column {
            LevelPicture(level, Modifier.fillMaxWidth().aspectRatio(PICTURE_RATIO).clip(StructLensShapes.Card))
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = Modifier.padding(Spacing.Lg)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.game_level_number, level.number),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (open) Stars(stars, size = 18.dp)
                }
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!open) {
                    Text(
                        text = stringResource(Res.string.game_level_locked, level.number - 1),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The site of [level] as the player first finds it: its ground, what it asks to be carried, and the parts it gives. */
@Composable
internal fun LevelPicture(
    level: GameLevel,
    modifier: Modifier = Modifier,
) {
    val colors = gameColors()
    val path = remember { Path() }
    // A picture of what the card already says in words.
    Canvas(modifier.clearAndSetSemantics { }) {
        val view = fitView(level, size.width, size.height)
        drawSite(level, view, colors)
        drawTask(level, view, colors, emptySet(), emptySet())
        for (part in level.given) drawPartAtRest(part, view, path, colors.given, colors.joint)
    }
}

private const val PICTURE_RATIO = 1.6f
private const val LOCKED_ALPHA = 0.55f
