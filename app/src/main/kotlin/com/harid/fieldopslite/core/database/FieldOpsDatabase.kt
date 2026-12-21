package com.harid.fieldopslite.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.harid.fieldopslite.feature.sync.data.local.dao.ConflictSnapshotDao
import com.harid.fieldopslite.feature.sync.data.local.entity.ConflictSnapshotEntity
import com.harid.fieldopslite.feature.task.data.local.dao.PendingChangeDao
import com.harid.fieldopslite.feature.task.data.local.dao.SyncMetadataDao
import com.harid.fieldopslite.feature.task.data.local.dao.TaskDao
import com.harid.fieldopslite.feature.task.data.local.entity.PendingChangeEntity
import com.harid.fieldopslite.feature.task.data.local.entity.SyncMetadataEntity
import com.harid.fieldopslite.feature.task.data.local.entity.TaskEntity

/** Local SQLite database with exported schemas and no destructive migration fallback (`FR-017`). */
@Database(
    entities = [
        TaskEntity::class,
        PendingChangeEntity::class,
        SyncMetadataEntity::class,
        ConflictSnapshotEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(RoomTypeConverters::class)
abstract class FieldOpsDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao

    abstract fun pendingChangeDao(): PendingChangeDao

    abstract fun syncMetadataDao(): SyncMetadataDao

    abstract fun conflictSnapshotDao(): ConflictSnapshotDao
}
