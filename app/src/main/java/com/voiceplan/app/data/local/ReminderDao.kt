package com.voiceplan.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ReminderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entity: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    fun delete(id: String)

    @Query("SELECT * FROM reminders ORDER BY dueAt ASC, id ASC")
    fun all(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    fun byId(id: String): ReminderEntity?
}