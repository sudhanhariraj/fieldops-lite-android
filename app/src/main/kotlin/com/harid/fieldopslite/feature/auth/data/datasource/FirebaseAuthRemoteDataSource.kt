package com.harid.fieldopslite.feature.auth.data.datasource

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.core.dispatchers.DispatcherProvider
import com.harid.fieldopslite.feature.auth.data.mapper.AuthErrorMapper
import com.harid.fieldopslite.feature.auth.domain.model.AccountIdentity
import com.harid.fieldopslite.feature.auth.domain.model.AuthError
import com.harid.fieldopslite.feature.auth.domain.model.AuthSession
import com.harid.fieldopslite.feature.auth.domain.validation.AuthValidator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase Authentication data source with explicit safe unconfigured fallback (`FR-011`) when
 * `app/google-services.json` is absent, coroutine `.await()`, and `callbackFlow` listener (`AGENTS.md` §8).
 */
@Singleton
class FirebaseAuthRemoteDataSource
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val validator: AuthValidator,
    private val errorMapper: AuthErrorMapper,
    private val dispatcherProvider: DispatcherProvider,
) : AuthRemoteDataSource {
    private val expiredEmailState = MutableStateFlow<String?>(null)

    private fun resolveFirebaseAuth(): FirebaseAuth? = runCatching {
        FirebaseApp.getApps(context).firstOrNull()?.let { app -> FirebaseAuth.getInstance(app) }
    }.getOrNull()

    override val isConfigured: Boolean
        get() = resolveFirebaseAuth() != null

    override fun observeAuthState(): Flow<AuthSession> {
        val auth = resolveFirebaseAuth() ?: return flowOf(AuthSession.Unauthenticated)
        val firebaseUserFlow = callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser)
            }
            auth.addAuthStateListener(listener)
            trySend(auth.currentUser)
            awaitClose { auth.removeAuthStateListener(listener) }
        }
        return combine(firebaseUserFlow, expiredEmailState) { user, expiredEmail ->
            mapUserToSession(user, expiredEmail)
        }.distinctUntilChanged()
    }

    override fun currentSession(): AuthSession {
        val auth = resolveFirebaseAuth() ?: return AuthSession.Unauthenticated
        return mapUserToSession(auth.currentUser, expiredEmailState.value)
    }

    override suspend fun signInWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError> {
        val auth = resolveFirebaseAuth() ?: return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
        return withContext(dispatcherProvider.io) {
            try {
                val result = auth.signInWithEmailAndPassword(email, password).await()
                val user = result.user ?: return@withContext AppOutcome.Failure(AuthError.Unknown)
                expiredEmailState.value = null
                validateFirebaseUser(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppOutcome.Failure(errorMapper.map(e))
            }
        }
    }

    override suspend fun registerWithEmail(
        email: String,
        password: String,
    ): AppOutcome<AccountIdentity, AuthError> {
        val auth = resolveFirebaseAuth() ?: return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
        return withContext(dispatcherProvider.io) {
            try {
                val result = auth.createUserWithEmailAndPassword(email, password).await()
                val user = result.user ?: return@withContext AppOutcome.Failure(AuthError.Unknown)
                expiredEmailState.value = null
                validateFirebaseUser(user)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppOutcome.Failure(errorMapper.map(e))
            }
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): AppOutcome<Unit, AuthError> {
        val auth = resolveFirebaseAuth() ?: return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
        return withContext(dispatcherProvider.io) {
            try {
                auth.sendPasswordResetEmail(email).await()
                AppOutcome.Success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppOutcome.Failure(errorMapper.map(e))
            }
        }
    }

    override suspend fun signOut(): AppOutcome<Unit, AuthError> = withContext(dispatcherProvider.io) {
        try {
            expiredEmailState.value = null
            resolveFirebaseAuth()?.signOut()
            AppOutcome.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppOutcome.Failure(errorMapper.map(e))
        }
    }

    override suspend fun reauthenticateWithPassword(password: String): AppOutcome<Unit, AuthError> {
        val auth = resolveFirebaseAuth() ?: return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
        val user = auth.currentUser ?: return AppOutcome.Failure(AuthError.AccountNotFound)
        val email = user.email?.takeIf { it.isNotBlank() }
            ?: return AppOutcome.Failure(AuthError.AccountNotFound)
        return withContext(dispatcherProvider.io) {
            try {
                user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
                expiredEmailState.value = null
                AppOutcome.Success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppOutcome.Failure(errorMapper.map(e))
            }
        }
    }

    override suspend fun deleteCurrentUser(): AppOutcome<Unit, AuthError> {
        val auth = resolveFirebaseAuth() ?: return AppOutcome.Failure(AuthError.FirebaseNotConfigured)
        val user = auth.currentUser ?: return AppOutcome.Failure(AuthError.AccountNotFound)
        return withContext(dispatcherProvider.io) {
            try {
                user.delete().await()
                expiredEmailState.value = null
                AppOutcome.Success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppOutcome.Failure(errorMapper.map(e))
            }
        }
    }

    override suspend fun reloadCurrentUser(): AppOutcome<AuthSession, AuthError> {
        val auth = resolveFirebaseAuth() ?: return AppOutcome.Success(AuthSession.Unauthenticated)
        val user = auth.currentUser ?: return AppOutcome.Success(
            expiredEmailState.value?.let { AuthSession.SessionExpired(it) } ?: AuthSession.Unauthenticated,
        )
        return withContext(dispatcherProvider.io) {
            try {
                user.reload().await()
                expiredEmailState.value = null
                AppOutcome.Success(mapUserToSession(auth.currentUser, null))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val mapped = errorMapper.map(e)
                if (mapped == AuthError.RequiresRecentLogin ||
                    mapped == AuthError.UserDisabled ||
                    mapped == AuthError.AccountNotFound
                ) {
                    val lastEmail = user.email
                    expiredEmailState.value = lastEmail
                    auth.signOut()
                    AppOutcome.Success(AuthSession.SessionExpired(lastEmail))
                } else {
                    AppOutcome.Failure(mapped)
                }
            }
        }
    }

    private fun mapUserToSession(
        user: FirebaseUser?,
        expiredEmail: String?,
    ): AuthSession {
        if (user == null) {
            return if (expiredEmail != null) AuthSession.SessionExpired(expiredEmail) else AuthSession.Unauthenticated
        }
        return when (val identity = validateFirebaseUser(user)) {
            is AppOutcome.Success -> AuthSession.Authenticated(identity.value)
            is AppOutcome.Failure -> AuthSession.Unauthenticated
        }
    }

    private fun validateFirebaseUser(user: FirebaseUser): AppOutcome<AccountIdentity, AuthError> = validator.validateAccountIdentity(
        rawUserId = user.uid,
        rawEmail = user.email.orEmpty(),
        rawDisplayName = user.displayName,
    )
}
