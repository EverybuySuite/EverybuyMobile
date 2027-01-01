package com.everybuy.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everybuy.mobile.core.util.OWNER_LIMIT_GUIDANCE
import com.everybuy.mobile.core.util.serverMessage
import com.everybuy.mobile.core.util.ownerPromotionError
import com.everybuy.mobile.core.util.ownershipTransferError
import com.everybuy.mobile.core.util.teamInviteError
import com.everybuy.mobile.core.util.teamRemoveMemberError
import com.everybuy.mobile.core.util.teamRoleChangeError
import com.everybuy.mobile.data.AdminRepository
import com.everybuy.mobile.data.AuthSessionStore
import com.everybuy.mobile.data.BusinessPermissions
import com.everybuy.mobile.data.StaffInvitationDto
import com.everybuy.mobile.data.StaffMemberDto
import com.everybuy.mobile.data.StaffMemberUpdateDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface TeamState {
    data object Loading : TeamState
    data class Ready(
        val members: List<StaffMemberDto> = emptyList(),
        val invitations: List<StaffInvitationDto> = emptyList(),
        val busyStaffId: String? = null,
        val revokingId: String? = null,
        val resendingId: String? = null,
        val inviting: Boolean = false,
        val inviteSent: Boolean = false,
        val actionError: String? = null,
        val notice: String? = null,
        val requiresAccountRefresh: Boolean = false,
    ) : TeamState {
        val pendingInvites: List<StaffInvitationDto> get() = pendingInvitations(invitations)
        val ownerCount: Int get() = members.count { BusinessPermissions.normalizeRole(it.role) == BusinessPermissions.ROLE_OWNER }
    }
    data class Forbidden(val message: String) : TeamState
    data object SessionExpired : TeamState
    data class Failed(val message: String) : TeamState
}

@HiltViewModel class TeamViewModel @Inject constructor(
    private val repository: AdminRepository,
    private val sessionStore: AuthSessionStore,
) : ViewModel() {
    private val _state = MutableStateFlow<TeamState>(TeamState.Loading)
    val state = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    private fun actorRole(): String? =
        sessionStore.readAuthSnapshot()?.membership?.role?.let(BusinessPermissions::normalizeRole)
    private fun currentUserId(): String? = sessionStore.readAuthSnapshot()?.user?.id
    private fun isSelf(member: StaffMemberDto): Boolean = member.userId.isNotBlank() && member.userId == currentUserId()

    private fun roleOrder(role: String): Int = when (BusinessPermissions.normalizeRole(role)) {
        BusinessPermissions.ROLE_OWNER -> 0
        BusinessPermissions.ROLE_ADMIN -> 1
        BusinessPermissions.ROLE_MANAGER -> 2
        else -> 3
    }

    private fun sorted(members: List<StaffMemberDto>): List<StaffMemberDto> =
        members.sortedWith(compareBy<StaffMemberDto> { roleOrder(it.role) }.thenBy { (it.name.ifBlank { it.email }).lowercase() })

    fun refresh() = viewModelScope.launch {
        if (_state.value is TeamState.Ready) _refreshing.value = true else _state.value = TeamState.Loading
        try {
            val members = repository.staff()
            val invitations = try { repository.invitations() } catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> throw e
                    403, 404 -> emptyList()
                    else -> throw e
                }
            }
            _state.value = TeamState.Ready(
                members = sorted(members),
                invitations = invitations,
            )
        } catch (e: CancellationException) { throw e }
        catch (e: retrofit2.HttpException) {
            _state.value = when (e.code()) {
                401 -> TeamState.SessionExpired
                403 -> TeamState.Forbidden("You don’t have access to the team.")
                else -> TeamState.Failed("The team could not be loaded. Try again.")
            }
        }
        catch (_: java.io.IOException) { _state.value = TeamState.Failed("Couldn’t connect. Check your internet and retry.") }
        catch (_: Exception) { _state.value = TeamState.Failed("The team could not be loaded. Try again.") }
        finally { _refreshing.value = false }
    }

    fun setRole(member: StaffMemberDto, role: String) {
        val current = _state.value as? TeamState.Ready ?: return
        val canonical = BusinessPermissions.normalizeRole(role)
        if (!BusinessPermissions.canChangeRole(actorRole(), member.role, canonical, isSelf(member))) {
            _state.value = current.copy(actionError = "Your role can’t change this member’s role.", notice = null)
            return
        }
        if (current.busyStaffId != null || canonical == null) return
        _state.value = current.copy(busyStaffId = member.staffId, actionError = null, notice = null)
        viewModelScope.launch {
            val next = try {
                val updated = repository.updateStaffRole(member.staffId, canonical)
                if (updated == null) current.copy(busyStaffId = null, actionError = "The change was not returned. Refresh to check the team.")
                else {
                    val merged = member.copy(role = updated.role, active = updated.active)
                    current.copy(
                        busyStaffId = null,
                        members = sorted(current.members.map { if (it.staffId == member.staffId) merged else it }),
                        notice = "${merged.name.ifBlank { merged.email }} is now ${roleArticle(merged.role)}.",
                    )
                }
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) TeamState.SessionExpired
                else current.copy(busyStaffId = null, actionError = teamRoleChangeError(e.code(), e.serverMessageSafe()))
            }
            catch (_: java.io.IOException) { current.copy(busyStaffId = null, actionError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(busyStaffId = null, actionError = "The role could not be changed. Try again.") }
            _state.value = next
        }
    }

    fun removeMember(member: StaffMemberDto) {
        val current = _state.value as? TeamState.Ready ?: return
        if (!BusinessPermissions.canRemoveMember(actorRole(), member.role, isSelf(member))) {
            _state.value = current.copy(actionError = "Your role can’t remove this member.", notice = null)
            return
        }
        if (current.busyStaffId != null) return
        _state.value = current.copy(busyStaffId = member.staffId, actionError = null, notice = null)
        viewModelScope.launch {
            val next = try {
                repository.removeStaffMember(member.staffId)
                current.copy(
                    busyStaffId = null,
                    members = current.members.filterNot { it.staffId == member.staffId },
                    notice = "${member.name.ifBlank { member.email }} was removed from the business.",
                )
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) TeamState.SessionExpired
                else current.copy(busyStaffId = null, actionError = teamRemoveMemberError(e.code(), e.serverMessageSafe()))
            }
            catch (_: java.io.IOException) { current.copy(busyStaffId = null, actionError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(busyStaffId = null, actionError = "The member could not be removed. Try again.") }
            _state.value = next
        }
    }

    fun promoteOwner(member: StaffMemberDto) {
        val current = _state.value as? TeamState.Ready ?: return
        if (!BusinessPermissions.canPromoteOwner(actorRole(), member.role, isSelf(member), current.ownerCount)) {
            _state.value = current.copy(
                actionError = if (current.ownerCount >= BusinessPermissions.MAX_OWNERS_PER_BUSINESS) {
                    OWNER_LIMIT_GUIDANCE
                } else {
                    "Only a business owner can promote an admin to owner."
                },
                notice = null,
            )
            return
        }
        if (current.busyStaffId != null) return
        _state.value = current.copy(busyStaffId = member.staffId, actionError = null, notice = null)
        viewModelScope.launch {
            val next = try {
                repository.promoteOwner(member.userId)
                val promoted = member.copy(role = BusinessPermissions.ROLE_OWNER)
                current.copy(
                    busyStaffId = null,
                    members = sorted(current.members.map { if (it.staffId == member.staffId) promoted else it }),
                    notice = "${member.name.ifBlank { member.email }} is now an owner.",
                    requiresAccountRefresh = true,
                )
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) TeamState.SessionExpired
                else current.copy(busyStaffId = null, actionError = ownerPromotionError(e.code(), e.serverMessageSafe()))
            }
            catch (_: java.io.IOException) { current.copy(busyStaffId = null, actionError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(busyStaffId = null, actionError = "The member could not be promoted. Try again.") }
            _state.value = next
        }
    }

    fun transferOwnership(member: StaffMemberDto) {
        val current = _state.value as? TeamState.Ready ?: return
        val self = isSelf(member)
        if (!BusinessPermissions.canTransferOwnership(actorRole(), member.role, self)) {
            _state.value = current.copy(
                actionError = if (self) "Choose another team member to take ownership." else "Only a business owner can transfer ownership.",
                notice = null,
            )
            return
        }
        if (current.busyStaffId != null) return
        _state.value = current.copy(busyStaffId = member.staffId, actionError = null, notice = null)
        viewModelScope.launch {
            val next = try {
                repository.transferOwnership(member.userId)
                val oldOwner = current.members.firstOrNull { isSelf(it) && BusinessPermissions.normalizeRole(it.role) == BusinessPermissions.ROLE_OWNER }
                val updated = current.members.map { row ->
                    when {
                        row.staffId == member.staffId -> row.copy(role = BusinessPermissions.ROLE_OWNER)
                        oldOwner != null && row.staffId == oldOwner.staffId -> row.copy(role = BusinessPermissions.ROLE_ADMIN)
                        else -> row
                    }
                }
                current.copy(
                    busyStaffId = null,
                    members = sorted(updated),
                    notice = "Ownership transferred to ${member.name.ifBlank { member.email }}. You are now an admin.",
                    requiresAccountRefresh = true,
                )
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) TeamState.SessionExpired
                else current.copy(busyStaffId = null, actionError = ownershipTransferError(e.code(), e.serverMessageSafe(), self))
            }
            catch (_: java.io.IOException) { current.copy(busyStaffId = null, actionError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(busyStaffId = null, actionError = "Ownership could not be transferred. Try again.") }
            _state.value = next
        }
    }

    fun invite(email: String, role: String) {
        val current = _state.value as? TeamState.Ready ?: return
        val canonical = BusinessPermissions.normalizeRole(role)
        val validation = validateTeamInvite(email, canonical.orEmpty())
        if (validation != null) { _state.value = current.copy(actionError = validation, notice = null); return }
        if (!BusinessPermissions.canInviteRole(actorRole(), canonical)) {
            _state.value = current.copy(
                actionError = "Your role can’t invite ${roleArticle(canonical.orEmpty())}.",
                notice = null,
            )
            return
        }
        if (current.inviting) return
        _state.value = current.copy(inviting = true, inviteSent = false, actionError = null, notice = null)
        viewModelScope.launch {
            val next = try {
                repository.inviteStaff(email, canonical!!, resend = false)
                val invitations = try { repository.invitations() } catch (_: Exception) { current.invitations }
                current.copy(
                    inviting = false,
                    inviteSent = true,
                    invitations = invitations,
                    notice = "Invitation sent to ${email.trim()}.",
                )
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) TeamState.SessionExpired
                else current.copy(
                    inviting = false,
                    actionError = teamInviteError(e.code(), actorRole(), canonical, e.serverMessageSafe()),
                )
            }
            catch (_: java.io.IOException) { current.copy(inviting = false, actionError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(inviting = false, actionError = "The invitation could not be sent. Try again.") }
            _state.value = next
        }
    }

    fun resendInvitation(invitation: StaffInvitationDto) {
        val current = _state.value as? TeamState.Ready ?: return
        if (!BusinessPermissions.canInviteRole(actorRole(), invitation.role)) {
            _state.value = current.copy(actionError = "Your role can’t resend this invitation.", notice = null)
            return
        }
        if (current.resendingId != null) return
        _state.value = current.copy(resendingId = invitation.id, actionError = null, notice = null)
        viewModelScope.launch {
            val next = try {
                repository.inviteStaff(invitation.email, invitation.role, resend = true)
                val invitations = try { repository.invitations() } catch (_: Exception) { current.invitations }
                current.copy(
                    resendingId = null,
                    invitations = invitations,
                    notice = "Invitation resent to ${invitation.email}.",
                )
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) TeamState.SessionExpired
                else current.copy(
                    resendingId = null,
                    actionError = teamInviteError(e.code(), actorRole(), invitation.role, e.serverMessageSafe()),
                )
            }
            catch (_: java.io.IOException) { current.copy(resendingId = null, actionError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(resendingId = null, actionError = "The invitation could not be resent. Try again.") }
            _state.value = next
        }
    }

    fun revokeInvitation(invitation: StaffInvitationDto) {
        val current = _state.value as? TeamState.Ready ?: return
        if (!BusinessPermissions.canManageTeam(actorRole())) {
            _state.value = current.copy(actionError = "Your role can’t cancel invitations.", notice = null)
            return
        }
        if (current.revokingId != null) return
        _state.value = current.copy(revokingId = invitation.id, actionError = null, notice = null)
        viewModelScope.launch {
            val next = try {
                repository.revokeInvitation(invitation.id)
                current.copy(
                    revokingId = null,
                    invitations = current.invitations.filterNot { it.id == invitation.id },
                    notice = "Invitation for ${invitation.email} canceled.",
                )
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) TeamState.SessionExpired
                else current.copy(
                    revokingId = null,
                    actionError = e.serverMessageSafe() ?: "The invitation could not be canceled. Try again.",
                )
            }
            catch (_: java.io.IOException) { current.copy(revokingId = null, actionError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(revokingId = null, actionError = "The invitation could not be canceled. Try again.") }
            _state.value = next
        }
    }

    fun clearFeedback() = updateReady { it.copy(actionError = null, notice = null, inviteSent = false) }

    fun accountRefreshed() = updateReady { it.copy(requiresAccountRefresh = false) }

    private fun roleArticle(role: String): String = when (BusinessPermissions.normalizeRole(role)) {
        BusinessPermissions.ROLE_OWNER -> "an owner"
        BusinessPermissions.ROLE_ADMIN -> "an admin"
        BusinessPermissions.ROLE_MANAGER -> "a manager"
        else -> "a staff member"
    }

    private fun retrofit2.HttpException.serverMessageSafe(): String? = serverMessage()

    private fun updateReady(transform: (TeamState.Ready) -> TeamState.Ready) {
        val current = _state.value as? TeamState.Ready ?: return
        _state.value = transform(current)
    }
}
