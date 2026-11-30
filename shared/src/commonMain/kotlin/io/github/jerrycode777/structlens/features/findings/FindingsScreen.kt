package io.github.jerrycode777.structlens.features.findings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.core.assessment.AssessmentResult
import io.github.jerrycode777.structlens.core.domain.AssessmentFinding
import io.github.jerrycode777.structlens.core.domain.BuildingAssessment
import io.github.jerrycode777.structlens.core.domain.InspectionPriority

private val TwoPaneMinWidth = 840.dp
private val CardShape = RoundedCornerShape(14.dp)

private const val DISCLAIMER =
    "StructLens provides preliminary structural screening and educational guidance. It does not certify " +
        "structural safety or replace an on-site assessment by a qualified structural engineer."

/** Findings of one assessment: a single column on phones, list and detail side by side on wide windows. */
@Composable
fun FindingsScreen(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    onBack: () -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf(result.findings.firstOrNull()?.id) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            if (maxWidth >= TwoPaneMinWidth) {
                Row(Modifier.fillMaxSize()) {
                    FindingList(
                        assessment = assessment,
                        result = result,
                        selectedId = selectedId,
                        expandSelected = false,
                        onSelect = { selectedId = it },
                        onBack = onBack,
                        modifier = Modifier.width(420.dp).fillMaxHeight(),
                    )
                    val selected = result.findings.firstOrNull { it.id == selectedId }
                    Box(Modifier.fillMaxSize().padding(top = 20.dp, end = 20.dp, bottom = 20.dp)) {
                        if (selected != null) {
                            Card(Modifier.fillMaxSize()) {
                                Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                                    FindingHeader(selected)
                                    FindingDetail(selected)
                                }
                            }
                        }
                    }
                }
            } else {
                FindingList(
                    assessment = assessment,
                    result = result,
                    selectedId = selectedId,
                    expandSelected = true,
                    onSelect = { selectedId = if (selectedId == it) null else it },
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun FindingList(
    assessment: BuildingAssessment,
    result: AssessmentResult,
    selectedId: String?,
    expandSelected: Boolean,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { AssessmentHeader(assessment, result.overallPriority, onBack) }
        items(result.findings, key = { it.id }) { finding ->
            val isSelected = finding.id == selectedId
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onSelect(finding.id) },
                highlighted = isSelected,
            ) {
                Column(Modifier.padding(16.dp)) {
                    FindingHeader(finding)
                    if (isSelected && expandSelected) FindingDetail(finding)
                }
            }
        }
        item {
            Text(
                text = DISCLAIMER,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun AssessmentHeader(
    assessment: BuildingAssessment,
    overallPriority: InspectionPriority,
    onBack: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
            Text("‹ Assessments")
        }
        Text(
            text = assessment.title.ifBlank { "Untitled building" },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (assessment.isDemo) {
            Text(
                text = "Demo data. This case is synthetic and was not produced by live AI analysis.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PriorityChip(overallPriority)
    }
}

@Composable
private fun FindingHeader(finding: AssessmentFinding) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PriorityChip(finding.priority)
        Text(
            text = finding.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = finding.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FindingDetail(finding: AssessmentFinding) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 16.dp)) {
        Section("Why it matters", listOf(finding.technicalBasis), bulleted = false)
        Section("Possible explanations", finding.hypotheses)
        Section("What we do not know", finding.missingInformation)
        Section("Limits of this screening", finding.limitations)
        Section("Recommended verification", listOf(finding.recommendedVerification), bulleted = false)
        Section("Based on", listOf(finding.sources.joinToString(separator = " · ") { it.label }), bulleted = false)
    }
}

@Composable
private fun Section(
    title: String,
    lines: List<String>,
    bulleted: Boolean = true,
) {
    if (lines.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        lines.forEach { line ->
            Text(
                text = if (bulleted) "•  $line" else line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun PriorityChip(priority: InspectionPriority) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .background(priority.color.copy(alpha = 0.12f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Box(Modifier.size(8.dp).background(priority.color, CircleShape))
        Text(
            text = priority.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable () -> Unit,
) {
    val borderColor =
        if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Surface(
        modifier = modifier,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        content = content,
    )
}
