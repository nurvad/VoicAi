package com.voiceplan.app.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

    @Test
    fun `миграция v2 в v4 сохраняет записи и создаёт таблицы списков и напоминаний`() {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration-v2-v4-test.db"
        context.deleteDatabase(dbName)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        createV2Database(file)

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            val recordings = db.inboxDao().getAll()
            assertEquals(1, recordings.size)
            val recording = recordings.single()
            assertEquals("r-v2", recording.id)
            assertEquals("Купить молоко и хлеб", recording.text)
            assertEquals("LIST", recording.type)
            assertEquals(85, recording.confidence)
            assertEquals("RULES", recording.source)
            assertEquals(1700000000000L, recording.createdAt)
            assertEquals("UNTIL_CONFIRMED", recording.retention)
            assertFalse(recording.confirmed)

            val schema = db.openHelper.writableDatabase
            assertEquals(6, schema.version)
            assertTrue(tableExists(schema, "lists"))
            assertTrue(tableExists(schema, "list_items"))
            val indices = tableNames(schema, "PRAGMA index_list(`list_items`)")
            assertTrue("index_list_items_listId" in indices)
            assertTrue("index_list_items_parentId" in indices)

            assertTrue(tableExists(schema, "reminders"))
            val reminderIndices = tableNames(schema, "PRAGMA index_list(`reminders`)")
            assertTrue("index_reminders_dueAt" in reminderIndices)

            assertTrue(tableExists(schema, "proposals"))
            val proposalIndices = tableNames(schema, "PRAGMA index_list(`proposals`)")
            assertTrue("index_proposals_recordingId" in proposalIndices)

            val foreignKeys = foreignKeys(schema, "list_items")
            assertEquals(2, foreignKeys.size)
            val byList = foreignKeys.single { it.from == "listId" }
            assertEquals("lists", byList.table)
            assertEquals("CASCADE", byList.onDelete)
            val byParent = foreignKeys.single { it.from == "parentId" }
            assertEquals("list_items", byParent.table)
            assertEquals("CASCADE", byParent.onDelete)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `listDao вставляет список пункт и подпункт и сортирует по position и id`() {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration-v2-v3-listdao-test.db"
        context.deleteDatabase(dbName)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        createV2Database(file)

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.listDao()
            dao.insertList(ListEntity("l1", "Продукты", "GROCERIES", "MANUAL", null))
            dao.insertItem(ListItemEntity("b", "l1", null, "Хлеб", "OPEN", "MANUAL", 1, null))
            dao.insertItem(ListItemEntity("a", "l1", null, "Молоко", "OPEN", "MANUAL", 0, null))
            dao.insertItem(ListItemEntity("c", "l1", null, "Сыр", "DONE", "MANUAL", 1, null))
            dao.insertItem(ListItemEntity("s", "l1", "a", "2 литра", "OPEN", "MANUAL", 2, null))

            val items = dao.itemsOf("l1")
            assertEquals(listOf("a", "b", "c", "s"), items.map { it.id })
            assertEquals("Продукты", dao.getList("l1")?.name)
            val subItem = dao.getItem("s")
            assertNotNull(subItem)
            assertEquals("a", subItem?.parentId)
            assertEquals("2 литра", subItem?.text)

            db.openHelper.writableDatabase.execSQL("DELETE FROM lists WHERE id = 'l1'")
            assertNull(dao.getList("l1"))
            assertTrue(dao.itemsOf("l1").isEmpty())
            assertNull(dao.getItem("a"))
            assertNull(dao.getItem("s"))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `миграция v3 в v4 создаёт таблицу reminders и сохраняет данные v3`() {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration-v3-v4-test.db"
        context.deleteDatabase(dbName)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        createV3Database(file)

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            val schema = db.openHelper.writableDatabase
            assertEquals(6, schema.version)
            assertTrue(tableExists(schema, "reminders"))
            val indices = tableNames(schema, "PRAGMA index_list(`reminders`)")
            assertTrue("index_reminders_dueAt" in indices)

            val recordings = db.inboxDao().getAll()
            assertEquals(1, recordings.size)
            val recording = recordings.single()
            assertEquals("r-v3", recording.id)
            assertEquals("Купить молоко и хлеб", recording.text)
            assertEquals("LIST", recording.type)
            assertEquals(85, recording.confidence)
            assertEquals("RULES", recording.source)
            assertEquals(1700000000000L, recording.createdAt)
            assertEquals("RETAINED", recording.retention)
            assertTrue(recording.confirmed)

            val list = db.listDao().getList("l-v3")
            assertNotNull(list)
            assertEquals("Продукты", list?.name)
            assertEquals("GROCERIES", list?.kind)
            val items = db.listDao().itemsOf("l-v3")
            assertEquals(1, items.size)
            assertEquals("Молоко", items.single().text)

            val reminderDao = db.reminderDao()
            reminderDao.upsert(
                ReminderEntity(
                    id = "rem-1",
                    recordingId = null,
                    text = "Позвонить маме",
                    dueAt = 1800000000000L,
                    timeZone = "Europe/Moscow",
                    method = "CRITICAL",
                    state = "SET",
                    createdAt = 1700000000000L,
                    updatedAt = 1700000000000L
                )
            )
            val stored = reminderDao.byId("rem-1")
            assertNotNull(stored)
            assertEquals("Позвонить маме", stored?.text)
            assertEquals("CRITICAL", stored?.method)
            assertEquals(1, reminderDao.all().size)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `миграция v4 в v5 создаёт таблицу proposals и сохраняет данные v4`() {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration-v4-v5-test.db"
        context.deleteDatabase(dbName)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        createV4Database(file)

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            val schema = db.openHelper.writableDatabase
            assertEquals(6, schema.version)
            assertTrue(tableExists(schema, "proposals"))
            val indices = tableNames(schema, "PRAGMA index_list(`proposals`)")
            assertTrue("index_proposals_recordingId" in indices)

            val recordings = db.inboxDao().getAll()
            assertEquals(1, recordings.size)
            assertEquals("r-v4", recordings.single().id)
            assertEquals("Купить молоко и хлеб", recordings.single().text)

            val list = db.listDao().getList("l-v4")
            assertNotNull(list)
            assertEquals("Продукты", list?.name)
            assertEquals(1, db.listDao().itemsOf("l-v4").size)

            val reminder = db.reminderDao().byId("rem-v4")
            assertNotNull(reminder)
            assertEquals("Позвонить маме", reminder?.text)

            val proposalDao = db.proposalDao()
            proposalDao.upsert(
                ProposalEntity(
                    id = "p-v5",
                    recordingId = "r-v4",
                    type = "LIST",
                    name = "Продукты",
                    items = "молоко\nхлеб",
                    status = "PENDING",
                    listKind = "GROCERIES",
                    model = "rules-v1",
                    createdAt = 1700000000000L,
                    acceptedListId = null,
                    acceptedItemIds = ""
                )
            )
            val stored = proposalDao.byId("p-v5")
            assertNotNull(stored)
            assertEquals("LIST", stored?.type)
            assertEquals(1, proposalDao.byRecording("r-v4").size)
            assertEquals(1, proposalDao.all().size)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    private fun createV5Database(file: File) {
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `recordings` (" +
                    "`id` TEXT NOT NULL, " +
                    "`text` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`confidence` INTEGER NOT NULL, " +
                    "`source` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`retention` TEXT NOT NULL, " +
                    "`confirmed` INTEGER NOT NULL DEFAULT 0, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "INSERT INTO recordings (id, text, type, confidence, source, createdAt, retention, confirmed) " +
                    "VALUES ('r-v5', 'Купить молоко и хлеб', 'LIST', 85, 'RULES', 1700000000000, 'UNTIL_CONFIRMED', 0)"
            )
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_listId` ON `list_items` (`listId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_parentId` ON `list_items` (`parentId`)")
            db.execSQL(
                "INSERT INTO lists (id, name, kind, source, recordingId) " +
                    "VALUES ('l-v5', 'Продукты', 'GROCERIES', 'MANUAL', NULL)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, listId, parentId, text, state, source, position, recordingId) " +
                    "VALUES ('i-v5', 'l-v5', NULL, 'Молоко', 'OPEN', 'MANUAL', 0, NULL)"
            )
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_dueAt` ON `reminders` (`dueAt`)")
            db.execSQL(
                "INSERT INTO reminders (id, recordingId, text, dueAt, timeZone, method, state, createdAt, updatedAt) " +
                    "VALUES ('rem-v5', NULL, 'Позвонить маме', 1800000000000, 'Europe/Moscow', 'CRITICAL', 'SET', 1700000000000, 1700000000000)"
            )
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_proposals_recordingId` ON `proposals` (`recordingId`)")
            db.execSQL("PRAGMA user_version = 5")
        } finally {
            db.close()
        }
    }

    @Test
    fun `миграция v5 в v6 добавляет journal со значением по умолчанию и сохраняет данные v5`() {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration-v5-v6-test.db"
        context.deleteDatabase(dbName)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        createV5Database(file)

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        try {
            val schema = db.openHelper.writableDatabase
            assertEquals(6, schema.version)
            val journalDefault = schema.query("PRAGMA table_info(`reminders`)").use { cursor ->
                val nameIndex = cursor.getColumnIndex("name")
                val defaultIndex = cursor.getColumnIndex("dflt_value")
                var value: String? = null
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == "journal") value = cursor.getString(defaultIndex)
                }
                value
            }
            assertEquals("'[]'", journalDefault)

            val reminders = db.reminderDao().all()
            assertEquals(1, reminders.size)
            val stored = reminders.single()
            assertEquals("rem-v5", stored.id)
            assertEquals("Позвонить маме", stored.text)
            assertEquals("CRITICAL", stored.method)
            assertEquals("SET", stored.state)
            assertEquals("[]", stored.journal)
            assertEquals("Europe/Moscow", stored.timeZone)
            assertEquals(1800000000000L, stored.dueAt)
            assertEquals(1700000000000L, stored.createdAt)
            assertEquals(1700000000000L, stored.updatedAt)

            val recordings = db.inboxDao().getAll()
            assertEquals(1, recordings.size)
            assertEquals("r-v5", recordings.single().id)
            assertEquals(1, db.listDao().itemsOf("l-v5").size)
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    private fun createV4Database(file: File) {
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `recordings` (" +
                    "`id` TEXT NOT NULL, " +
                    "`text` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`confidence` INTEGER NOT NULL, " +
                    "`source` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`retention` TEXT NOT NULL, " +
                    "`confirmed` INTEGER NOT NULL DEFAULT 0, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "INSERT INTO recordings (id, text, type, confidence, source, createdAt, retention, confirmed) " +
                    "VALUES ('r-v4', 'Купить молоко и хлеб', 'LIST', 85, 'RULES', 1700000000000, 'UNTIL_CONFIRMED', 0)"
            )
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_listId` ON `list_items` (`listId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_parentId` ON `list_items` (`parentId`)")
            db.execSQL(
                "INSERT INTO lists (id, name, kind, source, recordingId) " +
                    "VALUES ('l-v4', 'Продукты', 'GROCERIES', 'MANUAL', NULL)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, listId, parentId, text, state, source, position, recordingId) " +
                    "VALUES ('i-v4', 'l-v4', NULL, 'Молоко', 'OPEN', 'MANUAL', 0, NULL)"
            )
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_dueAt` ON `reminders` (`dueAt`)")
            db.execSQL(
                "INSERT INTO reminders (id, recordingId, text, dueAt, timeZone, method, state, createdAt, updatedAt) " +
                    "VALUES ('rem-v4', NULL, 'Позвонить маме', 1800000000000, 'Europe/Moscow', 'CRITICAL', 'SET', 1700000000000, 1700000000000)"
            )
            db.execSQL("PRAGMA user_version = 4")
        } finally {
            db.close()
        }
    }

    private fun createV3Database(file: File) {
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `recordings` (" +
                    "`id` TEXT NOT NULL, " +
                    "`text` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`confidence` INTEGER NOT NULL, " +
                    "`source` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`retention` TEXT NOT NULL, " +
                    "`confirmed` INTEGER NOT NULL DEFAULT 0, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL(
                "INSERT INTO recordings (id, text, type, confidence, source, createdAt, retention, confirmed) " +
                    "VALUES ('r-v3', 'Купить молоко и хлеб', 'LIST', 85, 'RULES', 1700000000000, 'RETAINED', 1)"
            )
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
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_listId` ON `list_items` (`listId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_items_parentId` ON `list_items` (`parentId`)")
            db.execSQL(
                "INSERT INTO lists (id, name, kind, source, recordingId) " +
                    "VALUES ('l-v3', 'Продукты', 'GROCERIES', 'MANUAL', NULL)"
            )
            db.execSQL(
                "INSERT INTO list_items (id, listId, parentId, text, state, source, position, recordingId) " +
                    "VALUES ('i-v3', 'l-v3', NULL, 'Молоко', 'OPEN', 'MANUAL', 0, NULL)"
            )
            db.execSQL("PRAGMA user_version = 3")
        } finally {
            db.close()
        }
    }

    private fun createV2Database(file: File) {
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `recordings` (" +
                    "`id` TEXT NOT NULL, " +
                    "`text` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`confidence` INTEGER NOT NULL, " +
                    "`source` TEXT NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, " +
                    "`retention` TEXT NOT NULL, " +
                    "PRIMARY KEY(`id`))"
            )
            db.execSQL("ALTER TABLE recordings ADD COLUMN confirmed INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "INSERT INTO recordings (id, text, type, confidence, source, createdAt, retention, confirmed) " +
                    "VALUES ('r-v2', 'Купить молоко и хлеб', 'LIST', 85, 'RULES', 1700000000000, 'UNTIL_CONFIRMED', 0)"
            )
            db.execSQL("PRAGMA user_version = 2")
        } finally {
            db.close()
        }
    }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf<Any>(table)
        ).use { it.moveToFirst() }

    private fun tableNames(db: SupportSQLiteDatabase, pragma: String): List<String> =
        db.query(pragma).use { cursor ->
            val result = mutableListOf<String>()
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                result.add(cursor.getString(nameIndex))
            }
            result
        }

    private data class ForeignKeyInfo(
        val table: String,
        val from: String,
        val to: String,
        val onDelete: String
    )

    private fun foreignKeys(
        db: SupportSQLiteDatabase,
        table: String
    ): List<ForeignKeyInfo> =
        db.query("PRAGMA foreign_key_list(`$table`)").use { cursor ->
            val result = mutableListOf<ForeignKeyInfo>()
            val tableIndex = cursor.getColumnIndex("table")
            val fromIndex = cursor.getColumnIndex("from")
            val toIndex = cursor.getColumnIndex("to")
            val onDeleteIndex = cursor.getColumnIndex("on_delete")
            while (cursor.moveToNext()) {
                result.add(
                    ForeignKeyInfo(
                        table = cursor.getString(tableIndex),
                        from = cursor.getString(fromIndex),
                        to = cursor.getString(toIndex),
                        onDelete = cursor.getString(onDeleteIndex)
                    )
                )
            }
            result
        }
}
