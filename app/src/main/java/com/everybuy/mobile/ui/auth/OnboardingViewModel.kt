package com.everybuy.mobile.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.everybuy.mobile.data.AuthRepository
import com.everybuy.mobile.data.UserInvitation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingState(
    val busy: Boolean = false,
    val error: String? = null,
    val verificationEmail: String? = null,
    val invitations: List<UserInvitation> = emptyList(),
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(private val repository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingState())
    val state = _state.asStateFlow()

    fun signUp(name: String, email: String, password: String, confirmation: String) {
        val validation = validateNewPassword(password, confirmation)
            ?: if (name.isBlank() || !Regex("""^[^\s@]+@[^\s@]+\.[^\s@]+$""").matches(email.trim())) "Enter your name and a valid email address." else null
        if (validation != null) { _state.value = _state.value.copy(error = validation); return }
        perform("Couldn’t create your account. Registration may be unavailable; try signing in or contact support.") {
            repository.signUp(name, email, password)
            _state.value = _state.value.copy(verificationEmail = email.trim())
        }
    }
    fun loadInvitations() = perform("Couldn’t load invitations. Check your connection and retry.") {
        _state.value = _state.value.copy(invitations = repository.invitations())
    }
    fun create(name: String, done: () -> Unit) {
        if (name.trim().length !in 1..120) {
            _state.value = _state.value.copy(error = "Enter a business name between 1 and 120 characters.")
            return
        }
        perform("Couldn’t create your business. Refresh your businesses before trying again.") {
            try { repository.createBusiness(name) }
            catch (e: retrofit2.HttpException) {
                if (e.code() == 409) {
                    _state.value = _state.value.copy(error = "You can own up to 2 businesses. Refresh your list or join a business by invitation.")
                    return@perform
                }
                throw e
            }
            done()
        }
    }
    private fun perform(failure: String, action: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, error = null)
        viewModelScope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { _state.value = _state.value.copy(error = failure) }
            finally { _state.value = _state.value.copy(busy = false) }
        }
    }
}
