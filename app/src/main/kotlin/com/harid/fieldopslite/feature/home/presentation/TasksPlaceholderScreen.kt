package com.harid.fieldopslite.feature.home.presentation

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** Stateful route for the Tasks placeholder destination. */
@Composable
fun TasksPlaceholderRoute(
    onNavigateBack: () -> Unit,
    onReturnToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderDestinationRouteHost(
        destination = FoundationDestination.TASKS,
        onNavigateBack = onNavigateBack,
        onReturnToHome = onReturnToHome,
        modifier = modifier,
    ) { uiState, onEvent, routeModifier ->
        TasksPlaceholderScreen(
            uiState = uiState,
            onEvent = onEvent,
            modifier = routeModifier,
        )
    }
}

/** Stateless placeholder screen for Tasks. */
@Composable
fun TasksPlaceholderScreen(
    uiState: PlaceholderDestinationUiState,
    onEvent: (PlaceholderDestinationUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderDestinationScaffold(
        titleResId = R.string.destination_tasks_title,
        descriptionResId = R.string.destination_tasks_description,
        uiState = uiState,
        onEvent = onEvent,
        modifier = modifier,
    )
}

@Preview(showBackground = true, name = "Tasks Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Tasks Content - Dark")
@Preview(showBackground = true, widthDp = 840, heightDp = 600, name = "Tasks Content - Expanded")
@Composable
private fun TasksPlaceholderContentPreview() {
    FieldOpsLiteTheme {
        TasksPlaceholderScreen(
            uiState = PlaceholderDestinationUiState.Content(FoundationDestination.TASKS),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Tasks Unavailable - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Tasks Unavailable - Dark")
@Composable
private fun TasksPlaceholderUnavailablePreview() {
    FieldOpsLiteTheme {
        TasksPlaceholderScreen(
            uiState = PlaceholderDestinationUiState.Unavailable(R.string.destination_unavailable_message),
            onEvent = {},
        )
    }
}
