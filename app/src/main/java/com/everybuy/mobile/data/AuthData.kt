package com.everybuy.mobile.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.secureStore by preferencesDataStore("everybuy_secure")
private val blobKey = stringPreferencesKey("cookie_blob")
private val authSnapshotKey = stringPreferencesKey("auth_snapshot")
private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

@Serializable data class SignInRequest(val email: String, val password: String)
@Serializable data class CodeRequest(val code: String)
@Serializable data class AuthUser(val id: String = "", val name: String = "", val email: String = "", val twoFactorEnabled: Boolean = false)
@Serializable data class AuthSession(val expiresAt: String = "")
@Serializable data class SessionPayload(val session: AuthSession, val user: AuthUser)
@Serializable data class AccountSessionDto(
    val id: String = "",
    val token: String = "",
    val userId: String = "",
    val expiresAt: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val ipAddress: String? = null,
    val userAgent: String? = null,
)
@Serializable data class PasskeyDto(
    val id: String = "",
    val name: String? = null,
    val createdAt: String = "",
    val credentialID: String? = null,
)
@Serializable data class SignInPayload(val redirect: Boolean = false, val token: String? = null, val user: AuthUser? = null, val twoFactorRedirect: Boolean = false)
@Serializable data class StaffProfile(val userId: String, val staffId: String, val name: String, val email: String, val role: String, val active: Boolean)

const val APP_ORIGIN = "everybuy://app"

interface AuthApi {
    @retrofit2.http.POST("auth/sign-up/email") suspend fun signUp(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.GET("auth/organization/list-user-invitations") suspend fun invitations(): List<UserInvitation>
    @retrofit2.http.POST("businesses") suspend fun createBusiness(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.POST("auth/send-verification-email")
    suspend fun sendVerification(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.POST("auth/sign-in/email") suspend fun signIn(@retrofit2.http.Body body: SignInRequest): SignInPayload
    @retrofit2.http.GET("auth/get-session") suspend fun getSession(): JsonElement?
    @retrofit2.http.POST("auth/sign-out") suspend fun signOut(): JsonElement
    @retrofit2.http.POST("auth/two-factor/verify-otp") suspend fun verifyOtp(@retrofit2.http.Body body: CodeRequest): SignInPayload
    @retrofit2.http.POST("auth/two-factor/verify-totp") suspend fun verifyTotp(@retrofit2.http.Body body: CodeRequest): SignInPayload
    @retrofit2.http.POST("auth/change-password") suspend fun changePassword(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.GET("auth/list-sessions") suspend fun listSessions(): List<AccountSessionDto>
    @retrofit2.http.POST("auth/revoke-other-sessions") suspend fun revokeOtherSessions(): JsonObject
    @retrofit2.http.POST("auth/revoke-session") suspend fun revokeSession(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.GET("auth/passkey/list-user-passkeys") suspend fun passkeys(): List<PasskeyDto>
    @retrofit2.http.POST("auth/passkey/delete-passkey") suspend fun deletePasskey(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.POST("auth/two-factor/enable") suspend fun enableTwoFactor(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.POST("auth/two-factor/disable") suspend fun disableTwoFactor(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.POST("auth/delete-user") suspend fun deleteUser(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.POST("auth/request-password-reset") suspend fun requestPasswordReset(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.POST("auth/reset-password") suspend fun resetPassword(@retrofit2.http.Body body: JsonObject): JsonObject
    @retrofit2.http.GET("auth/organization/get-invitation") suspend fun invitePreview(@retrofit2.http.Query("id") invitationId: String): InvitePreviewDto
    @retrofit2.http.POST("auth/organization/accept-invitation") suspend fun acceptInvite(@retrofit2.http.Body body: JsonObject): JsonObject
}

@Serializable data class InvitePreviewDto(val organizationName: String, val email: String)

data class PasswordResetInput(val email: String, val redirectTo: String) {
    fun toJson(): JsonObject = buildJsonObject {
        put("email", JsonPrimitive(email.trim()))
        put("redirectTo", JsonPrimitive(redirectTo))
    }
}

data class ResetPasswordInput(val token: String, val newPassword: String) {
    fun toJson(): JsonObject = buildJsonObject {
        put("token", JsonPrimitive(token))
        put("newPassword", JsonPrimitive(newPassword))
    }
}

data class AcceptInviteInput(val invitationId: String) {
    fun toJson() = buildJsonObject { put("invitationId", JsonPrimitive(invitationId)) }
}

internal suspend fun AuthApi.resendVerification(email: String) {
    val response = sendVerification(buildJsonObject {
        put("email", JsonPrimitive(email.trim()))
        put("callbackURL", JsonPrimitive(APP_ORIGIN))
    })
    check(response["status"] == JsonPrimitive(true))
}

@Serializable data class ProductDto(
    val id: String, val name: String, val categoryId: String = "", val brandId: String = "",
    val baseUnit: String = "pack", val packName: String? = null, val packSize: Int? = null,
    val size: String? = null, val packsPerBag: Int = 1,
    val piecesPerPack: Int? = null, val bagPrice: String = "0", val minBagPrice: String = "0",
    val halfBagPrice: String? = null, val minHalfBagPrice: String? = null,
    val retailPrice: String = "0", val minRetailPrice: String = "0", val costPerPack: String? = null,
    val stockPacks: Int = 0, val active: Boolean = true, val createdAt: String = "", val updatedAt: String = "",
)

interface ProductsApi {
    @retrofit2.http.GET("products") suspend fun products(@retrofit2.http.Query("page") page: Int = 1, @retrofit2.http.Query("limit") limit: Int = 100): List<ProductDto>
    @retrofit2.http.GET("products/{id}") suspend fun product(@retrofit2.http.Path("id") id: String): List<ProductDto>
    @retrofit2.http.POST("products") suspend fun create(@retrofit2.http.Body body: JsonObject): List<ProductDto>
    @retrofit2.http.PATCH("products/{id}") suspend fun update(@retrofit2.http.Path("id") id: String, @retrofit2.http.Body body: JsonObject): ProductDto
}
@Serializable data class CategoryDto(val id: String, val name: String, val active: Boolean = true)
@Serializable data class BrandDto(val id: String, val name: String, val active: Boolean = true)
@Serializable data class ProductInventory(val products: List<ProductDto>, val categories: List<CategoryDto>, val brands: List<BrandDto>)
data class ProductDetails(val product: ProductDto, val categoryName: String?, val brandName: String?)
data class ProductMutation(
    val name: String, val categoryId: String, val brandId: String, val packName: String?,
    val size: String?, val packsPerBag: Int, val piecesPerPack: Int?,
    val bagPrice: String, val minBagPrice: String, val halfBagPrice: String?, val minHalfBagPrice: String?,
    val retailPrice: String, val minRetailPrice: String, val costPerPack: String?, val active: Boolean,
    val baseUnit: String = "pack", val packSize: Int? = null,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("name", JsonPrimitive(name)); put("categoryId", JsonPrimitive(categoryId)); put("brandId", JsonPrimitive(brandId))
        put("baseUnit", JsonPrimitive(baseUnit)); put("packName", packName?.let { JsonPrimitive(it) } ?: JsonNull)
        put("packSize", packSize?.let { JsonPrimitive(it) } ?: JsonNull); put("size", size?.let { JsonPrimitive(it) } ?: JsonNull)
        put("packsPerBag", JsonPrimitive(packsPerBag)); put("piecesPerPack", piecesPerPack?.let { JsonPrimitive(it) } ?: JsonNull)
        put("bagPrice", JsonPrimitive(bagPrice)); put("minBagPrice", JsonPrimitive(minBagPrice))
        put("halfBagPrice", halfBagPrice?.let { JsonPrimitive(it) } ?: JsonNull); put("minHalfBagPrice", minHalfBagPrice?.let { JsonPrimitive(it) } ?: JsonNull)
        put("retailPrice", JsonPrimitive(retailPrice)); put("minRetailPrice", JsonPrimitive(minRetailPrice))
        costPerPack?.let { put("costPerPack", JsonPrimitive(it)) }
        put("active", JsonPrimitive(active))
    }
}
interface CatalogApi {
    @retrofit2.http.GET("categories") suspend fun categories(): List<CategoryDto>
    @retrofit2.http.GET("brands") suspend fun brands(): List<BrandDto>
}

@Serializable data class OverviewSalesToday(val count: Int = 0, val total: String = "0")
@Serializable data class OverviewLowStock(val productId: String, val name: String, val packsAvailable: Int, val baseUnit: String = "pack", val packName: String? = null)
@Serializable data class OverviewCustomer(val id: String? = null, val name: String? = null)
@Serializable data class OverviewRecentSale(val id: String, val reference: String, val soldAt: String, val customer: OverviewCustomer? = null, val itemsTotal: String, val amountPaid: String, val balance: String)
@Serializable data class DailyOverview(val salesToday: OverviewSalesToday, val paymentsReceived: String, val customerBalances: String, val lowStock: List<OverviewLowStock> = emptyList(), val recentSales: List<OverviewRecentSale> = emptyList())

@Serializable data class MonthlyProductSold(
    val productId: String,
    val productName: String = "",
    val bagsSold: Int = 0,
    val retailPacksSold: Int = 0,
    val totalPacksSold: Int = 0,
)

@Serializable data class MonthlyClosingStock(
    val productId: String,
    val productName: String = "",
    val closingPacks: Int = 0,
)

@Serializable data class MonthlyReportDto(
    val month: String = "",
    val timezone: String = "Africa/Lagos",
    val salesTotal: String = "0",
    val moneyReceived: String = "0",
    val outstandingDebtAtMonthEnd: String = "0",
    val productsSold: List<MonthlyProductSold> = emptyList(),
    val closingStock: List<MonthlyClosingStock> = emptyList(),
)

@Serializable data class MissingCostItem(
    val saleItemId: String = "",
    val productId: String = "",
    val productName: String = "",
    val quantity: Int = 0,
    val packsPerUnit: Int = 0,
    val currentCostPerPack: String? = null,
)

@Serializable data class MissingCostSale(
    val saleId: String,
    val saleNumber: String = "",
    val soldAt: String = "",
    val items: List<MissingCostItem> = emptyList(),
)

@Serializable data class ProfitReportDto(
    val revenue: String? = null,
    val cogs: String? = null,
    val grossProfit: String? = null,
    val expenses: String = "0",
    val netProfit: String? = null,
    val missingCostCount: Int = 0,
    val missingCostSales: List<MissingCostSale> = emptyList(),
)

interface ReportsApi {
    @retrofit2.http.GET("reports/overview") suspend fun dailyOverview(): DailyOverview
    @retrofit2.http.GET("reports/monthly") suspend fun monthly(@retrofit2.http.Query("month") month: String): MonthlyReportDto
    @retrofit2.http.GET("reports/profit") suspend fun profit(@retrofit2.http.Query("month") month: String): ProfitReportDto
}
interface MeApi { @retrofit2.http.GET("me") suspend fun me(): JsonElement }

@Serializable data class StockMovementDto(
    val id: String, val productId: String, val type: String, val changePacks: Int,
    val supplierId: Int? = null, val saleItemId: String? = null, val requestId: String? = null,
    val costPerPack: String? = null, val note: String? = null, val createdBy: String = "", val createdAt: String,
)
@Serializable data class StockMovementsPageDto(val data: List<StockMovementDto>, val page: Int, val limit: Int, val total: Int)
@Serializable data class SupplierDto(val id: Int, val name: String, val phone: String? = null, val active: Boolean = true)
@Serializable data class UpdatedProductStockDto(val id: String, val stockPacks: Int)
@Serializable data class StockMutationResultDto(val updateProduct: List<UpdatedProductStockDto> = emptyList(), val replayed: Boolean = false)
interface StockApi {
    @retrofit2.http.GET("stock/movements") suspend fun movements(@retrofit2.http.Query("page") page: Int = 1, @retrofit2.http.Query("limit") limit: Int = 50): StockMovementsPageDto
    @retrofit2.http.GET("stock/movements/{id}") suspend fun movement(@retrofit2.http.Path("id") id: String): StockMovementDto
    @retrofit2.http.POST("stock/additions") suspend fun addStock(@retrofit2.http.Body body: JsonObject): StockMutationResultDto
    @retrofit2.http.POST("stock/adjustments") suspend fun adjustStock(@retrofit2.http.Body body: JsonObject): StockMutationResultDto
}
interface SuppliersApi { @retrofit2.http.GET("suppliers") suspend fun suppliers(): List<SupplierDto> }

interface AuthSessionStore {
    fun readAuthSnapshot(): LocalAuthSnapshot?
    suspend fun writeAuthSnapshot(snapshot: LocalAuthSnapshot?)
    fun clear()
}

@Singleton
class EncryptedCookieJar @Inject constructor(@ApplicationContext private val context: Context) : CookieJar, AuthSessionStore {
    private data class CookieEntry(val originKey: String, val cookie: Cookie)
    private val cookies = mutableListOf<CookieEntry>()
    private val lock = Any()
    private var cookiesLoaded = false
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>): Unit = synchronized(lock) {
        val originKey = originKey(url)
        this.cookies.removeAll { old -> old.originKey == originKey && cookies.any { it.name == old.cookie.name && it.domain == old.cookie.domain && it.path == old.cookie.path } }
        this.cookies.addAll(cookies.filter { it.expiresAt > System.currentTimeMillis() }.map { CookieEntry(originKey, it) })
        persist()
    }
    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        if (!cookiesLoaded) {
            cookies.addAll(readCookies())
            cookiesLoaded = true
        }
        cookies.removeAll { it.cookie.expiresAt <= System.currentTimeMillis() }
        persist()
        val originKey = originKey(url)
        cookies.filter { it.originKey == originKey && it.cookie.matches(url) }.map { it.cookie }
    }
    override fun clear() { synchronized(lock) { cookiesLoaded = true; cookies.clear(); persist() } }
    override fun readAuthSnapshot(): LocalAuthSnapshot? = runBlocking {
        val value = context.secureStore.data.first()[authSnapshotKey] ?: return@runBlocking null
        runCatching {
            val bytes = value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            json.decodeFromString<LocalAuthSnapshot>(String(decrypt(bytes)))
        }.getOrNull()
    }
    override suspend fun writeAuthSnapshot(snapshot: LocalAuthSnapshot?) {
        if (snapshot == null) context.secureStore.edit { it.remove(authSnapshotKey) }
        else {
            val bytes = encrypt(json.encodeToString(snapshot).toByteArray())
            context.secureStore.edit { it[authSnapshotKey] = bytes.joinToString("") { b -> "%02x".format(b) } }
        }
    }

    private fun persist() = runBlocking {
        val payload = json.encodeToString(cookies.filter { it.cookie.expiresAt > System.currentTimeMillis() }.map { entry ->
            entry.cookie.let { StoredCookie(entry.originKey, it.name, it.value, it.domain, it.path, it.expiresAt, it.secure, it.httpOnly, it.hostOnly) }
        })
        context.secureStore.edit { it[blobKey] = encrypt(payload.toByteArray()).joinToString("") { b -> "%02x".format(b) } }
    }
    private fun readCookies(): List<CookieEntry> = runBlocking {
        val value = context.secureStore.data.first()[blobKey] ?: return@runBlocking emptyList()
        runCatching {
            val bytes = value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val decoded = json.decodeFromString<List<StoredCookie>>(String(decrypt(bytes)))
            decoded.mapNotNull { c -> runCatching {
                val cookie = Cookie.Builder().name(c.name).value(c.value).apply { if (c.hostOnly) hostOnlyDomain(c.domain) else domain(c.domain) }.path(c.path).expiresAt(c.expiresAt).apply { if (c.secure) secure(); if (c.httpOnly) httpOnly() }.build()
                CookieEntry(c.originKey, cookie)
            }.getOrNull() }
                .filter { it.originKey.isNotBlank() && it.cookie.expiresAt > System.currentTimeMillis() }
        }.getOrElse { context.secureStore.edit { it.remove(blobKey) }; emptyList() }
    }
    private fun encrypt(input: ByteArray): ByteArray { val cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key()); val iv = cipher.iv; return iv + cipher.doFinal(input) }
    private fun decrypt(input: ByteArray): ByteArray { val cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, input.copyOfRange(0, 12))); return cipher.doFinal(input.copyOfRange(12, input.size)) }
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("everybuy.cookie.v1", null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("everybuy.cookie.v1", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        }.generateKey()
    }
    private fun originKey(url: HttpUrl) = "${url.scheme}://${url.host}:${url.port}"
}

@Serializable private data class StoredCookie(val originKey: String = "", val name: String, val value: String, val domain: String, val path: String, val expiresAt: Long, val secure: Boolean, val httpOnly: Boolean, val hostOnly: Boolean)
@Serializable data class BusinessMembership(val id: String, val name: String, val role: String)
@Serializable data class CreationCap(val ownedCount: Int = 0, val limit: Int = 2, val canCreateBusiness: Boolean = false)
@Serializable data class AccountProfile(val businesses: List<BusinessMembership>, val creationCap: CreationCap)
@Serializable data class UserInvitation(val id: String, val organizationName: String = "Business invitation", val status: String = "pending")
@Serializable data class LocalAuthSnapshot(val user: AuthUser, val activeBusinessId: String? = null, val membership: BusinessMembership? = null)

internal fun localAuthState(snapshot: LocalAuthSnapshot?): AuthState = snapshot?.startupState() ?: AuthState.SignedOut

internal fun LocalAuthSnapshot.startupState(): AuthState = membership
    ?.takeIf { it.id == activeBusinessId }
    ?.let { AuthState.SignedIn(user, it) }
    ?: AuthState.BusinessSelection(user)


internal fun resolveMembership(user: AuthUser, cached: LocalAuthSnapshot?, profile: AccountProfile): AuthState {
    val membership = profile.businesses.firstOrNull { it.id == cached?.activeBusinessId && cached.user.id == user.id }
    return membership?.let { AuthState.SignedIn(user, it) } ?: AuthState.BusinessSelection(user, profile)
}

class OriginInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(chain.request().newBuilder().header("Origin", APP_ORIGIN).header("Accept", "application/json").build())
}

@Module @InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides fun sessionStore(jar: EncryptedCookieJar): AuthSessionStore = jar
    @Provides @Singleton fun client(jar: EncryptedCookieJar): okhttp3.OkHttpClient {
        val builder = okhttp3.OkHttpClient.Builder()
            .cookieJar(jar)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(BusinessRouteInterceptor(jar))
            .addInterceptor(OriginInterceptor())
        if (com.everybuy.mobile.BuildConfig.DEBUG) {
            val logging = okhttp3.logging.HttpLoggingInterceptor().apply {
                level = okhttp3.logging.HttpLoggingInterceptor.Level.HEADERS
                redactHeader("Cookie")
                redactHeader("Set-Cookie")
                redactHeader("Authorization")
            }
            builder.addInterceptor(logging)
        }
        return builder.build()
    }
    @Provides @Singleton fun callFactory(client: okhttp3.OkHttpClient, jar: EncryptedCookieJar): okhttp3.Call.Factory =
        okhttp3.Call.Factory { request ->
            client.newCall(request.newBuilder().tag(LocalAuthSnapshot::class.java, jar.readAuthSnapshot()).build())
        }
    @Provides @Singleton fun authApi(client: okhttp3.Call.Factory): AuthApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(AuthApi::class.java)
    @Provides @Singleton fun productsApi(client: okhttp3.Call.Factory): ProductsApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(ProductsApi::class.java)
    @Provides @Singleton fun catalogApi(client: okhttp3.Call.Factory): CatalogApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(CatalogApi::class.java)
    @Provides @Singleton fun reportsApi(client: okhttp3.Call.Factory): ReportsApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(ReportsApi::class.java)
    @Provides @Singleton fun meApi(client: okhttp3.Call.Factory): MeApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(MeApi::class.java)
    @Provides @Singleton fun stockApi(client: okhttp3.Call.Factory): StockApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(StockApi::class.java)
    @Provides @Singleton fun suppliersApi(client: okhttp3.Call.Factory): SuppliersApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(SuppliersApi::class.java)
    @Provides @Singleton fun stockTakesApi(client: okhttp3.Call.Factory): StockTakesApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(StockTakesApi::class.java)
    @Provides @Singleton fun salesApi(client: okhttp3.Call.Factory): SalesApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(SalesApi::class.java)
    @Provides @Singleton fun customersApi(client: okhttp3.Call.Factory): CustomersApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(CustomersApi::class.java)
    @Provides @Singleton fun expensesApi(client: okhttp3.Call.Factory): ExpensesApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(ExpensesApi::class.java)
    @Provides @Singleton fun auditApi(client: okhttp3.Call.Factory): AuditApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(AuditApi::class.java)
    @Provides @Singleton fun adminSettingsApi(client: okhttp3.Call.Factory): AdminSettingsApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(AdminSettingsApi::class.java)
    @Provides @Singleton fun businessAdminApi(client: okhttp3.Call.Factory): BusinessAdminApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(BusinessAdminApi::class.java)
    @Provides @Singleton fun adminStaffApi(client: okhttp3.Call.Factory, jar: EncryptedCookieJar, businessAdminApi: BusinessAdminApi): AdminStaffApi = OrganizationStaffApi(Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(OrganizationApi::class.java), businessAdminApi, jar)
    @Provides @Singleton fun adminCatalogApi(client: okhttp3.Call.Factory): AdminCatalogApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(AdminCatalogApi::class.java)
    @Provides @Singleton fun adminSuppliersApi(client: okhttp3.Call.Factory): AdminSuppliersApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(AdminSuppliersApi::class.java)
    @Provides @Singleton fun profileApi(client: okhttp3.Call.Factory): ProfileApi = Retrofit.Builder().baseUrl(com.everybuy.mobile.BuildConfig.API_BASE_URL).callFactory(client).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(ProfileApi::class.java)
}

sealed interface AuthState {
    data object Loading : AuthState
    data object SigningIn : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: AuthUser, val business: BusinessMembership) : AuthState {
        // Compatibility adapter for existing screens; role comes only from /me membership.
        val staff get() = StaffProfile(user.id, business.id, user.name, user.email, business.role, true)
    }
    data class BusinessSelection(val user: AuthUser, val profile: AccountProfile? = null, val error: String? = null) : AuthState
    data class Error(val message: String, val retrySession: Boolean = false, val twoFactor: Boolean = false) : AuthState
    data object TwoFactor : AuthState
    data object NoStaffAccess : AuthState
}

@Singleton class AuthRepository @Inject constructor(private val api: AuthApi, private val meApi: MeApi, private val jar: AuthSessionStore) {
    private var snapshot: LocalAuthSnapshot? = null
    fun localStartupState(): AuthState {
        snapshot = runCatching { jar.readAuthSnapshot() }.getOrNull()
        return localAuthState(snapshot)
    }
    private suspend fun save(value: LocalAuthSnapshot?) {
        snapshot = value
        jar.writeAuthSnapshot(value)
    }
    suspend fun restore(): AuthState = try {
        val payload = api.getSession()
        if (payload == null || payload is JsonNull) expire()
        else resolveAccount(json.decodeFromJsonElement(SessionPayload.serializer(), payload).user)
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (e: retrofit2.HttpException) {
        if (e.code() == 401) expire() else AuthState.Error("We couldn’t check your session. Try again.", retrySession = true)
    } catch (_: Exception) { AuthState.Error("Can’t connect. Retry to check your session.", retrySession = true) }

    suspend fun signIn(email: String, password: String): AuthState = try {
        val result = api.signIn(SignInRequest(email.trim(), password))
        if (result.twoFactorRedirect) AuthState.TwoFactor else restore()
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (_: Exception) { AuthState.Error("Couldn’t sign in. Check your details and verify your email, then try again.") }

    suspend fun verifyTotp(code: String): AuthState = try {
        val request = CodeRequest(code.trim())
        try {
            api.verifyOtp(request)
        } catch (e: retrofit2.HttpException) {
            // Accounts that enrolled an authenticator app before email OTP was
            // enabled still verify through the TOTP endpoint.
            if (e.code() == 400 || e.code() == 401 || e.code() == 404) api.verifyTotp(request) else throw e
        }
        restore()
    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
      catch (_: Exception) { AuthState.Error("Couldn’t verify that code. Try again.", twoFactor = true) }

    private suspend fun resolveAccount(user: AuthUser): AuthState {
        val profile = json.decodeFromJsonElement(AccountProfile.serializer(), meApi.me())
        val resolved = resolveMembership(user, snapshot, profile)
        val membership = (resolved as? AuthState.SignedIn)?.business
        save(LocalAuthSnapshot(user, membership?.id, membership))
        return resolved
    }
    suspend fun clearBusiness() {
        snapshot?.let { save(LocalAuthSnapshot(it.user)) }
    }
    suspend fun selectBusiness(id: String): AuthState {
        val user = snapshot?.user ?: return AuthState.SignedOut
        val profile = try { json.decodeFromJsonElement(AccountProfile.serializer(), meApi.me()) }
        catch (e: retrofit2.HttpException) { if (e.code() == 401) return expire() else throw e }
        val business = profile.businesses.firstOrNull { it.id == id }
        save(LocalAuthSnapshot(user, business?.id, business))
        return business?.let { AuthState.SignedIn(user, it) }
            ?: AuthState.BusinessSelection(user, profile, "This business is no longer available. Choose another business.")
    }
    suspend fun createBusiness(name: String) {
        api.createBusiness(buildJsonObject { put("name", JsonPrimitive(name.trim())) })
    }
    suspend fun invitations() = api.invitations().filter { it.status == "pending" }
    suspend fun signUp(name: String, email: String, password: String) {
        api.signUp(buildJsonObject {
            put("name", JsonPrimitive(name.trim()))
            put("email", JsonPrimitive(email.trim()))
            put("password", JsonPrimitive(password))
            put("callbackURL", JsonPrimitive(APP_ORIGIN))
        })
    }
    private suspend fun expire(): AuthState {
        jar.clear()
        save(null)
        return AuthState.SignedOut
    }
    suspend fun signOut() {
        save(null)
        try { api.signOut() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
        finally { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { expire() } }
    }

    /** Better Auth always answers 200 so callers must not reveal whether the account exists. */
    suspend fun requestPasswordReset(email: String, redirectTo: String) {
        api.requestPasswordReset(PasswordResetInput(email, redirectTo).toJson())
    }

    suspend fun resetPassword(token: String, newPassword: String) {
        api.resetPassword(ResetPasswordInput(token, newPassword).toJson())
    }

    suspend fun previewInvitation(invitationId: String): InvitePreviewDto = api.invitePreview(invitationId)

    suspend fun resendVerification(email: String) = api.resendVerification(email)

    suspend fun changePassword(currentPassword: String, newPassword: String) {
        api.changePassword(buildJsonObject {
            put("currentPassword", JsonPrimitive(currentPassword))
            put("newPassword", JsonPrimitive(newPassword))
            put("revokeOtherSessions", JsonPrimitive(true))
        })
    }

    suspend fun sessions(): List<AccountSessionDto> = api.listSessions()

    suspend fun revokeOtherSessions() {
        api.revokeOtherSessions()
    }

    suspend fun revokeSession(token: String) {
        api.revokeSession(buildJsonObject { put("token", JsonPrimitive(token)) })
    }

    suspend fun passkeys(): List<PasskeyDto> = api.passkeys()

    suspend fun deletePasskey(id: String) {
        api.deletePasskey(buildJsonObject { put("id", JsonPrimitive(id)) })
    }

    suspend fun enableTwoFactorOtp(password: String) {
        api.enableTwoFactor(buildJsonObject {
            put("method", JsonPrimitive("otp"))
            put("password", JsonPrimitive(password))
        })
    }

    suspend fun disableTwoFactor(password: String) {
        api.disableTwoFactor(buildJsonObject { put("password", JsonPrimitive(password)) })
    }

    suspend fun deleteAccount(password: String) {
        api.deleteUser(buildJsonObject { put("password", JsonPrimitive(password)) })
        expire()
    }

    suspend fun acceptInvitation(invitationId: String) {
        api.acceptInvite(AcceptInviteInput(invitationId).toJson())
    }
}
