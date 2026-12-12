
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
    val profile: UserProfile? = null,
    val accountLanguage: String = "fa",
    val accessBlocked: Boolean = false,
    val blockReason: String? = null,
    val isAdmin: Boolean = false
)

class AuthViewModel : ViewModel() {
    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state
    @Volatile private var securityCheckRunning = false
    @Volatile private var restoreSessionRunning = false

    fun refreshSecurityState(deviceId: String) {
        val current = _state.value
        val refreshToken = current.refreshToken ?: return
        if (!current.authenticated || securityCheckRunning) return
        securityCheckRunning = true
        viewModelScope.launch {
            try {
                val refreshed = withContext(Dispatchers.IO) {
                    SupabaseAuth.refreshSession(refreshToken)
                }
                if (!isCurrentSession(refreshToken)) return@launch
                if (!refreshed.success) {
                    val reason = refreshed.message.lowercase()
                    if (reason.contains("invalid refresh") || reason.contains("expired") ||
                        reason.contains("refresh token not found")) {
                        _state.value = AuthState(message = "Session expired. Please sign in again.")
                    }
                    return@launch
                }
                val token = refreshed.accessToken ?: return@launch
                if (!isCurrentSession(refreshToken)) return@launch
                // Persist the rotated refresh token immediately. If a later network
                // request fails, the next attempt must not reuse the one-time old token.
                val rotatedRefreshToken = refreshed.refreshToken ?: refreshToken
                _state.value = _state.value.copy(
                    accessToken = token,
                    refreshToken = rotatedRefreshToken
                )
                val access = withContext(Dispatchers.IO) {
                    MessagingRepository.loadAccountAccess(token)
                }
                if (!isCurrentSession(rotatedRefreshToken)) return@launch
                if (!access.isSuccess) return@launch
                if (access.value?.isBlocked == true) {
                    _state.value = current.copy(accessToken = token,
                        refreshToken = refreshed.refreshToken ?: refreshToken,
                        accessBlocked = true, blockReason = access.value?.blockReason,
                        message = "Access to NIGHTHEX has been disabled by the administrator.")
                    return@launch
                }
                if (!isCurrentSession(refreshToken)) return@launch
                val registered = withContext(Dispatchers.IO) {
                    MessagingRepository.registerCurrentDevice(token, deviceId)
                }
                if (!isCurrentSession(refreshToken)) return@launch
                if (!registered.isSuccess || registered.value != true) {
                    _state.value = AuthState(message = registered.error
                        ?: "This device is no longer authorized. Please sign in again.")
                    return@launch
                }
                val latest = _state.value
                if (!latest.authenticated || latest.refreshToken != refreshToken) return@launch
                _state.value = latest.copy(
                    accessToken = token,
                    refreshToken = refreshed.refreshToken ?: refreshToken,
                    isAdmin = access.value?.isAdmin == true,
                    accessBlocked = false,
                    blockReason = null
                )
            } finally {
                securityCheckRunning = false
            }
        }
    }

    private fun isCurrentSession(refreshToken: String): Boolean {
        val latest = _state.value
        return latest.authenticated && latest.refreshToken == refreshToken
    }

    fun restoreSession(refreshToken: String, deviceId: String) {
        if (_state.value.loading || _state.value.authenticated || restoreSessionRunning) return
        restoreSessionRunning = true
        viewModelScope.launch {
            _state.value = AuthState(loading = true)
            try {
                val result = withContext(Dispatchers.IO) {
                    SupabaseAuth.refreshSession(refreshToken)
                }
                val token = result.accessToken
                val userId = result.userId
                if (!result.success) {
                    val reason = result.message.lowercase()
                    val expired = reason.contains("invalid refresh") ||
                        reason.contains("refresh token not found") ||
                        reason.contains("refresh_token_not_found") ||
                        reason.contains("expired") ||
                        reason.contains("revoked")
                    _state.value = AuthState(
                        message = if (expired) "Session expired. Please sign in again."
                        else "Internet connection is unavailable. Your saved session is preserved; reconnect and try again."
                    )
                    return@launch
                }
                if (token.isNullOrBlank() || userId.isNullOrBlank()) {
                    _state.value = AuthState(message = "Session expired. Please sign in again.")
                    return@launch
                }
                val access = withContext(Dispatchers.IO) {
                    MessagingRepository.loadAccountAccess(token)
                }
                if (!access.isSuccess) {
                    _state.value = AuthState(message = "Could not verify account access. Please try again.")
                    return@launch
                }
                if (access.value?.isBlocked == true) {
                    _state.value = AuthState(
                        accessBlocked = true,
                        blockReason = access.value?.blockReason,
                        message = "Access to NIGHTHEX has been disabled by the administrator."
                    )
                    return@launch
                }
                val registeredDevice = withContext(Dispatchers.IO) {
                    MessagingRepository.registerCurrentDevice(token, deviceId)
                }
                if (!registeredDevice.isSuccess || registeredDevice.value != true) {
                    _state.value = AuthState(message = registeredDevice.error
                        ?: "This device could not be authorized. Please sign in again.")
                    return@launch
                }
                val profile = withContext(Dispatchers.IO) {
                    UserProfileRepository.getProfile(userId, token)
                }
                _state.value = AuthState(
                    success = true,
                    authenticated = true,
                    message = "Session restored.",
                    userId = userId,
                    accessToken = token,
                    refreshToken = result.refreshToken ?: refreshToken,
                    profile = profile,
                    accountLanguage = profile?.language ?: "fa",
                    isAdmin = access.value?.isAdmin == true
                )
            } catch (_: Exception) {
                _state.value = AuthState(
                    message = "Internet connection is unavailable. Your saved session is preserved; reconnect and try again."
                )
            } finally {
                restoreSessionRunning = false
            }
        }
    }

    fun clearMessage() {
        val current = _state.value
        if (!current.loading) {
            _state.value = current.copy(message = "", success = false)
        }
    }

    fun onDeviceSessionRevoked() {
        if (_state.value.authenticated) {
            _state.value = AuthState(
                message = "This device is no longer authorized. Please sign in again."
            )
        }
    }

    fun signOut(deviceId: String) {
        val token = _state.value.accessToken
        _state.value = AuthState()
        if (!token.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                MessagingRepository.releaseCurrentDevice(token, deviceId)
                SupabaseAuth.signOut(token)
            }
        }
    }

    fun register(email: String, password: String, deviceId: String) = authenticate(email, password, true, deviceId)
    fun login(email: String, password: String, deviceId: String) = authenticate(email, password, false, deviceId)

    fun changeLanguage(language: String) {
        if (language != "fa" && language != "en") return
        val current = _state.value
        val userId = current.userId
        val token = current.accessToken
        if (!current.authenticated || userId.isNullOrBlank() || token.isNullOrBlank()) {
            _state.value = current.copy(message = "Please sign in first.", success = false)
            return
        }
        viewModelScope.launch {
            _state.value = current.copy(loading = true, message = "")
            val updated = withContext(Dispatchers.IO) {
                UserProfileRepository.updateLanguage(userId, token, language)
            }
            val latest = _state.value
            _state.value = if (updated) {
                latest.copy(loading = false, success = true,
                    message = "Language saved successfully.", accountLanguage = language,
                    profile = latest.profile?.copy(language = language))
            } else latest.copy(loading = false, success = false,
                message = "Could not save language. Please try again.")
        }
    }

    private fun authenticate(email: String, password: String, register: Boolean, deviceId: String) {
        val validationError = AuthValidation.errorFor(email, password, requireStrongPassword = register)
        if (validationError != null) {
            _state.value = AuthState(message = validationError)
            return
        }
        viewModelScope.launch {
            _state.value = AuthState(loading = true)
            try {
                val result = withContext(Dispatchers.IO) {
                    if (register) SupabaseAuth.signUp(email, password)
                    else SupabaseAuth.signIn(email, password)
                }
                if (!result.success) {
                    _state.value = AuthState(message = result.message)
                    return@launch
                }
                if (register) {
                    _state.value = AuthState(success = true, message = result.message)
                    return@launch
                }
                val token = result.accessToken
                val userId = result.userId
                if (token.isNullOrBlank() || userId.isNullOrBlank()) {
                    _state.value = AuthState(message = "Login succeeded but user session data is missing.")
                    return@launch
                }
                val access = withContext(Dispatchers.IO) {
                    MessagingRepository.loadAccountAccess(token)
                }
                if (!access.isSuccess) {
                    _state.value = AuthState(message = "Could not verify account access. Please try again.")
                    return@launch
                }
                if (access.value?.isBlocked == true) {
                    _state.value = AuthState(
                        accessBlocked = true,
                        blockReason = access.value.blockReason,
                        message = "Access to NIGHTHEX has been disabled by the administrator."
                    )
                    return@launch
                }
                val registeredDevice = withContext(Dispatchers.IO) {
                    MessagingRepository.registerCurrentDevice(token, deviceId, reauth = true)
                }
                if (!registeredDevice.isSuccess || registeredDevice.value != true) {
                    _state.value = AuthState(message = registeredDevice.error
                        ?: "This device could not be authorized. Please try signing in again.")
                    return@launch
                }
                val profile = withContext(Dispatchers.IO) {
                    UserProfileRepository.getProfile(userId, token)
                }
                _state.value = AuthState(success = true, authenticated = true,
                    message = if (profile == null) "Signed in. Profile could not be loaded."
                    else "Authentication successful.", userId = userId,
                    accessToken = token, refreshToken = result.refreshToken,
                    profile = profile, accountLanguage = profile?.language ?: "fa",
                    isAdmin = access.value?.isAdmin == true)
            } catch (e: Exception) {
                _state.value = AuthState(message = e.message ?: "Unexpected authentication error.")
            }
        }
    }
}
