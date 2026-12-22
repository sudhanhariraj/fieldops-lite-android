package com.harid.fieldopslite.feature.sync.data.push

import com.harid.fieldopslite.feature.sync.domain.model.PushSyncSignal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PushSyncPayloadParserTest {
    private val parser = PushSyncPayloadParser()

    @Test
    fun `FR-003 parses valid sync_tasks data message safely`() {
        val parsed =
            parser.parse(
                mapOf(
                    "type" to "sync_tasks",
                    "ownerId" to " uid-a ",
                    "reason" to "remote_update",
                ),
            )
        assertEquals(
            PushSyncSignal(targetAccountId = "uid-a", reason = "remote_update"),
            parsed,
        )
    }

    @Test
    fun `FR-003 ignores unrelated or missing owner payloads cleanly`() {
        assertNull(parser.parse(emptyMap()))
        assertNull(parser.parse(mapOf("type" to "marketing", "ownerId" to "uid-a")))
        assertNull(parser.parse(mapOf("type" to "sync_tasks", "ownerId" to "   ")))
    }
}
