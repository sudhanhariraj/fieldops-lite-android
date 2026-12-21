package com.harid.fieldopslite.feature.sync.presentation.conflict

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import java.time.LocalDate

/** Comparison row representing one compared task property in [ConflictResolutionScreen] (`FR-001`). */
@Immutable
data class ConflictFieldDiffUi(
    val field: ConflictField,
    @param:StringRes val labelResId: Int,
    val localValueText: String? = null,
    val remoteValueText: String? = null,
    @param:StringRes val localValueResId: Int? = null,
    @param:StringRes val remoteValueResId: Int? = null,
    val isDifferent: Boolean,
)

/** Editable 5-field draft state for manual conflict resolution (`FR-002`, `FR-004`). */
@Immutable
data class ConflictManualDraftUi(
    val isEditing: Boolean = false,
    val title: String = "",
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val status: TaskStatus = TaskStatus.TODO,
    val dueDate: LocalDate? = null,
    @param:StringRes val titleErrorResId: Int? = null,
    @param:StringRes val descriptionErrorResId: Int? = null,
)

/** Immutable UI state for [ConflictResolutionScreen]. */
@Immutable
sealed interface ConflictResolutionUiState {
    data object Loading : ConflictResolutionUiState

    data class NotFound(@param:StringRes val messageResId: Int) : ConflictResolutionUiState

    data class Error(@param:StringRes val messageResId: Int) : ConflictResolutionUiState

    data class Content(
        val taskId: String,
        val posture: ConflictDeletionPosture,
        val localRevisionText: String,
        val remoteRevisionText: String,
        val localUpdatedAtText: String,
        val remoteUpdatedAtText: String,
        val detectedAtText: String,
        val fieldComparisons: List<ConflictFieldDiffUi>,
        val manualDraft: ConflictManualDraftUi = ConflictManualDraftUi(),
        val isSubmitting: Boolean = false,
        @param:StringRes val inlineErrorResId: Int? = null,
    ) : ConflictResolutionUiState
}

/** User events dispatched from [ConflictResolutionScreen]. */
sealed interface ConflictResolutionUiEvent {
    data object NavigateBackClicked : ConflictResolutionUiEvent

    data object KeepLocalClicked : ConflictResolutionUiEvent

    data object AcceptRemoteClicked : ConflictResolutionUiEvent

    data object AcceptDeletionClicked : ConflictResolutionUiEvent

    data object KeepLocalDeletionClicked : ConflictResolutionUiEvent

    data object StartManualResolveClicked : ConflictResolutionUiEvent

    data object SaveAsNewTaskClicked : ConflictResolutionUiEvent

    data object CancelManualResolveClicked : ConflictResolutionUiEvent

    data object PopulateManualFromLocal : ConflictResolutionUiEvent

    data object PopulateManualFromRemote : ConflictResolutionUiEvent

    data class ManualTitleChanged(val value: String) : ConflictResolutionUiEvent

    data class ManualDescriptionChanged(val value: String) : ConflictResolutionUiEvent

    data class ManualPriorityChanged(val priority: TaskPriority) : ConflictResolutionUiEvent

    data class ManualStatusChanged(val status: TaskStatus) : ConflictResolutionUiEvent

    data class ManualDueDateChanged(val dueDate: LocalDate?) : ConflictResolutionUiEvent

    data object SubmitManualResolveClicked : ConflictResolutionUiEvent

    data object DismissInlineError : ConflictResolutionUiEvent
}

/** One-shot UI effects emitted by [ConflictResolutionViewModel]. */
sealed interface ConflictResolutionEffect {
    data object NavigateBack : ConflictResolutionEffect

    data class ResolvedAndNavigateBack(@param:StringRes val messageResId: Int) : ConflictResolutionEffect
}
