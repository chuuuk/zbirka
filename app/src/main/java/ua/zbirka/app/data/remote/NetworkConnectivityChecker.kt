package ua.zbirka.app.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.SourceType
import java.util.UUID

sealed interface OfflineImportDecision {
    data object ProceedOnline : OfflineImportDecision
    data class OfflineFallback(val suggestedDraft: RecipeDraft) : OfflineImportDecision
}

/**
 * Pure policy deciding whether an AI import can proceed online or should offer
 * an immediate offline fallback draft preserving the user's pasted link/notes.
 */
object OfflineImportFallbackPolicy {

    fun evaluate(
        isOnline: Boolean,
        rawInput: String?,
        nowEpochMs: Long,
        draftId: DraftId = DraftId(UUID.randomUUID().toString()),
    ): OfflineImportDecision {
        if (isOnline) return OfflineImportDecision.ProceedOnline

        val clean = rawInput?.trim().orEmpty()
        val isUrl = clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true)

        val draft = RecipeDraft(
            id = draftId,
            title = if (isUrl) "" else clean.lineSequence().firstOrNull()?.take(60).orEmpty(),
            description = if (isUrl) "" else clean,
            sourceType = if (isUrl) SourceType.LINK else SourceType.TEXT,
            sourceUrl = if (isUrl) clean else null,
            rawInputText = clean.takeIf { it.isNotEmpty() },
            updatedAtEpochMs = nowEpochMs,
        )
        return OfflineImportDecision.OfflineFallback(suggestedDraft = draft)
    }
}

/**
 * Lightweight ConnectivityManager check for airplane-mode / offline awareness.
 */
class NetworkConnectivityChecker(context: Context) {

    private val appContext = context.applicationContext

    fun isOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
