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

@HiltViewModel class AuthViewModel @Inject constructor(private val repository: AuthRepository, private val preferences: ThemePreferences) : ViewModel() {
    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state = _state.asStateFlow()
    private val _theme = MutableStateFlow(preferences.initialValues.theme)
    val theme = _theme.asStateFlow()
    private val _materialColors = MutableStateFlow(preferences.initialValues.materialColors)
    val materialColors = _materialColors.asStateFlow()
    val font = preferences.font
    init {
        viewModelScope.launch {
            _state.value = withContext(Dispatchers.IO) { repository.localStartupState() }
            restore()
        }
        viewModelScope.launch { preferences.theme.collect { _theme.value = it } }
        viewModelScope.launch { preferences.materialColors.collect { _materialColors.value = it } }
    }
    fun restore() = viewModelScope.launch {
        val previous = _state.value
        val restored = repository.restore()
        _state.value = if (previous is AuthState.SignedIn && restored is AuthState.Error && restored.retrySession) previous else restored
    }
    fun signIn(email: String, password: String) = viewModelScope.launch { _state.value = AuthState.SigningIn; _state.value = repository.signIn(email, password) }
    fun verifyTotp(code: String) = viewModelScope.launch { _state.value = repository.verifyTotp(code) }
    fun signOut() = viewModelScope.launch { repository.signOut(); _state.value = AuthState.SignedOut }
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
