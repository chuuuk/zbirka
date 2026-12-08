package ua.zbirka.app.domain.usecase

import ua.zbirka.app.domain.model.UpdateCheckResult
import ua.zbirka.app.domain.repository.AppUpdateRepository

/**
 * Pure domain use case that checks whether a newer release is available.
 */
class CheckForAppUpdateUseCase(
    private val appUpdateRepository: AppUpdateRepository,
) {
    suspend operator fun invoke(currentVersion: String): UpdateCheckResult =
        appUpdateRepository.checkForUpdate(currentVersion)
}
