package shifa.uz.ui.billing

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import shifa.composeapp.generated.resources.Res
import shifa.composeapp.generated.resources.payment
import shifa.composeapp.generated.resources.paymentStatusFailed
import shifa.composeapp.generated.resources.paymentStatusPaid
import shifa.composeapp.generated.resources.paymentStatusPartlyRefunded
import shifa.composeapp.generated.resources.paymentStatusRefundPending
import shifa.composeapp.generated.resources.paymentStatusRefunded
import shifa.composeapp.generated.resources.refundByClinic
import shifa.composeapp.generated.resources.refundReasonOvercharge
import shifa.composeapp.generated.resources.refundReasonServiceNotProvided
import shifa.composeapp.generated.resources.refundReasonVisitCancelled
import shifa.uz.data.model.Payment
import shifa.uz.ui.widgets.ShifaAppointmentStatus.Error
import shifa.uz.ui.widgets.ShifaAppointmentStatus.Successful
import shifa.uz.ui.widgets.ShifaAppointmentStatus.Warning

class PaymentUiTest {
    @Test
    fun `each status has its badge and label, and an unknown one is neutral`() {
        mapOf(
            Payment.PAID to (Successful to Res.string.paymentStatusPaid),
            Payment.REFUND_PENDING to (Warning to Res.string.paymentStatusRefundPending),
            Payment.REFUNDED to (Successful to Res.string.paymentStatusRefunded),
            Payment.PARTIALLY_REFUNDED to (Successful to Res.string.paymentStatusPartlyRefunded),
            Payment.FAILED to (Error to Res.string.paymentStatusFailed),
            "DISPUTED" to (Warning to Res.string.payment),
            "" to (Warning to Res.string.payment),
        ).forEach { (status, expected) ->
            val ui = Payment(status = status).statusUi()
            assertThat(ui.badge to ui.label).isEqualTo(expected)
        }
        // A refund the clinic still owes shows in the row, whatever the status.
        listOf(Payment.PAID, Payment.PARTIALLY_REFUNDED).forEach {
            val ui = Payment(status = it, refundDue = true).statusUi()
            assertThat(ui.badge to ui.label).isEqualTo(Warning to Res.string.refundByClinic)
        }
    }

    @Test
    fun `three refund reasons have a text, the others none`() {
        assertThat(refundReason("VISIT_CANCELLED")).isEqualTo(Res.string.refundReasonVisitCancelled)
        assertThat(refundReason("SERVICE_NOT_PROVIDED")).isEqualTo(Res.string.refundReasonServiceNotProvided)
        assertThat(refundReason("OVERCHARGE")).isEqualTo(Res.string.refundReasonOvercharge)
        listOf("PATIENT_COMPLAINT", "OTHER", "", null).forEach { assertThat(refundReason(it)).isNull() }
    }
}
