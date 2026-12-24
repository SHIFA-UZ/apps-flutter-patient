package shifa.uz.ui.billing

import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w402dp-h1400dp-xhdpi")
class PaymentCardScreenshotTest {
    @Test
    fun `all payment cards`() {
        captureRoboImage("screenshots/PaymentCard_all.png") { PaymentCardPreview() }
    }

    @Test
    @Config(qualifiers = "w320dp-h900dp-xhdpi")
    fun `a long amount at a large font on a narrow screen`() {
        captureRoboImage("screenshots/PaymentCard_largeFont.png") { PaymentCardLargeFontPreview() }
    }
}
