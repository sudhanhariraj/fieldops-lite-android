package com.harid.fieldopslite.feature.settings.presentation

import android.content.res.Configuration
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
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.settings.domain.model.AppInfo
import com.harid.fieldopslite.feature.task.presentation.components.CenteredStatusMessage
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent

/** Stateful Navigation 3 route for [SettingsScreen]. */
@Composable
fun SettingsRoute(
    onNavigateToAccountPlaceholder: () -> Unit,
    onNavigateToSyncStatusPlaceholder: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, onNavigateToAccountPlaceholder, onNavigateToSyncStatusPlaceholder) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SettingsEffect.NavigateToAccountPlaceholder -> onNavigateToAccountPlaceholder()
                SettingsEffect.NavigateToSyncStatusPlaceholder -> onNavigateToSyncStatusPlaceholder()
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
 * Stateless Settings screen displaying read-only system appearance (`FR-009`),
 * clearly marked Account/Sync placeholders, and application metadata.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
    ) { innerPadding ->
        when (uiState) {
            SettingsUiState.Loading -> LoadingStateContent(modifier = Modifier.padding(innerPadding))
            is SettingsUiState.Error -> CenteredStatusMessage(
                title = stringResource(R.string.settings_title),
                message = stringResource(uiState.messageResId),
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
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                SettingsValueRow(
                    label = stringResource(R.string.settings_appearance_label),
                    value = stringResource(state.appearanceSummaryResId),
                    modifier = Modifier.padding(FieldOpsDimens.SpacingLg),
                )
            }

            SettingsSectionTitle(title = stringResource(R.string.settings_account_heading))
            SettingsPlaceholderCard(
                title = stringResource(R.string.destination_account_title),
                summary = stringResource(R.string.settings_account_unavailable),
                onClick = { onEvent(SettingsUiEvent.OpenAccountPlaceholder) },
            )

            SettingsSectionTitle(title = stringResource(R.string.settings_sync_heading))
            SettingsPlaceholderCard(
                title = stringResource(R.string.destination_sync_status_title),
                summary = stringResource(R.string.settings_sync_unavailable),
                onClick = { onEvent(SettingsUiEvent.OpenSyncStatusPlaceholder) },
            )

            SettingsSectionTitle(title = stringResource(R.string.settings_about_heading))
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingLg),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                ) {
                    SettingsValueRow(
                        label = stringResource(R.string.settings_app_name_label),
                        value = state.appInfo.appName,
                    )
                    HorizontalDivider()
                    SettingsValueRow(
                        label = stringResource(R.string.settings_app_version_label),
                        value = state.appInfo.versionName,
                    )
                    HorizontalDivider()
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
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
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
private fun SettingsPlaceholderCard(
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_unavailable_badge),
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
