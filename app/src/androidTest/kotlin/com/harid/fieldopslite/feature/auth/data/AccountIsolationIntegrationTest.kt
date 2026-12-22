package com.harid.fieldopslite.feature.auth.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.common.IdGenerator
import com.harid.fieldopslite.core.common.TimeProvider
import com.harid.fieldopslite.core.database.FieldOpsDatabase
import com.harid.fieldopslite.core.dispatchers.DefaultDispatcherProvider
import com.harid.fieldopslite.feature.auth.data.datasource.AuthRemoteDataSource
import com.harid.fieldopslite.feature.auth.data.repository.FirebaseAuthRepository
import com.harid.fieldopslite.feature.auth.data.scope.SessionOwnerScopeProvider
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.task.data.datasource.OutboxReconciler
import com.harid.fieldopslite.feature.task.data.datasource.RoomTaskLocalDataSource
import com.harid.fieldopslite.feature.task.data.repository.RoomTaskOutboxRepository
import com.harid.fieldopslite.feature.task.data.repository.RoomTaskRepository
import com.harid.fieldopslite.feature.task.domain.model.OwnerScope
import com.harid.fieldopslite.feature.task.domain.model.TaskDraft
import com.harid.fieldopslite.feature.task.domain.model.TaskPriority
import com.harid.fieldopslite.feature.task.domain.model.TaskQuery
import com.harid.fieldopslite.feature.task.domain.model.TaskStatus
import com.harid.fieldopslite.feature.task.domain.query.TaskQueryEvaluator
import com.harid.fieldopslite.feature.task.domain.usecase.CreateTaskUseCase
import com.harid.fieldopslite.feature.task.domain.validation.TaskValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Verifies end-to-end persistence isolation across `DeviceLocal`, Account A, offline logout,
 * Account B, and returning to Account A (`FR-006`, `FR-007`, `FR-008`, `SC-002`).
 */
@RunWith(AndroidJUnit4::class)
class AccountIsolationIntegrationTest {
    private lateinit var database: FieldOpsDatabase
    private lateinit var taskRepository: RoomTaskRepository
    private lateinit var outboxRepository: RoomTaskOutboxRepository
    private lateinit var remoteDataSource: InMemorySwitchableAuthRemoteDataSource
    private lateinit var authRepository: FirebaseAuthRepository
    private lateinit var ownerScopeProvider: SessionOwnerScopeProvider
    private lateinit var createTask: CreateTaskUseCase

    private var idSequence = 0

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FieldOpsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val idGenerator = object : IdGenerator {
            override fun newId(): String = "task-${++idSequence}"
        }
        val dispatchers = DefaultDispatcherProvider()
        val localDataSource = RoomTaskLocalDataSource(
            database = database,
            taskDao = database.taskDao(),
            pendingChangeDao = database.pendingChangeDao(),
            syncMetadataDao = database.syncMetadataDao(),
            outboxReconciler = OutboxReconciler(),
            dispatcherProvider = dispatchers,
        )
        taskRepository = RoomTaskRepository(
            localDataSource = localDataSource,
            idGenerator = idGenerator,
            queryEvaluator = TaskQueryEvaluator(),
            dispatcherProvider = dispatchers,
        )
        outboxRepository = RoomTaskOutboxRepository(localDataSource)
        remoteDataSource = InMemorySwitchableAuthRemoteDataSource()
        authRepository = FirebaseAuthRepository(remoteDataSource)
        ownerScopeProvider = SessionOwnerScopeProvider(authRepository)
        createTask = CreateTaskUseCase(
            taskRepository = taskRepository,
            taskValidator = TaskValidator(),
            timeProvider = object : TimeProvider {
                override fun now(): Instant = Instant.parse("2026-12-20T12:00:00Z")
            },
            idGenerator = idGenerator,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun offlineSignOutAndAccountSwitch_FR007_FR008_SC002_retainsLocalDataAndPreventsCrossAccountExposure() = runBlocking {
        // 1. Pre-sign-in DeviceLocal usage generates a local task with zero outbox ops
        assertEquals(OwnerScope.DeviceLocal, ownerScopeProvider.currentOwnerScope())
        createTask(
            ownerScopeProvider.currentOwnerScope(),
            TaskDraft("DeviceLocal task", "Local note", TaskPriority.LOW, TaskStatus.TODO),
        )

        // 2. Sign in Account A -> DeviceLocal stays isolated; Account A creates task + outbox op
        authRepository.signInWithEmail("alice@fieldops.com", "secret1")
        val scopeA = ownerScopeProvider.currentOwnerScope()
        assertEquals(OwnerScope.Account("uid-alice"), scopeA)
        val tasksAInitial = (taskRepository.observeTasks(scopeA, TaskQuery()).first() as AppOutcome.Success).value
        assertTrue(tasksAInitial.isEmpty())

        createTask(scopeA, TaskDraft("Alice substation", "Oil check", TaskPriority.HIGH, TaskStatus.TODO))
        assertEquals(1, (outboxRepository.getPendingChanges(scopeA) as AppOutcome.Success).value.size)

        // 3. Offline sign-out -> returns to DeviceLocal; DeviceLocal cannot see Alice's task
        authRepository.signOut()
        assertEquals(OwnerScope.DeviceLocal, ownerScopeProvider.currentOwnerScope())
        val deviceTasksAfterSignOut =
            (taskRepository.observeTasks(OwnerScope.DeviceLocal, TaskQuery()).first() as AppOutcome.Success).value
        assertEquals(listOf("DeviceLocal task"), deviceTasksAfterSignOut.map { it.title })

        // 4. Sign in Account B -> Bob MUST NEVER see Alice's or DeviceLocal's cached tasks or pending changes
        authRepository.signInWithEmail("bob@fieldops.com", "secret1")
        val scopeB = ownerScopeProvider.currentOwnerScope()
        assertEquals(OwnerScope.Account("uid-bob"), scopeB)
        val bobTasks = (taskRepository.observeTasks(scopeB, TaskQuery()).first() as AppOutcome.Success).value
        val bobOutbox = (outboxRepository.getPendingChanges(scopeB) as AppOutcome.Success).value
        assertTrue(bobTasks.isEmpty())
        assertTrue(bobOutbox.isEmpty())

        createTask(scopeB, TaskDraft("Bob turbine", "Filter swap", TaskPriority.MEDIUM, TaskStatus.IN_PROGRESS))

        // 5. Sign out Bob and sign back in as Alice -> Alice's cached task & pending outbox op are 100% retained
        authRepository.signOut()
        authRepository.signInWithEmail("alice@fieldops.com", "secret1")
        val aliceTasksRestored =
            (taskRepository.observeTasks(scopeA, TaskQuery()).first() as AppOutcome.Success).value
        val aliceOutboxRestored = (outboxRepository.getPendingChanges(scopeA) as AppOutcome.Success).value
        assertEquals(listOf("Alice substation"), aliceTasksRestored.map { it.title })
        assertEquals(1, aliceOutboxRestored.size)
        assertEquals(aliceTasksRestored.single().id, aliceOutboxRestored.single().taskId)
    }

    private class InMemorySwitchableAuthRemoteDataSource : AuthRemoteDataSource {
        private val sessionFlow = MutableStateFlow<AuthSession>(AuthSession.Unauthenticated)
        override val isConfigured: Boolean = true

        override fun observeAuthState(): Flow<AuthSession> = sessionFlow.asStateFlow()

        override fun currentSession(): AuthSession = sessionFlow.value

        override suspend fun signInWithEmail(
            email: String,
            password: String,
        ): AppOutcome<AccountIdentity, AuthError> {
            val uid = "uid-${email.substringBefore('@')}"
            val account = AccountIdentity(userId = uid, email = email)
            sessionFlow.value = AuthSession.Authenticated(account)
            return AppOutcome.Success(account)
        }

        override suspend fun registerWithEmail(
            email: String,
            password: String,
        ): AppOutcome<AccountIdentity, AuthError> = signInWithEmail(email, password)

        override suspend fun sendPasswordResetEmail(email: String): AppOutcome<Unit, AuthError> = AppOutcome.Success(Unit)

        override suspend fun signOut(): AppOutcome<Unit, AuthError> {
            sessionFlow.value = AuthSession.Unauthenticated
            return AppOutcome.Success(Unit)
        }

        override suspend fun reauthenticateWithPassword(password: String): AppOutcome<Unit, AuthError> = AppOutcome.Success(Unit)

        override suspend fun deleteCurrentUser(): AppOutcome<Unit, AuthError> {
            sessionFlow.value = AuthSession.Unauthenticated
            return AppOutcome.Success(Unit)
        }

        override suspend fun reloadCurrentUser(): AppOutcome<AuthSession, AuthError> = AppOutcome.Success(sessionFlow.value)
    }
}
