package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Loads the pixels of a stored photo, or null when there is no file (as for synthetic demo evidence). */
fun interface EvidenceImageLoader {
    suspend fun load(evidence: Evidence): ImageBitmap?
}

/**
 * Loader backed by the evidence photo store. Decoded photos are kept for as long as the screen that
 * remembers the loader is shown, so scrolling the evidence strip does not decode them again.
 */
@Composable
fun rememberEvidenceImageLoader(photoStore: EvidencePhotoStore): EvidenceImageLoader =
    remember(photoStore) {
        val decoded = mutableMapOf<String, ImageBitmap>()
        EvidenceImageLoader { evidence ->
            decoded[evidence.id] ?: withContext(Dispatchers.Default) {
                try {
                    photoStore.read(evidence)?.decodeToImageBitmap()
                } catch (_: Exception) {
                    // A file the platform decoder cannot read is shown as a missing photo.
                    null
                }
            }?.also { decoded[evidence.id] = it }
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
 * A stored photo, or a hatched placeholder with [placeholderLabel] when its pixels are not available.
 * The placeholder never imitates a photo: synthetic demo evidence stays visibly empty.
 */
@Composable
internal fun EvidenceImage(
    evidence: Evidence,
    imageLoader: EvidenceImageLoader?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    placeholderLabel: String? = null,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, evidence, imageLoader) {
        value = imageLoader?.load(evidence)
    }
    val scheme = MaterialTheme.colorScheme
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.hatched(base = scheme.surfaceVariant, stripe = scheme.outlineVariant),
        ) {
            if (placeholderLabel != null) {
                Text(
                    text = placeholderLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurface,
                    modifier =
                        Modifier
                            .padding(Spacing.Md)
                            .background(scheme.surface, StructLensShapes.Inset)
                            .padding(horizontal = 10.dp, vertical = Spacing.Xxs),
                )
            } else {
                Box(Modifier.fillMaxSize())
            }
        }
    }
}
