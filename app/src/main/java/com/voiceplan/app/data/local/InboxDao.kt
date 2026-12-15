package com.voiceplan.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface InboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: RecordingEntity)

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun getAll(): List<RecordingEntity>
}
