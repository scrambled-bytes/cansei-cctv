package com.scrambledbytes.canseicctv.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DigestAuthTest {

    @Test
    fun `parses digest challenge parameters`() {
        val headers = listOf(
            "Digest realm=\"DS-2DE7A425IW-AEB\", qop=\"auth\", nonce=\"abc123\", opaque=\"op4que\", stale=\"FALSE\", algorithm=MD5",
        )
        val challenge = DigestAuth.digestChallenge(headers)
        assertNotNull(challenge)
        assertEquals("DS-2DE7A425IW-AEB", challenge!!.realm)
        assertEquals("abc123", challenge.nonce)
        assertEquals("op4que", challenge.opaque)
        assertEquals("auth", challenge.qop)
        assertEquals("MD5", challenge.algorithm)
    }

    @Test
    fun `ignores basic challenges and finds digest`() {
        val headers = listOf(
            "Basic realm=\"DVR\"",
            "Digest realm=\"DVR\", nonce=\"n1\"",
        )
        val challenge = DigestAuth.digestChallenge(headers)
        assertEquals("n1", challenge?.nonce)
        assertEquals(2, DigestAuth.parseChallenges(headers).size)
    }

    @Test
    fun `returns null when no digest nonce is present`() {
        assertNull(DigestAuth.digestChallenge(listOf("Basic realm=\"DVR\"")))
        assertNull(DigestAuth.digestChallenge(emptyList()))
    }

    @Test
    fun `basic header uses base64 credentials`() {
        assertEquals("Basic YWRtaW46MTIzNDU=", DigestAuth.basicHeader("admin", "12345"))
    }

    @Test
    fun `matches RFC 2617 MD5 digest example`() {
        val challenge = DigestAuth.Challenge(
            scheme = "digest",
            realm = "testrealm@host.com",
            nonce = "dcd98b7102dd2f0e8b11d0f600bfb0c093",
            opaque = "5ccc069c403ebaf9f0171e9517f40e41",
            qop = "auth",
            algorithm = "MD5",
        )
        val header = DigestAuth.authorization(
            method = "GET",
            uri = "/dir/index.html",
            username = "Mufasa",
            password = "Circle Of Life",
            challenge = challenge,
            nc = 1,
            cnonce = "0a4f113b",
        )
        assertTrue(header.startsWith("Digest "))
        assertTrue(header.contains("response=\"6629fae49393a05397450978507c4ef1\""))
        assertTrue(header.contains("qop=auth"))
        assertTrue(header.contains("nc=00000001"))
        assertTrue(header.contains("cnonce=\"0a4f113b\""))
        assertTrue(header.contains("opaque=\"5ccc069c403ebaf9f0171e9517f40e41\""))
        assertTrue(header.contains("uri=\"/dir/index.html\""))
    }

    @Test
    fun `supports legacy digest without qop`() {
        val challenge = DigestAuth.Challenge(
            scheme = "digest",
            realm = "DVR",
            nonce = "abc",
            algorithm = "MD5",
        )
        val header = DigestAuth.authorization(
            method = "POST",
            uri = "/ISAPI/ContentMgmt/search",
            username = "admin",
            password = "secret",
            challenge = challenge,
            cnonce = "fixed",
        )
        assertTrue(header.contains("algorithm=MD5"))
        assertTrue(!header.contains("qop="))
        assertTrue(header.contains("uri=\"/ISAPI/ContentMgmt/search\""))
        // No qop means the classic H(A1:nonce:H(A2)) formula.
        val expected = md5(
            md5("admin:DVR:secret") + ":abc:" + md5("POST:/ISAPI/ContentMgmt/search"),
        )
        assertTrue(header.contains("response=\"$expected\""))
    }

    private fun md5(value: String): String =
        java.security.MessageDigest.getInstance("MD5")
            .digest(value.toByteArray(Charsets.ISO_8859_1))
            .joinToString("") { "%02x".format(it) }
}
