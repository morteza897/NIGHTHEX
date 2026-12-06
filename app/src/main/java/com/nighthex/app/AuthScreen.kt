package com.nighthex.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    authViewModel: AuthViewModel,
    deviceId: String,
    language: String
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isRegister by remember { mutableStateOf(false) }
    val state by authViewModel.state.collectAsState()
    val fa = language == "fa"
    val displayMessage = when (state.message) {
        "validation.email_required" -> if (fa) "ایمیل را وارد کن." else "Enter your email."
        "validation.email_invalid" -> if (fa) "فرمت ایمیل معتبر نیست." else "Enter a valid email address."
        "validation.password_required" -> if (fa) "رمز عبور را وارد کن." else "Enter your password."
        "validation.password_too_short" -> if (fa) "رمز عبور باید حداقل ۸ نویسه باشد." else "Password must have at least 8 characters."
        "validation.password_strong_length" -> if (fa) "برای حساب جدید، رمز باید حداقل ۱۲ نویسه باشد." else "New account passwords must be at least 12 characters."
        "validation.password_complexity" -> if (fa) "رمز باید شامل حروف بزرگ و کوچک، عدد و نماد باشد." else "Use uppercase and lowercase letters, a number, and a symbol."
        else -> state.message
    }

    LaunchedEffect(state.authenticated) {
        if (state.authenticated) onAuthenticated()
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 20.dp, vertical = 24.dp),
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
            textStyle = TextStyle(textDirection = TextDirection.Ltr),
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
            textStyle = TextStyle(textDirection = TextDirection.Ltr),
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.loading
        )
        if (isRegister) {
            Text(
                if (fa) "رمز قوی: حداقل ۱۲ نویسه، حروف بزرگ و کوچک، عدد و نماد."
                else "Strong password: 12+ characters, uppercase and lowercase letters, a number, and a symbol.",
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                if (isRegister) authViewModel.register(email, password, deviceId)
                else authViewModel.login(email, password, deviceId)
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
                text = displayMessage,
                color = if (state.success) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )
        }
    }
}
