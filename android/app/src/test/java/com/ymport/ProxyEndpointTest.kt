package com.ymport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProxyEndpointTest {

    @Test
    fun parsesHostAndExplicitPort() {
        assertEquals("127.0.0.1" to 8080, proxyEndpointOrNull("http://127.0.0.1:8080"))
        assertEquals("proxy.example.com" to 1080, proxyEndpointOrNull("socks5://user:pass@proxy.example.com:1080"))
    }

    @Test
    fun defaultsPortByScheme() {
        assertEquals("proxy.example.com" to 80, proxyEndpointOrNull("http://proxy.example.com"))
        assertEquals("proxy.example.com" to 443, proxyEndpointOrNull("https://proxy.example.com/path"))
        assertEquals("proxy.example.com" to 1080, proxyEndpointOrNull("socks5://proxy.example.com"))
    }

    @Test
    fun rejectsGarbage() {
        assertNull(proxyEndpointOrNull(""))
        assertNull(proxyEndpointOrNull("   "))
        assertNull(proxyEndpointOrNull("http://"))
    }
}
