package shifa.uz.data.payments

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import shifa.uz.data.api.ApiConfig
import shifa.uz.data.api.FAILED_TO_LOAD_PAYMENT
import shifa.uz.data.api.FAILED_TO_LOAD_PAYMENTS
import shifa.uz.data.api.FAILED_TO_LOAD_RECEIPT
import shifa.uz.data.api.apiCall
import shifa.uz.data.api.httpClient
import shifa.uz.data.api.items
import shifa.uz.data.model.ApiException
import shifa.uz.data.model.Page
import shifa.uz.data.model.Payment

/**
 * The patient's Billing History (finance BE-R6). A missing route (a backend before the release) is
 * [ApiException.NotFound], never an empty list. A ref goes into the path, so only `PAY-<digits>` is ever asked for.
 */
class PaymentsRepository(
    private val client: HttpClient = httpClient,
) {
    /** One page, newest first. [filter]: ALL, PAYMENTS or REFUNDS. Rows without a PAY-n ref or money are dropped. */
    suspend fun getPayments(
        page: Int,
        filter: String = "ALL",
        size: Int = PAGE_SIZE,
    ): Result<Page<Payment>> =
        apiCall<JsonElement>(FAILED_TO_LOAD_PAYMENTS) {
            client.get(ApiConfig.Endpoints.PAYMENTS) {
                parameter("page", page)
                parameter("size", size)
                parameter("filter", filter)
            }
        }.map { json ->
            val last = ((json as? JsonObject)?.get("last") as? JsonPrimitive)?.booleanOrNull ?: true
            Page(json.items<Payment>("content").filter { it.hasRef && it.hasMoney }, last)
        }

    /**
     * One payment with its refunds and receipt. A ref that is not PAY-n is NotFound without a request. The answer must
     * be that payment, with money (a refund item that does not decode is dropped by the model, as a list row is).
     */
    suspend fun getPayment(ref: String): Result<Payment> {
        val id = ref.removePrefix("#")
        if (!Payment.REF.matches(id)) return Result.failure(ApiException.NotFound(FAILED_TO_LOAD_PAYMENT))
        return apiCall<Payment>(FAILED_TO_LOAD_PAYMENT) { client.get(ApiConfig.Endpoints.payment(id)) }
            .mapCatching {
                it.takeIf { p -> p.ref == id && p.hasMoney } ?: throw ApiException.ServerError(FAILED_TO_LOAD_PAYMENT)
            }
    }

    /** The uploaded receipt's bytes. The token goes with it: this is the API host. Same ref rule. */
    suspend fun getReceipt(ref: String): Result<ByteArray> {
        val id = ref.removePrefix("#")
        if (!Payment.REF.matches(id)) return Result.failure(ApiException.NotFound(FAILED_TO_LOAD_RECEIPT))
        return apiCall<ByteArray>(FAILED_TO_LOAD_RECEIPT) { client.get(ApiConfig.Endpoints.paymentReceipt(id)) }
            .mapCatching { it.takeIf { b -> b.isNotEmpty() } ?: throw ApiException.ServerError(FAILED_TO_LOAD_RECEIPT) }
    }
}

private const val PAGE_SIZE = 20
