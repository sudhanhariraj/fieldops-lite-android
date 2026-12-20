package com.harid.fieldopslite.feature.auth.domain.validation

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AuthValidatorTest {
    private val validator = AuthValidator()

    @Test
    fun `FR-002 US1 trims email and rejects blank or malformed addresses`() {
        assertEquals(AppOutcome.Failure(AuthError.BlankEmail), validator.validateEmail("   "))
        assertEquals(AppOutcome.Failure(AuthError.InvalidEmail), validator.validateEmail("not-an-email"))
        assertEquals(AppOutcome.Failure(AuthError.InvalidEmail), validator.validateEmail("user@domain"))
        assertEquals(AppOutcome.Failure(AuthError.InvalidEmail), validator.validateEmail("@example.com"))
        assertEquals(
            AppOutcome.Success("worker@fieldops.com"),
            validator.validateEmail("  worker@fieldops.com  "),
        )
    }

    @Test
    fun `FR-002 US1 validates sign-in input and password reset email`() {
        assertEquals(
            AppOutcome.Failure(AuthError.BlankPassword),
            validator.validateSignIn("worker@fieldops.com", "   "),
        )
        assertEquals(
            AppOutcome.Success("worker@fieldops.com" to "secret1"),
            validator.validateSignIn(" worker@fieldops.com ", "secret1"),
        )
    }

    @Test
    fun `FR-002 US1 enforces weak password length and confirmation equality on registration`() {
        assertEquals(
            AppOutcome.Failure(AuthError.WeakPassword(6)),
            validator.validateRegistration("worker@fieldops.com", "12345", "12345"),
        )
        assertEquals(
            AppOutcome.Failure(AuthError.PasswordsDoNotMatch),
            validator.validateRegistration("worker@fieldops.com", "123456", "123457"),
        )
        assertEquals(
            AppOutcome.Success("worker@fieldops.com" to "123456"),
            validator.validateRegistration(" worker@fieldops.com ", "123456", "123456"),
        )
    }

    @Test
    fun `FR-002 validateAccountIdentity rejects blank uid or malformed email`() {
        assertEquals(
            AppOutcome.Failure(AuthError.Unknown),
            validator.validateAccountIdentity("  ", "worker@fieldops.com", null),
        )
        assertEquals(
            AppOutcome.Failure(AuthError.InvalidEmail),
            validator.validateAccountIdentity("uid-1", "bad-email", null),
        )
        assertEquals(
            AppOutcome.Success(AccountIdentity("uid-1", "worker@fieldops.com", "Alex")),
            validator.validateAccountIdentity(" uid-1 ", " worker@fieldops.com ", " Alex "),
        )
    }
}
