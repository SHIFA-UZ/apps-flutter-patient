package shifa.uz.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

// Figma: semantic/space/*. Inset = padding, gap = between siblings in a row, stack = between siblings in a column.
object ShifaSpacing {
    object Inset {
        val Xs = 8.dp
        val Sm = 12.dp
        val Md = 16.dp
        val Lg = 24.dp
    }

    object Gap {
        val Xs = 4.dp
        val Sm = 8.dp
        val Md = 12.dp
        val Lg = 24.dp
    }

    object Stack {
        val Xs = 4.dp
        val Sm = 8.dp
        val Md = 16.dp
    }
}

// Figma: shifa/size/*. Component sizes and strokes bound to these variables.
object ShifaSize {
    val S2 = 2.dp
    val S4 = 4.dp
    val S6 = 6.dp
    val S8 = 8.dp
    val S12 = 12.dp
    val S14 = 14.dp
    val S16 = 16.dp
    val S20 = 20.dp
    val S22 = 22.dp
    val S24 = 24.dp
    val S26 = 26.dp
    val S28 = 28.dp
    val S30 = 30.dp
    val S36 = 36.dp
    val S64 = 64.dp
    val S100 = 100.dp
    val S120 = 120.dp
}

// Sizes Figma sets as raw values (no variable), named <component><Part>. One section per component.
object ShifaDimens {
    // buttons
    val TertiaryButtonPaddingStart = 10.dp
    val TertiaryButtonPaddingEnd = 15.dp
    val TertiaryButtonPaddingVertical = 10.dp

    // action-button with an icon only: the 16 icon and Inset.Xs either side
    val IconActionButton = ShifaSize.S16 + ShifaSpacing.Inset.Xs * 2

    // page-header
    val PageHeaderAvatar = 40.dp

    // cards
    val AppointmentAvatar = 42.dp
    val AppointmentActionHeight = 38.dp
    val DoctorAvatar = 84.dp
    val DoctorAvatarCompact = 48.dp
    val DoctorAvatarIn = 68.dp
    val DoctorBadgeCompact = 17.45.dp
    val DoctorBadgeIn = 19.43.dp
    val DoctorCardInMaxWidth = 272.dp
    val DocumentThumbWidth = 55.dp
    val DocumentThumbHeight = 48.dp
    val TaskIcon = 48.dp
    val ProgressBarGap = 10.dp
    val CheckInCardGap = 9.dp

    // interactive-chip
    val InteractiveChipBorder = 1.dp
    val InteractiveChipIconGap = 5.dp

    // dropdown
    val DropdownMenuMaxHeight = 264.dp // 5.5 options of 48 dp: a longer list scrolls, the half row hints at more

    // switch
    val SwitchWidth = 40.dp
    val SwitchKnob = 15.dp

    // notification, type = message: the content's height (title-bar 22 + 8 + body 26)
    val NotificationAvatar = 56.dp

    // page-header, page = sub, with the chat's avatar
    val SubHeaderAvatar = 32.dp

    // image-container
    val ImageContainerSize = 302.dp

    // chat-bubble
    val ChatBubbleMaxWidth = 360.dp

    // chat-bubble, type = image: a received or sent photo. Figma's is a placeholder, so Flutter's square (08 §5.5.2).
    val ChatImage = 280.dp

    // chat-bubble, voice: not in Figma, Flutter's player row (08 §5.5.3)
    val ChatVoiceWidth = 220.dp

    // skeletons (not in Figma): a placeholder chat bubble (one line in its padding) and a slot chip
    val ChatSkeletonHeight = 50.dp
    val ChipSkeletonHeight = 34.dp

    // section
    val SectionBorder = 1.dp

    // nav-bar
    val NavBarTileWidth = 65.dp

    // splash (1614:12212 → 1614:12237). Blob centres are offsets from the screen centre.
    val SplashTile = 178.dp
    val SplashTileRadius = 37.dp
    val SplashBlobWidth = 891.563.dp
    val SplashBlobHeight = 609.879.dp
    val SplashBlobBlur = 25.dp
    val SplashBlobAStart = DpOffset((-99.61).dp, 139.6.dp)
    val SplashBlobAEnd = DpOffset((-81.16).dp, 388.84.dp)
    val SplashBlobBStart = DpOffset((-10.16).dp, (-233.16).dp)
    val SplashBlobBEnd = DpOffset(107.84.dp, (-376.16).dp)

    // login (1614:12247)
    val LoginHeroHeight = 358.dp
    val LoginHeroTile = 111.dp
    val LoginLogo = DpSize(59.dp, 43.dp)
    val LoginFooterHeight = 66.dp

    // create account (1631:10131, 1631:10296, 1631:10449)
    val RegisterAvatar = 280.dp

    // profile (1703:16707, 1703:17376)
    val ProfileAvatar = 52.dp
    val ProfileAvatarLarge = 125.dp

    // live appointment, request to sign (1919:23186); the stroke is Flutter's (06 §10)
    val SignaturePadHeight = 151.dp
    val SignatureStroke = 2.5.dp

    // video call (1791:19370, 1793:15925). Not in Figma: the patient's own picture once the doctor fills the tile.
    val CallControlsHeight = 80.dp
    val CallSelfViewWidth = 96.dp
    val CallSelfViewHeight = 128.dp
    val CallPipWidth = 120.dp // not in Figma: the call shrunk by Back
    val CallPipHeight = 160.dp

    // task calendar-card (1662:18317): the gap between its rows; check-in comment field (1891:21385)
    val CalendarRowGap = 9.dp
    val TextAreaHeight = 134.dp

    // review tray (1887:19946): the tappable stars; review card (1655:16298) avatar
    val RatingStar = 29.dp
    val ReviewAvatar = 37.dp
}

// Figma: shifa/radius/* and semantic/radius/control-*. Full (999) = CircleShape.
object ShifaRadius {
    val Sm = RoundedCornerShape(8.dp)
    val ControlMd = RoundedCornerShape(10.dp) // buttons, inputs, cards
    val ControlLg = RoundedCornerShape(16.dp) // sections, images
    val Xl = RoundedCornerShape(24.dp) // trays, pop-ups
    val Full = CircleShape // tags, action/icon buttons, avatars
}

internal val ShifaShapes =
    Shapes(
        extraSmall = ShifaRadius.Sm,
        small = ShifaRadius.ControlMd,
        medium = ShifaRadius.ControlLg,
        large = ShifaRadius.Xl,
        extraLarge = ShifaRadius.Xl,
    )

// Figma effect styles: DROP_SHADOW, spread 0. Use: Modifier.dropShadow(ShifaRadius.ControlMd, ShifaShadow.Card)
object ShifaShadow {
    val Default = Shadow(radius = 16.dp, color = Color(0x26000000)) // buttons
    val Card = Shadow(radius = 14.dp, color = Color(0x26000000))
    val Tray = Shadow(radius = 26.dp, color = Color(0x66000000)) // trays, modals
    val Dropdown = Shadow(radius = 6.dp, color = Color(0x26000000)) // raw in Figma: expanded dropdown
    val Section = Shadow(radius = 12.7.dp, color = Color(0x26000000)) // raw in Figma: section inside a section
    val NavBar = Shadow(radius = 41.4.dp, color = Color(0x3B000000), offset = DpOffset(2.dp, 2.dp))
}
