package com.harid.fieldopslite.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies Room schema `v1 -> v2` migration preserves existing data (`FR-007`, `FR-012`, `SC-007`). */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    private val testDbName = "migration-test-db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        FieldOpsDatabase::class.java,
    )

    @Test
    fun migrate1To2_FR007_FR012_SC007_preservesExistingTablesAndAddsTaskConflicts() {
        helper.createDatabase(testDbName, 1).apply {
            execSQL(
                """
                INSERT INTO tasks (
                    id, owner_key, title, description, priority, status, due_date,
                    created_at_epoch_ms, updated_at_epoch_ms, deleted_at_epoch_ms, revision
                ) VALUES (
                    't-1', 'account:uid-1', 'Inspect meter', 'Building A', 'HIGH', 'TODO', '2026-12-30',
                    1000, 2000, NULL, 1
                )
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO pending_changes (
                    operation_id, owner_key, task_id, operation_type, base_revision, sequence_number,
                    title, description, priority, status, due_date, deleted_at_epoch_ms,
                    created_at_epoch_ms, updated_at_epoch_ms, attempt_count, sync_status
                ) VALUES (
                    'op-1', 'account:uid-1', 't-1', 'UPDATE', 1, 1,
                    'Inspect meter', 'Building A', 'HIGH', 'IN_PROGRESS', '2026-12-30', NULL,
                    1500, 2000, 0, 'PENDING'
                )
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO sync_metadata (
                    owner_key, last_successful_sync_epoch_ms, remote_cursor, updated_at_epoch_ms
                ) VALUES (
                    'account:uid-1', 1500, 'v1:100:0:dC0x', 2000
                )
                """.trimIndent(),
            )
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(
            testDbName,
            2,
            true,
            DatabaseMigrations.MIGRATION_1_2,
        )

        migratedDb.query("SELECT title, revision FROM tasks WHERE id = 't-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Inspect meter", cursor.getString(0))
            assertEquals(1L, cursor.getLong(1))
        }

        migratedDb.query(
            "SELECT remote_cursor, last_sync_status, last_sync_error FROM sync_metadata WHERE owner_key = 'account:uid-1'",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("v1:100:0:dC0x", cursor.getString(0))
            assertEquals("IDLE", cursor.getString(1))
            assertNull(cursor.getString(2))
        }

        migratedDb.execSQL(
            """
            INSERT INTO task_conflicts (
                conflict_id, owner_key, task_id, detected_at_epoch_ms,
                local_title, local_description, local_priority, local_status, local_due_date,
                local_created_at_epoch_ms, local_updated_at_epoch_ms, local_deleted_at_epoch_ms, local_revision,
                remote_title, remote_description, remote_priority, remote_status, remote_due_date,
                remote_created_at_epoch_ms, remote_updated_at_epoch_ms, remote_deleted_at_epoch_ms, remote_revision,
                remote_server_updated_at_epoch_ms, remote_last_operation_id
            ) VALUES (
                'c-1', 'account:uid-1', 't-1', 3000,
                'Local', '', 'HIGH', 'IN_PROGRESS', NULL, 1000, 2000, NULL, 1,
                'Remote', '', 'MEDIUM', 'COMPLETED', NULL, 1000, 2500, NULL, 2, 2500, 'op-r'
            )
            """.trimIndent(),
        )
        migratedDb.query("SELECT task_id, remote_revision FROM task_conflicts WHERE conflict_id = 'c-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("t-1", cursor.getString(0))
            assertEquals(2L, cursor.getLong(1))
        }
        migratedDb.close()
    }
}
