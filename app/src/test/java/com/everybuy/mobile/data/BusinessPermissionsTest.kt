package com.everybuy.mobile.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessPermissionsTest {
    @Test fun `roles normalize to canonical lowercase strings only`() {
        assertEquals("owner", BusinessPermissions.normalizeRole(" owner "))
        assertEquals("staff", BusinessPermissions.normalizeRole("STAFF"))
        assertNull(BusinessPermissions.normalizeRole("owner,admin"))
        assertNull(BusinessPermissions.normalizeRole("supervisor"))
        assertEquals("Owner", BusinessPermissions.roleLabel("owner"))
        assertEquals("Manager", BusinessPermissions.roleLabel("manager"))
    }

    @Test fun `settings routes follow the contract role matrix`() {
        val staffRoutes = BusinessPermissions.visibleSettingsRoutes("staff")
        assertTrue("profile" in staffRoutes)
        assertTrue("security" in staffRoutes)
        assertTrue("appearance" in staffRoutes)
        assertTrue("updates" in staffRoutes)
        assertTrue("catalog" in staffRoutes)
        assertTrue("suppliers" in staffRoutes)
        assertFalse("shop" in staffRoutes)
        assertFalse("team" in staffRoutes)

        val managerRoutes = BusinessPermissions.visibleSettingsRoutes("manager")
        assertTrue("shop" in managerRoutes)
        assertTrue("team" in managerRoutes)
        assertTrue("catalog" in managerRoutes)
        assertFalse(BusinessPermissions.canManageSettings("manager"))
        assertFalse(BusinessPermissions.canManageTeam("manager"))

        val adminRoutes = BusinessPermissions.visibleSettingsRoutes("admin")
        assertTrue("shop" in adminRoutes)
        assertTrue("team" in adminRoutes)
        assertTrue(BusinessPermissions.canManageSettings("admin"))
        assertTrue(BusinessPermissions.canUpdateBusinessProfile("admin"))
        assertFalse(BusinessPermissions.canUpdateWeeklyReport("admin"))
        assertFalse(BusinessPermissions.canArchiveBusiness("admin"))

        val ownerRoutes = BusinessPermissions.visibleSettingsRoutes("owner")
        assertTrue("shop" in ownerRoutes)
        assertTrue("team" in ownerRoutes)
        assertTrue(BusinessPermissions.canArchiveBusiness("owner"))
        assertTrue(BusinessPermissions.canUpdateWeeklyReport("owner"))
    }

    @Test fun `invite and role choices are capped per actor role`() {
        assertEquals(listOf("admin", "manager", "staff"), BusinessPermissions.assignableRoles("owner"))
        assertEquals(listOf("manager", "staff"), BusinessPermissions.assignableRoles("admin"))
        assertTrue(BusinessPermissions.assignableRoles("manager").isEmpty())
        assertTrue(BusinessPermissions.assignableRoles("staff").isEmpty())
        assertTrue(BusinessPermissions.canInviteRole("admin", "staff"))
        assertFalse(BusinessPermissions.canInviteRole("admin", "admin"))
        assertFalse(BusinessPermissions.canInviteRole("owner", "owner"))
        assertTrue(BusinessPermissions.canChangeRole("admin", "staff", "manager"))
        assertFalse(BusinessPermissions.canChangeRole("admin", "admin", "staff"))
        assertFalse(BusinessPermissions.canChangeRole("admin", "staff", "admin"))
        assertFalse(BusinessPermissions.canChangeRole("owner", "staff", "manager", isSelf = true))
        assertTrue(BusinessPermissions.changeableRoles("owner", "admin").containsAll(listOf("manager", "staff")))
    }

    @Test fun `member removal and owner caps enforce two-owner limits`() {
        assertTrue(BusinessPermissions.canRemoveMember("owner", "admin"))
        assertFalse(BusinessPermissions.canRemoveMember("owner", "owner"))
        assertTrue(BusinessPermissions.canRemoveMember("admin", "staff"))
        assertFalse(BusinessPermissions.canRemoveMember("admin", "admin"))
        assertFalse(BusinessPermissions.canRemoveMember("manager", "staff"))
        assertFalse(BusinessPermissions.canRemoveMember("owner", "staff", isSelf = true))

        assertTrue(BusinessPermissions.canPromoteOwner("owner", "admin", ownerCount = 1))
        assertFalse(BusinessPermissions.canPromoteOwner("owner", "admin", ownerCount = 2))
        assertFalse(BusinessPermissions.canPromoteOwner("owner", "admin", targetOwnedBusinessCount = 2))
        assertFalse(BusinessPermissions.canPromoteOwner("admin", "staff", ownerCount = 1))
        assertFalse(BusinessPermissions.canPromoteOwner("owner", "admin", isSelf = true, ownerCount = 1))

        assertTrue(BusinessPermissions.canTransferOwnership("owner", "manager"))
        assertFalse(BusinessPermissions.canTransferOwnership("owner", "manager", isSelf = true))
        assertFalse(BusinessPermissions.canTransferOwnership("admin", "manager"))
    }
}
