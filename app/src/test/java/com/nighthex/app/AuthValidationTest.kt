package com.nighthex.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidationTest {
    @Test
    fun rejectsMissingEmail() {
        assertEquals(
            "validation.email_required",
            AuthValidation.errorFor("   ", "password123")
        )
    }

    @Test
    fun rejectsMalformedEmail() {
        assertEquals(
            "validation.email_invalid",
            AuthValidation.errorFor("not-an-email", "password123")
        )
    }

    @Test
    fun rejectsMissingPassword() {
        assertEquals(
            "validation.password_required",
            AuthValidation.errorFor("person@example.com", "")
        )
    }

    @Test
    fun rejectsShortPassword() {
        assertEquals(
            "validation.password_too_short",
            AuthValidation.errorFor("person@example.com", "short")
        )
    }

    @Test
    fun acceptsValidCredentials() {
        assertNull(AuthValidation.errorFor(" person@example.com ", "password123"))
    }

    @Test
    fun acceptsEmailWithPlusAliasAndUppercaseDomain() {
        assertNull(AuthValidation.errorFor("person+nighthex@EXAMPLE.COM", "12345678"))
    }

    @Test
    fun rejectsEmailWithoutDomainSuffix() {
        assertEquals(
            "validation.email_invalid",
            AuthValidation.errorFor("person@localhost", "password123")
        )
    }

    @Test
    fun rejectsWeakPasswordForNewRegistration() {
        assertEquals(
            "validation.password_strong_length",
            AuthValidation.errorFor("person@example.com", "Short1!", requireStrongPassword = true)
        )
        assertEquals(
            "validation.password_complexity",
            AuthValidation.errorFor("person@example.com", "alllowercase1234!", requireStrongPassword = true)
        )
    }

    @Test
    fun acceptsStrongPasswordForNewRegistration() {
        assertNull(
            AuthValidation.errorFor("person@example.com", "NightHex!2026Safe", requireStrongPassword = true)
        )
    }

    @Test
    fun existingPasswordCanStillSignInWithoutSignupPolicy() {
        assertNull(AuthValidation.errorFor("person@example.com", "password123"))
    }

    @Test
    fun acceptsPasswordAtMinimumLength() {
        assertNull(AuthValidation.errorFor("person@example.com", "12345678"))
    }
}

