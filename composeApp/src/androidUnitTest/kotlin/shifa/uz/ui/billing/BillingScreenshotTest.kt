package shifa.uz.ui.billing

import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w393dp-h852dp-xhdpi")
class BillingScreenshotTest {
    @Test
    fun loaded() {
        captureRoboImage("screenshots/BillingHistory_loaded.png") { BillingHistoryLoadedPreview() }
    }

    @Test
    fun loading() {
        captureRoboImage("screenshots/BillingHistory_loading.png") { BillingHistoryLoadingPreview() }
    }

    @Test
    fun empty() {
        captureRoboImage("screenshots/BillingHistory_empty.png") { BillingHistoryEmptyPreview() }
    }

    @Test
    fun unavailable() {
        captureRoboImage("screenshots/BillingHistory_unavailable.png") { BillingHistoryUnavailablePreview() }
    }

    @Test
    fun error() {
        captureRoboImage("screenshots/BillingHistory_error.png") { BillingHistoryErrorPreview() }
    }

    @Test
    fun `a failed page keeps the list and ends with Retry`() {
        captureRoboImage("screenshots/BillingHistory_pageFailed.png") { BillingHistoryPageFailedPreview() }
    }
}
