package io.github.jerrycode777.structlens.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.Answer
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.BuildingProfile
import io.github.jerrycode777.structlens.core.domain.ConstructionMaterial
import io.github.jerrycode777.structlens.designsystem.BackButton
import io.github.jerrycode777.structlens.designsystem.ChoicePill
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.NumberStepper
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.SegmentedAnswer
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.findings.label

private const val MAX_STOREYS = 10

private val materialChoices =
    listOf(
        ConstructionMaterial.CONFINED_MASONRY,
        ConstructionMaterial.REINFORCED_CONCRETE,
        ConstructionMaterial.ADOBE,
        ConstructionMaterial.UNKNOWN,
    )

/** Building profile form. Every question accepts "Not sure", which is stored as unknown. */
@Composable
fun ProfileScreen(
    initial: BuildingAssessment,
    onBack: () -> Unit,
    onSave: (BuildingAssessment) -> Unit,
) {
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var profile by remember(initial.id) { mutableStateOf(initial.profile) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(Spacing.Xl),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                ) {
                    BackButton(contentDescription = "Back to assessments", onClick = onBack)
                    MonoLabel("BUILDING PROFILE")
                }
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                    Text(
                        text = "Tell us about the building",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "\"Not sure\" is a valid answer. We never guess for you.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("A name for this building") },
                    singleLine = true,
                    shape = StructLensShapes.Control,
                    modifier = Modifier.fillMaxWidth(),
                )

                Question("How many storeys does it have?") {
                    StoreyStepper(profile.storeys) { profile = profile.copy(storeys = it) }
                }
                Question("What is it mainly built of?") {
                    MaterialChips(profile.primaryMaterial) { profile = profile.copy(primaryMaterial = it) }
                }
                Question("Were floors added after the house was first built?") {
                    AnswerSelector(profile.hasVerticalExpansion) { profile = profile.copy(hasVerticalExpansion = it) }
                }
                if (profile.hasVerticalExpansion == Answer.YES) {
                    Question("Did an engineer check the original structure before adding them?") {
                        AnswerSelector(profile.expansionAssessedByEngineer) {
                            profile = profile.copy(expansionAssessedByEngineer = it)
                        }
                    }
                }
                Question("Do you know how the foundation was built?") {
                    AnswerSelector(profile.hasFoundationInformation) {
                        profile = profile.copy(hasFoundationInformation = it)
                    }
                    if (profile.hasFoundationInformation == Answer.UNKNOWN) {
                        Text(
                            text = "Recorded as unknown. It will appear in your report as something to find out.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                PrimaryButton(
                    text = "Save and see findings",
                    onClick = { onSave(initial.copy(title = title.trim(), profile = profile.normalized())) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** An answer about the expansion review is meaningless once the expansion itself is not a "yes". */
private fun BuildingProfile.normalized(): BuildingProfile =
    if (hasVerticalExpansion == Answer.YES) this else copy(expansionAssessedByEngineer = Answer.UNKNOWN)

@Composable
private fun Question(
    text: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}

@Composable
private fun StoreyStepper(
    storeys: Int?,
    onChange: (Int?) -> Unit,
) {
    NumberStepper(
        value = storeys,
        unknownLabel = "Not sure",
        decreaseDescription = "One storey less",
        increaseDescription = "One storey more",
        // Going below one storey returns to "not sure" rather than inventing a value.
        onDecrease = { onChange(storeys?.minus(1)?.takeIf { it >= 1 }) },
        onIncrease = { onChange(((storeys ?: 0) + 1).coerceAtMost(MAX_STOREYS)) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialChips(
    selected: ConstructionMaterial,
    onSelect: (ConstructionMaterial) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        modifier = Modifier.selectableGroup(),
    ) {
        materialChoices.forEach { material ->
            ChoicePill(label = material.label, selected = material == selected, onClick = { onSelect(material) })
        }
    }
}

@Composable
private fun AnswerSelector(
    selected: Answer,
    onSelect: (Answer) -> Unit,
) {
    SegmentedAnswer(options = Answer.entries, selected = selected, labelOf = { it.label }, onSelect = onSelect)
}

private val Answer.label: String
    get() =
        when (this) {
            Answer.YES -> "Yes"
            Answer.NO -> "No"
            Answer.UNKNOWN -> "Not sure"
        }
