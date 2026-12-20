package com.harid.fieldopslite.feature.task.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.ObserveTasksUseCase
import com.harid.fieldopslite.feature.task.domain.usecase.UpdateTaskStatusUseCase
import com.harid.fieldopslite.feature.task.presentation.mapper.toListItemUiModel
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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

/**
 * State holder for the searchable, filterable, sortable Task List (`US3`, `FR-002`, `FR-004`, `FR-010`).
 * Delegates all search/filter/sort evaluation strictly to Feature 002's [ObserveTasksUseCase].
 */
@HiltViewModel
class TaskListViewModel
@Inject
constructor(
    private val getActiveOwnerScope: GetActiveOwnerScopeUseCase,
    private val observeTasks: ObserveTasksUseCase,
    private val updateTaskStatus: UpdateTaskStatusUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    private val criteriaFlow = MutableStateFlow(TaskQuery())
    private val retryTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val effectChannel = Channel<TaskListEffect>(Channel.BUFFERED)

    val effects: Flow<TaskListEffect> = effectChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TaskListUiState> =
        retryTriggers
            .onStart { emit(Unit) }
            .flatMapLatest {
                combine(getActiveOwnerScope(), criteriaFlow) { scope, criteria -> scope to criteria }
                    .flatMapLatest { (scope, criteria) ->
                        observeTasks(scope, criteria).combine(MutableStateFlow(criteria)) { outcome, activeCriteria ->
                            when (outcome) {
                                is AppOutcome.Success -> {
                                    val today = timeProvider.now().atZone(ZoneId.systemDefault()).toLocalDate()
                                    TaskListUiState(
                                        criteria = activeCriteria,
                                        isLoading = false,
                                        tasks = outcome.value.map { task ->
                                            val overdue = task.status != TaskStatus.COMPLETED &&
                                                task.dueDate?.isBefore(today) == true
                                            task.toListItemUiModel(isOverdue = overdue)
                                        },
                                        errorMessageResId = null,
                                    )
                                }
                                is AppOutcome.Failure -> TaskListUiState(
                                    criteria = activeCriteria,
                                    isLoading = false,
                                    tasks = emptyList(),
                                    errorMessageResId = R.string.task_list_error_message,
                                )
                            }
                        }
                    }.catch { throwable ->
                        if (throwable is CancellationException) throw throwable
                        emit(
                            TaskListUiState(
                                criteria = criteriaFlow.value,
                                isLoading = false,
                                tasks = emptyList(),
                                errorMessageResId = R.string.task_list_error_message,
                            ),
                        )
                    }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = TaskListUiState(isLoading = true),
            )

    fun onEvent(event: TaskListUiEvent) {
        when (event) {
            is TaskListUiEvent.SearchQueryChanged ->
                criteriaFlow.update { it.copy(searchQuery = event.query) }
            is TaskListUiEvent.ToggleStatusFilter ->
                criteriaFlow.update { it.copy(statuses = toggleSetElement(it.statuses, event.status)) }
            is TaskListUiEvent.TogglePriorityFilter ->
                criteriaFlow.update { it.copy(priorities = toggleSetElement(it.priorities, event.priority)) }
            is TaskListUiEvent.SelectSort ->
                criteriaFlow.update { it.copy(sortBy = event.sortBy, sortDirection = event.sortDirection) }
            TaskListUiEvent.ClearCriteria ->
                criteriaFlow.update {
                    it.copy(
                        searchQuery = "",
                        statuses = emptySet<TaskStatus>(),
                        priorities = emptySet<TaskPriority>(),
                    )
                }
            TaskListUiEvent.Retry -> retryTriggers.tryEmit(Unit)
            is TaskListUiEvent.OpenTaskClicked ->
                effectChannel.trySend(TaskListEffect.NavigateToTaskDetail(event.taskId))
            TaskListUiEvent.CreateTaskClicked ->
                effectChannel.trySend(TaskListEffect.NavigateToCreateTask)
            is TaskListUiEvent.ChangeTaskStatus -> handleStatusChange(event.taskId, event.newStatus)
        }
    }

    private fun handleStatusChange(
        taskId: String,
        newStatus: TaskStatus,
    ) {
        viewModelScope.launch {
            when (updateTaskStatus(getActiveOwnerScope.current(), taskId, newStatus)) {
                is AppOutcome.Success -> Unit
                is AppOutcome.Failure -> effectChannel.trySend(TaskListEffect.ShowMessage(R.string.error_storage_failure))
            }
        }
    }

    private fun <T> toggleSetElement(
        current: Set<T>,
        element: T,
    ): Set<T> = if (element in current) current - element else current + element
}
