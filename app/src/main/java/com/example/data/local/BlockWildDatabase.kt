package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface WorldDao {
    @Query("SELECT * FROM worlds ORDER BY lastPlayedAt DESC")
    fun observeAllWorlds(): Flow<List<WorldEntity>>

    @Query("SELECT * FROM worlds WHERE worldId = :worldId LIMIT 1")
    suspend fun getWorldById(worldId: String): WorldEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorld(world: WorldEntity)

    @Query("UPDATE worlds SET name = :newName WHERE worldId = :worldId")
    suspend fun renameWorld(worldId: String, newName: String)

    @Query("DELETE FROM worlds WHERE worldId = :worldId")
    suspend fun deleteWorld(worldId: String)
}

@Database(entities = [WorldEntity::class], version = 1, exportSchema = false)
abstract class BlockWildDatabase : RoomDatabase() {
    abstract fun worldDao(): WorldDao
}
