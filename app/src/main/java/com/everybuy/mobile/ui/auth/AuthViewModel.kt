package com.everybuy.mobile.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.everybuy.mobile.data.AuthRepository
import com.everybuy.mobile.data.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel class AuthViewModel @Inject constructor(private val repository: AuthRepository, private val preferences: ThemePreferences, private val client: okhttp3.OkHttpClient) : ViewModel() {
    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state = _state.asStateFlow()
    private val _theme = MutableStateFlow(preferences.initialValues.theme)
    val theme = _theme.asStateFlow()
    private val _materialColors = MutableStateFlow(preferences.initialValues.materialColors)
    val materialColors = _materialColors.asStateFlow()
    val font = preferences.font
    private var sessionJob: kotlinx.coroutines.Job? = null
    init {
        viewModelScope.launch {
            _state.value = withContext(Dispatchers.IO) { repository.localStartupState() }
            restore()
        }
        viewModelScope.launch { preferences.theme.collect { _theme.value = it } }
        viewModelScope.launch { preferences.materialColors.collect { _materialColors.value = it } }
    }
    private fun sessionAction(action: suspend () -> Unit) {
        val previousJob = sessionJob
        previousJob?.cancel()
        sessionJob = viewModelScope.launch {
            previousJob?.join()
            action()
        }
    }
    fun restore() = sessionAction {
        val previous = _state.value
        val restored = repository.restore()
        _state.value = if ((previous is AuthState.SignedIn || previous is AuthState.BusinessSelection) && restored is AuthState.Error && restored.retrySession) {
            if (previous is AuthState.BusinessSelection) previous.copy(error = restored.message) else previous
        } else restored
    }
    fun signIn(email: String, password: String) = sessionAction {
        _state.value = AuthState.SigningIn
        _state.value = repository.signIn(email, password)
    }
    fun verifyTotp(code: String) = sessionAction { _state.value = repository.verifyTotp(code) }
    fun chooseBusiness() {
        val current = _state.value as? AuthState.SignedIn ?: return
        client.dispatcher.cancelAll()
        _state.value = AuthState.BusinessSelection(current.user)
        sessionAction {
            repository.clearBusiness()
            val restored = repository.restore()
            _state.value = if (restored is AuthState.Error && restored.retrySession) {
                AuthState.BusinessSelection(current.user, error = restored.message)
            } else restored
        }
    }
    fun signOut() {
        client.dispatcher.cancelAll()
        _state.value = AuthState.SignedOut
        sessionAction { repository.signOut() }
    }
    fun selectBusiness(id: String) = sessionAction {
        val previous = _state.value
        _state.value = try { repository.selectBusiness(id) }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) {
            if (previous is AuthState.BusinessSelection) previous.copy(error = "Couldn’t open this business. Refresh and try again.") else previous
        }
    }
    fun setTheme(theme: AppTheme) {
        _theme.value = theme
        viewModelScope.launch { preferences.set(theme) }
    }
    fun setMaterialColors(enabled: Boolean) {
        _materialColors.value = enabled
        viewModelScope.launch { preferences.setMaterialColors(enabled) }
    }
    fun setFont(font: AppFont) = viewModelScope.launch { preferences.setFont(font) }
}
