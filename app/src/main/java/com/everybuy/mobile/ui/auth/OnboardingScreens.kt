package com.everybuy.mobile.ui.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.everybuy.mobile.ui.components.VerticalSpacer
import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.everybuy.mobile.data.AuthState

@Composable
internal fun SignUpScreen(onBack: () -> Unit) {
    val viewModel: OnboardingViewModel = hiltViewModel(key = "signup")
    val state by viewModel.state.collectAsState()
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    AuthScreenLayout {
        AuthBrandHeader()
        VerticalSpacer(24.dp)
        AuthFormCard {
            Text(if (state.verificationEmail == null) "Create an account" else "Verify your email", style = MaterialTheme.typography.headlineSmall)
            if (state.verificationEmail != null) {
                Text("Check ${state.verificationEmail} for a verification link. After verifying, sign in to continue.")
                VerificationResend(state.verificationEmail.orEmpty())
                LaunchedEffect(Unit) { password = ""; confirmation = "" }
            } else {
                OutlinedTextField(name, { name = it }, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(), singleLine = true)
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(), singleLine = true)
                SecurePasswordField(password, { password = it }, label = { Text("Password (12–128 characters)") }, modifier = Modifier.fillMaxWidth().keyboardScrollIntoView())
                SecurePasswordField(confirmation, { confirmation = it }, label = { Text("Confirm password") }, modifier = Modifier.fillMaxWidth().keyboardScrollIntoView())
                Button(onClick = { viewModel.signUp(name, email, password, confirmation) }, enabled = !state.busy) {
                    Text(if (state.busy) "Creating account…" else "Create account")
                }
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = onBack, enabled = !state.busy) { Text("Back to sign in") }
        }
    }
}

@Composable
internal fun BusinessSelectionScreen(state: AuthState.BusinessSelection, select: (String) -> Unit, refresh: () -> Unit, signOut: () -> Unit) {
    val viewModel: OnboardingViewModel = hiltViewModel(key = "businesses:${state.user.id}")
    val onboarding by viewModel.state.collectAsState()
    var name by rememberSaveable { mutableStateOf("") }
    var invitationId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.user.id) { viewModel.loadInvitations() }
    invitationId?.let { id ->
        InviteAcceptScreen(id, onDone = { invitationId = null; viewModel.loadInvitations(); refresh() })
        return
    }
    AuthScreenLayout {
        AuthBrandHeader()
        VerticalSpacer(24.dp)
        AuthFormCard {
            Text(if (state.profile?.businesses?.isEmpty() == true) "Create your first business" else "Choose your business", style = MaterialTheme.typography.headlineSmall)
            Text("Signed in as ${state.user.email}")
            state.profile?.businesses?.forEach { business ->
                Button(onClick = { select(business.id) }, enabled = !onboarding.busy, modifier = Modifier.fillMaxWidth().keyboardScrollIntoView()) { Text(business.name) }
            }
            if (state.profile?.creationCap?.canCreateBusiness == true) {
                OutlinedTextField(name, { name = it }, label = { Text("Business name") }, singleLine = true, modifier = Modifier.fillMaxWidth().keyboardScrollIntoView())
                Button(onClick = { viewModel.create(name, refresh) }, enabled = !onboarding.busy && name.isNotBlank()) { Text("Create business") }
            } else if (state.profile != null) Text("You can own up to 2 businesses. You can still join another business by invitation.")
            Text("Invitations", style = MaterialTheme.typography.titleMedium)
            onboarding.invitations.forEach { invitation ->
                TextButton(onClick = { invitationId = invitation.id }) { Text("Review ${invitation.organizationName}") }
            }
            if (onboarding.invitations.isEmpty()) Text("Ask a business owner to invite your email address, or open your invitation link.")
            (onboarding.error ?: state.error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = { refresh(); viewModel.loadInvitations() }, enabled = !onboarding.busy) { Text("Refresh businesses and invitations") }
            TextButton(onClick = signOut) { Text("Sign out") }
        }
    }
}
