package com.everybuy.mobile.data

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

/** Operational routes require an explicit, locally selected business. */
class BusinessRouteInterceptor(private val store: AuthSessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val segments = request.url.pathSegments
        val prefix = listOf("api", "v1")
        if (segments.take(2) != prefix || segments.getOrNull(2) !in families) {
            return chain.proceed(request)
        }
        val snapshot = request.tag(LocalAuthSnapshot::class.java)
            ?: throw IOException("Choose a business before continuing.")
        val businessId = snapshot.activeBusinessId
            ?.takeIf { it.isNotBlank() && it == snapshot.membership?.id }
            ?: throw IOException("Choose a business before continuing.")
        if (store.readAuthSnapshot() != snapshot) throw IOException("The active business changed.")
        val url = request.url.newBuilder()
            .encodedPath("/api/v1/")
            .addPathSegment("businesses")
            .addPathSegment(businessId)
        segments.drop(2).forEach { url.addPathSegment(it) }
        val response = chain.proceed(request.newBuilder().url(url.build()).build())
        val current = store.readAuthSnapshot()
        if (current?.user?.id != snapshot.user.id || current.activeBusinessId != businessId) {
            response.close()
            throw IOException("The active business changed. Reload this screen.")
        }
        return response
    }

    private companion object {
        val families = setOf("products", "brands", "categories", "suppliers", "stock", "stock-takes", "sales", "customers", "expenses", "reports", "audit", "settings")
    }
}
