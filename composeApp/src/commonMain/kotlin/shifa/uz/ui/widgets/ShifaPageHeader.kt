package shifa.uz.ui.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.back
import shifa.composeapp.generated.resources.ic_arrow_left_16
import shifa.composeapp.generated.resources.ic_bell_16
import shifa.composeapp.generated.resources.ic_check_square_16
import shifa.composeapp.generated.resources.ic_more_vertical_16
import shifa.composeapp.generated.resources.more
import shifa.composeapp.generated.resources.notifications
import shifa.composeapp.generated.resources.profile
import shifa.composeapp.generated.resources.select
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaDimens
import shifa.uz.ui.theme.ShifaRadius
import shifa.uz.ui.theme.ShifaSize
import shifa.uz.ui.theme.ShifaSpacing

/** Figma page-header, page = main: the 32 title on every tab. */
@Composable
fun ShifaMainHeader(
    title: String,
    modifier: Modifier = Modifier,
    avatarUrl: String? = null,
    onNotifications: (() -> Unit)? = null,
    onAvatar: (() -> Unit)? = null,
    notificationCount: Int = 0,
) {
    Row(
        modifier.fillMaxWidth().height(ShifaSize.S100).padding(horizontal = ShifaSpacing.Inset.Md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderTitle(title, MaterialTheme.typography.headlineLarge, Modifier.weight(1f, fill = false))
        Row(
            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            onNotifications?.let {
                // Figma's header has no badge; the unread count (N2) is the notification-bubble.
                BadgedBox(badge = { if (notificationCount > 0) ShifaNotificationBubble(notificationCount) }) {
                    ShifaActionButton(
                        it,
                        icon = Res.drawable.ic_bell_16,
                        contentDescription = stringResource(Res.string.notifications),
                        secondary = true,
                    )
                }
            }
            // The avatar opens Profile: a button with that name (the photo itself is decorative).
            val profileLabel = stringResource(Res.string.profile)
            ShifaAvatar(
                avatarUrl,
                ShifaDimens.PageHeaderAvatar,
                Modifier.clip(ShifaRadius.Full).then(
                    if (onAvatar != null) {
                        Modifier
                            .clickable(role = Role.Button, onClick = onAvatar)
                            .semantics { contentDescription = profileLabel }
                    } else {
                        Modifier
                    },
                ),
                placeholder = ShifaColors.Icon.Primary,
            )
        }
    }
}

/**
 * Figma page-header, page = sub. Each action shows only when its callback is set; [avatar] puts a chat's photo before
 * the title. [checkLabel] names the check action for screen readers. The title is centred on the full width, clear of
 * the wider side's buttons by Gap.Md, so it sits in the same place with or without actions and a long one ellipsises.
 */
@Composable
fun ShifaSubHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onCheck: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    avatar: Boolean = false,
    avatarUrl: String? = null,
    checkLabel: String = stringResource(Res.string.select),
) {
    val buttons = maxOf(if (onBack != null) 1 else 0, listOfNotNull(onCheck, onMore).size)
    val side = (ShifaDimens.IconActionButton + ShifaSpacing.Gap.Md) * buttons
    Box(modifier.fillMaxWidth().height(ShifaSize.S64).padding(horizontal = ShifaSpacing.Inset.Md)) {
        onBack?.let {
            ShifaActionButton(
                it,
                Modifier.align(Alignment.CenterStart),
                icon = Res.drawable.ic_arrow_left_16,
                contentDescription = stringResource(Res.string.back),
                secondary = true,
            )
        }
        val middle = Modifier.align(Alignment.Center).padding(horizontal = side)
        if (avatar) {
            Row(
                middle,
                horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShifaAvatar(avatarUrl, ShifaDimens.SubHeaderAvatar, placeholder = ShifaColors.Icon.Primary)
                HeaderTitle(title, MaterialTheme.typography.headlineSmall, Modifier.weight(1f, fill = false))
            }
        } else {
            HeaderTitle(title, MaterialTheme.typography.headlineSmall, middle)
        }
        Row(
            Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            onCheck?.let {
                ShifaActionButton(
                    it,
                    icon = Res.drawable.ic_check_square_16,
                    contentDescription = checkLabel,
                    secondary = true,
                )
            }
            onMore?.let {
                // Same as a secondary action-button, without the background.
                Box(
                    Modifier
                        .clip(ShifaRadius.Full)
                        .clickable(role = Role.Button, onClick = it)
                        .padding(ShifaSpacing.Inset.Xs),
                ) {
                    Icon(
                        painterResource(Res.drawable.ic_more_vertical_16),
                        stringResource(Res.string.more),
                        tint = ShifaColors.Icon.Primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderTitle(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) = Text(
    text,
    modifier,
    style = style,
    color = ShifaColors.Text.Primary,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)
