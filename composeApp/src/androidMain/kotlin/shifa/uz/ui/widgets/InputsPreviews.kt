package shifa.uz.ui.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate

@Preview
@Composable
internal fun ChipsPreview() =
    Gallery {
        ShifaChipType.entries.forEach { type ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShifaChip("tag text", selected = false, onClick = {}, type = type)
                ShifaChip("tag text", selected = true, onClick = {}, type = type)
            }
        }
        val times = listOf("09:00", "09:30", "10:00", "10:30", "11:00", "11:30", "12:00", "12:30", "13:00", "13:30")
        ShifaChipGrid(times, Modifier.fillMaxWidth()) { ShifaChip(it, selected = it == "10:00", onClick = {}) }
        ShifaCarousel {
            listOf("All", "Dentist", "Cardiologist", "Therapist", "Neurologist").forEach {
                ShifaChip(it, selected = it == "All", onClick = {}, type = ShifaChipType.Slot)
            }
        }
    }

@Preview
@Composable
internal fun SearchFieldPreview() =
    Gallery {
        val wide = Modifier.fillMaxWidth()
        ShifaSearchField("", {}, "Search", wide)
        ShifaSearchField("Input text", {}, "Search", wide)
        ShifaSearchField("", {}, "Search", wide, enabled = false)
        ShifaSearchField("Input text", {}, "Search", wide, isError = true)
    }

@Preview
@Composable
internal fun DropdownPreview() =
    Gallery {
        val options = listOf("Option 1", "Option 2", "Option 3", "Option 4")
        val wide = Modifier.fillMaxWidth()
        ShifaDropdown("label", options, null, {}, expanded = false, onExpandedChange = {}, modifier = wide)
        ShifaDropdown("label", options, null, {}, expanded = true, onExpandedChange = {}, modifier = wide)
        ShifaDropdown("label", options, "Option 2", {}, expanded = true, onExpandedChange = {}, modifier = wide)
        ShifaDropdown("label", options, "Option 2", {}, expanded = false, onExpandedChange = {}, modifier = wide)
        ShifaDropdown("label", options, "Option 1", {}, false, {}, wide, isError = true)
    }

// UIT B126: a long list scrolls inside the menu instead of growing the page.
@Preview
@Composable
internal fun DropdownLongListPreview() =
    Gallery {
        val options = (1..12).map { "Option $it" }
        ShifaDropdown("label", options, "Option 3", {}, expanded = true, onExpandedChange = {}, Modifier.fillMaxWidth())
    }

@Preview
@Composable
internal fun DateFieldPreview() =
    Gallery {
        ShifaDateField("Birth Date", null, {}, Modifier.fillMaxWidth())
        ShifaDateField("Birth Date", LocalDate(1994, 9, 22), {}, Modifier.fillMaxWidth())
    }

// UIT B123: the booking reason wraps up to three lines instead of scrolling sideways.
@Preview
@Composable
internal fun InputFieldLinesPreview() =
    Gallery {
        val wide = Modifier.fillMaxWidth()
        ShifaInputField("", {}, "Reason", wide, clearable = false, maxLines = 3)
        ShifaInputField("Headaches", {}, "Reason", wide, clearable = false, maxLines = 3)
        val long = "Recurring headaches and mild dizziness for two weeks, worse in the morning and after screen work."
        ShifaInputField(long, {}, "Reason", wide, clearable = false, maxLines = 3)
    }

@Preview
@Composable
internal fun SwitchPreview() =
    Gallery {
        ShifaSwitch(checked = false, onCheckedChange = {}, label = "Switch")
        ShifaSwitch(checked = true, onCheckedChange = {}, label = "Switch")
    }
