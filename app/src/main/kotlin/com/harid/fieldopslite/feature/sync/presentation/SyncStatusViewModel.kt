package com.harid.fieldopslite.feature.sync.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.comparison.ConflictDiffCalculator
import com.harid.fieldopslite.feature.sync.domain.model.SyncError
import com.harid.fieldopslite.feature.sync.domain.model.SyncRunOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveConflictsUseCase
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveSyncSummaryUseCase
import com.harid.fieldopslite.feature.sync.domain.usecase.RequestForegroundSyncUseCase
import com.harid.fieldopslite.feature.sync.presentation.mapper.toMessageResId
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

/** State holder for [SyncStatusScreen] coordinating single-flight foreground sync (`FR-008`, `FR-014`). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SyncStatusViewModel
@Inject
constructor(
    observeSyncSummary: ObserveSyncSummaryUseCase,
    observeConflicts: ObserveConflictsUseCase,
    private val requestForegroundSync: RequestForegroundSyncUseCase,
    private val diffCalculator: ConflictDiffCalculator,
) : ViewModel() {
    private val localManualSyncActive = MutableStateFlow(false)
    private val transientErrorResId = MutableStateFlow<Int?>(null)
    private val effectChannel = Channel<SyncStatusEffect>(Channel.BUFFERED)
    val effects: Flow<SyncStatusEffect> = effectChannel.receiveAsFlow()

    private val summaryFlow = observeSyncSummary()
    private val conflictsFlow = summaryFlow.flatMapLatest { summary ->
        when (summary.ownerScope) {
            OwnerScope.DeviceLocal -> flowOf(emptyList())
            is OwnerScope.Account -> observeConflicts(summary.ownerScope).map { outcome ->
                (outcome as? AppOutcome.Success)?.value.orEmpty()
            }
        }
    }

    val uiState: StateFlow<SyncStatusUiState> = combine(
        summaryFlow,
        conflictsFlow,
        localManualSyncActive,
        transientErrorResId,
    ) { summary, conflicts, manualActive, inlineError ->
        mapSummaryToUiState(summary, conflicts, manualActive, inlineError)
    }
        .map<SyncStatusUiState, SyncStatusUiState> { it }
        .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(SyncStatusUiState.Error(R.string.sync_error_unknown))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SyncStatusUiState.Loading,
        )

    fun onEvent(event: SyncStatusUiEvent) {
        when (event) {
            SyncStatusUiEvent.NavigateBackClicked -> effectChannel.trySend(SyncStatusEffect.NavigateBack)
            SyncStatusUiEvent.SyncNowClicked -> triggerForegroundSync()
            is SyncStatusUiEvent.ConflictClicked ->
                effectChannel.trySend(SyncStatusEffect.NavigateToConflict(event.taskId))
        }
    }

    private fun triggerForegroundSync() {
        val current = uiState.value as? SyncStatusUiState.Content ?: return
        if (!current.canSyncNow || localManualSyncActive.value) {
            return
        }
        localManualSyncActive.value = true
        transientErrorResId.value = null
        viewModelScope.launch {
            try {
                when (val outcome = requestForegroundSync()) {
                    is AppOutcome.Success -> when (val run = outcome.value) {
                        is SyncRunOutcome.Succeeded -> {
                            transientErrorResId.value = null
                            effectChannel.trySend(SyncStatusEffect.ShowMessage(R.string.sync_completed_message))
                        }

                        SyncRunOutcome.NothingToSync -> {
                            transientErrorResId.value = null
                            effectChannel.trySend(SyncStatusEffect.ShowMessage(R.string.sync_nothing_to_sync_message))
                        }

                        is SyncRunOutcome.PartialFailure -> {
                            transientErrorResId.value = run.error.toMessageResId()
                            effectChannel.trySend(SyncStatusEffect.ShowMessage(R.string.sync_partial_failure_message))
                        }

                        SyncRunOutcome.StoppedByAccountChange -> {
                            effectChannel.trySend(
                                SyncStatusEffect.ShowMessage(R.string.sync_stopped_account_changed_message),
                            )
                        }
                    }

                    is AppOutcome.Failure -> {
                        val messageRes = outcome.error.toMessageResId()
                        transientErrorResId.value = messageRes
                        effectChannel.trySend(SyncStatusEffect.ShowMessage(messageRes))
                    }
                }
            } finally {
                localManualSyncActive.value = false
            }
        }
    }

    private fun mapSummaryToUiState(
        summary: SyncStateSummary,
        conflicts: List<com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot>,
        manualActive: Boolean,
        inlineErrorResId: Int?,
    ): SyncStatusUiState.Content {
        val isAuthenticated = summary.ownerScope is OwnerScope.Account
        val effectiveSyncing = summary.isSyncInProgress || manualActive
        val effectiveStatus = if (effectiveSyncing) SyncStatus.SYNCING else summary.status
        val effectiveError = inlineErrorResId ?: summary.lastError?.toMessageResId()
        val canSync = isAuthenticated &&
            summary.isFirebaseConfigured &&
            !effectiveSyncing &&
            summary.lastError != SyncError.SessionExpired
        val conflictItems = conflicts.map { snapshot ->
            val diff = diffCalculator.calculate(snapshot)
            SyncConflictItemUi(
                taskId = snapshot.taskId,
                title = snapshot.localTask.title.ifBlank { snapshot.remoteRecord.task.title },
                posture = diff.posture,
                differingFieldCount = diff.differingFields.size,
            )
        }

        return SyncStatusUiState.Content(
            status = effectiveStatus,
            pendingCount = summary.pendingCount,
            conflictedCount = summary.conflictedCount,
            lastSuccessfulSyncText = summary.lastSuccessfulSyncAt?.let(::formatTimestamp),
            errorMessageResId = effectiveError,
            isSyncInProgress = effectiveSyncing,
            isFirebaseConfigured = summary.isFirebaseConfigured,
            isAuthenticated = isAuthenticated,
            canSyncNow = canSync,
            conflicts = conflictItems,
        )
    }

    private fun formatTimestamp(instant: Instant): String = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withZone(ZoneId.systemDefault())
        .format(instant)
}
