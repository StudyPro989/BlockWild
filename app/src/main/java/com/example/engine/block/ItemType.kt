package com.example.engine.block

enum class ItemKind {
    BLOCK,
    MATERIAL,
    TOOL,
    WEAPON,
    FOOD
}

enum class ItemType(
    val id: Int,
    val displayName: String,
    val kind: ItemKind,
    val swatchColor: Long,
    val maxStack: Int = 64,
    val maxDurability: Int = -1,
    val toolPreference: ToolPreference = ToolPreference.NONE,
    val toolTier: Int = 0,
    val mineSpeedMultiplier: Float = 1f,
    val attackDamage: Int = 2,
    val hungerRestore: Int = 0,
    val healthRestore: Int = 0,
    val fuelSeconds: Float = 0f
) {
    // Materials (101..109)
    STICK(101, "Timber Stick", ItemKind.MATERIAL, 0xFF916E45L, fuelSeconds = 5f),
    COAL(102, "Charcoal Lump", ItemKind.MATERIAL, 0xFF282A2CL, fuelSeconds = 36f),
    COPPER_INGOT(103, "Copper Ingot", ItemKind.MATERIAL, 0xFFC77346L),
    IRONSTONE_INGOT(104, "Ironstone Bar", ItemKind.MATERIAL, 0xFFB8ACA0L),
    GOLD_INGOT(105, "Gilded Ingot", ItemKind.MATERIAL, 0xFFE3B644L),
    AMBER_SHARD(106, "Amber Shard", ItemKind.MATERIAL, 0xFFF5A931L),
    CRYSTAL_SHARD(107, "Prism Shard", ItemKind.MATERIAL, 0xFF56D4DAL),
    CORAL_PEARL(108, "Reef Pearl", ItemKind.MATERIAL, 0xFFE88F82L),

    // Tools & Weapons (110..119)
    WOOD_PICKAXE(
        id = 110,
        displayName = "Timber Pickaxe",
        kind = ItemKind.TOOL,
        swatchColor = 0xFF9C7649L,
        maxStack = 1,
        maxDurability = 64,
        toolPreference = ToolPreference.PICKAXE,
        toolTier = 1,
        mineSpeedMultiplier = 2.1f,
        attackDamage = 3
    ),
    STONE_PICKAXE(
        id = 111,
        displayName = "Stone Pickaxe",
        kind = ItemKind.TOOL,
        swatchColor = 0xFF7D827EL,
        maxStack = 1,
        maxDurability = 135,
        toolPreference = ToolPreference.PICKAXE,
        toolTier = 2,
        mineSpeedMultiplier = 3.2f,
        attackDamage = 4
    ),
    IRONSTONE_PICKAXE(
        id = 112,
        displayName = "Ironstone Pick",
        kind = ItemKind.TOOL,
        swatchColor = 0xFFC8BDB2L,
        maxStack = 1,
        maxDurability = 280,
        toolPreference = ToolPreference.PICKAXE,
        toolTier = 3,
        mineSpeedMultiplier = 4.6f,
        attackDamage = 5
    ),
    WOOD_AXE(
        id = 113,
        displayName = "Timber Axe",
        kind = ItemKind.TOOL,
        swatchColor = 0xFF8C663AL,
        maxStack = 1,
        maxDurability = 64,
        toolPreference = ToolPreference.AXE,
        toolTier = 1,
        mineSpeedMultiplier = 2.2f,
        attackDamage = 4
    ),
    STONE_AXE(
        id = 114,
        displayName = "Stone Hatchet",
        kind = ItemKind.TOOL,
        swatchColor = 0xFF6B706CL,
        maxStack = 1,
        maxDurability = 135,
        toolPreference = ToolPreference.AXE,
        toolTier = 2,
        mineSpeedMultiplier = 3.4f,
        attackDamage = 5
    ),
    STONE_BLADE(
        id = 115,
        displayName = "Flint Spear",
        kind = ItemKind.WEAPON,
        swatchColor = 0xFF8E948EL,
        maxStack = 1,
        maxDurability = 120,
        attackDamage = 7
    ),
    COPPER_PICKAXE(
        id = 116,
        displayName = "Copper Pickaxe",
        kind = ItemKind.TOOL,
        swatchColor = 0xFFC77346L,
        maxStack = 1,
        maxDurability = 185,
        toolPreference = ToolPreference.PICKAXE,
        toolTier = 2,
        mineSpeedMultiplier = 3.8f,
        attackDamage = 4
    ),
    GILDED_BLADE(
        id = 117,
        displayName = "Gilded Glaive",
        kind = ItemKind.WEAPON,
        swatchColor = 0xFFE3B644L,
        maxStack = 1,
        maxDurability = 220,
        attackDamage = 9
    ),
    CINDER_INGOT(109, "Cinder Ingot", ItemKind.MATERIAL, 0xFFF06A28L),
    CINDER_PICKAXE(
        id = 118,
        displayName = "Cinder Pickaxe",
        kind = ItemKind.TOOL,
        swatchColor = 0xFFF06A28L,
        maxStack = 1,
        maxDurability = 420,
        toolPreference = ToolPreference.PICKAXE,
        toolTier = 4,
        mineSpeedMultiplier = 5.6f,
        attackDamage = 6
    ),
    VOID_BLADE(
        id = 119,
        displayName = "Void Edge",
        kind = ItemKind.WEAPON,
        swatchColor = 0xFFC85CFFL,
        maxStack = 1,
        maxDurability = 360,
        attackDamage = 12
    ),

    // Food (120..129)
    WILD_BERRIES(120, "Wild Berries", ItemKind.FOOD, 0xFFB83B5EL, hungerRestore = 3, healthRestore = 1),
    APPLE(121, "Forest Apple", ItemKind.FOOD, 0xFFC74636L, hungerRestore = 4, healthRestore = 2),
    RAW_MEAT(122, "Raw Venison", ItemKind.FOOD, 0xFFB05852L, hungerRestore = 2, healthRestore = 0),
    COOKED_MEAT(123, "Roasted Haunch", ItemKind.FOOD, 0xFF8C4626L, hungerRestore = 8, healthRestore = 4),
    TRAIL_BREAD(124, "Berry Ration", ItemKind.FOOD, 0xFFD1A45BL, hungerRestore = 6, healthRestore = 3),
    SUNFRUIT(125, "Jungle Sunfruit", ItemKind.FOOD, 0xFFE3A832L, hungerRestore = 5, healthRestore = 2),
    MUSHROOM_STEW(126, "Lumen Broth", ItemKind.FOOD, 0xFF53A89BL, hungerRestore = 9, healthRestore = 5),

    // Phase 4 Dimension Treasures & Sea Provisions (130..132)
    VOID_SHARD(130, "Void Shard", ItemKind.MATERIAL, 0xFFC85CFFL),
    TIDE_PEARL(131, "Tide Pearl", ItemKind.MATERIAL, 0xFF5FE6DCL),
    GLOW_KELP_ROLL(132, "Sea Kelp Roll", ItemKind.FOOD, 0xFF368A66L, hungerRestore = 5, healthRestore = 3),

    // Phase 5 Boss Trophies & Legendary Relics (133..140)
    ELDER_HEART(133, "Elderroot Heart", ItemKind.MATERIAL, 0xFF7EC845L),
    TITAN_EMBER(134, "Titan Core", ItemKind.MATERIAL, 0xFFF2762EL),
    ABYSSAL_CREST(135, "Sovereign Crest", ItemKind.MATERIAL, 0xFF45E8DCL),
    VOID_CROWN(136, "Voidwing Crown", ItemKind.MATERIAL, 0xFFD972FFL),
    ELDER_GREATAXE(
        id = 137,
        displayName = "Elderwood Axe",
        kind = ItemKind.TOOL,
        swatchColor = 0xFF7EC845L,
        maxStack = 1,
        maxDurability = 520,
        toolPreference = ToolPreference.AXE,
        toolTier = 4,
        mineSpeedMultiplier = 6.2f,
        attackDamage = 13
    ),
    TITAN_HAMMER(
        id = 138,
        displayName = "Titan Pickmaul",
        kind = ItemKind.TOOL,
        swatchColor = 0xFFF2762EL,
        maxStack = 1,
        maxDurability = 620,
        toolPreference = ToolPreference.PICKAXE,
        toolTier = 5,
        mineSpeedMultiplier = 7.0f,
        attackDamage = 14
    ),
    TIDE_TRIDENT(
        id = 139,
        displayName = "Tide Trident",
        kind = ItemKind.WEAPON,
        swatchColor = 0xFF45E8DCL,
        maxStack = 1,
        maxDurability = 560,
        attackDamage = 15
    ),
    VOIDWING_EDGE(
        id = 140,
        displayName = "Voidwing Blade",
        kind = ItemKind.WEAPON,
        swatchColor = 0xFFD972FFL,
        maxStack = 1,
        maxDurability = 720,
        attackDamage = 18
    );

    companion object {
        private val byId = entries.associateBy { it.id }

        fun fromId(id: Int): ItemType? = byId[id]

        fun displayNameFor(id: Int): String =
            BlockType.fromItemId(id)?.displayName ?: fromId(id)?.displayName ?: "Unknown"

        fun maxStackFor(id: Int): Int =
            if (id in 1..99) 64 else (fromId(id)?.maxStack ?: 64)

        fun fuelDurationFor(id: Int): Float = when (id) {
            BlockType.OAK_LOG.id.toInt(), BlockType.PINE_LOG.id.toInt() -> 15f
            BlockType.PLANKS.id.toInt() -> 10f
            else -> fromId(id)?.fuelSeconds ?: 0f
        }

        val allNonBlockItems: List<ItemType> = entries.toList()
    }
}
