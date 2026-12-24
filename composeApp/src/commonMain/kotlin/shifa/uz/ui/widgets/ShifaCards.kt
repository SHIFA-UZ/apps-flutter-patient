package shifa.uz.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.ic_activity_16
import shifa.composeapp.generated.resources.ic_alert_circle_16
import shifa.composeapp.generated.resources.ic_briefcase_16
import shifa.composeapp.generated.resources.ic_calendar_12
import shifa.composeapp.generated.resources.ic_check_16
import shifa.composeapp.generated.resources.ic_check_circle_16
import shifa.composeapp.generated.resources.ic_checkbox_24
import shifa.composeapp.generated.resources.ic_checkbox_checked_24
import shifa.composeapp.generated.resources.ic_chevron_down_16
import shifa.composeapp.generated.resources.ic_chevron_right_16
import shifa.composeapp.generated.resources.ic_chevron_up_16
import shifa.composeapp.generated.resources.ic_clock_12
import shifa.composeapp.generated.resources.ic_clock_16
import shifa.composeapp.generated.resources.ic_star_12
import shifa.composeapp.generated.resources.ic_target_16
import shifa.composeapp.generated.resources.ic_verified_20
import shifa.composeapp.generated.resources.ic_video_12
import shifa.composeapp.generated.resources.ic_zap_16
import shifa.composeapp.generated.resources.img_certificate
import shifa.composeapp.generated.resources.img_click_logo
import shifa.composeapp.generated.resources.img_documents
import shifa.composeapp.generated.resources.img_shifa_ai_header
import shifa.composeapp.generated.resources.img_stripe_logo
import shifa.composeapp.generated.resources.verified
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaDimens
import shifa.uz.ui.theme.ShifaRadius
import shifa.uz.ui.theme.ShifaShadow
import shifa.uz.ui.theme.ShifaSize
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.theme.ShifaTextStyles
import shifa.uz.ui.theme.lineBox

/** Figma upcoming-appointment-card. [joinText] shows the Join action-button (Now variants); no [shadow] on a full-page list. */
@Composable
fun ShifaUpcomingAppointmentCard(
    doctorName: String,
    subtitle: String,
    time: String,
    modifier: Modifier = Modifier,
    avatarUrl: String? = null,
    video: Boolean = false,
    joinText: String? = null,
    onJoin: () -> Unit = {},
    shadow: Boolean = true,
    onClick: (() -> Unit)? = null,
) = AppointmentCard(doctorName, subtitle, time, avatarUrl, video, modifier, onClick, shadow) {
    joinText?.let {
        Box(Modifier.height(ShifaDimens.AppointmentActionHeight), contentAlignment = Alignment.Center) {
            ShifaActionButton(onClick = onJoin, text = it)
        }
    }
}

enum class ShifaAppointmentStatus(
    internal val bg: Color,
    internal val icon: DrawableResource,
    internal val tint: Color,
) {
    Successful(ShifaColors.Bg.SuccessSubtle, Res.drawable.ic_check_16, ShifaColors.Icon.Brand),
    Warning(ShifaColors.Bg.WarningSubtle, Res.drawable.ic_clock_16, ShifaColors.Icon.Warning),
    Error(ShifaColors.Bg.ErrorSubtle, Res.drawable.ic_alert_circle_16, ShifaColors.Icon.Error),
}

/**
 * Figma past-appointment-card. Figma drops the [shadow] on a full-page list. [link]: a chevron instead of the status,
 * where the card leads to the visit (a document's From Appointment, 1921:23602). [statusLabel] names the status
 * badge for screen readers ("Cancelled"): [status] is only its colour.
 * Not in Figma, for a payment row (Billing History): [amount] on its own line under the subtitle and [statusText]
 * under the time. Both wrap and are never cut, so an amount is always readable in full; with either set, the name,
 * subtitle and time wrap too (a payment row at a large font). [timeIcon]: the time line's icon.
 */
@Composable
fun ShifaPastAppointmentCard(
    doctorName: String,
    subtitle: String,
    time: String,
    modifier: Modifier = Modifier,
    avatarUrl: String? = null,
    status: ShifaAppointmentStatus = ShifaAppointmentStatus.Successful,
    statusLabel: String? = null,
    amount: String? = null,
    statusText: String? = null,
    video: Boolean = false,
    shadow: Boolean = true,
    link: Boolean = false,
    timeIcon: DrawableResource = Res.drawable.ic_clock_12,
    onClick: (() -> Unit)? = null,
) = AppointmentCard(
    doctorName,
    subtitle,
    time,
    avatarUrl,
    video,
    modifier,
    onClick,
    shadow,
    amount,
    statusText,
    timeIcon,
) {
    Box(
        Modifier.size(ShifaSize.S28).background(if (link) ShifaColors.Bg.Canvas else status.bg, ShifaRadius.Full),
        contentAlignment = Alignment.Center,
    ) {
        if (link) {
            Icon(painterResource(Res.drawable.ic_chevron_right_16), null, tint = ShifaColors.Icon.Primary)
        } else {
            Icon(painterResource(status.icon), statusLabel, tint = status.tint)
        }
    }
}

enum class ShifaDoctorCardType(internal val avatar: Dp, internal val badge: Dp) {
    Full(ShifaDimens.DoctorAvatar, ShifaSize.S24),
    Compact(ShifaDimens.DoctorAvatarCompact, ShifaDimens.DoctorBadgeCompact),
    In(ShifaDimens.DoctorAvatarIn, ShifaDimens.DoctorBadgeIn),
}

/**
 * Figma doctor-card. Rows show when their param is set: Figma has rating + availability on
 * Full / Compact, tags on Full / In. [In] hugs its content. [rating] is preformatted, e.g. "5.0(760)".
 * Figma drops the [shadow] where the card is a page's flex header or on a full-page list.
 */
@Composable
fun ShifaDoctorCard(
    name: String,
    specialty: String,
    modifier: Modifier = Modifier,
    type: ShifaDoctorCardType = ShifaDoctorCardType.Full,
    avatarUrl: String? = null,
    verified: Boolean = true,
    rating: String? = null,
    availability: String? = null,
    availabilityIcon: DrawableResource = Res.drawable.ic_calendar_12, // the call's card: its time, with a clock
    tags: (@Composable RowScope.() -> Unit)? = null,
    shadow: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    CardChrome(
        // In hugs its content up to Figma's width; a longer name or tag ellipsizes.
        if (type == ShifaDoctorCardType.In) {
            modifier.widthIn(max = ShifaDimens.DoctorCardInMaxWidth).width(IntrinsicSize.Max)
        } else {
            modifier
        },
        onClick,
        shadow = shadow,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(type.avatar)) {
                ShifaAvatar(avatarUrl, type.avatar)
                if (verified) {
                    Image(
                        painterResource(Res.drawable.ic_verified_20),
                        stringResource(Res.string.verified),
                        Modifier.align(Alignment.BottomEnd).size(type.badge),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CardTitle(name, Modifier.weight(1f, fill = false), style = ShifaTextStyles.profileName())
                    rating?.let {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(Res.drawable.ic_star_12), null, tint = ShifaColors.Icon.Warning)
                            val style = MaterialTheme.typography.bodyMedium
                            Text(it, Modifier.lineBox(style), style = style, color = ShifaColors.Text.Primary)
                        }
                    }
                }
                CardBody(specialty)
                availability?.let {
                    MetaRow(availabilityIcon, it, style = MaterialTheme.typography.bodySmall)
                }
                tags?.let {
                    Row(
                        Modifier.padding(top = ShifaSize.S4),
                        Arrangement.spacedBy(ShifaSpacing.Gap.Xs),
                        content = it,
                    )
                }
            }
        }
    }
}

/** Figma display-card, type document. Display cards show the chevron when clickable. */
@Composable
fun ShifaDocumentCard(
    title: String,
    subtitle: String,
    date: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    // Not in Figma: the document's category, next to the date.
    tag: String? = null,
) = DisplayCard(title, modifier, onClick, { Thumb(Res.drawable.img_documents) }) {
    CardBody(subtitle)
    Row(
        horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardBody(date, ShifaColors.Text.Tertiary)
        tag?.let { ShifaTag(it, Modifier.weight(1f, fill = false), ShifaTagType.Primary) }
    }
}

/** Figma display-card, type document, with an action button instead of the chevron (Request to sign, 1918:22602). */
@Composable
fun ShifaDocumentActionCard(
    title: String,
    subtitle: String,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) = DisplayCard(
    title,
    modifier,
    null,
    { Thumb(Res.drawable.img_documents) },
    { ShifaActionButton(onAction, text = action) },
) { CardBody(subtitle) }

/** Figma display-card, type certificate. */
@Composable
fun ShifaCertificateCard(
    title: String,
    date: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) = DisplayCard(title, modifier, onClick, { Thumb(Res.drawable.img_certificate) }) {
    CardBody(date, ShifaColors.Text.Tertiary)
}

/**
 * Figma display-card, types service-collapsed / service-expanded (1670:13024, 1921:24533). [price] is preformatted,
 * e.g. "300 000 UZS". With a [description], the chevron toggles it under the card ([expanded], [onToggle]); without
 * one there's no chevron.
 */
@Composable
fun ShifaDoctorServiceCard(
    name: String,
    price: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    expanded: Boolean = false,
    onToggle: () -> Unit = {},
) {
    val info = description?.trim()?.ifEmpty { null }
    CardChrome(
        if (info != null) modifier.clickable(onClick = onToggle) else modifier,
        onClick = null,
        gap = ShifaSpacing.Gap.Md,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(Res.drawable.ic_briefcase_16, ShifaColors.Bg.SuccessSubtle, ShifaColors.Icon.Brand)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs)) {
                CardTitle(name, style = ShifaTextStyles.profileName())
                CardBody(
                    price,
                    ShifaColors.Text.Link,
                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            // Figma keeps the down chevron when open; up says it closes.
            if (info != null) {
                Box(Modifier.background(ShifaColors.Bg.Canvas, ShifaRadius.Full).padding(ShifaSpacing.Inset.Xs)) {
                    Icon(
                        painterResource(
                            if (expanded) Res.drawable.ic_chevron_up_16 else Res.drawable.ic_chevron_down_16,
                        ),
                        null,
                        tint = ShifaColors.Icon.Primary,
                    )
                }
            }
        }
        if (info != null && expanded) {
            val style = MaterialTheme.typography.bodySmall
            Text(info, Modifier.fillMaxWidth().lineBox(style), style = style, color = ShifaColors.Text.Primary)
        }
    }
}

/**
 * Figma display-card in the Confirm Payment tray (1876:18609): the provider and the amount, on a brand tile.
 * Not in Figma: the provider's [logo] on a neutral tile (the Figma dot stays for a provider without one), and the
 * brand border on the [selected] one, for a choice of several providers. [amountLines]: more than one lets a long
 * amount wrap instead of being cut (Payment Details). A null [amount] leaves the line out (a failed attempt).
 */
@Composable
fun ShifaPaymentMethodCard(
    name: String,
    amount: String?,
    modifier: Modifier = Modifier,
    logo: DrawableResource? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    amountLines: Int = 1,
) = DisplayCard(
    name,
    modifier.then(
        if (selected) Modifier.border(ShifaSize.S2, ShifaColors.Border.Brand, ShifaRadius.ControlMd) else Modifier,
    ),
    onClick,
    {
        Box(
            Modifier
                .size(ShifaDimens.TaskIcon)
                .background(
                    if (logo != null) ShifaColors.Bg.Canvas else ShifaColors.Bg.SuccessSubtle,
                    ShifaRadius.ControlMd,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (logo != null) {
                Image(painterResource(logo), null)
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(ShifaSpacing.Inset.Xs)
                        .background(ShifaColors.Icon.Brand, ShifaRadius.Full),
                )
            }
        }
    },
    trailing = {},
) {
    amount?.let { CardBody(it, ShifaColors.Text.Primary, maxLines = amountLines) }
}

/** The logo of a provider code the app knows (CLICK, STRIPE); null for any other (the dot or an icon then). */
internal fun providerLogo(code: String?): DrawableResource? =
    when (code) {
        "CLICK" -> Res.drawable.img_click_logo
        "STRIPE" -> Res.drawable.img_stripe_logo
        else -> null
    }

/**
 * Figma display-card, types check-in (unchecked) and check-if-fill (checked: [form], the input + submit).
 * Not in Figma: a greyed, untickable card when not [enabled].
 */
@Composable
fun ShifaCheckInCard(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    form: @Composable ColumnScope.() -> Unit = {},
) {
    CardChrome(modifier, onClick = null, gap = ShifaDimens.CheckInCardGap) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange),
            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painterResource(if (checked) Res.drawable.ic_checkbox_checked_24 else Res.drawable.ic_checkbox_24),
                null,
                tint =
                    when {
                        !enabled -> ShifaColors.Icon.Disabled
                        checked -> ShifaColors.Icon.Brand
                        else -> ShifaColors.Icon.Primary
                    },
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShifaSize.S2)) {
                CardTitle(title, color = if (enabled) ShifaColors.Text.Primary else ShifaColors.Text.Disabled)
                subtitle?.let { CardBody(it, if (enabled) ShifaColors.Text.Tertiary else ShifaColors.Text.Disabled) }
            }
        }
        if (checked) form()
    }
}

enum class ShifaTaskType(internal val icon: DrawableResource) {
    Default(Res.drawable.ic_check_circle_16),
    Exercise(Res.drawable.ic_zap_16),
    Vitals(Res.drawable.ic_activity_16),
    Medicine(Res.drawable.ic_target_16),
}

/**
 * Figma display-card, types task (with progress bar, shown when [total] > 0) and task-compact. The compact card
 * cuts the description to one line; [descriptionMaxLines] lets a task's own page show all of it.
 */
@Composable
fun ShifaTaskCard(
    title: String,
    description: String,
    due: String,
    modifier: Modifier = Modifier,
    type: ShifaTaskType = ShifaTaskType.Default,
    tag: String? = null,
    completed: Int = 0,
    total: Int = 0,
    descriptionMaxLines: Int = 1,
    onClick: (() -> Unit)? = null,
) {
    CardChrome(modifier, onClick) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
            // A long description keeps the icon by the title.
            verticalAlignment = if (descriptionMaxLines == 1) Alignment.CenterVertically else Alignment.Top,
        ) {
            IconTile(type.icon, ShifaColors.Bg.InfoSubtle, ShifaColors.Icon.Info)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CardTitle(title, Modifier.weight(1f), style = ShifaTextStyles.profileName())
                    tag?.let { ShifaTag(it) }
                }
                if (description.isNotBlank()) CardBody(description, maxLines = descriptionMaxLines)
                MetaRow(
                    Res.drawable.ic_calendar_12,
                    due,
                    style = MaterialTheme.typography.bodySmall,
                    iconTint = ShifaColors.Icon.Secondary,
                    color = ShifaColors.Text.Tertiary,
                )
            }
        }
        if (total > 0) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = ShifaSpacing.Inset.Xs),
                horizontalArrangement = Arrangement.spacedBy(ShifaDimens.ProgressBarGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).height(ShifaSize.S6).background(ShifaColors.Bg.Canvas, ShifaRadius.Full)) {
                    Box(
                        Modifier
                            .fillMaxWidth((completed.toFloat() / total).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(ShifaColors.Border.Success, ShifaRadius.Full),
                    )
                }
                CardBody(
                    "$completed/$total",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

/** Figma doctor-card, type review (1655:16298): the reviewer, the date, the stars and the comment. */
@Composable
fun ShifaReviewCard(
    name: String,
    rating: Int,
    modifier: Modifier = Modifier,
    date: String? = null,
    comment: String? = null,
    avatarUrl: String? = null,
) = CardChrome(modifier, null) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShifaAvatar(avatarUrl, ShifaDimens.ReviewAvatar)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CardTitle(name, Modifier.weight(1f), style = ShifaTextStyles.profileName())
                date?.let { CardBody(it) }
            }
            ShifaRating(rating)
        }
    }
    comment?.ifBlank { null }?.let {
        val style = MaterialTheme.typography.bodySmall
        Text(it, Modifier.fillMaxWidth(), style = style, color = ShifaColors.Text.Primary)
    }
}

/**
 * Figma display-card, type settings: a plain row, no card chrome. [checked]: a switch instead of the chevron, one
 * "title, switch, on" target that calls [onClick] to toggle.
 */
@Composable
fun ShifaSettingsItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: DrawableResource? = null,
    destructive: Boolean = false,
    checked: Boolean? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (checked == null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier.toggleable(checked, role = Role.Switch) { onClick() }
                },
            ).padding(vertical = ShifaSpacing.Inset.Xs),
        horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (destructive) ShifaColors.Icon.Error else ShifaColors.Icon.Primary
        icon?.let { Icon(painterResource(it), null, tint = tint) }
        CardTitle(title, Modifier.weight(1f), if (destructive) ShifaColors.Text.Error else ShifaColors.Text.Primary)
        if (checked != null) ShifaSwitch(checked, onCheckedChange = null, label = null) else Chevron()
    }
}

@Composable
private fun AppointmentCard(
    doctorName: String,
    subtitle: String,
    time: String,
    avatarUrl: String?,
    video: Boolean,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    shadow: Boolean = true,
    amount: String? = null,
    statusText: String? = null,
    timeIcon: DrawableResource = Res.drawable.ic_clock_12,
    trailing: @Composable () -> Unit,
) {
    // A payment row's lines wrap instead of being cut; every other card keeps one line each.
    val lines = if (amount != null || statusText != null) Int.MAX_VALUE else 1
    CardChrome(modifier, onClick, shadow = shadow) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ShifaAvatar(avatarUrl, ShifaDimens.AppointmentAvatar)
            Spacer(Modifier.width(ShifaSpacing.Gap.Md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs)) {
                CardTitle(doctorName, style = ShifaTextStyles.profileName(), maxLines = lines)
                if (video) {
                    MetaRow(Res.drawable.ic_video_12, subtitle, maxLines = lines)
                } else {
                    CardBody(subtitle, maxLines = lines)
                }
                amount?.let { CardBody(it, maxLines = Int.MAX_VALUE) }
                MetaRow(timeIcon, time, maxLines = lines)
                statusText?.let { CardBody(it, ShifaColors.Text.Secondary, maxLines = Int.MAX_VALUE) }
            }
            trailing()
        }
    }
}

/** Cards on a white surface, as in Figma's notification trays: canvas fill, no shadow, no chevron. */
val LocalCardOnSurface = staticCompositionLocalOf { false }

@Composable
private fun DisplayCard(
    title: String,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    lines: @Composable ColumnScope.() -> Unit,
) {
    CardChrome(modifier, onClick) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ShifaSize.S2)) {
                CardTitle(title)
                lines()
            }
            when {
                trailing != null -> trailing()
                onClick != null && !LocalCardOnSurface.current -> Chevron()
            }
        }
    }
}

// Figma display-image: the 54x47 illustration scaled to the 48dp frame height.
@Composable
private fun Thumb(image: DrawableResource) =
    Image(
        painterResource(image),
        null,
        Modifier.width(ShifaDimens.DocumentThumbWidth).height(ShifaDimens.DocumentThumbHeight),
    )

// Figma task-icons / service: tinted tile with a filled circle holding a 16dp icon.
@Composable
private fun IconTile(
    icon: DrawableResource,
    bg: Color,
    fill: Color,
) {
    Box(
        Modifier
            .size(ShifaDimens.TaskIcon)
            .background(bg, ShifaRadius.ControlMd)
            .padding(ShifaSpacing.Inset.Xs)
            .background(fill, ShifaRadius.Full),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), null, tint = ShifaColors.Icon.Inverse)
    }
}

/** A person's photo, round. No photo, or one that fails to load: Shifa AI's header picture. [placeholder] shows while it loads. */
@Composable
internal fun ShifaAvatar(
    url: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    placeholder: Color = if (LocalCardOnSurface.current) ShifaColors.Bg.Surface else ShifaColors.Bg.Canvas,
) {
    Box(modifier.size(size).clip(ShifaRadius.Full).background(placeholder)) {
        if (url == null) {
            DefaultAvatar()
        } else {
            KamelImage(
                resource = asyncPainterResource(url),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onFailure = { DefaultAvatar() },
            )
        }
    }
}

@Composable
private fun DefaultAvatar() =
    Image(
        painterResource(Res.drawable.img_shifa_ai_header),
        null,
        Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
    )

@Composable
internal fun CardChrome(
    modifier: Modifier,
    onClick: (() -> Unit)?,
    gap: Dp = ShifaSpacing.Gap.Sm,
    shadow: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val onSurface = LocalCardOnSurface.current
    Column(
        modifier
            .fillMaxWidth()
            .then(if (shadow && !onSurface) Modifier.dropShadow(ShifaRadius.ControlMd, ShifaShadow.Card) else Modifier)
            .clip(ShifaRadius.ControlMd)
            .background(if (onSurface) ShifaColors.Bg.Canvas else ShifaColors.Bg.Surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(ShifaSpacing.Inset.Sm),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

@Composable
internal fun CardTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = ShifaColors.Text.Primary,
    style: TextStyle = MaterialTheme.typography.titleSmall,
    maxLines: Int = 1,
) = Text(
    text,
    modifier.lineBox(style),
    style = style,
    color = color,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
internal fun CardBody(
    text: String,
    color: Color = ShifaColors.Text.Primary,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    maxLines: Int = 1,
) = Text(
    text,
    Modifier.lineBox(style),
    style = style,
    color = color,
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

@Composable
internal fun MetaRow(
    icon: DrawableResource,
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    iconTint: Color = ShifaColors.Icon.Primary,
    color: Color = ShifaColors.Text.Primary,
    maxLines: Int = 1,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = iconTint)
        Text(
            text,
            Modifier.lineBox(style),
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun Chevron() {
    Box(Modifier.background(ShifaColors.Bg.Canvas, ShifaRadius.Full).padding(ShifaSpacing.Inset.Xs)) {
        Icon(painterResource(Res.drawable.ic_chevron_right_16), null, tint = ShifaColors.Icon.Primary)
    }
}
