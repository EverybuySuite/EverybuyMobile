package com.everybuy.mobile.data

import java.io.IOException
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BusinessRouteInterceptorTest {
    private val user = AuthUser("user", "Name", "email@example.com")
    private fun snapshot(id: String) = LocalAuthSnapshot(user, id, BusinessMembership(id, id, "owner"))
    private class Store(var value: LocalAuthSnapshot?) : AuthSessionStore {
        override fun readAuthSnapshot() = value
        override suspend fun writeAuthSnapshot(snapshot: LocalAuthSnapshot?) { value = snapshot }
        override fun clear() { value = null }
    }
    @Test fun businessRoutesKeepQueryAndGlobalRoutesStayGlobal() {
        val selected = snapshot("business-a")
        val store = Store(selected)
        val paths = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor(BusinessRouteInterceptor(store))
            .addInterceptor { chain ->
                paths.add(chain.request().url.encodedPath + "?" + chain.request().url.encodedQuery)
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200)
                    .message("OK").body("{}".toResponseBody()).build()
            }.build()
        for (path in listOf("products?page=2", "me", "auth/passkey/list-user-passkeys")) {
            client.newCall(Request.Builder().url("https://example.com/api/v1/$path")
                .tag(LocalAuthSnapshot::class.java, selected).build()).execute().close()
        }
        assertEquals(listOf("/api/v1/businesses/business-a/products?page=2", "/api/v1/me?null", "/api/v1/auth/passkey/list-user-passkeys?null"), paths)
    }
    @Test fun queuedBusinessRequestCannotMoveToAnotherBusiness() {
        val original = snapshot("business-a")
        val store = Store(snapshot("business-b"))
        val client = OkHttpClient.Builder().addInterceptor(BusinessRouteInterceptor(store)).build()
        val request = Request.Builder().url("https://example.com/api/v1/sales")
            .tag(LocalAuthSnapshot::class.java, original).build()
        assertThrows(IOException::class.java) { client.newCall(request).execute() }
    }
}
