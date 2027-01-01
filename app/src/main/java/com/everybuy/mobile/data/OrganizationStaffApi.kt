package com.everybuy.mobile.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable data class OrganizationMember(
    val id: String,
    val userId: String,
    val role: String,
    val user: AuthUser,
    val createdAt: String = "",
)
@Serializable data class OrganizationMembers(val members: List<OrganizationMember>)

interface OrganizationApi {
    @GET("auth/organization/list-members") suspend fun members(@Query("organizationId") id: String): OrganizationMembers
    @GET("auth/organization/list-invitations") suspend fun invitations(@Query("organizationId") id: String): List<StaffInvitationDto>
    @POST("auth/organization/invite-member") suspend fun invite(@Body body: JsonObject): JsonObject
    @POST("auth/organization/update-member-role") suspend fun update(@Body body: JsonObject): JsonObject
    @POST("auth/organization/remove-member") suspend fun remove(@Body body: JsonObject): JsonObject
    @POST("auth/organization/cancel-invitation") suspend fun cancel(@Body body: JsonObject): JsonObject
}

/** Business profile, archival and ownership endpoints addressed by explicit business ID. */
interface BusinessAdminApi {
    @PATCH("businesses/{businessId}")
    suspend fun update(@Path("businessId") businessId: String, @Body body: JsonObject): JsonObject

    @DELETE("businesses/{businessId}")
    suspend fun archive(@Path("businessId") businessId: String): JsonObject

    @POST("businesses/{businessId}/owners/{userId}/promote")
    suspend fun promoteOwner(@Path("businessId") businessId: String, @Path("userId") userId: String): JsonObject

    @POST("businesses/{businessId}/transfer/{userId}")
    suspend fun transferOwnership(@Path("businessId") businessId: String, @Path("userId") userId: String): JsonObject
}

/** Adapts the canonical organization membership APIs to the app's team contract. */
class OrganizationStaffApi(
    private val api: OrganizationApi,
    private val businessApi: BusinessAdminApi,
    private val store: AuthSessionStore,
) : AdminStaffApi {
    private fun business() = requireNotNull(store.readAuthSnapshot()?.activeBusinessId) { "Choose a business first." }

    override suspend fun staff(): List<StaffMemberDto> = api.members(business()).members.map {
        StaffMemberDto(
            staffId = it.id,
            userId = it.userId,
            name = it.user.name,
            email = it.user.email,
            role = BusinessPermissions.normalizeRole(it.role) ?: it.role,
            createdAt = it.createdAt,
        )
    }

    override suspend fun invitations(): List<StaffInvitationDto> = api.invitations(business()).map {
        it.copy(role = BusinessPermissions.normalizeRole(it.role) ?: it.role)
    }

    override suspend fun invite(email: String, role: String, resend: Boolean): InviteStaffResultDto {
        val canonical = requireAssignableRole(role)
        require(canonical != BusinessPermissions.ROLE_OWNER) {
            "Use business ownership management to assign an owner."
        }
        api.invite(buildJsonObject {
            put("organizationId", JsonPrimitive(business()))
            put("email", JsonPrimitive(email.trim()))
            put("role", JsonPrimitive(canonical))
            if (resend) put("resend", JsonPrimitive(true))
        })
        return InviteStaffResultDto(email = email.trim(), role = canonical)
    }

    override suspend fun updateRole(memberId: String, role: String): StaffMemberUpdateDto? {
        val canonical = requireAssignableRole(role)
        require(canonical != BusinessPermissions.ROLE_OWNER) {
            "Use business ownership management to assign an owner."
        }
        api.update(buildJsonObject {
            put("organizationId", JsonPrimitive(business()))
            put("memberId", JsonPrimitive(memberId))
            put("role", JsonPrimitive(canonical))
        })
        return StaffMemberUpdateDto(staffId = memberId, role = canonical)
    }

    override suspend fun removeMember(memberId: String): StaffMemberUpdateDto? {
        api.remove(buildJsonObject {
            put("organizationId", JsonPrimitive(business()))
            put("memberIdOrEmail", JsonPrimitive(memberId))
        })
        return StaffMemberUpdateDto(staffId = memberId, active = false)
    }

    override suspend fun revokeInvitation(id: String): StaffInvitationDto {
        api.cancel(buildJsonObject { put("invitationId", JsonPrimitive(id)) })
        return StaffInvitationDto(id = id, status = "canceled")
    }

    override suspend fun promoteOwner(userId: String) {
        businessApi.promoteOwner(business(), userId)
    }

    override suspend fun transferOwnership(userId: String) {
        businessApi.transferOwnership(business(), userId)
    }

    private fun requireAssignableRole(role: String): String =
        BusinessPermissions.normalizeRole(role) ?: error("Choose a valid business role.")
}
