package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.domain.BuildingLocation
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.location.LocationPicker
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.examples_show
import io.github.jerrycode777.structlens.resources.plan_entry_edit
import io.github.jerrycode777.structlens.resources.plan_entry_open
import io.github.jerrycode777.structlens.resources.profile_q_material
import io.github.jerrycode777.structlens.resources.profile_q_storeys
import io.github.jerrycode777.structlens.resources.quick_add_details
import io.github.jerrycode777.structlens.resources.quick_body
import io.github.jerrycode777.structlens.resources.quick_complete_details
import io.github.jerrycode777.structlens.resources.quick_place
import io.github.jerrycode777.structlens.resources.quick_place_choose
import io.github.jerrycode777.structlens.resources.quick_place_hide
import io.github.jerrycode777.structlens.resources.quick_title
import org.jetbrains.compose.resources.stringResource

/**
 * Answering the two facts the screening cannot do without, in place.
 *
 * @param onChange saves the profile with the new answer at once; there is no form to submit.
 * @param onDeclare saves what the owner confirmed after choosing an example home.
 * @param onAddDetails opens the full profile form.
 */
@Immutable
class QuickProfile(
    val onChange: (BuildingProfile) -> Unit,
    val onDeclare: (HomeDeclaration) -> Unit,
    val onAddDetails: () -> Unit,
    /** Opens the floor plan sketch; null where there is none to draw. */
    val onOpenPlan: (() -> Unit)? = null,
    /** Saves where the building is; null where the place cannot be changed here. */
    val onPlace: ((BuildingLocation) -> Unit)? = null,
    /**
     * True where the card shares a narrow column with something that matters more: it then only says
     * what is missing and leads to the details, instead of asking everything in place.
     */
    val compact: Boolean = false,
)

/** True while the material or the number of storeys is unknown: what the incomplete-profile rule looks at. */
internal val BuildingProfile.lacksDecisiveFacts: Boolean
    get() = primaryMaterial == ConstructionMaterial.UNKNOWN || storeys == null

/**
 * Shown after the first result instead of a form before it. While neither fact is known it offers
 * the example homes, the faster way to both; "none of these" leads to the two questions, each asked
 * only while it is unknown. It turns "insufficient information" into the next step. The card goes
 * away once both are known; the full form stays one tap away.
 *
 * @param examplesFirst false where the card shares the screen with something that matters more: the
 *   examples then wait behind "See the examples" and the two questions are shown.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickProfileCard(
    profile: BuildingProfile,
    quick: QuickProfile,
    modifier: Modifier = Modifier,
    hasPlan: Boolean = false,
    examplesFirst: Boolean = true,
) {
    if (!profile.lacksDecisiveFacts) return
    val nothingKnown = profile.primaryMaterial == ConstructionMaterial.UNKNOWN && profile.storeys == null
    // The examples lead while nothing is known; afterwards they stay one tap away.
    var showExamples by rememberSaveable { mutableStateOf(nothingKnown && examplesFirst) }
    var showPlace by rememberSaveable { mutableStateOf(false) }
    StructLensCard(modifier = modifier.fillMaxWidth(), highlighted = true) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg), modifier = Modifier.padding(Spacing.Lg)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Text(
                    text = stringResource(Res.string.quick_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(Res.string.quick_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (quick.compact) {
                // One way on, to the step where all of it is asked.
                PrimaryButton(
                    text = stringResource(Res.string.quick_complete_details),
                    onClick = quick.onAddDetails,
                    modifier = Modifier.fillMaxWidth(),
                )
                return@Column
            }
            if (showExamples) {
                HomeExampleGallery(onDeclare = quick.onDeclare, onNone = { showExamples = false })
            } else {
                if (profile.primaryMaterial == ConstructionMaterial.UNKNOWN) {
                    Question(stringResource(Res.string.profile_q_material)) {
                        MaterialChoices(profile.primaryMaterial) { quick.onChange(profile.copy(primaryMaterial = it)) }
                    }
                }
                if (profile.storeys == null) {
                    Question(stringResource(Res.string.profile_q_storeys)) {
                        StoreysStepper(profile.storeys) { quick.onChange(profile.copy(storeys = it)) }
                    }
                }
            }
            // The third quick thing: where it is. Asked while unknown, and opened only on request.
            val onPlace = quick.onPlace
            val place = profile.declaredPlace
            if (onPlace != null && (place.isEmpty || showPlace)) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    Text(
                        text = stringResource(Res.string.quick_place),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (showPlace) LocationPicker(location = place, onLocationChange = onPlace)
                    SecondaryButton(
                        text =
                            stringResource(
                                if (showPlace) Res.string.quick_place_hide else Res.string.quick_place_choose,
                            ),
                        onClick = { showPlace = !showPlace },
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                if (!showExamples) {
                    SecondaryButton(text = stringResource(Res.string.examples_show), onClick = { showExamples = true })
                }
                SecondaryButton(text = stringResource(Res.string.quick_add_details), onClick = quick.onAddDetails)
                // The other thing only the owner can add: what the home looks like from above.
                quick.onOpenPlan?.let { openPlan ->
                    SecondaryButton(
                        text = stringResource(if (hasPlan) Res.string.plan_entry_edit else Res.string.plan_entry_open),
                        onClick = openPlan,
                    )
                }
            }
        }
    }
}
