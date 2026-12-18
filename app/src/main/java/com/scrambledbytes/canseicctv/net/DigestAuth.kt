package com.scrambledbytes.canseicctv.net

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * HTTP Basic and Digest (RFC 2617 / RFC 7616) helpers used to talk to local DVRs.
 * Implemented in pure Kotlin/JVM so it can be unit tested.
 */
object DigestAuth {

    data class Challenge(
        val scheme: String,
        val realm: String = "",
        val nonce: String = "",
        val opaque: String = "",
        val qop: String = "",
        val algorithm: String = "MD5",
        val stale: Boolean = false,
    )

    private val paramRegex = Regex("""([A-Za-z0-9_-]+)\s*=\s*(?:"((?:[^"\\]|\\.)*)"|([^,\s]+))""")
    private val secureRandom = SecureRandom()

    fun basicHeader(username: String, password: String): String {
        val token = Base64.getEncoder().encodeToString("$username:$password".toByteArray(Charsets.UTF_8))
        return "Basic $token"
    }

    fun parseChallenges(headers: List<String>): List<Challenge> {
        val result = mutableListOf<Challenge>()
        for (raw in headers) {
            val header = raw.trim()
            val space = header.indexOf(' ')
            val scheme = (if (space == -1) header else header.substring(0, space)).lowercase()
            val parameters = if (space == -1) "" else header.substring(space + 1)
            if (scheme != "digest" && scheme != "basic") continue
            val params = mutableMapOf<String, String>()
            if (scheme == "digest") {
                paramRegex.findAll(parameters).forEach { match ->
                    val name = match.groupValues[1].lowercase()
                    val value = match.groupValues[2].ifEmpty { match.groupValues[3] }
                        .replace("\\\"", "\"")
                        .replace("\\\\", "\\")
                    params[name] = value
                }
            }
            result += Challenge(
                scheme = scheme,
                realm = params["realm"].orEmpty(),
                nonce = params["nonce"].orEmpty(),
                opaque = params["opaque"].orEmpty(),
                qop = params["qop"].orEmpty(),
                algorithm = params["algorithm"]?.takeIf { it.isNotBlank() } ?: "MD5",
                stale = params["stale"].equals("true", ignoreCase = true),
            )
        }
        return result
    }

    fun digestChallenge(headers: List<String>): Challenge? =
        parseChallenges(headers).firstOrNull { it.scheme == "digest" && it.nonce.isNotEmpty() }

    fun randomCnonce(): String {
        val bytes = ByteArray(8)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Builds the value of an Authorization header for a Digest challenge.
     *
     * @param method HTTP method, e.g. GET or POST.
     * @param uri Request target (path + query) exactly as sent on the request line.
     * @param nc Nonce count, starting at 1.
     */
    fun authorization(
        method: String,
        uri: String,
        username: String,
        password: String,
        challenge: Challenge,
        nc: Int = 1,
        cnonce: String = randomCnonce(),
    ): String {
        val algorithm = challenge.algorithm.uppercase()
        val hashAlgorithm = when {
            algorithm.startsWith("SHA-256") -> "SHA-256"
            algorithm.startsWith("SHA-512-256") -> "SHA-512/256"
            else -> "MD5"
        }
        val h = { value: String -> hashHex(hashAlgorithm, value) }
        val ha1Base = h("$username:${challenge.realm}:$password")
        val ha1 = if (algorithm.endsWith("-SESS")) h("$ha1Base:${challenge.nonce}:$cnonce") else ha1Base
        val ha2 = h("$method:$uri")

        val qopOptions = challenge.qop.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val qop = when {
            qopOptions.isEmpty() -> ""
            "auth" in qopOptions -> "auth"
            else -> qopOptions.first()
        }

        val ncValue = "%08x".format(nc)
        val response = if (qop.isEmpty()) {
            h("$ha1:${challenge.nonce}:$ha2")
        } else if (qop == "auth-int") {
            val bodyHash = h("")
            h("$ha1:${challenge.nonce}:$ncValue:$cnonce:$qop:${h("$method:$uri:$bodyHash")}")
        } else {
            h("$ha1:${challenge.nonce}:$ncValue:$cnonce:$qop:$ha2")
        }

        return buildString {
            append("Digest username=\"").append(escape(username)).append("\", ")
            append("realm=\"").append(escape(challenge.realm)).append("\", ")
            append("nonce=\"").append(escape(challenge.nonce)).append("\", ")
            append("uri=\"").append(escape(uri)).append("\", ")
            append("response=\"").append(response).append("\", ")
            if (!challenge.opaque.isEmpty()) append("opaque=\"").append(escape(challenge.opaque)).append("\", ")
            append("algorithm=").append(algorithm)
            if (qop.isNotEmpty()) {
                append(", qop=").append(qop)
                append(", nc=").append(ncValue)
                append(", cnonce=\"").append(escape(cnonce)).append("\"")
            }
        }
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun hashHex(algorithm: String, value: String): String {
        val digest = MessageDigest.getInstance(algorithm).digest(value.toByteArray(Charsets.ISO_8859_1))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
