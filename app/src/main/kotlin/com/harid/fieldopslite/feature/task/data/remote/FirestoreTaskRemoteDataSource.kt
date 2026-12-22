package com.harid.fieldopslite.feature.task.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import com.harid.fieldopslite.feature.task.domain.codec.DecodedRemoteCursor
import com.harid.fieldopslite.feature.task.domain.codec.RemoteCursorCodec
import com.harid.fieldopslite.feature.task.domain.model.RemoteChangePage
import com.harid.fieldopslite.feature.task.domain.model.RemoteMutationOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteSnapshotPage
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskRecord
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteCreateRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteDeleteRequest
import com.harid.fieldopslite.feature.task.domain.validation.ValidatedRemoteUpdateRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cloud Firestore implementation of [TaskRemoteDataSource] with safe `FirebaseNotConfigured`
 * fallback (`FR-011`), atomic transactions (`FR-005`–`FR-007`), `operationId` idempotency (`FR-014`),
 * and `(serverUpdatedAt, id)` composite cursor pagination (`FR-013`).
 */
@Singleton
class FirestoreTaskRemoteDataSource
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val dtoMapper: RemoteTaskDtoMapper,
    private val errorMapper: RemoteTaskErrorMapper,
    private val cursorCodec: RemoteCursorCodec,
    private val timeProvider: TimeProvider,
    private val dispatcherProvider: DispatcherProvider,
) : TaskRemoteDataSource {
    private sealed interface TransactionResult {
        data class Done(val outcome: AppOutcome<RemoteMutationOutcome, RemoteTaskError>) : TransactionResult

        data object ReadCommittedFromServer : TransactionResult
    }

    private fun resolveApp(): FirebaseApp? = runCatching {
        FirebaseApp.getApps(context).firstOrNull()
    }.getOrNull()

    private fun resolveFirestore(): FirebaseFirestore? = resolveApp()?.let { app ->
        runCatching { FirebaseFirestore.getInstance(app) }.getOrNull()
    }

    private fun resolveAuth(): FirebaseAuth? = resolveApp()?.let { app ->
        runCatching { FirebaseAuth.getInstance(app) }.getOrNull()
    }

    override val isConfigured: Boolean
        get() = resolveFirestore() != null

    override suspend fun createTask(
        request: ValidatedRemoteCreateRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> = executeRemote(request.ownerId) { firestore ->
        val docRef = taskDocRef(firestore, request.ownerId, request.taskId)
        val txResult = firestore.runTransaction { tx ->
            val snapshot = tx.get(docRef)
            if (snapshot.exists()) {
                when (val mapped = dtoMapper.fromSnapshot(snapshot, request.ownerId)) {
                    is AppOutcome.Failure -> TransactionResult.Done(mapped)
                    is AppOutcome.Success -> {
                        val existing = mapped.value
                        val outcome = if (existing.lastOperationId == request.operationId) {
                            RemoteMutationOutcome.Committed(existing)
                        } else {
                            RemoteMutationOutcome.Conflict(existing)
                        }
                        TransactionResult.Done(AppOutcome.Success(outcome))
                    }
                }
            } else {
                tx.set(docRef, dtoMapper.toCreatePayload(request))
                TransactionResult.ReadCommittedFromServer
            }
        }.await()

        resolveTransactionResult(txResult, docRef, request.ownerId)
    }

    override suspend fun getTask(
        ownerId: String,
        taskId: String,
    ): AppOutcome<RemoteTaskRecord?, RemoteTaskError> = executeRemote(ownerId) { firestore ->
        val snapshot = taskDocRef(firestore, ownerId, taskId).get(Source.SERVER).await()
        if (!snapshot.exists()) {
            AppOutcome.Success(null)
        } else {
            when (val mapped = dtoMapper.fromSnapshot(snapshot, ownerId)) {
                is AppOutcome.Success -> AppOutcome.Success(mapped.value)
                is AppOutcome.Failure -> mapped
            }
        }
    }

    override suspend fun updateTask(
        request: ValidatedRemoteUpdateRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> = executeRemote(request.ownerId) { firestore ->
        val docRef = taskDocRef(firestore, request.ownerId, request.taskId)
        val txResult = firestore.runTransaction { tx ->
            val snapshot = tx.get(docRef)
            if (!snapshot.exists()) {
                TransactionResult.Done(AppOutcome.Failure(RemoteTaskError.NotFound(request.taskId)))
            } else {
                when (val mapped = dtoMapper.fromSnapshot(snapshot, request.ownerId)) {
                    is AppOutcome.Failure -> TransactionResult.Done(mapped)
                    is AppOutcome.Success -> {
                        val existing = mapped.value
                        when {
                            existing.lastOperationId == request.operationId -> {
                                TransactionResult.Done(
                                    AppOutcome.Success(RemoteMutationOutcome.Committed(existing)),
                                )
                            }

                            existing.task.revision != request.expectedRevision -> {
                                TransactionResult.Done(
                                    AppOutcome.Success(RemoteMutationOutcome.Conflict(existing)),
                                )
                            }

                            else -> {
                                tx.update(
                                    docRef,
                                    dtoMapper.toUpdatePayload(
                                        request = request,
                                        nextRevision = existing.task.revision + 1L,
                                    ),
                                )
                                TransactionResult.ReadCommittedFromServer
                            }
                        }
                    }
                }
            }
        }.await()

        resolveTransactionResult(txResult, docRef, request.ownerId)
    }

    override suspend fun deleteTask(
        request: ValidatedRemoteDeleteRequest,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> = executeRemote(request.ownerId) { firestore ->
        val docRef = taskDocRef(firestore, request.ownerId, request.taskId)
        val txResult = firestore.runTransaction { tx ->
            val snapshot = tx.get(docRef)
            if (!snapshot.exists()) {
                TransactionResult.Done(AppOutcome.Failure(RemoteTaskError.NotFound(request.taskId)))
            } else {
                when (val mapped = dtoMapper.fromSnapshot(snapshot, request.ownerId)) {
                    is AppOutcome.Failure -> TransactionResult.Done(mapped)
                    is AppOutcome.Success -> {
                        val existing = mapped.value
                        when {
                            existing.lastOperationId == request.operationId -> {
                                TransactionResult.Done(
                                    AppOutcome.Success(RemoteMutationOutcome.Committed(existing)),
                                )
                            }

                            existing.task.revision != request.expectedRevision -> {
                                TransactionResult.Done(
                                    AppOutcome.Success(RemoteMutationOutcome.Conflict(existing)),
                                )
                            }

                            else -> {
                                tx.update(
                                    docRef,
                                    dtoMapper.toDeletePayload(
                                        request = request,
                                        nextRevision = existing.task.revision + 1L,
                                    ),
                                )
                                TransactionResult.ReadCommittedFromServer
                            }
                        }
                    }
                }
            }
        }.await()

        resolveTransactionResult(txResult, docRef, request.ownerId)
    }

    override suspend fun fetchChanges(
        ownerId: String,
        decodedCursor: DecodedRemoteCursor?,
        pageSize: Int,
        retentionHorizonDays: Int?,
    ): AppOutcome<RemoteChangePage, RemoteTaskError> = executeRemote(ownerId) { firestore ->
        if (decodedCursor != null &&
            cursorCodec.isStale(decodedCursor, timeProvider.now(), retentionHorizonDays)
        ) {
            return@executeRemote AppOutcome.Success(
                RemoteChangePage(
                    records = emptyList(),
                    nextCursor = null,
                    hasMore = false,
                    requiresFullResync = true,
                ),
            )
        }

        var query = tasksCollection(firestore, ownerId)
            .orderBy(RemoteTaskFields.SERVER_UPDATED_AT, Query.Direction.ASCENDING)
            .orderBy(RemoteTaskFields.ID, Query.Direction.ASCENDING)
            .limit((pageSize + 1).toLong())

        if (decodedCursor != null) {
            val timestamp = Timestamp(
                decodedCursor.serverUpdatedAt.epochSecond,
                decodedCursor.serverUpdatedAt.nano,
            )
            query = query.startAfter(timestamp, decodedCursor.taskId)
        }

        val querySnapshot = query.get(Source.SERVER).await()
        val docs = querySnapshot.documents
        val hasMore = docs.size > pageSize
        val pageDocs = docs.take(pageSize)

        val records = ArrayList<RemoteTaskRecord>(pageDocs.size)
        for (doc in pageDocs) {
            when (val mapped = dtoMapper.fromSnapshot(doc, ownerId)) {
                is AppOutcome.Success -> records += mapped.value
                is AppOutcome.Failure -> return@executeRemote mapped
            }
        }

        val nextCursor = records.lastOrNull()?.let { last ->
            cursorCodec.encode(last.serverUpdatedAt, last.task.id)
        } ?: decodedCursor?.let { cursor ->
            cursorCodec.encode(cursor.serverUpdatedAt, cursor.taskId)
        }

        AppOutcome.Success(
            RemoteChangePage(
                records = records,
                nextCursor = nextCursor,
                hasMore = hasMore,
                requiresFullResync = false,
            ),
        )
    }

    override suspend fun fetchAllTasks(
        ownerId: String,
        pageToken: String?,
        pageSize: Int,
    ): AppOutcome<RemoteSnapshotPage, RemoteTaskError> = executeRemote(ownerId) { firestore ->
        var query = tasksCollection(firestore, ownerId)
            .orderBy(RemoteTaskFields.ID, Query.Direction.ASCENDING)
            .limit((pageSize + 1).toLong())

        if (pageToken != null) {
            query = query.startAfter(pageToken)
        }

        val querySnapshot = query.get(Source.SERVER).await()
        val docs = querySnapshot.documents
        val hasMore = docs.size > pageSize
        val pageDocs = docs.take(pageSize)

        val records = ArrayList<RemoteTaskRecord>(pageDocs.size)
        for (doc in pageDocs) {
            when (val mapped = dtoMapper.fromSnapshot(doc, ownerId)) {
                is AppOutcome.Success -> records += mapped.value
                is AppOutcome.Failure -> return@executeRemote mapped
            }
        }

        val nextPageToken = if (hasMore) records.lastOrNull()?.task?.id else null
        AppOutcome.Success(
            RemoteSnapshotPage(
                records = records,
                nextPageToken = nextPageToken,
                hasMore = hasMore,
            ),
        )
    }

    private suspend fun resolveTransactionResult(
        txResult: TransactionResult,
        docRef: DocumentReference,
        ownerId: String,
    ): AppOutcome<RemoteMutationOutcome, RemoteTaskError> = when (txResult) {
        is TransactionResult.Done -> txResult.outcome
        TransactionResult.ReadCommittedFromServer -> {
            val committedSnapshot = docRef.get(Source.SERVER).await()
            if (!committedSnapshot.exists()) {
                AppOutcome.Failure(RemoteTaskError.InvalidRemoteData(docRef.id))
            } else {
                when (val mapped = dtoMapper.fromSnapshot(committedSnapshot, ownerId)) {
                    is AppOutcome.Success -> AppOutcome.Success(RemoteMutationOutcome.Committed(mapped.value))
                    is AppOutcome.Failure -> mapped
                }
            }
        }
    }

    private suspend fun <T> executeRemote(
        expectedOwnerId: String,
        block: suspend (FirebaseFirestore) -> AppOutcome<T, RemoteTaskError>,
    ): AppOutcome<T, RemoteTaskError> {
        val firestore = resolveFirestore()
            ?: return AppOutcome.Failure(RemoteTaskError.FirebaseNotConfigured)
        val currentUser = resolveAuth()?.currentUser
            ?: return AppOutcome.Failure(RemoteTaskError.Unauthenticated)
        if (currentUser.uid != expectedOwnerId) {
            return AppOutcome.Failure(RemoteTaskError.PermissionDenied)
        }

        return withContext(dispatcherProvider.io) {
            try {
                block(firestore)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppOutcome.Failure(errorMapper.map(e))
            }
        }
    }

    private fun tasksCollection(firestore: FirebaseFirestore, ownerId: String) = firestore.collection(RemoteTaskFields.COLLECTION_USERS)
        .document(ownerId)
        .collection(RemoteTaskFields.COLLECTION_TASKS)

    private fun taskDocRef(
        firestore: FirebaseFirestore,
        ownerId: String,
        taskId: String,
    ): DocumentReference = tasksCollection(firestore, ownerId).document(taskId)

    override suspend fun deleteAllUserData(ownerId: String): AppOutcome<Unit, RemoteTaskError> = executeRemote(ownerId) { firestore ->
        val userDocRef = firestore.collection(RemoteTaskFields.COLLECTION_USERS).document(ownerId)
        userDocRef.set(
            mapOf(
                RemoteTaskFields.OWNER_ID to ownerId,
                "accountDeletionPending" to true,
                "requestedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()

        while (true) {
            val snap = tasksCollection(firestore, ownerId)
                .limit(DELETE_BATCH_SIZE)
                .get(Source.SERVER)
                .await()
            if (snap.isEmpty) break
            val batch = firestore.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }

        userDocRef.delete().await()
        AppOutcome.Success(Unit)
    }

    private companion object {
        const val DELETE_BATCH_SIZE = 200L
    }
}
