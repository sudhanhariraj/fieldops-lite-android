package com.harid.fieldopslite.feature.auth.presentation

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.harid.fieldopslite.R
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSectionCard
import com.harid.fieldopslite.core.designsystem.component.FieldOpsSegmentedSelector
import com.harid.fieldopslite.core.designsystem.component.FieldOpsTopAppBar
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsDimens
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsLiteTheme
import com.harid.fieldopslite.core.designsystem.theme.FieldOpsTheme
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.task.presentation.components.LoadingStateContent
import com.harid.fieldopslite.feature.task.presentation.mapper.UiText
import com.harid.fieldopslite.feature.task.presentation.mapper.asString

/** Stateful Navigation 3 route for [AccountScreen]. */
@Composable
fun AccountRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel, onNavigateBack) {
        viewModel.effects.collect { effect ->
            when (effect) {
                AccountEffect.NavigateBack -> onNavigateBack()
            }
        }
    }

    AccountScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

/**
 * Stateless Account screen supporting Firebase email authentication, account registration,
 * password recovery, and offline-safe sign-out with pending-change protection (`US1`–`US4`).
 */
@Composable
fun AccountScreen(
    uiState: AccountUiState,
    onEvent: (AccountUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            FieldOpsTopAppBar(
                title = stringResource(R.string.destination_account_title),
                onNavigateBack = { onEvent(AccountUiEvent.NavigateBackClicked) },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
            LoadingStateContent(modifier = Modifier.padding(innerPadding))
        } else {
            AccountBody(
                uiState = uiState,
                onEvent = onEvent,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }

    if (uiState.showResetPasswordDialog) {
        PasswordResetDialog(
            email = uiState.resetEmail,
            error = uiState.resetError,
            isSending = uiState.isSendingReset,
            onEmailChanged = { onEvent(AccountUiEvent.ResetEmailChanged(it)) },
            onConfirm = { onEvent(AccountUiEvent.ConfirmSendPasswordReset) },
            onDismiss = { onEvent(AccountUiEvent.DismissResetPasswordDialog) },
        )
    }

    if (uiState.showPendingSignOutDialog) {
        PendingSignOutWarningDialog(
            pendingCount = uiState.pendingChangeCount,
            onConfirm = { onEvent(AccountUiEvent.ConfirmSignOut) },
            onDismiss = { onEvent(AccountUiEvent.DismissSignOutDialog) },
        )
    }

    if (uiState.showDeleteAccountDialog) {
        DeleteAccountWarningDialog(
            pendingCount = uiState.pendingChangeCount,
            conflictCount = uiState.conflictCount,
            password = uiState.deletePassword,
            isPasswordVisible = uiState.isDeletePasswordVisible,
            passwordError = uiState.deletePasswordError,
            deleteError = uiState.deleteError,
            isDeleting = uiState.isDeletingAccount,
            onPasswordChanged = { onEvent(AccountUiEvent.DeletePasswordChanged(it)) },
            onTogglePasswordVisibility = { onEvent(AccountUiEvent.ToggleDeletePasswordVisibility) },
            onConfirm = { onEvent(AccountUiEvent.ConfirmDeleteAccount) },
            onDismiss = { onEvent(AccountUiEvent.DismissDeleteAccountDialog) },
        )
    }
}

@Composable
private fun AccountBody(
    uiState: AccountUiState,
    onEvent: (AccountUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(FieldOpsDimens.SpacingLg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = FieldOpsDimens.MaxContentWidth),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingLg),
        ) {
            if (uiState.statusMessage != null) {
                StatusBanner(
                    message = uiState.statusMessage.asString(),
                    onDismiss = { onEvent(AccountUiEvent.DismissStatusMessage) },
                )
            }

            when (val session = uiState.session) {
                AuthSession.Loading -> LoadingStateContent(modifier = Modifier.fillMaxWidth())
                is AuthSession.Authenticated -> AuthenticatedAccountSection(
                    account = session.account,
                    pendingChangeCount = uiState.pendingChangeCount,
                    generalError = uiState.generalError,
                    isSigningOut = uiState.isSigningOut,
                    isDeletingAccount = uiState.isDeletingAccount,
                    onSignOutClick = { onEvent(AccountUiEvent.RequestSignOut) },
                    onDeleteAccountClick = { onEvent(AccountUiEvent.RequestDeleteAccount) },
                )
                is AuthSession.SessionExpired,
                AuthSession.Unauthenticated,
                -> UnauthenticatedAccountSection(
                    uiState = uiState,
                    onEvent = onEvent,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAccountSection(
    account: AccountIdentity,
    pendingChangeCount: Int,
    generalError: UiText?,
    isSigningOut: Boolean,
    isDeletingAccount: Boolean,
    onSignOutClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
) {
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
                Surface(
                    modifier = Modifier.size(FieldOpsDimens.SettingsIconBadgeSize),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_person),
                            contentDescription = null,
                            modifier = Modifier.size(FieldOpsDimens.IconSm),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
                ) {
                    Text(
                        text = account.email,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.auth_session_active_badge),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(
                                horizontal = FieldOpsDimens.SpacingSm,
                                vertical = FieldOpsDimens.SpacingXs,
                            ),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.auth_pending_changes_label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = if (pendingChangeCount > 0) {
                        FieldOpsTheme.colors.inProgressContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (pendingChangeCount > 0) {
                        FieldOpsTheme.colors.onInProgressContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.auth_pending_changes_count,
                            pendingChangeCount,
                            pendingChangeCount,
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        modifier = Modifier.padding(
                            horizontal = FieldOpsDimens.SpacingMd,
                            vertical = FieldOpsDimens.SpacingXs,
                        ),
                    )
                }
            }

            if (generalError != null) {
                ErrorBanner(message = generalError.asString())
            }

            OutlinedButton(
                onClick = onSignOutClick,
                enabled = !isSigningOut && !isDeletingAccount,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.auth_action_sign_out))
            }

            OutlinedButton(
                onClick = onDeleteAccountClick,
                enabled = !isSigningOut && !isDeletingAccount,
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                border = ButtonDefaults.outlinedButtonBorder(
                    enabled = !isSigningOut && !isDeletingAccount,
                ).copy(
                    brush = androidx.compose.ui.graphics.SolidColor(
                        MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                    ),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
            ) {
                Text(text = stringResource(R.string.auth_action_delete_account))
            }
        }
    }

    AccountIsolationNoticeCard()
}

@Composable
private fun UnauthenticatedAccountSection(
    uiState: AccountUiState,
    onEvent: (AccountUiEvent) -> Unit,
) {
    if (uiState.session is AuthSession.SessionExpired) {
        NoticeBannerCard(
            title = stringResource(R.string.auth_session_expired_title),
            message = stringResource(R.string.auth_session_expired_message),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    }

    if (!uiState.isFirebaseConfigured) {
        NoticeBannerCard(
            title = stringResource(R.string.auth_unconfigured_title),
            message = stringResource(R.string.auth_unconfigured_message),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }

    val modeLabels = listOf(
        stringResource(R.string.auth_mode_sign_in),
        stringResource(R.string.auth_mode_register),
    )

    FieldOpsSegmentedSelector(
        options = AccountAuthMode.entries,
        selectedOption = uiState.authMode,
        onOptionSelected = { onEvent(AccountUiEvent.SelectAuthMode(it)) },
        optionLabel = { mode -> modeLabels[mode.ordinal] },
        enabled = !uiState.isSubmitting,
    )

    if (uiState.generalError != null) {
        ErrorBanner(message = uiState.generalError.asString())
    }

    val inputColors = accountInputColors()
    val isRegisterMode = uiState.authMode == AccountAuthMode.REGISTER

    Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd)) {
        TextField(
            value = uiState.email,
            onValueChange = { onEvent(AccountUiEvent.EmailChanged(it)) },
            label = { Text(text = stringResource(R.string.auth_email_label)) },
            placeholder = { Text(text = stringResource(R.string.auth_email_placeholder)) },
            isError = uiState.emailError != null,
            supportingText = uiState.emailError?.let { error ->
                { Text(text = error.asString()) }
            },
            singleLine = true,
            enabled = !uiState.isSubmitting,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            ),
            shape = MaterialTheme.shapes.large,
            colors = inputColors,
            modifier = Modifier.fillMaxWidth(),
        )

        PasswordTextField(
            value = uiState.password,
            onValueChange = { onEvent(AccountUiEvent.PasswordChanged(it)) },
            label = stringResource(R.string.auth_password_label),
            placeholder = stringResource(R.string.auth_password_placeholder),
            error = uiState.passwordError,
            isPasswordVisible = uiState.isPasswordVisible,
            onToggleVisibility = { onEvent(AccountUiEvent.TogglePasswordVisibility) },
            enabled = !uiState.isSubmitting,
            imeAction = if (isRegisterMode) ImeAction.Next else ImeAction.Done,
            onDone = {
                if (!isRegisterMode) {
                    onEvent(AccountUiEvent.SubmitAuthClicked)
                }
            },
        )

        if (isRegisterMode) {
            PasswordTextField(
                value = uiState.confirmPassword,
                onValueChange = { onEvent(AccountUiEvent.ConfirmPasswordChanged(it)) },
                label = stringResource(R.string.auth_confirm_password_label),
                placeholder = stringResource(R.string.auth_confirm_password_placeholder),
                error = uiState.confirmPasswordError,
                isPasswordVisible = uiState.isConfirmPasswordVisible,
                onToggleVisibility = { onEvent(AccountUiEvent.ToggleConfirmPasswordVisibility) },
                enabled = !uiState.isSubmitting,
                imeAction = ImeAction.Done,
                onDone = { onEvent(AccountUiEvent.SubmitAuthClicked) },
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
        Button(
            onClick = { onEvent(AccountUiEvent.SubmitAuthClicked) },
            enabled = !uiState.isSubmitting,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
        ) {
            Text(
                text = stringResource(
                    when {
                        uiState.isSubmitting && isRegisterMode -> R.string.auth_action_registering
                        uiState.isSubmitting -> R.string.auth_action_signing_in
                        isRegisterMode -> R.string.auth_action_register
                        else -> R.string.auth_action_sign_in
                    },
                ),
            )
        }

        if (!isRegisterMode) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                TextButton(
                    onClick = { onEvent(AccountUiEvent.RequestResetPassword) },
                    enabled = !uiState.isSubmitting,
                    modifier = Modifier.defaultMinSize(minHeight = FieldOpsDimens.MinTouchTarget),
                ) {
                    Text(text = stringResource(R.string.auth_forgot_password))
                }
            }
        }
    }

    AccountIsolationNoticeCard()
}

@Composable
private fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    error: UiText?,
    isPasswordVisible: Boolean,
    onToggleVisibility: () -> Unit,
    enabled: Boolean,
    imeAction: ImeAction,
    onDone: () -> Unit,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(text = label) },
        placeholder = { Text(text = placeholder) },
        isError = error != null,
        supportingText = error?.let { msg -> { Text(text = msg.asString()) } },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (isPasswordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier.defaultMinSize(
                    minWidth = FieldOpsDimens.MinTouchTarget,
                    minHeight = FieldOpsDimens.MinTouchTarget,
                ),
            ) {
                Icon(
                    painter = painterResource(
                        if (isPasswordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                    ),
                    contentDescription = stringResource(
                        if (isPasswordVisible) R.string.auth_cd_hide_password else R.string.auth_cd_show_password,
                    ),
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone() },
        ),
        shape = MaterialTheme.shapes.large,
        colors = accountInputColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun StatusBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = FieldOpsDimens.SpacingLg,
                    top = FieldOpsDimens.SpacingSm,
                    end = FieldOpsDimens.SpacingXs,
                    bottom = FieldOpsDimens.SpacingSm,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(
                    minWidth = FieldOpsDimens.MinTouchTarget,
                    minHeight = FieldOpsDimens.MinTouchTarget,
                ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.action_dismiss),
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(FieldOpsDimens.SpacingLg),
        )
    }
}

@Composable
private fun NoticeBannerCard(
    title: String,
    message: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingXs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun AccountIsolationNoticeCard() {
    FieldOpsSectionCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FieldOpsDimens.SpacingLg),
            horizontalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(FieldOpsDimens.IconMd),
            )
            Text(
                text = stringResource(R.string.auth_isolation_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PasswordResetDialog(
    email: String,
    error: UiText?,
    isSending: Boolean,
    onEmailChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(text = stringResource(R.string.auth_reset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingMd)) {
                Text(
                    text = stringResource(R.string.auth_reset_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextField(
                    value = email,
                    onValueChange = onEmailChanged,
                    label = { Text(text = stringResource(R.string.auth_email_label)) },
                    placeholder = { Text(text = stringResource(R.string.auth_email_placeholder)) },
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(text = msg.asString()) } },
                    singleLine = true,
                    enabled = !isSending,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                    shape = MaterialTheme.shapes.large,
                    colors = accountInputColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isSending,
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Text(
                    text = stringResource(
                        if (isSending) R.string.auth_reset_sending else R.string.auth_reset_send,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSending,
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun PendingSignOutWarningDialog(
    pendingCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(text = stringResource(R.string.auth_sign_out_warning_title)) },
        text = {
            Text(
                text = pluralStringResource(
                    R.plurals.auth_sign_out_warning_message,
                    pendingCount,
                    pendingCount,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(text = stringResource(R.string.auth_action_sign_out))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DeleteAccountWarningDialog(
    pendingCount: Int,
    conflictCount: Int,
    password: String,
    isPasswordVisible: Boolean,
    passwordError: UiText?,
    deleteError: UiText?,
    isDeleting: Boolean,
    onPasswordChanged: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(text = stringResource(R.string.auth_delete_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FieldOpsDimens.SpacingSm)) {
                Text(
                    text = stringResource(R.string.auth_delete_dialog_warning),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (pendingCount > 0) {
                    val countText = pluralStringResource(
                        R.plurals.auth_pending_changes_count,
                        pendingCount,
                        pendingCount,
                    )
                    Text(
                        text = stringResource(R.string.auth_delete_pending_warning, countText),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (conflictCount > 0) {
                    val conflictText = pluralStringResource(
                        R.plurals.auth_conflict_count,
                        conflictCount,
                        conflictCount,
                    )
                    Text(
                        text = stringResource(R.string.auth_delete_conflict_warning, conflictText),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (deleteError != null) {
                    Text(
                        text = deleteError.asString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                TextField(
                    value = password,
                    onValueChange = onPasswordChanged,
                    label = { Text(text = stringResource(R.string.auth_password_label)) },
                    placeholder = { Text(text = stringResource(R.string.auth_password_placeholder)) },
                    isError = passwordError != null,
                    supportingText = passwordError?.let { msg -> { Text(text = msg.asString()) } },
                    singleLine = true,
                    enabled = !isDeleting,
                    visualTransformation = if (isPasswordVisible) {
                        androidx.compose.ui.text.input.VisualTransformation.None
                    } else {
                        androidx.compose.ui.text.input.PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = onTogglePasswordVisibility, enabled = !isDeleting) {
                            Icon(
                                painter = painterResource(
                                    if (isPasswordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                                ),
                                contentDescription = stringResource(
                                    if (isPasswordVisible) R.string.auth_cd_hide_password else R.string.auth_cd_show_password,
                                ),
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                    shape = MaterialTheme.shapes.large,
                    colors = accountInputColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                shape = MaterialTheme.shapes.extraLarge,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(
                    text = stringResource(
                        if (isDeleting) R.string.auth_action_deleting else R.string.auth_action_delete_confirm,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun accountInputColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
)

@Preview(showBackground = true, name = "Account Signed Out Unconfigured - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Account Signed Out - Dark")
@Preview(showBackground = true, fontScale = 1.5f, name = "Account Signed Out - Large Font")
@Preview(showBackground = true, widthDp = 840, heightDp = 640, name = "Account Signed Out - Expanded")
@Composable
private fun AccountSignedOutPreview() {
    FieldOpsLiteTheme {
        AccountScreen(
            uiState = AccountUiState(
                isLoading = false,
                isFirebaseConfigured = false,
                session = AuthSession.Unauthenticated,
                authMode = AccountAuthMode.SIGN_IN,
                email = "worker@fieldops.com",
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Account Signed In - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Account Signed In - Dark")
@Composable
private fun AccountSignedInPreview() {
    FieldOpsLiteTheme {
        AccountScreen(
            uiState = AccountUiState(
                isLoading = false,
                isFirebaseConfigured = true,
                session = AuthSession.Authenticated(AccountIdentity("uid-1", "alice@fieldops.com")),
                pendingChangeCount = 2,
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, name = "Account Expired - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Account Expired - Dark")
@Composable
private fun AccountExpiredPreview() {
    FieldOpsLiteTheme {
        AccountScreen(
            uiState = AccountUiState(
                isLoading = false,
                isFirebaseConfigured = true,
                session = AuthSession.SessionExpired("alice@fieldops.com"),
                authMode = AccountAuthMode.SIGN_IN,
                email = "alice@fieldops.com",
            ),
            onEvent = {},
        )
    }
}
