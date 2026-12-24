package shifa.uz.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.ic_arrow_right_16
import shifa.composeapp.generated.resources.seeAll
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaDimens
import shifa.uz.ui.theme.ShifaRadius
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.theme.ShifaTextStyles
import shifa.uz.ui.theme.lineBox

// Figma names the background the section sits on: card-on-color = white on a coloured page, etc.
enum class ShifaSectionType(internal val bg: Color, internal val border: Color? = null) {
    CardOnColor(ShifaColors.Alpha.White90),
    CardOnWhite(ShifaColors.Alpha.Teal15, ShifaColors.Border.Brand),
    CardTransparent(Color.Transparent),
}

/**
 * Figma section: header ("Upcoming Appointment", "My Tasks") with an optional arrow or [action], then [content].
 * No [title], no header.
 */
@Composable
fun ShifaSection(
    title: String?,
    modifier: Modifier = Modifier,
    type: ShifaSectionType = ShifaSectionType.CardOnColor,
    onMore: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val transparent = type == ShifaSectionType.CardTransparent
    Column(
        modifier
            .fillMaxWidth()
            // Figma clips here; a rounded background alone keeps the cards' shadows intact.
            .background(type.bg, ShifaRadius.ControlLg)
            .then(
                type.border?.let { Modifier.border(ShifaDimens.SectionBorder, it, ShifaRadius.ControlLg) } ?: Modifier,
            )
            // Figma: 16 on the card sections, none on card-transparent (kept at 12 so pages keep their spacing).
            .padding(vertical = if (transparent) ShifaSpacing.Inset.Sm else ShifaSpacing.Inset.Md)
            .then(
                if (transparent) {
                    Modifier
                } else {
                    Modifier.padding(
                        horizontal = ShifaSpacing.Inset.Md,
                    )
                },
            ),
        verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = ShifaColors.Text.Primary,
                )
                onMore?.let {
                    ShifaActionButton(
                        it,
                        icon = Res.drawable.ic_arrow_right_16,
                        contentDescription = stringResource(Res.string.seeAll),
                        secondary = true,
                    )
                }
                action?.invoke()
            }
        }
        content()
    }
}

/** A list group's title: a day in the inbox, a month in Billing History. Figma: Bold 16/16. */
@Composable
fun ShifaGroupHeader(text: String) {
    val style = ShifaTextStyles.profileName()
    Text(text, Modifier.fillMaxWidth().lineBox(style), style = style, color = ShifaColors.Text.Primary)
}

/** A bold label over its value (Live Appointment, Payment Details); one screen-reader stop. */
@Composable
fun ShifaDetailRow(
    label: StringResource,
    value: String,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
) = Column(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Xs),
) {
    Text(stringResource(label), style = ShifaTextStyles.profileName(), color = ShifaColors.Text.Primary)
    Text(value, style = style, color = ShifaColors.Text.Primary)
}
