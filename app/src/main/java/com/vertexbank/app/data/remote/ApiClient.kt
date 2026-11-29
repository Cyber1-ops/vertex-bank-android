package com.vertexbank.app.data.remote

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.vertexbank.app.BuildConfig
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.util.Outcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Builds the Retrofit service. The web backend keeps the logged-in user in an HTTP session
 * (JSESSIONID cookie), exactly like the browser version, so we persist cookies in SessionManager.
 */
object ApiClient {

    fun create(session: SessionManager): VertexApi {
        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }

        val client = OkHttpClient.Builder()
            .cookieJar(SessionCookieJar(session))
            .addInterceptor(logging)
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                val path = chain.request().url.encodedPath
                // 401 on anything except login/logout = our server session is no longer valid.
                if (response.code == 401 && !path.endsWith("/api/login") && !path.endsWith("/api/logout") &&
                    session.isLoggedIn
                ) {
                    SessionEvents.notifyExpired()
                }
                response
            }
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        val baseUrl = session.serverUrl.let { if (it.endsWith("/")) it else "$it/" }

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(VertexApi::class.java)
    }

    private class SessionCookieJar(private val session: SessionManager) : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (cookies.isEmpty()) return
            val byName = loadAll(url).associateBy { it.name }.toMutableMap()
            cookies.forEach { byName[it.name] = it }
            session.cookies = byName.values.map { it.toString() }.toSet()
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            loadAll(url).filter { it.matches(url) }

        private fun loadAll(url: HttpUrl): List<Cookie> =
            session.cookies.mapNotNull { Cookie.parse(url, it) }
    }
}

/**
 * Runs a backend call on the IO dispatcher and converts every failure into a readable
 * Outcome.Error, so a missing server can never crash the app.
 */
suspend fun <T> safeApiCall(call: suspend () -> T): Outcome<T> = withContext(Dispatchers.IO) {
    try {
        Outcome.Success(call())
    } catch (e: HttpException) {
        if (e.code() == 401) Outcome.Error("Your server session has expired. Please log in again.")
        else Outcome.Error("Server error (${e.code()}). Please try again.")
    } catch (e: IOException) {
        Outcome.Error("Cannot reach the Vertex Bank server. Check the server address in Settings.")
    } catch (e: JsonDataException) {
        Outcome.Error("Unexpected answer from the server.")
    } catch (e: JsonEncodingException) {
        Outcome.Error("Unexpected answer from the server.")
    } catch (e: CancellationException) {
        throw e // never swallow coroutine cancellation
    } catch (e: IllegalArgumentException) {
        Outcome.Error("Invalid server address.")
    } catch (e: Exception) {
        Outcome.Error("Something went wrong talking to the server.")
    }
}
