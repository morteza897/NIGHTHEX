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
}
