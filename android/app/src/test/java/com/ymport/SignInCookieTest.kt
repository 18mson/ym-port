package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignInCookieTest {

    @Test
    fun dropsDeviceBoundSessionCookiesOnly() {
        val raw = "SID=abc; SAPISID=xyz; __Secure-1PSIDRTS=bound1; __Secure-3PSIDRTS=bound3; HSID=h"
        assertEquals("SID=abc; SAPISID=xyz; HSID=h", harvestedCookieHeader(raw))
    }

    @Test
    fun findsSessionCookie() {
        val header = harvestedCookieHeader("SAPISID=xyz; SID=abc")
        assertTrue(cookieHeaderHas(header, "SAPISID"))
        assertFalse(cookieHeaderHas(header, "sp_dc"))
        assertEquals("xyz", cookieHeaderValue(header, "SAPISID"))
        assertNull(cookieHeaderValue(header, "missing"))
    }

    @Test
    fun blankAndEmptyPairsDropped() {
        assertEquals("SID=abc", harvestedCookieHeader(" ; SID=abc; "))
        assertEquals("", harvestedCookieHeader(""))
    }
}
