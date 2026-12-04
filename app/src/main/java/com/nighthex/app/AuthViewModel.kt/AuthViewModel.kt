
package com.nighthex.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AuthState(
    val loading: Boolean = false,
    val message: String = "",
    val success: Boolean = false,
    val authenticated: Boolean = false,
    val userId: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val profile: UserProfile? = null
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

            try {
                val result = withContext(Dispatchers.IO) {
                    if (register) {
                        SupabaseAuth.signUp(email, password)
                    } else {
                        SupabaseAuth.signIn(email, password)
                    }
                }

                if (!result.success) {
                    _state.value = AuthState(
                        message = result.message
                    )
                    return@launch
                }

                if (register) {
                    _state.value = AuthState(
                        success = true,
                        message = result.message
                    )
                    return@launch
                }

                val token = result.accessToken
                val userId = result.userId

                if (token.isNullOrBlank() || userId.isNullOrBlank()) {
                    _state.value = AuthState(
                        success = false,
                        message = "Login succeeded but user session data is missing."
                    )
                    return@launch
                }

                val profile = withContext(Dispatchers.IO) {
                    UserProfileRepository.getProfile(
                        userId,
                        token
                    )
                }

                _state.value = AuthState(
                    success = true,
                    authenticated = true,
                    message = if (profile == null) {
                        "Signed in. Profile could not be loaded."
                    } else {
                        "Authentication successful."
                    },
                    userId = userId,
                    accessToken = token,
                    refreshToken = result.refreshToken,
                    profile = profile
                )

            } catch (e: Exception) {
                _state.value = AuthState(
                    message = e.message ?: "Unexpected authentication error."
                )
            }
        }
    }
}
