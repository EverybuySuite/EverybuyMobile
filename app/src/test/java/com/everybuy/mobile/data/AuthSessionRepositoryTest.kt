package com.everybuy.mobile.data

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AuthSessionRepositoryTest {
    private val parser = Json { ignoreUnknownKeys = true }
    private class Store(var snapshot: LocalAuthSnapshot?) : AuthSessionStore {
        var cleared = false
        override fun readAuthSnapshot() = snapshot
        override suspend fun writeAuthSnapshot(snapshot: LocalAuthSnapshot?) { this.snapshot = snapshot }
        override fun clear() { cleared = true }
    }
    private val user = AuthUser("u", "Ada", "ada@example.com")
    private val business = BusinessMembership("b", "Shop", "owner")
    private val session = """{"session":{"expiresAt":"2099-01-01"},"user":{"id":"u","name":"Ada","email":"ada@example.com"}}"""
    private fun repository(store: Store, response: (String) -> Pair<Int, String>): AuthRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val (status, body) = response(chain.request().url.encodedPath)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(status).message("Test")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://example.com/api/v1/").client(client)
            .addConverterFactory(parser.asConverterFactory("application/json".toMediaType())).build()
        return AuthRepository(retrofit.create(AuthApi::class.java), retrofit.create(MeApi::class.java), store)
    }
    @Test fun `local startup never makes a request`() {
        val store = Store(LocalAuthSnapshot(user, business.id, business))
        assertTrue(repository(store) { error("Network during local startup") }.localStartupState() is AuthState.SignedIn)
    }
    @Test fun `null session expires and clears local credentials`() = runBlocking {
        val store = Store(LocalAuthSnapshot(user, business.id, business))
        val repository = repository(store) { 200 to "null" }
        repository.localStartupState()
        assertEquals(AuthState.SignedOut, repository.restore())
        assertNull(store.snapshot)
        assertTrue(store.cleared)
    }
    @Test fun `unauthorized session expires and clears local credentials`() = runBlocking {
        val store = Store(LocalAuthSnapshot(user, business.id, business))
        assertEquals(AuthState.SignedOut, repository(store) { 401 to "{}" }.restore())
        assertNull(store.snapshot)
    }
    @Test fun `removed membership clears active business but keeps account marker`() = runBlocking {
        val store = Store(LocalAuthSnapshot(user, business.id, business))
        val repository = repository(store) { path ->
            200 to if (path.endsWith("get-session")) session else """{"businesses":[],"creationCap":{"ownedCount":0,"limit":2,"canCreateBusiness":true}}"""
        }
        repository.localStartupState()
        assertTrue(repository.restore() is AuthState.BusinessSelection)
        assertEquals(user, store.snapshot?.user)
        assertNull(store.snapshot?.activeBusinessId)
    }
    @Test fun `temporary failure preserves cache for offline launch`() = runBlocking {
        val snapshot = LocalAuthSnapshot(user, business.id, business)
        val store = Store(snapshot)
        val repository = repository(store) { 503 to "{}" }
        repository.localStartupState()
        assertTrue((repository.restore() as AuthState.Error).retrySession)
        assertEquals(snapshot, store.snapshot)
    }
    @Test fun `expired session during business selection returns sign in`() = runBlocking {
        val store = Store(LocalAuthSnapshot(user))
        val repository = repository(store) { 401 to "{}" }
        repository.localStartupState()
        assertEquals(AuthState.SignedOut, repository.selectBusiness("b"))
        assertNull(store.snapshot)
    }
    @Test fun `sign out clears cache even when server is unreachable`() = runBlocking {
        val store = Store(LocalAuthSnapshot(user, business.id, business))
        repository(store) { 503 to "{}" }.signOut()
        assertNull(store.snapshot)
        assertTrue(store.cleared)
    }
    @Test fun `switching business replaces cached membership and clears old active business`() = runBlocking {
        val store = Store(LocalAuthSnapshot(user, business.id, business))
        val repository = repository(store) { path ->
            200 to if (path.endsWith("get-session")) session else """{"businesses":[{"id":"b","name":"Shop","role":"owner"},{"id":"b2","name":"Second","role":"manager"}],"creationCap":{"ownedCount":1,"limit":2,"canCreateBusiness":true}}"""
        }
        repository.localStartupState()
        val switched = repository.selectBusiness("b2")
        assertEquals(AuthState.SignedIn(user, BusinessMembership("b2", "Second", "manager")), switched)
        assertEquals("b2", store.snapshot?.activeBusinessId)
        assertEquals("b2", store.snapshot?.membership?.id)
        assertEquals("manager", store.snapshot?.membership?.role)
    }
    @Test fun `sign up sends global account with verification callback`() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            assertEquals("/api/v1/auth/sign-up/email", chain.request().url.encodedPath)
            val buffer = okio.Buffer()
            chain.request().body!!.writeTo(buffer)
            val body = Json.parseToJsonElement(buffer.readUtf8()).toString()
            assertTrue(body.contains("everybuy://app"))
            assertTrue(body.contains("ada@example.com"))
            assertTrue(!body.contains("businessId"))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("{}".toResponseBody("application/json".toMediaType())).build()
        }.build()
        val retrofit = Retrofit.Builder().baseUrl("https://example.com/api/v1/").client(client)
            .addConverterFactory(Json.asConverterFactory("application/json".toMediaType())).build()
        AuthRepository(retrofit.create(AuthApi::class.java), retrofit.create(MeApi::class.java), Store(null))
            .signUp(" Ada ", " ada@example.com ", "long-password")
    }

}
