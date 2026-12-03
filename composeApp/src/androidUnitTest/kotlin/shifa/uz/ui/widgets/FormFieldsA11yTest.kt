package shifa.uz.ui.widgets

import com.google.common.truth.Truth.assertThat
import kotlinx.datetime.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// UIT B106, B117, B118: the dropdown and the date field as Back and screen readers see them.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FormFieldsA11yTest {
    @Test
    fun `back closes an open dropdown instead of the screen`() {
        var expanded = true
        composeInActivity({
            ShifaDropdown("Gender", listOf("Male", "Female"), null, {}, expanded, { expanded = it })
        }) { it.onBackPressedDispatcher.onBackPressed() }
        assertThat(expanded).isFalse()
    }

    @Test
    fun `a dropdown with a value still names its field`() {
        val descriptions =
            composeInActivity({
                ShifaDropdown("Gender", listOf("Male", "Female"), "Female", {}, false, {})
            }) { it.contentDescriptions() }
        assertThat(descriptions).contains("Gender, Female")
    }

    @Test
    fun `a date field is one button named by its label and date`() {
        val descriptions =
            composeInActivity({
                ShifaDateField("Birth Date", LocalDate(1994, 9, 22), {})
                ShifaDateField("Date of Birth", null, {})
            }) { it.contentDescriptions() }
        assertThat(descriptions).containsAtLeast("Birth Date, 22.09.1994", "Date of Birth")
    }
}
