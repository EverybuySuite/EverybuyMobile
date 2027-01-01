package com.everybuy.mobile.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorsTest {
    @Test fun `sole owner deletion block maps to clear guidance`() {
        assertEquals(SOLE_OWNER_DELETE_GUIDANCE, accountDeletionError(403, "Transfer ownership before deleting this account."))
        assertEquals(SOLE_OWNER_DELETE_GUIDANCE, accountDeletionError(409, "You are the sole owner of an active business."))
        assertTrue(accountDeletionError(403, null).contains("only owner"))
        assertEquals("Try again later.", accountDeletionError(400, "Try again later."))
    }

    @Test fun `owner promotion and transfer cap errors map to guidance`() {
        assertEquals(OWNER_LIMIT_GUIDANCE, ownerPromotionError(409, "Owner limit reached."))
        assertEquals("Only a business owner can promote another owner.", ownerPromotionError(403, null))
        assertEquals(SELF_TRANSFER_GUIDANCE, ownershipTransferError(409, "Choose another owner.", isSelf = true))
        assertEquals(OWNER_LIMIT_GUIDANCE, ownershipTransferError(409, "Owner limit reached."))
        assertEquals("Only a business owner can transfer ownership.", ownershipTransferError(403, null))
        assertEquals("This team member is no longer in the business. Refresh the team.", ownershipTransferError(404, null))
    }

    @Test fun `team invite and member errors respect role matrix`() {
        assertEquals("Your role can’t invite an admin.", teamInviteError(403, "admin", "admin", null))
        assertEquals("Invitation emails are unavailable right now. Try again shortly.", teamInviteError(503, "owner", "staff", null))
        assertTrue(teamRoleChangeError(403, null).contains("role"))
        assertEquals("Admins cannot remove admin or owner members.", teamRemoveMemberError(403, "Admins cannot remove admin or owner members."))
        assertEquals("Only a business owner can close this business.", businessArchiveError(403, null))
    }
}
