package com.simprints.infra.eventsync

import android.content.Context
import androidx.room.Room
import com.simprints.infra.eventsync.event.commcare.cache.CommCareSyncCache
import com.simprints.infra.eventsync.event.commcare.cache.CommCareSyncDao
import com.simprints.infra.eventsync.event.commcare.cache.CommCareSyncDatabase
import com.simprints.infra.eventsync.status.EventSyncStatusDatabase
import com.simprints.infra.eventsync.status.down.local.DbEventDownSyncOperationStateDao
import com.simprints.infra.eventsync.status.up.local.DbEventUpSyncOperationStateDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module(
    includes = [
        EventSyncProvider::class,
    ],
)
@InstallIn(SingletonComponent::class)
abstract class EventSyncModule

@Module
@InstallIn(SingletonComponent::class)
internal class EventSyncProvider {
    @Provides
    @Singleton
    fun provideDbEventUpSyncOperationStateDao(database: EventSyncStatusDatabase): DbEventUpSyncOperationStateDao =
        database.upSyncOperationsDaoDb

    @Provides
    @Singleton
    fun provideDbEventDownSyncOperationStateDao(database: EventSyncStatusDatabase): DbEventDownSyncOperationStateDao =
        database.downSyncOperationsDao

    @Provides
    @Singleton
    fun provideEventsSyncStatusDatabase(
        @ApplicationContext ctx: Context,
    ): EventSyncStatusDatabase = EventSyncStatusDatabase.getDatabase(ctx)

    @Provides
    @Singleton
    fun provideCommCareSyncDatabase(
        @ApplicationContext context: Context,
    ): CommCareSyncDatabase = Room
        .databaseBuilder(
            context.applicationContext,
            CommCareSyncDatabase::class.java,
            CommCareSyncDatabase.DATABASE_NAME,
        ).addMigrations(CommCareSyncDatabase.MIGRATION_1_2)
        .build()

    @Provides
    @Singleton
    fun provideCommCareSyncDao(database: CommCareSyncDatabase): CommCareSyncDao = database.commCareSyncDao()

    @Provides
    @Singleton
    fun provideCommCareSyncCache(commCareSyncDao: CommCareSyncDao): CommCareSyncCache = CommCareSyncCache(commCareSyncDao)
}
