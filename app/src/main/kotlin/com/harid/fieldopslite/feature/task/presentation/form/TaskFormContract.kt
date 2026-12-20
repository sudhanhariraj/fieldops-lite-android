package com.harid.fieldopslite.feature.task.presentation.form

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import java.time.LocalDate

sealed interface TaskFormMode {
    data object CREATE : TaskFormMode

    data class EDIT(val taskId: String) : TaskFormMode
}

@Immutable
data class TaskFormUiState(
    val mode: TaskFormMode,
    val isLoading: Boolean = false,
    @param:StringRes val loadErrorResId: Int? = null,
    val title: String = "",
    val description: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val status: TaskStatus = TaskStatus.TODO,
    val dueDate: LocalDate? = null,
    val titleError: UiText? = null,
    val descriptionError: UiText? = null,
    val generalErrorResId: UiText? = null,
    val isSaving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val referenceDate: LocalDate = LocalDate.now(),
)

sealed interface TaskFormUiEvent {
    data class TitleChanged(val title: String) : TaskFormUiEvent

    data class DescriptionChanged(val description: String) : TaskFormUiEvent

    data class PriorityChanged(val priority: TaskPriority) : TaskFormUiEvent

    data class StatusChanged(val status: TaskStatus) : TaskFormUiEvent

    data class DueDateChanged(val dueDate: LocalDate?) : TaskFormUiEvent

    data object SaveClicked : TaskFormUiEvent

    data object RequestNavigateBack : TaskFormUiEvent

    data object DismissDiscardDialog : TaskFormUiEvent

    data object ConfirmDiscardAndNavigateBack : TaskFormUiEvent

    data object RetryLoad : TaskFormUiEvent
}

sealed interface TaskFormEffect {
    data class SavedAndNavigateBack(val taskId: String) : TaskFormEffect

    data object NavigateBack : TaskFormEffect
}
