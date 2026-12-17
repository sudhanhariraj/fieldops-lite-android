package com.harid.fieldopslite.core.common

/** Pure Kotlin identifier generator abstraction for deterministic task and outbox IDs. */
interface IdGenerator {
    fun newId(): String
}
