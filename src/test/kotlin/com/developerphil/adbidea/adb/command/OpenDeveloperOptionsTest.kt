package com.developerphil.adbidea.adb.command

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenDeveloperOptionsTest {
    @Test fun reportsSuccessForCompletedLaunch() {
        assertTrue(developerOptionsOpened(listOf("Starting: Intent { act=... }", "Status: ok")))
    }

    @Test fun reportsFailureForUnavailableOrTimedOutSettings() {
        assertFalse(developerOptionsOpened(listOf("Error: Activity not started")))
        assertFalse(developerOptionsOpened(listOf("Status: timeout")))
        assertFalse(developerOptionsOpened(listOf("Status: ok", "Error: denied")))
    }
}
