package com.everybuy.mobile.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessSessionTest {
    private val parser = Json { ignoreUnknownKeys = true }
    private val user = AuthUser("u1", "Ada", "ada@example.com")
    private val business = BusinessMembership("b1", "Shop", "manager")
    private val cached = LocalAuthSnapshot(user, business.id, business)

    @Test fun `signed out launch immediately chooses populated sign in`() {
        assertEquals(AuthState.SignedOut, localAuthState(null))
    }
    @Test fun `cached business launches authenticated without network`() {
        assertEquals(AuthState.SignedIn(user, business), localAuthState(cached))
    }
    @Test fun `account without business launches picker`() {
        assertTrue(localAuthState(LocalAuthSnapshot(user)) is AuthState.BusinessSelection)
    }
    @Test fun `mismatched cached business cannot launch another business`() {
        assertTrue(localAuthState(cached.copy(activeBusinessId = "b2")) is AuthState.BusinessSelection)
    }
    @Test fun `revoked membership returns picker even when another membership exists`() {
        val profile = AccountProfile(listOf(business.copy(id = "b2")), CreationCap())
        assertTrue(resolveMembership(user, cached, profile) is AuthState.BusinessSelection)
    }
    @Test fun `background membership verification refreshes canonical role`() {
        val updated = business.copy(role = "staff")
        assertEquals(AuthState.SignedIn(user, updated), resolveMembership(user, cached, AccountProfile(listOf(updated), CreationCap())))
    }
    @Test fun `different account never inherits active business`() {
        assertTrue(resolveMembership(user.copy(id = "u2"), cached, AccountProfile(listOf(business), CreationCap())) is AuthState.BusinessSelection)
    }
    @Test fun `cache round trip persists business with account marker`() {
        assertEquals(cached, Json.decodeFromString<LocalAuthSnapshot>(Json.encodeToString(cached)))
    }
    @Test fun `global profile parses cap and canonical memberships`() {
        val profile = parser.decodeFromString<AccountProfile>("""{"userId":"u1","businesses":[{"id":"b1","name":"Shop","role":"owner"}],"creationCap":{"ownedCount":2,"limit":2,"canCreateBusiness":false}}""")
        assertEquals(false, profile.creationCap.canCreateBusiness)
        assertEquals("owner", profile.businesses.single().role)
    }
}
