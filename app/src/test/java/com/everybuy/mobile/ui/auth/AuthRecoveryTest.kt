package com.everybuy.mobile.ui.auth

import com.everybuy.mobile.data.AcceptInviteInput
import com.everybuy.mobile.data.PasswordResetInput
import com.everybuy.mobile.data.ResetPasswordInput
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRecoveryTest {
    private val testApiBase = "https://api.example.org/api/v1/"

    @Test fun `parses reset password deep links`() {
        val link = parseAuthDeepLink("https://api.example.org/reset-password?token=abc123", testApiBase) as AuthDeepLink.ResetPassword
        assertEquals("abc123", link.token)
        assertNull(link.error)
    }

    @Test fun `parses reset error deep links`() {
        // Reset link without token is rejected (token is required)
        assertNull(parseAuthDeepLink("https://api.example.org/reset-password?error=INVALID_TOKEN", testApiBase))
    }

    @Test fun `parses invite deep links`() {
        val link = parseAuthDeepLink("everybuy://invite/accept?id=deadbeef") as AuthDeepLink.AcceptInvite
        assertEquals("deadbeef", link.invitationId)
    }

    @Test fun `rejects unrelated deep links`() {
        assertNull(parseAuthDeepLink(null))
        // Untrusted host is rejected (not the authorized API host)
        assertNull(parseAuthDeepLink("https://example.com/reset-password?token=abc", testApiBase))
        assertNull(parseAuthDeepLink("everybuy://invite/unknown?token=abc"))
        assertNull(parseAuthDeepLink("everybuy://something"))
    }

    @Test fun `decodes query values`() {
        val link = parseAuthDeepLink("https://api.example.org/reset-password?token=abc%2F123", testApiBase) as AuthDeepLink.ResetPassword
        assertEquals("abc/123", link.token)
    }

    @Test fun `validates the new password rules`() {
        assertEquals("Choose a password between 12 and 128 characters.", validateNewPassword("short", "short"))
        assertEquals("Choose a password between 12 and 128 characters.", validateNewPassword("a".repeat(129), "a".repeat(129)))
        assertEquals("The passwords do not match.", validateNewPassword("correct horse", "correct horsE"))
        assertNull(validateNewPassword("correct horse", "correct horse"))
    }

    @Test fun `password reset input trims the email`() {
        val body = PasswordResetInput("  ada@example.com ", "https://api.example.org/reset-password").toJson()
        assertEquals("ada@example.com", body["email"]?.jsonPrimitive?.content)
        assertEquals("https://api.example.org/reset-password", body["redirectTo"]?.jsonPrimitive?.content)
    }

    @Test fun `reset and invite inputs match the Better Auth bodies`() {
        val reset = ResetPasswordInput("token-1", "a-long-password").toJson()
        assertEquals("token-1", reset["token"]?.jsonPrimitive?.content)
        assertEquals("a-long-password", reset["newPassword"]?.jsonPrimitive?.content)

        val invite = AcceptInviteInput("invite-2").toJson()
        assertEquals("invite-2", invite["invitationId"]?.jsonPrimitive?.content)
        assertEquals(1, invite.size)
    }

    @Test fun verificationCallbacks() {
        assertEquals(AuthDeepLink.App(false), parseAuthDeepLink("everybuy://app"))
        assertEquals(AuthDeepLink.App(true), parseAuthDeepLink("everybuy://app?error=INVALID_TOKEN"))
        assertNull(parseAuthDeepLink("everybuy://app.evil"))
        // HTTPS reset password links with duplicate/malformed tokens are rejected
        assertNull(parseAuthDeepLink("https://api.example.org/reset-password?token=a&token=b", testApiBase))
        assertNull(parseAuthDeepLink("https://api.example.org/reset-password?token=%zz", testApiBase))
        // Untrusted host is rejected
        assertNull(parseAuthDeepLink("https://evil.example.org/reset-password?token=abc", testApiBase))
    }

    @Test fun invitationEmailRequiresConfiguredHost() {
        val base = "https://api.example.org/api/v1/"
        val path = "/organization/accept-invitation?id=a%2Fb"
        assertEquals(AuthDeepLink.AcceptInvite("a/b"), parseAuthDeepLink("https://api.example.org$path", base))
        assertNull(parseAuthDeepLink("https://other.example.org$path", base))
        assertNull(parseAuthDeepLink("everybuy://invite/accept/other?id=1"))
    }

    @Test fun `accepts valid HTTPS reset password link`() {
        val link = parseAuthDeepLink("https://api.example.org/reset-password?token=abc123", testApiBase) as AuthDeepLink.ResetPassword
        assertEquals("abc123", link.token)
        assertNull(link.error)
    }

    @Test fun `rejects reset password link from untrusted host`() {
        assertNull(parseAuthDeepLink("https://evil.example.org/reset-password?token=abc123", testApiBase))
    }

    @Test fun `rejects reset password link with wrong path`() {
        assertNull(parseAuthDeepLink("https://api.example.org/password-reset?token=abc123", testApiBase))
    }

    @Test fun `rejects reset password link with wrong scheme`() {
        assertNull(parseAuthDeepLink("http://api.example.org/reset-password?token=abc123", testApiBase))
    }

    @Test fun `rejects reset password link without token`() {
        assertNull(parseAuthDeepLink("https://api.example.org/reset-password", testApiBase))
    }

    @Test fun authErrorsGiveActionableGuidance() {
        assertTrue(authRequestError(400, "Invalid redirectURL").contains("support"))
        assertTrue(authRequestError(403, "Invalid origin: everybuy://app").contains("support"))
        assertTrue(authRequestError(400, "Email already verified").contains("Sign in"))
        assertTrue(authRequestError(403).contains("support"))
        assertTrue(authRequestError(400).contains("email"))
        assertTrue(authRequestError(429).contains("Wait"))
    }
}
