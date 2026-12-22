package com.harid.fieldopslite.feature.sync.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.harid.fieldopslite.core.database.FieldOpsDatabase
import com.harid.fieldopslite.core.dispatchers.DefaultDispatcherProvider
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionChoice
import com.harid.fieldopslite.feature.sync.domain.model.ConflictResolutionError
import com.harid.fieldopslite.feature.task.data.mapper.OwnerScopeMapper
import com.harid.fieldopslite.feature.task.data.mapper.toEntity
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.PendingOperationType
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.model.Task
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class RoomSyncLocalStoreConflictTest {
    private lateinit var database: FieldOpsDatabase
    private lateinit var store: RoomSyncLocalStore
    private val account = OwnerScope.Account("uid-room")
    private val t0 = Instant.parse("2026-12-20T08:00:00Z")
    private val t1 = Instant.parse("2026-12-21T09:00:00Z")
    private val now = Instant.parse("2026-12-21T12:00:00Z")

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FieldOpsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = RoomSyncLocalStore(
            database = database,
            taskDao = database.taskDao(),
            pendingChangeDao = database.pendingChangeDao(),
            syncMetadataDao = database.syncMetadataDao(),
            conflictSnapshotDao = database.conflictSnapshotDao(),
            dispatcherProvider = DefaultDispatcherProvider(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun fr003_fr004_sc002_sc004_roomConflictResolutionTransactionsAreAtomicAndPreserveTombstones() = runBlocking {
        val remoteDeletedTask = Task(
            id = "task-orig",
            ownerScope = account,
            title = "Remote deleted",
            description = "",
            priority = TaskPriority.LOW,
            status = TaskStatus.TODO,
            dueDate = null,
            createdAt = t0,
            updatedAt = t1,
            deletedAt = t1,
            revision = 7L,
        )
        val localTask = Task(
            id = "task-orig",
            ownerScope = account,
            title = "Local edited",
            description = "Saved work",
            priority = TaskPriority.HIGH,
            status = TaskStatus.IN_PROGRESS,
            dueDate = null,
            createdAt = t0,
            updatedAt = t1,
            deletedAt = null,
            revision = 6L,
        )
        database.taskDao().upsertTask(localTask.toEntity())
        store.recordConflictAndClearOutbox(
            ownerScope = account,
            conflictId = "c-orig",
            operationIdToClear = null,
            remoteRecord = RemoteTaskRecord(remoteDeletedTask, t1, "op-r7"),
            detectedAt = t1,
        )

        val outcome = store.resolveConflictAtomically(
            ownerScope = account,
            taskId = "task-orig",
            choice = ConflictResolutionChoice.SaveAsNewTask(
                TaskDraft(
                    title = "Local edited",
                    description = "Saved work",
                    priority = TaskPriority.HIGH,
                    status = TaskStatus.IN_PROGRESS,
                    dueDate = null,
                ),
            ),
            newOperationId = "op-create-new",
            newTaskId = "task-fresh-uuid",
            now = now,
        )

        assertTrue(outcome is com.harid.fieldopslite.core.common.AppOutcome.Success)
        assertFalse(store.hasConflict(account, "task-orig"))

        val tombstonedOrig = store.getTaskIncludingDeleted(account, "task-orig")!!
        assertNotNull(tombstonedOrig.deletedAt)
        assertEquals(7L, tombstonedOrig.revision)

        val createdNew = store.getTaskIncludingDeleted(account, "task-fresh-uuid")!!
        assertEquals("Local edited", createdNew.title)
        assertNull(createdNew.deletedAt)
        assertEquals(0L, createdNew.revision)

        val pending = database.pendingChangeDao().getByOwner(OwnerScopeMapper.toStorageKey(account))
        assertEquals(1, pending.size)
        assertEquals("task-fresh-uuid", pending.single().taskId)
        assertEquals(PendingOperationType.CREATE.name, pending.single().operationType)

        // Duplicate resolution fails cleanly with ConflictNotFound
        val secondAttempt = store.resolveConflictAtomically(
            ownerScope = account,
            taskId = "task-orig",
            choice = ConflictResolutionChoice.AcceptDeletion,
            newOperationId = "op-unused",
            newTaskId = "task-unused",
            now = now,
        )
        assertEquals(
            com.harid.fieldopslite.core.common.AppOutcome.Failure(ConflictResolutionError.ConflictNotFound),
            secondAttempt,
        )
    }

    @Test
    fun clearAccountPartition_FR003_FR005_deletesOnlyTargetAccountWhilePreservingDeviceLocalAndOtherAccount() = kotlinx.coroutines.test.runTest {
        val now = Instant.parse("2026-12-22T10:00:00Z")
        val alice = OwnerScope.Account("uid-a")
        val bob = OwnerScope.Account("uid-b")
        val aliceKey = OwnerScopeMapper.toStorageKey(alice)
        val bobKey = OwnerScopeMapper.toStorageKey(bob)
        val localKey = OwnerScopeMapper.toStorageKey(OwnerScope.DeviceLocal)

        val aliceTask = Task("task-a", alice, "Alice", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, now, now, null, 1L)
        val bobTask = Task("task-b", bob, "Bob", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, now, now, null, 1L)
        val localTask = Task("task-local", OwnerScope.DeviceLocal, "Local", "", TaskPriority.MEDIUM, TaskStatus.TODO, null, now, now, null, 0L)

        database.taskDao().upsertTask(aliceTask.toEntity())
        database.taskDao().upsertTask(bobTask.toEntity())
        database.taskDao().upsertTask(localTask.toEntity())
        store.recordConflictAndClearOutbox(
            ownerScope = alice,
            conflictId = "conf-a",
            operationIdToClear = null,
            remoteRecord = RemoteTaskRecord(aliceTask.copy(title = "Remote A", revision = 2L), now, "op-r"),
            detectedAt = now,
        )
        store.saveSyncStatus(alice, SyncMetadataStatus.SYNCED, null, now)
        store.saveSyncStatus(bob, SyncMetadataStatus.SYNCED, null, now)

        store.clearAccountPartition(alice)

        assertTrue(database.taskDao().getAllTasksForOwner(aliceKey).isEmpty())
        assertTrue(database.pendingChangeDao().getByOwner(aliceKey).isEmpty())
        assertEquals(null, database.syncMetadataDao().getByOwner(aliceKey))
        assertEquals(null, store.hasConflict(alice, "task-a").let { if (it) "present" else null })

        assertEquals(1, database.taskDao().getAllTasksForOwner(bobKey).size)
        assertEquals(1, database.taskDao().getAllTasksForOwner(localKey).size)
        assertEquals(bobKey, database.syncMetadataDao().getByOwner(bobKey)?.ownerKey)
    }
}
