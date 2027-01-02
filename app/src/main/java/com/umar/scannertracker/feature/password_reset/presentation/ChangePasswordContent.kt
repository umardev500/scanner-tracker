package com.umar.scannertracker.feature.password_reset.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umar.scannertracker.ui.icon.HeroIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordContent(
    uiState: ChangePasswordUiState,
    isFirstLogin: Boolean = false,
    onCurrentPasswordChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBackClick: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var showCurrentPassword by rememberSaveable { mutableStateOf(false) }
    var showNewPassword by rememberSaveable { mutableStateOf(false) }
    var showConfirmPassword by rememberSaveable { mutableStateOf(false) }

    val currentPasswordFocus = remember { FocusRequester() }
    val newPasswordFocus = remember { FocusRequester() }
    val confirmPasswordFocus = remember { FocusRequester() }

    val currentPasswordFieldState = rememberTextFieldState(initialText = uiState.currentPassword)
    val newPasswordFieldState = rememberTextFieldState(initialText = uiState.newPassword)
    val confirmPasswordFieldState = rememberTextFieldState(initialText = uiState.confirmPassword)

    LaunchedEffect(currentPasswordFieldState, uiState.currentPassword) {
        if (currentPasswordFieldState.text.toString() != uiState.currentPassword) {
            currentPasswordFieldState.edit {
                replace(0, length, uiState.currentPassword)
            }
        }
    }
    LaunchedEffect(currentPasswordFieldState) {
        snapshotFlow { currentPasswordFieldState.text.toString() }
            .drop(1)
            .collect { onCurrentPasswordChange(it) }
    }

    LaunchedEffect(newPasswordFieldState, uiState.newPassword) {
        if (newPasswordFieldState.text.toString() != uiState.newPassword) {
            newPasswordFieldState.edit {
                replace(0, length, uiState.newPassword)
            }
        }
    }
    LaunchedEffect(newPasswordFieldState) {
        snapshotFlow { newPasswordFieldState.text.toString() }
            .drop(1)
            .collect { onNewPasswordChange(it) }
    }

    LaunchedEffect(confirmPasswordFieldState, uiState.confirmPassword) {
        if (confirmPasswordFieldState.text.toString() != uiState.confirmPassword) {
            confirmPasswordFieldState.edit {
                replace(0, length, uiState.confirmPassword)
            }
        }
    }
    LaunchedEffect(confirmPasswordFieldState) {
        snapshotFlow { confirmPasswordFieldState.text.toString() }
            .drop(1)
            .collect { onConfirmPasswordChange(it) }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                ),
                title = {
                    Text(
                        text = if (isFirstLogin) "Reset Password" else "Change Password",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    if (!isFirstLogin) {
                        Surface(
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .size(40.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            )
                        ) {
                            IconButton(onClick = onBackClick) {
                                Icon(
                                    imageVector = HeroIcons.ChevronLeft,
                                    contentDescription = "Go back",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Icon & Description Card
            HeaderSection(isFirstLogin = isFirstLogin)

            // Form Errors Alert
            uiState.formError?.let { error ->
                FormErrorCard(message = error)
            }

            // Current Password Field
            OutlinedSecureTextField(
                state = currentPasswordFieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(currentPasswordFocus)
                    .focusProperties {
                        next = newPasswordFocus
                        down = newPasswordFocus
                    },
                enabled = !uiState.isLoading,
                label = { Text("Current / Temporary Password", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                placeholder = { Text("Current password", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                isError = uiState.currentPasswordError != null,
                supportingText = uiState.currentPasswordError?.let { err -> { Text(err, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                textObfuscationMode = if (showCurrentPassword) {
                    TextObfuscationMode.Visible
                } else {
                    TextObfuscationMode.Hidden
                },
                textObfuscationCharacter = '\u25CF',
                leadingIcon = {
                    Icon(
                        imageVector = HeroIcons.LockClosed,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showCurrentPassword = !showCurrentPassword },
                        enabled = !uiState.isLoading
                    ) {
                        Icon(
                            imageVector = if (showCurrentPassword) HeroIcons.EyeSlash else HeroIcons.Eye,
                            contentDescription = if (showCurrentPassword) "Hide password" else "Show password",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                onKeyboardAction = { _ ->
                    newPasswordFocus.requestFocus()
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            // New Password Field
            OutlinedSecureTextField(
                state = newPasswordFieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(newPasswordFocus)
                    .focusProperties {
                        next = confirmPasswordFocus
                        down = confirmPasswordFocus
                        previous = currentPasswordFocus
                        up = currentPasswordFocus
                    },
                enabled = !uiState.isLoading,
                label = { Text("New Password", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                placeholder = { Text("New password (min. 6 characters)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                isError = uiState.newPasswordError != null,
                supportingText = uiState.newPasswordError?.let { err -> { Text(err, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                textObfuscationMode = if (showNewPassword) {
                    TextObfuscationMode.Visible
                } else {
                    TextObfuscationMode.Hidden
                },
                textObfuscationCharacter = '\u25CF',
                leadingIcon = {
                    Icon(
                        imageVector = HeroIcons.LockClosed,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showNewPassword = !showNewPassword },
                        enabled = !uiState.isLoading
                    ) {
                        Icon(
                            imageVector = if (showNewPassword) HeroIcons.EyeSlash else HeroIcons.Eye,
                            contentDescription = if (showNewPassword) "Hide password" else "Show password",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                onKeyboardAction = { _ ->
                    confirmPasswordFocus.requestFocus()
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            // Confirm New Password Field
            OutlinedSecureTextField(
                state = confirmPasswordFieldState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(confirmPasswordFocus)
                    .focusProperties {
                        previous = newPasswordFocus
                        up = newPasswordFocus
                    },
                enabled = !uiState.isLoading,
                label = { Text("Confirm New Password", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                placeholder = { Text("Confirm new password", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                isError = uiState.confirmPasswordError != null,
                supportingText = uiState.confirmPasswordError?.let { err -> { Text(err, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                textObfuscationMode = if (showConfirmPassword) {
                    TextObfuscationMode.Visible
                } else {
                    TextObfuscationMode.Hidden
                },
                textObfuscationCharacter = '\u25CF',
                leadingIcon = {
                    Icon(
                        imageVector = HeroIcons.ShieldCheck,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = { showConfirmPassword = !showConfirmPassword },
                        enabled = !uiState.isLoading
                    ) {
                        Icon(
                            imageVector = if (showConfirmPassword) HeroIcons.EyeSlash else HeroIcons.Eye,
                            contentDescription = if (showConfirmPassword) "Hide password" else "Show password",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { _ ->
                    focusManager.clearFocus()
                    if (uiState.canSubmit) onSubmit()
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Action Buttons
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSubmit()
                },
                enabled = uiState.canSubmit && !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Updating Password...")
                } else {
                    Text(
                        text = "Update Password",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (!isFirstLogin) {
                OutlinedButton(
                    onClick = onBackClick,
                    enabled = !uiState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun HeaderSection(isFirstLogin: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = HeroIcons.LockClosed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        Text(
            text = if (isFirstLogin) "Change Temporary Password" else "Update Your Password",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = if (isFirstLogin) {
                "Please replace your temporary password with a new secure password before continuing."
            } else {
                "Enter your current password and choose a new password for your account."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun FormErrorCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = HeroIcons.ExclamationCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
