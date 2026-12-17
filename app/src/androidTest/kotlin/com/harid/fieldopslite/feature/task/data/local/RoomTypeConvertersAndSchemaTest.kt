package com.harid.fieldopslite.feature.task.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.harid.fieldopslite.core.database.FieldOpsDatabase
import com.harid.fieldopslite.core.database.RoomTypeConverters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
class RoomTypeConvertersAndSchemaTest {
    private val converters = RoomTypeConverters()

    @Test
    fun fr017_exportsRoomSchemaV1JsonToAndroidTestAssets() {
        val testContext = InstrumentationRegistry.getInstrumentation().context
        val schemaPath = "${FieldOpsDatabase::class.java.name}/1.json"

        testContext.assets.open(schemaPath).use { stream ->
            val content = stream.bufferedReader().readText()
            assertNotNull(content)
            assertTrue(content.contains("tasks"))
            assertTrue(content.contains("pending_changes"))
            assertTrue(content.contains("sync_metadata"))
        }
    }

    @Test
    fun fr018_preservesCalendarLocalDateAcrossTimezoneAndDstShiftsAndUtcInstant() {
        val originalTz = TimeZone.getDefault()
        try {
            val springForwardDate = LocalDate.of(2026, 3, 8)
            val fallBackDate = LocalDate.of(2026, 11, 1)

            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            val springStored = converters.fromLocalDate(springForwardDate)
            val fallStored = converters.fromLocalDate(fallBackDate)

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            assertEquals("2026-03-08", springStored)
            assertEquals("2026-11-01", fallStored)
            assertEquals(springForwardDate, converters.toLocalDate(springStored))
            assertEquals(fallBackDate, converters.toLocalDate(fallStored))

            val instant = Instant.parse("2026-03-08T09:30:00.456Z")
            assertEquals(instant, converters.toInstant(converters.fromInstant(instant)))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }
}
