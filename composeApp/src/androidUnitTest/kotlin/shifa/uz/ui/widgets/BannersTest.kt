package shifa.uz.ui.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import com.google.common.truth.Truth.assertThat
import org.jetbrains.compose.resources.StringResource
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.comingSoon
import shifa.composeapp.generated.resources.copied
import shifa.composeapp.generated.resources.paymentCancelledSlotReleased
import shifa.composeapp.generated.resources.paymentStillPendingConfirmBooking
import shifa.composeapp.generated.resources.profileUpdatedSuccessfully
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BannersTest {
    @Test
    fun `pending and unavailable notices are warnings, confirmations are successes`() {
        assertThat(noticeType(Res.string.comingSoon)).isEqualTo(ShifaBannerType.Warning)
        assertThat(noticeType(Res.string.paymentStillPendingConfirmBooking)).isEqualTo(ShifaBannerType.Warning)
        assertThat(noticeType(Res.string.paymentCancelledSlotReleased)).isEqualTo(ShifaBannerType.Warning)
        assertThat(noticeType(Res.string.copied)).isEqualTo(ShifaBannerType.Success)
        assertThat(noticeType(Res.string.profileUpdatedSuccessfully)).isEqualTo(ShifaBannerType.Success)
    }

    @Test
    fun `a success notice goes after a few seconds, and the same notice set again shows again`() {
        var notice by mutableStateOf<StringResource?>(Res.string.copied)
        var shown = false
        composeInActivity({
            // Not a preview, so the timer runs.
            CompositionLocalProvider(LocalInspectionMode provides false) {
                Banners(null, notice, onNoticeGone = { notice = null }) { shownWhile { shown = it } }
            }
        }) {
            assertThat(shown).isTrue()
            waitOutNotice()
            assertThat(shown).isFalse()
            assertThat(notice).isNull()

            notice = Res.string.copied
            ShadowLooper.idleMainLooper()
            assertThat(shown).isTrue()
        }
    }

    @Test
    fun `a pending notice stays`() {
        var shown = false
        composeInActivity({
            CompositionLocalProvider(LocalInspectionMode provides false) {
                Banners(null, Res.string.paymentStillPendingConfirmBooking) { shownWhile { shown = it } }
            }
        }) {
            waitOutNotice()
            assertThat(shown).isTrue()
        }
    }

    // The timer runs on the real clock, so this waits it out, then lets the exit animation finish.
    private fun waitOutNotice() {
        Thread.sleep(NOTICE_MS + 500)
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
    }

    @Composable
    private fun shownWhile(set: (Boolean) -> Unit): String {
        DisposableEffect(Unit) {
            set(true)
            onDispose { set(false) }
        }
        return "Notice"
    }
}
