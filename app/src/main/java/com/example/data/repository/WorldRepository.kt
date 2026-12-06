package com.example.data.repository

import com.example.data.local.ChunkDeltaStorage
import com.example.data.local.WorldDao
import com.example.data.local.WorldEntity
import com.example.engine.player.Difficulty
import com.example.engine.player.GameMode
import com.example.engine.player.PlayerInventory
import com.example.engine.world.WorldGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class WorldRepository(
    private val worldDao: WorldDao,
    val chunkStorage: ChunkDeltaStorage
) {
    val allWorlds: Flow<List<WorldEntity>> = worldDao.observeAllWorlds()

    suspend fun getWorld(worldId: String): WorldEntity? = worldDao.getWorldById(worldId)

    suspend fun createWorld(
        name: String,
        seedInput: String,
        gameMode: GameMode,
        difficulty: Difficulty
    ): WorldEntity = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifBlank { "Mossvale Frontier" }
        val seed = parseOrGenerateSeed(seedInput)
        val gen = WorldGenerator(seed)
        val spawnY = gen.findSafeSpawnY(8, 8).toFloat()
        val now = System.currentTimeMillis()
        val starterInv = PlayerInventory.createStarterInventory(gameMode).toJson()

        val entity = WorldEntity(
            worldId = UUID.randomUUID().toString(),
            name = cleanName,
            seed = seed,
            gameMode = gameMode.name,
            difficulty = difficulty.name,
            playerX = 8.5f,
            playerY = spawnY,
            playerZ = 8.5f,
            yawRad = 0.35f,
            pitchRad = -0.15f,
            timeOfDay = 0.28f,
            health = 20,
            hunger = 20,
            selectedSlot = 0,
            inventoryJson = starterInv,
            createdAt = now,
            lastPlayedAt = now
        )
        worldDao.upsertWorld(entity)
        entity
    }

    suspend fun saveWorldMetadata(entity: WorldEntity) = withContext(Dispatchers.IO) {
        worldDao.upsertWorld(entity.copy(lastPlayedAt = System.currentTimeMillis()))
    }

    suspend fun renameWorld(worldId: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            worldDao.renameWorld(worldId, clean)
        }
    }

    suspend fun deleteWorld(worldId: String) = withContext(Dispatchers.IO) {
        worldDao.deleteWorld(worldId)
        chunkStorage.deleteWorldData(worldId)
    }

    private fun parseOrGenerateSeed(input: String): Long {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return System.currentTimeMillis() xor (System.nanoTime() shl 16)
        }
        return trimmed.toLongOrNull() ?: trimmed.hashCode().toLong() * 2654435761L
    }
}
