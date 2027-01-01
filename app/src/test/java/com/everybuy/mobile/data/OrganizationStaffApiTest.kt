package com.everybuy.mobile.data

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OrganizationStaffApiTest {
    private val store = Store(LocalAuthSnapshot(AuthUser("u1", "Ada", "ada@example.com"), "b1", BusinessMembership("b1", "Shop", "owner")))
    private val organization = FakeOrganizationApi()
    private val business = FakeBusinessApi()
    private val api = OrganizationStaffApi(organization, business, store)

    @Test fun `members and invitations expose canonical lowercase roles`() = runTest {
        organization.members = OrganizationMembers(listOf(OrganizationMember("m1", "u1", "Owner", AuthUser("u1", "Ada", "ada@example.com"))))
        organization.invitations = listOf(StaffInvitationDto(id = "i1", email = "sam@example.com", role = "Manager"))

        val members = api.staff()
        val invitations = api.invitations()

        assertEquals("m1", members.single().staffId)
        assertEquals("u1", members.single().userId)
        assertEquals("owner", members.single().role)
        assertEquals("manager", invitations.single().role)
    }

    @Test fun `invite sends explicit organization and canonical role with optional resend`() = runTest {
        api.invite(" sam@example.com ", "manager", resend = false)
        assertEquals("b1", organization.lastBody!!["organizationId"]?.jsonPrimitive?.content)
        assertEquals("sam@example.com", organization.lastBody!!["email"]?.jsonPrimitive?.content)
        assertEquals("manager", organization.lastBody!!["role"]?.jsonPrimitive?.content)
        assertFalse(organization.lastBody!!.containsKey("resend"))

        api.invite("sam@example.com", "staff", resend = true)
        assertEquals("true", organization.lastBody!!["resend"]?.jsonPrimitive?.content)

        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { api.invite("sam@example.com", "owner", resend = false) } }
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { api.updateRole("m1", "Owner") } }
    }

    @Test fun `member updates removal and invitation cancel use canonical organization payloads`() = runTest {
        val updated = api.updateRole("m1", "staff")
        assertEquals("m1", updated?.staffId)
        assertEquals("staff", updated?.role)
        assertEquals("b1", organization.lastBody!!["organizationId"]?.jsonPrimitive?.content)
        assertEquals("m1", organization.lastBody!!["memberId"]?.jsonPrimitive?.content)
        assertEquals("staff", organization.lastBody!!["role"]?.jsonPrimitive?.content)

        val removed = api.removeMember("m1")
        assertFalse(removed?.active ?: true)
        assertEquals("m1", organization.lastBody!!["memberIdOrEmail"]?.jsonPrimitive?.content)

        val canceled = api.revokeInvitation("i1")
        assertEquals("canceled", canceled.status)
        assertEquals("i1", organization.lastBody!!["invitationId"]?.jsonPrimitive?.content)
    }

    @Test fun `ownership and archive calls address the active business id`() = runTest {
        api.promoteOwner("u2")
        api.transferOwnership("u3")
        assertEquals("b1", business.promotedBusinessId)
        assertEquals("u2", business.promotedUserId)
        assertEquals("b1", business.transferredBusinessId)
        assertEquals("u3", business.transferredUserId)
        assertTrue(store.snapshot != null)
    }

    private class Store(var snapshot: LocalAuthSnapshot?) : AuthSessionStore {
        override fun readAuthSnapshot() = snapshot
        override suspend fun writeAuthSnapshot(snapshot: LocalAuthSnapshot?) { this.snapshot = snapshot }
        override fun clear() { snapshot = null }
    }

    private class FakeOrganizationApi : OrganizationApi {
        var members = OrganizationMembers(emptyList())
        var invitations = emptyList<StaffInvitationDto>()
        var lastBody: JsonObject? = null
        override suspend fun members(id: String): OrganizationMembers = members
        override suspend fun invitations(id: String): List<StaffInvitationDto> = invitations
        override suspend fun invite(body: JsonObject): JsonObject { lastBody = body; return JsonObject(emptyMap()) }
        override suspend fun update(body: JsonObject): JsonObject { lastBody = body; return JsonObject(emptyMap()) }
        override suspend fun remove(body: JsonObject): JsonObject { lastBody = body; return JsonObject(emptyMap()) }
        override suspend fun cancel(body: JsonObject): JsonObject { lastBody = body; return JsonObject(emptyMap()) }
    }

    private class FakeBusinessApi : BusinessAdminApi {
        var promotedBusinessId: String? = null
        var promotedUserId: String? = null
        var transferredBusinessId: String? = null
        var transferredUserId: String? = null
        override suspend fun update(businessId: String, body: JsonObject) = JsonObject(emptyMap())
        override suspend fun archive(businessId: String) = JsonObject(emptyMap())
        override suspend fun promoteOwner(businessId: String, userId: String): JsonObject {
            promotedBusinessId = businessId
            promotedUserId = userId
            return JsonObject(emptyMap())
        }
        override suspend fun transferOwnership(businessId: String, userId: String): JsonObject {
            transferredBusinessId = businessId
            transferredUserId = userId
            return JsonObject(emptyMap())
        }
    }
}
