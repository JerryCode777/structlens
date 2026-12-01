package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.Spacing

/** The least width a panel of the stage is useful at; with less than two of these the panels stack. */
private val PanelMinWidth = 300.dp

/** A panel standing alone does not grow past this: wider only adds empty margin around its picture. */
private val LonePanelMaxWidth = 560.dp

/**
 * The stage where a photo and the house meet: side by side where both get their minimum width,
 * stacked otherwise, and a panel alone when the other has nothing to show.
 *
 * Each panel is moved, not rebuilt, when the arrangement changes. The house in particular keeps
 * its view and does not assemble itself again when the other panel appears or the window is resized.
 */
@Composable
internal fun StagePanels(
    first: (@Composable (Modifier) -> Unit)?,
    second: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
    spacing: Dp = Spacing.Lg,
) {
    val firstPanel =
        remember {
            movableContentOf<
                Modifier,
                @Composable (
                    Modifier,
                ) -> Unit,
            > { panel, content -> content(panel) }
        }
    val secondPanel =
        remember {
            movableContentOf<
                Modifier,
                @Composable (
                    Modifier,
                ) -> Unit,
            > { panel, content -> content(panel) }
        }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (first != null && second != null && maxWidth >= PanelMinWidth * 2 + spacing) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                firstPanel(Modifier.weight(1f), first)
                secondPanel(Modifier.weight(1f), second)
            }
        } else {
            val alone = first == null || second == null
            val panel = if (alone) Modifier.widthIn(max = LonePanelMaxWidth).fillMaxWidth() else Modifier.fillMaxWidth()
            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                if (first != null) firstPanel(panel, first)
                if (second != null) secondPanel(panel, second)
            }
        }
    }
}
