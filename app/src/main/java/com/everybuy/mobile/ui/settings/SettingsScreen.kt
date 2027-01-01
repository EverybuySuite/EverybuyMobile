package com.everybuy.mobile.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.everybuy.mobile.R
import com.everybuy.mobile.core.util.SOLE_OWNER_DELETE_GUIDANCE
import com.everybuy.mobile.data.AccountSessionDto
import com.everybuy.mobile.data.BusinessPermissions
import com.everybuy.mobile.data.ShopSettingsDto
import com.everybuy.mobile.data.UpdateShopSettingsInput
import com.everybuy.mobile.ui.auth.AppFont
import com.everybuy.mobile.ui.auth.AppTheme
import com.everybuy.mobile.ui.auth.SecurePasswordField
import com.everybuy.mobile.ui.components.ConnectedButtonGroup
import com.everybuy.mobile.ui.components.ErrorPane
import com.everybuy.mobile.ui.components.EverybuyScreen
import com.everybuy.mobile.ui.components.ExpressiveSearchField
import com.everybuy.mobile.ui.components.RefreshOnResume
import com.everybuy.mobile.ui.components.SkeletonCardBlock
import com.everybuy.mobile.ui.components.SkeletonGroup
import com.everybuy.mobile.ui.components.SkeletonSectionHeader
import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import com.everybuy.mobile.ui.components.listBottomPadding
import com.everybuy.mobile.updater.UpdateChannel
import com.everybuy.mobile.updater.UpdaterUiState

private data class SettingsDestination(
    val route: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
)

private val SettingsDestinations = listOf(
    SettingsDestination("profile", "Profile", "Account details, edit & sign out", "name email role edit sign out logout", Icons.Rounded.Person),
    SettingsDestination("security", "Account security", "Password, two-factor, passkeys and sessions", "security password two factor 2fa passkey sessions devices delete account", Icons.Rounded.Security),
    SettingsDestination("appearance", "Appearance", "Theme and font preferences", "theme system light dark amoled font poppins", Icons.Rounded.Palette),
    SettingsDestination("updates", "App updates", "Version, channel and release notes", "installed version update channel stable dev release notes check updates", Icons.Rounded.SystemUpdate),
    SettingsDestination("shop", "Business & shop", "Business profile, receipts and closure", "business shop name address phone currency timezone receipt footer close archive", Icons.Rounded.Storefront),
    SettingsDestination("team", "Team", "Roles, access and pending invitations", "roles access invitations", Icons.Rounded.Group),
    SettingsDestination("catalog", "Categories & brands", "Organise products used in inventory", "categories brands products inventory", Icons.Rounded.Category),
    SettingsDestination("suppliers", "Suppliers", "Contacts used when receiving stock", "supplier contacts receiving stock", Icons.Rounded.LocalShipping),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    userName: String,
    userEmail: String,
    role: String,
    businessName: String,
    theme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    materialColors: Boolean,
    onMaterialColorsChange: (Boolean) -> Unit,
    font: AppFont,
    onFontChange: (AppFont) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenTeam: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onSignOut: () -> Unit,
    onSessionExpired: () -> Unit,
    onBusinessClosed: () -> Unit,
    destination: String = "hub",
    updateState: UpdaterUiState? = null,
    onUpdateChannelChange: (UpdateChannel) -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onViewUpdate: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val chooseBusiness = com.everybuy.mobile.ui.auth.LocalChooseBusiness.current
    val state by viewModel.state.collectAsState()
    val refreshing by viewModel.refreshing.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable(userName) { mutableStateOf(userName) }
    var displayBusinessName by rememberSaveable(businessName) { mutableStateOf(businessName) }
    var pendingName by remember { mutableStateOf<String?>(null) }
    var pendingBusinessName by remember { mutableStateOf<String?>(null) }
    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    var showBusinessDialog by rememberSaveable { mutableStateOf(false) }
    var showShopDialog by rememberSaveable { mutableStateOf(false) }
    var showCloseDialog by rememberSaveable { mutableStateOf(false) }
    var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var twoFactorDialog by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    RefreshOnResume { viewModel.refresh() }
    LaunchedEffect(state) { if (state is SettingsState.SessionExpired) onSessionExpired() }
    val ready = state as? SettingsState.Ready
    LaunchedEffect(ready?.profileSaved) {
        if (ready?.profileSaved == true) { pendingName?.let { displayName = it }; pendingName = null; showNameDialog = false }
    }
    LaunchedEffect(ready?.businessSaved) {
        if (ready?.businessSaved == true) { pendingBusinessName?.let { displayBusinessName = it }; pendingBusinessName = null; showBusinessDialog = false }
    }
    LaunchedEffect(ready?.shopSaved) { if (ready?.shopSaved == true) showShopDialog = false }
    LaunchedEffect(ready?.businessClosed) { if (ready?.businessClosed == true) onBusinessClosed() }
    LaunchedEffect(ready?.accountDeleted) { if (ready?.accountDeleted == true) onSignOut() }
    val themeLabels = AppTheme.entries.map { option -> when (option) {
        AppTheme.SYSTEM -> stringResource(R.string.theme_system)
        AppTheme.LIGHT -> stringResource(R.string.theme_light)
        AppTheme.DARK -> stringResource(R.string.theme_dark)
    } }

    val canManageShop = BusinessPermissions.canManageSettings(role)
    val canEditBusiness = BusinessPermissions.canUpdateBusinessProfile(role)
    val canEditWeeklyReport = BusinessPermissions.canUpdateWeeklyReport(role)
    val canArchiveBusiness = BusinessPermissions.canArchiveBusiness(role)
    val roleLabel = BusinessPermissions.roleLabel(role)
    val visibleRoutes = remember(role) { BusinessPermissions.visibleSettingsRoutes(role) }
    val allDestinations = remember(visibleRoutes) { SettingsDestinations.filter { it.route in visibleRoutes } }
    val filtered = remember(query, allDestinations) {
        if (query.isBlank()) allDestinations else allDestinations.filter { "${it.title} ${it.subtitle} ${it.keywords}".contains(query.trim(), ignoreCase = true) }
    }
    EverybuyScreen(isRefreshing = refreshing) { padding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().fillMaxHeight().widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + listBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(if (destination == "hub") 6.dp else 12.dp),
            ) {
                if (destination == "hub") {
                    item {
                        FilledTonalButton(onClick = chooseBusiness, modifier = Modifier.fillMaxWidth()) {
                            Text("Switch or create business")
                        }
                    }
                    item {
                        ExpressiveSearchField(value = query, onValueChange = { query = it }, placeholder = "Search settings", modifier = Modifier.padding(top = 4.dp))
                    }
                    if (filtered.isEmpty()) item {
                        Text("No settings found", modifier = Modifier.fillMaxWidth().padding(vertical = 30.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    } else items(filtered, key = { it.route }) { row ->
                        val index = filtered.indexOf(row)
                        SettingsHubRow(row, index == 0, index == filtered.lastIndex, onClick = {
                            when (row.route) {
                                "profile" -> onOpenProfile(); "security" -> onOpenSecurity(); "appearance" -> onOpenAppearance()
                                "updates" -> onOpenUpdates(); "shop" -> onOpenShop(); "team" -> onOpenTeam()
                                "catalog" -> onOpenCatalog(); "suppliers" -> onOpenSuppliers()
                            }
                        })
                    }
                } else when (destination) {
                    "profile" -> {
                        item { SectionSurface {
                            SettingsCardHeader(icon = Icons.Rounded.Person, title = "Account details")
                            HorizontalDivider()
                            LabeledValue(stringResource(R.string.settings_name), displayName.ifBlank { "—" })
                            LabeledValue(stringResource(R.string.settings_email), userEmail)
                            LabeledValue(stringResource(R.string.settings_role), roleLabel)
                            LabeledValue("Business", displayBusinessName.ifBlank { "—" })
                            FilledTonalButton(onClick = { viewModel.clearProfileFeedback(); showNameDialog = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_edit_name)) }
                            Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.action_sign_out))
                            }
                            Text(stringResource(R.string.settings_sign_out_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } }
                        if (ready?.profileSaved == true) item { FeedbackCard("Your name was updated.", false, { viewModel.clearProfileFeedback() }) }
                        if (ready?.profileError != null) item { FeedbackCard(ready.profileError, true, { viewModel.clearProfileFeedback() }) }
                    }
                    "security" -> when (val current = state) {
                        SettingsState.Loading -> {
                            item { SkeletonGroup(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { SkeletonSectionHeader(); SkeletonCardBlock(lines = 4) } } }
                            items(3, key = { "settings-security-skeleton-$it" }) { SkeletonCardBlock(lines = 3) }
                        }
                        SettingsState.SessionExpired -> item { ErrorPane(stringResource(R.string.session_expired), null) }
                        is SettingsState.Ready -> {
                            if (current.securityNotice != null) item { FeedbackCard(current.securityNotice, false, { viewModel.clearSecurityFeedback() }) }
                            if (current.securityError != null) item { FeedbackCard(current.securityError, true, { viewModel.clearSecurityFeedback() }) }
                            if (current.accountError != null) item { FeedbackCard(current.accountError, true, { viewModel.clearSecurityFeedback() }) }
                            item { SectionSurface {
                                SettingsCardHeader(icon = Icons.Rounded.Lock, title = "Password", supporting = "Change your account password. Other sessions are signed out after a change.")
                                FilledTonalButton(onClick = { viewModel.clearSecurityFeedback(); showPasswordDialog = true }, enabled = !current.securityBusy, modifier = Modifier.fillMaxWidth()) { Text("Change password") }
                            } }
                            item { SectionSurface {
                                SettingsCardHeader(
                                    icon = Icons.Rounded.Security,
                                    title = "Two-factor authentication",
                                    supporting = when (current.twoFactorEnabled) {
                                        true -> "Email codes are on for every sign-in."
                                        false -> "Add an email code step when signing in."
                                        null -> "Sign in again to refresh two-factor status."
                                    },
                                )
                                FilledTonalButton(
                                    onClick = { viewModel.clearSecurityFeedback(); twoFactorDialog = if (current.twoFactorEnabled == true) "disable" else "enable" },
                                    enabled = !current.securityBusy,
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(if (current.twoFactorEnabled == true) "Turn off two-factor" else "Turn on two-factor") }
                                Text("Managing authentication methods is restricted to active business owners.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } }
                            item { SectionSurface {
                                SettingsCardHeader(icon = Icons.Rounded.Security, title = "Passkeys", supporting = "Passkeys already registered on this account.")
                                Text("Adding a new passkey needs native device registration, which is not available in this build yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (current.passkeysRestricted) {
                                    Text("Passkey details are available to active business owners only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else if (current.passkeys.isEmpty()) {
                                    Text("No passkeys are registered.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else current.passkeys.forEach { passkey ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(passkey.name?.takeIf { it.isNotBlank() } ?: "Passkey", style = MaterialTheme.typography.titleSmall)
                                            if (passkey.createdAt.isNotBlank()) Text(passkey.createdAt.take(10), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = { viewModel.removePasskey(passkey.id) }, enabled = !current.securityBusy) { Text("Remove") }
                                    }
                                }
                            } }
                            item { SectionSurface {
                                SettingsCardHeader(
                                    icon = Icons.Rounded.Devices,
                                    title = "Active sessions",
                                    supporting = "Signed-in devices for this account.",
                                    action = { TextButton(onClick = viewModel::revokeOtherSessions, enabled = !current.securityBusy) { Text("Sign out others") } },
                                )
                                if (current.sessionsError != null) {
                                    Text(current.sessionsError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                } else if (current.sessions.isEmpty()) {
                                    Text("Sessions could not be listed yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else current.sessions.forEach { session ->
                                    SessionRow(session, busy = current.securityBusy, onRevoke = { viewModel.revokeSession(session.token) })
                                }
                            } }
                            item { SectionSurface {
                                SettingsCardHeader(icon = Icons.Rounded.Delete, title = "Delete account", supporting = "This permanently removes your personal account.")
                                Text("If you are the only owner of an active business, add another owner or transfer ownership first.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(
                                    onClick = { viewModel.clearSecurityFeedback(); showDeleteDialog = true },
                                    enabled = !current.deletingAccount,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                                ) { Text("Delete my account") }
                            } }
                        }
                    }
                    "appearance" -> item { SectionSurface {
                        SettingsCardHeader(icon = Icons.Rounded.Palette, title = "Appearance", supporting = stringResource(R.string.settings_theme_body))
                        Text(stringResource(R.string.settings_theme_mode), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.settings_theme_mode_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ConnectedButtonGroup(options = AppTheme.entries.toList(), selected = theme, onSelect = onThemeChange, label = { themeLabels[it.ordinal] })
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    stringResource(R.string.settings_material_colors),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    stringResource(R.string.settings_material_colors_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = materialColors, onCheckedChange = onMaterialColorsChange)
                        }
                        HorizontalDivider()
                        SettingsCardHeader(
                            icon = Icons.Rounded.TextFields,
                            title = stringResource(R.string.settings_use_system_font),
                            supporting = stringResource(R.string.settings_use_system_font_body),
                            action = {
                                Switch(
                                    checked = font == AppFont.SYSTEM,
                                    onCheckedChange = { useSystem ->
                                        onFontChange(if (useSystem) AppFont.SYSTEM else AppFont.POPPINS)
                                    },
                                )
                            },
                        )
                    } }
                    "updates" -> if (updateState != null) item { AppUpdatesCard(state = updateState, onChannelSelect = onUpdateChannelChange, onCheckNow = onCheckForUpdates, onViewUpdate = onViewUpdate) } else item { Text("Update information is unavailable.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    "shop" -> {
                        when (val current = state) {
                            SettingsState.Loading -> {
                                item { SkeletonGroup(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { SkeletonSectionHeader(); SkeletonCardBlock(lines = 4) } } }
                                items(3, key = { "settings-detail-skeleton-$it" }) { SkeletonCardBlock(lines = 3) }
                            }
                            SettingsState.SessionExpired -> item { ErrorPane(stringResource(R.string.session_expired), null) }
                            is SettingsState.Ready -> {
                                if (current.shopSaved) item { FeedbackCard("Shop details saved.", false, { viewModel.clearShopFeedback() }) }
                                if (current.businessSaved) item { FeedbackCard("Business profile saved.", false, { viewModel.clearBusinessFeedback() }) }
                                if (current.businessError != null) item { FeedbackCard(current.businessError, true, { viewModel.clearBusinessFeedback() }) }
                                current.shopError?.let { error -> item { FeedbackCard(error, true, { viewModel.clearShopFeedback() }) } }
                                current.closeError?.let { error -> item { FeedbackCard(error, true, { viewModel.clearCloseFeedback() }) } }
                                item { SectionSurface {
                                    SettingsCardHeader(
                                        icon = Icons.Rounded.Storefront,
                                        title = "Business profile",
                                        supporting = "Shown when switching businesses and across reports.",
                                    )
                                    LabeledValue("Business name", displayBusinessName.ifBlank { "—" })
                                    if (canEditBusiness) {
                                        FilledTonalButton(onClick = { viewModel.clearBusinessFeedback(); showBusinessDialog = true }, enabled = !current.savingBusiness, modifier = Modifier.fillMaxWidth()) { Text("Edit business name") }
                                    } else {
                                        Text("Only an owner or admin can update the business profile.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } }
                                item { SectionSurface {
                                    SettingsCardHeader(
                                        icon = Icons.Rounded.Storefront,
                                        title = "Shop information",
                                        supporting = "Shown on receipts and operational reports.",
                                    )
                                    if (current.shopForbidden) {
                                        Text("You don’t have permission to view shop details.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (current.shopMissing) Text("Shop details aren’t available yet. Ask an owner to add them in Everybuy on the web.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    current.shop?.let { shop ->
                                        listOf(
                                            "Shop name" to shopValue(shop.name),
                                            "Address" to shopValue(shop.address),
                                            "Phone" to shopValue(shop.phone),
                                            "Currency" to shopValue(shop.currency),
                                            "Timezone" to shopValue(shop.timezone),
                                            "Weekly owner summaries" to if (shop.weeklyReportEnabled) "On" else "Off",
                                            "Receipt footer" to shopValue(shop.receiptFooter),
                                        ).forEach { (label, value) -> LabeledValue(label, value) }
                                        if (canManageShop) FilledTonalButton(onClick = { viewModel.clearShopFeedback(); showShopDialog = true }, enabled = !current.savingShop, modifier = Modifier.fillMaxWidth()) { Text("Edit shop details") }
                                    }
                                    if (!canManageShop) Text("Only an owner or admin can change the shop details.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } }
                                if (canArchiveBusiness) item { SectionSurface {
                                    SettingsCardHeader(icon = Icons.Rounded.Delete, title = "Close business", supporting = "Archiving removes this business from active use. Its records are retained.")
                                    Button(
                                        onClick = { viewModel.clearCloseFeedback(); showCloseDialog = true },
                                        enabled = !current.closingBusiness,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                                    ) { Text("Close this business") }
                                } }
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
    if (showNameDialog && ready != null) NameDialog(currentName = displayName, saving = ready.savingProfile, error = ready.profileError,
        onDismiss = { if (!ready.savingProfile) { showNameDialog = false; viewModel.clearProfileFeedback() } },
        onConfirm = { name -> pendingName = name.trim(); viewModel.updateName(name) })
    if (showBusinessDialog && ready != null) BusinessNameDialog(currentName = displayBusinessName, saving = ready.savingBusiness, error = ready.businessError,
        onDismiss = { if (!ready.savingBusiness) { showBusinessDialog = false; viewModel.clearBusinessFeedback() } },
        onConfirm = { name -> pendingBusinessName = name.trim(); viewModel.updateBusinessName(name) })
    val shop = ready?.shop
    if (showShopDialog && shop != null) ShopDialog(shop = shop, includeWeeklyReport = canEditWeeklyReport, saving = ready.savingShop, error = ready.shopError,
        onDismiss = { if (!ready.savingShop) { showShopDialog = false; viewModel.clearShopFeedback() } },
        onConfirm = { input -> viewModel.saveShop(shop.id, input) })
    if (showCloseDialog && ready != null) AlertDialog(
        onDismissRequest = { if (!ready.closingBusiness) showCloseDialog = false },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Close ${displayBusinessName.ifBlank { "this business" }}?") },
        text = { Text("The business will be archived and removed from active switching. This can’t be undone from the app.") },
        confirmButton = {
            Button(
                onClick = { showCloseDialog = false; viewModel.closeBusiness() },
                enabled = !ready.closingBusiness,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text("Close business") }
        },
        dismissButton = { TextButton(onClick = { showCloseDialog = false }, enabled = !ready.closingBusiness) { Text("Cancel") } },
    )
    if (showPasswordDialog && ready != null) PasswordChangeDialog(
        saving = ready.securityBusy,
        onDismiss = { if (!ready.securityBusy) showPasswordDialog = false },
        onConfirm = { current, next, confirm -> showPasswordDialog = false; viewModel.changePassword(current, next, confirm) },
    )
    twoFactorDialog?.let { action ->
        if (ready != null) TwoFactorDialog(
            enable = action == "enable",
            saving = ready.securityBusy,
            onDismiss = { if (!ready.securityBusy) twoFactorDialog = null },
            onConfirm = { password ->
                twoFactorDialog = null
                if (action == "enable") viewModel.enableTwoFactor(password) else viewModel.disableTwoFactor(password)
            },
        )
    }
    if (showDeleteDialog && ready != null) DeleteAccountDialog(
        saving = ready.deletingAccount,
        onDismiss = { if (!ready.deletingAccount) showDeleteDialog = false },
        onConfirm = { password -> showDeleteDialog = false; viewModel.deleteAccount(password) },
    )
}

@Composable
private fun SessionRow(session: AccountSessionDto, busy: Boolean, onRevoke: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(session.userAgent?.takeIf { it.isNotBlank() } ?: "Signed-in device", style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val detail = listOfNotNull(
                session.ipAddress?.takeIf { it.isNotBlank() },
                session.expiresAt.takeIf { it.isNotBlank() }?.let { "Expires ${it.take(10)}" },
            ).joinToString(" · ")
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onRevoke, enabled = !busy && session.token.isNotBlank()) { Text("Sign out") }
    }
}

@Composable
private fun SectionSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
private fun SettingsHubRow(item: SettingsDestination, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val top = if (first) 25.dp else 12.dp
    val bottom = if (last) 25.dp else 12.dp
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
    Surface(
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(shape).clickable(onClick = onClick),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) { Icon(item.icon, contentDescription = null, modifier = Modifier.padding(11.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NameDialog(currentName: String, saving: Boolean, error: String?, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.settings_name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= PROFILE_NAME_MAX) name = it },
                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text(stringResource(R.string.settings_name)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                )
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = !saving && name.isNotBlank()) {
                if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text("Save name")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BusinessNameDialog(currentName: String, saving: Boolean, error: String?, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Business name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= SHOP_NAME_MAX) name = it },
                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                    label = { Text("Business name") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                )
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = !saving && name.isNotBlank()) {
                if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text("Save business")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShopDialog(
    shop: ShopSettingsDto,
    includeWeeklyReport: Boolean,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (UpdateShopSettingsInput) -> Unit,
) {
    var name by remember(shop.id) { mutableStateOf(shop.name) }
    var address by remember(shop.id) { mutableStateOf(shop.address.orEmpty()) }
    var phone by remember(shop.id) { mutableStateOf(shop.phone.orEmpty()) }
    var currency by remember(shop.id) { mutableStateOf(shop.currency) }
    var timezone by remember(shop.id) { mutableStateOf(shop.timezone) }
    var receiptFooter by remember(shop.id) { mutableStateOf(shop.receiptFooter.orEmpty()) }
    var weeklyReport by remember(shop.id) { mutableStateOf(shop.weeklyReportEnabled) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Edit shop details") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { if (it.length <= SHOP_NAME_MAX) name = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Shop name") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Address") }, minLines = 2, maxLines = 3, shape = MaterialTheme.shapes.large)
                OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Phone") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(currency, { currency = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Currency code") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(timezone, { timezone = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Timezone") }, singleLine = true, shape = MaterialTheme.shapes.large)
                OutlinedTextField(receiptFooter, { receiptFooter = it }, Modifier.fillMaxWidth().keyboardScrollIntoView(), label = { Text("Receipt footer") }, minLines = 2, maxLines = 4, shape = MaterialTheme.shapes.large)
                if (includeWeeklyReport) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Weekly owner summaries", style = MaterialTheme.typography.titleSmall)
                            Text("Only owners can change this. Turning it off affects every owner.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = weeklyReport, onCheckedChange = { weeklyReport = it })
                    }
                }
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        UpdateShopSettingsInput(
                            name = name,
                            address = address.trim().ifEmpty { null },
                            phone = phone.trim().ifEmpty { null },
                            currency = currency,
                            timezone = timezone,
                            receiptFooter = receiptFooter.trim().ifEmpty { null },
                            weeklyReportEnabled = weeklyReport.takeIf { includeWeeklyReport },
                        ),
                    )
                },
                enabled = !saving && name.isNotBlank() && currency.isNotBlank(),
            ) {
                if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text("Save shop")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@Composable
private fun PasswordField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    SecurePasswordField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth().keyboardScrollIntoView(),
        shape = MaterialTheme.shapes.large,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PasswordChangeDialog(saving: Boolean, onDismiss: () -> Unit, onConfirm: (String, String, String) -> Unit) {
    var current by rememberSaveable { mutableStateOf("") }
    var next by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Change password") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Use 12 to 128 characters. Other sessions will be signed out.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PasswordField(current, { current = it }, "Current password")
                PasswordField(next, { next = it }, "New password")
                PasswordField(confirmation, { confirmation = it }, "Confirm new password")
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(current, next, confirmation) }, enabled = !saving && current.isNotBlank() && next.isNotBlank()) {
                if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text("Change password")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TwoFactorDialog(enable: Boolean, saving: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var password by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(if (enable) "Turn on two-factor" else "Turn off two-factor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (enable) "Everybuy will email a 6-digit code when you sign in. Confirm your password to continue."
                    else "Email codes will stop being required at sign-in. Confirm your password to continue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PasswordField(password, { password = it }, "Password")
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(password) }, enabled = !saving && password.isNotBlank()) {
                if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text(if (enable) "Turn on" else "Turn off")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeleteAccountDialog(saving: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var password by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Delete your account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("This permanently removes your account and signs you out on every device. It cannot be undone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(SOLE_OWNER_DELETE_GUIDANCE, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PasswordField(password, { password = it }, "Password")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = !saving && password.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { if (saving) LoadingIndicator(modifier = Modifier.padding(2.dp)) else Text("Delete account") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } },
    )
}
