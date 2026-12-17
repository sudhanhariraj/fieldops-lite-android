package com.harid.fieldopslite.core.common

import java.time.Instant

/** Pure Kotlin clock abstraction returning UTC [Instant] values for deterministic testing. */
interface TimeProvider {
    fun now(): Instant
}
