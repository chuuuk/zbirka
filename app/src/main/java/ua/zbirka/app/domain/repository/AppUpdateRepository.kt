package ua.zbirka.app.domain.repository

import ua.zbirka.app.domain.model.UpdateCheckResult

/**
 * Repository contract for checking published app updates.
 */
interface AppUpdateRepository {
    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult
}
