package com.harid.fieldopslite.feature.task.presentation.detail

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveConflictUseCase
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.usecase.DeleteTaskUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObserveTaskByIdUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskStatusUseCase
import com.harid.fieldopslite.navigation.TaskDetailKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

/** Entry-scoped ViewModel for inspecting, updating status, and deleting a single task (`US2`, `FR-003`, `FR-007`, `FR-008`). */
@HiltViewModel(assistedFactory = TaskDetailViewModel.Factory::class)
class TaskDetailViewModel
@AssistedInject
constructor(
    @Assisted private val navKey: TaskDetailKey,
    private val getActiveOwnerScope: GetActiveOwnerScopeUseCase,
    private val observeTaskById: ObserveTaskByIdUseCase,
    private val observeConflict: ObserveConflictUseCase,
    private val updateTaskStatus: UpdateTaskStatusUseCase,
    private val deleteTask: DeleteTaskUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(navKey: TaskDetailKey): TaskDetailViewModel
    }

    private data class ActionOverlayState(
        val isUpdatingStatus: Boolean = false,
        val isDeleting: Boolean = false,
        val showDeleteConfirmation: Boolean = false,
        @param:StringRes val actionErrorResId: Int? = null,
    )

    private val retryTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val actionState = MutableStateFlow(ActionOverlayState())
    private val effectChannel = Channel<TaskDetailEffect>(Channel.BUFFERED)

    val effects: Flow<TaskDetailEffect> = effectChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TaskDetailUiState> =
        retryTriggers
            .onStart { emit(Unit) }
            .flatMapLatest {
                combine(
                    getActiveOwnerScope().flatMapLatest { scope -> observeTaskById(scope, navKey.taskId) },
                    getActiveOwnerScope().flatMapLatest { scope ->
                        when (scope) {
                            OwnerScope.DeviceLocal -> flowOf(AppOutcome.Success(null))
                            is OwnerScope.Account -> observeConflict(scope, navKey.taskId)
                        }
                    },
                    actionState,
                ) { outcome, conflictOutcome, overlay ->
                    val isConflicted = (conflictOutcome as? AppOutcome.Success)?.value != null
                    when (outcome) {
                        is AppOutcome.Success -> {
                            val today = timeProvider.now().atZone(ZoneId.systemDefault()).toLocalDate()
                            val task = outcome.value
                            val overdue = task.status != TaskStatus.COMPLETED &&
                                task.dueDate?.isBefore(today) == true
                            TaskDetailUiState.Content(
                                task = task.toDetailUiModel(isOverdue = overdue),
                                isConflicted = isConflicted,
                                isUpdatingStatus = overlay.isUpdatingStatus,
                                isDeleting = overlay.isDeleting,
                                showDeleteConfirmation = overlay.showDeleteConfirmation,
                                actionErrorResId = overlay.actionErrorResId,
                            )
                        }
                        is AppOutcome.Failure -> when (outcome.error) {
                            is TaskError.NotFound -> TaskDetailUiState.NotFound(R.string.task_detail_not_found_message)
                            else -> TaskDetailUiState.Error(R.string.task_detail_error_message)
                        }
                    }
                }.catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    emit(TaskDetailUiState.Error(R.string.task_detail_error_message))
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = TaskDetailUiState.Loading,
            )

    fun onEvent(event: TaskDetailUiEvent) {
        when (event) {
            TaskDetailUiEvent.Retry -> retryTriggers.tryEmit(Unit)
            TaskDetailUiEvent.NavigateBackClicked -> effectChannel.trySend(TaskDetailEffect.NavigateBack)
            TaskDetailUiEvent.EditClicked -> {
                val content = uiState.value as? TaskDetailUiState.Content
                if (content?.isConflicted == true) {
                    effectChannel.trySend(TaskDetailEffect.NavigateToConflict(navKey.taskId))
                } else {
                    effectChannel.trySend(TaskDetailEffect.NavigateToEdit(navKey.taskId))
                }
            }
            TaskDetailUiEvent.ResolveConflictClicked ->
                effectChannel.trySend(TaskDetailEffect.NavigateToConflict(navKey.taskId))
            is TaskDetailUiEvent.ChangeStatus -> handleStatusChange(event.newStatus)
            TaskDetailUiEvent.RequestDelete ->
                actionState.update { it.copy(showDeleteConfirmation = true, actionErrorResId = null) }
            TaskDetailUiEvent.DismissDeleteConfirmation ->
                actionState.update { it.copy(showDeleteConfirmation = false) }
            TaskDetailUiEvent.ConfirmDelete -> handleDeleteConfirmed()
            TaskDetailUiEvent.DismissActionError ->
                actionState.update { it.copy(actionErrorResId = null) }
        }
    }

    private fun handleStatusChange(newStatus: TaskStatus) {
        if (actionState.value.isUpdatingStatus || actionState.value.isDeleting) return
        viewModelScope.launch {
            actionState.update { it.copy(isUpdatingStatus = true, actionErrorResId = null) }
            when (updateTaskStatus(getActiveOwnerScope.current(), navKey.taskId, newStatus)) {
                is AppOutcome.Success -> actionState.update { it.copy(isUpdatingStatus = false) }
                is AppOutcome.Failure -> actionState.update {
                    it.copy(isUpdatingStatus = false, actionErrorResId = R.string.error_storage_failure)
                }
            }
        }
    }

    private fun handleDeleteConfirmed() {
        if (actionState.value.isDeleting) return
        viewModelScope.launch {
            actionState.update {
                it.copy(
                    isDeleting = true,
                    showDeleteConfirmation = false,
                    actionErrorResId = null,
                )
            }
            when (deleteTask(getActiveOwnerScope.current(), navKey.taskId)) {
                is AppOutcome.Success -> {
                    actionState.update { it.copy(isDeleting = false) }
                    effectChannel.trySend(TaskDetailEffect.DeletedAndNavigateBack)
                }
                is AppOutcome.Failure -> actionState.update {
                    it.copy(isDeleting = false, actionErrorResId = R.string.error_storage_failure)
                }
            }
        }
    }
}
