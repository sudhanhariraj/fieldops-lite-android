package com.harid.fieldopslite.feature.task.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.SyncStateSummary
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveSyncSummaryUseCase
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObserveDashboardSummaryUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** State holder for the Dashboard start screen (`US1`, `FR-001`). */
@HiltViewModel
class DashboardViewModel
@Inject
constructor(
    private val getActiveOwnerScope: GetActiveOwnerScopeUseCase,
    private val observeDashboardSummary: ObserveDashboardSummaryUseCase,
    private val updateTaskStatus: UpdateTaskStatusUseCase,
    observeSyncSummary: ObserveSyncSummaryUseCase,
) : ViewModel() {
    private val retryTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val effectChannel = Channel<DashboardEffect>(Channel.BUFFERED)

    val effects: Flow<DashboardEffect> = effectChannel.receiveAsFlow()

    val syncBadge: StateFlow<DashboardSyncBadgeUi> =
        observeSyncSummary()
            .map(::mapSyncBadge)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = DashboardSyncBadgeUi.OfflineReady,
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<DashboardUiState> =
        retryTriggers
            .onStart { emit(Unit) }
            .flatMapLatest {
                getActiveOwnerScope()
                    .flatMapLatest { scope -> observeDashboardSummary(scope) }
                    .map { outcome ->
                        when (outcome) {
                            is AppOutcome.Success -> {
                                val summary = outcome.value
                                if (summary.totalCount == 0) {
                                    DashboardUiState.Empty
                                } else {
                                    DashboardUiState.Content(summary.toUiModel())
                                }
                            }
                            is AppOutcome.Failure -> DashboardUiState.Error(R.string.dashboard_error_message)
                        }
                    }.catch { throwable ->
                        if (throwable is CancellationException) throw throwable
                        emit(DashboardUiState.Error(R.string.dashboard_error_message))
                    }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = DashboardUiState.Loading,
            )

    fun onEvent(event: DashboardUiEvent) {
        when (event) {
            DashboardUiEvent.Retry -> retryTriggers.tryEmit(Unit)
            DashboardUiEvent.CreateTaskClicked ->
                effectChannel.trySend(DashboardEffect.NavigateToCreateTask)
            DashboardUiEvent.ViewAllTasksClicked ->
                effectChannel.trySend(DashboardEffect.NavigateToTaskList)
            is DashboardUiEvent.OpenTaskClicked ->
                effectChannel.trySend(DashboardEffect.NavigateToTaskDetail(event.taskId))
            is DashboardUiEvent.ChangeTaskStatus -> handleStatusChange(event.taskId, event.newStatus)
        }
    }

    private fun mapSyncBadge(summary: SyncStateSummary): DashboardSyncBadgeUi = when {
        !summary.isFirebaseConfigured -> DashboardSyncBadgeUi.OfflineReady
        summary.status == SyncStatus.LOCAL_ONLY -> DashboardSyncBadgeUi.OfflineReady
        summary.status == SyncStatus.SYNCING -> DashboardSyncBadgeUi.Syncing
        summary.status == SyncStatus.CONFLICTED -> DashboardSyncBadgeUi.Conflicted(summary.conflictedCount)
        summary.status == SyncStatus.FAILED -> DashboardSyncBadgeUi.Failed
        summary.status == SyncStatus.PENDING -> DashboardSyncBadgeUi.Pending(summary.pendingCount)
        else -> DashboardSyncBadgeUi.Synced
    }

    private fun handleStatusChange(
        taskId: String,
        newStatus: TaskStatus,
    ) {
        viewModelScope.launch {
            when (updateTaskStatus(getActiveOwnerScope.current(), taskId, newStatus)) {
                is AppOutcome.Success -> Unit
                is AppOutcome.Failure -> effectChannel.trySend(DashboardEffect.ShowMessage(R.string.error_storage_failure))
            }
        }
    }
}
