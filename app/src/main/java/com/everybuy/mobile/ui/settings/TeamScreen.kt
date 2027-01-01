package com.everybuy.mobile.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import com.everybuy.mobile.ui.components.ConnectedButtonGroup
import com.everybuy.mobile.ui.components.EverybuyNestedScreen
import com.everybuy.mobile.ui.components.SkeletonListPane
import com.everybuy.mobile.ui.components.GlassAlertDialog as AlertDialog
import com.everybuy.mobile.ui.components.GlassModalBottomSheet
import com.everybuy.mobile.ui.components.SheetHeader
import com.everybuy.mobile.ui.components.SheetSelectRow
import com.everybuy.mobile.ui.components.ReportShellRefreshing
import com.everybuy.mobile.ui.components.RefreshOnResume
import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import kotlinx.coroutines.launch
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.everybuy.mobile.ui.components.ExpressiveLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.everybuy.mobile.core.util.formatLagosDate
import com.everybuy.mobile.data.BusinessPermissions
import com.everybuy.mobile.data.StaffInvitationDto
import com.everybuy.mobile.data.StaffMemberDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TeamScreen(
    currentUserId: String,
    currentRole: String,
    onSessionExpired: () -> Unit,
    onRefreshAccount: () -> Unit,
    viewModel: TeamViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val refreshing by viewModel.refreshing.collectAsState()
    var showInvite by rememberSaveable { mutableStateOf(false) }
    var roleTarget by remember { mutableStateOf<StaffMemberDto?>(null) }
    var removeTarget by remember { mutableStateOf<StaffMemberDto?>(null) }
    var promoteTarget by remember { mutableStateOf<StaffMemberDto?>(null) }
    var transferTarget by remember { mutableStateOf<StaffMemberDto?>(null) }
    var cancelTarget by remember { mutableStateOf<StaffInvitationDto?>(null) }

    val actorRole = BusinessPermissions.normalizeRole(currentRole)
    val canManageTeam = BusinessPermissions.canManageTeam(actorRole)
    val assignableRoles = remember(actorRole) { BusinessPermissions.assignableRoles(actorRole) }

    RefreshOnResume { viewModel.refresh() }
    ReportShellRefreshing(refreshing)
    LaunchedEffect(state) { if (state is TeamState.SessionExpired) onSessionExpired() }
    val ready = state as? TeamState.Ready
    LaunchedEffect(ready?.inviteSent) { if (ready?.inviteSent == true) showInvite = false }
    LaunchedEffect(ready?.requiresAccountRefresh) {
        if (ready?.requiresAccountRefresh == true) {
            onRefreshAccount()
            viewModel.accountRefreshed()
        }
    }

    EverybuyNestedScreen(
        subtitle = "Roles, access and invitations",
        actions = { IconButton(onClick = { viewModel.refresh() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh team") } },
        floatingActionButton = {
            if (ready != null && canManageTeam && assignableRoles.isNotEmpty()) {
                Button(onClick = { viewModel.clearFeedback(); showInvite = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text("Invite member")
                }
            }
        },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            when (val current = state) {
                TeamState.Loading -> SkeletonListPane(
                    showSearch = false,
                    showChips = false,
                    showSectionHeader = true,
                    rows = 5,
                )
                TeamState.SessionExpired -> Text("Your session has expired.", Modifier.padding(24.dp))
                is TeamState.Forbidden -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(current.message, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Ask an owner or admin to review the team.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
                is TeamState.Failed -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(current.message, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { viewModel.refresh() }) { Text("Retry") }
                }
                is TeamState.Ready -> TeamContent(
                    state = current,
                    actorRole = actorRole,
                    currentUserId = currentUserId,
                    canManageTeam = canManageTeam,
                    onInvite = { viewModel.clearFeedback(); showInvite = true },
                    onRole = { roleTarget = it },
                    onRemove = { removeTarget = it },
                    onPromote = { promoteTarget = it },
                    onTransfer = { transferTarget = it },
                    onResend = { viewModel.resendInvitation(it) },
                    onCancel = { cancelTarget = it },
                    onDismissFeedback = { viewModel.clearFeedback() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (showInvite && ready != null) {
        InviteDialog(
            inviting = ready.inviting,
            roles = assignableRoles,
            error = ready.actionError,
            onDismiss = { if (!ready.inviting) { showInvite = false; viewModel.clearFeedback() } },
            onConfirm = { email, role -> viewModel.invite(email, role) },
        )
    }
    roleTarget?.let { member ->
        val options = BusinessPermissions.changeableRoles(actorRole, member.role, isSelf(member.userId, currentUserId))
        ChoiceDialog(
            title = "Role for ${member.name.ifBlank { member.email }}",
            message = roleHelpText(),
            options = options,
            current = BusinessPermissions.normalizeRole(member.role).orEmpty(),
            onDismiss = { roleTarget = null },
            onSelect = { role -> roleTarget = null; viewModel.setRole(member, role) },
        )
    }
    removeTarget?.let { member ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove ${member.name.ifBlank { member.email }}?") },
            text = { Text("They will lose access to this business immediately. Their historical records stay in place.") },
            confirmButton = {
                Button(
                    onClick = { removeTarget = null; viewModel.removeMember(member) },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Cancel") } },
        )
    }
    promoteTarget?.let { member ->
        AlertDialog(
            onDismissRequest = { promoteTarget = null },
            title = { Text("Make ${member.name.ifBlank { member.email }} an owner?") },
            text = { Text("Owners can manage the business, transfer ownership and close the business. A business can have at most 2 owners.") },
            confirmButton = { Button(onClick = { promoteTarget = null; viewModel.promoteOwner(member) }) { Text("Make owner") } },
            dismissButton = { TextButton(onClick = { promoteTarget = null }) { Text("Cancel") } },
        )
    }
    transferTarget?.let { member ->
        AlertDialog(
            onDismissRequest = { transferTarget = null },
            title = { Text("Transfer ownership?") },
            text = { Text("${member.name.ifBlank { member.email }} becomes the owner of this business and you become an admin. This takes effect immediately.") },
            confirmButton = {
                Button(
                    onClick = { transferTarget = null; viewModel.transferOwnership(member) },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text("Transfer ownership") }
            },
            dismissButton = { TextButton(onClick = { transferTarget = null }) { Text("Cancel") } },
        )
    }
    cancelTarget?.let { invitation ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel invitation?") },
            text = { Text("The invitation sent to ${invitation.email} will stop working.") },
            confirmButton = { Button(onClick = { cancelTarget = null; viewModel.revokeInvitation(invitation) }) { Text("Cancel invitation") } },
            dismissButton = { TextButton(onClick = { cancelTarget = null; viewModel.clearFeedback() }) { Text("Keep it") } },
        )
    }
}

private fun isSelf(userId: String, currentUserId: String): Boolean = userId.isNotBlank() && userId == currentUserId

private fun roleHelpText(): String =
    "Owners manage settings, team and business closure. Admins manage staff, settings and reports. " +
        "Managers handle day-to-day operations and team read access. Staff use frontline workflows."

@Composable private fun TeamContent(
    state: TeamState.Ready,
    actorRole: String?,
    currentUserId: String,
    canManageTeam: Boolean,
    onInvite: () -> Unit,
    onRole: (StaffMemberDto) -> Unit,
    onRemove: (StaffMemberDto) -> Unit,
    onPromote: (StaffMemberDto) -> Unit,
    onTransfer: (StaffMemberDto) -> Unit,
    onResend: (StaffInvitationDto) -> Unit,
    onCancel: (StaffInvitationDto) -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "${state.members.size} member${if (state.members.size == 1) "" else "s"} · ${state.ownerCount} of ${BusinessPermissions.MAX_OWNERS_PER_BUSINESS} owners",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (!canManageTeam) {
                item {
                    Text("Your role can view the team but can’t change members or invitations.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.notice != null) item { FeedbackCard(state.notice, false, onDismissFeedback) }
            if (state.actionError != null) item { FeedbackCard(state.actionError, true, onDismissFeedback) }
            if (state.members.isEmpty()) {
                item {
                    SectionCard(title = "No business members yet", subtitle = "Invite a team member to get started.") {
                        if (canManageTeam) TextButton(onClick = onInvite) { Text("Invite member") }
                    }
                }
            } else {
                items(state.members, key = { it.staffId }) { member ->
                    val self = isSelf(member.userId, currentUserId)
                    val normalized = BusinessPermissions.normalizeRole(member.role)
                    val changeable = BusinessPermissions.changeableRoles(actorRole, member.role, self)
                    val canRemove = BusinessPermissions.canRemoveMember(actorRole, member.role, self)
                    val ownerEligible = !self &&
                        BusinessPermissions.normalizeRole(actorRole) == BusinessPermissions.ROLE_OWNER &&
                        normalized == BusinessPermissions.ROLE_ADMIN &&
                        member.userId.isNotBlank()
                    val capReached = state.ownerCount >= BusinessPermissions.MAX_OWNERS_PER_BUSINESS
                    val canTransfer = BusinessPermissions.canTransferOwnership(actorRole, member.role, self)
                    MemberCard(
                        member = member,
                        isSelf = self,
                        busy = state.busyStaffId == member.staffId,
                        canChangeRole = changeable.isNotEmpty(),
                        canRemove = canRemove,
                        showPromote = ownerEligible,
                        promoteEnabled = ownerEligible && !capReached,
                        promoteCapReached = ownerEligible && capReached,
                        canTransfer = canTransfer,
                        onRole = { onRole(member) },
                        onRemove = { onRemove(member) },
                        onPromote = { onPromote(member) },
                        onTransfer = { onTransfer(member) },
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Pending invitations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Expire after 24 hours", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.pendingInvites.isEmpty()) {
                item { Text("No pending invitations.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(state.pendingInvites, key = { it.id }) { invitation ->
                    InvitationCard(
                        invitation = invitation,
                        resending = state.resendingId == invitation.id,
                        cancelling = state.revokingId == invitation.id,
                        canResend = canManageTeam && BusinessPermissions.canInviteRole(actorRole, invitation.role),
                        canCancel = canManageTeam,
                        onResend = { onResend(invitation) },
                        onCancel = { onCancel(invitation) },
                    )
                }
            }
            item { Text("", modifier = Modifier.padding(bottom = 12.dp)) }
        }
    }
}

@Composable private fun MemberCard(
    member: StaffMemberDto,
    isSelf: Boolean,
    busy: Boolean,
    canChangeRole: Boolean,
    canRemove: Boolean,
    showPromote: Boolean,
    promoteEnabled: Boolean,
    promoteCapReached: Boolean,
    canTransfer: Boolean,
    onRole: () -> Unit,
    onRemove: () -> Unit,
    onPromote: () -> Unit,
    onTransfer: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        member.name.ifBlank { member.email } + if (isSelf) " · You" else "",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(member.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(member.active)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RolePill(member.role)
                if (member.createdAt.isNotBlank()) Text("Joined ${formatLagosDate(member.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (promoteCapReached) {
                Text("This business already has 2 owners. Remove or change an owner before promoting another admin.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!isSelf && (canChangeRole || canRemove || showPromote || canTransfer)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                    if (canChangeRole) TextButton(onClick = onRole, enabled = !busy) { Text(if (busy) "Saving…" else "Change role") }
                    if (showPromote) TextButton(onClick = onPromote, enabled = !busy && promoteEnabled) { Text("Make owner") }
                    if (canTransfer) TextButton(onClick = onTransfer, enabled = !busy) { Text("Transfer ownership") }
                    if (canRemove) TextButton(onClick = onRemove, enabled = !busy) { Text("Remove") }
                }
            } else if (isSelf) {
                Text("You cannot change your own role here. Ask another owner to update it.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable private fun RolePill(role: String) {
    val normalized = BusinessPermissions.normalizeRole(role)
    val emphasize = normalized == BusinessPermissions.ROLE_OWNER || normalized == BusinessPermissions.ROLE_ADMIN
    Surface(
        color = if (emphasize) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (emphasize) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(BusinessPermissions.roleLabel(role), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@Composable private fun InvitationCard(
    invitation: StaffInvitationDto,
    resending: Boolean,
    cancelling: Boolean,
    canResend: Boolean,
    canCancel: Boolean,
    onResend: () -> Unit,
    onCancel: () -> Unit,
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(invitation.name.ifBlank { invitation.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(invitation.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RolePill(invitation.role)
            }
            if (invitation.expiresAt.isNotBlank()) Text("Expires ${formatLagosDate(invitation.expiresAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (canResend || canCancel) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canResend) TextButton(onClick = onResend, enabled = !resending && !cancelling) { Text(if (resending) "Resending…" else "Resend") }
                    if (canCancel) TextButton(onClick = onCancel, enabled = !resending && !cancelling) { Text(if (cancelling) "Canceling…" else "Cancel invitation") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun ChoiceDialog(
    title: String,
    message: String,
    options: List<String>,
    current: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = androidx.compose.material3.rememberBottomSheetState(
        initialValue = androidx.compose.material3.SheetValue.Hidden,
    )
    GlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(
                max = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } * 0.7f,
            ),
        ) {
            SheetHeader(title, onClose = {
                scope.launch {
                    sheetState.hide()
                    onDismiss()
                }
            })
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            options.forEachIndexed { index, option ->
                SheetSelectRow(
                    label = BusinessPermissions.roleLabel(option),
                    sublabel = if (option == current) "Current role" else null,
                    selected = option == current,
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSelect(option)
                        }
                    },
                )
                if (index < options.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable private fun InviteDialog(
    inviting: Boolean,
    roles: List<String>,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable(roles) { mutableStateOf(roles.lastOrNull() ?: BusinessPermissions.ROLE_STAFF) }
    val labels = roles.associateWith { BusinessPermissions.roleLabel(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invite team member") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Emails a one-time link that expires after 24 hours. They must verify their email before accepting.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(email, { email = it.trim() }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Email") }, singleLine = true)
                if (roles.isNotEmpty()) {
                    Text("Role", style = MaterialTheme.typography.titleSmall)
                    ConnectedButtonGroup(
                        options = roles,
                        selected = role,
                        onSelect = { role = it },
                        label = { labels.getValue(it) },
                    )
                    Text(roleHelpText(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(email, role) }, enabled = !inviting && email.isNotBlank() && roles.isNotEmpty()) {
                if (inviting) ExpressiveLoadingIndicator(Modifier.padding(2.dp)) else Text("Send invite")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !inviting) { Text("Cancel") } },
    )
}
