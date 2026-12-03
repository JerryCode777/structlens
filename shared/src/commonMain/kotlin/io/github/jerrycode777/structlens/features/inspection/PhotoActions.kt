package io.github.jerrycode777.structlens.features.inspection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.ElementType
import io.github.jerrycode777.structlens.core.domain.Evidence
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SecondaryButton
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.cancel
import io.github.jerrycode777.structlens.resources.inspection_choose_photo
import io.github.jerrycode777.structlens.resources.inspection_take_photo
import io.github.jerrycode777.structlens.resources.photo_add_another_body
import io.github.jerrycode777.structlens.resources.photo_add_another_title
import io.github.jerrycode777.structlens.resources.photo_choose_other
import io.github.jerrycode777.structlens.resources.photo_manage_title
import io.github.jerrycode777.structlens.resources.photo_remove
import io.github.jerrycode777.structlens.resources.photo_remove_confirm
import io.github.jerrycode777.structlens.resources.photo_remove_yes
import io.github.jerrycode777.structlens.resources.photo_replace_note
import io.github.jerrycode777.structlens.resources.photo_retake
import org.jetbrains.compose.resources.stringResource

private val ManageThumbnailSize = 44.dp

/**
 * What the owner can do with one photo they added: take or choose another in its place, or remove
 * it. Removing asks first, in place, because what was observed only in that photo goes with it.
 * Replacing keeps the old photo until the new one is saved, so a cancelled camera costs nothing.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PhotoActions(
    evidence: Evidence,
    session: InspectionSession,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable(evidence.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = modifier) {
        if (confirming) {
            Note(stringResource(Res.string.photo_remove_confirm))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                PrimaryButton(
                    text = stringResource(Res.string.photo_remove_yes),
                    onClick = {
                        confirming = false
                        session.removePhoto(evidence.id)
                    },
                    enabled = !session.isBusy,
                    modifier = Modifier.height(Dimens.SecondaryButtonHeight),
                )
                SecondaryButton(
                    text = stringResource(Res.string.cancel),
                    onClick = { confirming = false },
                    modifier = Modifier.height(Dimens.SecondaryButtonHeight),
                )
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
            ) {
                if (session.canTakePhoto) {
                    SecondaryButton(
                        text = stringResource(Res.string.photo_retake),
                        onClick = { session.replacePhoto(evidence, fromCamera = true) },
                        enabled = !session.isBusy,
                        modifier = Modifier.height(Dimens.SecondaryButtonHeight),
                    )
                }
                SecondaryButton(
                    text = stringResource(Res.string.photo_choose_other),
                    onClick = { session.replacePhoto(evidence, fromCamera = false) },
                    enabled = !session.isBusy,
                    modifier = Modifier.height(Dimens.SecondaryButtonHeight),
                )
                SecondaryButton(
                    text = stringResource(Res.string.photo_remove),
                    onClick = { confirming = true },
                    enabled = !session.isBusy,
                    modifier = Modifier.height(Dimens.SecondaryButtonHeight),
                )
            }
            Note(stringResource(Res.string.photo_replace_note))
        }
    }
}

/** Every photo of the assessment with its actions, for the layouts that have no photo pane of their own. */
@Composable
internal fun ManagePhotosCard(
    assessment: BuildingAssessment,
    session: InspectionSession,
    thumbnailLoader: EvidenceImageLoader?,
    modifier: Modifier = Modifier,
) {
    if (assessment.evidence.isEmpty()) return
    StructLensCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Lg), modifier = Modifier.padding(14.dp)) {
            MonoLabel(stringResource(Res.string.photo_manage_title))
            assessment.evidence.forEach { photo ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EvidenceImage(
                            evidence = photo,
                            imageLoader = thumbnailLoader,
                            contentDescription = photo.subject.label(),
                            modifier = Modifier.size(ManageThumbnailSize).clip(StructLensShapes.Inset),
                        )
                        Column {
                            Text(
                                text = photo.subject.label(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Note(photo.statusLabel())
                        }
                    }
                    PhotoActions(photo, session)
                }
            }
        }
    }
}

/**
 * Offered once every requested part has a photo, so adding one more is always possible: the owner
 * chooses what the photo is of, then takes or picks it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddAnotherPhotoCard(
    subjects: List<ElementType>,
    session: InspectionSession,
    modifier: Modifier = Modifier,
) {
    if (subjects.isEmpty()) return
    var chosenName by rememberSaveable { mutableStateOf(subjects.first().name) }
    val chosen = subjects.firstOrNull { it.name == chosenName } ?: subjects.first()
    StructLensCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(14.dp)) {
            MonoLabel(stringResource(Res.string.photo_add_another_title))
            Note(stringResource(Res.string.photo_add_another_body))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
                modifier = Modifier.selectableGroup(),
            ) {
                subjects.forEach { subject ->
                    ChoicePill(label = subject.label(), selected = subject == chosen, onClick = {
                        chosenName =
                            subject.name
                    })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                if (session.canTakePhoto) {
                    PrimaryButton(
                        text = stringResource(Res.string.inspection_take_photo),
                        onClick = { session.takePhoto(chosen) },
                        enabled = !session.isBusy,
                        modifier = Modifier.weight(1f).height(Dimens.SecondaryButtonHeight),
                    )
                }
                SecondaryButton(
                    text = stringResource(Res.string.inspection_choose_photo),
                    onClick = { session.choosePhoto(chosen) },
                    enabled = !session.isBusy,
                    modifier = Modifier.weight(1f).height(Dimens.SecondaryButtonHeight),
                )
            }
        }
    }
}
