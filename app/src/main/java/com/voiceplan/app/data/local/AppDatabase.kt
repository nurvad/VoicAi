package com.voiceplan.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RecordingEntity::class,
        ListEntity::class,
        ListItemEntity::class,
        ReminderEntity::class,
        ProposalEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun inboxDao(): InboxDao
    abstract fun listDao(): ListDao
    abstract fun reminderDao(): ReminderDao
    abstract fun proposalDao(): ProposalDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recordings ADD COLUMN confirmed INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lists` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`recordingId` TEXT, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `list_items` (" +
                        "`id` TEXT NOT NULL, " +
                        "`listId` TEXT NOT NULL, " +
                        "`parentId` TEXT, " +
                        "`text` TEXT NOT NULL, " +
                        "`state` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`recordingId` TEXT, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`listId`) REFERENCES `lists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`parentId`) REFERENCES `list_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_list_items_listId` ON `list_items` (`listId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_list_items_parentId` ON `list_items` (`parentId`)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `reminders` (" +
                        "`id` TEXT NOT NULL, " +
                        "`recordingId` TEXT, " +
                        "`text` TEXT NOT NULL, " +
                        "`dueAt` INTEGER NOT NULL, " +
                        "`timeZone` TEXT NOT NULL, " +
                        "`method` TEXT NOT NULL, " +
                        "`state` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_reminders_dueAt` ON `reminders` (`dueAt`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `proposals` (" +
                        "`id` TEXT NOT NULL, " +
                        "`recordingId` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`items` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`listKind` TEXT NOT NULL, " +
                        "`model` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`acceptedListId` TEXT, " +
                        "`acceptedItemIds` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_proposals_recordingId` ON `proposals` (`recordingId`)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN journal TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }
    }
}