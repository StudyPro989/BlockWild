package com.example.engine.block

import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

enum class GunSfxType {
    LIGHT_PISTOL,
    HEAVY_RIFLE,
    SHOTGUN,
    ENERGY,
    FLAMER,
    EXPLOSIVE
}

data class GunStats(
    val item: ItemType,
    val archetype: String,
    val ammoItemId: Int,
    val damagePerPellet: Int,
    val pellets: Int,
    val rangeBlocks: Float,
    val spreadDegrees: Float,
    val fireCooldownSec: Float,
    val isAutomatic: Boolean,
    val explosiveRadius: Float = 0f,
    val tracerR: Float,
    val tracerG: Float,
    val tracerB: Float,
    val muzzleR: Float,
    val muzzleG: Float,
    val muzzleB: Float,
    val sfxType: GunSfxType
)

data class GunShotRayResult(
    val dirX: Float,
    val dirY: Float,
    val dirZ: Float,
    val hitDistance: Float,
    val impactX: Float,
    val impactY: Float,
    val impactZ: Float,
    val hitEntityId: Int? = null
)

object GunCatalog {

    private val registry: Map<ItemType, GunStats> = listOf(
        GunStats(
            item = ItemType.FLINTLOCK_PISTOL,
            archetype = "Pistol",
            ammoItemId = ItemType.BULLET_AMMO.id,
            damagePerPellet = 8,
            pellets = 1,
            rangeBlocks = 28f,
            spreadDegrees = 2.2f,
            fireCooldownSec = 0.48f,
            isAutomatic = false,
            tracerR = 1.0f, tracerG = 0.88f, tracerB = 0.48f,
            muzzleR = 1.0f, muzzleG = 0.72f, muzzleB = 0.28f,
            sfxType = GunSfxType.LIGHT_PISTOL
        ),
        GunStats(
            item = ItemType.REVOLVER,
            archetype = "Heavy Handgun",
            ammoItemId = ItemType.BULLET_AMMO.id,
            damagePerPellet = 13,
            pellets = 1,
            rangeBlocks = 34f,
            spreadDegrees = 1.1f,
            fireCooldownSec = 0.40f,
            isAutomatic = false,
            tracerR = 1.0f, tracerG = 0.92f, tracerB = 0.56f,
            muzzleR = 1.0f, muzzleG = 0.80f, muzzleB = 0.30f,
            sfxType = GunSfxType.LIGHT_PISTOL
        ),
        GunStats(
            item = ItemType.SHOTGUN,
            archetype = "Shotgun",
            ammoItemId = ItemType.SHOTGUN_SHELLS.id,
            damagePerPellet = 4,
            pellets = 6,
            rangeBlocks = 19f,
            spreadDegrees = 8.5f,
            fireCooldownSec = 0.72f,
            isAutomatic = false,
            tracerR = 1.0f, tracerG = 0.65f, tracerB = 0.25f,
            muzzleR = 1.0f, muzzleG = 0.58f, muzzleB = 0.20f,
            sfxType = GunSfxType.SHOTGUN
        ),
        GunStats(
            item = ItemType.SMG,
            archetype = "Submachine Gun",
            ammoItemId = ItemType.BULLET_AMMO.id,
            damagePerPellet = 5,
            pellets = 1,
            rangeBlocks = 28f,
            spreadDegrees = 3.8f,
            fireCooldownSec = 0.13f,
            isAutomatic = true,
            tracerR = 1.0f, tracerG = 0.85f, tracerB = 0.42f,
            muzzleR = 1.0f, muzzleG = 0.75f, muzzleB = 0.26f,
            sfxType = GunSfxType.LIGHT_PISTOL
        ),
        GunStats(
            item = ItemType.ASSAULT_RIFLE,
            archetype = "Assault Rifle",
            ammoItemId = ItemType.BULLET_AMMO.id,
            damagePerPellet = 8,
            pellets = 1,
            rangeBlocks = 44f,
            spreadDegrees = 2.0f,
            fireCooldownSec = 0.17f,
            isAutomatic = true,
            tracerR = 1.0f, tracerG = 0.90f, tracerB = 0.48f,
            muzzleR = 1.0f, muzzleG = 0.78f, muzzleB = 0.25f,
            sfxType = GunSfxType.HEAVY_RIFLE
        ),
        GunStats(
            item = ItemType.SNIPER_RIFLE,
            archetype = "Marksman Rifle",
            ammoItemId = ItemType.BULLET_AMMO.id,
            damagePerPellet = 22,
            pellets = 1,
            rangeBlocks = 68f,
            spreadDegrees = 0.25f,
            fireCooldownSec = 0.90f,
            isAutomatic = false,
            tracerR = 0.75f, tracerG = 0.96f, tracerB = 1.0f,
            muzzleR = 1.0f, muzzleG = 0.88f, muzzleB = 0.42f,
            sfxType = GunSfxType.HEAVY_RIFLE
        ),
        GunStats(
            item = ItemType.LMG,
            archetype = "Machine Gun",
            ammoItemId = ItemType.BULLET_AMMO.id,
            damagePerPellet = 7,
            pellets = 1,
            rangeBlocks = 40f,
            spreadDegrees = 3.2f,
            fireCooldownSec = 0.14f,
            isAutomatic = true,
            tracerR = 1.0f, tracerG = 0.82f, tracerB = 0.36f,
            muzzleR = 1.0f, muzzleG = 0.72f, muzzleB = 0.22f,
            sfxType = GunSfxType.HEAVY_RIFLE
        ),
        GunStats(
            item = ItemType.GRENADE_LAUNCHER,
            archetype = "Explosive Launcher",
            ammoItemId = ItemType.EXPLOSIVE_SHELLS.id,
            damagePerPellet = 16,
            pellets = 1,
            rangeBlocks = 34f,
            spreadDegrees = 1.6f,
            fireCooldownSec = 0.85f,
            isAutomatic = false,
            explosiveRadius = 3.4f,
            tracerR = 1.0f, tracerG = 0.56f, tracerB = 0.18f,
            muzzleR = 1.0f, muzzleG = 0.50f, muzzleB = 0.16f,
            sfxType = GunSfxType.EXPLOSIVE
        ),
        GunStats(
            item = ItemType.ROCKET_LAUNCHER,
            archetype = "Heavy Rocket",
            ammoItemId = ItemType.EXPLOSIVE_SHELLS.id,
            damagePerPellet = 28,
            pellets = 1,
            rangeBlocks = 52f,
            spreadDegrees = 0.8f,
            fireCooldownSec = 1.25f,
            isAutomatic = false,
            explosiveRadius = 4.6f,
            tracerR = 1.0f, tracerG = 0.42f, tracerB = 0.14f,
            muzzleR = 1.0f, muzzleG = 0.48f, muzzleB = 0.15f,
            sfxType = GunSfxType.EXPLOSIVE
        ),
        GunStats(
            item = ItemType.FLAMETHROWER,
            archetype = "Incendiary Flamer",
            ammoItemId = ItemType.COAL.id,
            damagePerPellet = 4,
            pellets = 3,
            rangeBlocks = 11.5f,
            spreadDegrees = 11.0f,
            fireCooldownSec = 0.12f,
            isAutomatic = true,
            tracerR = 1.0f, tracerG = 0.46f, tracerB = 0.12f,
            muzzleR = 1.0f, muzzleG = 0.58f, muzzleB = 0.14f,
            sfxType = GunSfxType.FLAMER
        ),
        GunStats(
            item = ItemType.PLASMA_RIFLE,
            archetype = "Plasma Rifle",
            ammoItemId = ItemType.ENERGY_CELLS.id,
            damagePerPellet = 11,
            pellets = 1,
            rangeBlocks = 48f,
            spreadDegrees = 1.0f,
            fireCooldownSec = 0.19f,
            isAutomatic = true,
            tracerR = 0.34f, tracerG = 0.94f, tracerB = 0.96f,
            muzzleR = 0.38f, muzzleG = 0.96f, muzzleB = 1.0f,
            sfxType = GunSfxType.ENERGY
        ),
        GunStats(
            item = ItemType.LASER_RAYGUN,
            archetype = "Void Raygun",
            ammoItemId = ItemType.ENERGY_CELLS.id,
            damagePerPellet = 24,
            pellets = 1,
            rangeBlocks = 62f,
            spreadDegrees = 0.2f,
            fireCooldownSec = 0.55f,
            isAutomatic = false,
            explosiveRadius = 2.0f,
            tracerR = 0.88f, tracerG = 0.42f, tracerB = 1.0f,
            muzzleR = 0.92f, muzzleG = 0.48f, muzzleB = 1.0f,
            sfxType = GunSfxType.ENERGY
        )
    ).associateBy { it.item }

    val allGuns: List<ItemType> = registry.keys.toList()

    val ammoItems: List<ItemType> = listOf(
        ItemType.GUNPOWDER,
        ItemType.BULLET_AMMO,
        ItemType.SHOTGUN_SHELLS,
        ItemType.EXPLOSIVE_SHELLS,
        ItemType.ENERGY_CELLS
    )

    fun statsFor(item: ItemType?): GunStats? = if (item == null) null else registry[item]

    fun isFirearm(item: ItemType?): Boolean = item != null && registry.containsKey(item)

    fun isAmmoOrPowder(item: ItemType?): Boolean = item != null && item in ammoItems

    /**
     * Generates a unit direction vector perturbed inside a cone of [spreadDegrees].
     */
    fun applyConeSpread(
        dirX: Float,
        dirY: Float,
        dirZ: Float,
        spreadDegrees: Float,
        rng: Random
    ): Triple<Float, Float, Float> {
        if (spreadDegrees <= 0.01f) {
            val len = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(1e-5f)
            return Triple(dirX / len, dirY / len, dirZ / len)
        }
        val spreadRad = (spreadDegrees * PI.toFloat()) / 180f
        val maxTan = tan(spreadRad)
        val angle = rng.nextFloat() * 2f * PI.toFloat()
        val radius = sqrt(rng.nextFloat()) * maxTan
        val jx = kotlin.math.cos(angle) * radius
        val jy = kotlin.math.sin(angle) * radius

        // Build orthonormal basis (forward, right, up)
        val fLen = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(1e-5f)
        val fx = dirX / fLen
        val fy = dirY / fLen
        val fz = dirZ / fLen

        // Cross with world-up (0, 1, 0) or fallback (1, 0, 0)
        var rx = -fz
        var ry = 0f
        var rz = fx
        var rLen = sqrt(rx * rx + rz * rz)
        if (rLen < 1e-4f) {
            rx = 1f
            ry = 0f
            rz = 0f
            rLen = 1f
        } else {
            rx /= rLen
            rz /= rLen
        }
        val ux = ry * fz - rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy - ry * fx

        val tx = fx + rx * jx + ux * jy
        val ty = fy + ry * jx + uy * jy
        val tz = fz + rz * jx + uz * jy
        val tLen = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
        return Triple(tx / tLen, ty / tLen, tz / tLen)
    }
}
