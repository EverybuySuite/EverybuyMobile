package com.everybuy.mobile.data

/**
 * Centralized copy of the backend business permission matrix from the frozen
 * API contract. The backend remains the security boundary; this only keeps UI
 * visibility and action affordances consistent with the selected membership.
 */
object BusinessPermissions {
    const val ROLE_OWNER = "owner"
    const val ROLE_ADMIN = "admin"
    const val ROLE_MANAGER = "manager"
    const val ROLE_STAFF = "staff"

    const val MAX_OWNERS_PER_BUSINESS = 2
    const val MAX_OWNED_BUSINESSES = 2

    val allRoles: List<String> = listOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER, ROLE_STAFF)

    /** Canonical roles are trimmed, case-sensitive lowercase in the API contract. */
    fun normalizeRole(role: String?): String? =
        role?.trim()?.lowercase()?.takeIf { it in allRoles }

    fun roleLabel(role: String?): String = when (normalizeRole(role)) {
        ROLE_OWNER -> "Owner"
        ROLE_ADMIN -> "Admin"
        ROLE_MANAGER -> "Manager"
        ROLE_STAFF -> "Staff"
        else -> "Staff"
    }

    fun canReadSettings(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canManageSettings(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN)

    fun canUpdateBusinessProfile(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN)

    fun canUpdateWeeklyReport(role: String?): Boolean = normalizeRole(role) == ROLE_OWNER

    fun canArchiveBusiness(role: String?): Boolean = normalizeRole(role) == ROLE_OWNER

    fun canReadTeam(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canManageTeam(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN)

    fun canInviteRole(actorRole: String?, targetRole: String?): Boolean {
        val target = normalizeRole(targetRole) ?: return false
        return target in assignableRoles(actorRole)
    }

    fun assignableRoles(actorRole: String?): List<String> = when (normalizeRole(actorRole)) {
        ROLE_OWNER -> listOf(ROLE_ADMIN, ROLE_MANAGER, ROLE_STAFF)
        ROLE_ADMIN -> listOf(ROLE_MANAGER, ROLE_STAFF)
        else -> emptyList()
    }

    fun canChangeRole(actorRole: String?, targetCurrentRole: String?, newRole: String?, isSelf: Boolean = false): Boolean {
        if (isSelf) return false
        val target = normalizeRole(targetCurrentRole) ?: return false
        val next = normalizeRole(newRole) ?: return false
        if (target == ROLE_OWNER || next == ROLE_OWNER || target == next) return false
        return when (normalizeRole(actorRole)) {
            ROLE_OWNER -> target in setOf(ROLE_ADMIN, ROLE_MANAGER, ROLE_STAFF) &&
                next in setOf(ROLE_ADMIN, ROLE_MANAGER, ROLE_STAFF)
            ROLE_ADMIN -> target in setOf(ROLE_MANAGER, ROLE_STAFF) &&
                next in setOf(ROLE_MANAGER, ROLE_STAFF)
            else -> false
        }
    }

    fun changeableRoles(actorRole: String?, targetCurrentRole: String?, isSelf: Boolean = false): List<String> {
        val target = normalizeRole(targetCurrentRole) ?: return emptyList()
        return allRoles.filter { role ->
            role != target && canChangeRole(actorRole, target, role, isSelf)
        }
    }

    fun canRemoveMember(actorRole: String?, targetRole: String?, isSelf: Boolean = false): Boolean {
        if (isSelf) return false
        val target = normalizeRole(targetRole) ?: return false
        if (target == ROLE_OWNER) return false
        return when (normalizeRole(actorRole)) {
            ROLE_OWNER -> true
            ROLE_ADMIN -> target in setOf(ROLE_MANAGER, ROLE_STAFF)
            else -> false
        }
    }

    fun canPromoteOwner(
        actorRole: String?,
        targetRole: String?,
        isSelf: Boolean = false,
        ownerCount: Int = 0,
        targetOwnedBusinessCount: Int? = null,
    ): Boolean =
        !isSelf &&
            normalizeRole(actorRole) == ROLE_OWNER &&
            normalizeRole(targetRole) == ROLE_ADMIN &&
            ownerCount < MAX_OWNERS_PER_BUSINESS &&
            (targetOwnedBusinessCount == null || targetOwnedBusinessCount < MAX_OWNED_BUSINESSES)

    fun canTransferOwnership(actorRole: String?, targetRole: String?, isSelf: Boolean = false): Boolean =
        !isSelf &&
            normalizeRole(actorRole) == ROLE_OWNER &&
            normalizeRole(targetRole) != null

    fun canReadCatalog(role: String?): Boolean = normalizeRole(role) != null

    fun canManageCatalog(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canDeleteCatalog(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN)

    fun canManageProducts(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canDeleteProducts(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN)

    fun canManageStock(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canCountStockTake(role: String?): Boolean = normalizeRole(role) != null

    fun canFinalizeStockTake(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canViewProfit(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN)

    fun canViewReports(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canViewAudit(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canManageExpenses(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN, ROLE_MANAGER)

    fun canRepairSaleCosts(role: String?): Boolean =
        normalizeRole(role) in setOf(ROLE_OWNER, ROLE_ADMIN)

    /** Routes available in Settings for the selected business membership. */
    fun visibleSettingsRoutes(role: String?): Set<String> = buildSet {
        // Account and device preferences are always global.
        add("profile")
        add("security")
        add("appearance")
        add("updates")
        if (canReadSettings(role)) add("shop")
        if (canReadTeam(role)) add("team")
        if (canReadCatalog(role)) {
            add("catalog")
            add("suppliers")
        }
    }
}
