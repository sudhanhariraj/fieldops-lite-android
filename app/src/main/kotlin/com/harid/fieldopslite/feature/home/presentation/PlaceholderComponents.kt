package com.harid.fieldopslite.feature.home.presentation

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSectionCard
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** Shared route connector binding an entry-scoped [PlaceholderDestinationViewModel] to its screen. */
@Composable
internal fun PlaceholderDestinationRouteHost(
    destination: FoundationDestination,
    onNavigateBack: () -> Unit,
    onReturnToHome: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlaceholderDestinationViewModel =
        hiltViewModel<PlaceholderDestinationViewModel, PlaceholderDestinationViewModel.Factory>(
            creationCallback = { factory -> factory.create(destination) },
        ),
    content: @Composable (
        uiState: PlaceholderDestinationUiState,
        onEvent: (PlaceholderDestinationUiEvent) -> Unit,
        modifier: Modifier,
    ) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, onNavigateBack, onReturnToHome) {
        viewModel.effects.collect { effect ->
            when (effect) {
                PlaceholderDestinationEffect.NavigateBack -> onNavigateBack()
                PlaceholderDestinationEffect.ReturnToHome -> onReturnToHome()
            }
        }
    }

    content(uiState, viewModel::onEvent, modifier)
}

/** Shared adaptive scaffold used by dedicated placeholder destination screens. */
@Composable
internal fun PlaceholderDestinationScaffold(
    @StringRes titleResId: Int,
    @StringRes descriptionResId: Int,
    @DrawableRes iconResId: Int,
    uiState: PlaceholderDestinationUiState,
    onEvent: (PlaceholderDestinationUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(titleResId),
                onNavigateBack = { onEvent(PlaceholderDestinationUiEvent.NavigateBack) },
                centered = true,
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
                PlaceholderDestinationUiState.Loading ->
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                is PlaceholderDestinationUiState.Content -> PlaceholderAdaptiveBody(
                    description = stringResource(descriptionResId),
                    iconResId = iconResId,
                    onReturnToHome = { onEvent(PlaceholderDestinationUiEvent.ReturnToHome) },
                )
                is PlaceholderDestinationUiState.Unavailable -> UnavailableDestinationContent(
                    message = stringResource(uiState.messageResId),
                    onRetry = { onEvent(PlaceholderDestinationUiEvent.Retry) },
                    onReturnToHome = { onEvent(PlaceholderDestinationUiEvent.ReturnToHome) },
                )
            }
        }
    }
}

/** Standalone recoverable fallback screen shown for unknown Navigation 3 keys. */
@Composable
fun UnavailableDestinationScreen(
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onReturnToHome: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.destination_unavailable_message),
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(R.string.destination_unavailable_title),
                onNavigateBack = onNavigateBack,
                centered = true,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            UnavailableDestinationContent(
                message = message,
                onRetry = onRetry,
                onReturnToHome = onReturnToHome,
            )
        }
    }
}

@Composable
private fun PlaceholderAdaptiveBody(
    description: String,
    @DrawableRes iconResId: Int,
    onReturnToHome: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(FieldOpsDimens.SpacingXl),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isExpanded = maxWidth >= FieldOpsDimens.ExpandedWidthBreakpoint

        FieldOpsSectionCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FieldOpsDimens.MaxContentWidth),
        ) {
            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingXl),
                    horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXl),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlaceholderIconBadge(iconResId = iconResId)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
                    ) {
                        PlaceholderStatusPill()
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onReturnToHome,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.action_return_home))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FieldOpsDimens.SpacingCardCompact),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlaceholderIconBadge(iconResId = iconResId)
                        PlaceholderStatusPill()
                    }
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onReturnToHome,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.action_return_home))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceholderIconBadge(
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
private fun PlaceholderStatusPill() {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = stringResource(R.string.placeholder_status_badge),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(
                horizontal = FieldOpsDimens.SpacingMd,
                vertical = FieldOpsDimens.SpacingXs,
            ),
        )
    }
}

@Composable
internal fun UnavailableDestinationContent(
    message: String,
    onRetry: () -> Unit,
    onReturnToHome: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(FieldOpsDimens.SpacingXl),
        contentAlignment = Alignment.Center,
    ) {
        val isExpanded = maxWidth >= FieldOpsDimens.ExpandedWidthBreakpoint

        FieldOpsSectionCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FieldOpsDimens.MaxUnavailableContentWidth),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FieldOpsDimens.SpacingXl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
            ) {
                Surface(
                    modifier = Modifier.size(FieldOpsDimens.EmptyStateBadgeSize),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_warning),
                            contentDescription = null,
                            modifier = Modifier.size(FieldOpsDimens.EmptyStateIconSize),
                        )
                    }
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                if (isExpanded) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
                    ) {
                        Button(
                            onClick = onRetry,
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                        ) {
                            Text(text = stringResource(R.string.action_try_again))
                        }
                        OutlinedButton(
                            onClick = onReturnToHome,
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                        ) {
                            Text(text = stringResource(R.string.action_return_home))
                        }
                    }
                } else {
                    Button(
                        onClick = onRetry,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.action_try_again))
                    }
                    OutlinedButton(
                        onClick = onReturnToHome,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                    ) {
                        Text(text = stringResource(R.string.action_return_home))
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Unavailable - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Unavailable - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Unavailable - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "Unavailable - Expanded")
@Composable
private fun UnavailableDestinationScreenPreview() {
    FieldOpsLiteTheme {
        UnavailableDestinationScreen(
            onNavigateBack = {},
            onRetry = {},
            onReturnToHome = {},
        )
    }
}
