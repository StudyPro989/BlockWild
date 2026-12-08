package com.example.engine.creature

import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.player.Difficulty
import com.example.engine.player.ItemStack
import com.example.engine.world.ChunkData
import com.example.engine.world.DimensionGenerators
import com.example.engine.world.StructureAnchor
import com.example.engine.world.SurfaceBiome
import com.example.engine.world.WorldDimension
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class CreatureDisposition {
    FRIENDLY,
    NEUTRAL,
    NPC,
    HOSTILE
}

enum class NpcProfession(val title: String, val greeting: String) {
    SETTLER(
        "Frontier Settler",
        "Welcome to our settlement! Keep your lantern lit after dusk — Dusk Prowlers roam when the sun sets."
    ),
    BLACKSMITH(
        "Village Toolsmith",
        "Smelt Ironstone and Copper in a Stone Furnace, or barter rare shards with our Caravan Trader."
    ),
    HERBALIST(
        "Woodland Forager",
        "Check Mushroom Forests for Lumen Caps and Deep Oceans for Reef Pearls."
    ),
    CARAVAN_TRADER(
        "Caravan Trader",
        "I trade frontier tools, rations, and lanterns for Amber, Prism Shards, and Reef Pearls!"
    )
}

data class TraderOffer(
    val id: String,
    val costItemId: Int,
    val costCount: Int,
    val rewardItemId: Int,
    val rewardCount: Int
)

enum class CreatureSpecies(
    val displayName: String,
    val disposition: CreatureDisposition,
    val maxHealth: Int,
    val halfWidth: Float,
    val height: Float,
    val wanderSpeed: Float,
    val activeSpeed: Float,
    val isAquatic: Boolean = false,
    val isFlying: Boolean = false,
    val isBoss: Boolean = false,
    val bossSubtitle: String = "",
    val accentColorHex: Long = 0xFFE39B2DL,
    val baseDamage: Int = 2,
    val specialAttackName: String = ""
) {
    MOSSBUCK("Mossbuck", CreatureDisposition.FRIENDLY, 10, 0.42f, 1.45f, 1.7f, 4.5f),
    TIMBERBOAR("Timberboar", CreatureDisposition.FRIENDLY, 12, 0.40f, 0.95f, 1.5f, 4.0f),
    MEADOWBIRD("Meadowbird", CreatureDisposition.FRIENDLY, 4, 0.22f, 0.55f, 1.4f, 3.8f),
    REEFFISH("Reef Fin", CreatureDisposition.FRIENDLY, 4, 0.24f, 0.45f, 1.6f, 3.4f, isAquatic = true),
    SHROOMLING("Shroomling", CreatureDisposition.FRIENDLY, 8, 0.30f, 0.78f, 1.4f, 3.6f),
    WOOL_SHEEP("Wooly Sheep", CreatureDisposition.FRIENDLY, 8, 0.42f, 1.05f, 1.35f, 3.5f),
    MEADOW_RABBIT("Brush Rabbit", CreatureDisposition.FRIENDLY, 4, 0.24f, 0.52f, 1.6f, 4.6f),
    TIMBER_WOLF("Timber Wolf", CreatureDisposition.NEUTRAL, 12, 0.36f, 0.92f, 1.8f, 4.7f, baseDamage = 3),
    HIGHLAND_BEAR("Grizzly Bear", CreatureDisposition.NEUTRAL, 22, 0.54f, 1.40f, 1.4f, 4.1f, baseDamage = 4),
    FROST_FOX("Arctic Fox", CreatureDisposition.FRIENDLY, 8, 0.32f, 0.72f, 1.9f, 4.9f),
    GLACIER_PENGUIN("Glacier Penguin", CreatureDisposition.FRIENDLY, 8, 0.28f, 0.82f, 1.25f, 3.2f),
    MOUNTAIN_GOAT("Crag Goat", CreatureDisposition.NEUTRAL, 12, 0.38f, 1.05f, 1.6f, 4.4f, baseDamage = 3),
    DESERT_CAMEL("Dune Camel", CreatureDisposition.FRIENDLY, 18, 0.50f, 1.95f, 1.45f, 3.8f),
    JUNGLE_PARROT("Sun Parrot", CreatureDisposition.FRIENDLY, 5, 0.22f, 0.55f, 2.0f, 4.5f, isFlying = true),
    JUNGLE_PANTHER("Canopy Panther", CreatureDisposition.NEUTRAL, 16, 0.40f, 0.96f, 1.95f, 5.1f, baseDamage = 4),
    SWAMP_FROG("Fen Frog", CreatureDisposition.FRIENDLY, 6, 0.26f, 0.48f, 1.4f, 3.6f),
    SEA_TURTLE("Reef Turtle", CreatureDisposition.FRIENDLY, 14, 0.44f, 0.55f, 1.3f, 3.0f, isAquatic = true),
    HONEY_BEE("Meadow Bee", CreatureDisposition.NEUTRAL, 4, 0.20f, 0.40f, 1.8f, 4.2f, isFlying = true, baseDamage = 1),
    VILLAGER("Villager", CreatureDisposition.NPC, 16, 0.32f, 1.75f, 1.4f, 3.4f),
    TRADER("Caravan Trader", CreatureDisposition.NPC, 18, 0.34f, 1.80f, 1.3f, 3.4f),
    DUSK_PROWLER("Dusk Prowler", CreatureDisposition.HOSTILE, 14, 0.38f, 1.15f, 1.9f, 3.9f),
    MOSS_CRAWLER("Stone Crawler", CreatureDisposition.HOSTILE, 16, 0.44f, 0.90f, 1.4f, 3.1f),
    ASH_STALKER("Ash Stalker", CreatureDisposition.HOSTILE, 18, 0.40f, 1.35f, 1.8f, 4.3f),
    VOID_DRIFTER("Void Drifter", CreatureDisposition.HOSTILE, 16, 0.36f, 1.45f, 1.6f, 3.8f),
    TIDE_SERPENT("Tide Serpent", CreatureDisposition.HOSTILE, 16, 0.38f, 0.85f, 2.0f, 4.4f, isAquatic = true),
    ELDERROOT(
        displayName = "Elderroot",
        disposition = CreatureDisposition.HOSTILE,
        maxHealth = 140,
        halfWidth = 0.72f,
        height = 2.85f,
        wanderSpeed = 1.5f,
        activeSpeed = 3.6f,
        isBoss = true,
        bossSubtitle = "Overland Forest Warden",
        accentColorHex = 0xFF7EC845L,
        baseDamage = 4,
        specialAttackName = "Root Slam"
    ),
    CINDER_TITAN(
        displayName = "Cinder Titan",
        disposition = CreatureDisposition.HOSTILE,
        maxHealth = 180,
        halfWidth = 0.78f,
        height = 3.05f,
        wanderSpeed = 1.6f,
        activeSpeed = 3.9f,
        isBoss = true,
        bossSubtitle = "Ashen Forge Colossus",
        accentColorHex = 0xFFF2762EL,
        baseDamage = 5,
        specialAttackName = "Molten Shockwave"
    ),
    TIDE_SOVEREIGN(
        displayName = "Tide Sovereign",
        disposition = CreatureDisposition.HOSTILE,
        maxHealth = 170,
        halfWidth = 0.70f,
        height = 2.30f,
        wanderSpeed = 1.8f,
        activeSpeed = 4.5f,
        isAquatic = true,
        isBoss = true,
        bossSubtitle = "Abyssal Reef Monarch",
        accentColorHex = 0xFF45E8DCL,
        baseDamage = 5,
        specialAttackName = "Tidal Surge"
    ),
    VOIDWING(
        displayName = "Voidwing",
        disposition = CreatureDisposition.HOSTILE,
        maxHealth = 220,
        halfWidth = 0.82f,
        height = 2.40f,
        wanderSpeed = 2.2f,
        activeSpeed = 4.9f,
        isFlying = true,
        isBoss = true,
        bossSubtitle = "Astral Void Sovereign",
        accentColorHex = 0xFFD972FFL,
        baseDamage = 6,
        specialAttackName = "Void Nova"
    )
}

enum class CreatureAiState {
    IDLE,
    WANDER,
    FLEE,
    CHASE
}

data class BossHudState(
    val name: String,
    val subtitle: String,
    val health: Int,
    val maxHealth: Int,
    val isEnraged: Boolean,
    val accentColorHex: Long
)

data class CreatureRenderData(
    val species: CreatureSpecies,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val walkPhase: Float,
    val hurtFlash: Boolean,
    val isCharging: Boolean = false,
    val isPhase2: Boolean = false
)

class CreatureEntity(
    val id: Int,
    val species: CreatureSpecies,
    var x: Float,
    var y: Float,
    var z: Float,
    var yawRad: Float = 0f,
    val profession: NpcProfession = NpcProfession.SETTLER,
    val homeX: Float = x,
    val homeZ: Float = z
) {
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var health: Int = species.maxHealth
    var aiState: CreatureAiState = CreatureAiState.IDLE
    var stateTimer: Float = 2f
    var walkPhase: Float = 0f
    var hurtFlashTimer: Float = 0f
    var attackCooldown: Float = 0f
    var specialCooldown: Float = 4.5f
    var chargeWindup: Float = 0f
    var isGrounded: Boolean = false
    var isProvoked: Boolean = false

    val isPhase2: Boolean
        get() = species.isBoss && health * 2 <= species.maxHealth
}

class CreatureManager(seed: Long) {
    private val rng = Random(seed xor 0x2F4C891BL)
    private val creatures = ArrayList<CreatureEntity>()
    private var nextId = 1
    private var spawnCooldown = 1.2f

    companion object {
        val TRADER_OFFERS: List<TraderOffer> = listOf(
            TraderOffer("trade_lanterns", ItemType.COAL.id, 3, BlockType.LANTERN.id.toInt(), 4),
            TraderOffer("trade_rations", ItemType.CORAL_PEARL.id, 2, ItemType.COOKED_MEAT.id, 3),
            TraderOffer("trade_copper_pick", ItemType.AMBER_SHARD.id, 2, ItemType.COPPER_PICKAXE.id, 1),
            TraderOffer("trade_iron_pick", ItemType.CRYSTAL_SHARD.id, 3, ItemType.IRONSTONE_PICKAXE.id, 1),
            TraderOffer("trade_spear", ItemType.COPPER_INGOT.id, 4, ItemType.STONE_BLADE.id, 1),
            TraderOffer("trade_glaive", ItemType.GOLD_INGOT.id, 3, ItemType.GILDED_BLADE.id, 1),
            TraderOffer("trade_stew", ItemType.AMBER_SHARD.id, 1, ItemType.MUSHROOM_STEW.id, 2)
        )
    }

    fun clear() {
        creatures.clear()
        spawnCooldown = 1.0f
    }

    fun spawnCreature(
        species: CreatureSpecies,
        x: Float,
        y: Float,
        z: Float,
        yawRad: Float = 0f
    ): CreatureEntity {
        val entity = CreatureEntity(
            id = nextId++,
            species = species,
            x = x,
            y = y,
            z = z,
            yawRad = yawRad
        )
        creatures.add(entity)
        return entity
    }

    fun summonBoss(
        species: CreatureSpecies,
        x: Float,
        y: Float,
        z: Float,
        yawRad: Float = 0f
    ): CreatureEntity {
        val boss = CreatureEntity(
            id = nextId++,
            species = species,
            x = x,
            y = y,
            z = z,
            yawRad = yawRad
        ).apply {
            aiState = CreatureAiState.CHASE
            stateTimer = 4.0f
            specialCooldown = 4.0f
        }
        creatures.add(boss)
        return boss
    }

    fun activeBossNear(
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        maxDist: Float = 48f
    ): BossHudState? {
        val maxDistSq = maxDist * maxDist
        val boss = creatures
            .filter { it.species.isBoss && it.health > 0 }
            .minByOrNull { c ->
                val dx = c.x - playerX
                val dy = c.y - playerY
                val dz = c.z - playerZ
                dx * dx + dy * dy + dz * dz
            } ?: return null
        val dx = boss.x - playerX
        val dy = boss.y - playerY
        val dz = boss.z - playerZ
        if (dx * dx + dy * dy + dz * dz > maxDistSq) return null
        return BossHudState(
            name = boss.species.displayName,
            subtitle = boss.species.bossSubtitle,
            health = boss.health,
            maxHealth = boss.species.maxHealth,
            isEnraged = boss.isPhase2,
            accentColorHex = boss.species.accentColorHex
        )
    }

    fun snapshotForRender(): List<CreatureRenderData> {
        return creatures.map {
            CreatureRenderData(
                species = it.species,
                x = it.x,
                y = it.y,
                z = it.z,
                yawRad = it.yawRad,
                walkPhase = it.walkPhase,
                hurtFlash = it.hurtFlashTimer > 0f,
                isCharging = it.chargeWindup > 0f,
                isPhase2 = it.isPhase2
            )
        }
    }

    fun raycastCreature(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        maxDist: Float
    ): CreatureEntity? = raycastCreatureHit(ox, oy, oz, dx, dy, dz, maxDist)?.first

    fun raycastCreatureHit(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        maxDist: Float
    ): Pair<CreatureEntity, Float>? {
        var best: CreatureEntity? = null
        var bestT = maxDist
        for (c in creatures) {
            if (c.health <= 0) continue
            val r = c.species.halfWidth + if (c.species.isBoss) 0.48f else 0.35f
            val heights = if (c.species.isBoss) {
                floatArrayOf(0.28f, 0.56f, 0.84f)
            } else {
                floatArrayOf(0.55f)
            }
            for (hf in heights) {
                val cx = c.x
                val cy = c.y + c.species.height * hf
                val cz = c.z
                val vx = cx - ox
                val vy = cy - oy
                val vz = cz - oz
                val proj = vx * dx + vy * dy + vz * dz
                if (proj < 0.2f || proj > bestT) continue
                val closestX = ox + dx * proj - cx
                val closestY = oy + dy * proj - cy
                val closestZ = oz + dz * proj - cz
                val distSq = closestX * closestX + closestY * closestY + closestZ * closestZ
                if (distSq <= r * r) {
                    best = c
                    bestT = proj
                    break
                }
            }
        }
        return best?.let { it to bestT }
    }

    fun findCreaturesInRadius(
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float
    ): List<CreatureEntity> {
        val out = ArrayList<CreatureEntity>()
        val maxR = radius.coerceAtLeast(0.1f)
        for (c in creatures) {
            if (c.health <= 0) continue
            val midY = c.y + c.species.height * 0.5f
            val dx = c.x - cx
            val dy = midY - cy
            val dz = c.z - cz
            val hitR = maxR + c.species.halfWidth
            if (dx * dx + dy * dy + dz * dz <= hitR * hitR) {
                out.add(c)
            }
        }
        return out
    }

    fun damageCreature(
        entity: CreatureEntity,
        damage: Int,
        attackerX: Float,
        attackerZ: Float
    ): List<ItemStack> {
        entity.health -= damage
        entity.hurtFlashTimer = 0.24f
        val kx = entity.x - attackerX
        val kz = entity.z - attackerZ
        val len = sqrt(kx * kx + kz * kz).coerceAtLeast(0.01f)
        val knockScale = if (entity.species.isBoss) 0.35f else 1f
        entity.vx = (kx / len) * 4.5f * knockScale
        entity.vz = (kz / len) * 4.5f * knockScale
        entity.vy = if (entity.species.isAquatic || entity.species.isFlying) 0.5f else (4.2f * knockScale)
        if (entity.species.disposition == CreatureDisposition.HOSTILE ||
            entity.species.disposition == CreatureDisposition.NEUTRAL
        ) {
            entity.isProvoked = true
            entity.aiState = CreatureAiState.CHASE
            entity.stateTimer = 8.0f
        } else {
            entity.yawRad = atan2(kx, -kz)
            entity.aiState = CreatureAiState.FLEE
            entity.stateTimer = 4.5f
        }

        if (entity.health <= 0) {
            creatures.remove(entity)
            return when (entity.species) {
                CreatureSpecies.MOSSBUCK, CreatureSpecies.TIMBERBOAR -> listOf(
                    ItemStack(ItemType.RAW_MEAT.id, rng.nextInt(1, 3))
                )
                CreatureSpecies.MEADOWBIRD -> listOf(ItemStack(ItemType.FEATHER.id, rng.nextInt(1, 3)))
                CreatureSpecies.REEFFISH -> listOf(ItemStack(ItemType.CORAL_PEARL.id, 1))
                CreatureSpecies.SHROOMLING -> listOf(ItemStack(BlockType.GLOW_SHROOM.id.toInt(), 1))
                CreatureSpecies.WOOL_SHEEP -> listOf(
                    ItemStack(ItemType.WOOL_TUFT.id, rng.nextInt(1, 3)),
                    ItemStack(ItemType.RAW_MEAT.id, 1)
                )
                CreatureSpecies.MEADOW_RABBIT -> listOf(
                    ItemStack(ItemType.ANIMAL_HIDE.id, 1),
                    ItemStack(ItemType.RAW_MEAT.id, 1)
                )
                CreatureSpecies.TIMBER_WOLF -> listOf(
                    ItemStack(ItemType.ANIMAL_HIDE.id, 1),
                    ItemStack(ItemType.RAW_MEAT.id, 1)
                )
                CreatureSpecies.HIGHLAND_BEAR -> listOf(
                    ItemStack(ItemType.RAW_MEAT.id, rng.nextInt(2, 4)),
                    ItemStack(ItemType.ANIMAL_HIDE.id, rng.nextInt(1, 3))
                )
                CreatureSpecies.FROST_FOX -> listOf(
                    ItemStack(ItemType.ANIMAL_HIDE.id, 1),
                    if (rng.nextInt(4) == 0) ItemStack(ItemType.AMBER_SHARD.id, 1) else ItemStack(ItemType.RAW_MEAT.id, 1)
                )
                CreatureSpecies.GLACIER_PENGUIN -> listOf(
                    ItemStack(ItemType.FEATHER.id, rng.nextInt(1, 3)),
                    ItemStack(ItemType.RAW_MEAT.id, 1)
                )
                CreatureSpecies.MOUNTAIN_GOAT -> listOf(
                    ItemStack(ItemType.RAW_MEAT.id, rng.nextInt(1, 3)),
                    ItemStack(ItemType.ANIMAL_HIDE.id, 1)
                )
                CreatureSpecies.DESERT_CAMEL -> listOf(
                    ItemStack(ItemType.ANIMAL_HIDE.id, rng.nextInt(1, 3)),
                    ItemStack(ItemType.RAW_MEAT.id, rng.nextInt(1, 3))
                )
                CreatureSpecies.JUNGLE_PARROT -> listOf(ItemStack(ItemType.FEATHER.id, rng.nextInt(1, 3)))
                CreatureSpecies.JUNGLE_PANTHER -> listOf(
                    ItemStack(ItemType.ANIMAL_HIDE.id, rng.nextInt(1, 3)),
                    ItemStack(ItemType.RAW_MEAT.id, 1)
                )
                CreatureSpecies.SWAMP_FROG -> listOf(ItemStack(ItemType.SLIME_GEL.id, rng.nextInt(1, 3)))
                CreatureSpecies.SEA_TURTLE -> listOf(
                    ItemStack(ItemType.CORAL_PEARL.id, 1),
                    ItemStack(ItemType.GLOW_KELP_ROLL.id, 1)
                )
                CreatureSpecies.HONEY_BEE -> listOf(ItemStack(ItemType.HONEYCOMB.id, 1))
                CreatureSpecies.DUSK_PROWLER -> listOf(
                    ItemStack(ItemType.COAL.id, rng.nextInt(1, 3)),
                    if (rng.nextInt(3) == 0) ItemStack(ItemType.AMBER_SHARD.id, 1) else ItemStack(ItemType.RAW_MEAT.id, 1)
                )
                CreatureSpecies.MOSS_CRAWLER -> listOf(
                    ItemStack(ItemType.CRYSTAL_SHARD.id, 1),
                    ItemStack(ItemType.COAL.id, 1)
                )
                CreatureSpecies.VILLAGER, CreatureSpecies.TRADER -> listOf(
                    ItemStack(ItemType.TRAIL_BREAD.id, 1)
                )
                CreatureSpecies.ASH_STALKER -> listOf(
                    ItemStack(ItemType.CINDER_INGOT.id, 1),
                    ItemStack(ItemType.COAL.id, rng.nextInt(1, 3))
                )
                CreatureSpecies.VOID_DRIFTER -> listOf(
                    ItemStack(ItemType.VOID_SHARD.id, rng.nextInt(1, 3))
                )
                CreatureSpecies.TIDE_SERPENT -> listOf(
                    ItemStack(ItemType.TIDE_PEARL.id, rng.nextInt(1, 3))
                )
                CreatureSpecies.ELDERROOT -> listOf(
                    ItemStack(ItemType.ELDER_HEART.id, 1),
                    ItemStack(ItemType.AMBER_SHARD.id, rng.nextInt(2, 5)),
                    ItemStack(BlockType.OAK_LOG.id.toInt(), rng.nextInt(4, 8))
                )
                CreatureSpecies.CINDER_TITAN -> listOf(
                    ItemStack(ItemType.TITAN_EMBER.id, 1),
                    ItemStack(ItemType.CINDER_INGOT.id, rng.nextInt(3, 6)),
                    ItemStack(ItemType.GOLD_INGOT.id, rng.nextInt(2, 4))
                )
                CreatureSpecies.TIDE_SOVEREIGN -> listOf(
                    ItemStack(ItemType.ABYSSAL_CREST.id, 1),
                    ItemStack(ItemType.TIDE_PEARL.id, rng.nextInt(3, 6)),
                    ItemStack(ItemType.CORAL_PEARL.id, rng.nextInt(3, 6))
                )
                CreatureSpecies.VOIDWING -> listOf(
                    ItemStack(ItemType.VOID_CROWN.id, 1),
                    ItemStack(ItemType.VOID_SHARD.id, rng.nextInt(4, 7)),
                    ItemStack(ItemType.CRYSTAL_SHARD.id, rng.nextInt(2, 4))
                )
            }
        }
        return emptyList()
    }

    fun update(
        dt: Float,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        isNight: Boolean,
        difficulty: Difficulty,
        isSurvival: Boolean,
        maxCreatures: Int,
        dimension: WorldDimension = WorldDimension.OVERLAND,
        biomeAt: (Int, Int) -> SurfaceBiome,
        nearestVillage: (Int, Int) -> StructureAnchor?,
        getBlock: (Int, Int, Int) -> BlockType,
        onPlayerAttacked: (damage: Int, knockX: Float, knockZ: Float, attackerName: String) -> Unit,
        onBossEvent: (String) -> Unit = {}
    ) {
        // Despawn far wildlife or non-boss hostiles on Peaceful
        creatures.removeAll { c ->
            val dx = c.x - playerX
            val dz = c.z - playerZ
            val limit = if (c.species.isBoss) 110f else 60f
            val tooFar = dx * dx + dz * dz > limit * limit || (!c.species.isFlying && c.y < -10f)
            val despawnHostile = !c.species.isBoss && c.species.disposition == CreatureDisposition.HOSTILE && difficulty == Difficulty.PEACEFUL
            tooFar || despawnHostile
        }

        spawnCooldown -= dt
        if (spawnCooldown <= 0f) {
            spawnCooldown = 1.5f
            if (dimension == WorldDimension.OVERLAND) {
                val village = nearestVillage(floor(playerX).toInt(), floor(playerZ).toInt())
                if (village != null) {
                    ensureVillageNpcs(village, getBlock)
                }
            }
            if (creatures.count { !it.species.isBoss } < maxCreatures) {
                trySpawnNear(playerX, playerY, playerZ, isNight, difficulty, dimension, biomeAt, getBlock)
            }
        }

        for (c in creatures) {
            if (c.hurtFlashTimer > 0f) c.hurtFlashTimer = (c.hurtFlashTimer - dt).coerceAtLeast(0f)
            if (c.attackCooldown > 0f) c.attackCooldown = (c.attackCooldown - dt).coerceAtLeast(0f)
            if (difficulty == Difficulty.PEACEFUL && c.isProvoked) {
                c.isProvoked = false
            }

            val dxP = playerX - c.x
            val dzP = playerZ - c.z
            val distSqP = dxP * dxP + dzP * dzP

            // Skittish small wildlife flees if the player walks right up to them
            if ((c.species == CreatureSpecies.MEADOW_RABBIT || c.species == CreatureSpecies.FROST_FOX) &&
                c.aiState != CreatureAiState.FLEE &&
                distSqP <= 3.6f * 3.6f &&
                absDy(playerY, c.y) < 3f
            ) {
                c.aiState = CreatureAiState.FLEE
                c.stateTimer = 2.6f
                c.yawRad = atan2(-dxP, dzP)
            }

            // Hostile or provoked Neutral detection, special telegraph, and melee attack
            val isAggressive = c.species.disposition == CreatureDisposition.HOSTILE ||
                (c.species.disposition == CreatureDisposition.NEUTRAL && c.isProvoked)
            if (isAggressive && isSurvival && difficulty != Difficulty.PEACEFUL) {
                val detectRange = if (c.species.isBoss) 28f else 13f
                val detectVert = if (c.species.isBoss) 14f else 5f
                if (distSqP <= detectRange * detectRange && absDy(playerY, c.y) < detectVert) {
                    c.aiState = CreatureAiState.CHASE
                    c.stateTimer = 2.5f
                    c.yawRad = atan2(dxP, -dzP)

                    // Boss Special Attack Cycle
                    if (c.species.isBoss) {
                        if (c.chargeWindup > 0f) {
                            c.chargeWindup -= dt
                            if (c.chargeWindup <= 0f) {
                                c.chargeWindup = 0f
                                val len = sqrt(distSqP).coerceAtLeast(0.01f)
                                // Surge forward toward player
                                c.vx = (dxP / len) * c.species.activeSpeed * 1.9f
                                c.vz = (dzP / len) * c.species.activeSpeed * 1.9f
                                if (distSqP <= 4.8f * 4.8f && absDy(playerY, c.y) <= 3.6f) {
                                    val phaseBonus = if (c.isPhase2) 2 else 0
                                    val specDmg = ((c.species.baseDamage + 2 + phaseBonus) * difficulty.damageMultiplier)
                                        .toInt().coerceAtLeast(2)
                                    onPlayerAttacked(specDmg, (dxP / len) * 1.45f, (dzP / len) * 1.45f, c.species.displayName)
                                }
                                onBossEvent("${c.species.displayName} unleashes ${c.species.specialAttackName}!")
                            }
                        } else {
                            c.specialCooldown -= dt
                            if (c.specialCooldown <= 0f && distSqP <= 12f * 12f) {
                                c.chargeWindup = 0.85f
                                c.specialCooldown = if (c.isPhase2) 4.4f else 6.6f
                                onBossEvent("${c.species.displayName} channels ${c.species.specialAttackName}!")
                            }
                        }
                    }

                    val meleeReach = if (c.species.isBoss) 2.55f else 1.75f
                    val meleeVert = if (c.species.isBoss) 2.6f else 1.8f
                    if (distSqP <= meleeReach * meleeReach && absDy(playerY, c.y) <= meleeVert && c.attackCooldown <= 0f) {
                        c.attackCooldown = if (c.isPhase2) 1.0f else 1.35f
                        val phaseBonus = if (c.isPhase2) 1 else 0
                        val dmg = ((c.species.baseDamage + phaseBonus) * difficulty.damageMultiplier).toInt().coerceAtLeast(1)
                        val len = sqrt(distSqP).coerceAtLeast(0.01f)
                        onPlayerAttacked(dmg, dxP / len, dzP / len, c.species.displayName)
                    }
                } else if (c.aiState == CreatureAiState.CHASE) {
                    c.aiState = CreatureAiState.WANDER
                    c.isProvoked = false
                    c.chargeWindup = 0f
                }
            }

            // NPCs react by fleeing briefly if a hostile creature gets close
            if (c.species.disposition == CreatureDisposition.NPC) {
                val threat = creatures.firstOrNull { other ->
                    other.species.disposition == CreatureDisposition.HOSTILE &&
                        (other.x - c.x) * (other.x - c.x) + (other.z - c.z) * (other.z - c.z) < 36f
                }
                if (threat != null) {
                    c.aiState = CreatureAiState.FLEE
                    c.stateTimer = 2.5f
                    c.yawRad = atan2(c.x - threat.x, -(c.z - threat.z))
                }
            }

            c.stateTimer -= dt
            if (c.stateTimer <= 0f) {
                when (c.aiState) {
                    CreatureAiState.IDLE -> {
                        c.aiState = CreatureAiState.WANDER
                        c.stateTimer = 2.4f + rng.nextFloat() * 3.2f
                        if (c.species.disposition == CreatureDisposition.NPC) {
                            // Keep NPCs near their home village
                            val toHomeX = c.homeX - c.x
                            val toHomeZ = c.homeZ - c.z
                            c.yawRad = if (toHomeX * toHomeX + toHomeZ * toHomeZ > 196f) {
                                atan2(toHomeX, -toHomeZ)
                            } else {
                                rng.nextFloat() * 2f * PI.toFloat()
                            }
                        } else {
                            c.yawRad = rng.nextFloat() * 2f * PI.toFloat()
                        }
                    }
                    CreatureAiState.WANDER, CreatureAiState.FLEE, CreatureAiState.CHASE -> {
                        c.aiState = CreatureAiState.IDLE
                        c.stateTimer = if (c.species.disposition == CreatureDisposition.NPC && isNight) 4.0f else (1.6f + rng.nextFloat() * 2.8f)
                    }
                }
            }

            val enrageMult = if (c.isPhase2) 1.24f else 1.0f
            val baseTargetSpeed = when (c.aiState) {
                CreatureAiState.IDLE -> 0f
                CreatureAiState.WANDER -> c.species.wanderSpeed
                CreatureAiState.FLEE, CreatureAiState.CHASE -> c.species.activeSpeed * enrageMult
            }
            val targetSpeed = if (c.chargeWindup > 0f) baseTargetSpeed * 0.28f else baseTargetSpeed

            if (targetSpeed > 0f) {
                val fx = sin(c.yawRad)
                val fz = -cos(c.yawRad)
                if (!c.species.isAquatic && !c.species.isFlying) {
                    val aheadX = floor(c.x + fx * 1.4f).toInt()
                    val aheadZ = floor(c.z + fz * 1.4f).toInt()
                    val aheadGround = getBlock(aheadX, floor(c.y - 0.5f).toInt(), aheadZ)
                    if (aheadGround.isLiquid) c.yawRad += 1.9f
                } else if (c.species.isAquatic && !c.species.isBoss) {
                    val aheadX = floor(c.x + fx * 1.2f).toInt()
                    val aheadZ = floor(c.z + fz * 1.2f).toInt()
                    if (!getBlock(aheadX, floor(c.y + 0.2f).toInt(), aheadZ).isLiquid) {
                        c.yawRad += 2.1f
                    }
                }
                c.vx += (fx * targetSpeed - c.vx) * (6f * dt).coerceAtMost(1f)
                c.vz += (fz * targetSpeed - c.vz) * (6f * dt).coerceAtMost(1f)
            } else {
                c.vx *= (1f - 8f * dt).coerceAtLeast(0f)
                c.vz *= (1f - 8f * dt).coerceAtLeast(0f)
            }

            if (c.species.isFlying) {
                val desiredY = if (c.species.isBoss) {
                    if (c.aiState == CreatureAiState.CHASE) {
                        (playerY + 1.9f).coerceIn(28f, ChunkData.CHUNK_HEIGHT - 12f)
                    } else {
                        (playerY + 4.0f).coerceIn(36f, ChunkData.CHUNK_HEIGHT - 12f)
                    }
                } else {
                    val hoverOffset = if (c.aiState == CreatureAiState.CHASE) 1.1f else 2.2f
                    (playerY + hoverOffset).coerceIn(ChunkData.SEA_LEVEL + 1.5f, ChunkData.CHUNK_HEIGHT - 12f)
                }
                c.vy += (((desiredY - c.y) * 2.4f).coerceIn(-4.5f, 4.5f) - c.vy) * (5f * dt).coerceAtMost(1f)
            } else if (c.species.isAquatic) {
                val curBlock = getBlock(floor(c.x).toInt(), floor(c.y + 0.2f).toInt(), floor(c.z).toInt())
                c.vy = if (curBlock == BlockType.WATER) {
                    val desiredSea = if (c.species.isBoss && c.aiState == CreatureAiState.CHASE) {
                        playerY
                    } else if (dimension == WorldDimension.DROWNED_KINGDOM) {
                        DimensionGenerators.DROWNED_SEA_LEVEL - 4.5f
                    } else {
                        ChunkData.SEA_LEVEL - 2.2f
                    }
                    ((desiredSea - c.y) * 1.8f).coerceIn(-2.2f, 2.2f)
                } else {
                    (c.vy - 18f * dt).coerceAtLeast(-16f)
                }
            } else {
                c.vy = (c.vy - 20f * dt).coerceAtLeast(-24f)
            }

            // X step
            val prevX = c.x
            c.x += c.vx * dt
            if (collides(c, getBlock)) {
                if (!c.species.isAquatic && c.isGrounded && tryStepUp(c, getBlock)) {
                    // stepped up
                } else {
                    c.x = prevX
                    c.vx = 0f
                    c.yawRad += 1.4f
                }
            }

            // Z step
            val prevZ = c.z
            c.z += c.vz * dt
            if (collides(c, getBlock)) {
                if (!c.species.isAquatic && c.isGrounded && tryStepUp(c, getBlock)) {
                    // stepped up
                } else {
                    c.z = prevZ
                    c.vz = 0f
                    c.yawRad += 1.4f
                }
            }

            // Y step
            val prevY = c.y
            c.y += c.vy * dt
            if (collides(c, getBlock)) {
                if (c.vy < 0f) {
                    c.y = floor(prevY + 0.001f)
                    c.isGrounded = true
                } else {
                    c.y = prevY
                }
                c.vy = 0f
            } else {
                c.isGrounded = false
            }

            if ((c.species == CreatureSpecies.MEADOWBIRD ||
                    c.species == CreatureSpecies.SHROOMLING ||
                    c.species == CreatureSpecies.MEADOW_RABBIT ||
                    c.species == CreatureSpecies.SWAMP_FROG ||
                    c.species == CreatureSpecies.MOUNTAIN_GOAT) &&
                c.isGrounded && c.aiState != CreatureAiState.IDLE && rng.nextFloat() < dt * 1.7f
            ) {
                c.vy = if (c.species == CreatureSpecies.MOUNTAIN_GOAT) 5.6f else 4.6f
                c.isGrounded = false
            }

            val spd = sqrt(c.vx * c.vx + c.vz * c.vz)
            if (spd > 0.2f) c.walkPhase += spd * dt * 3.0f
        }
    }

    private fun ensureVillageNpcs(village: StructureAnchor, getBlock: (Int, Int, Int) -> BlockType) {
        val nearbyNpcs = creatures.count {
            it.species.disposition == CreatureDisposition.NPC &&
                (it.homeX - village.centerX) * (it.homeX - village.centerX) +
                (it.homeZ - village.centerZ) * (it.homeZ - village.centerZ) < 16f
        }
        if (nearbyNpcs >= 3) return

        val hasTrader = creatures.any {
            it.species == CreatureSpecies.TRADER &&
                (it.homeX - village.centerX) * (it.homeX - village.centerX) +
                (it.homeZ - village.centerZ) * (it.homeZ - village.centerZ) < 16f
        }

        val species = if (!hasTrader) CreatureSpecies.TRADER else CreatureSpecies.VILLAGER
        val prof = if (species == CreatureSpecies.TRADER) {
            NpcProfession.CARAVAN_TRADER
        } else {
            listOf(NpcProfession.SETTLER, NpcProfession.BLACKSMITH, NpcProfession.HERBALIST)[rng.nextInt(3)]
        }

        val sx = village.centerX + rng.nextInt(-5, 6)
        val sz = village.centerZ + rng.nextInt(-5, 6)
        for (y in (village.baseY + 4) downTo (village.baseY - 4)) {
            val ground = getBlock(sx, y - 1, sz)
            if (ground.isSolid && getBlock(sx, y, sz) == BlockType.AIR && getBlock(sx, y + 1, sz) == BlockType.AIR) {
                creatures.add(
                    CreatureEntity(
                        id = nextId++,
                        species = species,
                        x = sx + 0.5f,
                        y = y.toFloat(),
                        z = sz + 0.5f,
                        yawRad = rng.nextFloat() * 2f * PI.toFloat(),
                        profession = prof,
                        homeX = village.centerX + 0.5f,
                        homeZ = village.centerZ + 0.5f
                    )
                )
                return
            }
        }
    }

    private fun tryStepUp(c: CreatureEntity, getBlock: (Int, Int, Int) -> BlockType): Boolean {
        val oldY = c.y
        c.y += 1.05f
        val ok = !collides(c, getBlock)
        if (!ok) c.y = oldY
        return ok
    }

    private fun collides(c: CreatureEntity, getBlock: (Int, Int, Int) -> BlockType): Boolean {
        val hw = c.species.halfWidth
        val minBx = floor(c.x - hw + 0.01f).toInt()
        val maxBx = floor(c.x + hw - 0.01f).toInt()
        val minBy = floor(c.y + 0.01f).toInt()
        val maxBy = floor(c.y + c.species.height - 0.01f).toInt()
        val minBz = floor(c.z - hw + 0.01f).toInt()
        val maxBz = floor(c.z + hw - 0.01f).toInt()
        for (by in minBy..maxBy) {
            for (bz in minBz..maxBz) {
                for (bx in minBx..maxBx) {
                    if (getBlock(bx, by, bz).isSolid) return true
                }
            }
        }
        return false
    }

    private fun trySpawnNear(
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        isNight: Boolean,
        difficulty: Difficulty,
        dimension: WorldDimension,
        biomeAt: (Int, Int) -> SurfaceBiome,
        getBlock: (Int, Int, Int) -> BlockType
    ) {
        val angle = rng.nextFloat() * 2f * PI.toFloat()
        val dist = 12f + rng.nextFloat() * 22f
        val wx = floor(playerX + cos(angle) * dist).toInt()
        val wz = floor(playerZ + sin(angle) * dist).toInt()

        when (dimension) {
            WorldDimension.ASHEN_DEPTHS -> {
                if (difficulty == Difficulty.PEACEFUL) return
                for (y in (ChunkData.CHUNK_HEIGHT - 14) downTo (DimensionGenerators.MAGMA_LEVEL + 1)) {
                    val b = getBlock(wx, y, wz)
                    if (b == BlockType.ASH_SOIL || b == BlockType.BASALT || b == BlockType.SLATE_TILES) {
                        if (getBlock(wx, y + 1, wz) == BlockType.AIR && getBlock(wx, y + 2, wz) == BlockType.AIR) {
                            creatures.add(
                                CreatureEntity(
                                    id = nextId++,
                                    species = CreatureSpecies.ASH_STALKER,
                                    x = wx + 0.5f,
                                    y = (y + 1).toFloat(),
                                    z = wz + 0.5f,
                                    yawRad = rng.nextFloat() * 2f * PI.toFloat()
                                )
                            )
                        }
                        return
                    }
                    if (b.isSolid || b.isLiquid) break
                }
                return
            }
            WorldDimension.VOID_EXPANSE -> {
                if (difficulty == Difficulty.PEACEFUL) return
                for (y in (ChunkData.CHUNK_HEIGHT - 14) downTo 36) {
                    val b = getBlock(wx, y, wz)
                    if (b == BlockType.ASTRAL_TURF || b == BlockType.VOID_STONE) {
                        if (getBlock(wx, y + 1, wz) == BlockType.AIR && getBlock(wx, y + 2, wz) == BlockType.AIR) {
                            creatures.add(
                                CreatureEntity(
                                    id = nextId++,
                                    species = CreatureSpecies.VOID_DRIFTER,
                                    x = wx + 0.5f,
                                    y = (y + 1).toFloat(),
                                    z = wz + 0.5f,
                                    yawRad = rng.nextFloat() * 2f * PI.toFloat()
                                )
                            )
                        }
                        return
                    }
                    if (b.isSolid) break
                }
                return
            }
            WorldDimension.DROWNED_KINGDOM -> {
                val swimY = DimensionGenerators.DROWNED_SEA_LEVEL - rng.nextInt(3, 12)
                if (getBlock(wx, swimY, wz) == BlockType.WATER && getBlock(wx, swimY + 1, wz) == BlockType.WATER) {
                    val species = when {
                        difficulty != Difficulty.PEACEFUL && rng.nextInt(5) < 2 -> CreatureSpecies.TIDE_SERPENT
                        rng.nextInt(3) == 0 -> CreatureSpecies.SEA_TURTLE
                        else -> CreatureSpecies.REEFFISH
                    }
                    creatures.add(
                        CreatureEntity(
                            id = nextId++,
                            species = species,
                            x = wx + 0.5f,
                            y = swimY.toFloat(),
                            z = wz + 0.5f,
                            yawRad = rng.nextFloat() * 2f * PI.toFloat()
                        )
                    )
                }
                return
            }
            WorldDimension.OVERLAND -> Unit
        }

        val biome = biomeAt(wx, wz)

        if (biome == SurfaceBiome.OCEAN) {
            val waterY = ChunkData.SEA_LEVEL - 2
            if (getBlock(wx, waterY, wz).isLiquid && getBlock(wx, waterY + 1, wz).isLiquid) {
                val oceanSpecies = if (rng.nextInt(3) == 0) CreatureSpecies.SEA_TURTLE else CreatureSpecies.REEFFISH
                creatures.add(
                    CreatureEntity(
                        id = nextId++,
                        species = oceanSpecies,
                        x = wx + 0.5f,
                        y = waterY.toFloat(),
                        z = wz + 0.5f,
                        yawRad = rng.nextFloat() * 2f * PI.toFloat()
                    )
                )
            }
            return
        }

        // Cave / night hostile spawn check
        if (difficulty != Difficulty.PEACEFUL) {
            if (playerY < 36f && rng.nextInt(3) == 0) {
                val caveY = floor(playerY).toInt()
                if (getBlock(wx, caveY - 1, wz).isSolid && getBlock(wx, caveY, wz) == BlockType.AIR && getBlock(wx, caveY + 1, wz) == BlockType.AIR) {
                    creatures.add(
                        CreatureEntity(
                            id = nextId++,
                            species = CreatureSpecies.MOSS_CRAWLER,
                            x = wx + 0.5f,
                            y = caveY.toFloat(),
                            z = wz + 0.5f,
                            yawRad = rng.nextFloat() * 2f * PI.toFloat()
                        )
                    )
                    return
                }
            }
        }

        for (y in (ChunkData.CHUNK_HEIGHT - 12) downTo (ChunkData.SEA_LEVEL + 1)) {
            val b = getBlock(wx, y, wz)
            val validSurface = b == BlockType.GRASS ||
                b == BlockType.SNOW ||
                b == BlockType.SWAMP_MOSS ||
                b == BlockType.SAND ||
                ((biome == SurfaceBiome.ROCKY_MOUNTAINS || biome == SurfaceBiome.SNOW_MOUNTAINS) && b == BlockType.STONE)
            if (validSurface) {
                val above1 = getBlock(wx, y + 1, wz)
                val above2 = getBlock(wx, y + 2, wz)
                if (above1 == BlockType.AIR && above2 == BlockType.AIR) {
                    val species = pickOverlandSpecies(biome, isNight, difficulty)
                    val spawnY = if (species.isFlying) (y + 3).toFloat() else (y + 1).toFloat()
                    creatures.add(
                        CreatureEntity(
                            id = nextId++,
                            species = species,
                            x = wx + 0.5f,
                            y = spawnY,
                            z = wz + 0.5f,
                            yawRad = rng.nextFloat() * 2f * PI.toFloat()
                        )
                    )
                    return
                }
                break
            }
            if (b.isSolid || b.isLiquid) break
        }
    }

    fun pickOverlandSpecies(
        biome: SurfaceBiome,
        isNight: Boolean,
        difficulty: Difficulty
    ): CreatureSpecies {
        if (isNight && difficulty != Difficulty.PEACEFUL && rng.nextInt(10) < 3) {
            return CreatureSpecies.DUSK_PROWLER
        }
        return when (biome) {
            SurfaceBiome.PLAINS -> when (rng.nextInt(10)) {
                in 0..2 -> CreatureSpecies.WOOL_SHEEP
                in 3..4 -> CreatureSpecies.MEADOW_RABBIT
                in 5..6 -> CreatureSpecies.MOSSBUCK
                7 -> CreatureSpecies.HONEY_BEE
                8 -> CreatureSpecies.MEADOWBIRD
                else -> CreatureSpecies.TIMBERBOAR
            }
            SurfaceBiome.FOREST -> when (rng.nextInt(10)) {
                in 0..1 -> CreatureSpecies.TIMBER_WOLF
                in 2..3 -> CreatureSpecies.MOSSBUCK
                in 4..5 -> CreatureSpecies.TIMBERBOAR
                6 -> CreatureSpecies.WOOL_SHEEP
                7 -> CreatureSpecies.MEADOW_RABBIT
                8 -> CreatureSpecies.HONEY_BEE
                else -> CreatureSpecies.MEADOWBIRD
            }
            SurfaceBiome.PINE_HIGHLANDS -> when (rng.nextInt(10)) {
                in 0..2 -> CreatureSpecies.TIMBER_WOLF
                in 3..4 -> CreatureSpecies.HIGHLAND_BEAR
                in 5..6 -> CreatureSpecies.MOSSBUCK
                in 7..8 -> CreatureSpecies.FROST_FOX
                else -> CreatureSpecies.TIMBERBOAR
            }
            SurfaceBiome.DESERT -> when (rng.nextInt(10)) {
                in 0..6 -> CreatureSpecies.DESERT_CAMEL
                else -> CreatureSpecies.MEADOW_RABBIT
            }
            SurfaceBiome.DENSE_JUNGLE -> when (rng.nextInt(10)) {
                in 0..3 -> CreatureSpecies.JUNGLE_PARROT
                in 4..6 -> CreatureSpecies.JUNGLE_PANTHER
                7 -> CreatureSpecies.HONEY_BEE
                else -> CreatureSpecies.TIMBERBOAR
            }
            SurfaceBiome.SWAMP -> when {
                difficulty != Difficulty.PEACEFUL && rng.nextInt(5) == 0 -> CreatureSpecies.MOSS_CRAWLER
                rng.nextInt(4) == 0 -> CreatureSpecies.MEADOWBIRD
                else -> CreatureSpecies.SWAMP_FROG
            }
            SurfaceBiome.MUSHROOM_FOREST -> when (rng.nextInt(5)) {
                0 -> CreatureSpecies.SWAMP_FROG
                else -> CreatureSpecies.SHROOMLING
            }
            SurfaceBiome.ROCKY_MOUNTAINS -> when (rng.nextInt(10)) {
                in 0..5 -> CreatureSpecies.MOUNTAIN_GOAT
                in 6..7 -> CreatureSpecies.HIGHLAND_BEAR
                else -> CreatureSpecies.MEADOWBIRD
            }
            SurfaceBiome.SNOW_MOUNTAINS -> when (rng.nextInt(10)) {
                in 0..3 -> CreatureSpecies.GLACIER_PENGUIN
                in 4..6 -> CreatureSpecies.FROST_FOX
                in 7..8 -> CreatureSpecies.MOUNTAIN_GOAT
                else -> CreatureSpecies.MEADOW_RABBIT
            }
            SurfaceBiome.OCEAN -> CreatureSpecies.SEA_TURTLE
        }
    }

    private fun absDy(a: Float, b: Float): Float = if (a >= b) a - b else b - a
}
