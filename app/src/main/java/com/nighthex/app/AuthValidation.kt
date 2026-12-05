package com.nighthex.app

object AuthValidation {
    private val emailPattern = Regex("^[A-Za-z0-9.!#$%&'*+/=?^`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$")

    fun errorFor(email: String, password: String, requireStrongPassword: Boolean = false): String? {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) return "validation.email_required"
        if (!emailPattern.matches(normalizedEmail)) return "validation.email_invalid"
        if (password.isEmpty()) return "validation.password_required"
        if (requireStrongPassword) {
            if (password.length < 12) return "validation.password_strong_length"
            if (password.none { it.isUpperCase() } ||
                password.none { it.isLowerCase() } ||
                password.none { it.isDigit() } ||
                password.none { !it.isLetterOrDigit() }) {
                return "validation.password_complexity"
            }
        } else if (password.length < 8) {
            return "validation.password_too_short"
        }
        return null
    }
}
