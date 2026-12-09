package com.example.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixTextField
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixErrorRed
import com.example.ui.theme.MatrixSurface
import com.example.ui.theme.NeonGreen

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onLoginSuccess: () -> Unit,
    onNavigateRegister: () -> Unit,
    onNavigateForgotPassword: () -> Unit
) {
    val state by viewModel.loginState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var passwordVisible by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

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
                    Image(
                        painter = painterResource(id = R.drawable.img_matrix_emblem),
                        contentDescription = "App Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, NeonGreen, CircleShape)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Welcome Back",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "MY FILE MANAGER // ACCESS NODE",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonGreen
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (!state.bannerMessage.isNullOrBlank()) {
                        Surface(
                            color = NeonGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NeonGreen, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = state.bannerMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonGreen,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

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
                        value = state.identifier,
                        onValueChange = viewModel::onLoginIdentifierChange,
                        label = "Username or Email",
                        placeholder = "neo@matrix.vault",
                        leadingIcon = Icons.Default.Person,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        testTag = "login_identifier_input"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    MatrixTextField(
                        value = state.password,
                        onValueChange = viewModel::onLoginPasswordChange,
                        label = "Password",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingContent = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("toggle_password_visibility")
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = NeonGreen
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { viewModel.submitLogin(onLoginSuccess) }
                        ),
                        testTag = "login_password_input"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.onRememberMeChange(!state.rememberMe) }
                                .padding(end = 8.dp)
                                .testTag("remember_me_checkbox")
                        ) {
                            Checkbox(
                                checked = state.rememberMe,
                                onCheckedChange = viewModel::onRememberMeChange,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = NeonGreen,
                                    checkmarkColor = MatrixBlack,
                                    uncheckedColor = NeonGreen.copy(alpha = 0.7f)
                                )
                            )
                            Text(
                                text = "Remember Me",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        TextButton(
                            onClick = onNavigateForgotPassword,
                            modifier = Modifier.testTag("forgot_password_button")
                        ) {
                            Text(
                                text = "Forgot Password?",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonGreen
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    MatrixNeonButton(
                        text = "LOGIN",
                        icon = Icons.Default.Login,
                        isLoading = state.isLoading,
                        onClick = { viewModel.submitLogin(onLoginSuccess) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "login_button"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "New operator?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onNavigateRegister,
                            modifier = Modifier.testTag("create_account_link")
                        ) {
                            Text(
                                text = "Create New Account",
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonGreen
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    MatrixOutlinedButton(
                        text = "Server Config",
                        icon = Icons.Default.CloudQueue,
                        onClick = { showServerDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "server_config_button"
                    )
                }
            }
        }
    }

    if (showServerDialog) {
        ServerConfigDialog(
            currentUrl = prefs.serverBaseUrl,
            testStatus = state.serverTestStatus,
            isTesting = state.isTestingServer,
            onSaveAndTest = viewModel::saveAndTestServerUrl,
            onDismiss = { showServerDialog = false }
        )
    }
}

@Composable
fun ServerConfigDialog(
    currentUrl: String,
    testStatus: String?,
    isTesting: Boolean,
    onSaveAndTest: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatrixSurface,
        titleContentColor = NeonGreen,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text("Railway Backend Endpoint", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your deployed Railway API URL (HTTPS) or http://10.0.2.2:3000/ for local emulator testing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MatrixTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = "Backend Base URL",
                    placeholder = "https://your-app.up.railway.app/",
                    testTag = "server_url_input"
                )
                if (!testStatus.isNullOrBlank()) {
                    Text(
                        text = testStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (testStatus.startsWith("ONLINE")) NeonGreen else MatrixErrorRed
                    )
                }
            }
        },
        confirmButton = {
            MatrixNeonButton(
                text = "Save & Test",
                isLoading = isTesting,
                onClick = { onSaveAndTest(urlInput) },
                testTag = "save_server_url_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
