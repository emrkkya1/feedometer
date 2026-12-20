package app.feedometer.core

import app.feedometer.core.updates.ReleaseVersion
import org.junit.Assert.*
import org.junit.Test

class ReleaseVersionTest {
    @Test fun numericOrderingMatchesAndroidCode() {
        assertTrue(ReleaseVersion.parse("0.0.10")!! > ReleaseVersion.parse("0.0.2")!!)
        assertEquals(2L, ReleaseVersion.parse("0.0.2")!!.code)
    }
    @Test fun invalidOrPreReleaseVersionsAreRejected() {
        for (value in listOf("v0.0.2", "0.0.0", "0.0.2-rc1", "00.0.2", "2000.0.0", "0.1000.0", "99999999999999.0.0")) assertNull(value, ReleaseVersion.parse(value))
    }
}
