package com.harid.fieldopslite.feature.sync.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus

/** Summary row representing an unresolved task conflict in [SyncStatusScreen] (`FR-006`). */
@Immutable
data class SyncConflictItemUi(
    val taskId: String,
    val title: String,
    val posture: ConflictDeletionPosture,
    val differingFieldCount: Int,
)

/** Immutable presentation state for [SyncStatusScreen]. */
@Immutable
sealed interface SyncStatusUiState {
    data object Loading : SyncStatusUiState

    data class Content(
        val status: SyncStatus,
        val pendingCount: Int,
        val conflictedCount: Int,
        val lastSuccessfulSyncText: String?,
        @param:StringRes val errorMessageResId: Int?,
        val isSyncInProgress: Boolean,
        val isFirebaseConfigured: Boolean,
        val isAuthenticated: Boolean,
        val canSyncNow: Boolean,
        val conflicts: List<SyncConflictItemUi> = emptyList(),
    ) : SyncStatusUiState

    data class Error(@param:StringRes val messageResId: Int) : SyncStatusUiState
}

/** User events dispatched from [SyncStatusScreen]. */
sealed interface SyncStatusUiEvent {
    data object NavigateBackClicked : SyncStatusUiEvent

    data object SyncNowClicked : SyncStatusUiEvent

    data class ConflictClicked(val taskId: String) : SyncStatusUiEvent
}

/** One-shot UI effects emitted by [SyncStatusViewModel]. */
sealed interface SyncStatusEffect {
    data object NavigateBack : SyncStatusEffect

    data class ShowMessage(@param:StringRes val messageResId: Int) : SyncStatusEffect

    data class NavigateToConflict(val taskId: String) : SyncStatusEffect
}
