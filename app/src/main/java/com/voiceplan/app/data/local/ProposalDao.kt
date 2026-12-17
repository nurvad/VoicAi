package com.voiceplan.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ProposalDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entity: ProposalEntity)

    @Query("SELECT * FROM proposals WHERE id = :id")
    fun byId(id: String): ProposalEntity?

    @Query("SELECT * FROM proposals ORDER BY createdAt ASC, id ASC")
    fun all(): List<ProposalEntity>

    @Query("SELECT * FROM proposals WHERE recordingId = :recordingId ORDER BY createdAt ASC, id ASC")
    fun byRecording(recordingId: String): List<ProposalEntity>

    @Query("DELETE FROM proposals WHERE id = :id")
    fun deleteById(id: String)
}