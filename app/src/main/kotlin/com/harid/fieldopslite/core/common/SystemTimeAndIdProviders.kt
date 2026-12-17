package com.harid.fieldopslite.core.common

import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/** Production [TimeProvider] backed by [Instant.now]. */
class SystemTimeProvider
@Inject
constructor() : TimeProvider {
    override fun now(): Instant = Instant.now()
}

/** Production [IdGenerator] backed by random UUID strings. */
class UuidIdGenerator
@Inject
constructor() : IdGenerator {
    override fun newId(): String = UUID.randomUUID().toString()
}
