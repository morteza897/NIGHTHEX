package com.nighthex.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    authViewModel: AuthViewModel,
    language: String
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegister by remember { mutableStateOf(false) }
    val state by authViewModel.state.collectAsState()
    val fa = language == "fa"

    LaunchedEffect(state.authenticated) {
        if (state.authenticated) onAuthenticated()
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "NIGHTHEX",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isRegister) {
                if (fa) "ساخت حساب کاربری" else "Create account"
            } else {
                if (fa) "ورود به حساب" else "Sign in"
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text(if (fa) "ایمیل" else "Email") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.loading
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(if (fa) "رمز عبور" else "Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.loading
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                if (isRegister) authViewModel.register(email, password)
                else authViewModel.login(email, password)
            },
            enabled = !state.loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (state.loading) {
                    if (fa) "لطفاً صبر کن..." else "Please wait..."
                } else if (isRegister) {
                    if (fa) "ساخت حساب" else "Create account"
                } else {
                    if (fa) "ورود" else "Sign in"
                }
            )
        }
        TextButton(
            onClick = { isRegister = !isRegister },
            enabled = !state.loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (isRegister) {
                    if (fa) "حساب داری؟ وارد شو" else "Already have an account? Sign in"
                } else {
                    if (fa) "ساخت حساب جدید" else "Create a new account"
                }
            )
        }
        if (state.message.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = state.message,
                color = if (state.success) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )
        }
    }
}
