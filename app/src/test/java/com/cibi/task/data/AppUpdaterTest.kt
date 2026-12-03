package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test fun comparesVersionComponents() {
        assertTrue(isNewerVersion("0.10.0", "0.9.9"))
        assertFalse(isNewerVersion("0.1.0", "0.1.0"))
        assertFalse(isNewerVersion("0.1.0", "0.2.0"))
    }

    @Test fun selectsPublishedApk() {
        val release =
            parseRelease(
                """{"tag_name":"v0.2.0","body":"Notes","assets":[{"name":"cnot-0.2.0.apk","browser_download_url":"https://example.test/cnot.apk"}]}""",
            )
        assertEquals("0.2.0", release?.version)
        assertEquals("https://example.test/cnot.apk", release?.apkUrl)
    }
}
