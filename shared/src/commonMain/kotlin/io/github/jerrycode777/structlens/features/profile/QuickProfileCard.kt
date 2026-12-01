package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.profile_q_material
import io.github.jerrycode777.structlens.resources.profile_q_storeys
import io.github.jerrycode777.structlens.resources.quick_add_details
import io.github.jerrycode777.structlens.resources.quick_body
import io.github.jerrycode777.structlens.resources.quick_title
import org.jetbrains.compose.resources.stringResource

/**
 * Answering the two facts the screening cannot do without, in place.
 *
 * @param onChange saves the profile with the new answer at once; there is no form to submit.
 * @param onAddDetails opens the full profile form.
 */
@Immutable
class QuickProfile(
    val onChange: (BuildingProfile) -> Unit,
    val onAddDetails: () -> Unit,
)

/** True while the material or the number of storeys is unknown: what the incomplete-profile rule looks at. */
internal val BuildingProfile.lacksDecisiveFacts: Boolean
    get() = primaryMaterial == ConstructionMaterial.UNKNOWN || storeys == null

/**
 * Shown after the first result instead of a form before it: the material and the number of
 * storeys, each asked only while it is unknown. It turns "insufficient information" into the next
 * step. The card goes away once both are known; the full form stays one tap away.
 */
@Composable
internal fun QuickProfileCard(
    profile: BuildingProfile,
    quick: QuickProfile,
    modifier: Modifier = Modifier,
) {
    if (!profile.lacksDecisiveFacts) return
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
            SecondaryButton(text = stringResource(Res.string.quick_add_details), onClick = quick.onAddDetails)
        }
    }
}
