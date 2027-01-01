package com.everybuy.mobile.data

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminRepositoryTest {
    @Test fun `shop update sends only the editable fields and omits weekly report by default`() = runTest {
        val settings = FakeSettingsApi()
        val repository = repository(settings = settings)

        repository.updateShop(
            "s1",
            UpdateShopSettingsInput(name = " Everybuy ", address = null, phone = "0803", currency = "NGN", timezone = "Africa/Lagos", receiptFooter = null),
        )

        assertEquals("s1", settings.updatedId)
        val body = settings.body!!
        assertEquals(" Everybuy ", body["name"]?.jsonPrimitive?.content)
        assertEquals("0803", body["phone"]?.jsonPrimitive?.content)
        assertEquals("NGN", body["currency"]?.jsonPrimitive?.content)
        assertEquals("Africa/Lagos", body["timezone"]?.jsonPrimitive?.content)
        assertEquals("null", body["address"]?.jsonPrimitive?.content)
        assertEquals("null", body["receiptFooter"]?.jsonPrimitive?.content)
        assertNull(body["weeklyReportEnabled"])

        repository.updateShop(
            "s1",
            UpdateShopSettingsInput(name = "Everybuy", address = null, phone = null, currency = "NGN", timezone = "Africa/Lagos", receiptFooter = null, weeklyReportEnabled = false),
        )
        assertEquals("false", settings.body!!["weeklyReportEnabled"]?.jsonPrimitive?.content)
    }

    @Test fun `team writes use canonical organization roles and explicit resend`() = runTest {
        val staff = FakeStaffApi()
        val repository = repository(staff = staff)

        repository.inviteStaff("ada@example.com", "manager", resend = true)
        assertEquals("ada@example.com", staff.inviteEmail)
        assertEquals("manager", staff.inviteRole)
        assertEquals(true, staff.inviteResend)

        repository.updateStaffRole("m1", "staff")
        assertEquals("m1", staff.updatedId)
        assertEquals("staff", staff.updatedRole)

        repository.removeStaffMember("m1")
        assertEquals("m1", staff.removedId)

        repository.revokeInvitation("i1")
        assertEquals("i1", staff.revokedId)

        repository.promoteOwner("u1")
        repository.transferOwnership("u2")
        assertEquals("u1", staff.promotedUserId)
        assertEquals("u2", staff.transferredUserId)
    }

    @Test fun `business profile and archive send the explicit business id`() = runTest {
        val business = FakeBusinessApi()
        val repository = repository(business = business)

        repository.updateBusinessName("b1", " New Shop ")
        repository.archiveBusiness("b1")

        assertEquals("b1", business.updatedId)
        assertEquals("New Shop", business.updateBody!!["name"]?.jsonPrimitive?.content)
        assertEquals("b1", business.archivedId)
    }

    @Test fun `catalog writes send the expected body`() = runTest {
        val catalog = FakeCatalogApi()
        val repository = repository(catalog = catalog)

        repository.createCategory("Baby care")
        repository.setCategoryActive("c1", false)
        repository.createBrand("Molfix")
        repository.setBrandActive("b1", false)

        assertEquals("Baby care", catalog.categoryBody!!["name"]?.jsonPrimitive?.content)
        assertEquals("false", catalog.categoryUpdate!!["active"]?.jsonPrimitive?.content)
        assertEquals("Molfix", catalog.brandBody!!["name"]?.jsonPrimitive?.content)
        assertEquals("false", catalog.brandUpdate!!["active"]?.jsonPrimitive?.content)
        assertEquals("c1", catalog.updatedCategoryId)
        assertEquals("b1", catalog.updatedBrandId)
    }

    @Test fun `supplier create and update use the backend routes`() = runTest {
        val suppliers = FakeSuppliersApi()
        val repository = repository(suppliers = suppliers)

        repository.createSupplier(SupplierInput(name = "Ada", phone = null))
        assertEquals("Ada", suppliers.createBody!!["name"]?.jsonPrimitive?.content)
        assertNull(suppliers.createBody!!["phone"])

        repository.updateSupplier(4, SupplierInput(name = "Ada", phone = "0803", active = false))
        assertEquals(4, suppliers.updatedId)
        assertEquals("0803", suppliers.updateBody!!["phone"]?.jsonPrimitive?.content)
        assertEquals("false", suppliers.updateBody!!["active"]?.jsonPrimitive?.content)
    }

    @Test fun `profile rename sends only the name and accepts an object response`() = runTest {
        val profile = FakeProfileApi()
        repository(profile = profile).updateName("Ada Obi")
        assertEquals("Ada Obi", profile.body!!["name"]?.jsonPrimitive?.content)
    }

    @Test fun `backend mutation shapes decode with canonical roles`() {
        val parser = Json { ignoreUnknownKeys = true; explicitNulls = false }

        val categories = parser.decodeFromString<List<CategoryDto>>("""[{"id":"c1","name":"Baby care","active":true}]""")
        val brands = parser.decodeFromString<List<BrandDto>>("""[{"id":"b1","name":"Molfix","active":true}]""")
        val suppliers = parser.decodeFromString<List<SupplierDto>>("""[{"id":4,"name":"Ada","phone":null,"active":true}]""")
        val staff = parser.decodeFromString<StaffMemberUpdateDto>("""{"id":"st1","userId":"u1","role":"owner","active":true}""")
        val profile = parser.decodeFromString<JsonObject>("""{"userId":"u1","name":"Ada Obi"}""")
        val shop = parser.decodeFromString<ShopSettingsDto>("""{"id":"s1","name":"Everybuy","address":null,"phone":null,"currency":"NGN","timezone":"Africa/Lagos","weeklyReportEnabled":false,"receiptFooter":null}""")

        assertEquals("c1", categories.single().id)
        assertEquals("b1", brands.single().id)
        assertEquals(4, suppliers.single().id)
        assertEquals("st1", staff.staffId)
        assertEquals("owner", staff.role)
        assertEquals("Ada Obi", profile["name"]?.jsonPrimitive?.content)
        assertEquals(false, shop.weeklyReportEnabled)
    }

    private fun repository(
        settings: FakeSettingsApi = FakeSettingsApi(),
        staff: FakeStaffApi = FakeStaffApi(),
        business: FakeBusinessApi = FakeBusinessApi(),
        catalog: FakeCatalogApi = FakeCatalogApi(),
        suppliers: FakeSuppliersApi = FakeSuppliersApi(),
        profile: FakeProfileApi = FakeProfileApi(),
    ) = AdminRepository(settings, staff, business, catalog, FakeCatalogReadApi(), suppliers, profile)

    private class FakeSettingsApi : AdminSettingsApi {
        var updatedId: String? = null
        var body: JsonObject? = null
        override suspend fun shop() = ShopSettingsDto(id = "s1", name = "Everybuy", currency = "NGN", timezone = "Africa/Lagos")
        override suspend fun updateShop(id: String, body: JsonObject): ShopSettingsDto {
            updatedId = id
            this.body = body
            return ShopSettingsDto(id = id, name = "Everybuy", currency = "NGN", timezone = "Africa/Lagos")
        }
    }

    private class FakeStaffApi : AdminStaffApi {
        var updatedId: String? = null
        var updatedRole: String? = null
        var removedId: String? = null
        var inviteEmail: String? = null
        var inviteRole: String? = null
        var inviteResend: Boolean? = null
        var revokedId: String? = null
        var promotedUserId: String? = null
        var transferredUserId: String? = null

        override suspend fun staff() = listOf(StaffMemberDto(staffId = "m1", userId = "u1", name = "Ada", email = "ada@example.com", role = "owner"))
        override suspend fun invitations() = emptyList<StaffInvitationDto>()
        override suspend fun invite(email: String, role: String, resend: Boolean): InviteStaffResultDto {
            inviteEmail = email
            inviteRole = role
            inviteResend = resend
            return InviteStaffResultDto(email = email, role = role)
        }
        override suspend fun updateRole(memberId: String, role: String): StaffMemberUpdateDto {
            updatedId = memberId
            updatedRole = role
            return StaffMemberUpdateDto(staffId = memberId, userId = "u1", role = role, active = true)
        }
        override suspend fun removeMember(memberId: String): StaffMemberUpdateDto {
            removedId = memberId
            return StaffMemberUpdateDto(staffId = memberId, active = false)
        }
        override suspend fun revokeInvitation(id: String): StaffInvitationDto {
            revokedId = id
            return StaffInvitationDto(id = id, status = "canceled")
        }
        override suspend fun promoteOwner(userId: String) { promotedUserId = userId }
        override suspend fun transferOwnership(userId: String) { transferredUserId = userId }
    }

    private class FakeBusinessApi : BusinessAdminApi {
        var updatedId: String? = null
        var updateBody: JsonObject? = null
        var archivedId: String? = null
        override suspend fun update(businessId: String, body: JsonObject): JsonObject {
            updatedId = businessId
            updateBody = body
            return body
        }
        override suspend fun archive(businessId: String): JsonObject {
            archivedId = businessId
            return JsonObject(emptyMap())
        }
        override suspend fun promoteOwner(businessId: String, userId: String) = JsonObject(emptyMap())
        override suspend fun transferOwnership(businessId: String, userId: String) = JsonObject(emptyMap())
    }

    private class FakeCatalogReadApi : CatalogApi {
        override suspend fun categories() = listOf(CategoryDto(id = "c1", name = "Baby care"))
        override suspend fun brands() = listOf(BrandDto(id = "b1", name = "Molfix"))
    }

    private class FakeCatalogApi : AdminCatalogApi {
        var categoryBody: JsonObject? = null
        var categoryUpdate: JsonObject? = null
        var brandBody: JsonObject? = null
        var brandUpdate: JsonObject? = null
        var updatedCategoryId: String? = null
        var updatedBrandId: String? = null

        override suspend fun createCategory(body: JsonObject): List<CategoryDto> {
            categoryBody = body
            return listOf(CategoryDto(id = "c1", name = "Baby care"))
        }
        override suspend fun updateCategory(id: String, body: JsonObject): List<CategoryDto> {
            updatedCategoryId = id
            categoryUpdate = body
            return listOf(CategoryDto(id = id, name = "Baby care", active = false))
        }
        override suspend fun createBrand(body: JsonObject): List<BrandDto> {
            brandBody = body
            return listOf(BrandDto(id = "b1", name = "Molfix"))
        }
        override suspend fun updateBrand(id: String, body: JsonObject): List<BrandDto> {
            updatedBrandId = id
            brandUpdate = body
            return listOf(BrandDto(id = id, name = "Molfix", active = false))
        }
    }

    private class FakeSuppliersApi : AdminSuppliersApi {
        var createBody: JsonObject? = null
        var updateBody: JsonObject? = null
        var updatedId: Int? = null
        override suspend fun list() = emptyList<SupplierDto>()
        override suspend fun create(body: JsonObject): List<SupplierDto> {
            createBody = body
            return listOf(SupplierDto(id = 4, name = "Ada"))
        }
        override suspend fun update(id: Int, body: JsonObject): List<SupplierDto> {
            updatedId = id
            updateBody = body
            return listOf(SupplierDto(id = id, name = "Ada"))
        }
    }

    private class FakeProfileApi : ProfileApi {
        var body: JsonObject? = null
        override suspend fun updateName(body: JsonObject): JsonObject {
            this.body = body
            return body
        }
    }
}
