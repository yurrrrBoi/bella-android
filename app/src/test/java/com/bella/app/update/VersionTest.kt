package com.bella.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun newerPatchRelease() {
        assertTrue(Version.isNewer("v0.2.0-android", "0.1.1"))
    }

    @Test
    fun sameVersionIsNotNewer() {
        assertFalse(Version.isNewer("v0.2.0-android", "0.2.0"))
    }

    @Test
    fun olderReleaseIsNotNewer() {
        assertFalse(Version.isNewer("v0.1.1-android", "0.2.0"))
    }

    @Test
    fun handlesMissingComponents() {
        assertTrue(Version.isNewer("1.0", "0.9.9"))
    }
}
