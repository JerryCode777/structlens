package io.github.jerrycode777.structlens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.jerrycode777.structlens.core.assessment.StructuralRuleEngine
import io.github.jerrycode777.structlens.core.demo.DemoAssessments
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.features.findings.FindingsScreen

/** Single entry point shared by every platform. */
@Composable
fun App() {
    StructLensTheme {
        val assessment = DemoAssessments.unverifiedExpansion
        val result = remember(assessment) { StructuralRuleEngine().evaluate(assessment) }
        FindingsScreen(assessment = assessment, result = result)
    }
}
