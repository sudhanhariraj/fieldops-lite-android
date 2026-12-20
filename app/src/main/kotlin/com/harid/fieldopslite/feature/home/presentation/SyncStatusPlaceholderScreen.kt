package com.harid.fieldopslite.feature.home.presentation

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** Stateful route for the Sync Status placeholder destination. */
@Composable
fun SyncStatusPlaceholderRoute(
    onNavigateBack: () -> Unit,
    onReturnToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderDestinationRouteHost(
        destination = FoundationDestination.SYNC_STATUS,
        onNavigateBack = onNavigateBack,
        onReturnToHome = onReturnToHome,
        modifier = modifier,
    ) { uiState, onEvent, routeModifier ->
        SyncStatusPlaceholderScreen(
            uiState = uiState,
            onEvent = onEvent,
            modifier = routeModifier,
        )
    }
}

/** Stateless placeholder screen for Sync Status. */
@Composable
fun SyncStatusPlaceholderScreen(
    uiState: PlaceholderDestinationUiState,
    onEvent: (PlaceholderDestinationUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderDestinationScaffold(
        titleResId = R.string.destination_sync_status_title,
        descriptionResId = R.string.destination_sync_status_description,
        iconResId = R.drawable.ic_sync,
        uiState = uiState,
        onEvent = onEvent,
        modifier = modifier,
    )
}

@Preview(showBackground = true, name = "Sync Status Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Sync Status Content - Dark")
@Composable
private fun SyncStatusPlaceholderContentPreview() {
    FieldOpsLiteTheme {
        SyncStatusPlaceholderScreen(
            uiState = PlaceholderDestinationUiState.Content(FoundationDestination.SYNC_STATUS),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Sync Status Unavailable - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Sync Status Unavailable - Dark")
@Composable
private fun SyncStatusPlaceholderUnavailablePreview() {
    FieldOpsLiteTheme {
        SyncStatusPlaceholderScreen(
            uiState = PlaceholderDestinationUiState.Unavailable(R.string.destination_unavailable_message),
            onEvent = {},
        )
    }
}
