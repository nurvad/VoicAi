package com.voiceplan.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ListDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertList(entity: ListEntity)

    @Query("SELECT * FROM lists ORDER BY name ASC, id ASC")
    fun lists(): List<ListEntity>

    @Query("SELECT * FROM lists WHERE id = :id")
    fun getList(id: String): ListEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertItem(entity: ListItemEntity)

    @Query("SELECT * FROM list_items WHERE id = :id")
    fun getItem(id: String): ListItemEntity?

    @Query("SELECT COALESCE(MAX(position), -1) FROM list_items WHERE listId = :listId")
    fun maxPosition(listId: String): Int

    @Query("SELECT * FROM list_items WHERE listId = :listId ORDER BY position ASC, id ASC")
    fun itemsOf(listId: String): List<ListItemEntity>

    @Query("UPDATE list_items SET state = CASE WHEN state = 'OPEN' THEN 'DONE' ELSE 'OPEN' END WHERE id = :id")
    fun toggleItem(id: String)

    @Query("DELETE FROM lists WHERE id = :id")
    fun deleteList(id: String)

    @Query("DELETE FROM list_items WHERE id = :id")
    fun deleteItem(id: String)

    @Query("UPDATE list_items SET position = :position WHERE id = :id")
    fun updateItemPosition(id: String, position: Int)
}