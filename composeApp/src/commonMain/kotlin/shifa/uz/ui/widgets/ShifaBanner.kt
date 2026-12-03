package shifa.uz.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.ic_alert_circle_16
import shifa.composeapp.generated.resources.ic_check_circle_16
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaRadius
import shifa.uz.ui.theme.ShifaSize
import shifa.uz.ui.theme.ShifaSpacing

enum class ShifaBannerType(
    internal val bg: Color,
    internal val border: Color,
    internal val tint: Color,
) {
    Error(ShifaColors.Bg.ErrorSubtle, ShifaColors.Border.Error, ShifaColors.Icon.Error),
    Warning(ShifaColors.Bg.WarningSubtle, ShifaColors.Border.Warning, ShifaColors.Icon.Warning),
    Success(ShifaColors.Bg.SuccessSubtle, ShifaColors.Border.Success, ShifaColors.Icon.Brand),
}

/**
 * Inline form feedback (errors, lockout, notices). No Figma component: styled like the feedback
 * notification. The Flutter app uses SnackBars; inline stays until the next edit.
 */
@Composable
fun ShifaBanner(
    text: String,
    icon: DrawableResource,
    type: ShifaBannerType,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(ShifaRadius.ControlMd)
            .background(type.bg)
            .border(ShifaSize.S2, type.border, ShifaRadius.ControlMd)
            .padding(ShifaSpacing.Inset.Sm),
        horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = type.tint)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = ShifaColors.Text.Primary)
    }
}

/** A screen's error and success notice, stacked. */
@Composable
internal fun Banners(
    error: StringResource?,
    notice: StringResource? = null,
) {
    error?.let { ShifaBanner(stringResource(it), Res.drawable.ic_alert_circle_16, ShifaBannerType.Error) }
    notice?.let { ShifaBanner(stringResource(it), Res.drawable.ic_check_circle_16, ShifaBannerType.Success) }
}
