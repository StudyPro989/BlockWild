package com.example.engine.creature

import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.player.Difficulty
import com.example.engine.player.ItemStack
import com.example.engine.world.ChunkData
import com.example.engine.world.StructureAnchor
import com.example.engine.world.SurfaceBiome
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class CreatureDisposition {
    FRIENDLY,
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
    val isAquatic: Boolean = false
) {
    MOSSBUCK("Mossbuck", CreatureDisposition.FRIENDLY, 10, 0.42f, 1.45f, 1.7f, 4.5f),
    TIMBERBOAR("Timberboar", CreatureDisposition.FRIENDLY, 12, 0.40f, 0.95f, 1.5f, 4.0f),
    MEADOWBIRD("Meadowbird", CreatureDisposition.FRIENDLY, 4, 0.22f, 0.55f, 1.4f, 3.8f),
    REEFFISH("Reef Fin", CreatureDisposition.FRIENDLY, 4, 0.24f, 0.45f, 1.6f, 3.4f, isAquatic = true),
    SHROOMLING("Shroomling", CreatureDisposition.FRIENDLY, 8, 0.30f, 0.78f, 1.4f, 3.6f),
    VILLAGER("Villager", CreatureDisposition.NPC, 16, 0.32f, 1.75f, 1.4f, 3.4f),
    TRADER("Caravan Trader", CreatureDisposition.NPC, 18, 0.34f, 1.80f, 1.3f, 3.4f),
    DUSK_PROWLER("Dusk Prowler", CreatureDisposition.HOSTILE, 14, 0.38f, 1.15f, 1.9f, 3.9f),
    MOSS_CRAWLER("Stone Crawler", CreatureDisposition.HOSTILE, 16, 0.44f, 0.90f, 1.4f, 3.1f)
}

enum class CreatureAiState {
    IDLE,
    WANDER,
    FLEE,
    CHASE
}

data class CreatureRenderData(
    val species: CreatureSpecies,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val walkPhase: Float,
    val hurtFlash: Boolean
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
    var isGrounded: Boolean = false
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

    fun snapshotForRender(): List<CreatureRenderData> {
        return creatures.map {
            CreatureRenderData(
                species = it.species,
                x = it.x,
                y = it.y,
                z = it.z,
                yawRad = it.yawRad,
                walkPhase = it.walkPhase,
                hurtFlash = it.hurtFlashTimer > 0f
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
    ): CreatureEntity? {
        var best: CreatureEntity? = null
        var bestT = maxDist
        for (c in creatures) {
            val cx = c.x
            val cy = c.y + c.species.height * 0.55f
            val cz = c.z
            val vx = cx - ox
            val vy = cy - oy
            val vz = cz - oz
            val proj = vx * dx + vy * dy + vz * dz
            if (proj < 0.2f || proj > bestT) continue
            val closestX = ox + dx * proj - cx
            val closestY = oy + dy * proj - cy
            val closestZ = oz + dz * proj - cz
            val r = c.species.halfWidth + 0.35f
            val distSq = closestX * closestX + closestY * closestY + closestZ * closestZ
            if (distSq <= r * r) {
                best = c
                bestT = proj
            }
        }
        return best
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
        entity.vx = (kx / len) * 4.5f
        entity.vz = (kz / len) * 4.5f
        entity.vy = if (entity.species.isAquatic) 0.5f else 4.2f
        if (entity.species.disposition != CreatureDisposition.HOSTILE) {
            entity.yawRad = atan2(kx, -kz)
            entity.aiState = CreatureAiState.FLEE
            entity.stateTimer = 4.5f
        } else {
            entity.aiState = CreatureAiState.CHASE
            entity.stateTimer = 6.0f
        }

        if (entity.health <= 0) {
            creatures.remove(entity)
            return when (entity.species) {
                CreatureSpecies.MOSSBUCK, CreatureSpecies.TIMBERBOAR -> listOf(
                    ItemStack(ItemType.RAW_MEAT.id, rng.nextInt(1, 3))
                )
                CreatureSpecies.MEADOWBIRD -> listOf(ItemStack(ItemType.RAW_MEAT.id, 1))
                CreatureSpecies.REEFFISH -> listOf(ItemStack(ItemType.CORAL_PEARL.id, 1))
                CreatureSpecies.SHROOMLING -> listOf(ItemStack(BlockType.GLOW_SHROOM.id.toInt(), 1))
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
        biomeAt: (Int, Int) -> SurfaceBiome,
        nearestVillage: (Int, Int) -> StructureAnchor?,
        getBlock: (Int, Int, Int) -> BlockType,
        onPlayerAttacked: (damage: Int, knockX: Float, knockZ: Float, attackerName: String) -> Unit
    ) {
        // Despawn far wildlife or hostiles on Peaceful
        creatures.removeAll { c ->
            val dx = c.x - playerX
            val dz = c.z - playerZ
            val tooFar = dx * dx + dz * dz > 60f * 60f || c.y < -10f
            val despawnHostile = c.species.disposition == CreatureDisposition.HOSTILE && difficulty == Difficulty.PEACEFUL
            tooFar || despawnHostile
        }

        spawnCooldown -= dt
        if (spawnCooldown <= 0f) {
            spawnCooldown = 2.0f
            val village = nearestVillage(floor(playerX).toInt(), floor(playerZ).toInt())
            if (village != null) {
                ensureVillageNpcs(village, getBlock)
            }
            if (creatures.size < maxCreatures) {
                trySpawnNear(playerX, playerY, playerZ, isNight, difficulty, biomeAt, getBlock)
            }
        }

        for (c in creatures) {
            if (c.hurtFlashTimer > 0f) c.hurtFlashTimer = (c.hurtFlashTimer - dt).coerceAtLeast(0f)
            if (c.attackCooldown > 0f) c.attackCooldown = (c.attackCooldown - dt).coerceAtLeast(0f)

            val dxP = playerX - c.x
            val dzP = playerZ - c.z
            val distSqP = dxP * dxP + dzP * dzP

            // Hostile detection & melee attack
            if (c.species.disposition == CreatureDisposition.HOSTILE && isSurvival && difficulty != Difficulty.PEACEFUL) {
                if (distSqP <= 13f * 13f && absDy(playerY, c.y) < 5f) {
                    c.aiState = CreatureAiState.CHASE
                    c.stateTimer = 2.0f
                    c.yawRad = atan2(dxP, -dzP)
                    if (distSqP <= 1.75f * 1.75f && absDy(playerY, c.y) <= 1.8f && c.attackCooldown <= 0f) {
                        c.attackCooldown = 1.35f
                        val dmg = (2f * difficulty.damageMultiplier).toInt().coerceAtLeast(1)
                        val len = sqrt(distSqP).coerceAtLeast(0.01f)
                        onPlayerAttacked(dmg, dxP / len, dzP / len, c.species.displayName)
                    }
                } else if (c.aiState == CreatureAiState.CHASE) {
                    c.aiState = CreatureAiState.WANDER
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

            val targetSpeed = when (c.aiState) {
                CreatureAiState.IDLE -> 0f
                CreatureAiState.WANDER -> c.species.wanderSpeed
                CreatureAiState.FLEE, CreatureAiState.CHASE -> c.species.activeSpeed
            }

            if (targetSpeed > 0f) {
                val fx = sin(c.yawRad)
                val fz = -cos(c.yawRad)
                if (!c.species.isAquatic) {
                    val aheadX = floor(c.x + fx * 1.4f).toInt()
                    val aheadZ = floor(c.z + fz * 1.4f).toInt()
                    val aheadGround = getBlock(aheadX, floor(c.y - 0.5f).toInt(), aheadZ)
                    if (aheadGround.isLiquid) c.yawRad += 1.9f
                } else {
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

            if (c.species.isAquatic) {
                val curBlock = getBlock(floor(c.x).toInt(), floor(c.y + 0.2f).toInt(), floor(c.z).toInt())
                c.vy = if (curBlock.isLiquid) {
                    val targetY = ChunkData.SEA_LEVEL - 2.2f
                    ((targetY - c.y) * 1.6f).coerceIn(-1.5f, 1.5f)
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

            if ((c.species == CreatureSpecies.MEADOWBIRD || c.species == CreatureSpecies.SHROOMLING) &&
                c.isGrounded && c.aiState != CreatureAiState.IDLE && rng.nextFloat() < dt * 1.5f
            ) {
                c.vy = 4.6f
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
        biomeAt: (Int, Int) -> SurfaceBiome,
        getBlock: (Int, Int, Int) -> BlockType
    ) {
        val angle = rng.nextFloat() * 2f * PI.toFloat()
        val dist = 12f + rng.nextFloat() * 22f
        val wx = floor(playerX + cos(angle) * dist).toInt()
        val wz = floor(playerZ + sin(angle) * dist).toInt()
        val biome = biomeAt(wx, wz)

        if (biome == SurfaceBiome.OCEAN) {
            val waterY = ChunkData.SEA_LEVEL - 2
            if (getBlock(wx, waterY, wz).isLiquid && getBlock(wx, waterY + 1, wz).isLiquid) {
                creatures.add(
                    CreatureEntity(
                        id = nextId++,
                        species = CreatureSpecies.REEFFISH,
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
            if (b == BlockType.GRASS || b == BlockType.SNOW || b == BlockType.SWAMP_MOSS || b == BlockType.SAND) {
                val above1 = getBlock(wx, y + 1, wz)
                val above2 = getBlock(wx, y + 2, wz)
                if (above1 == BlockType.AIR && above2 == BlockType.AIR) {
                    val species = if (isNight && difficulty != Difficulty.PEACEFUL && rng.nextInt(10) < 4) {
                        CreatureSpecies.DUSK_PROWLER
                    } else if (biome == SurfaceBiome.MUSHROOM_FOREST) {
                        CreatureSpecies.SHROOMLING
                    } else if (biome == SurfaceBiome.SWAMP && difficulty != Difficulty.PEACEFUL && rng.nextInt(5) == 0) {
                        CreatureSpecies.MOSS_CRAWLER
                    } else {
                        when (rng.nextInt(10)) {
                            in 0..3 -> CreatureSpecies.MOSSBUCK
                            in 4..7 -> CreatureSpecies.TIMBERBOAR
                            else -> CreatureSpecies.MEADOWBIRD
                        }
                    }
                    creatures.add(
                        CreatureEntity(
                            id = nextId++,
                            species = species,
                            x = wx + 0.5f,
                            y = (y + 1).toFloat(),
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

    private fun absDy(a: Float, b: Float): Float = if (a >= b) a - b else b - a
}
