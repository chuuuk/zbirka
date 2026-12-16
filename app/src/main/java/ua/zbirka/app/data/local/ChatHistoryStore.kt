package ua.zbirka.app.data.local

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import java.io.File
import java.util.UUID

@Serializable
data class ChatRecipeIngredient(
    val name: String = "",
    val amount: Double? = null,
    val unit: String = "",
)

@Serializable
data class ChatRecipeCardData(
    val title: String = "",
    val servings: Int = 2,
    @SerialName("time_min")
    val timeMin: Int = 0,
    @SerialName("temperature_c")
    val temperatureC: Int? = null,
    val ingredients: List<ChatRecipeIngredient> = emptyList(),
    val steps: List<String> = emptyList(),
    val intro: String = "",
    @SerialName("quick_replies")
    val quickReplies: List<String> = emptyList(),
) {
    fun toRecipeDraft(targetServings: Int = servings): RecipeDraft {
        val base = servings.coerceAtLeast(1)
        val scaled = targetServings.coerceAtLeast(1)
        val factor = scaled.toDouble() / base.toDouble()
        val domainIngredients = ingredients.mapIndexedNotNull { idx, item ->
            val cleanName = SmartUnitSuggestionPolicy.capitalizeFirst(item.name)
            if (cleanName.isBlank()) return@mapIndexedNotNull null
            val cleanUnit = SmartUnitSuggestionPolicy.normalizeUnitToUkrainian(item.unit)
            val parsedUnit = IngredientParser.parseQuantityOnly(cleanUnit.ifBlank { "за смаком" })
            val scaledAmount = item.amount?.let { amt ->
                PortionScaler.roundForUnit(amt * factor, parsedUnit.unit)
            }
            UnitTokenNormalizer.sanitizeIngredient(
                Ingredient(
                    id = "chat_ing_${idx}_${UUID.randomUUID()}",
                    name = cleanName,
                    normalizedName = IngredientParser.normalizeIngredientName(cleanName),
                    amount = scaledAmount,
                    unit = parsedUnit.unit,
                    customUnit = parsedUnit.customUnit,
                    originalRaw = buildString {
                        append(cleanName)
                        if (scaledAmount != null) {
                            append(" ")
                            append(PortionScaler.formatAmount(scaledAmount, null, parsedUnit.unit))
                        }
                        if (cleanUnit.isNotBlank()) {
                            append(" ")
                            append(cleanUnit)
                        }
                    },
                ),
            )
        }
        val domainSteps = steps
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { idx, text -> Step(order = idx + 1, instruction = text) }
        val now = System.currentTimeMillis()
        return RecipeDraft(
            id = DraftId(UUID.randomUUID().toString()),
            title = SmartUnitSuggestionPolicy.capitalizeFirst(title),
            description = intro.trim(),
            servings = scaled,
            cookTimeMinutes = timeMin.takeIf { it > 0 },
            ingredientGroups = if (domainIngredients.isNotEmpty()) {
                listOf(IngredientGroup(title = null, ingredients = domainIngredients))
            } else {
                emptyList()
            },
            steps = domainSteps,
            sourceType = SourceType.MANUAL,
            updatedAtEpochMs = now,
        )
    }
}

@Serializable
data class PersistedChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val isUser: Boolean = false,
    val isError: Boolean = false,
    val retryQuestion: String? = null,
    val canSaveAsRecipe: Boolean = false,
    val recipeCard: ChatRecipeCardData? = null,
)

@Serializable
data class ChatThread(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val attachedRecipeTitle: String? = null,
    val messages: List<PersistedChatMessage> = emptyList(),
)

@Serializable
private data class ChatHistoryPayload(
    val activeThreadId: String? = null,
    val threads: List<ChatThread> = emptyList(),
)

/**
 * Lightweight local storage for Culinary Chat history (active thread + up to 5 recent threads)
 * persisted in app filesDir as JSON so conversations survive restarts cleanly offline.
 */
class ChatHistoryStore(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun loadThreads(): List<ChatThread> = runCatching {
        if (!file.exists()) return@runCatching emptyList()
        val payload = json.decodeFromString<ChatHistoryPayload>(file.readText(Charsets.UTF_8))
        payload.threads.sortedByDescending { it.updatedAtEpochMs }.take(MAX_THREADS)
    }.getOrDefault(emptyList())

    fun loadActiveThreadId(): String? = runCatching {
        if (!file.exists()) return@runCatching null
        json.decodeFromString<ChatHistoryPayload>(file.readText(Charsets.UTF_8)).activeThreadId
    }.getOrNull()

    fun saveThread(thread: ChatThread, setActive: Boolean = true): List<ChatThread> {
        if (thread.messages.isEmpty()) return loadThreads()
        val existing = loadThreads().filterNot { it.id == thread.id }
        val updated = (listOf(thread) + existing)
            .sortedByDescending { it.updatedAtEpochMs }
            .take(MAX_THREADS)
        val activeId = if (setActive) thread.id else loadActiveThreadId()
        persist(ChatHistoryPayload(activeThreadId = activeId, threads = updated))
        return updated
    }

    fun setActiveThreadId(threadId: String?) {
        val current = loadThreads()
        persist(ChatHistoryPayload(activeThreadId = threadId, threads = current))
    }

    fun deleteThread(threadId: String): List<ChatThread> {
        val remaining = loadThreads().filterNot { it.id == threadId }
        val currentActive = loadActiveThreadId()
        val nextActive = if (currentActive == threadId) null else currentActive
        persist(ChatHistoryPayload(activeThreadId = nextActive, threads = remaining))
        return remaining
    }

    private fun persist(payload: ChatHistoryPayload) {
        runCatching {
            file.writeText(json.encodeToString(payload), Charsets.UTF_8)
        }
    }

    companion object {
        const val MAX_THREADS = 5
        private const val FILE_NAME = "zbirka_chat_history.json"
    }
}
