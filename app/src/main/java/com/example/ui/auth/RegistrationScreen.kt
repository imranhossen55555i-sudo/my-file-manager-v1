package com.example.ui.auth

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixTextField
import com.example.ui.theme.MatrixErrorRed
import com.example.ui.theme.NeonGreen

@Composable
fun RegistrationScreen(
    viewModel: AuthViewModel,
    onRegistrationSuccess: (String) -> Unit,
    onNavigateBackToLogin: () -> Unit
) {
    val state by viewModel.registerState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var showPassword by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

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
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "CREATE IDENTITY",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonGreen
                    )
                    Text(
                        text = "Provision encrypted vault account",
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

                    MatrixTextField(
                        value = state.username,
                        onValueChange = viewModel::onRegisterUsernameChange,
                        label = "Username",
                        placeholder = "cyber_operator",
                        leadingIcon = Icons.Default.Person,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        testTag = "register_username_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    MatrixTextField(
                        value = state.email,
                        onValueChange = viewModel::onRegisterEmailChange,
                        label = "Email Address",
                        placeholder = "operator@domain.com",
                        leadingIcon = Icons.Default.Email,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        testTag = "register_email_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    MatrixTextField(
                        value = state.password,
                        onValueChange = viewModel::onRegisterPasswordChange,
                        label = "Password (min 8 chars)",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password",
                                    tint = NeonGreen
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Next
                        ),
                        testTag = "register_password_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    MatrixTextField(
                        value = state.confirmPassword,
                        onValueChange = viewModel::onRegisterConfirmChange,
                        label = "Confirm Password",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            IconButton(onClick = { showConfirm = !showConfirm }) {
                                Icon(
                                    imageVector = if (showConfirm) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle confirm password",
                                    tint = NeonGreen
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { viewModel.submitRegistration(onRegistrationSuccess) }
                        ),
                        testTag = "register_confirm_password_input"
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    MatrixNeonButton(
                        text = "CREATE ACCOUNT",
                        icon = Icons.Default.PersonAdd,
                        isLoading = state.isLoading,
                        onClick = { viewModel.submitRegistration(onRegistrationSuccess) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "create_account_button"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Already have an account?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onNavigateBackToLogin,
                            modifier = Modifier.testTag("back_to_login_link")
                        ) {
                            Text(
                                text = "Login",
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonGreen
                            )
                        }
                    }
                }
            }
        }
    }
}
