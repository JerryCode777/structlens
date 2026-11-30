package io.github.jerrycode777.structlens.features.assessments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.InspectionPriority
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.PrimaryButton
import io.github.jerrycode777.structlens.designsystem.PriorityChip
import io.github.jerrycode777.structlens.designsystem.StructLensCard
import io.github.jerrycode777.structlens.features.findings.label

/** Home screen: every saved assessment plus the labelled demo case, as an adaptive grid. */
@Composable
fun AssessmentsScreen(
    assessments: List<BuildingAssessment>,
    priorityOf: (BuildingAssessment) -> InspectionPriority,
    onOpen: (BuildingAssessment) -> Unit,
    onNew: () -> Unit,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Header() }
            items(assessments, key = { it.id }) { assessment ->
                AssessmentCard(assessment, priorityOf(assessment), onClick = { onOpen(assessment) })
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 8.dp)) {
                    PrimaryButton(text = "New assessment", onClick = onNew, modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Preliminary screening and guidance. Not a safety certificate.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        Text(
            text = "StructLens",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Your assessments",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "A first look at your home, with photos and a short conversation.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AssessmentCard(
    assessment: BuildingAssessment,
    priority: InspectionPriority,
    onClick: () -> Unit,
) {
    StructLensCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
            if (assessment.isDemo) {
                MonoLabel("DEMO DATA")
            }
            Text(
                text = assessment.title.ifBlank { "Untitled building" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = summaryOf(assessment),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PriorityChip(priority, priority.label)
        }
    }
}

private fun summaryOf(assessment: BuildingAssessment): String {
    val profile = assessment.profile
    val place = listOfNotNull(profile.region, profile.country).joinToString(", ")
    val photos = assessment.evidence.size
    return listOf(place, profile.primaryMaterial.label, "$photos photos")
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}
