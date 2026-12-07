package com.example.engine.world

enum class WorldDimension(
    val id: String,
    val displayName: String,
    val seedSalt: Long,
    val defaultSpawnY: Int,
    val accentColorHex: Long
) {
    OVERLAND(
        id = "overland",
        displayName = "The Overland",
        seedSalt = 0L,
        defaultSpawnY = 60,
        accentColorHex = 0xFF567D46L
    ),
    ASHEN_DEPTHS(
        id = "ashen_depths",
        displayName = "Ashen Depths",
        seedSalt = 0x4A5348454E444550L,
        defaultSpawnY = 48,
        accentColorHex = 0xFFD94E28L
    ),
    VOID_EXPANSE(
        id = "void_expanse",
        displayName = "Void Expanse",
        seedSalt = 0x564F494445585041L,
        defaultSpawnY = 64,
        accentColorHex = 0xFF8F5BD9L
    ),
    DROWNED_KINGDOM(
        id = "drowned_kingdom",
        displayName = "Drowned Kingdom",
        seedSalt = 0x44524F574E45444BL,
        defaultSpawnY = 72,
        accentColorHex = 0xFF2F9EB8L
    );

    companion object {
        fun fromId(id: String?): WorldDimension =
            entries.firstOrNull { it.id == id } ?: OVERLAND
    }
}
