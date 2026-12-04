package com.nighthex.app

object AuthValidation {
    private val emailPattern = Regex("^[A-Za-z0-9.!#$%&'*+/=?^`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$")

    fun errorFor(email: String, password: String): String? {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty()) return "validation.email_required"
        if (!emailPattern.matches(normalizedEmail)) return "validation.email_invalid"
        if (password.isEmpty()) return "validation.password_required"
        if (password.length < 8) return "validation.password_too_short"
        return null
    }
}
