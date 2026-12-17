package com.harid.fieldopslite.feature.home.presentation

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** Stateful route connecting [HomeViewModel] to [HomeScreen]. */
@Composable
fun HomeRoute(
    onNavigateToDestination: (FoundationDestination) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, onNavigateToDestination) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.NavigateTo -> onNavigateToDestination(effect.destination)
            }
        }
    }

    HomeScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

/** Stateless home screen composable supporting narrow and expanded window widths. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onEvent: (HomeUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            when (uiState) {
                HomeUiState.Loading -> CircularProgressIndicator()
                is HomeUiState.Content -> HomeContent(
                    destinations = uiState.destinations,
                    onEvent = onEvent,
                )
                HomeUiState.Empty -> HomeStatusMessage(
                    message = stringResource(R.string.home_empty_message),
                )
                is HomeUiState.Error -> HomeStatusMessage(
                    message = stringResource(uiState.messageResId),
                    actionLabel = stringResource(R.string.action_try_again),
                    onAction = { onEvent(HomeUiEvent.Retry) },
                )
            }
        }
    }
}

@Composable
private fun HomeContent(
    destinations: List<FoundationDestination>,
    onEvent: (HomeUiEvent) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(FieldOpsDimens.SpacingXl),
        contentAlignment = Alignment.TopCenter,
    ) {
        val columns = if (maxWidth >= FieldOpsDimens.ExpandedWidthBreakpoint) 2 else 1

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FieldOpsDimens.MaxContentWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
        ) {
            Text(
                text = stringResource(R.string.home_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = { onEvent(HomeUiEvent.Refresh) },
                modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.home_refresh_action))
            }

            Text(
                text = stringResource(R.string.home_destinations_heading),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = FieldOpsDimens.SpacingSm),
            )

            DestinationGrid(
                destinations = destinations,
                columns = columns,
                onDestinationClick = { destination ->
                    onEvent(HomeUiEvent.OpenDestination(destination))
                },
            )
        }
    }
}

@Composable
private fun DestinationGrid(
    destinations: List<FoundationDestination>,
    columns: Int,
    onDestinationClick: (FoundationDestination) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
    ) {
        destinations.chunked(columns).forEach { rowDestinations ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            ) {
                rowDestinations.forEach { destination ->
                    DestinationCard(
                        destination = destination,
                        onClick = { onDestinationClick(destination) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowDestinations.size < columns) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DestinationCard(
    destination: FoundationDestination,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = destination.toUiLabel()
    ElevatedCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
        ) {
            Text(
                text = stringResource(label.titleResId),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(label.descriptionResId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HomeStatusMessage(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = FieldOpsDimens.MaxMessageWidth)
            .padding(FieldOpsDimens.SpacingXl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Button(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            ) {
                Text(text = actionLabel)
            }
        }
    }
}

private data class DestinationUiLabel(
    @param:StringRes val titleResId: Int,
    @param:StringRes val descriptionResId: Int,
)

private fun FoundationDestination.toUiLabel(): DestinationUiLabel = when (this) {
    FoundationDestination.TASKS -> DestinationUiLabel(
        titleResId = R.string.destination_tasks_title,
        descriptionResId = R.string.destination_tasks_description,
    )
    FoundationDestination.ACCOUNT -> DestinationUiLabel(
        titleResId = R.string.destination_account_title,
        descriptionResId = R.string.destination_account_description,
    )
    FoundationDestination.SYNC_STATUS -> DestinationUiLabel(
        titleResId = R.string.destination_sync_status_title,
        descriptionResId = R.string.destination_sync_status_description,
    )
}

@Preview(showBackground = true, name = "Loading - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Loading - Dark")
@Composable
private fun HomeScreenLoadingPreview() {
    FieldOpsLiteTheme {
        HomeScreen(
            uiState = HomeUiState.Loading,
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Content - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Content - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "Content - Expanded")
@Composable
private fun HomeScreenContentPreview() {
    FieldOpsLiteTheme {
        HomeScreen(
            uiState = HomeUiState.Content(
                isReady = true,
                destinations = FoundationDestination.entries,
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Empty - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Empty - Dark")
@Composable
private fun HomeScreenEmptyPreview() {
    FieldOpsLiteTheme {
        HomeScreen(
            uiState = HomeUiState.Empty,
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Error - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Error - Dark")
@Composable
private fun HomeScreenErrorPreview() {
    FieldOpsLiteTheme {
        HomeScreen(
            uiState = HomeUiState.Error(R.string.home_error_message),
            onEvent = {},
        )
    }
}
