package shifa.uz.ui.widgets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaDimens
import shifa.uz.ui.theme.ShifaRadius
import shifa.uz.ui.theme.ShifaSize

/**
 * Figma Switch: Property 1=Default is off, Variant2 is on. [label] names it for screen readers. With a null
 * [onCheckedChange] it only draws the state: the row around it toggles, and is named by, its own text.
 */
@Composable
fun ShifaSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    label: String?,
    modifier: Modifier = Modifier,
) {
    val track by animateColorAsState(if (checked) ShifaColors.Icon.Brand else ShifaColors.Icon.Disabled)
    val bias by animateFloatAsState(if (checked) 1f else -1f)
    Box(
        modifier
            .minimumInteractiveComponentSize() // also when the row toggles it: keeps that row 48 dp
            .size(ShifaDimens.SwitchWidth, ShifaSize.S22)
            .clip(ShifaRadius.Full)
            .background(track)
            .then(
                if (onCheckedChange == null) {
                    Modifier
                } else {
                    Modifier
                        .semantics { label?.let { contentDescription = it } }
                        .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
                },
            ).padding(horizontal = ShifaSize.S4),
        contentAlignment = BiasAlignment(bias, 0f),
    ) {
        Box(Modifier.size(ShifaDimens.SwitchKnob).background(ShifaColors.Icon.Inverse, ShifaRadius.Full))
    }
}
