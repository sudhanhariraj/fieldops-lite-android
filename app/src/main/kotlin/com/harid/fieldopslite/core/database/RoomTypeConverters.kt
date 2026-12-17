package com.harid.fieldopslite.core.database

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate

/** Room converters preserving calendar [LocalDate] strings and UTC [Instant] epoch millis. */
class RoomTypeConverters {
    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)
}
