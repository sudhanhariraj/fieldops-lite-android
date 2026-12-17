package com.harid.fieldopslite.feature.task.domain

import com.harid.fieldopslite.core.common.IdGenerator
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.time.Instant

/** Deterministic [DispatcherProvider] using a single test dispatcher across all pools. */
@OptIn(ExperimentalCoroutinesApi::class)
class TestDispatcherProvider(
    private val dispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(),
) : DispatcherProvider {
    override val main: CoroutineDispatcher = dispatcher
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
}

/** Deterministic [TimeProvider] for unit tests. */
class FakeTimeProvider(
    initialTime: Instant = Instant.parse("2026-12-17T10:00:00Z"),
) : TimeProvider {
    private var currentTime: Instant = initialTime

    override fun now(): Instant = currentTime

    fun advanceBySeconds(seconds: Long): Instant {
        currentTime = currentTime.plusSeconds(seconds)
        return currentTime
    }

    fun setNow(instant: Instant) {
        currentTime = instant
    }
}

/** Deterministic [IdGenerator] producing sequential test IDs. */
class FakeIdGenerator(
    private val prefix: String = "id",
) : IdGenerator {
    private var counter: Int = 0

    override fun newId(): String {
        counter += 1
        return "$prefix-$counter"
    }
}
