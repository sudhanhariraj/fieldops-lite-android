package com.harid.fieldopslite.feature.task.domain.model

/** Partition boundary isolating anonymous device-local tasks from authenticated accounts. */
sealed interface OwnerScope {
    /** Anonymous / pre-sign-in device-local partition; never generates sync outbox entries. */
    data object DeviceLocal : OwnerScope

    /** Authenticated user partition strictly isolated by [accountId]. */
    data class Account(val accountId: String) : OwnerScope
}
