package com.everybuy.mobile.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Serializable data class ShopSettingsDto(
    val id: String,
    val name: String = "",
    val address: String? = null,
    val phone: String? = null,
    val currency: String = "NGN",
    val timezone: String = "Africa/Lagos",
    val weeklyReportEnabled: Boolean = true,
    val receiptFooter: String? = null,
)

data class UpdateShopSettingsInput(
    val name: String,
    val address: String?,
    val phone: String?,
    val currency: String,
    val timezone: String,
    val receiptFooter: String?,
    val weeklyReportEnabled: Boolean? = null,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("name", JsonPrimitive(name))
        put("address", address?.let { JsonPrimitive(it) } ?: JsonNull)
        put("phone", phone?.let { JsonPrimitive(it) } ?: JsonNull)
        put("currency", JsonPrimitive(currency))
        put("timezone", JsonPrimitive(timezone))
        put("receiptFooter", receiptFooter?.let { JsonPrimitive(it) } ?: JsonNull)
        // Only an owner may send this field; callers omit it for other roles.
        weeklyReportEnabled?.let { put("weeklyReportEnabled", JsonPrimitive(it)) }
    }
}

@Serializable data class StaffMemberDto(
    val staffId: String,
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = BusinessPermissions.ROLE_STAFF,
    val active: Boolean = true,
    val createdAt: String = "",
)

@Serializable data class StaffMemberUpdateDto(
    @SerialName("id") val staffId: String,
    val userId: String = "",
    val role: String = BusinessPermissions.ROLE_STAFF,
    val active: Boolean = true,
)

@Serializable data class StaffInvitationDto(
    val id: String,
    val name: String = "",
    val email: String = "",
    val role: String = BusinessPermissions.ROLE_STAFF,
    val status: String = "pending",
    val createdBy: String = "",
    val expiresAt: String = "",
    val acceptedAt: String? = null,
    val createdAt: String = "",
) {
    val pending: Boolean get() = status == "pending" || status == "processing"
}

@Serializable data class InviteStaffResultDto(
    val message: String = "",
    val email: String = "",
    val role: String = BusinessPermissions.ROLE_STAFF,
    val expiresAt: String = "",
)

data class NamedInput(val name: String) {
    fun toJson(): JsonObject = buildJsonObject { put("name", JsonPrimitive(name)) }
}

data class ActiveInput(val active: Boolean) {
    fun toJson(): JsonObject = buildJsonObject { put("active", JsonPrimitive(active)) }
}

data class SupplierInput(val name: String, val phone: String?, val active: Boolean? = null) {
    fun toJson(): JsonObject = buildJsonObject {
        put("name", JsonPrimitive(name))
        phone?.let { put("phone", JsonPrimitive(it)) }
        active?.let { put("active", JsonPrimitive(it)) }
    }
}

interface AdminSettingsApi {
    @retrofit2.http.GET("settings/shop") suspend fun shop(): ShopSettingsDto
    @retrofit2.http.PATCH("settings/shop/{id}") suspend fun updateShop(@retrofit2.http.Path("id") id: String, @retrofit2.http.Body body: JsonObject): ShopSettingsDto
}

interface AdminStaffApi {
    suspend fun staff(): List<StaffMemberDto>
    suspend fun invitations(): List<StaffInvitationDto>
    suspend fun invite(email: String, role: String, resend: Boolean = false): InviteStaffResultDto
    suspend fun updateRole(memberId: String, role: String): StaffMemberUpdateDto?
    suspend fun removeMember(memberId: String): StaffMemberUpdateDto?
    suspend fun revokeInvitation(id: String): StaffInvitationDto
    suspend fun promoteOwner(userId: String)
    suspend fun transferOwnership(userId: String)
}

interface AdminCatalogApi {
    @retrofit2.http.POST("categories") suspend fun createCategory(@retrofit2.http.Body body: JsonObject): List<CategoryDto>
    @retrofit2.http.PATCH("categories/{id}") suspend fun updateCategory(@retrofit2.http.Path("id") id: String, @retrofit2.http.Body body: JsonObject): List<CategoryDto>
    @retrofit2.http.POST("brands") suspend fun createBrand(@retrofit2.http.Body body: JsonObject): List<BrandDto>
    @retrofit2.http.PATCH("brands/{id}") suspend fun updateBrand(@retrofit2.http.Path("id") id: String, @retrofit2.http.Body body: JsonObject): List<BrandDto>
}

interface AdminSuppliersApi {
    @retrofit2.http.GET("suppliers") suspend fun list(): List<SupplierDto>
    @retrofit2.http.POST("suppliers/add") suspend fun create(@retrofit2.http.Body body: JsonObject): List<SupplierDto>
    @retrofit2.http.PATCH("suppliers/update/{id}") suspend fun update(@retrofit2.http.Path("id") id: Int, @retrofit2.http.Body body: JsonObject): List<SupplierDto>
}

interface ProfileApi {
    @retrofit2.http.PATCH("me") suspend fun updateName(@retrofit2.http.Body body: JsonObject): JsonObject
}

@Singleton class AdminRepository @Inject constructor(
    private val settingsApi: AdminSettingsApi,
    private val staffApi: AdminStaffApi,
    private val businessApi: BusinessAdminApi,
    private val catalogApi: AdminCatalogApi,
    private val catalogReadApi: CatalogApi,
    private val suppliersApi: AdminSuppliersApi,
    private val profileApi: ProfileApi,
) {
    suspend fun shop(): ShopSettingsDto = settingsApi.shop()
    suspend fun updateShop(id: String, input: UpdateShopSettingsInput): ShopSettingsDto = settingsApi.updateShop(id, input.toJson())
    suspend fun updateName(name: String) { profileApi.updateName(NamedInput(name.trim()).toJson()) }

    suspend fun updateBusinessName(businessId: String, name: String): JsonObject =
        businessApi.update(businessId, NamedInput(name.trim()).toJson())
    suspend fun archiveBusiness(businessId: String): JsonObject = businessApi.archive(businessId)

    suspend fun staff(): List<StaffMemberDto> = staffApi.staff()
    suspend fun invitations(): List<StaffInvitationDto> = staffApi.invitations()
    suspend fun inviteStaff(email: String, role: String, resend: Boolean = false): InviteStaffResultDto =
        staffApi.invite(email, role, resend)
    suspend fun updateStaffRole(memberId: String, role: String): StaffMemberUpdateDto? =
        staffApi.updateRole(memberId, role)
    suspend fun removeStaffMember(memberId: String): StaffMemberUpdateDto? =
        staffApi.removeMember(memberId)
    suspend fun revokeInvitation(id: String): StaffInvitationDto = staffApi.revokeInvitation(id)
    suspend fun promoteOwner(userId: String) = staffApi.promoteOwner(userId)
    suspend fun transferOwnership(userId: String) = staffApi.transferOwnership(userId)

    suspend fun categories(): List<CategoryDto> = catalogReadApi.categories()
    suspend fun brands(): List<BrandDto> = catalogReadApi.brands()
    suspend fun createCategory(name: String): CategoryDto =
        catalogApi.createCategory(NamedInput(name).toJson()).firstOrNull()
            ?: throw IllegalStateException("The server did not return the created category.")
    suspend fun setCategoryActive(id: String, active: Boolean): CategoryDto =
        catalogApi.updateCategory(id, ActiveInput(active).toJson()).firstOrNull()
            ?: throw IllegalStateException("The server did not return the updated category.")
    suspend fun createBrand(name: String): BrandDto =
        catalogApi.createBrand(NamedInput(name).toJson()).firstOrNull()
            ?: throw IllegalStateException("The server did not return the created brand.")
    suspend fun setBrandActive(id: String, active: Boolean): BrandDto =
        catalogApi.updateBrand(id, ActiveInput(active).toJson()).firstOrNull()
            ?: throw IllegalStateException("The server did not return the updated brand.")

    suspend fun suppliers(): List<SupplierDto> = suppliersApi.list()
    suspend fun createSupplier(input: SupplierInput): SupplierDto =
        suppliersApi.create(input.toJson()).firstOrNull()
            ?: throw IllegalStateException("The server did not return the created supplier.")
    suspend fun updateSupplier(id: Int, input: SupplierInput): SupplierDto =
        suppliersApi.update(id, input.toJson()).firstOrNull()
            ?: throw IllegalStateException("The server did not return the updated supplier.")
}
