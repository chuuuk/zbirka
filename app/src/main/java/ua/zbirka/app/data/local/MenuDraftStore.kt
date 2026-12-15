package ua.zbirka.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.zbirka.app.data.local.backup.BackupCodec
import ua.zbirka.app.data.local.backup.BackupIngredient
import ua.zbirka.app.data.local.backup.BackupMenu
import ua.zbirka.app.data.local.backup.BackupMenuCourse
import ua.zbirka.app.data.local.backup.BackupMenuDish
import ua.zbirka.app.domain.model.Menu

private val Context.zbirkaMenuDraftDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zbirka_menu_draft",
)

/**
 * Dedicated isolated DataStore manager for in-progress menu drafts.
 * Keeps unsubmitted menus completely separate from the main Room `menus` database
 * until the user explicitly taps "Create menu".
 */
class MenuDraftStore(
    private val dataStore: DataStore<Preferences>,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun observeMenuDraft(): Flow<Menu?> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_MENU_DRAFT_JSON]?.trim().orEmpty()
        if (raw.isEmpty()) {
            null
        } else {
            runCatching {
                val dto = json.decodeFromString<BackupMenu>(raw)
                BackupCodec.toDomainMenu(dto).copy(isDraft = true)
            }.getOrNull()
        }
    }

    suspend fun saveMenuDraft(menu: Menu) {
        val dto = BackupMenu(
            id = menu.id.value,
            title = menu.title,
            eventDateIso = menu.eventDateIso,
            guestCount = menu.guestCount,
            notes = menu.notes,
            courses = menu.courses.map { c ->
                BackupMenuCourse(
                    id = c.id,
                    title = c.title,
                    order = c.order,
                    dishes = c.dishes.map { d ->
                        BackupMenuDish(
                            recipeId = d.recipeId.value,
                            order = d.order,
                            servingsOverride = d.servingsOverride,
                            note = d.note,
                            ingredients = d.ingredients.map { ing ->
                                BackupIngredient(
                                    id = ing.id,
                                    name = ing.name,
                                    normalizedName = ing.normalizedName,
                                    amount = ing.amount,
                                    amountMax = ing.amountMax,
                                    unit = ing.unit?.name,
                                    customUnit = ing.customUnit,
                                    note = ing.note,
                                    originalRaw = ing.originalRaw,
                                )
                            },
                        )
                    },
                )
            },
            createdAtEpochMs = menu.createdAtEpochMs,
            updatedAtEpochMs = menu.updatedAtEpochMs,
        )
        val encoded = json.encodeToString(dto)
        dataStore.edit { prefs ->
            prefs[KEY_MENU_DRAFT_JSON] = encoded
        }
    }

    suspend fun clearMenuDraft() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_MENU_DRAFT_JSON)
        }
    }

    companion object {
        private val KEY_MENU_DRAFT_JSON = stringPreferencesKey("menu_draft_json")

        fun create(context: Context): MenuDraftStore =
            MenuDraftStore(context.applicationContext.zbirkaMenuDraftDataStore)
    }
}
