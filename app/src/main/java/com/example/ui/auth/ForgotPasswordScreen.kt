package com.example.ui.auth

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixTextField
import com.example.ui.theme.MatrixErrorRed
import com.example.ui.theme.NeonGreen

@Composable
fun ForgotPasswordScreen(
    viewModel: AuthViewModel,
    onResetComplete: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.forgotState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        MatrixRainBackground(
            enabled = prefs.matrixAnimationEnabled,
            speedMultiplier = prefs.animationSpeed,
            brightness = prefs.animationBrightness
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MatrixGlassCard(
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                borderColor = NeonGreen.copy(alpha = 0.75f)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Login",
                            tint = NeonGreen
                        )
                    }

                    Text(
                        text = "RECOVER ACCESS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonGreen
                    )
                    Text(
                        text = "Request a time-limited reset token via email",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!state.errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MatrixErrorRed.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MatrixErrorRed, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = state.errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MatrixErrorRed,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (!state.successMessage.isNullOrBlank()) {
                        Surface(
                            color = NeonGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NeonGreen, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = state.successMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonGreen,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    MatrixTextField(
                        value = state.email,
                        onValueChange = viewModel::onForgotEmailChange,
                        label = "Registered Email Address",
                        leadingIcon = Icons.Default.Email,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        testTag = "forgot_email_input"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    MatrixNeonButton(
                        text = if (state.tokenSent) "RESEND RESET TOKEN" else "SEND RESET LINK",
                        icon = Icons.Default.LockReset,
                        isLoading = state.isLoading && !state.tokenSent,
                        onClick = viewModel::requestPasswordReset,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "send_reset_button"
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "> Already received your reset token?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    MatrixTextField(
                        value = state.resetToken,
                        onValueChange = viewModel::onResetTokenChange,
                        label = "Reset Token",
                        leadingIcon = Icons.Default.Key,
                        testTag = "reset_token_input"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    MatrixTextField(
                        value = state.newPassword,
                        onValueChange = viewModel::onResetNewPasswordChange,
                        label = "New Password",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        testTag = "reset_new_password_input"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    MatrixTextField(
                        value = state.confirmPassword,
                        onValueChange = viewModel::onResetConfirmChange,
                        label = "Confirm New Password",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = PasswordVisualTransformation(),
                        testTag = "reset_confirm_password_input"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    MatrixOutlinedButton(
                        text = "CONFIRM PASSWORD RESET",
                        onClick = { viewModel.confirmPasswordReset(onResetComplete) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "confirm_reset_button"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Return to Login", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
