package com.simprints.infra.eventsync.event.commcare.cache

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [SyncedCaseEntity::class], version = 2, exportSchema = false)
abstract class CommCareSyncDatabase : RoomDatabase() {
    abstract fun commCareSyncDao(): CommCareSyncDao

    companion object {
        const val DATABASE_NAME = "commcare_sync_cache_db"

        /**
         * Cases whose `subjectActions` could not be parsed are cached with an empty `simprintsId`
         * and skipped until CommCare modifies them. Evicts them once so that cases in now-supported
         * legacy formats (e.g. `ENROLMENT_RECORD_CREATION`, MS-1814) are re-parsed on the next sync.
         * Genuinely empty cases are cached again after a single re-parse.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM synced_commcare_cases WHERE simprintsId = ''")
            }
        }
    }
}
