package com.harid.fieldopslite.feature.task.data.mapper

import com.harid.fieldopslite.feature.task.data.local.entity.SyncMetadataEntity
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import java.time.Instant

fun SyncMetadata.toEntity(): SyncMetadataEntity = SyncMetadataEntity(
    ownerKey = OwnerScopeMapper.toStorageKey(ownerScope),
    lastSuccessfulSyncEpochMs = lastSuccessfulSyncAt?.toEpochMilli(),
    remoteCursor = remoteCursor,
    updatedAtEpochMs = updatedAt.toEpochMilli(),
)

fun SyncMetadataEntity.toDomain(): SyncMetadata = SyncMetadata(
    ownerScope = OwnerScopeMapper.toAccountDomain(ownerKey),
    lastSuccessfulSyncAt = lastSuccessfulSyncEpochMs?.let(Instant::ofEpochMilli),
    remoteCursor = remoteCursor,
    updatedAt = Instant.ofEpochMilli(updatedAtEpochMs),
)
