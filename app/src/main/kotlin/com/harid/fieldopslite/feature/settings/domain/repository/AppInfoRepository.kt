package com.harid.fieldopslite.feature.settings.domain.repository

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.settings.domain.model.SettingsError

/** Supplies installed application metadata without exposing Android [android.content.Context] to domain or ViewModels. */
interface AppInfoRepository {
    suspend fun getAppInfo(): AppOutcome<AppInfo, SettingsError>
}
