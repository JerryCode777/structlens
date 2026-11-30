package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Loads the pixels of a stored photo, or null when there is no file (as for synthetic demo evidence). */
fun interface EvidenceImageLoader {
    suspend fun load(evidence: Evidence): ImageBitmap?
}

/**
 * A loader that decodes whatever [read] returns: the stored photo for the viewer, or a small preview
 * for lists. A file the platform decoder cannot read is shown as a missing photo.
 */
fun evidenceImageLoader(read: suspend (Evidence) -> ByteArray?): EvidenceImageLoader =
    EvidenceImageLoader { evidence ->
        withContext(Dispatchers.Default) {
            try {
                read(evidence)?.decodeToImageBitmap()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
        }
    }

/** Diagonal hatching: the drawing convention for "there is no picture here". */
internal fun Modifier.hatched(
    base: Color,
    stripe: Color,
    spacing: Dp = 12.dp,
): Modifier =
    clipToBounds().drawBehind {
        drawRect(base)
        val step = spacing.toPx()
        var offset = -size.height
        while (offset < size.width) {
            drawLine(
                color = stripe,
                start = Offset(offset, size.height),
                end = Offset(offset + size.height, 0f),
                strokeWidth = step / 2,
            )
            offset += step
        }
    }

/**
 * A stored photo, a drawn illustration for the synthetic demo evidence, or a hatched placeholder when
 * a photo's pixels are not available. [placeholderLabel] captions the last two, so neither can be
 * taken for a real photo.
 *
 * @param contentScale thumbnails crop to fill their cell; the viewer passes Fit to show the whole photo.
 */
@Composable
internal fun EvidenceImage(
    evidence: Evidence,
    imageLoader: EvidenceImageLoader?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    placeholderLabel: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val illustration = DemoIllustration.of(evidence)
    if (illustration != null) {
        // Demo evidence has no file: it is drawn, and captioned as a drawing where there is room.
        // The caption sits under the drawing, never over it.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
                modifier.background(MaterialTheme.colorScheme.surface).semantics {
                    this.contentDescription =
                        contentDescription
                },
        ) {
            DemoIllustrationImage(illustration, contentScale, Modifier.weight(1f).fillMaxWidth())
            if (placeholderLabel != null) PlaceholderLabel(placeholderLabel)
        }
        return
    }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, evidence, imageLoader) {
        value = imageLoader?.load(evidence)
    }
    val scheme = MaterialTheme.colorScheme
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                modifier
                    .hatched(base = scheme.surfaceVariant, stripe = scheme.outlineVariant)
                    .semantics { this.contentDescription = contentDescription },
        ) {
            if (placeholderLabel != null) {
                PlaceholderLabel(placeholderLabel)
            } else {
                Box(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun PlaceholderLabel(text: String) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = scheme.onSurface,
        modifier =
            Modifier
                .padding(Spacing.Sm)
                .background(scheme.surface, StructLensShapes.Inset)
                .padding(horizontal = 10.dp, vertical = Spacing.Xxs),
    )
}
