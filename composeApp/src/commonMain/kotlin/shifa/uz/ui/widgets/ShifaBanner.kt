package shifa.uz.ui.widgets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.comingSoon
import shifa.composeapp.generated.resources.ic_alert_circle_16
import shifa.composeapp.generated.resources.ic_check_circle_16
import shifa.composeapp.generated.resources.ic_info_16
import shifa.composeapp.generated.resources.paymentCancelledSlotReleased
import shifa.composeapp.generated.resources.paymentPendingMessage
import shifa.composeapp.generated.resources.paymentStillPendingConfirmBooking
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
 * Inline feedback (errors, lockout, notices). No Figma component: styled like the feedback
 * notification. The Flutter app uses SnackBars; here errors stay until the next edit, and [Banners]
 * lets a success notice go after a few seconds. [actions] sit at the end (a saved receipt's Open and close).
 */
@Composable
fun ShifaBanner(
    text: String,
    icon: DrawableResource,
    type: ShifaBannerType,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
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
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = ShifaColors.Text.Primary)
        actions()
    }
}

// A status the patient still has to act on: a warning that stays.
private val PendingNotices =
    setOf(
        Res.string.paymentStillPendingConfirmBooking,
        Res.string.paymentCancelledSlotReleased,
        Res.string.paymentPendingMessage,
    )

// A notice reads as a success unless it reports something pending or unavailable (Flutter showed these orange).
internal fun noticeType(notice: StringResource) =
    if (notice in PendingNotices || notice == Res.string.comingSoon) {
        ShifaBannerType.Warning
    } else {
        ShifaBannerType.Success
    }

// Flutter's SnackBar time (06 §3.1).
internal const val NOTICE_MS = 4_000L

/**
 * A screen's error and notice, stacked. The error stays; the notice is a confirmation and fades out after
 * [NOTICE_MS], unless [noticeStays] (a status the user still has to act on). Once it has faded, [onNoticeGone]
 * lets the ViewModel clear it, so the same notice set again shows again.
 */
@Composable
internal fun Banners(
    error: StringResource?,
    notice: StringResource? = null,
    noticeType: ShifaBannerType = notice?.let(::noticeType) ?: ShifaBannerType.Success,
    noticeStays: Boolean = notice in PendingNotices,
    onNoticeGone: () -> Unit = {},
    noticeText: @Composable (StringResource) -> String = { stringResource(it) },
) {
    error?.let { ShifaBanner(stringResource(it), Res.drawable.ic_alert_circle_16, ShifaBannerType.Error) }
    notice?.let {
        var shown by rememberSaveable(it) { mutableStateOf(true) }
        val visibility = remember(it) { MutableTransitionState(shown) }
        // Previews and screenshots keep it, so they don't depend on how long a render takes.
        if (!noticeStays && !LocalInspectionMode.current) {
            LaunchedEffect(it) {
                if (shown) {
                    delay(NOTICE_MS)
                    shown = false
                    visibility.targetState = false
                }
                snapshotFlow { visibility.isIdle }.first { idle -> idle }
                onNoticeGone()
            }
        }
        AnimatedVisibility(visibility, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            ShifaBanner(
                noticeText(it),
                if (noticeType == ShifaBannerType.Success) Res.drawable.ic_check_circle_16 else Res.drawable.ic_info_16,
                noticeType,
            )
        }
    }
}
