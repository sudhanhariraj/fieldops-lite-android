package com.harid.fieldopslite.feature.home.presentation

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.feature.home.domain.FoundationDestination

/** Stateful route for the Account placeholder destination. */
@Composable
fun AccountPlaceholderRoute(
    onNavigateBack: () -> Unit,
    onReturnToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderDestinationRouteHost(
        destination = FoundationDestination.ACCOUNT,
        onNavigateBack = onNavigateBack,
        onReturnToHome = onReturnToHome,
        modifier = modifier,
    ) { uiState, onEvent, routeModifier ->
        AccountPlaceholderScreen(
            uiState = uiState,
            onEvent = onEvent,
            modifier = routeModifier,
        )
    }
}

/** Stateless placeholder screen for Account. */
@Composable
fun AccountPlaceholderScreen(
    uiState: PlaceholderDestinationUiState,
    onEvent: (PlaceholderDestinationUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlaceholderDestinationScaffold(
        titleResId = R.string.destination_account_title,
        descriptionResId = R.string.destination_account_description,
        iconResId = R.drawable.ic_person,
        uiState = uiState,
        onEvent = onEvent,
        modifier = modifier,
    )
}

@Preview(showBackground = true, name = "Account Content - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Account Content - Dark")
@Composable
private fun AccountPlaceholderContentPreview() {
    FieldOpsLiteTheme {
        AccountPlaceholderScreen(
            uiState = PlaceholderDestinationUiState.Content(FoundationDestination.ACCOUNT),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Account Unavailable - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Account Unavailable - Dark")
@Composable
private fun AccountPlaceholderUnavailablePreview() {
    FieldOpsLiteTheme {
        AccountPlaceholderScreen(
            uiState = PlaceholderDestinationUiState.Unavailable(R.string.destination_unavailable_message),
            onEvent = {},
        )
    }
}
