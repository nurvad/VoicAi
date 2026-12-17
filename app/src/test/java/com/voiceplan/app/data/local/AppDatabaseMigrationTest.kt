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
    fun `миграция v2 в v3 сохраняет записи и создаёт таблицы списков`() {
        val context = RuntimeEnvironment.getApplication()
        val dbName = "migration-v2-v3-test.db"
        context.deleteDatabase(dbName)
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        createV2Database(file)

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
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
            assertEquals(3, schema.version)
            assertTrue(tableExists(schema, "lists"))
            assertTrue(tableExists(schema, "list_items"))
            val indices = tableNames(schema, "PRAGMA index_list(`list_items`)")
            assertTrue("index_list_items_listId" in indices)
            assertTrue("index_list_items_parentId" in indices)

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
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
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
