package shifa.uz.ui.widgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.ic_calendar_20
import shifa.composeapp.generated.resources.selectDate
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.utils.formatDate

/**
 * A date as a read-only [ShifaInputField] that opens a picker instead of the keyboard. Screen readers get one
 * button named "[label], [date]" rather than an unnamed button over an edit box.
 */
@Composable
fun ShifaDateField(
    label: String,
    date: LocalDate?,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val value = date?.let(::formatDate).orEmpty()
    Box(modifier) {
        ShifaInputField(
            value = value,
            onValueChange = {},
            label = label,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            trailingIcon = {
                Icon(painterResource(Res.drawable.ic_calendar_20), null, tint = ShifaColors.Icon.Secondary)
            },
        )
        val selectDate = stringResource(Res.string.selectDate)
        Box(
            Modifier
                .matchParentSize()
                .semantics { contentDescription = if (value.isEmpty()) label else "$label, $value" }
                .clickable(role = Role.Button, onClickLabel = selectDate, onClick = onPick),
        )
    }
}
