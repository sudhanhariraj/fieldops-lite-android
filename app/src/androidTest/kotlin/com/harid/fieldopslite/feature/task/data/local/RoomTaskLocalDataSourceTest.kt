package com.harid.fieldopslite.feature.task.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.harid.fieldopslite.core.database.FieldOpsDatabase
import com.harid.fieldopslite.core.dispatchers.DefaultDispatcherProvider
import com.harid.fieldopslite.feature.task.data.datasource.OutboxReconciler
import com.harid.fieldopslite.feature.task.data.datasource.RoomTaskLocalDataSource
import com.harid.fieldopslite.feature.task.data.mapper.OwnerScopeMapper
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.SyncMetadata
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RoomTaskLocalDataSourceTest {
    private lateinit var context: Context
    private lateinit var database: FieldOpsDatabase
    private lateinit var dataSource: RoomTaskLocalDataSource

    private val accountA = OwnerScope.Account("user-a")
    private val t0 = Instant.parse("2026-12-17T08:00:00Z")
    private val t1 = Instant.parse("2026-12-17T08:05:00Z")
    private val t2 = Instant.parse("2026-12-17T08:10:00Z")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FieldOpsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataSource = createDataSource(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun createDataSource(db: FieldOpsDatabase) = RoomTaskLocalDataSource(
        database = db,
        taskDao = db.taskDao(),
        pendingChangeDao = db.pendingChangeDao(),
        syncMetadataDao = db.syncMetadataDao(),
        outboxReconciler = OutboxReconciler(),
        dispatcherProvider = DefaultDispatcherProvider(),
    )

    private fun sampleTask(
        id: String,
        ownerScope: OwnerScope = accountA,
        revision: Long = 0L,
        title: String = "Check generator",
    ) = Task(
        id = id,
        ownerScope = ownerScope,
        title = title,
        description = "Fuel level",
        priority = TaskPriority.HIGH,
        status = TaskStatus.TODO,
        dueDate = LocalDate.of(2026, 12, 24),
        createdAt = t0,
        updatedAt = t0,
        deletedAt = null,
        revision = revision,
    )

    @Test
    fun fr008_fr009_fr010_us1_sc003_atomicCoalescingAndTombstonePreservationInSqlite() = runBlocking {
        val unsynced = sampleTask(id = "task-unsynced", revision = 0L)
        dataSource.createTaskAtomically(unsynced, outboxOperationId = "op-1")
        dataSource.updateTaskAtomically(
            ownerScope = accountA,
            taskId = "task-unsynced",
            updatedAt = t1,
            outboxOperationId = "op-2",
        ) { it.copy(title = "Edited unsynced", status = TaskStatus.IN_PROGRESS) }

        val pendingAfterEdit = dataSource.getPendingChanges(accountA)
        assertEquals(1, pendingAfterEdit.size)
        assertEquals(PendingOperationType.CREATE, pendingAfterEdit.first().operationType)
        assertEquals("Edited unsynced", pendingAfterEdit.first().title)

        assertTrue(
            dataSource.deleteTaskAtomically(
                ownerScope = accountA,
                taskId = "task-unsynced",
                deletedAt = t2,
                outboxOperationId = "op-3",
            ),
        )
        assertEquals(emptyList<Task>(), dataSource.observeActiveTasks(accountA).first())
        assertEquals(0, dataSource.getPendingChanges(accountA).size)

        val tombstoneEntity = database.taskDao().getTaskIncludingDeleted(
            ownerKey = OwnerScopeMapper.toStorageKey(accountA),
            taskId = "task-unsynced",
        )
        assertNotNull(tombstoneEntity)
        assertEquals(t2.toEpochMilli(), tombstoneEntity?.deletedAtEpochMs)
    }

    @Test
    fun fr009_fr017_us1_sc003_rollsBackTaskAndOutboxOnMidTransactionFailure() = runBlocking {
        val task = sampleTask(id = "task-tx", revision = 1L)
        dataSource.createTaskAtomically(task, outboxOperationId = "op-create")

        var caught = false
        try {
            dataSource.updateTaskAtomically(
                ownerScope = accountA,
                taskId = "task-tx",
                updatedAt = t1,
                outboxOperationId = "op-fail",
            ) {
                error("Simulated interruption")
            }
        } catch (_: IllegalStateException) {
            caught = true
        }

        assertTrue(caught)
        val reloaded = dataSource.getTaskById(accountA, "task-tx")
        assertEquals("Check generator", reloaded?.title)
        assertEquals(1, dataSource.getPendingChanges(accountA).size)
        assertEquals(PendingOperationType.CREATE, dataSource.getPendingChanges(accountA).first().operationType)
    }

    @Test
    fun fr007_us1_sc002_preservesTasksTombstonesOutboxAndSyncMetadataAcrossDbReopen() = runBlocking {
        val dbName = "fieldops_restart_test.db"
        val dbFile = context.getDatabasePath(dbName)
        if (dbFile.exists()) dbFile.delete()
        File("${dbFile.absolutePath}-wal").delete()
        File("${dbFile.absolutePath}-shm").delete()

        val firstDb = Room.databaseBuilder(context, FieldOpsDatabase::class.java, dbName).build()
        try {
            val firstDs = createDataSource(firstDb)
            firstDs.createTaskAtomically(sampleTask(id = "task-keep"), outboxOperationId = "op-keep")
            firstDs.createTaskAtomically(sampleTask(id = "task-del"), outboxOperationId = "op-del")
            firstDs.deleteTaskAtomically(accountA, "task-del", deletedAt = t1, outboxOperationId = "op-del2")
            firstDs.saveSyncMetadata(
                SyncMetadata(
                    ownerScope = accountA,
                    lastSuccessfulSyncAt = t1,
                    remoteCursor = "cursor-42",
                    updatedAt = t1,
                ),
            )
        } finally {
            firstDb.close()
        }

        val reopenedDb = Room.databaseBuilder(context, FieldOpsDatabase::class.java, dbName).build()
        try {
            val reopenedDs = createDataSource(reopenedDb)
            val active = reopenedDs.observeActiveTasks(accountA).first()
            assertEquals(1, active.size)
            assertEquals("task-keep", active.first().id)

            val deletedRow = reopenedDb.taskDao().getTaskIncludingDeleted(
                ownerKey = OwnerScopeMapper.toStorageKey(accountA),
                taskId = "task-del",
            )
            assertNotNull(deletedRow?.deletedAtEpochMs)

            val pending = reopenedDs.getPendingChanges(accountA)
            assertEquals(1, pending.size)
            assertEquals("op-keep", pending.first().operationId)

            val metadata = reopenedDs.getSyncMetadata(accountA)
            assertEquals("cursor-42", metadata?.remoteCursor)
            assertNull(reopenedDs.getSyncMetadata(OwnerScope.Account("other")))
        } finally {
            reopenedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun fr012_fr013_fr014_fr015_fr016_us4_sc006_isolatesDeviceLocalAndAccountsInSqlite() = runBlocking {
        val accountB = OwnerScope.Account("user-b")
        val localTask = sampleTask(id = "local-1", ownerScope = OwnerScope.DeviceLocal, title = "Local work")
        val taskA = sampleTask(id = "a-1", ownerScope = accountA, title = "Account A work")
        val taskB = sampleTask(id = "b-1", ownerScope = accountB, title = "Account B work")

        dataSource.createTaskAtomically(localTask, outboxOperationId = "op-ignored")
        dataSource.updateTaskAtomically(
            ownerScope = OwnerScope.DeviceLocal,
            taskId = "local-1",
            updatedAt = t1,
            outboxOperationId = "op-ignored-2",
        ) { it.copy(title = "Local work updated") }

        dataSource.createTaskAtomically(taskA, outboxOperationId = "op-a")
        dataSource.createTaskAtomically(taskB, outboxOperationId = "op-b")

        // DeviceLocal never writes to pending_changes table
        assertEquals(
            emptyList<Any>(),
            database.pendingChangeDao().getByOwner(OwnerScopeMapper.toStorageKey(OwnerScope.DeviceLocal)),
        )
        assertEquals(emptyList<Any>(), dataSource.getPendingChanges(OwnerScope.DeviceLocal))

        // Cross-partition reads & mutations are strictly isolated
        assertEquals(listOf("local-1"), dataSource.observeActiveTasks(OwnerScope.DeviceLocal).first().map { it.id })
        assertEquals(listOf("a-1"), dataSource.observeActiveTasks(accountA).first().map { it.id })
        assertEquals(listOf("b-1"), dataSource.observeActiveTasks(accountB).first().map { it.id })
        assertNull(dataSource.getTaskById(accountA, "local-1"))
        assertNull(dataSource.getTaskById(accountA, "b-1"))
        assertEquals(false, dataSource.deleteTaskAtomically(accountB, "a-1", t2, "op-x"))

        // Account A task and pending change remain untouched after cross-account attempts
        assertNotNull(dataSource.getTaskById(accountA, "a-1"))
        assertEquals(listOf("op-a"), dataSource.getPendingChanges(accountA).map { it.operationId })
        assertEquals(listOf("op-b"), dataSource.getPendingChanges(accountB).map { it.operationId })
    }

    @Test
    fun fr007_us3_deleteAfterFailedUpdateCoalescesWithoutDuplicateOutboxAndClearsConflict() = runBlocking {
        val ownerKey = OwnerScopeMapper.toStorageKey(accountA)
        dataSource.createTaskAtomically(
            sampleTask(id = "task-fail-del", revision = 2L).copy(revision = 2L),
            outboxOperationId = "op-seed",
        )
        database.pendingChangeDao().deleteByOperationId("op-seed")
        database.pendingChangeDao().upsert(
            com.harid.fieldopslite.feature.task.data.local.entity.PendingChangeEntity(
                operationId = "op-failed",
                ownerKey = ownerKey,
                taskId = "task-fail-del",
                operationType = PendingOperationType.UPDATE.name,
                baseRevision = 2L,
                sequenceNumber = 20L,
                title = "Stale edit",
                description = "",
                priority = TaskPriority.HIGH.name,
                status = TaskStatus.IN_PROGRESS.name,
                dueDate = null,
                deletedAtEpochMs = null,
                createdAtEpochMs = t0.toEpochMilli(),
                updatedAtEpochMs = t1.toEpochMilli(),
                attemptCount = 2,
                syncStatus = com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus.FAILED.name,
            ),
        )

        val deleted = dataSource.deleteTaskAtomically(
            ownerScope = accountA,
            taskId = "task-fail-del",
            deletedAt = t2,
            outboxOperationId = "op-del-after-fail",
        )

        assertTrue(deleted)
        val pending = dataSource.getPendingChanges(accountA)
        assertEquals(1, pending.size)
        assertEquals(PendingOperationType.DELETE, pending.single().operationType)
        assertEquals(
            com.harid.fieldopslite.feature.task.domain.model.PendingChangeStatus.PENDING,
            pending.single().syncStatus,
        )
        assertEquals(0, pending.single().attemptCount)
    }
}
