package com.everybuy.mobile.ui.auth

import com.everybuy.mobile.BuildConfig
import java.net.URI
import java.net.URLDecoder

sealed interface AuthDeepLink {
    data class ResetPassword(val token: String?, val error: String?) : AuthDeepLink
    data class AcceptInvite(val invitationId: String?) : AuthDeepLink
    data class App(val verificationFailed: Boolean) : AuthDeepLink
}

const val RESET_PASSWORD_REDIRECT = "everybuy://reset-password"

fun parseAuthDeepLink(raw: String?, apiBase: String = BuildConfig.API_BASE_URL): AuthDeepLink? {
    val uri = runCatching { URI(raw ?: return null) }.getOrNull() ?: return null
    if (uri.userInfo != null || uri.host == null) return null
    val params = mutableMapOf<String, String>()
    for (part in uri.rawQuery.orEmpty().split('&')) {
        if ('=' !in part) continue
        val key = URLDecoder.decode(part.substringBefore('='), "UTF-8")
        if (params.put(key, URLDecoder.decode(part.substringAfter('='), "UTF-8")) != null) return null
    }
    fun value(key: String) = params[key]?.takeIf { it.isNotBlank() }
    if (uri.scheme == "https") {
        val api = URI(apiBase)
        if (api.scheme != "https" || uri.rawAuthority != api.rawAuthority) return null
        return when (uri.rawPath) {
            "/organization/accept-invitation", "/api/v1/auth/organization/accept-invitation" ->
                AuthDeepLink.AcceptInvite(value("id"))
            else -> null
        }
    }
    if (uri.scheme != "everybuy") return null
    return when (uri.rawAuthority + uri.rawPath) {
        "reset-password" -> AuthDeepLink.ResetPassword(value("token"), value("error"))
        "app" -> AuthDeepLink.App("error" in params)
        "invite/accept", "app/organization/accept-invitation" ->
            AuthDeepLink.AcceptInvite(value("id") ?: value("invitationId"))
        else -> null
    }
}
