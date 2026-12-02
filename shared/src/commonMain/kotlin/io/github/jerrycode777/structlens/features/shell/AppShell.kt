package io.github.jerrycode777.structlens.features.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.BrandLockup
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensColors
import io.github.jerrycode777.structlens.designsystem.StructLensShapes
import io.github.jerrycode777.structlens.features.settings.AppLanguage
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.app_name
import io.github.jerrycode777.structlens.resources.disclaimer_short
import io.github.jerrycode777.structlens.resources.language_group
import io.github.jerrycode777.structlens.resources.nav_assessment_sections
import io.github.jerrycode777.structlens.resources.nav_main
import org.jetbrains.compose.resources.stringResource

private val RailWidth = 220.dp
private val ToggleKeyShape = RoundedCornerShape(9.dp)

/** One entry of the navigation rail. [badge] is a short count shown at the end of the row. */
data class RailItem(
    val key: String,
    val label: String,
    val badge: String? = null,
)

/**
 * Left navigation of wide windows: brand, destinations, language and the standing disclaimer.
 * The caller paints the ink background, so it can extend under the system bars.
 */
@Composable
fun NavigationRail(
    items: List<RailItem>,
    selectedKey: String?,
    language: AppLanguage,
    onSelect: (RailItem) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navigationLabel = stringResource(Res.string.nav_main)
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
        modifier =
            modifier
                .width(RailWidth)
                .fillMaxHeight()
                // A hairline on the content side keeps the rail distinct when the page is dark too.
                .drawBehind {
                    drawLine(
                        color = StructLensColors.InkBorder,
                        start = Offset(size.width, 0f),
                        end = Offset(size.width, size.height),
                        strokeWidth = Dimens.Hairline.toPx(),
                    )
                }.padding(horizontal = Spacing.Lg, vertical = Spacing.Xxl),
    ) {
        // Destinations scroll on short windows; the language switch and the disclaimer never leave the screen.
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.Xxl),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        ) {
            BrandLockup(
                name = stringResource(Res.string.app_name),
                ringColor = StructLensColors.OnInk,
                frameColor = StructLensColors.InkAccent,
                modifier = Modifier.padding(horizontal = Spacing.Sm),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.Xxs),
                modifier = Modifier.selectableGroup().semantics { contentDescription = navigationLabel },
            ) {
                items.forEach { item ->
                    RailRow(item = item, selected = item.key == selectedKey, onClick = { onSelect(item) })
                }
            }
        }
        LanguageToggle(
            language = language,
            onLanguageChange = onLanguageChange,
            modifier = Modifier.padding(horizontal = Spacing.Sm),
        )
        Text(
            text = stringResource(Res.string.disclaimer_short),
            style = MaterialTheme.typography.bodySmall,
            color = StructLensColors.OnInkSubtle,
            modifier = Modifier.padding(horizontal = Spacing.Sm),
        )
    }
}

@Composable
private fun RailRow(
    item: RailItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(Dimens.TouchTarget)
                .clip(StructLensShapes.Inset)
                .background(if (selected) StructLensColors.InkRaised else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                .padding(horizontal = Spacing.Md),
    ) {
        Text(
            text = item.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) StructLensColors.OnInk else StructLensColors.OnInkMuted,
        )
        if (item.badge != null) {
            Text(
                text = item.badge,
                style = MaterialTheme.typography.labelSmall,
                color = StructLensColors.Ink,
                modifier =
                    Modifier
                        .background(StructLensColors.OnInkSubtle, StructLensShapes.Pill)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

/** Compact EN / ES switch for ink surfaces. Language codes are not translated. */
@Composable
fun LanguageToggle(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groupLabel = stringResource(Res.string.language_group)
    Row(
        modifier =
            modifier
                .border(Dimens.Hairline, StructLensColors.InkBorder, StructLensShapes.Control)
                .padding(3.dp)
                .selectableGroup()
                .semantics { contentDescription = groupLabel },
    ) {
        AppLanguage.entries.forEach { option ->
            val selected = option == language
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(width = Dimens.TouchTarget, height = Dimens.TouchTarget)
                        .clip(ToggleKeyShape)
                        .background(if (selected) StructLensColors.OnInk else Color.Transparent)
                        .selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = { onLanguageChange(option) },
                        ),
            ) {
                Text(
                    text = option.tag.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) StructLensColors.Ink else StructLensColors.OnInkMuted,
                )
            }
        }
    }
}

/**
 * The sections of the open assessment along the bottom of a narrow window, where there is no rail:
 * the same destinations in the same order. It scrolls sideways when they do not all fit.
 */
@Composable
fun SectionBar(
    items: List<RailItem>,
    selectedKey: String?,
    onSelect: (RailItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val description = stringResource(Res.string.nav_assessment_sections)
    Column(modifier.fillMaxWidth().background(scheme.surface)) {
        Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(scheme.outlineVariant))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Xxs),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .selectableGroup()
                    .semantics { contentDescription = description }
                    .padding(horizontal = Spacing.Sm, vertical = Spacing.Xs),
        ) {
            items.forEach { item ->
                val selected = item.key == selectedKey
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                    modifier =
                        Modifier
                            .clip(StructLensShapes.Control)
                            .background(if (selected) scheme.primaryContainer else Color.Transparent)
                            .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(item) })
                            .heightIn(min = Dimens.TouchTarget)
                            .padding(horizontal = Spacing.Md),
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    )
                    item.badge?.let { MonoLabel(it) }
                }
            }
        }
    }
}
