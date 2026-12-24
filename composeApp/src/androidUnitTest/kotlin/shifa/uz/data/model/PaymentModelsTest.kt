package shifa.uz.data.model

import com.google.common.truth.Truth.assertThat
import kotlinx.datetime.LocalDate
import org.junit.Test
import java.util.TimeZone

class PaymentModelsTest {
    private val paid = Payment(ref = "PAY-7", status = Payment.PAID, amountMinor = 15_000_000, currency = "UZS")

    private fun refund(
        status: String? = Payment.REFUND_DONE,
        amountMinor: Long? = 3_000_000,
        currency: String? = "UZS",
    ) = PaymentRefund(amountMinor, currency, Payment.ROUTE_CLINIC, status, "2026-12-02")

    @Test
    fun `the shown id is hash PAY-n, and a failed attempt has none`() {
        assertThat(paid.shownId).isEqualTo("#PAY-7")
        assertThat(paid.copy(status = Payment.FAILED).shownId).isNull()
    }

    @Test
    fun `a ref has 1 to 18 digits, as the backend reads it`() {
        assertThat(paid.copy(ref = "PAY-" + "9".repeat(18)).hasRef).isTrue()
        assertThat(paid.copy(ref = "PAY-" + "9".repeat(19)).hasRef).isFalse()
        assertThat(paid.copy(ref = "PAY-").hasRef).isFalse()
    }

    @Test
    fun `the date is the server's day, whatever the phone's zone`() {
        val phone = TimeZone.getDefault()
        try {
            listOf("America/Los_Angeles", "Asia/Tashkent").forEach {
                TimeZone.setDefault(TimeZone.getTimeZone(it))
                assertThat(paid.copy(paidOn = "2026-12-01").day).isEqualTo(LocalDate(2026, 12, 1))
                assertThat(refund().day).isEqualTo(LocalDate(2026, 12, 2))
            }
        } finally {
            TimeZone.setDefault(phone)
        }
    }

    @Test
    fun `a date that does not parse, or an instant, is no date`() {
        listOf("2026-11-30T20:00:00Z", "", "12.12.2026", null).forEach {
            assertThat(paid.copy(paidOn = it).day).isNull()
            assertThat(refund().copy(refundedOn = it).day).isNull()
        }
    }

    @Test
    fun `only refunds done or in transit, with their own amount and currency, are shown`() {
        val shown = listOf(refund(), refund(Payment.REFUND_IN_TRANSIT))
        val hidden =
            listOf(
                refund("REQUESTED"),
                refund("FAILED"),
                refund("SOMETHING_NEW"),
                refund(null),
                refund(amountMinor = null),
                refund(amountMinor = 0),
                refund(amountMinor = -5),
                refund(currency = null),
                refund(currency = ""),
                refund(currency = "UZ"),
                refund(currency = "12$"),
            )

        assertThat(paid.copy(refunds = hidden + shown).shownRefunds).containsExactlyElementsIn(shown).inOrder()
    }

    @Test
    fun `a refund prints its own currency, never the payment's`() {
        assertThat(refund(currency = "USD").amount).isEqualTo("30\u00A0000 USD")
    }

    @Test
    fun `money prints as the server does`() {
        assertThat(moneyText(15_000_000, "UZS")).isEqualTo("150\u00A0000 UZS")
        assertThat(moneyText(1_050, "USD")).isEqualTo("10.50 USD")
        assertThat(moneyText(49, "UZS")).isEqualTo("0.49 UZS")
        assertThat(moneyText(0, "UZS")).isEqualTo("0 UZS")
        assertThat(moneyText(-100_000, "UZS")).isEqualTo("-1\u00A0000 UZS")
        assertThat(moneyText(-49, "UZS")).isEqualTo("-0.49 UZS")
        assertThat(moneyText(12_345_678_901_200, "UZS")).isEqualTo("123\u00A0456\u00A0789\u00A0012 UZS")
        assertThat(moneyText(100, "")).isEqualTo("1")
    }

    @Test
    fun `the refunded amount is absent when missing or zero`() {
        assertThat(paid.refunded).isNull()
        assertThat(paid.copy(refundedMinor = 0).refunded).isNull()
        assertThat(paid.copy(refundedMinor = 3_000_000).refunded).isEqualTo("30\u00A0000 UZS")
    }

    @Test
    fun `a receipt counts only when its kind is FILE`() {
        assertThat(paid.copy(receipt = PaymentReceipt("FILE")).hasReceipt).isTrue()
        assertThat(paid.copy(receipt = PaymentReceipt("PROVIDER_LINK")).hasReceipt).isFalse()
        assertThat(paid.copy(receipt = PaymentReceipt()).hasReceipt).isFalse()
        assertThat(paid.hasReceipt).isFalse()
    }

    @Test
    fun `a payment method shows the backend's name, else the one made from its code`() {
        assertThat(PaymentMethod("CLICK", 1, "UZS", "Click Uzbekistan").name).isEqualTo("Click Uzbekistan")
        assertThat(PaymentMethod("CLICK", 1, "UZS", " ").name).isEqualTo("Click")
        assertThat(PaymentMethod("CLICK", 1, "UZS").name).isEqualTo("Click")
    }

    @Test
    fun `a refunded appointment is refunded, not paid and not dead`() {
        val refunded = Appointment(status = "CONFIRMED", paymentStatus = "REFUNDED")

        assertThat(refunded.isRefunded).isTrue()
        assertThat(refunded.isPaid).isFalse()
        assertThat(refunded.isPaymentDead).isFalse()
    }
}
