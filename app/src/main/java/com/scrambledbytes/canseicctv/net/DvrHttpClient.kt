package com.scrambledbytes.canseicctv.net

import com.scrambledbytes.canseicctv.data.DvrProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class HttpResponse(
    val code: Int,
    val body: ByteArray,
    val contentType: String?,
    val message: String,
) {
    fun text(): String = body.toString(Charsets.UTF_8)
}

/**
 * Tiny HTTP client with Basic and Digest authentication support for DVR CGI/ISAPI
 * endpoints. Many DVRs only implement Digest authentication correctly, so we do a
 * challenge-response round-trip when the device asks for it.
 */
class DvrHttpClient(
    private val client: OkHttpClient = defaultClient(),
) {
    suspend fun get(profile: DvrProfile, pathAndQuery: String): HttpResponse =
        execute(profile, "GET", pathAndQuery, body = null, contentType = null)

    suspend fun post(
        profile: DvrProfile,
        pathAndQuery: String,
        body: String,
        contentType: String = "application/xml; charset=utf-8",
    ): HttpResponse = execute(profile, "POST", pathAndQuery, body, contentType)

    private suspend fun execute(
        profile: DvrProfile,
        method: String,
        pathAndQuery: String,
        body: String?,
        contentType: String?,
    ): HttpResponse = withContext(Dispatchers.IO) {
        val url = buildUrl(profile, pathAndQuery)
        var authorization: String? =
            if (profile.username.isNotEmpty()) DigestAuth.basicHeader(profile.username, profile.password) else null
        var lastDigestNonce: String? = null
        var digestCount = 0

        for (attempt in 1..4) {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "CanseiCCTV/1.0 (Android)")
                .header("Accept", "*/*")
                // DVR web servers often reject a Digest-authenticated POST before
                // draining its body; forcing a fresh connection per request avoids
                // leaving stale request bytes on a reused keep-alive socket.
                .header("Connection", "close")
            if (authorization != null) builder.header("Authorization", authorization)
            if (body != null) {
                val mediaType = (contentType ?: "application/octet-stream").toMediaType()
                builder.method(method, body.toByteArray(Charsets.UTF_8).toRequestBody(mediaType))
            } else {
                builder.method(method, null)
            }

            val response = try {
                client.newCall(builder.build()).execute()
            } catch (e: SocketTimeoutException) {
                throw DvrException(
                    "The DVR at ${profile.host}:${profile.httpPort} took too long to respond. Check that it is powered on and on your network.",
                    DvrErrorKind.TIMEOUT,
                    cause = e,
                )
            } catch (e: UnknownHostException) {
                throw DvrException(
                    "Couldn't find \"${profile.host}\". Check the IP address or hostname.",
                    DvrErrorKind.UNREACHABLE,
                    cause = e,
                )
            } catch (e: ConnectException) {
                throw DvrException(
                    "Connection refused at ${profile.host}:${profile.httpPort}. Check the HTTP port and that the DVR is reachable.",
                    DvrErrorKind.UNREACHABLE,
                    cause = e,
                )
            } catch (e: NoRouteToHostException) {
                throw DvrException(
                    "No route to ${profile.host}. Make sure your phone is on the same Wi-Fi or LAN as the DVR.",
                    DvrErrorKind.UNREACHABLE,
                    cause = e,
                )
            } catch (e: IOException) {
                throw DvrException(
                    "Couldn't reach the DVR at ${profile.host}:${profile.httpPort}. Make sure you're on the same local network.",
                    DvrErrorKind.UNREACHABLE,
                    cause = e,
                )
            }

            var retryAuthorization: String? = null
            try {
                val bytes = if (response.code == 204) ByteArray(0) else (response.body?.bytes() ?: ByteArray(0))
                if (response.code == 401 || response.code == 407) {
                    val challenge = DigestAuth.digestChallenge(response.headers.values("WWW-Authenticate"))
                    if (challenge != null && challenge.nonce != lastDigestNonce) {
                        lastDigestNonce = challenge.nonce
                        digestCount += 1
                        retryAuthorization = DigestAuth.authorization(
                            method = method,
                            uri = response.request.url.encodedPath + (response.request.url.encodedQuery?.let { "?$it" } ?: ""),
                            username = profile.username,
                            password = profile.password,
                            challenge = challenge,
                            nc = digestCount,
                        )
                    }
                }
                if (retryAuthorization == null) {
                    return@withContext HttpResponse(
                        code = response.code,
                        body = bytes,
                        contentType = response.header("Content-Type"),
                        message = response.message,
                    )
                }
            } finally {
                response.close()
            }
            authorization = retryAuthorization
        }
        throw DvrException("Sign-in failed. Check the DVR username and password.", DvrErrorKind.AUTH)
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followSslRedirects(false)
            .build()

        fun buildUrl(profile: DvrProfile, pathAndQuery: String): String {
            val host = StreamUrls.hostForUri(profile.host)
            val path = if (pathAndQuery.startsWith("/")) pathAndQuery else "/$pathAndQuery"
            return "http://$host:${profile.httpPort}$path"
        }
    }
}
