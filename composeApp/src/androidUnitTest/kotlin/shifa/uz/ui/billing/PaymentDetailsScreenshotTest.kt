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
class PaymentDetailsScreenshotTest {
    @Test
    fun paid() {
        captureRoboImage("screenshots/PaymentDetails_paid.png") { PaymentDetailsPaidPreview() }
    }

    @Test
    @Config(qualifiers = "w393dp-h1000dp-xhdpi")
    fun `refunded at the clinic`() {
        captureRoboImage("screenshots/PaymentDetails_refundedClinic.png") { PaymentDetailsRefundedClinicPreview() }
    }

    @Test
    fun `refund on its way`() {
        captureRoboImage("screenshots/PaymentDetails_refundOnItsWay.png") { PaymentDetailsRefundOnItsWayPreview() }
    }

    @Test
    fun `refund due`() {
        captureRoboImage("screenshots/PaymentDetails_refundDue.png") { PaymentDetailsRefundDuePreview() }
    }

    @Test
    fun `receipt saved`() {
        captureRoboImage("screenshots/PaymentDetails_receiptSaved.png") { PaymentDetailsReceiptSavedPreview() }
    }

    @Test
    fun failed() {
        captureRoboImage("screenshots/PaymentDetails_failed.png") { PaymentDetailsFailedPreview() }
    }

    @Test
    fun unknown() {
        captureRoboImage("screenshots/PaymentDetails_unknown.png") { PaymentDetailsUnknownPreview() }
    }

    @Test
    fun `not found`() {
        captureRoboImage("screenshots/PaymentDetails_notFound.png") { PaymentDetailsNotFoundPreview() }
    }

    @Test
    fun error() {
        captureRoboImage("screenshots/PaymentDetails_error.png") { PaymentDetailsErrorPreview() }
    }

    @Test
    fun `long amount at a large font`() {
        captureRoboImage("screenshots/PaymentDetails_longAmount.png") { PaymentDetailsLongAmountPreview() }
    }
}
