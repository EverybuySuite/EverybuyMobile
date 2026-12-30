package com.everybuy.mobile.ui.auth

import com.everybuy.mobile.data.AuthApi
import com.everybuy.mobile.data.OriginInterceptor
import com.everybuy.mobile.data.resendVerification
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class VerificationRequestTest {
    @Test fun resendRequiresPositiveBackendResponse() = runBlocking {
        val type = "application/json".toMediaType()
        var calls = 0
        val client = OkHttpClient.Builder().addInterceptor(OriginInterceptor()).addInterceptor { chain ->
            val request = chain.request()
            assertEquals("POST", request.method)
            assertEquals("/api/v1/auth/send-verification-email", request.url.encodedPath)
            assertEquals("everybuy://app", request.header("Origin"))
            val body = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
            assertEquals(Json.parseToJsonElement("""{"email":"ada@example.com","callbackURL":"everybuy://app"}"""),
                Json.parseToJsonElement(body))
            calls++
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(if (calls == 3) 403 else 200).message("test")
                .body("""{"status":${calls == 1}}""".toResponseBody(type)).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://api.example.org/api/v1/").client(client)
            .addConverterFactory(Json.asConverterFactory(type)).build().create(AuthApi::class.java)
        val email = " ada@example.com "
        api.resendVerification(email)
        assertTrue(runCatching { api.resendVerification(email) }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching { api.resendVerification(email) }.exceptionOrNull() is retrofit2.HttpException)
        assertEquals(3, calls)
    }
}
