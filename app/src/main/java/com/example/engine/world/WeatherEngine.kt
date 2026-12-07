package com.example.engine.world

import com.example.engine.block.BlockType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class WeatherType(
    val label: String,
    val isPrecipitation: Boolean,
    val fogMultiplier: Float,
    val skyDarken: Float
) {
    CLEAR("Clear", false, 1.0f, 0f),
    RAIN("Rain", true, 1.32f, 0.34f),
    STORM("Thunderstorm", true, 1.56f, 0.52f),
    SNOW("Snowfall", true, 1.28f, 0.18f),
    ASH_FALL("Ashfall", true, 1.18f, 0.08f),
    VOID_SPORES("Astral Drift", true, 1.10f, 0f),
    ABYSSAL_BUBBLES("Sea Currents", true, 1.15f, 0f)
}

data class ParticleRenderData(
    val x: Float,
    val y: Float,
    val z: Float,
    val size: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    val alpha: Float
)

private class MutableParticle {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var size: Float = 0.12f
    var r: Float = 1f
    var g: Float = 1f
    var b: Float = 1f
    var life: Float = 0f
    var maxLife: Float = 1f
    var gravity: Float = 14f
}

class WeatherEngine(seed: Long) {
    private val rng = Random(seed xor 0x67A1B3D9L)
    private var overlandState: WeatherType = WeatherType.CLEAR
    private var overlandTimer: Float = 75f
    private var lightningTimer: Float = 9f

    var currentWeather: WeatherType = WeatherType.CLEAR
        private set
    var intensity: Float = 0f
        private set
    var lightningFlash: Float = 0f
        private set

    private val activeParticles = ArrayList<MutableParticle>(128)

    fun forceWeather(type: WeatherType, durationSeconds: Float = 60f) {
        overlandState = type
        overlandTimer = durationSeconds
    }

    fun update(
        dt: Float,
        enabled: Boolean,
        dimension: WorldDimension,
        biome: SurfaceBiome,
        onLightningStrike: () -> Unit = {}
    ) {
        if (lightningFlash > 0f) {
            lightningFlash = (lightningFlash - dt * 2.8f).coerceAtLeast(0f)
        }

        if (!enabled) {
            currentWeather = WeatherType.CLEAR
            intensity = (intensity - dt * 1.4f).coerceAtLeast(0f)
            stepParticles(dt)
            return
        }

        overlandTimer -= dt
        if (overlandTimer <= 0f) {
            val roll = rng.nextFloat()
            overlandState = when {
                roll < 0.58f -> WeatherType.CLEAR
                roll < 0.84f -> WeatherType.RAIN
                else -> WeatherType.STORM
            }
            overlandTimer = if (overlandState == WeatherType.CLEAR) {
                75f + rng.nextFloat() * 75f
            } else {
                45f + rng.nextFloat() * 55f
            }
        }

        val target = when (dimension) {
            WorldDimension.ASHEN_DEPTHS -> WeatherType.ASH_FALL
            WorldDimension.VOID_EXPANSE -> WeatherType.VOID_SPORES
            WorldDimension.DROWNED_KINGDOM -> WeatherType.ABYSSAL_BUBBLES
            WorldDimension.OVERLAND -> when (biome) {
                SurfaceBiome.DESERT -> WeatherType.CLEAR
                SurfaceBiome.SNOW_MOUNTAINS -> {
                    if (overlandState == WeatherType.RAIN || overlandState == WeatherType.STORM) {
                        WeatherType.SNOW
                    } else {
                        WeatherType.CLEAR
                    }
                }
                else -> overlandState
            }
        }

        currentWeather = target
        val targetIntensity = if (target == WeatherType.CLEAR) 0f else when (target) {
            WeatherType.STORM -> 1.0f
            WeatherType.RAIN, WeatherType.SNOW -> 0.85f
            else -> 0.72f
        }

        if (intensity < targetIntensity) {
            intensity = (intensity + dt * 0.45f).coerceAtMost(targetIntensity)
        } else if (intensity > targetIntensity) {
            intensity = (intensity - dt * 0.45f).coerceAtLeast(targetIntensity)
        }

        if (target == WeatherType.STORM && intensity > 0.45f) {
            lightningTimer -= dt
            if (lightningTimer <= 0f) {
                lightningTimer = 7f + rng.nextFloat() * 11f
                lightningFlash = 1.0f
                onLightningStrike()
            }
        } else {
            lightningTimer = 6f + rng.nextFloat() * 6f
        }

        stepParticles(dt)
    }

    fun emitBlockBreak(bx: Int, by: Int, bz: Int, blockType: BlockType, count: Int = 14) {
        val argb = blockType.swatchColor
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        emitBurst(
            cx = bx + 0.5f,
            cy = by + 0.5f,
            cz = bz + 0.5f,
            r = r,
            g = g,
            b = b,
            count = count,
            speed = 3.2f,
            size = 0.14f,
            gravity = 16f
        )
    }

    fun emitBurst(
        cx: Float,
        cy: Float,
        cz: Float,
        r: Float,
        g: Float,
        b: Float,
        count: Int = 12,
        speed: Float = 3.6f,
        size: Float = 0.14f,
        gravity: Float = 12f
    ) {
        val maxPool = 140
        while (activeParticles.size + count > maxPool && activeParticles.isNotEmpty()) {
            activeParticles.removeAt(0)
        }
        repeat(count) {
            val angle = rng.nextFloat() * 2f * PI.toFloat()
            val hSpeed = (0.35f + rng.nextFloat() * 0.85f) * speed
            val p = MutableParticle().apply {
                x = cx + (rng.nextFloat() - 0.5f) * 0.45f
                y = cy + (rng.nextFloat() - 0.5f) * 0.45f
                z = cz + (rng.nextFloat() - 0.5f) * 0.45f
                vx = cos(angle) * hSpeed
                vy = (0.4f + rng.nextFloat() * 0.9f) * speed
                vz = sin(angle) * hSpeed
                this.size = size * (0.75f + rng.nextFloat() * 0.5f)
                this.r = (r * (0.85f + rng.nextFloat() * 0.3f)).coerceIn(0f, 1f)
                this.g = (g * (0.85f + rng.nextFloat() * 0.3f)).coerceIn(0f, 1f)
                this.b = (b * (0.85f + rng.nextFloat() * 0.3f)).coerceIn(0f, 1f)
                maxLife = 0.45f + rng.nextFloat() * 0.35f
                life = maxLife
                this.gravity = gravity
            }
            activeParticles.add(p)
        }
    }

    fun snapshotParticles(): List<ParticleRenderData> {
        if (activeParticles.isEmpty()) return emptyList()
        return activeParticles.map { p ->
            ParticleRenderData(
                x = p.x,
                y = p.y,
                z = p.z,
                size = p.size,
                r = p.r,
                g = p.g,
                b = p.b,
                alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            )
        }
    }

    private fun stepParticles(dt: Float) {
        val it = activeParticles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life -= dt
            if (p.life <= 0f) {
                it.remove()
                continue
            }
            p.vy -= p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
        }
    }
}
