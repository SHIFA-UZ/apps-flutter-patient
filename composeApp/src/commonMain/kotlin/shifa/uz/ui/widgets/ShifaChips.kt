package shifa.uz.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import org.jetbrains.compose.resources.painterResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.ic_check_16
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaDimens
import shifa.uz.ui.theme.ShifaRadius
import shifa.uz.ui.theme.ShifaSpacing
import shifa.uz.ui.theme.ShifaTextStyles
import shifa.uz.ui.theme.lineBox

enum class ShifaChipType { Filter, Slot }

/** Figma interactive-chip. Content is centred, so a chip given a width (e.g. in [ShifaChipGrid]) fills it. */
@Composable
fun ShifaChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    type: ShifaChipType = ShifaChipType.Filter,
) {
    // A chip that becomes selected scrolls fully into view (a half-shown tab in a carousel stayed cut).
    val requester = remember { BringIntoViewRequester() }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) requester.bringIntoView()
        wasSelected = selected
    }
    val slot = type == ShifaChipType.Slot
    val style =
        (if (slot) ShifaTextStyles.chipSlot() else ShifaTextStyles.chipFilter())
            .let { if (selected) it.copy(fontWeight = FontWeight.Bold) else it }
    val (bg, content) =
        when {
            !selected -> ShifaColors.Bg.Canvas to ShifaColors.Text.Primary
            slot -> ShifaColors.Interactive.Primary to ShifaColors.Text.Inverse
            else -> ShifaColors.Bg.SuccessSubtle to ShifaColors.Text.Brand
        }
    Row(
        modifier
            .bringIntoViewRequester(requester)
            .clip(ShifaRadius.Full)
            .background(bg)
            .then(
                if (selected) {
                    Modifier.border(ShifaDimens.InteractiveChipBorder, ShifaColors.Border.Focus, ShifaRadius.Full)
                } else {
                    Modifier
                },
            ).selectable(selected, onClick = onClick)
            .padding(horizontal = ShifaSpacing.Inset.Md, vertical = ShifaSpacing.Stack.Sm),
        horizontalArrangement = Arrangement.spacedBy(ShifaDimens.InteractiveChipIconGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (slot && selected) Icon(painterResource(Res.drawable.ic_check_16), null, tint = ShifaColors.Icon.Inverse)
        Text(text, Modifier.lineBox(style), style = style, color = content, maxLines = 1)
    }
}

/** Figma chip-grid: 4 equal columns, each cell stretches its content to the column width. */
@Composable
fun <T> ShifaChipGrid(
    items: List<T>,
    modifier: Modifier = Modifier,
    cell: @Composable (T) -> Unit,
) {
    val columns = 4
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ShifaSpacing.Stack.Sm)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ShifaSpacing.Gap.Sm)) {
                row.forEach { Box(Modifier.weight(1f), propagateMinConstraints = true) { cell(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Figma carousel: horizontally scrolling row of slots. Figma uses 4dp for chips, 8dp for cards. In a page element's
 * gutter ([edgeToEdge]) the row starts on the gutter but scrolls on under it to the screen edge, where Figma clips; a
 * carousel inside a card keeps to the card's padding.
 */
@Composable
fun ShifaCarousel(
    modifier: Modifier = Modifier,
    spacing: Dp = ShifaSpacing.Gap.Xs,
    edgeToEdge: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier
        .then(if (edgeToEdge) Modifier.bleed(ShifaSpacing.Inset.Md) else Modifier)
        .horizontalScroll(rememberScrollState())
        .then(if (edgeToEdge) Modifier.padding(horizontal = ShifaSpacing.Inset.Md) else Modifier),
    horizontalArrangement = Arrangement.spacedBy(spacing),
    content = content,
)

// Measures [gutter] wider on both sides and reports the original width, so what follows reaches into the gutters.
private fun Modifier.bleed(gutter: Dp) =
    layout { measurable, constraints ->
        val extra = (gutter * 2).roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = extra))
        layout((placeable.width - extra).coerceAtLeast(0), placeable.height) { placeable.place(-extra / 2, 0) }
    }
