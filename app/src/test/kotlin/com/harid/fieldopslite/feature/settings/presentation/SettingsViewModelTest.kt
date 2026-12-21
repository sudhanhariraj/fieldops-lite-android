package com.harid.fieldopslite.feature.settings.presentation

import app.cash.turbine.test
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.dispatchers.MainDispatcherExtension
import com.harid.fieldopslite.feature.auth.domain.FakeAuthRepository
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.usecase.GetAuthConfigurationStatusUseCase
import com.harid.fieldopslite.feature.auth.domain.usecase.ObserveAuthSessionUseCase
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.settings.domain.model.SettingsError
import com.harid.fieldopslite.feature.settings.domain.repository.AppInfoRepository
import com.harid.fieldopslite.feature.settings.domain.usecase.GetAppInfoUseCase
import com.harid.fieldopslite.feature.sync.domain.FakeSyncRepository
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveSyncSummaryUseCase
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @JvmField
    @RegisterExtension
    val mainDispatcherExtension = MainDispatcherExtension()

    private val authRepository = FakeAuthRepository()
    private val syncRepository = FakeSyncRepository()

    private class FakeAppInfoRepository : AppInfoRepository {
        var outcome: AppOutcome<AppInfo, SettingsError> = AppOutcome.Success(
            AppInfo(appName = "FieldOps Lite", versionName = "1.0", versionCode = 1L),
        )

        override suspend fun getAppInfo(): AppOutcome<AppInfo, SettingsError> = outcome
    }

    private fun createViewModel(appInfoRepo: FakeAppInfoRepository = FakeAppInfoRepository()): SettingsViewModel = SettingsViewModel(
        getAppInfo = GetAppInfoUseCase(appInfoRepo),
        observeAuthSession = ObserveAuthSessionUseCase(authRepository),
        getAuthConfigurationStatus = GetAuthConfigurationStatusUseCase(authRepository),
        observeSyncSummary = ObserveSyncSummaryUseCase(syncRepository),
    )

    @Test
    fun `FR-009 US4 GetAppInfoUseCase and SettingsViewModel load Content, observe auth status, and handle Retry`() = runTest {
        val repository = FakeAppInfoRepository().apply {
            outcome = AppOutcome.Failure(SettingsError.Unavailable)
        }
        val viewModel = createViewModel(repository)

        viewModel.uiState.test {
            assertEquals(SettingsUiState.Loading, awaitItem())
            assertEquals(SettingsUiState.Error(R.string.settings_error_message), awaitItem())

            repository.outcome = AppOutcome.Success(
                AppInfo(appName = "FieldOps Lite", versionName = "1.0", versionCode = 1L),
            )
            viewModel.onEvent(SettingsUiEvent.Retry)
            advanceUntilIdle()

            val content = expectMostRecentItem() as SettingsUiState.Content
            assertEquals("FieldOps Lite", content.appInfo.appName)
            assertEquals(AccountStatusUi.SignedOutLocal, content.accountStatus)
            assertEquals(SyncStatusUi.LocalOnly, content.syncStatus)

            authRepository.setSession(
                AuthSession.Authenticated(AccountIdentity("uid-1", "worker@fieldops.com")),
            )
            syncRepository.summaryFlow.value = SyncStateSummary(
                ownerScope = OwnerScope.Account("uid-1"),
                status = SyncStatus.PENDING,
                pendingCount = 2,
                conflictedCount = 0,
                lastSuccessfulSyncAt = null,
                lastError = null,
                isSyncInProgress = false,
                isFirebaseConfigured = true,
            )
            advanceUntilIdle()
            val signedInContent = expectMostRecentItem() as SettingsUiState.Content
            assertEquals(AccountStatusUi.SignedIn("worker@fieldops.com"), signedInContent.accountStatus)
            assertEquals(SyncStatusUi.Pending(2), signedInContent.syncStatus)

            authRepository.setSession(AuthSession.SessionExpired("worker@fieldops.com"))
            advanceUntilIdle()
            val expiredContent = expectMostRecentItem() as SettingsUiState.Content
            assertEquals(AccountStatusUi.SessionExpired("worker@fieldops.com"), expiredContent.accountStatus)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `FR-011 US4 reports Unconfigured when Firebase config is missing and signed out`() = runTest {
        authRepository.isFirebaseConfigured = false
        val viewModel = createViewModel()
        advanceUntilIdle()

        val content = viewModel.uiState.value as SettingsUiState.Content
        assertEquals(AccountStatusUi.Unconfigured, content.accountStatus)
    }

    @Test
    fun `FR-009 US4 emits navigation effects for Account and Sync Status`() = runTest {
        val viewModel = createViewModel()

        viewModel.effects.test {
            viewModel.onEvent(SettingsUiEvent.OpenAccount)
            assertEquals(SettingsEffect.NavigateToAccount, awaitItem())

            viewModel.onEvent(SettingsUiEvent.OpenSyncStatus)
            assertEquals(SettingsEffect.NavigateToSyncStatus, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
