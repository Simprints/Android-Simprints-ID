package com.simprints.infra.eventsync.event.commcare.cache

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CommCareSyncDatabaseMigrationTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(TEST_DB)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun `migration 1 to 2 evicts only cases cached without a subject`() = runTest {
        createVersion1Database { db ->
            db.execSQL("INSERT INTO synced_commcare_cases VALUES ('case-unparsed', '', 100)")
            db.execSQL("INSERT INTO synced_commcare_cases VALUES ('case-synced', 'subject-1', 200)")
        }

        val database = Room
            .databaseBuilder(context, CommCareSyncDatabase::class.java, TEST_DB)
            .addMigrations(CommCareSyncDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        assertEquals(
            listOf(SyncedCaseEntity("case-synced", "subject-1", 200)),
            database.commCareSyncDao().getAll(),
        )
        database.close()
    }

    private fun createVersion1Database(populate: (SupportSQLiteDatabase) -> Unit) {
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `synced_commcare_cases` (`caseId` TEXT NOT NULL, " +
                        "`simprintsId` TEXT NOT NULL, `lastSyncedTimestamp` INTEGER NOT NULL, PRIMARY KEY(`caseId`))",
                )
            }

            override fun onUpgrade(
                db: SupportSQLiteDatabase,
                oldVersion: Int,
                newVersion: Int,
            ) = Unit
        }
        val config = SupportSQLiteOpenHelper.Configuration
            .builder(context)
            .name(TEST_DB)
            .callback(callback)
            .build()
        FrameworkSQLiteOpenHelperFactory().create(config).use { helper ->
            populate(helper.writableDatabase)
        }
    }

    private companion object {
        const val TEST_DB = "commcare_sync_cache_migration_test"
    }
}
