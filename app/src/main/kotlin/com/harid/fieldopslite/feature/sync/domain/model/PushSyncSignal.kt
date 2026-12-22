package com.harid.fieldopslite.feature.sync.domain.model

/** Pure-Kotlin domain signal extracted from an incoming silent remote-change wakeup (`FR-003`). */
data class PushSyncSignal(
    val targetAccountId: String,
    val reason: String? = null,
)
