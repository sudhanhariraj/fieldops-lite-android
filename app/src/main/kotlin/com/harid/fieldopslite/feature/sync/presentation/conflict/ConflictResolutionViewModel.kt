package com.harid.fieldopslite.feature.sync.presentation.conflict

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.sync.domain.model.ConflictInspection
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.sync.domain.usecase.ObserveConflictUseCase
import com.harid.fieldopslite.feature.sync.domain.usecase.ResolveConflictUseCase
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskError
import com.harid.fieldopslite.feature.task.domain.usecase.GetActiveOwnerScopeUseCase
import com.harid.fieldopslite.feature.task.presentation.mapper.formatCalendarDate
import com.harid.fieldopslite.feature.task.presentation.mapper.formatTimestamp
import com.harid.fieldopslite.feature.task.presentation.mapper.labelResId
import com.harid.fieldopslite.navigation.ConflictResolutionKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Entry-scoped ViewModel managing conflict inspection, manual 5-field editing, and explicit
 * atomic resolution choices (`FR-001`–`FR-010`).
 */
@HiltViewModel(assistedFactory = ConflictResolutionViewModel.Factory::class)
class ConflictResolutionViewModel
@AssistedInject
constructor(
    @Assisted private val navKey: ConflictResolutionKey,
    getActiveOwnerScope: GetActiveOwnerScopeUseCase,
    private val observeConflict: ObserveConflictUseCase,
    private val resolveConflict: ResolveConflictUseCase,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(navKey: ConflictResolutionKey): ConflictResolutionViewModel
    }

    private data class OverlayState(
        val manualDraft: ConflictManualDraftUi = ConflictManualDraftUi(),
        val isSubmitting: Boolean = false,
        @param:StringRes val inlineErrorResId: Int? = null,
    )

    private val overlayState = MutableStateFlow(OverlayState())
    private val latestInspection = MutableStateFlow<ConflictInspection?>(null)
    private val effectChannel = Channel<ConflictResolutionEffect>(Channel.BUFFERED)
    val effects: Flow<ConflictResolutionEffect> = effectChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ConflictResolutionUiState> = getActiveOwnerScope()
        .flatMapLatest { scope ->
            when (scope) {
                OwnerScope.DeviceLocal -> flowOf(AppOutcome.Failure(ConflictResolutionError.Unauthenticated))
                is OwnerScope.Account -> observeConflict(scope, navKey.taskId)
            }
        }
        .combine(overlayState) { outcome, overlay ->
            when (outcome) {
                is AppOutcome.Failure -> {
                    latestInspection.value = null
                    when (outcome.error) {
                        ConflictResolutionError.ConflictNotFound ->
                            ConflictResolutionUiState.NotFound(R.string.conflict_not_found_message)

                        ConflictResolutionError.OwnershipMismatch,
                        ConflictResolutionError.Unauthenticated,
                        ConflictResolutionError.SessionExpired,
                        -> ConflictResolutionUiState.Error(R.string.conflict_error_ownership_mismatch)

                        else -> ConflictResolutionUiState.Error(R.string.conflict_error_message)
                    }
                }

                is AppOutcome.Success -> {
                    val inspection = outcome.value
                    latestInspection.value = inspection
                    if (inspection == null) {
                        ConflictResolutionUiState.NotFound(R.string.conflict_not_found_message)
                    } else {
                        mapToContentState(inspection, overlay)
                    }
                }
            }
        }
        .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(ConflictResolutionUiState.Error(R.string.conflict_error_message))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ConflictResolutionUiState.Loading,
        )

    fun onEvent(event: ConflictResolutionUiEvent) {
        when (event) {
            ConflictResolutionUiEvent.NavigateBackClicked ->
                effectChannel.trySend(ConflictResolutionEffect.NavigateBack)

            ConflictResolutionUiEvent.KeepLocalClicked ->
                submitChoice(ConflictResolutionChoice.KeepLocal, R.string.conflict_resolved_local_message)

            ConflictResolutionUiEvent.AcceptRemoteClicked ->
                submitChoice(ConflictResolutionChoice.AcceptRemote, R.string.conflict_resolved_remote_message)

            ConflictResolutionUiEvent.AcceptDeletionClicked ->
                submitChoice(ConflictResolutionChoice.AcceptDeletion, R.string.conflict_resolved_deletion_message)

            ConflictResolutionUiEvent.KeepLocalDeletionClicked ->
                submitChoice(
                    ConflictResolutionChoice.KeepLocalDeletion,
                    R.string.conflict_resolved_local_deletion_message,
                )

            ConflictResolutionUiEvent.StartManualResolveClicked -> startEditingFrom(useLocal = true)

            ConflictResolutionUiEvent.CancelManualResolveClicked -> overlayState.update {
                it.copy(manualDraft = ConflictManualDraftUi(isEditing = false), inlineErrorResId = null)
            }

            ConflictResolutionUiEvent.PopulateManualFromLocal -> startEditingFrom(useLocal = true)

            ConflictResolutionUiEvent.PopulateManualFromRemote -> startEditingFrom(useLocal = false)

            is ConflictResolutionUiEvent.ManualTitleChanged -> overlayState.update {
                it.copy(
                    manualDraft = it.manualDraft.copy(title = event.value, titleErrorResId = null),
                    inlineErrorResId = null,
                )
            }

            is ConflictResolutionUiEvent.ManualDescriptionChanged -> overlayState.update {
                it.copy(
                    manualDraft = it.manualDraft.copy(
                        description = event.value,
                        descriptionErrorResId = null,
                    ),
                    inlineErrorResId = null,
                )
            }

            is ConflictResolutionUiEvent.ManualPriorityChanged -> overlayState.update {
                it.copy(
                    manualDraft = it.manualDraft.copy(priority = event.priority),
                    inlineErrorResId = null,
                )
            }

            is ConflictResolutionUiEvent.ManualStatusChanged -> overlayState.update {
                it.copy(
                    manualDraft = it.manualDraft.copy(status = event.status),
                    inlineErrorResId = null,
                )
            }

            is ConflictResolutionUiEvent.ManualDueDateChanged -> overlayState.update {
                it.copy(
                    manualDraft = it.manualDraft.copy(dueDate = event.dueDate),
                    inlineErrorResId = null,
                )
            }

            ConflictResolutionUiEvent.SubmitManualResolveClicked -> submitManualDraft(saveAsNew = false)

            ConflictResolutionUiEvent.SaveAsNewTaskClicked -> submitManualDraft(saveAsNew = true)

            ConflictResolutionUiEvent.DismissInlineError -> overlayState.update {
                it.copy(inlineErrorResId = null)
            }
        }
    }

    private fun startEditingFrom(useLocal: Boolean) {
        val inspection = latestInspection.value ?: return
        val source: Task = if (useLocal) inspection.snapshot.localTask else inspection.snapshot.remoteRecord.task
        overlayState.update {
            it.copy(
                manualDraft = ConflictManualDraftUi(
                    isEditing = true,
                    title = source.title,
                    description = source.description,
                    priority = source.priority,
                    status = source.status,
                    dueDate = source.dueDate,
                ),
                inlineErrorResId = null,
            )
        }
    }

    private fun submitManualDraft(saveAsNew: Boolean) {
        val currentState = uiState.value as? ConflictResolutionUiState.Content ?: return
        val draftUi = currentState.manualDraft
        val taskDraft = if (draftUi.isEditing) {
            TaskDraft(
                title = draftUi.title,
                description = draftUi.description,
                priority = draftUi.priority,
                status = draftUi.status,
                dueDate = draftUi.dueDate,
            )
        } else {
            val local = latestInspection.value?.snapshot?.localTask ?: return
            TaskDraft(
                title = local.title,
                description = local.description,
                priority = local.priority,
                status = local.status,
                dueDate = local.dueDate,
            )
        }

        if (saveAsNew) {
            submitChoice(
                ConflictResolutionChoice.SaveAsNewTask(taskDraft),
                R.string.conflict_resolved_new_task_message,
            )
        } else {
            submitChoice(
                ConflictResolutionChoice.ManualResolve(taskDraft),
                R.string.conflict_resolved_manual_message,
            )
        }
    }

    private fun submitChoice(
        choice: ConflictResolutionChoice,
        @StringRes successMessageResId: Int,
    ) {
        if (overlayState.value.isSubmitting) return
        overlayState.update { it.copy(isSubmitting = true, inlineErrorResId = null) }
        viewModelScope.launch {
            when (val outcome = resolveConflict(navKey.taskId, choice)) {
                is AppOutcome.Success -> {
                    overlayState.update { it.copy(isSubmitting = false) }
                    effectChannel.trySend(ConflictResolutionEffect.ResolvedAndNavigateBack(successMessageResId))
                }

                is AppOutcome.Failure -> handleFailure(outcome.error)
            }
        }
    }

    private fun handleFailure(error: ConflictResolutionError) {
        when (error) {
            is ConflictResolutionError.Validation -> when (error.error) {
                TaskError.Validation.BlankTitle -> overlayState.update {
                    it.copy(
                        isSubmitting = false,
                        manualDraft = it.manualDraft.copy(titleErrorResId = R.string.error_blank_title),
                    )
                }

                is TaskError.Validation.TitleTooLong -> overlayState.update {
                    it.copy(
                        isSubmitting = false,
                        manualDraft = it.manualDraft.copy(titleErrorResId = R.string.error_invalid_task_id),
                    )
                }

                is TaskError.Validation.DescriptionTooLong -> overlayState.update {
                    it.copy(
                        isSubmitting = false,
                        manualDraft = it.manualDraft.copy(
                            descriptionErrorResId = R.string.conflict_error_invalid_action,
                        ),
                    )
                }

                else -> overlayState.update {
                    it.copy(isSubmitting = false, inlineErrorResId = R.string.conflict_error_invalid_action)
                }
            }

            ConflictResolutionError.OwnershipMismatch,
            ConflictResolutionError.Unauthenticated,
            ConflictResolutionError.SessionExpired,
            -> overlayState.update {
                it.copy(isSubmitting = false, inlineErrorResId = R.string.conflict_error_ownership_mismatch)
            }

            is ConflictResolutionError.InvalidChoiceForPosture -> overlayState.update {
                it.copy(isSubmitting = false, inlineErrorResId = R.string.conflict_error_invalid_action)
            }

            ConflictResolutionError.ConflictNotFound -> overlayState.update {
                it.copy(isSubmitting = false, inlineErrorResId = R.string.conflict_not_found_message)
            }

            ConflictResolutionError.StorageFailure -> overlayState.update {
                it.copy(isSubmitting = false, inlineErrorResId = R.string.conflict_error_storage)
            }
        }
    }

    private fun mapToContentState(
        inspection: ConflictInspection,
        overlay: OverlayState,
    ): ConflictResolutionUiState.Content {
        val snapshot = inspection.snapshot
        val diff = inspection.diff
        val local = snapshot.localTask
        val remote = snapshot.remoteRecord.task

        val comparisons = buildList {
            if (ConflictDeletionPosture.ACTIVE_BOTH != diff.posture) {
                add(
                    ConflictFieldDiffUi(
                        field = ConflictField.DELETION_STATE,
                        labelResId = R.string.conflict_field_deletion_label,
                        localValueResId = if (local.deletedAt != null) {
                            R.string.conflict_state_deleted
                        } else {
                            R.string.conflict_state_active
                        },
                        remoteValueResId = if (remote.deletedAt != null) {
                            R.string.conflict_state_deleted
                        } else {
                            R.string.conflict_state_active
                        },
                        isDifferent = ConflictField.DELETION_STATE in diff.differingFields,
                    ),
                )
            }
            add(
                ConflictFieldDiffUi(
                    field = ConflictField.TITLE,
                    labelResId = R.string.task_form_title_label,
                    localValueText = local.title,
                    remoteValueText = remote.title,
                    isDifferent = ConflictField.TITLE in diff.differingFields,
                ),
            )
            add(
                ConflictFieldDiffUi(
                    field = ConflictField.DESCRIPTION,
                    labelResId = R.string.task_detail_description_label,
                    localValueText = local.description.ifBlank { null },
                    remoteValueText = remote.description.ifBlank { null },
                    isDifferent = ConflictField.DESCRIPTION in diff.differingFields,
                ),
            )
            add(
                ConflictFieldDiffUi(
                    field = ConflictField.PRIORITY,
                    labelResId = R.string.task_detail_priority_label,
                    localValueResId = local.priority.labelResId(),
                    remoteValueResId = remote.priority.labelResId(),
                    isDifferent = ConflictField.PRIORITY in diff.differingFields,
                ),
            )
            add(
                ConflictFieldDiffUi(
                    field = ConflictField.STATUS,
                    labelResId = R.string.task_detail_status_label,
                    localValueResId = local.status.labelResId(),
                    remoteValueResId = remote.status.labelResId(),
                    isDifferent = ConflictField.STATUS in diff.differingFields,
                ),
            )
            add(
                ConflictFieldDiffUi(
                    field = ConflictField.DUE_DATE,
                    labelResId = R.string.task_detail_due_date_label,
                    localValueText = local.dueDate?.let(::formatCalendarDate),
                    remoteValueText = remote.dueDate?.let(::formatCalendarDate),
                    isDifferent = ConflictField.DUE_DATE in diff.differingFields,
                ),
            )
        }

        return ConflictResolutionUiState.Content(
            taskId = snapshot.taskId,
            posture = diff.posture,
            localRevisionText = "v${local.revision}",
            remoteRevisionText = "v${remote.revision}",
            localUpdatedAtText = formatTimestamp(local.updatedAt),
            remoteUpdatedAtText = formatTimestamp(remote.updatedAt),
            detectedAtText = formatTimestamp(snapshot.detectedAt),
            fieldComparisons = comparisons,
            manualDraft = overlay.manualDraft,
            isSubmitting = overlay.isSubmitting,
            inlineErrorResId = overlay.inlineErrorResId,
        )
    }
}
