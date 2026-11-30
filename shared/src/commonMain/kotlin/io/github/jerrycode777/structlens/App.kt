package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.jerrycode777.structlens.core.evidence.EvidencePhotoStore
import io.github.jerrycode777.structlens.core.storage.AssessmentStore
import io.github.jerrycode777.structlens.core.storage.FileAssessmentRepository
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.assessments.AssessmentsScreen
import io.github.jerrycode777.structlens.features.findings.FindingsScreen
import io.github.jerrycode777.structlens.features.profile.ProfileScreen
import kotlinx.coroutines.launch
import kotlinx.io.files.Path

private sealed interface Screen {
    data object Assessments : Screen

    data class Profile(
        val assessmentId: String?,
    ) : Screen

    data class Findings(
        val assessmentId: String,
    ) : Screen
}

/**
 * Single entry point shared by every platform. The platform only says where files may be stored.
 */
@Composable
fun App(dataDirectory: String) {
    val store =
        remember(dataDirectory) {
            val directory = Path(dataDirectory)
            AssessmentStore(
                repository = FileAssessmentRepository(directory),
                attachments = EvidencePhotoStore(directory)::deleteAll,
            )
        }
    val assessments by store.assessments.collectAsState()
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf<Screen>(Screen.Assessments) }

    LaunchedEffect(store) { store.load() }

    StructLensTheme {
        when (val current = screen) {
            Screen.Assessments -> {
                AssessmentsScreen(
                    assessments = assessments,
                    priorityOf = { store.evaluate(it).overallPriority },
                    onOpen = { screen = Screen.Findings(it.id) },
                    onNew = { screen = Screen.Profile(assessmentId = null) },
                )
            }

            is Screen.Profile -> {
                ProfileScreen(
                    initial = current.assessmentId?.let(store::find) ?: remember(current) { store.newAssessment() },
                    onBack = { screen = Screen.Assessments },
                    onSave = { assessment ->
                        scope.launch {
                            store.save(assessment)
                            screen = Screen.Findings(assessment.id)
                        }
                    },
                )
            }

            is Screen.Findings -> {
                val assessment = assessments.firstOrNull { it.id == current.assessmentId }
                if (assessment == null) {
                    screen = Screen.Assessments
                } else {
                    FindingsScreen(
                        assessment = assessment,
                        result = remember(assessment) { store.evaluate(assessment) },
                        onBack = { screen = Screen.Assessments },
                    )
                }
            }
        }
    }
}
