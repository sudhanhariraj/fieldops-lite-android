package com.harid.fieldopslite.core.database

import android.content.Context
import androidx.room.Room
import com.harid.fieldopslite.feature.sync.data.local.dao.ConflictSnapshotDao
import com.harid.fieldopslite.feature.task.data.local.dao.PendingChangeDao
import com.harid.fieldopslite.feature.task.data.local.dao.SyncMetadataDao
import com.harid.fieldopslite.feature.task.data.local.dao.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Hilt module providing [FieldOpsDatabase] and DAOs without destructive fallback migrations. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    private const val DATABASE_NAME = "fieldops_lite.db"

    @Provides
    @Singleton
    fun provideFieldOpsDatabase(
        @ApplicationContext context: Context,
    ): FieldOpsDatabase = Room.databaseBuilder(
        context,
        FieldOpsDatabase::class.java,
        DATABASE_NAME,
    )
        .addMigrations(DatabaseMigrations.MIGRATION_1_2)
        .build()

    @Provides
    fun provideTaskDao(database: FieldOpsDatabase): TaskDao = database.taskDao()

    @Provides
    fun providePendingChangeDao(database: FieldOpsDatabase): PendingChangeDao = database.pendingChangeDao()

    @Provides
    fun provideSyncMetadataDao(database: FieldOpsDatabase): SyncMetadataDao = database.syncMetadataDao()

    @Provides
    fun provideConflictSnapshotDao(database: FieldOpsDatabase): ConflictSnapshotDao = database.conflictSnapshotDao()
}
