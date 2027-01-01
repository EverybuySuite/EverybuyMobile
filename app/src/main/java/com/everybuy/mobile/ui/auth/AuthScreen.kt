package com.everybuy.mobile.ui.auth

import com.everybuy.mobile.ui.components.keyboardScrollIntoView
import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.graphics.shapes.Morph
import com.everybuy.mobile.R
import com.everybuy.mobile.data.AuthState
import com.everybuy.mobile.navigation.AuthenticatedApp
import com.everybuy.mobile.ui.components.VerticalSpacer
import com.everybuy.mobile.ui.components.ExpressiveLoadingIndicator
import com.everybuy.mobile.ui.theme.systemAnimationsEnabled

val LocalChooseBusiness = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun AuthScreen(
    state: AuthState,
    theme: AppTheme,
    materialColors: Boolean,
    font: AppFont,
    signIn: (String, String) -> Unit,
    verifyTotp: (String) -> Unit,
    selectBusiness: (String) -> Unit = {},
    chooseBusiness: () -> Unit = {},
    retrySession: () -> Unit,
    signOut: () -> Unit,
    setTheme: (AppTheme) -> Unit,
    setMaterialColors: (Boolean) -> Unit,
    setFont: (AppFont) -> Unit,
    deepLink: AuthDeepLink? = null,
    onDeepLinkHandled: () -> Unit = {},
) {
    when (deepLink) {
        is AuthDeepLink.ResetPassword -> {
            ResetPasswordScreen(deepLink.token, deepLink.error, onBackToSignIn = onDeepLinkHandled)
            return
        }
        is AuthDeepLink.AcceptInvite -> if (state is AuthState.SignedIn || state is AuthState.BusinessSelection || deepLink.invitationId == null) {
            InviteAcceptScreen(deepLink.invitationId, onDone = {
                onDeepLinkHandled()
                retrySession()
            })
            return
        }
        is AuthDeepLink.App -> if (deepLink.verificationFailed) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = onDeepLinkHandled,
                text = { Text("This verification link is invalid or expired. Request a new email from sign in.") },
                confirmButton = { TextButton(onClick = onDeepLinkHandled) { Text("Close") } },
            )
        } else LaunchedEffect(deepLink) { onDeepLinkHandled() }
        null -> Unit
    }
    if (state is AuthState.BusinessSelection) {
        BusinessSelectionScreen(state, selectBusiness, retrySession, signOut)
        return
    }
    Box(Modifier.fillMaxSize()) {
        val current = state as? AuthState.SignedIn
        if (current != null) {
            key(current.user.id, current.business.id) {
            androidx.compose.runtime.CompositionLocalProvider(LocalChooseBusiness provides chooseBusiness) { BusinessViewModelScope { AuthenticatedApp(
                user = current.user,
                staff = current.staff,
                businessName = current.business.name,
                theme = theme,
                materialColors = materialColors,
                font = font,
                onSignOut = signOut,
                onRefreshAccount = retrySession,
                onChooseBusiness = chooseBusiness,
                setTheme = setTheme,
                setMaterialColors = setMaterialColors,
                setFont = setFont,
            ) } } }
        } else {
            AuthFlow(
                pendingInvite = deepLink is AuthDeepLink.AcceptInvite,
                state = state,
                signIn = signIn,
                verifyTotp = verifyTotp,
                retrySession = retrySession,
                signOut = signOut,
            )
        }
    }
}

@Composable
private fun AuthFlow(
    pendingInvite: Boolean,
    state: AuthState,
    signIn: (String, String) -> Unit,
    verifyTotp: (String) -> Unit,
    retrySession: () -> Unit,
    signOut: () -> Unit,
) {
    when (state) {
        else -> SignInScreen(
            pendingInvite = pendingInvite,
            state = state,
            signIn = signIn,
            verifyTotp = verifyTotp,
            retrySession = retrySession,
            signOut = signOut,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BrandMark() {
    val progress = if (systemAnimationsEnabled()) {
        val transition = rememberInfiniteTransition(label = "brand_mark")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "brand_morph",
        )
        animated
    } else {
        0.5f
    }
    val morph = androidx.compose.runtime.remember {
        Morph(
            start = androidx.compose.material3.MaterialShapes.Cookie9Sided,
            end = androidx.compose.material3.MaterialShapes.Cookie12Sided,
        )
    }
    val shapeColor = MaterialTheme.colorScheme.primaryContainer
    Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val path = morph.toPath(progress)
            withTransform({
                translate(size.width / 2f, size.height / 2f)
                scale(size.minDimension / 2f, size.minDimension / 2f, pivot = Offset.Zero)
            }) {
                drawPath(path, color = shapeColor)
            }
        }
        Icon(
            imageVector = Icons.Rounded.ShoppingBag,
            contentDescription = stringResource(R.string.splash_brand_mark),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(46.dp),
        )
    }
}

@Composable
private fun SignInScreen(
    pendingInvite: Boolean,
    state: AuthState,
    signIn: (String, String) -> Unit,
    verifyTotp: (String) -> Unit,
    retrySession: () -> Unit,
    signOut: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var showSignUp by rememberSaveable { mutableStateOf(false) }
    if (showSignUp) {
        SignUpScreen { showSignUp = false }
        return
    }
    var showForgot by rememberSaveable { mutableStateOf(false) }
    if (showForgot) {
        ForgotPasswordScreen(onBack = { showForgot = false })
        return
    }
    val colors = MaterialTheme.colorScheme
    AuthScreenLayout {
        AuthBrandHeader()
        if (pendingInvite) Text("Sign in with the invited email address to review your invitation.")
        VerticalSpacer(24.dp)
        AuthFormCard {
                    when (state) {
                        AuthState.Loading, AuthState.SigningIn, AuthState.SignedOut, is AuthState.Error -> {
                            val error = state as? AuthState.Error
                            if (error?.retrySession == true) {
                                Text(error.message, color = colors.error, style = MaterialTheme.typography.bodyMedium)
                                FilledTonalButton(onClick = retrySession, modifier = Modifier.fillMaxWidth()) {
                                    Text(stringResource(R.string.auth_retry_session))
                                }
                            } else if (error?.twoFactor == true) {
                                Text(error.message, color = colors.error, style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.auth_two_step_body), style = MaterialTheme.typography.bodyMedium)
                                OutlinedTextField(
                                    value = code,
                                    onValueChange = { code = it },
                                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                                    label = { Text(stringResource(R.string.auth_totp_label)) },
                                    singleLine = true,
                                )
                                Button(
                                    onClick = { verifyTotp(code) },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = code.isNotBlank(),
                                ) { Text(stringResource(R.string.auth_verify)) }
                            } else {
                                Text(
                                    text = stringResource(R.string.auth_subtitle),
                                    style = MaterialTheme.typography.titleLargeEmphasized,
                                )
                                if (error != null) {
                                    Text(error.message, color = colors.error, style = MaterialTheme.typography.bodyMedium)
                                }
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                                    label = { Text(stringResource(R.string.auth_email)) },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.large,
                                )
                                SecurePasswordField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text(stringResource(R.string.auth_password)) },
                                    modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                                    shape = MaterialTheme.shapes.large,
                                )
                                Button(
                                    onClick = { signIn(email, password) },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = state != AuthState.Loading && state != AuthState.SigningIn && email.isNotBlank() && password.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        disabledContainerColor = colors.surfaceContainerHigh,
                                        disabledContentColor = colors.onSurfaceVariant,
                                    ),
                                ) {
                                    if (state == AuthState.SigningIn) {
                                        CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant) {
                                            ExpressiveLoadingIndicator(Modifier.size(22.dp))
                                        }
                                    } else {
                                        Text(stringResource(R.string.auth_sign_in))
                                    }
                                }
                                TextButton(onClick = { showSignUp = true }) { Text("Create an account") }
                                VerificationResend(email)
                                TextButton(
                                    onClick = { showForgot = true },
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                ) { Text(stringResource(R.string.auth_forgot_password)) }
                            }
                        }
                        AuthState.TwoFactor -> {
                            Text(
                                stringResource(R.string.auth_two_step_title),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                            )
                            Text(stringResource(R.string.auth_two_step_body), style = MaterialTheme.typography.bodyMedium)
                            OutlinedTextField(
                                value = code,
                                onValueChange = { code = it },
                                modifier = Modifier.fillMaxWidth().keyboardScrollIntoView(),
                                label = { Text(stringResource(R.string.auth_totp_label)) },
                                singleLine = true,
                            )
                            Button(
                                onClick = { verifyTotp(code) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = code.isNotBlank(),
                            ) { Text(stringResource(R.string.auth_verify)) }
                        }
                        AuthState.NoStaffAccess -> {
                            Text(
                                stringResource(R.string.auth_staff_required),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                            )
                            Text(
                                stringResource(R.string.auth_staff_body),
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(onClick = signOut, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.auth_sign_out))
                            }
                        }
                        is AuthState.SignedIn, is AuthState.BusinessSelection -> Unit
                    }
        }
    }
}

@Composable
internal fun AuthScreenLayout(
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(colors.surfaceContainerLow, colors.surface))),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = {
                content()
            },
        )
    }
}

@Composable
internal fun AuthBrandHeader() {
    val colors = MaterialTheme.colorScheme
    Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Icon(
            Icons.Rounded.ShoppingBag,
            contentDescription = null,
            modifier = Modifier.padding(16.dp).size(36.dp),
        )
    }
    Text(
        text = stringResource(R.string.auth_title),
        style = MaterialTheme.typography.displaySmallEmphasized,
        fontWeight = FontWeight.Bold,
        color = colors.onSurface,
        modifier = Modifier.padding(top = 16.dp),
    )
    Text(
        text = stringResource(R.string.splash_tagline),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
internal fun AuthFormCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
internal fun VerificationResend(
    email: String,
    viewModel: VerificationViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    TextButton(onClick = { viewModel.resend(email) }, enabled = !state.sending && email.isNotBlank()) {
        Text(if (state.sending) "Sending…" else "Resend verification email")
    }
    if (state.email == email.trim()) {
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.sentTo != null) Text("If your account needs verification, check your inbox.")
    }
}
