package shifa.uz.data.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.jsonArray

/**
 * One payment of the patient: a row of `GET patients/me/payments`, or the detail of `…/{ref}` (with [refunds] and
 * [receipt]). Statuses and codes stay strings, so a value this build does not know still decodes. Money fields are
 * nullable: with `coerceInputValues` a non-null `0` default would turn a missing amount into a real-looking 0.
 * `appointmentId` and `isVideo` keep the backend's wire types. Dates are the server's `YYYY-MM-DD` (the clinic's
 * day); no instant and no time zone is read here.
 */
@Serializable
data class Payment(
    val ref: String = "",
    val status: String = "",
    val channel: String? = null,
    val amountMinor: Long? = null,
    val currency: String? = null,
    val refundedMinor: Long? = null,
    val paidOn: String? = null,
    val providerCode: String? = null,
    val providerName: String? = null,
    val clinicMethod: String? = null,
    val serviceTitle: String? = null,
    val isVideo: Boolean? = null,
    val appointmentId: Long? = null,
    val doctorName: String? = null,
    val clinicName: String? = null,
    val doctorPhotoUrl: String? = null,
    val refundDue: Boolean = false,
    @Serializable(with = RefundList::class)
    val refunds: List<PaymentRefund> = emptyList(), // detail only
    val receipt: PaymentReceipt? = null, // detail only
) {
    val hasRef get() = REF.matches(ref)

    val hasMoney get() = isMoney(amountMinor, currency)

    /** The server's date of the payment. Not `parseDay`: the phone's zone must not decide it. */
    val day get() = localDate(paidOn)

    /** Only reached for a payment with [hasMoney]. */
    val amount get() = moneyText(amountMinor ?: 0, currency.orEmpty())

    val refunded get() = refundedMinor?.takeIf { it > 0 }?.let { moneyText(it, currency.orEmpty()) }

    /** `#PAY-n`; a failed attempt shows none. */
    val shownId get() = if (status == FAILED) null else "#$ref"

    val isClinic get() = channel == CLINIC

    /** Refunds done or on their way, each with its own amount and currency. Oldest first, as sent. */
    val shownRefunds get() = refunds.filter { it.status in SHOWN_REFUNDS && it.hasMoney }

    val hasReceipt get() = receipt?.kind == RECEIPT_FILE

    companion object {
        const val PAID = "PAID"
        const val REFUND_PENDING = "REFUND_PENDING" // reserved for the card route
        const val REFUNDED = "REFUNDED"
        const val PARTIALLY_REFUNDED = "PARTIALLY_REFUNDED"
        const val FAILED = "FAILED"
        const val APP = "APP"
        const val CLINIC = "CLINIC"
        const val ROUTE_CARD = "CARD" // reserved
        const val ROUTE_CLINIC = "CLINIC"
        const val REFUND_DONE = "REFUNDED"
        const val REFUND_IN_TRANSIT = "IN_TRANSIT" // reserved
        const val RECEIPT_FILE = "FILE"

        /**
         * The only form of a payment reference the app accepts: from a row, a notification or a caller. 1 to 18
         * digits, as the backend's `parsePaymentRef` reads it.
         */
        val REF = Regex("PAY-\\d{1,18}")

        private val SHOWN_REFUNDS = setOf(REFUND_DONE, REFUND_IN_TRANSIT)
    }
}

@Serializable
data class PaymentRefund(
    val amountMinor: Long? = null,
    val currency: String? = null,
    val route: String? = null,
    val status: String? = null,
    val refundedOn: String? = null,
    val reasonCode: String? = null,
) {
    val day get() = localDate(refundedOn)

    /** Shown only with an integer amount above 0 and its own 3-letter currency. Never the payment's currency. */
    val hasMoney get() = isMoney(amountMinor, currency) && amountMinor != 0L

    val amount get() = moneyText(amountMinor ?: 0, currency.orEmpty())
}

/** A refund list whose items that do not decode are dropped, as a list row is (`items()`); the payment still loads. */
internal object RefundList : KSerializer<List<PaymentRefund>> {
    private val list = ListSerializer(PaymentRefund.serializer())
    override val descriptor = list.descriptor

    override fun deserialize(decoder: Decoder): List<PaymentRefund> {
        val json = decoder as JsonDecoder
        return json.decodeJsonElement().jsonArray.mapNotNull {
            runCatching { json.json.decodeFromJsonElement(PaymentRefund.serializer(), it) }.getOrNull()
        }
    }

    override fun serialize(
        encoder: Encoder,
        value: List<PaymentRefund>,
    ) = list.serialize(encoder, value)
}

/** Only [kind] is read: `FILE` has a download; any other kind has none. */
@Serializable
data class PaymentReceipt(
    val kind: String? = null,
)

/** The one money check, for a payment and for a refund: an integer amount, not negative, and three ASCII letters. */
internal fun isMoney(
    amountMinor: Long?,
    currency: String?,
) = amountMinor != null && amountMinor >= 0 &&
    currency != null && currency.length == 3 && currency.all { it in 'A'..'Z' || it in 'a'..'z' }

/** A `YYYY-MM-DD` as sent, or null. Never an instant: the phone's zone must not decide a payment's date. */
internal fun localDate(value: String?): LocalDate? =
    value?.let { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
