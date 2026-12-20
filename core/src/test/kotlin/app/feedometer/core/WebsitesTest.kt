package app.feedometer.core

import app.feedometer.core.rules.Websites
import org.junit.Assert.*
import org.junit.Test

class WebsitesTest {
    @Test fun normalizesOnlyHosts() {
        assertEquals("youtube.com", Websites.host("https://www.YouTube.com/shorts/123?q=test"))
        assertEquals("instagram.com", Websites.host("instagram.com"))
        assertEquals("xn--bcher-kva.de", Websites.host("bücher.de"))
    }
    @Test fun rejectsSearchTextCredentialsPortsAndNonWebSchemes() {
        for (value in listOf("hello world", "javascript:alert(1)", "https://user:pass@example.com", "https://example.com:443", "localhost", "127.0.0.1", "https://", "not a url")) {
            assertNull(value, Websites.host(value))
        }
    }
    @Test fun boundariesDoNotBlockUnrelatedHosts() {
        assertTrue(Websites.matches("m.youtube.com", "youtube.com"))
        assertTrue(Websites.matches("youtube.com", "youtube.com"))
        assertFalse(Websites.matches("notyoutube.com", "youtube.com"))
        assertFalse(Websites.matches("youtube.com.evil.test", "youtube.com"))
    }
}
