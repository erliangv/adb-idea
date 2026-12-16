package com.developerphil.adbidea.adb.command

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigateToResumedActivityTest {
    @Test fun prefersTopResumedAndExpandsRelativeNames() {
        val lines = listOf(
            "    mResumedActivity: ActivityRecord{abcdef u0 com.example.app/.Other t4}",
            "    topResumedActivity=ActivityRecord{0123ab u10 com.example.app/.MainActivity t3}"
        )
        assertEquals("com.example.app.MainActivity", findResumedActivity(lines, "com.example.app"))
    }

    @Test fun supportsQualifiedClassWithDifferentNamespace() {
        val lines = listOf("ResumedActivity: ActivityRecord{deadbeef u0 com.example.debug/com.example.MainActivity t10}")
        assertEquals("com.example.MainActivity", findResumedActivity(lines, "com.example.debug"))
    }

    @Test fun ignoresOtherPackagesAndUnrelatedRecords() {
        val lines = listOf(
            "topResumedActivity=ActivityRecord{0123 u0 com.example.other/.MainActivity t3}",
            "lastPausedActivity=ActivityRecord{abcd u0 com.example.app/.MainActivity t4}",
            "mResumedActivity: null"
        )
        assertNull(findResumedActivity(lines, "com.example.app"))
    }
}
