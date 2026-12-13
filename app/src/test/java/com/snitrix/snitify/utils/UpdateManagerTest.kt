package com.snitrix.snitify.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateManagerTest {

    @Test
    fun parseUpdateJson_returnsNullWhenVersionNotHigher() {
        val json = """
            {
              "versionCode": 8,
              "versionName": "8.0",
              "apkSize": "4.71 MB",
              "downloadUrl": "https://github.com/snigdhkumar/snitify/releases/download/v8/snitify.apk",
              "forceUpdate": false,
              "releaseNotes": ["Bug fixes"]
            }
        """.trimIndent()

        assertNull(UpdateManager.parseUpdateJson(json, installedVersionCode = 8))
        assertNull(UpdateManager.parseUpdateJson(json, installedVersionCode = 9))
    }

    @Test
    fun parseUpdateJson_returnsUpdateInfoWhenVersionBumped() {
        val json = """
            {
              "versionCode": 9,
              "versionName": "9.0",
              "apkSize": "5.10 MB",
              "downloadUrl": "https://github.com/snigdhkumar/snitify/releases/download/v9/snitify_v9.apk",
              "forceUpdate": false,
              "releaseNotes": ["Faster onboarding", "  ", "1-tap updater"]
            }
        """.trimIndent()

        val info = UpdateManager.parseUpdateJson(json, installedVersionCode = 8)
        assertNotNull(info)
        assertEquals(9, info!!.versionCode)
        assertEquals("9.0", info.versionName)
        assertEquals("5.10 MB", info.apkSize)
        assertEquals("https://github.com/snigdhkumar/snitify/releases/download/v9/snitify_v9.apk", info.downloadUrl)
        assertFalse(info.forceUpdate)
        assertEquals(listOf("Faster onboarding", "1-tap updater"), info.releaseNotes)
    }

    @Test
    fun shouldShowUpdateDialog_respects24HourCooldownAndNewerVersion() {
        val oneHourMs = 60L * 60L * 1000L
        val twentyFourHoursMs = 24L * oneHourMs
        val dismissedAt = 1_000_000L

        // Same version skipped 2 hours ago -> do not show
        assertFalse(
            UpdateManager.shouldShowUpdateDialog(
                forceUpdate = false,
                updateVersionCode = 9,
                dismissedVersionCode = 9,
                lastDismissedMs = dismissedAt,
                nowMs = dismissedAt + 2 * oneHourMs
            )
        )

        // Same version skipped 24 hours ago -> remind again
        assertTrue(
            UpdateManager.shouldShowUpdateDialog(
                forceUpdate = false,
                updateVersionCode = 9,
                dismissedVersionCode = 9,
                lastDismissedMs = dismissedAt,
                nowMs = dismissedAt + twentyFourHoursMs
            )
        )

        // Newer version (v10) found even 1 hour after skipping v9 -> remind immediately
        assertTrue(
            UpdateManager.shouldShowUpdateDialog(
                forceUpdate = false,
                updateVersionCode = 10,
                dismissedVersionCode = 9,
                lastDismissedMs = dismissedAt,
                nowMs = dismissedAt + oneHourMs
            )
        )

        // Force update always prompts
        assertTrue(
            UpdateManager.shouldShowUpdateDialog(
                forceUpdate = true,
                updateVersionCode = 9,
                dismissedVersionCode = 9,
                lastDismissedMs = dismissedAt,
                nowMs = dismissedAt + oneHourMs
            )
        )
    }
}
