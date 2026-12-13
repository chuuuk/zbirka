package ua.zbirka.app.data.ai

import android.content.Context
import ua.zbirka.app.R
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Typed HTTP exception for Gemini REST API responses so technical status codes stay in
 * Engineering Menu logs while UI dialogs display clear localized human-readable messages.
 */
class GeminiHttpException(
    val statusCode: Int,
    val detail: String = "",
) : IllegalStateException("Gemini API error ($statusCode)${if (detail.isNotBlank()) ": $detail" else ""}")

enum class ImportErrorKind {
    MISSING_API_KEY,
    INVALID_KEY_FORMAT,
    OFFLINE,
    TIMEOUT,
    SERVICE_UNAVAILABLE,
    RATE_LIMITED,
    AUTH_INVALID,
    PAYMENT_REQUIRED,
    MODEL_UNAVAILABLE,
    SPARSE_EXTRACTION,
    VIDEO_TOO_LARGE,
    INVALID_RESPONSE,
    GENERIC,
}

/**
 * Pure Kotlin classifier + localized message mapper for AI / link / media import errors.
 * Ensures raw technical strings like SocketTimeoutException, timeout, or Gemini API error (503)
 * are never shown directly in user-facing dialogs.
 */
object ImportErrorMapper {

    fun classify(throwable: Throwable): ImportErrorKind {
        if (throwable is SparseExtractionException) return ImportErrorKind.SPARSE_EXTRACTION
        if (throwable is SocketTimeoutException) return ImportErrorKind.TIMEOUT
        if (throwable is UnknownHostException || throwable is ConnectException) return ImportErrorKind.OFFLINE
        if (throwable is GeminiHttpException) {
            val detailLower = throwable.detail.lowercase()
            return when (throwable.statusCode) {
                401, 403 -> ImportErrorKind.AUTH_INVALID
                402 -> ImportErrorKind.PAYMENT_REQUIRED
                400, 404 -> when {
                    detailLower.contains("api key") || detailLower.contains("api_key") ||
                        detailLower.contains("permission") || detailLower.contains("unauthorized") ->
                        ImportErrorKind.AUTH_INVALID
                    detailLower.contains("credit") || detailLower.contains("billing") ||
                        detailLower.contains("payment") || detailLower.contains("insufficient balance") ->
                        ImportErrorKind.PAYMENT_REQUIRED
                    else -> ImportErrorKind.MODEL_UNAVAILABLE
                }
                429 -> ImportErrorKind.RATE_LIMITED
                500, 502, 503, 504 -> ImportErrorKind.SERVICE_UNAVAILABLE
                else -> ImportErrorKind.GENERIC
            }
        }

        val msg = throwable.message.orEmpty().lowercase()
        return when {
            msg.contains("unsupported key format") || msg.contains("invalid key format") -> ImportErrorKind.INVALID_KEY_FORMAT
            msg.contains("api key") || msg.contains("ключ") -> ImportErrorKind.MISSING_API_KEY
            msg.contains("offline") || msg.contains("unknownhost") || msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") || msg.contains("network is unreachable") -> ImportErrorKind.OFFLINE
            msg.contains("timeout") || msg.contains("timed out") -> ImportErrorKind.TIMEOUT
            msg.contains("(402)") || msg.contains(" 402") || msg.contains("payment required") ||
                msg.contains("insufficient credits") || msg.contains("credit balance") -> ImportErrorKind.PAYMENT_REQUIRED
            msg.contains("(503)") || msg.contains(" 503") || msg.contains("(502)") || msg.contains("(504)") ||
                msg.contains("unavailable") || msg.contains("overloaded") -> ImportErrorKind.SERVICE_UNAVAILABLE
            msg.contains("(429)") || msg.contains("quota") || msg.contains("rate limit") -> ImportErrorKind.RATE_LIMITED
            msg.contains("(401)") || msg.contains("(403)") || msg.contains("permission denied") -> ImportErrorKind.AUTH_INVALID
            msg.contains("(404)") || msg.contains("(400)") || msg.contains("model not found") -> ImportErrorKind.MODEL_UNAVAILABLE
            msg.contains("50 mb") || msg.contains("too large") -> ImportErrorKind.VIDEO_TOO_LARGE
            msg.contains("extract") || msg.contains("ingredients or steps") -> ImportErrorKind.SPARSE_EXTRACTION
            msg.contains("json") || msg.contains("candidate") || msg.contains("missing text") ||
                msg.contains("empty response") -> ImportErrorKind.INVALID_RESPONSE
            else -> ImportErrorKind.GENERIC
        }
    }

    fun toUserMessage(context: Context, throwable: Throwable): String {
        return when (classify(throwable)) {
            ImportErrorKind.MISSING_API_KEY -> context.getString(R.string.settings_ai_key_missing)
            ImportErrorKind.INVALID_KEY_FORMAT -> context.getString(R.string.settings_ai_key_invalid_format)
            ImportErrorKind.OFFLINE -> context.getString(R.string.import_error_offline)
            ImportErrorKind.TIMEOUT -> context.getString(R.string.import_error_timeout)
            ImportErrorKind.SERVICE_UNAVAILABLE -> context.getString(R.string.import_error_service_busy)
            ImportErrorKind.RATE_LIMITED -> context.getString(R.string.import_error_rate_limited)
            ImportErrorKind.AUTH_INVALID -> context.getString(R.string.import_error_auth_invalid)
            ImportErrorKind.PAYMENT_REQUIRED -> context.getString(R.string.import_error_payment_required)
            ImportErrorKind.MODEL_UNAVAILABLE -> context.getString(R.string.import_error_model_unavailable)
            ImportErrorKind.SPARSE_EXTRACTION -> context.getString(R.string.ai_sparse_extraction_error)
            ImportErrorKind.VIDEO_TOO_LARGE -> context.getString(R.string.import_error_video_too_large)
            ImportErrorKind.INVALID_RESPONSE -> context.getString(R.string.import_error_invalid_response)
            ImportErrorKind.GENERIC -> context.getString(R.string.import_error_generic)
        }
    }
}
