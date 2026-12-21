package com.harid.fieldopslite.feature.task.data.remote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.SystemTimeProvider
import com.harid.fieldopslite.core.dispatchers.DefaultDispatcherProvider
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.RemoteCreateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteDeleteTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteUpdateTaskRequest
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.validation.RemoteTaskValidator
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Verifies real Android runtime behavior of [FirestoreTaskRemoteDataSource] and
 * [RemoteTaskErrorMapper] when `app/google-services.json` is absent (`FR-009`, `FR-011`, `SC-005`).
 */
@RunWith(AndroidJUnit4::class)
class FirestoreTaskRemoteDataSourceSmokeTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val taskValidator = TaskValidator()
    private val errorMapper = RemoteTaskErrorMapper()
    private val dataSource = FirestoreTaskRemoteDataSource(
        context = context,
        dtoMapper = RemoteTaskDtoMapper(taskValidator),
        errorMapper = errorMapper,
        cursorCodec = RemoteCursorCodec(),
        timeProvider = SystemTimeProvider(),
        dispatcherProvider = DefaultDispatcherProvider(),
    )
    private val repository = FirestoreTaskRepository(
        remoteDataSource = dataSource,
        validator = RemoteTaskValidator(taskValidator),
        cursorCodec = RemoteCursorCodec(),
    )

    @Test
    fun fr011_sc005_remoteDataSourceMatchesFirebaseConfigurationSafely() = runBlocking {
        val now = Instant.parse("2026-12-21T10:00:00Z")
        val hasFirebaseApp = FirebaseApp.getApps(context).isNotEmpty()
        val expectedError = if (hasFirebaseApp) {
            RemoteTaskError.Unauthenticated
        } else {
            RemoteTaskError.FirebaseNotConfigured
        }
        assertEquals(hasFirebaseApp, repository.isConfigured)

        assertEquals(
            AppOutcome.Failure(expectedError),
            repository.createTask(
                RemoteCreateTaskRequest(
                    ownerId = "uid-1",
                    taskId = "task-1",
                    operationId = "op-1",
                    draft = TaskDraft(title = "Check meter"),
                    clientCreatedAt = now,
                    clientUpdatedAt = now,
                ),
            ),
        )
        assertEquals(
            AppOutcome.Failure(expectedError),
            repository.getTask("uid-1", "task-1"),
        )
        assertEquals(
            AppOutcome.Failure(expectedError),
            repository.updateTask(
                RemoteUpdateTaskRequest(
                    ownerId = "uid-1",
                    taskId = "task-1",
                    operationId = "op-2",
                    expectedRevision = 1L,
                    draft = TaskDraft(title = "Updated meter"),
                    clientUpdatedAt = now,
                ),
            ),
        )
        assertEquals(
            AppOutcome.Failure(expectedError),
            repository.deleteTask(
                RemoteDeleteTaskRequest(
                    ownerId = "uid-1",
                    taskId = "task-1",
                    operationId = "op-3",
                    expectedRevision = 1L,
                    deletedAt = now,
                ),
            ),
        )
        assertEquals(
            AppOutcome.Failure(expectedError),
            repository.fetchChanges("uid-1", cursor = null),
        )
        assertEquals(
            AppOutcome.Failure(expectedError),
            repository.fetchAllTasks("uid-1"),
        )
    }

    @Test
    fun fr009_sc004_mapsRealFirebaseFirestoreExceptionInstancesOnAndroidRuntime() {
        assertEquals(
            RemoteTaskError.PermissionDenied,
            errorMapper.map(FirebaseFirestoreException("denied", Code.PERMISSION_DENIED)),
        )
        assertEquals(
            RemoteTaskError.Unauthenticated,
            errorMapper.map(FirebaseFirestoreException("unauth", Code.UNAUTHENTICATED)),
        )
        assertEquals(
            RemoteTaskError.Unavailable,
            errorMapper.map(FirebaseFirestoreException("aborted", Code.ABORTED)),
        )
        assertTrue(
            errorMapper.map(
                FirebaseFirestoreException("bad arg", Code.INVALID_ARGUMENT),
            ) is RemoteTaskError.ValidationFailed,
        )
    }
}
