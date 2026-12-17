package com.harid.fieldopslite.feature.task.domain.model

import java.time.Instant

/** Per-account synchronization progress state persisted across restarts. */
data class SyncMetadata(
    val ownerScope: OwnerScope.Account,
    val lastSuccessfulSyncAt: Instant?,
    val remoteCursor: String?,
    val updatedAt: Instant,
)
