package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "worlds")
data class WorldEntity(
    @PrimaryKey val worldId: String,
    val name: String,
    val seed: Long,
    val gameMode: String,
    val difficulty: String,
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val yawRad: Float,
    val pitchRad: Float,
    val timeOfDay: Float,
    val health: Int,
    val hunger: Int,
    val selectedSlot: Int,
    val inventoryJson: String,
    val createdAt: Long,
    val lastPlayedAt: Long
)
