package com.nighthex.app

object AuthValidation {
    private val emailPattern = Regex("^[A-Za-z0-9.!#$%&'*+/=?^`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$")

    fun errorFor(email: String, password: String, requireStrongPassword: Boolean = false): String? {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) return "Email is required."
        if (!emailPattern.matches(normalizedEmail)) return "Enter a valid email address."
        if (password.isEmpty()) return "Password is required."
        if (requireStrongPassword) {
            if (password.length < 12) return "Use at least 12 characters for a new password."
            if (password.none { it.isUpperCase() } ||
                password.none { it.isLowerCase() } ||
                password.none { it.isDigit() } ||
                password.none { !it.isLetterOrDigit() }) {
                return "Use uppercase and lowercase letters, a number, and a symbol."
            }
        } else if (password.length < 8) {
            return "Password must contain at least 8 characters."
        }
        return null
    }
}
