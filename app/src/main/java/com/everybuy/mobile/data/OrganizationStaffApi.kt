package com.everybuy.mobile.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

@Serializable data class OrganizationMember(val id: String, val userId: String, val role: String, val user: AuthUser)
@Serializable data class OrganizationMembers(val members: List<OrganizationMember>)
interface OrganizationApi {
    @GET("auth/organization/list-members") suspend fun members(@Query("organizationId") id: String): OrganizationMembers
    @GET("auth/organization/list-invitations") suspend fun invitations(@Query("organizationId") id: String): List<StaffInvitationDto>
    @POST("auth/organization/invite-member") suspend fun invite(@Body body: JsonObject): JsonObject
    @POST("auth/organization/update-member-role") suspend fun update(@Body body: JsonObject): JsonObject
    @POST("auth/organization/remove-member") suspend fun remove(@Body body: JsonObject): JsonObject
    @POST("auth/organization/cancel-invitation") suspend fun cancel(@Body body: JsonObject): JsonObject
}

/** Adapts the existing team screen to canonical organization membership operations. */
class OrganizationStaffApi(private val api: OrganizationApi, private val store: AuthSessionStore) : AdminStaffApi {
    private fun business() = requireNotNull(store.readAuthSnapshot()?.activeBusinessId) { "Choose a business first." }
    override suspend fun staff(): List<StaffMemberDto> = api.members(business()).members.map {
        StaffMemberDto(it.id, it.userId, it.user.name, it.user.email, it.role)
    }
    override suspend fun invitations() = api.invitations(business())
    override suspend fun invite(body: JsonObject): InviteStaffResultDto {
        val email = body.getValue("email").jsonPrimitive.content
        api.invite(buildJsonObject {
            put("organizationId", JsonPrimitive(business()))
            put("email", JsonPrimitive(email))
            put("role", JsonPrimitive("staff"))
        })
        return InviteStaffResultDto(email = email)
    }
    override suspend fun update(staffId: String, body: JsonObject): List<StaffMemberUpdateDto> {
        val id = business()
        val role = body["role"]?.jsonPrimitive?.content?.lowercase()
        require(role != "owner") { "Use business ownership management to assign an owner." }
        require(body["active"] != JsonPrimitive(true)) { "Invite this person again to restore access." }
        val removing = body["active"] == JsonPrimitive(false)
        val payload = buildJsonObject {
            put("organizationId", JsonPrimitive(id))
            put(if (removing) "memberIdOrEmail" else "memberId", JsonPrimitive(staffId))
            role?.let { put("role", JsonPrimitive(it)) }
        }
        if (removing) api.remove(payload) else api.update(payload)
        return listOf(StaffMemberUpdateDto(staffId, role = role ?: "staff", active = !removing))
    }
    override suspend fun revoke(id: String): StaffInvitationDto {
        require(invitations().any { it.id == id }) { "This invitation is not in the active business." }
        api.cancel(buildJsonObject { put("invitationId", JsonPrimitive(id)) })
        return StaffInvitationDto(id, status = "canceled")
    }
}
