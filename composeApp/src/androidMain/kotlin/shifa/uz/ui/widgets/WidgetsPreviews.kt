package shifa.uz.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.PreviewContextConfigurationEffect
import org.jetbrains.compose.resources.painterResource
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.ic_bar_chart_24
import shifa.composeapp.generated.resources.ic_eye_20
import shifa.composeapp.generated.resources.ic_globe_24
import shifa.composeapp.generated.resources.ic_plus_16
import shifa.composeapp.generated.resources.ic_plus_18
import shifa.composeapp.generated.resources.ic_plus_22
import shifa.composeapp.generated.resources.ic_shield_24
import shifa.composeapp.generated.resources.ic_trash_24
import shifa.uz.data.model.moneyText
import shifa.uz.ui.navigation.ShifaNavBar
import shifa.uz.ui.navigation.ShifaTab
import shifa.uz.ui.theme.ShifaColors
import shifa.uz.ui.theme.ShifaTheme

// Also rendered by the screenshot tests in androidUnitTest. Robolectric doesn't start the
// Compose resources ContentProvider, so inspection mode is forced to let the effect set the context.
@Composable
internal fun PreviewTheme(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalInspectionMode provides true) {
        PreviewContextConfigurationEffect()
        ShifaTheme(content)
    }

@Composable
internal fun Gallery(
    background: Color = ShifaColors.Bg.Surface,
    content: @Composable ColumnScope.() -> Unit,
) = PreviewTheme {
    Column(
        Modifier.width(402.dp).background(background).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Preview
@Composable
internal fun ButtonsPreview() =
    Gallery {
        val wide = Modifier.fillMaxWidth()
        ShifaPrimaryButton("Click Me", {}, wide, icon = Res.drawable.ic_plus_22)
        ShifaPrimaryButton("Click Me", {}, wide, enabled = false)
        ShifaPrimaryButton("Click Me", {}, wide, destructive = true)
        ShifaPrimaryButton("Click Me", {}, wide, loading = true)
        ShifaSecondaryButton("Click Me", {}, wide, icon = Res.drawable.ic_plus_22)
        ShifaSecondaryButton("Click Me", {}, wide, enabled = false)
        ShifaSecondaryButton("Click Me", {}, wide, destructive = true)
        ShifaSecondaryButton("Click Me", {}, wide, loading = true)
        ShifaTertiaryButton("Click Me", {}, icon = Res.drawable.ic_plus_22)
        ShifaTertiaryButton("Click Me", {}, icon = Res.drawable.ic_plus_22, enabled = false)
        ShifaTertiaryButton("Click Me", {}, icon = Res.drawable.ic_plus_22, destructive = true)
        listOf(
            Triple(false, true, false),
            Triple(true, true, false),
            Triple(false, false, false),
            Triple(false, true, true),
        ).forEach { (secondary, enabled, destructive) ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ShifaActionButton(
                    {},
                    text = "Click Me",
                    secondary = secondary,
                    enabled = enabled,
                    destructive = destructive,
                )
                ShifaActionButton({
                }, icon = Res.drawable.ic_plus_16, secondary = secondary, enabled = enabled, destructive = destructive)
                ShifaActionButton(
                    {},
                    text = "Click Me",
                    icon = Res.drawable.ic_plus_16,
                    secondary = secondary,
                    enabled = enabled,
                    destructive = destructive,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(false, true).forEach { secondary ->
                ShifaIconButton(Res.drawable.ic_plus_18, null, {}, secondary = secondary)
                ShifaIconButton(Res.drawable.ic_plus_18, null, {}, secondary = secondary, enabled = false)
                ShifaIconButton(Res.drawable.ic_plus_18, null, {}, secondary = secondary, destructive = true)
            }
        }
    }

@Preview
@Composable
internal fun InputFieldPreview() =
    Gallery {
        ShifaInputField("", {}, "label", supportingText = "Suggestive Text")
        ShifaInputField("Input", {}, "label", supportingText = "Suggestive Text")
        ShifaInputField("Input", {}, "label", supportingText = "Suggestive Text", isError = true)
        ShifaInputField("", {}, "label", supportingText = "Suggestive Text", enabled = false)
        ShifaInputField("Input", {}, "label", trailingIcon = {
            Icon(painterResource(Res.drawable.ic_eye_20), null, tint = ShifaColors.Icon.Secondary)
        })
    }

@Preview
@Composable
internal fun TagPreview() =
    Gallery {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ShifaTagType.entries.forEach { ShifaTag("tag text", type = it) }
        }
    }

@Preview
@Composable
internal fun SignaturePadPreview() =
    Gallery {
        ShifaSignaturePad(emptyList(), {}, "Sign here")
        val zigzag = listOf(Offset(60f, 200f), Offset(220f, 80f), Offset(380f, 220f), Offset(560f, 90f))
        ShifaSignaturePad(listOf(zigzag, listOf(Offset(640f, 150f))), {}, "Sign here")
    }

@Preview
@Composable
internal fun CalendarPreview() =
    Gallery {
        // Every state: around the month, nothing to do / missed, PENDING, all submitted.
        val states = listOf(ShifaDateState.Disabled, ShifaDateState.Default, ShifaDateState.Filled)
        val days =
            List(35) {
                when (it) {
                    0, 1, 33, 34 ->
                        ShifaCalendarDay(
                            if (it < 2) "${29 + it}" else "${it - 32}",
                            ShifaDateState.NonMonth,
                        )
                    else -> ShifaCalendarDay("${it - 1}", states[it % 3])
                }
            }
        ShifaCalendarCard("October 2026", days, {}, onPrev = {}, onNext = {})
        ShifaCalendarCard("October 2026", days, {})
    }

@Preview
@Composable
internal fun CardsPreview() =
    Gallery {
        ShifaReviewCard("Sarah Karimova", 3, date = "19.11.2026", comment = "Very attentive, explained everything.")
        val name = "Azamat Rakhimov"
        val clinic = "Dentist - Sog‘lom Hayot Klinikasi"
        val video = "Dentist - Video Consultation"
        ShifaUpcomingAppointmentCard(name, clinic, "10:00, Today")
        ShifaUpcomingAppointmentCard(name, video, "Now", video = true, joinText = "Join")
        ShifaAppointmentStatus.entries.forEach {
            ShifaPastAppointmentCard(name, clinic, "10:00, 15 Aug", status = it)
            ShifaPastAppointmentCard(name, video, "10:00, 15 Aug", status = it, video = true)
        }
        ShifaDoctorCard(
            name,
            clinic,
            rating = "5.0(760)",
            availability = "Appointments from tomorrow",
            tags = {
                ShifaTag("Clinic", type = ShifaTagType.Primary)
                ShifaTag("Online", type = ShifaTagType.Secondary)
                ShifaTag("Nearby", type = ShifaTagType.Tertiary)
            },
        )
        ShifaDoctorCard(
            name,
            clinic,
            type = ShifaDoctorCardType.Compact,
            rating = "5.0(760)",
            availability = "Appointments from tomorrow",
        )
        ShifaDoctorCard(
            name,
            "Dentist",
            type = ShifaDoctorCardType.In,
            tags = { ShifaTag("Appointments tomorrow", type = ShifaTagType.Primary) },
        )
        ShifaDocumentCard("abc.pdf", "Added by Dr Azamat Rakhimov", "15.07.2026", onClick = {})
        ShifaCertificateCard("Certificate name", "15.07.2026", onClick = {})
        ShifaDoctorServiceCard("Setting Page", moneyText(30_000_000, "UZS"), description = INFO)
        ShifaDoctorServiceCard("Setting Page", moneyText(30_000_000, "UZS"), description = INFO, expanded = true)
        ShifaDoctorServiceCard("No description", "Free")
        ShifaCheckInCard("Date", "Time", false, {})
        ShifaCheckInCard("Date", "Time", true, {}) {
            ShifaInputField("", {}, "Enter ‘task’", Modifier.fillMaxWidth(), clearable = false)
            ShifaActionButton({}, Modifier.fillMaxWidth(), text = "Submit Check In")
        }
        ShifaTaskCard("Running", "Description text", "Due today", type = ShifaTaskType.Exercise, tag = "Exercise")
        ShifaTaskCard(
            "Running",
            "Description text",
            "Started 17.08.2026",
            type = ShifaTaskType.Medicine,
            tag = "Medicine",
            completed = 1,
            total = 13,
        )
        ShifaSettingsItem("Setting Page", {})
        ShifaSettingsItem("Language", {}, icon = Res.drawable.ic_globe_24)
        ShifaSettingsItem("Delete my Account", {}, icon = Res.drawable.ic_trash_24, destructive = true)
    }

// UIT B11: a task's own page shows the whole description; UIT B119: a switch row.
@Preview
@Composable
internal fun TaskAndSwitchRowPreview() =
    Gallery {
        ShifaTaskCard(
            "Blood pressure",
            "Measure your blood pressure sitting, after 5 minutes of rest. Enter the upper (systolic) value.",
            "Started 17.08.2026",
            type = ShifaTaskType.Vitals,
            tag = "Vital",
            completed = 3,
            total = 14,
            descriptionMaxLines = Int.MAX_VALUE,
        )
        ShifaSettingsItem("Privacy", {}, icon = Res.drawable.ic_shield_24)
        ShifaSettingsItem("Share usage data", {}, icon = Res.drawable.ic_bar_chart_24, checked = true)
        ShifaSettingsItem("Share usage data", {}, icon = Res.drawable.ic_bar_chart_24, checked = false)
    }

@Preview
@Composable
internal fun PageHeaderPreview() =
    Gallery {
        ShifaMainHeader("Home", onNotifications = {}, notificationCount = 3)
        ShifaMainHeader("Page Name", onNotifications = {})
        ShifaSubHeader("Page Name", onBack = {}, onCheck = {}, onMore = {})
    }

// A title that fits is centred on the full width whatever the actions; a longer one slides clear of the buttons, and
// only one wider than the space between them ellipsises.
@Preview
@Composable
internal fun SubHeaderTitlesPreview() =
    Gallery {
        ShifaSubHeader("Profile", onBack = {})
        ShifaSubHeader("Reschedule Appointment", onBack = {})
        ShifaSubHeader("Редактировать профиль", onBack = {})
        ShifaSubHeader("Notifications", onBack = {}, onCheck = {})
        ShifaSubHeader("L4 Headache care recommendations for the patient", onBack = {}, onMore = {})
        ShifaSubHeader("Dr. Abdurakhmonov Jasur Rakhimovich", onBack = {}, avatar = true)
    }

@Preview
@Composable
internal fun NavBarPreview() =
    Gallery(background = ShifaColors.Bg.Canvas) {
        ShifaTab.entries.forEach { ShifaNavBar(selected = it, onSelect = {}) }
    }

/** The Messages tab's unread badge, and a list scrolled under the bar: it must not show through the labels. */
@Preview
@Composable
internal fun NavBarBadgePreview() =
    Gallery(background = ShifaColors.Bg.Canvas) {
        Box {
            Text(
                "Jasur Rakhimov General Practitioner (GP) 14:00, 4 Dec ".repeat(6),
                Modifier.matchParentSize(),
                style = MaterialTheme.typography.titleMedium,
                color = ShifaColors.Text.Primary,
            )
            ShifaNavBar(selected = ShifaTab.Home, onSelect = {}, badges = mapOf(ShifaTab.Messages to 3))
        }
        ShifaNavBar(selected = ShifaTab.Messages, onSelect = {}, badges = mapOf(ShifaTab.Messages to 120))
    }

private const val INFO =
    "This serves as an initial consultation for you discuss an issue with the doctor, and decide which procedures " +
        "are needed to move forward."
