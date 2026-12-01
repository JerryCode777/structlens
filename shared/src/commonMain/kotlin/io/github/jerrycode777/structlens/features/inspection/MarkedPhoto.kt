package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.core.evidence.FramedPhoto
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.photo.AnnotatedPhoto
import io.github.jerrycode777.structlens.features.photo.DEMO_ILLUSTRATION_HEIGHT
import io.github.jerrycode777.structlens.features.photo.DEMO_ILLUSTRATION_WIDTH
import io.github.jerrycode777.structlens.features.photo.PhotoPin
import io.github.jerrycode777.structlens.features.photo.decodeOrNull
import io.github.jerrycode777.structlens.features.photo.pinsFor
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.evidence_demo_image
import io.github.jerrycode777.structlens.resources.evidence_no_image
import io.github.jerrycode777.structlens.resources.photo_marks_caption
import org.jetbrains.compose.resources.stringResource

private const val PHOTO_ASPECT_RATIO = 4f / 3f

/**
 * Loads a stored photo scaled for the screen together with the orientation it still needs, so marks
 * can be placed on it. Bound to one assessment's folder, like the other photo loaders.
 */
fun interface FramedPhotoLoader {
    suspend fun load(evidence: Evidence): FramedPhoto?
}

/** The loader for the assessment on screen. Null where photos cannot be loaded, as in a preview. */
val LocalFramedPhotoLoader = staticCompositionLocalOf<FramedPhotoLoader?> { null }

/**
 * The whole photo inside a 4:3 frame, with a mark on every place an observation points at. A mark
 * opens its finding; a mark of an observation that led to no finding shows what was observed there.
 * Demo evidence is its labelled drawing. When the file cannot be shown, the labelled placeholder
 * takes its place. Evidence is shown whole, never cropped: what is outside a crop could be what matters.
 *
 * @param isReading true only while this very photo is being analysed.
 * @param zoomable false inside a scrolling page, where a pinch or drag belongs to the page.
 */
@Composable
internal fun EvidencePhoto(
    assessment: BuildingAssessment,
    evidence: Evidence,
    imageLoader: EvidenceImageLoader?,
    modifier: Modifier = Modifier,
    findings: List<AssessmentFinding> = emptyList(),
    onOpenFinding: ((AssessmentFinding) -> Unit)? = null,
    selectedFindingId: String? = null,
    isReading: Boolean = false,
    zoomable: Boolean = true,
) {
    val pins =
        remember(
            evidence.id,
            assessment.observations,
            findings,
        ) { pinsFor(evidence.id, assessment.observations, findings) }
    val titles = remember(findings) { findings.associate { it.id to it.title } }
    // What a mark without a finding says when tapped: the observation itself.
    var shownObservationId by remember(evidence.id) { mutableStateOf<String?>(null) }
    val onPin: (PhotoPin) -> Unit = { pin ->
        val finding = findings.firstOrNull { it.id == pin.findingId }
        if (finding != null && onOpenFinding != null) onOpenFinding(finding) else shownObservationId = pin.observationId
    }
    val frame =
        Modifier
            .fillMaxWidth()
            .aspectRatio(PHOTO_ASPECT_RATIO)
            .clip(StructLensShapes.Card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    val illustration = DemoIllustration.of(evidence)
    val framedLoader = LocalFramedPhotoLoader.current
    val framed by produceState<Pair<ImageBitmap, Int>?>(initialValue = null, evidence, framedLoader) {
        value =
            if (illustration != null) {
                null
            } else {
                framedLoader?.load(evidence)?.let { photo -> photo.decodeOrNull()?.let { it to photo.orientation } }
            }
    }
    val loaded = framed
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs), modifier = modifier) {
        when {
            illustration != null -> {
                AnnotatedPhoto(
                    pins = pins,
                    imageWidth = DEMO_ILLUSTRATION_WIDTH,
                    imageHeight = DEMO_ILLUSTRATION_HEIGHT,
                    onPinClick = onPin,
                    modifier = frame,
                    selectedFindingId = selectedFindingId,
                    findingTitles = titles,
                    // Demo data is never shown as being analysed.
                    isReading = false,
                    zoomable = zoomable,
                ) { DemoIllustrationImage(illustration, ContentScale.Fit, Modifier.fillMaxSize()) }
                // The drawing must say that it is one.
                MonoLabel(stringResource(Res.string.evidence_demo_image))
            }

            loaded != null -> {
                AnnotatedPhoto(
                    bitmap = loaded.first,
                    orientation = loaded.second,
                    pins = pins,
                    onPinClick = onPin,
                    modifier = frame,
                    selectedFindingId = selectedFindingId,
                    findingTitles = titles,
                    isReading = isReading,
                    zoomable = zoomable,
                )
            }

            else -> {
                EvidenceImage(
                    evidence = evidence,
                    imageLoader = imageLoader,
                    contentDescription = evidence.caption ?: evidence.subject.label(),
                    placeholderLabel = stringResource(Res.string.evidence_no_image),
                    contentScale = ContentScale.Fit,
                    modifier = frame,
                )
            }
        }
        if (pins.isNotEmpty() && (illustration != null || loaded != null)) {
            Text(
                text = stringResource(Res.string.photo_marks_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        assessment.observations.firstOrNull { it.id == shownObservationId }?.let { observation ->
            Text(
                text = observation.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
