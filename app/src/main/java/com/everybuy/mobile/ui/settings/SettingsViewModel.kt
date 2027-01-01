package com.everybuy.mobile.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everybuy.mobile.core.util.accountDeletionError
import com.everybuy.mobile.core.util.businessArchiveError
import com.everybuy.mobile.core.util.serverMessage
import com.everybuy.mobile.data.AccountSessionDto
import com.everybuy.mobile.data.AdminRepository
import com.everybuy.mobile.data.AuthRepository
import com.everybuy.mobile.data.AuthSessionStore
import com.everybuy.mobile.data.BusinessPermissions
import com.everybuy.mobile.data.PasskeyDto
import com.everybuy.mobile.data.ShopSettingsDto
import com.everybuy.mobile.data.UpdateShopSettingsInput
import com.everybuy.mobile.ui.auth.validateNewPassword
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SettingsState {
    data object Loading : SettingsState
    data class Ready(
        val shop: ShopSettingsDto? = null,
        val shopMissing: Boolean = false,
        val shopForbidden: Boolean = false,
        val savingShop: Boolean = false,
        val shopError: String? = null,
        val shopSaved: Boolean = false,
        val savingProfile: Boolean = false,
        val profileError: String? = null,
        val profileSaved: Boolean = false,
        val sessions: List<AccountSessionDto> = emptyList(),
        val sessionsError: String? = null,
        val passkeys: List<PasskeyDto> = emptyList(),
        val passkeysRestricted: Boolean = false,
        val securityBusy: Boolean = false,
        val securityError: String? = null,
        val securityNotice: String? = null,
        val twoFactorEnabled: Boolean? = null,
        val deletingAccount: Boolean = false,
        val accountError: String? = null,
        val accountDeleted: Boolean = false,
        val savingBusiness: Boolean = false,
        val businessError: String? = null,
        val businessSaved: Boolean = false,
        val closingBusiness: Boolean = false,
        val closeError: String? = null,
        val businessClosed: Boolean = false,
    ) : SettingsState
    data object SessionExpired : SettingsState
}

@HiltViewModel class SettingsViewModel @Inject constructor(
    private val repository: AdminRepository,
    private val authRepository: AuthRepository,
    private val sessionStore: AuthSessionStore,
) : ViewModel() {
    private val _state = MutableStateFlow<SettingsState>(SettingsState.Loading)
    val state = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing = _refreshing.asStateFlow()

    private fun role(): String? = sessionStore.readAuthSnapshot()?.membership?.role?.let(BusinessPermissions::normalizeRole)
    private fun businessId(): String? = sessionStore.readAuthSnapshot()?.activeBusinessId

    fun refresh() = viewModelScope.launch {
        val previous = _state.value as? SettingsState.Ready
        if (previous != null) _refreshing.value = true else _state.value = SettingsState.Loading
        try {
            var shop: ShopSettingsDto? = null
            var shopMissing = false
            var shopForbidden = false
            var shopError: String? = null
            if (BusinessPermissions.canReadSettings(role())) {
                try {
                    shop = repository.shop()
                } catch (e: CancellationException) { throw e }
                catch (e: retrofit2.HttpException) {
                    when (e.code()) {
                        401 -> { _state.value = SettingsState.SessionExpired; return@launch }
                        403 -> shopForbidden = true
                        404 -> shopMissing = true
                        else -> shopError = e.serverMessage() ?: "Shop details could not be loaded. Try again."
                    }
                }
                catch (_: java.io.IOException) { shopError = "Couldn’t connect. Check your internet and retry." }
                catch (_: Exception) { shopError = "Shop details could not be loaded. Try again." }
            }

            var sessions = previous?.sessions.orEmpty()
            var sessionsError: String? = null
            try {
                sessions = authRepository.sessions()
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) { _state.value = SettingsState.SessionExpired; return@launch }
                sessionsError = "Sessions could not be refreshed."
            }
            catch (_: java.io.IOException) { sessionsError = "Couldn’t refresh sessions. Check your internet." }
            catch (_: Exception) { sessionsError = "Sessions could not be refreshed." }

            var passkeys = previous?.passkeys.orEmpty()
            var passkeysRestricted = false
            try {
                passkeys = authRepository.passkeys()
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> { _state.value = SettingsState.SessionExpired; return@launch }
                    403 -> passkeysRestricted = true
                    404 -> passkeys = emptyList()
                    else -> passkeysRestricted = passkeysRestricted
                }
            }
            catch (_: java.io.IOException) { /* keep the last loaded passkey list */ }
            catch (_: Exception) { /* keep the last loaded passkey list */ }

            _state.value = SettingsState.Ready(
                shop = shop,
                shopMissing = shopMissing,
                shopForbidden = shopForbidden,
                shopError = shopError,
                sessions = sessions,
                sessionsError = sessionsError,
                passkeys = passkeys,
                passkeysRestricted = passkeysRestricted,
                twoFactorEnabled = previous?.twoFactorEnabled
                    ?: sessionStore.readAuthSnapshot()?.user?.twoFactorEnabled,
            )
        } finally {
            _refreshing.value = false
        }
    }

    fun saveShop(id: String, input: UpdateShopSettingsInput) {
        val current = _state.value as? SettingsState.Ready ?: return
        val validation = validateShopSettings(input.name, input.currency)
        if (validation != null) { _state.value = current.copy(shopError = validation, shopSaved = false); return }
        if (current.savingShop) return
        _state.value = current.copy(savingShop = true, shopError = null, shopSaved = false)
        viewModelScope.launch {
            val next = try {
                val includeWeekly = BusinessPermissions.canUpdateWeeklyReport(role())
                val normalized = input.copy(
                    name = input.name.trim(),
                    currency = input.currency.trim(),
                    weeklyReportEnabled = input.weeklyReportEnabled.takeIf { includeWeekly },
                )
                val updated = repository.updateShop(id, normalized)
                SettingsState.Ready(shop = updated, shopSaved = true)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    403 -> current.copy(
                        savingShop = false,
                        shopError = e.serverMessage() ?: "You don’t have permission to change these shop details.",
                    )
                    else -> current.copy(
                        savingShop = false,
                        shopError = e.serverMessage() ?: "The shop details could not be saved. Try again.",
                    )
                }
            }
            catch (_: java.io.IOException) { current.copy(savingShop = false, shopError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(savingShop = false, shopError = "The shop details could not be saved. Try again.") }
            _state.value = next
        }
    }

    fun updateName(name: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        val validation = validateProfileName(name)
        if (validation != null) { _state.value = current.copy(profileError = validation, profileSaved = false); return }
        if (current.savingProfile) return
        _state.value = current.copy(savingProfile = true, profileError = null, profileSaved = false)
        viewModelScope.launch {
            val next = try {
                repository.updateName(name.trim())
                current.copy(savingProfile = false, profileSaved = true)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    else -> current.copy(savingProfile = false, profileError = e.serverMessage() ?: "Your name could not be saved. Try again.")
                }
            }
            catch (_: java.io.IOException) { current.copy(savingProfile = false, profileError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(savingProfile = false, profileError = "Your name could not be saved. Try again.") }
            _state.value = next
        }
    }

    fun updateBusinessName(name: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        val id = businessId() ?: return
        val validation = validateBusinessName(name)
        if (validation != null) { _state.value = current.copy(businessError = validation, businessSaved = false); return }
        if (current.savingBusiness) return
        _state.value = current.copy(savingBusiness = true, businessError = null, businessSaved = false)
        viewModelScope.launch {
            val next = try {
                repository.updateBusinessName(id, name)
                current.copy(savingBusiness = false, businessSaved = true)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    403 -> current.copy(savingBusiness = false, businessError = "Only an owner or admin can update the business profile.")
                    else -> current.copy(savingBusiness = false, businessError = e.serverMessage() ?: "The business name could not be saved. Try again.")
                }
            }
            catch (_: java.io.IOException) { current.copy(savingBusiness = false, businessError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(savingBusiness = false, businessError = "The business name could not be saved. Try again.") }
            _state.value = next
        }
    }

    fun closeBusiness() {
        val current = _state.value as? SettingsState.Ready ?: return
        val id = businessId() ?: return
        if (current.closingBusiness) return
        _state.value = current.copy(closingBusiness = true, closeError = null, businessClosed = false)
        viewModelScope.launch {
            val next = try {
                repository.archiveBusiness(id)
                current.copy(closingBusiness = false, businessClosed = true)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    else -> current.copy(closingBusiness = false, closeError = businessArchiveError(e.code(), e.serverMessage()))
                }
            }
            catch (_: java.io.IOException) { current.copy(closingBusiness = false, closeError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(closingBusiness = false, closeError = "The business could not be closed. Try again.") }
            _state.value = next
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmation: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        val validation = when {
            currentPassword.isEmpty() -> "Enter your current password."
            else -> validateNewPassword(newPassword, confirmation)
        }
        if (validation != null) { _state.value = current.copy(securityError = validation, securityNotice = null); return }
        if (current.securityBusy) return
        _state.value = current.copy(securityBusy = true, securityError = null, securityNotice = null)
        viewModelScope.launch {
            val next = try {
                authRepository.changePassword(currentPassword, newPassword)
                val sessions = runCatching { authRepository.sessions() }.getOrDefault(current.sessions)
                current.copy(securityBusy = false, securityNotice = "Password changed. Other sessions were signed out.", sessions = sessions)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    429 -> current.copy(securityBusy = false, securityError = "Too many attempts. Wait a moment and try again.")
                    else -> current.copy(
                        securityBusy = false,
                        securityError = e.serverMessage() ?: "Check your current password and try again.",
                    )
                }
            }
            catch (_: java.io.IOException) { current.copy(securityBusy = false, securityError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(securityBusy = false, securityError = "Your password could not be changed. Try again.") }
            _state.value = next
        }
    }

    fun revokeOtherSessions() {
        val current = _state.value as? SettingsState.Ready ?: return
        if (current.securityBusy) return
        _state.value = current.copy(securityBusy = true, securityError = null, securityNotice = null)
        viewModelScope.launch {
            val next = try {
                authRepository.revokeOtherSessions()
                val sessions = runCatching { authRepository.sessions() }.getOrDefault(current.sessions)
                current.copy(securityBusy = false, securityNotice = "Other sessions were signed out.", sessions = sessions)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) SettingsState.SessionExpired
                else current.copy(securityBusy = false, securityError = e.serverMessage() ?: "Other sessions could not be signed out. Try again.")
            }
            catch (_: java.io.IOException) { current.copy(securityBusy = false, securityError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(securityBusy = false, securityError = "Other sessions could not be signed out. Try again.") }
            _state.value = next
        }
    }

    fun revokeSession(token: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        if (token.isBlank() || current.securityBusy) return
        _state.value = current.copy(securityBusy = true, securityError = null, securityNotice = null)
        viewModelScope.launch {
            val next = try {
                authRepository.revokeSession(token)
                val sessions = runCatching { authRepository.sessions() }.getOrDefault(current.sessions)
                current.copy(securityBusy = false, securityNotice = "Session signed out.", sessions = sessions)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) SettingsState.SessionExpired
                else current.copy(securityBusy = false, securityError = e.serverMessage() ?: "The session could not be signed out. Try again.")
            }
            catch (_: java.io.IOException) { current.copy(securityBusy = false, securityError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(securityBusy = false, securityError = "The session could not be signed out. Try again.") }
            _state.value = next
        }
    }

    fun enableTwoFactor(password: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        if (password.isEmpty()) { _state.value = current.copy(securityError = "Enter your password.", securityNotice = null); return }
        if (current.securityBusy) return
        _state.value = current.copy(securityBusy = true, securityError = null, securityNotice = null)
        viewModelScope.launch {
            val next = try {
                authRepository.enableTwoFactorOtp(password)
                current.copy(securityBusy = false, twoFactorEnabled = true, securityNotice = "Two-factor email codes are now on.")
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    403 -> current.copy(securityBusy = false, securityError = "Only an active business owner can manage authentication methods.")
                    else -> current.copy(securityBusy = false, securityError = e.serverMessage() ?: "Two-factor authentication could not be enabled.")
                }
            }
            catch (_: java.io.IOException) { current.copy(securityBusy = false, securityError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(securityBusy = false, securityError = "Two-factor authentication could not be enabled.") }
            _state.value = next
        }
    }

    fun disableTwoFactor(password: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        if (password.isEmpty()) { _state.value = current.copy(securityError = "Enter your password.", securityNotice = null); return }
        if (current.securityBusy) return
        _state.value = current.copy(securityBusy = true, securityError = null, securityNotice = null)
        viewModelScope.launch {
            val next = try {
                authRepository.disableTwoFactor(password)
                current.copy(securityBusy = false, twoFactorEnabled = false, securityNotice = "Two-factor email codes are now off.")
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    403 -> current.copy(securityBusy = false, securityError = "Only an active business owner can manage authentication methods.")
                    else -> current.copy(securityBusy = false, securityError = e.serverMessage() ?: "Two-factor authentication could not be disabled.")
                }
            }
            catch (_: java.io.IOException) { current.copy(securityBusy = false, securityError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(securityBusy = false, securityError = "Two-factor authentication could not be disabled.") }
            _state.value = next
        }
    }

    fun removePasskey(id: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        if (current.securityBusy) return
        _state.value = current.copy(securityBusy = true, securityError = null, securityNotice = null)
        viewModelScope.launch {
            val next = try {
                authRepository.deletePasskey(id)
                current.copy(
                    securityBusy = false,
                    passkeys = current.passkeys.filterNot { it.id == id },
                    securityNotice = "Passkey removed.",
                )
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                when (e.code()) {
                    401 -> SettingsState.SessionExpired
                    403 -> current.copy(securityBusy = false, securityError = "Only an active business owner can manage passkeys.")
                    else -> current.copy(securityBusy = false, securityError = e.serverMessage() ?: "The passkey could not be removed.")
                }
            }
            catch (_: java.io.IOException) { current.copy(securityBusy = false, securityError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(securityBusy = false, securityError = "The passkey could not be removed.") }
            _state.value = next
        }
    }

    fun deleteAccount(password: String) {
        val current = _state.value as? SettingsState.Ready ?: return
        if (password.isEmpty()) { _state.value = current.copy(accountError = "Enter your password to delete your account."); return }
        if (current.deletingAccount) return
        _state.value = current.copy(deletingAccount = true, accountError = null, accountDeleted = false)
        viewModelScope.launch {
            val next = try {
                authRepository.deleteAccount(password)
                current.copy(deletingAccount = false, accountDeleted = true)
            } catch (e: CancellationException) { throw e }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 401) SettingsState.SessionExpired
                else current.copy(deletingAccount = false, accountError = accountDeletionError(e.code(), e.serverMessage()))
            }
            catch (_: java.io.IOException) { current.copy(deletingAccount = false, accountError = "Couldn’t connect. Check your internet and retry.") }
            catch (_: Exception) { current.copy(deletingAccount = false, accountError = "Your account could not be deleted. Try again.") }
            _state.value = next
        }
    }

    fun clearShopFeedback() = updateReady { it.copy(shopError = null, shopSaved = false) }
    fun clearProfileFeedback() = updateReady { it.copy(profileError = null, profileSaved = false) }
    fun clearBusinessFeedback() = updateReady { it.copy(businessError = null, businessSaved = false) }
    fun clearCloseFeedback() = updateReady { it.copy(closeError = null, businessClosed = false) }
    fun clearSecurityFeedback() = updateReady { it.copy(securityError = null, securityNotice = null, accountError = null, accountDeleted = false) }

    private fun updateReady(transform: (SettingsState.Ready) -> SettingsState.Ready) {
        val current = _state.value as? SettingsState.Ready ?: return
        _state.value = transform(current)
    }
}
