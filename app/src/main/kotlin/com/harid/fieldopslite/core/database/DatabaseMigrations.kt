package com.harid.fieldopslite.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Explicit Room migrations preserving persisted user tasks, outbox entries, and sync metadata. */
object DatabaseMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE sync_metadata ADD COLUMN last_sync_status TEXT NOT NULL DEFAULT 'IDLE'",
            )
            db.execSQL(
                "ALTER TABLE sync_metadata ADD COLUMN last_sync_error TEXT",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `task_conflicts` (
                    `conflict_id` TEXT NOT NULL,
                    `owner_key` TEXT NOT NULL,
                    `task_id` TEXT NOT NULL,
                    `detected_at_epoch_ms` INTEGER NOT NULL,
                    `local_title` TEXT NOT NULL,
                    `local_description` TEXT NOT NULL,
                    `local_priority` TEXT NOT NULL,
                    `local_status` TEXT NOT NULL,
                    `local_due_date` TEXT,
                    `local_created_at_epoch_ms` INTEGER NOT NULL,
                    `local_updated_at_epoch_ms` INTEGER NOT NULL,
                    `local_deleted_at_epoch_ms` INTEGER,
                    `local_revision` INTEGER NOT NULL,
                    `remote_title` TEXT NOT NULL,
                    `remote_description` TEXT NOT NULL,
                    `remote_priority` TEXT NOT NULL,
                    `remote_status` TEXT NOT NULL,
                    `remote_due_date` TEXT,
                    `remote_created_at_epoch_ms` INTEGER NOT NULL,
                    `remote_updated_at_epoch_ms` INTEGER NOT NULL,
                    `remote_deleted_at_epoch_ms` INTEGER,
                    `remote_revision` INTEGER NOT NULL,
                    `remote_server_updated_at_epoch_ms` INTEGER NOT NULL,
                    `remote_last_operation_id` TEXT NOT NULL,
                    PRIMARY KEY(`conflict_id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_task_conflicts_owner_key_task_id` " +
                    "ON `task_conflicts` (`owner_key`, `task_id`)",
            )
        }
    }
}
