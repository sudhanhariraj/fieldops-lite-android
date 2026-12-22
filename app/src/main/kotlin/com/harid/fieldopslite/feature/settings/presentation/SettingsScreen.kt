package com.harid.fieldopslite.feature.settings.presentation

import android.content.res.Configuration
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSectionCard
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsTheme
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent

/** Stateful Navigation 3 route for [SettingsScreen]. */
@Composable
fun SettingsRoute(
    onNavigateToAccount: () -> Unit,
    onNavigateToSyncStatus: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, onNavigateToAccount, onNavigateToSyncStatus) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SettingsEffect.NavigateToAccount -> onNavigateToAccount()
                SettingsEffect.NavigateToSyncStatus -> onNavigateToSyncStatus()
            }
        }
    }

    SettingsScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

/**
 * Stateless Settings screen displaying grouped tonal sections for Appearance (`FR-009`),
 * Account/Sync placeholders, and application metadata (`US5`, `FR-007`).
 */
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            FieldOpsTopAppBar(title = stringResource(R.string.settings_title))
        },
    ) { innerPadding ->
        when (uiState) {
            SettingsUiState.Loading -> LoadingStateContent(modifier = Modifier.padding(innerPadding))
            is SettingsUiState.Error -> CenteredStatusMessage(
                title = stringResource(R.string.settings_title),
                message = stringResource(uiState.messageResId),
                iconResId = R.drawable.ic_warning,
                actionLabel = stringResource(R.string.action_try_again),
                onAction = { onEvent(SettingsUiEvent.Retry) },
                modifier = Modifier.padding(innerPadding),
            )
            is SettingsUiState.Content -> SettingsContent(
                state = uiState,
                onEvent = onEvent,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun SettingsContent(
    state: SettingsUiState.Content,
    onEvent: (SettingsUiEvent) -> Unit,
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
            SettingsSectionTitle(title = stringResource(R.string.settings_appearance_heading))
            FieldOpsSectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingLg),
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsTonalIconBadge(iconResId = R.drawable.ic_palette)
                    SettingsValueRow(
                        label = stringResource(R.string.settings_appearance_label),
                        value = stringResource(state.appearanceSummaryResId),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            SettingsSectionTitle(title = stringResource(R.string.settings_account_heading))
            SettingsAccountCard(
                status = state.accountStatus,
                onClick = { onEvent(SettingsUiEvent.OpenAccount) },
            )

            SettingsSectionTitle(title = stringResource(R.string.settings_sync_heading))
            SettingsSyncCard(
                status = state.syncStatus,
                onClick = { onEvent(SettingsUiEvent.OpenSyncStatus) },
            )

            SettingsSectionTitle(title = stringResource(R.string.settings_about_heading))
            FieldOpsSectionCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingLg),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingsTonalIconBadge(iconResId = R.drawable.ic_info)
                        SettingsValueRow(
                            label = stringResource(R.string.settings_app_name_label),
                            value = state.appInfo.appName,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsValueRow(
                        label = stringResource(R.string.settings_app_version_label),
                        value = state.appInfo.versionName,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsValueRow(
                        label = stringResource(R.string.settings_storage_mode_label),
                        value = stringResource(R.string.settings_storage_mode_local),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTonalIconBadge(
    @DrawableRes iconResId: Int,
) {
    Surface(
        modifier = Modifier.size(FieldOpsDimens.SettingsIconBadgeSize),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconResId),
                contentDescription = null,
                modifier = Modifier.size(FieldOpsDimens.IconSm),
            )
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun SettingsValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingsAccountCard(
    status: AccountStatusUi,
    onClick: () -> Unit,
) {
    val badgeResId = when (status) {
        is AccountStatusUi.SignedIn -> R.string.settings_account_signed_in_badge
        is AccountStatusUi.SessionExpired -> R.string.settings_account_expired_badge
        AccountStatusUi.SignedOutLocal,
        AccountStatusUi.Unconfigured,
        -> R.string.settings_account_local_badge
    }
    val summary = when (status) {
        is AccountStatusUi.SignedIn -> status.email
        is AccountStatusUi.SessionExpired -> stringResource(R.string.settings_account_expired)
        AccountStatusUi.SignedOutLocal -> stringResource(R.string.settings_account_signed_out)
        AccountStatusUi.Unconfigured -> stringResource(R.string.settings_account_unconfigured)
    }
    val badgeContainerColor = when (status) {
        is AccountStatusUi.SignedIn -> MaterialTheme.colorScheme.primaryContainer
        is AccountStatusUi.SessionExpired -> MaterialTheme.colorScheme.errorContainer
        AccountStatusUi.SignedOutLocal,
        AccountStatusUi.Unconfigured,
        -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val badgeContentColor = when (status) {
        is AccountStatusUi.SignedIn -> MaterialTheme.colorScheme.onPrimaryContainer
        is AccountStatusUi.SessionExpired -> MaterialTheme.colorScheme.onErrorContainer
        AccountStatusUi.SignedOutLocal,
        AccountStatusUi.Unconfigured,
        -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    FieldOpsSectionCard(
        modifier = Modifier
            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsTonalIconBadge(iconResId = R.drawable.ic_person)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.destination_account_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = badgeContainerColor,
                        contentColor = badgeContentColor,
                    ) {
                        Text(
                            text = stringResource(badgeResId),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(
                                horizontal = FieldOpsDimens.SpacingSm,
                                vertical = FieldOpsDimens.SpacingXs,
                            ),
                        )
                    }
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(FieldOpsDimens.IconMd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSyncCard(
    status: SyncStatusUi,
    onClick: () -> Unit,
) {
    val (badgeResId, badgeContainerColor, badgeContentColor) = when (status) {
        SyncStatusUi.LocalOnly -> Triple(
            R.string.sync_status_local_only_badge,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SyncStatusUi.Unconfigured -> Triple(
            R.string.settings_unavailable_badge,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SyncStatusUi.Synced -> Triple(
            R.string.sync_status_synced_badge,
            FieldOpsTheme.colors.completedContainer,
            FieldOpsTheme.colors.onCompletedContainer,
        )

        is SyncStatusUi.Pending -> Triple(
            R.string.sync_status_pending_badge,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        SyncStatusUi.Syncing -> Triple(
            R.string.sync_status_syncing_badge,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )

        SyncStatusUi.Failed -> Triple(
            R.string.sync_status_failed_badge,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )

        is SyncStatusUi.Conflicted -> Triple(
            R.string.sync_status_conflicted_badge,
            FieldOpsTheme.colors.overdueContainer,
            FieldOpsTheme.colors.onOverdueContainer,
        )
    }

    val summary = when (status) {
        SyncStatusUi.LocalOnly -> stringResource(R.string.settings_sync_local_only)
        SyncStatusUi.Unconfigured -> stringResource(R.string.settings_sync_unavailable)
        SyncStatusUi.Synced -> stringResource(R.string.settings_sync_synced)
        is SyncStatusUi.Pending -> pluralStringResource(
            R.plurals.settings_sync_pending,
            status.count,
            status.count,
        )
        SyncStatusUi.Syncing -> stringResource(R.string.settings_sync_syncing)
        SyncStatusUi.Failed -> stringResource(R.string.settings_sync_failed)
        is SyncStatusUi.Conflicted -> pluralStringResource(
            R.plurals.settings_sync_conflicted,
            status.count,
            status.count,
        )
    }

    FieldOpsSectionCard(
        modifier = Modifier
            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsTonalIconBadge(iconResId = R.drawable.ic_sync)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.destination_sync_status_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = badgeContainerColor,
                        contentColor = badgeContentColor,
                    ) {
                        Text(
                            text = stringResource(badgeResId),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(
                                horizontal = FieldOpsDimens.SpacingSm,
                                vertical = FieldOpsDimens.SpacingXs,
                            ),
                        )
                    }
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(FieldOpsDimens.IconMd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true, name = "Settings Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Settings Content - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Settings Content - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "Settings Content - Expanded")
@Composable
private fun SettingsContentPreview() {
    FieldOpsLiteTheme {
        SettingsScreen(
            uiState = SettingsUiState.Content(
                appInfo = AppInfo(appName = "FieldOps Lite", versionName = "1.0", versionCode = 1L),
                appearanceSummaryResId = R.string.settings_appearance_system,
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Settings Loading - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Settings Loading - Dark")
@Composable
private fun SettingsLoadingPreview() {
    FieldOpsLiteTheme {
        SettingsScreen(uiState = SettingsUiState.Loading, onEvent = {})
    }
}

@Preview(showBackground = true, name = "Settings Error - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Settings Error - Dark")
@Composable
private fun SettingsErrorPreview() {
    FieldOpsLiteTheme {
        SettingsScreen(
            uiState = SettingsUiState.Error(R.string.settings_error_message),
            onEvent = {},
        )
    }
}
