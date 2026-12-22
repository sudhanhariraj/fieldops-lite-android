package com.harid.fieldopslite.feature.sync.presentation

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSectionCard
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsTheme
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.SyncStatus
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent

/** Stateful Navigation 3 route connecting [SyncStatusViewModel] to [SyncStatusScreen]. */
@Composable
fun SyncStatusRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToConflict: (String) -> Unit = {},
    viewModel: SyncStatusViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel, onNavigateBack, onNavigateToConflict, resources) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SyncStatusEffect.NavigateBack -> onNavigateBack()
                is SyncStatusEffect.NavigateToConflict -> onNavigateToConflict(effect.taskId)
                is SyncStatusEffect.ShowMessage ->
                    snackbarHostState.showSnackbar(resources.getString(effect.messageResId))
            }
        }
    }

    SyncStatusScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

/**
 * Stateless Synchronization Status screen built on Feature `004`–`005` Cobalt-Blue Material 3
 * tokens (`FR-008`, `FR-014`, `FR-015`).
 */
@Composable
fun SyncStatusScreen(
    uiState: SyncStatusUiState,
    onEvent: (SyncStatusUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(R.string.sync_screen_title),
                onNavigateBack = { onEvent(SyncStatusUiEvent.NavigateBackClicked) },
            )
        },
    ) { innerPadding ->
        when (uiState) {
            SyncStatusUiState.Loading -> LoadingStateContent(modifier = Modifier.padding(innerPadding))
            is SyncStatusUiState.Error -> CenteredStatusMessage(
                title = stringResource(R.string.sync_screen_title),
                message = stringResource(uiState.messageResId),
                iconResId = R.drawable.ic_warning,
                actionLabel = stringResource(R.string.cd_navigate_back),
                onAction = { onEvent(SyncStatusUiEvent.NavigateBackClicked) },
                modifier = Modifier.padding(innerPadding),
            )

            is SyncStatusUiState.Content -> SyncStatusContent(
                state = uiState,
                onEvent = onEvent,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun SyncStatusContent(
    state: SyncStatusUiState.Content,
    onEvent: (SyncStatusUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(FieldOpsDimens.SpacingLg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FieldOpsDimens.MaxContentWidth),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
        ) {
            if (!state.isFirebaseConfigured) {
                SyncNoticeBanner(
                    title = stringResource(R.string.sync_screen_title),
                    message = stringResource(R.string.sync_status_unconfigured_message),
                    isWarning = false,
                )
            } else if (!state.isAuthenticated) {
                SyncNoticeBanner(
                    title = stringResource(R.string.sync_status_local_only_title),
                    message = stringResource(R.string.sync_status_local_only_message),
                    isWarning = false,
                )
            }

            if (state.errorMessageResId != null) {
                SyncNoticeBanner(
                    title = stringResource(R.string.sync_status_failed_badge),
                    message = stringResource(state.errorMessageResId),
                    isWarning = true,
                )
            }

            FieldOpsSectionCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingLg),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_sync_heading),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        SyncStatusPill(status = state.status)
                    }

                    Text(
                        text = syncStatusSummaryText(state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )

                    SyncMetricRow(
                        label = stringResource(R.string.sync_pending_count_label),
                        value = state.pendingCount.toString(),
                    )
                    SyncMetricRow(
                        label = stringResource(R.string.sync_conflicted_count_label),
                        value = state.conflictedCount.toString(),
                    )
                    SyncMetricRow(
                        label = stringResource(R.string.sync_last_success_label),
                        value = state.lastSuccessfulSyncText
                            ?: stringResource(R.string.sync_last_success_never),
                    )
                }
            }

            Button(
                onClick = { onEvent(SyncStatusUiEvent.SyncNowClicked) },
                enabled = state.canSyncNow,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            ) {
                if (state.isSyncInProgress) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = FieldOpsDimens.SpacingSm)
                            .size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(text = stringResource(R.string.sync_action_syncing))
                } else {
                    Text(text = stringResource(R.string.sync_action_sync_now))
                }
            }

            if (state.conflicts.isNotEmpty()) {
                ConflictedTasksSectionCard(
                    conflicts = state.conflicts,
                    onConflictClick = { taskId -> onEvent(SyncStatusUiEvent.ConflictClicked(taskId)) },
                )
            }

            FieldOpsSectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingLg),
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sync),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.sync_best_effort_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncStatusPill(status: SyncStatus) {
    val (labelRes, containerColor, contentColor) = when (status) {
        SyncStatus.LOCAL_ONLY -> Triple(
            R.string.sync_status_local_only_badge,
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SyncStatus.SYNCED -> Triple(
            R.string.sync_status_synced_badge,
            FieldOpsTheme.colors.completedContainer,
            FieldOpsTheme.colors.onCompletedContainer,
        )

        SyncStatus.PENDING -> Triple(
            R.string.sync_status_pending_badge,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        SyncStatus.SYNCING -> Triple(
            R.string.sync_status_syncing_badge,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        SyncStatus.FAILED -> Triple(
            R.string.sync_status_failed_badge,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )

        SyncStatus.CONFLICTED -> Triple(
            R.string.sync_status_conflicted_badge,
            FieldOpsTheme.colors.overdueContainer,
            FieldOpsTheme.colors.onOverdueContainer,
        )
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(
                horizontal = FieldOpsDimens.SpacingMd,
                vertical = FieldOpsDimens.SpacingXs,
            ),
        )
    }
}

@Composable
private fun SyncMetricRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ConflictedTasksSectionCard(
    conflicts: List<SyncConflictItemUi>,
    onConflictClick: (String) -> Unit,
) {
    FieldOpsSectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
        ) {
            Text(
                text = stringResource(R.string.conflict_sync_list_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            conflicts.forEachIndexed { index, item ->
                val subtitle = when (item.posture) {
                    ConflictDeletionPosture.REMOTE_DELETED ->
                        stringResource(R.string.conflict_sync_list_remote_deleted)

                    ConflictDeletionPosture.LOCAL_DELETED ->
                        stringResource(R.string.conflict_sync_list_local_deleted)

                    ConflictDeletionPosture.ACTIVE_BOTH,
                    ConflictDeletionPosture.BOTH_DELETED,
                    -> pluralStringResource(
                        R.plurals.conflict_sync_list_fields_changed,
                        item.differingFieldCount.coerceAtLeast(1),
                        item.differingFieldCount.coerceAtLeast(1),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget)
                        .clickable(role = Role.Button) { onConflictClick(item.taskId) }
                        .padding(vertical = FieldOpsDimens.SpacingXs),
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = stringResource(R.string.conflict_action_resolve),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (index < conflicts.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun SyncNoticeBanner(
    title: String,
    message: String,
    isWarning: Boolean,
) {
    val containerColor = if (isWarning) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isWarning) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun syncStatusSummaryText(state: SyncStatusUiState.Content): String = when (state.status) {
    SyncStatus.LOCAL_ONLY -> stringResource(R.string.sync_status_local_only_summary)
    SyncStatus.SYNCED -> stringResource(R.string.sync_status_synced_summary)
    SyncStatus.PENDING -> pluralStringResource(
        R.plurals.sync_status_pending_summary,
        state.pendingCount,
        state.pendingCount,
    )

    SyncStatus.SYNCING -> stringResource(R.string.sync_status_syncing_summary)
    SyncStatus.FAILED -> stringResource(R.string.sync_status_failed_summary)
    SyncStatus.CONFLICTED -> pluralStringResource(
        R.plurals.sync_status_conflicted_summary,
        state.conflictedCount,
        state.conflictedCount,
    )
}

@Preview(showBackground = true, name = "Sync Status Synced - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Sync Status Synced - Dark")
@Composable
private fun SyncStatusSyncedPreview() {
    FieldOpsLiteTheme {
        SyncStatusScreen(
            uiState = SyncStatusUiState.Content(
                status = SyncStatus.SYNCED,
                pendingCount = 0,
                conflictedCount = 0,
                lastSuccessfulSyncText = "Dec 21, 2026, 10:15 PM",
                errorMessageResId = null,
                isSyncInProgress = false,
                isFirebaseConfigured = true,
                isAuthenticated = true,
                canSyncNow = true,
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, fontScale = 1.5f, name = "Sync Status Conflicted - Large Font")
@Preview(
    showBackground = true,
    widthDp = 840,
    heightDp = 640,
    name = "Sync Status Conflicted - Expanded",
)
@Composable
private fun SyncStatusConflictedPreview() {
    FieldOpsLiteTheme {
        SyncStatusScreen(
            uiState = SyncStatusUiState.Content(
                status = SyncStatus.CONFLICTED,
                pendingCount = 2,
                conflictedCount = 1,
                lastSuccessfulSyncText = null,
                errorMessageResId = null,
                isSyncInProgress = false,
                isFirebaseConfigured = true,
                isAuthenticated = true,
                canSyncNow = true,
            ),
            onEvent = {},
        )
    }
}
