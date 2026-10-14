package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RagetrackBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Title
            Text(
                text = "RAGETRACK",
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                color = RagetracRed
            )
            Text(
                text = "Motorcycle Riding Analysis",
                fontSize = 14.sp,
                color = RagetrackLightGray
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Racer name field — only shown when creating a new account
            if (isRegistering) {
                OutlinedTextField(
                    value = racerName,
                    onValueChange = { racerName = it },
                    label = { Text("Racer name", color = RagetrackLightGray) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RagetracRed,
                        unfocusedBorderColor = RagetrackGray,
                        focusedTextColor = RagetrackWhite,
                        unfocusedTextColor = RagetrackWhite,
                        cursorColor = RagetracRed
                    ),
                    shape = RoundedCornerShape(8.dp)
                )
            }

            // Email field
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email", color = RagetrackLightGray) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RagetracRed,
                    unfocusedBorderColor = RagetrackGray,
                    focusedTextColor = RagetrackWhite,
                    unfocusedTextColor = RagetrackWhite,
                    cursorColor = RagetracRed
                ),
                shape = RoundedCornerShape(8.dp)
            )

            // Password field
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password", color = RagetrackLightGray) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RagetracRed,
                    unfocusedBorderColor = RagetrackGray,
                    focusedTextColor = RagetrackWhite,
                    unfocusedTextColor = RagetrackWhite,
                    cursorColor = RagetracRed
                ),
                shape = RoundedCornerShape(8.dp)
            )

            // Error message
            authError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }

            // Login / Register button
            Button(
                onClick = {
                    if (isRegistering) {
                        viewModel.register(email, password, racerName)
                    } else {
                        viewModel.login(email, password)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RagetracRed
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isRegistering) "CREATE ACCOUNT" else "LOGIN",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            // Toggle between login and register
            TextButton(
                onClick = { isRegistering = !isRegistering }
            ) {
                Text(
                    text = if (isRegistering)
                        "Already have an account? Login"
                    else
                        "No account? Create one",
                    color = RagetrackLightGray,
                    fontSize = 13.sp
                )
            }
        }
    }
}