package com.harid.fieldopslite.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/** Build-variant strategy installing the appropriate Firebase App Check provider factory. */
fun interface AppCheckProviderInstaller {
    fun install()
}

/**
 * Coordinates safe Firebase App Check initialization at startup (`FR-001`, `FR-002`).
 * When `app/google-services.json` is absent, initialization skips cleanly without error.
 */
@Singleton
class FirebaseAppCheckCoordinator(
    private val isFirebaseConfigured: () -> Boolean,
    private val installProvider: () -> Unit,
) {
    private val initialized = AtomicBoolean(false)

    @Inject
    constructor(
        @ApplicationContext context: Context,
        providerInstaller: AppCheckProviderInstaller,
    ) : this(
        isFirebaseConfigured = { hasConfiguredFirebaseApp(context) },
        installProvider = { providerInstaller.install() },
    )

    fun initializeIfConfigured(): Boolean {
        if (!isFirebaseConfigured()) return false
        if (!initialized.compareAndSet(false, true)) return true
        return try {
            installProvider()
            true
        } catch (_: Exception) {
            initialized.set(false)
            false
        }
    }

    private companion object {
        fun hasConfiguredFirebaseApp(context: Context): Boolean = try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (_: Exception) {
            false
        }
    }
}
