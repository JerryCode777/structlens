package io.github.jerrycode777.structlens.features.building

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.sketch_caption
import io.github.jerrycode777.structlens.resources.sketch_join_storeys
import io.github.jerrycode777.structlens.resources.sketch_reset_view
import io.github.jerrycode777.structlens.resources.sketch_separate_storeys
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val ASSEMBLY_MILLIS = 2400
private const val PULSES = 3
private const val PULSE_MILLIS = 900
private const val PIN_RADIUS_DP = 11f

/** A pin's touch area: wider than the pin, never wide enough to reach its neighbour. */
private const val PIN_TOUCH_DP = 2 * PIN_RADIUS_DP + 6f
private const val PIN_SPACING_DP = 2 * PIN_RADIUS_DP + 6f

/** Widest the building gets; beyond it the lines only get thicker without showing more. */
internal const val MAX_SKETCH_WIDTH_DP = 560f

/** Widest the drawing gets when finding titles are shown in gutters beside the building. */
internal const val MAX_LABELLED_WIDTH_DP = 980f

/** A change settles like something with weight: quickly, with a little overshoot. */
private val ChangeSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 140f)

/**
 * The sketch of what is known about one home: a small 3D scene that can be turned, with its
 * controls, its legend and its caption.
 *
 * It is built from [assessment] and the [result] the rule engine gave for it, and from nothing else:
 * a crisp edge was seen in a photograph, a dotted one was declared or photographed unclearly, a
 * dashed grey one is unknown, and dashed amber is a storey declared as added. A part nobody has seen
 * stays a translucent wireframe however the sketch is turned or lit. It is not a survey, a design
 * model or a calculation, and the caption says so.
 *
 * The first time it is shown the building assembles itself: the ground, the storeys rising, the
 * walls filling in, the openings, the pins. After that, pass a new [assessment] and [result] and
 * only what changed moves. With [animated] false, or when the system asks for reduced motion,
 * everything shows at once in its final state.
 *
 * Dragging sideways turns the building; the page still scrolls vertically over it. A long press
 * followed by a drag also tilts it, two fingers zoom, and a double tap resets the view. Do not put
 * it in a row or pager that scrolls sideways unless [interactive] is false.
 *
 * Where it is at least 760 dp wide and [showLabels] is true, each finding's title is shown beside
 * the building, joined to its pin by a thin line; when the titles do not fit without overlapping,
 * none is shown.
 *
 * It can be measured with intrinsic sizes (inside a `FlowRow`, or with `IntrinsicSize`): it does not
 * use subcomposition.
 *
 * @param selectedFindingId the finding whose pin is emphasised; the view turns to show its part of the building.
 * @param style [SketchStyle.ILLUSTRATION] draws a kind of home instead of this home: solid and neutral, with
 *   no evidence states, pins, legend or caption, since nothing in it is about what is known.
 * @param contentDescription what a screen reader says for the drawing. Null, the default, describes
 *   the scene in words; an empty string leaves the drawing out of the accessibility tree, for a
 *   caller that describes it itself.
 * @param showCaption false where the caller says elsewhere that this is a sketch and not a survey.
 * @param showLegend false where the sketch is a small illustration and the legend is shown elsewhere.
 * @param showControls false to leave out the buttons that lift the storeys apart and reset the view.
 * @param showLabels false to never show finding titles beside the building, however wide it is.
 * @param interactive false for a sketch that is only looked at, such as a card that is itself pressed:
 *   it installs no pointer input at all, so taps and drags go to whatever contains it, and its pins
 *   cannot be pressed.
 * @param footprint the outline on the ground; by default the owner's plan when there is one in one piece,
 *   and otherwise a placeholder rectangle.
 * @param onFindingClick called with the finding id when a pin is tapped; null makes the pins inert.
 */
@Composable
fun BuildingSketch(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
    animated: Boolean = true,
    style: SketchStyle = SketchStyle.EVIDENCE,
    contentDescription: String? = null,
    showCaption: Boolean = true,
    showLegend: Boolean = true,
    showControls: Boolean = true,
    showLabels: Boolean = true,
    interactive: Boolean = true,
    footprint: Footprint = footprintFor(assessment),
    onFindingClick: ((String) -> Unit)? = null,
) {
    BuildingSketch(
        assessment,
        result,
        remember { SketchView() },
        modifier,
        selectedFindingId,
        animated,
        style,
        contentDescription,
        showCaption,
        showLegend,
        showControls,
        showLabels,
        interactive,
        footprint,
        onFindingClick,
    )
}

/** [BuildingSketch] with its camera handed in, so a test can read where the view is. */
@Composable
internal fun BuildingSketch(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    view: SketchView,
    modifier: Modifier = Modifier,
    selectedFindingId: String? = null,
    animated: Boolean = true,
    style: SketchStyle = SketchStyle.EVIDENCE,
    contentDescription: String? = null,
    showCaption: Boolean = true,
    showLegend: Boolean = true,
    showControls: Boolean = true,
    showLabels: Boolean = true,
    interactive: Boolean = true,
    footprint: Footprint = footprintFor(assessment),
    onFindingClick: ((String) -> Unit)? = null,
) {
    val evidence = style == SketchStyle.EVIDENCE
    val scene =
        remember(assessment, result, footprint, style) {
            buildingSceneOf(assessment, result, footprint).let { if (evidence) it else it.asIllustration() }
        }
    val moves = animated && remember { !systemPrefersReducedMotion() }
    var exploded by rememberSaveable { mutableStateOf(false) }
    val material = assessment.profile.primaryMaterial.takeIf { it != ConstructionMaterial.UNKNOWN }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = modifier) {
        SceneCanvas(
            scene = scene,
            material = material,
            description = contentDescription ?: sceneDescription(scene),
            labelled = evidence,
            showLabels = showLabels && evidence,
            interactive = interactive,
            view = view,
            exploded = exploded,
            selectedFindingId = selectedFindingId,
            animated = moves,
            onFindingClick = onFindingClick.takeIf { interactive },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (showControls) {
            val scope = rememberCoroutineScope()
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                // Lifting one storey apart from nothing shows nothing.
                if (scene.drawnStoreys > 1) {
                    TextButton(onClick = { exploded = !exploded }) {
                        Text(
                            stringResource(
                                if (exploded) Res.string.sketch_join_storeys else Res.string.sketch_separate_storeys,
                            ),
                        )
                    }
                }
                TextButton(onClick = { scope.launch { view.reset(moves) } }) {
                    Text(stringResource(Res.string.sketch_reset_view))
                }
            }
        }
        // The legend and the caption are about what is known of one home; an illustration is not.
        if (showLegend && evidence) SketchLegend()
        if (showCaption && evidence) {
            Text(
                text = stringResource(Res.string.sketch_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
