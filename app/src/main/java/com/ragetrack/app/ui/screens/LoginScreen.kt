package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragetrack.app.ui.theme.*
import com.ragetrack.app.viewmodel.MainViewModel

@Composable
fun LoginScreen(
    viewModel: MainViewModel,
    onLoginSuccess: () -> Unit
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val authError by viewModel.authError.collectAsState()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var racerName by remember { mutableStateOf("") }
    var isRegistering by remember { mutableStateOf(false) }

    // Navigate when login succeeds
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) onLoginSuccess()
    }

    RtScreen {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Logo
                Row {
                    Text(
                        text = "RAGE",
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = RagetrackWhite
                    )
                    Text(
                        text = "TRACK",
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = RtRedBright
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "MOTORCYCLE RIDING ANALYSIS",
                    fontSize = 11.sp,
                    fontFamily = RtMono,
                    letterSpacing = 3.sp,
                    color = RtMuted
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Login / Create account switch
                RtCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        AuthTab(
                            label = "LOGIN",
                            selected = !isRegistering,
                            modifier = Modifier.weight(1f)
                        ) { isRegistering = false }
                        AuthTab(
                            label = "CREATE ACCOUNT",
                            selected = isRegistering,
                            modifier = Modifier.weight(1f)
                        ) { isRegistering = true }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Racer name — only when creating an account
                if (isRegistering) {
                    AuthField(
                        label = "RACER NAME",
                        value = racerName,
                        onValueChange = { racerName = it }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                AuthField(
                    label = "RACER EMAIL",
                    value = email,
                    onValueChange = { email = it },
                    keyboardType = KeyboardType.Email
                )
                Spacer(modifier = Modifier.height(14.dp))
                AuthField(
                    label = "PASSWORD",
                    value = password,
                    onValueChange = { password = it },
                    keyboardType = KeyboardType.Password,
                    isPassword = true
                )

                // Error message
                authError?.let { error ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                RtPrimaryButton(
                    text = if (isRegistering) "CREATE ACCOUNT  →" else "LOGIN  →",
                    onClick = {
                        if (isRegistering) {
                            viewModel.register(email, password, racerName)
                        } else {
                            viewModel.login(email, password)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(onClick = { isRegistering = !isRegistering }) {
                    Text(
                        text = if (isRegistering) "Already have an account? Login" else "No account? Create one",
                        color = RtMuted,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Color(0xFF1A1E27) else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, RtBorder, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = if (selected) RagetrackWhite else RtMuted
        )
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontFamily = RtMono,
            letterSpacing = 2.sp,
            color = RtMuted
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = RtRedBright,
                unfocusedBorderColor = RtBorder,
                focusedTextColor = RagetrackWhite,
                unfocusedTextColor = RagetrackWhite,
                cursorColor = RtRedBright,
                focusedContainerColor = RtSurface,
                unfocusedContainerColor = RtSurface
            ),
            shape = RoundedCornerShape(12.dp)
        )
    }
}