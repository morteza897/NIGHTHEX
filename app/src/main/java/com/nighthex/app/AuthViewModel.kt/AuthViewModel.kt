
package com.nighthex.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class AuthState(
    val loading: Boolean = false,
    val message: String = "",
    val success: Boolean = false
)

class AuthViewModel : ViewModel() {

    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state

    fun register(email: String, password: String) {
        authenticate(email, password, true)
    }

    fun login(email: String, password: String) {
        authenticate(email, password, false)
    }

    private fun authenticate(
        email: String,
        password: String,
        register: Boolean
    ) {
        if (email.isBlank() || password.isBlank()) {
            _state.value = AuthState(
                message = "Email and password are required."
            )
            return
        }

        if (password.length < 8) {
            _state.value = AuthState(
                message = "Password must have at least 8 characters."
            )
            return
        }

        viewModelScope.launch {
            _state.value = AuthState(loading = true)

            val result = withContext(Dispatchers.IO) {
                if (register) {
                    SupabaseAuth.signUp(email, password)
                } else {
                    SupabaseAuth.signIn(email, password)
                }
            }

            _state.value = AuthState(
                loading = false,
                message = result.message,
                success = result.success
            )
        }
    }
}
