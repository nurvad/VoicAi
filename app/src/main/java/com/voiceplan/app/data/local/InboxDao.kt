package com.voiceplan.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface InboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: RecordingEntity)

    @Query("SELECT * FROM recordings ORDER BY createdAt DESC, id DESC")
    fun getAll(): List<RecordingEntity>

    @Query("SELECT * FROM recordings WHERE id = :id")
    fun getById(id: String): RecordingEntity?

    @Query("UPDATE recordings SET confirmed = 1, retention = 'RETAINED' WHERE id = :id")
    fun updateConfirmed(id: String)

    @Query("DELETE FROM recordings WHERE id = :id")
    fun deleteById(id: String)

    @Query("UPDATE recordings SET type = :type, confidence = :confidence, source = :source WHERE id = :id")
    fun updateLabel(id: String, type: String, confidence: Int, source: String)
}
