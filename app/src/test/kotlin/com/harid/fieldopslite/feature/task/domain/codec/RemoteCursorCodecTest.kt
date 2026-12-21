package com.harid.fieldopslite.feature.task.domain.codec

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class RemoteCursorCodecTest {
    private val codec = RemoteCursorCodec()

    @Test
    fun `FR-013 US1 SC-001 encodes and decodes timestamp with nanoseconds and special taskId losslessly`() {
        val timestamp = Instant.ofEpochSecond(1_797_936_000L, 123_456_789L)
        val taskId = "task:alpha_123-xyz"

        val encoded = codec.encode(timestamp, taskId)
        val decoded = codec.decode(encoded)

        assertTrue(decoded is AppOutcome.Success<*>)
        val value = (decoded as AppOutcome.Success).value
        assertEquals(timestamp, value.serverUpdatedAt)
        assertEquals(taskId, value.taskId)
    }

    @Test
    fun `FR-013 rejects malformed or tampered cursor strings with InvalidCursor`() {
        val malformedCursors = listOf(
            "",
            "v2:100:0:dGFzay0x",
            "v1:not-a-number:0:dGFzay0x",
            "v1:100:1000000000:dGFzay0x",
            "v1:100:-1:dGFzay0x",
            "v1:100:0:!!!",
            "v1:100:0:",
        )

        malformedCursors.forEach { raw ->
            val result = codec.decode(RemoteTaskCursor(raw))
            assertEquals(AppOutcome.Failure(RemoteTaskError.InvalidCursor), result)
        }
    }

    @Test
    fun `FR-012 SC-006 evaluates staleness for optional retention horizon without breaking permanent retention`() {
        val now = Instant.parse("2026-12-21T12:00:00Z")
        val oldCursor = DecodedRemoteCursor(
            serverUpdatedAt = Instant.parse("2026-11-01T12:00:00Z"),
            taskId = "task-1",
        )
        val freshCursor = DecodedRemoteCursor(
            serverUpdatedAt = Instant.parse("2026-12-10T12:00:00Z"),
            taskId = "task-2",
        )

        // Permanent retention (null) supports arbitrary offline duration cleanly
        assertFalse(codec.isStale(oldCursor, now, retentionHorizonDays = null))
        // With 30-day optional TTL horizon, 50-day-old cursor triggers recovery
        assertTrue(codec.isStale(oldCursor, now, retentionHorizonDays = 30))
        // 11-day-old cursor stays valid inside 30-day window
        assertFalse(codec.isStale(freshCursor, now, retentionHorizonDays = 30))
    }
}
