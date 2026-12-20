package com.harid.fieldopslite.feature.settings.domain.model

/** Pure-Kotlin application metadata displayed in Settings (`US4`, `FR-009`). */
data class AppInfo(
    val appName: String,
    val versionName: String,
    val versionCode: Long,
)

/** Expected domain errors when retrieving settings metadata. */
sealed interface SettingsError {
    data object Unavailable : SettingsError
}
