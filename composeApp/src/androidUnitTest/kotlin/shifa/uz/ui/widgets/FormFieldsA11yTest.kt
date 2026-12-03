package shifa.uz.ui.widgets

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import com.google.common.truth.Truth.assertThat
import kotlinx.datetime.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import shifa.uz.ui.register.CountryTray
import shifa.uz.ui.register.PasswordChecklist
import shifa.uz.utils.countries

// UIT B106, B114, B117, B118, B119, B120, B126, B169: the form widgets as Back and screen readers see them.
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

    @Test
    fun `a switch is named by its label`() {
        val descriptions =
            composeInActivity({ ShifaSwitch(true, {}, "Video consultation") }) { it.contentDescriptions() }
        assertThat(descriptions).contains("Video consultation")
    }

    @Test
    fun `a past visit's badge says its status, not its colour`() {
        val descriptions =
            composeInActivity({
                ShifaPastAppointmentCard(
                    "Ali",
                    "Dentist",
                    "10:00",
                    status = ShifaAppointmentStatus.Error,
                    statusLabel = "Cancelled",
                )
            }) { it.contentDescriptions() }
        assertThat(descriptions).contains("Cancelled")
        assertThat(descriptions).doesNotContain("Error")
    }

    @Test
    fun `a switch row is one toggle named by its title`() {
        val toggles =
            composeInActivity({
                ShifaSettingsItem("Share usage data", {}, checked = true)
            }) { activity ->
                activity.semanticsNodes().filter { SemanticsProperties.ToggleableState in it.config }.map {
                    it.config[SemanticsProperties.Text].joinToString() to it.config[SemanticsProperties.ToggleableState]
                }
            }
        assertThat(toggles).containsExactly("Share usage data" to ToggleableState.On)
    }

    @Test
    fun `the password checklist waits for input, then says which rules are met`() {
        val empty = composeInActivity({ PasswordChecklist("") }) { it.semanticsNodes().size }
        assertThat(empty).isEqualTo(1) // the root alone

        val states =
            composeInActivity({ PasswordChecklist("abc") }) { activity ->
                activity.semanticsNodes().mapNotNull { node ->
                    node.config.getOrNull(SemanticsProperties.StateDescription)?.let {
                        node.config[SemanticsProperties.Text].joinToString() to it
                    }
                }
            }
        assertThat(states)
            .containsExactly(
                "At least 8 characters" to "Not met",
                "One uppercase letter" to "Not met",
                "One lowercase letter" to "Met",
                "One number" to "Not met",
                "One special character (!@#$%^&* etc.)" to "Not met",
                "At most 128 characters" to "Met",
            ).inOrder()
    }

    @Test
    fun `dropdown options and country rows are 48 dp touch targets`() {
        val countries = countries().take(3)
        val heights =
            composeInActivity({
                Column {
                    ShifaDropdown("Gender", listOf("Male", "Female"), null, {}, true, {})
                    CountryTray(countries, null, "", {}, {}, {})
                }
            }) { activity ->
                activity.semanticsNodes()
                    .filter { it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton }
                    .map { it.boundsInRoot.height / activity.resources.displayMetrics.density }
            }
        assertThat(heights).hasSize(5)
        heights.forEach { assertThat(it).isAtLeast(48f) }
    }
}
