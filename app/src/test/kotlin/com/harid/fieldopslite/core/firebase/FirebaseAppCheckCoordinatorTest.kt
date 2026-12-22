package com.harid.fieldopslite.core.firebase

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FirebaseAppCheckCoordinatorTest {
    @Test
    fun `FR-001 FR-002 skips safely when Firebase is not configured`() {
        var installCalls = 0
        val coordinator =
            FirebaseAppCheckCoordinator(
                isFirebaseConfigured = { false },
                installProvider = { installCalls += 1 },
            )

        assertFalse(coordinator.initializeIfConfigured())
        assertEquals(0, installCalls)
    }

    @Test
    fun `FR-001 installs App Check exactly once when Firebase is configured`() {
        var installCalls = 0
        val coordinator =
            FirebaseAppCheckCoordinator(
                isFirebaseConfigured = { true },
                installProvider = { installCalls += 1 },
            )

        assertTrue(coordinator.initializeIfConfigured())
        assertTrue(coordinator.initializeIfConfigured())
        assertEquals(1, installCalls)
    }

    @Test
    fun `FR-002 absorbs provider initialization exceptions without crashing startup`() {
        val coordinator =
            FirebaseAppCheckCoordinator(
                isFirebaseConfigured = { true },
                installProvider = { error("Play Integrity unavailable in test environment") },
            )

        assertFalse(coordinator.initializeIfConfigured())
    }
}
