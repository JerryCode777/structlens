package io.github.jerrycode777.structlens.features.findings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jerrycode777.structlens.designsystem.Dimens
import io.github.jerrycode777.structlens.designsystem.MonoLabel
import io.github.jerrycode777.structlens.designsystem.Spacing
import io.github.jerrycode777.structlens.designsystem.StructLensTheme
import io.github.jerrycode777.structlens.resources.Res
import io.github.jerrycode777.structlens.resources.finding_unclear_photo
import org.jetbrains.compose.resources.stringResource

/** Says in words, not by color alone, that a finding rests on a photo that could not be read well. */
@Composable
internal fun UnclearPhotoMarker(modifier: Modifier = Modifier) {
    val caution = StructLensTheme.palette.caution
    MonoLabel(
        text = stringResource(Res.string.finding_unclear_photo),
        color = caution.content,
        modifier =
            modifier
                .border(Dimens.Hairline, caution.accent, RoundedCornerShape(6.dp))
                .padding(horizontal = Spacing.Sm, vertical = Spacing.Xxs),
    )
}
