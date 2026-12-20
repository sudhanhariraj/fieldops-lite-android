package com.harid.fieldopslite.feature.settings.presentation

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.settings.domain.model.SettingsError
import com.harid.fieldopslite.feature.settings.domain.repository.AppInfoRepository
import com.harid.fieldopslite.feature.settings.domain.usecase.GetAppInfoUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private class FakeAppInfoRepository : AppInfoRepository {
        var outcome: AppOutcome<AppInfo, SettingsError> = AppOutcome.Success(
            AppInfo(appName = "FieldOps Lite", versionName = "1.0", versionCode = 1L),
        )

        override suspend fun getAppInfo(): AppOutcome<AppInfo, SettingsError> = outcome
    }

    @Test
    fun `FR-009 US4 GetAppInfoUseCase and SettingsViewModel load Content and handle Retry after Error`() = runTest {
        val repository = FakeAppInfoRepository().apply {
            outcome = AppOutcome.Failure(SettingsError.Unavailable)
        }
        val viewModel = SettingsViewModel(GetAppInfoUseCase(repository))

        viewModel.uiState.test {
            assertEquals(SettingsUiState.Loading, awaitItem())
            assertEquals(SettingsUiState.Error(R.string.settings_error_message), awaitItem())

            repository.outcome = AppOutcome.Success(
                AppInfo(appName = "FieldOps Lite", versionName = "1.0", versionCode = 1L),
            )
            viewModel.onEvent(SettingsUiEvent.Retry)
            advanceUntilIdle()

            assertEquals(SettingsUiState.Loading, awaitItem())
            val content = awaitItem() as SettingsUiState.Content
            assertEquals("FieldOps Lite", content.appInfo.appName)
            assertEquals("1.0", content.appInfo.versionName)
            assertEquals(R.string.settings_appearance_system, content.appearanceSummaryResId)
            assertFalse(content.accountPlaceholderAvailable)
            assertFalse(content.syncPlaceholderAvailable)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-009 US4 emits navigation effects for Account and Sync Status placeholders`() = runTest {
        val viewModel = SettingsViewModel(GetAppInfoUseCase(FakeAppInfoRepository()))

        viewModel.effects.test {
            viewModel.onEvent(SettingsUiEvent.OpenAccountPlaceholder)
            assertEquals(SettingsEffect.NavigateToAccountPlaceholder, awaitItem())

            viewModel.onEvent(SettingsUiEvent.OpenSyncStatusPlaceholder)
            assertEquals(SettingsEffect.NavigateToSyncStatusPlaceholder, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
