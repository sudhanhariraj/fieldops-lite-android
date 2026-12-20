package com.harid.fieldopslite.feature.settings.domain.usecase

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.settings.domain.model.SettingsError
import com.harid.fieldopslite.feature.settings.domain.repository.AppInfoRepository
import javax.inject.Inject

/** Reads installed application metadata for the Settings screen (`FR-009`). */
class GetAppInfoUseCase
@Inject
constructor(
    private val repository: AppInfoRepository,
) {
    suspend operator fun invoke(): AppOutcome<AppInfo, SettingsError> = repository.getAppInfo()
}
