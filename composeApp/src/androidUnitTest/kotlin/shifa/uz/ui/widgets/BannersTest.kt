package shifa.uz.ui.widgets

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.test.core.app.ActivityScenario
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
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
    @Before
    fun registerActivity() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
    }

    @Test
    fun `pending and unavailable notices are warnings, confirmations are successes`() {
        assertThat(noticeType(Res.string.comingSoon)).isEqualTo(ShifaBannerType.Warning)
        assertThat(noticeType(Res.string.paymentStillPendingConfirmBooking)).isEqualTo(ShifaBannerType.Warning)
        assertThat(noticeType(Res.string.paymentCancelledSlotReleased)).isEqualTo(ShifaBannerType.Warning)
        assertThat(noticeType(Res.string.copied)).isEqualTo(ShifaBannerType.Success)
        assertThat(noticeType(Res.string.profileUpdatedSuccessfully)).isEqualTo(ShifaBannerType.Success)
    }

    @Test
    fun `a success notice goes after a few seconds`() {
        assertThat(noticeShownAfterWait(stays = false)).isFalse()
    }

    @Test
    fun `a notice that stays is still shown`() {
        assertThat(noticeShownAfterWait(stays = true)).isTrue()
    }

    // The timer runs on the real clock, so this waits it out, then lets the exit animation finish.
    private fun noticeShownAfterWait(stays: Boolean): Boolean {
        var shown = false
        return ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    PreviewTheme {
                        Banners(null, Res.string.copied, noticeStays = stays) {
                            DisposableEffect(Unit) {
                                shown = true
                                onDispose { shown = false }
                            }
                            "Copied"
                        }
                    }
                }
            }
            ShadowLooper.idleMainLooper()
            assertThat(shown).isTrue()
            Thread.sleep(NOTICE_MS + 500)
            ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
            shown // read before the activity closes
        }
    }
}
