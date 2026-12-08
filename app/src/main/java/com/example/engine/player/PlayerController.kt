package com.example.engine.player

import com.example.engine.block.BlockType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

data class InputSnapshot(
    val moveForward: Float = 0f,
    val moveStrafe: Float = 0f,
    val jumpHeld: Boolean = false,
    val sneakHeld: Boolean = false,
    val isBreaking: Boolean = false,
    val isFiring: Boolean = false
)

class PlayerController(
    var x: Float = 8.5f,
    var y: Float = 66f,
    var z: Float = 8.5f,
    var yawRad: Float = 0f,
    var pitchRad: Float = -0.15f,
    var health: Int = 20,
    var hunger: Int = 20
) {
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f

    var isGrounded: Boolean = false
        private set
    var isInWater: Boolean = false
        private set
    var isInMagma: Boolean = false
        private set
    var isSneaking: Boolean = false
        private set
    var isSprinting: Boolean = false
        private set
    var isFlying: Boolean = false
    var isThirdPerson: Boolean = false
    var walkPhase: Float = 0f
        private set
    var landingDip: Float = 0f
        private set
    var dynamicFovOffset: Float = 0f
        private set

    private var fallPeakY: Float = y
    private var hungerDrainTimer: Float = 0f
    private var regenTimer: Float = 0f
    private var magmaBurnTimer: Float = 0f
    private var prevWalkStepIndex: Int = 0
    private var pendingFootstep: Boolean = false

    fun consumeFootstep(): Boolean {
        val had = pendingFootstep
        pendingFootstep = false
        return had
    }

    fun addLookDelta(dYaw: Float, dPitch: Float) {
        yawRad = ((yawRad + dYaw) % (2f * PI.toFloat()))
        pitchRad = (pitchRad + dPitch).coerceIn(-1.48f, 1.48f)
    }

    fun eyeY(sneaking: Boolean): Float {
        val base = y + if (sneaking && !isFlying) 1.32f else 1.60f
        val bobY = if (!isThirdPerson && !isFlying && (isGrounded || isInWater)) {
            val speedFactor = (sqrt(vx * vx + vz * vz) / 4.8f).coerceIn(0f, 1.2f)
            abs(sin(walkPhase)) * 0.055f * speedFactor
        } else 0f
        return base + bobY - landingDip
    }

    fun lookDirection(): Triple<Float, Float, Float> {
        val cp = cos(pitchRad)
        return Triple(cp * sin(yawRad), sin(pitchRad), -cp * cos(yawRad))
    }

    fun computeCameraPosition(
        sneaking: Boolean,
        getBlock: (Int, Int, Int) -> BlockType
    ): Triple<Float, Float, Float> {
        val ey = eyeY(sneaking)
        if (!isThirdPerson) return Triple(x, ey, z)

        val (lx, ly, lz) = lookDirection()
        val maxBack = 3.8f
        var dist = 0f
        val step = 0.2f
        while (dist < maxBack) {
            val next = dist + step
            val cx = x - lx * next
            val cy = (ey + 0.15f) - ly * next
            val cz = z - lz * next
            val b = getBlock(floor(cx).toInt(), floor(cy).toInt(), floor(cz).toInt())
            if (b.isSolid) break
            dist = next
        }
        val safeDist = (dist - 0.15f).coerceAtLeast(0.4f)
        return Triple(x - lx * safeDist, (ey + 0.15f) - ly * safeDist, z - lz * safeDist)
    }

    fun intersectsBlock(bx: Int, by: Int, bz: Int): Boolean {
        val minX = x - HALF_WIDTH
        val maxX = x + HALF_WIDTH
        val minY = y
        val maxY = y + PLAYER_HEIGHT
        val minZ = z - HALF_WIDTH
        val maxZ = z + HALF_WIDTH
        return maxX > bx && minX < bx + 1f &&
            maxY > by && minY < by + 1f &&
            maxZ > bz && minZ < bz + 1f
    }

    fun stepPhysics(
        dt: Float,
        input: InputSnapshot,
        mode: GameMode,
        difficulty: Difficulty,
        getBlock: (Int, Int, Int) -> BlockType,
        onRespawn: () -> Unit
    ) {
        if (mode == GameMode.SURVIVAL && isFlying) {
            isFlying = false
        }

        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        val rawMoveX = fwdX * input.moveForward + rightX * input.moveStrafe
        val rawMoveZ = fwdZ * input.moveForward + rightZ * input.moveStrafe
        val mag = sqrt(rawMoveX * rawMoveX + rawMoveZ * rawMoveZ)
        val normX = if (mag > 1f) rawMoveX / mag else rawMoveX
        val normZ = if (mag > 1f) rawMoveZ / mag else rawMoveZ

        isInWater = checkInWater(getBlock)
        isInMagma = checkInMagma(getBlock)
        val sneaking = input.sneakHeld && !isFlying
        val sprinting = mag > 0.85f && !sneaking && (mode == GameMode.CREATIVE || hunger > 6)
        isSneaking = sneaking
        isSprinting = sprinting

        val moveSpeed = when {
            isFlying -> if (sprinting) 13.5f else 9.5f
            isInWater -> 3.3f
            sneaking -> 2.4f
            sprinting -> 6.4f
            else -> 4.6f
        }

        val targetVx = normX * moveSpeed
        val targetVz = normZ * moveSpeed
        val accel = if (isGrounded || isFlying) 16f else 6.5f
        vx += (targetVx - vx) * (accel * dt).coerceAtMost(1f)
        vz += (targetVz - vz) * (accel * dt).coerceAtMost(1f)

        if (isFlying) {
            val targetVy = when {
                input.jumpHeld -> 7.0f
                input.sneakHeld -> -7.0f
                else -> 0f
            }
            vy += (targetVy - vy) * (12f * dt).coerceAtMost(1f)
            fallPeakY = y
        } else if (isInWater) {
            vy -= 7.5f * dt
            if (input.jumpHeld) {
                vy = (vy + 18f * dt).coerceAtMost(4.4f)
            } else if (input.sneakHeld) {
                vy = (vy - 12f * dt).coerceAtLeast(-4.5f)
            }
            vy *= (1f - 3.2f * dt).coerceAtLeast(0.4f)
            fallPeakY = y
        } else {
            if (input.jumpHeld && isGrounded) {
                vy = JUMP_VELOCITY
                isGrounded = false
            }
            vy -= GRAVITY * dt
            vy = vy.coerceAtLeast(-34f)
        }

        // Resolve X axis
        val prevX = x
        x += vx * dt
        if (collidesWithWorld(x, y, z, getBlock) ||
            (sneaking && isGrounded && !hasSupportBelow(x, y, z, getBlock))
        ) {
            x = prevX
            vx = 0f
        }

        // Resolve Z axis
        val prevZ = z
        z += vz * dt
        if (collidesWithWorld(x, y, z, getBlock) ||
            (sneaking && isGrounded && !hasSupportBelow(x, y, z, getBlock))
        ) {
            z = prevZ
            vz = 0f
        }

        // Resolve Y axis
        val wasGrounded = isGrounded
        val prevY = y
        y += vy * dt
        if (collidesWithWorld(x, y, z, getBlock)) {
            if (vy < 0f) {
                // Landed on top of a block
                val landY = floor(prevY + 0.001f)
                y = if (!collidesWithWorld(x, landY, z, getBlock)) landY else prevY
                if (!wasGrounded && !isFlying && vy < -4.0f) {
                    val impact = ((-vy - 4.0f) * 0.015f).coerceIn(0.03f, 0.22f)
                    landingDip = maxOf(landingDip, impact)
                    pendingFootstep = true
                }
                if (mode == GameMode.SURVIVAL && !isInWater && !isFlying && difficulty != Difficulty.PEACEFUL) {
                    val fallDist = fallPeakY - y
                    if (fallDist > 3.6f) {
                        val dmg = (((fallDist - 3.2f) * 1.6f) * difficulty.damageMultiplier).toInt().coerceAtLeast(1)
                        health = (health - dmg).coerceAtLeast(0)
                    }
                }
                isGrounded = true
                fallPeakY = y
            } else {
                y = prevY
            }
            vy = 0f
        } else {
            isGrounded = false
            if (y > fallPeakY) fallPeakY = y
        }

        if (landingDip > 0f) {
            landingDip = (landingDip - dt * 1.45f).coerceAtLeast(0f)
        }

        // Walk phase animation & footstep cadence
        val horizSpeed = sqrt(vx * vx + vz * vz)
        if (horizSpeed > 0.25f && (isGrounded || isInWater)) {
            walkPhase += horizSpeed * dt * 2.1f
            val stepIdx = floor(walkPhase / PI.toFloat()).toInt()
            if (stepIdx != prevWalkStepIndex) {
                prevWalkStepIndex = stepIdx
                pendingFootstep = true
            }
        }

        val targetFovBoost = when {
            isInWater -> -3.8f
            isFlying && horizSpeed > 5f -> 6.0f
            sprinting && horizSpeed > 3.8f -> 4.8f
            else -> 0f
        }
        dynamicFovOffset += (targetFovBoost - dynamicFovOffset) * (7.5f * dt).coerceAtMost(1f)

        // Survival hunger, magma burn & gentle health regeneration
        if (mode == GameMode.SURVIVAL) {
            if (isInMagma && difficulty != Difficulty.PEACEFUL) {
                magmaBurnTimer += dt
                if (magmaBurnTimer >= 0.65f) {
                    magmaBurnTimer = 0f
                    val burnDmg = (3f * difficulty.damageMultiplier).toInt().coerceAtLeast(2)
                    health = (health - burnDmg).coerceAtLeast(0)
                }
            } else {
                magmaBurnTimer = 0f
            }
            val activityDrain = if (sprinting) 0.16f else if (horizSpeed > 0.3f) 0.05f else 0.015f
            hungerDrainTimer += activityDrain * dt
            if (hungerDrainTimer >= 8f && difficulty != Difficulty.PEACEFUL) {
                hungerDrainTimer = 0f
                if (hunger > 0) hunger = (hunger - 1).coerceAtLeast(0)
            }
            if (!isInMagma && hunger >= 14 && health in 1..19) {
                regenTimer += dt
                if (regenTimer >= 4f) {
                    regenTimer = 0f
                    health = (health + 1).coerceAtMost(20)
                }
            }
        } else {
            health = 20
            hunger = 20
            magmaBurnTimer = 0f
        }

        // Void safety / death check
        if (y < -12f) {
            if (mode == GameMode.SURVIVAL) {
                health = 0
            }
            onRespawn()
        } else if (mode == GameMode.SURVIVAL && health <= 0) {
            onRespawn()
        }
    }

    private fun checkInWater(getBlock: (Int, Int, Int) -> BlockType): Boolean {
        val bx = floor(x).toInt()
        val bz = floor(z).toInt()
        val feet = getBlock(bx, floor(y + 0.25f).toInt(), bz)
        val waist = getBlock(bx, floor(y + 0.95f).toInt(), bz)
        return feet == BlockType.WATER || waist == BlockType.WATER
    }

    private fun checkInMagma(getBlock: (Int, Int, Int) -> BlockType): Boolean {
        val bx = floor(x).toInt()
        val bz = floor(z).toInt()
        val feet = getBlock(bx, floor(y + 0.1f).toInt(), bz)
        val below = getBlock(bx, floor(y - 0.15f).toInt(), bz)
        val waist = getBlock(bx, floor(y + 0.85f).toInt(), bz)
        return feet == BlockType.MAGMA || below == BlockType.MAGMA || waist == BlockType.MAGMA
    }

    private fun hasSupportBelow(px: Float, py: Float, pz: Float, getBlock: (Int, Int, Int) -> BlockType): Boolean {
        val checkY = floor(py - 0.12f).toInt()
        val minBx = floor(px - HALF_WIDTH).toInt()
        val maxBx = floor(px + HALF_WIDTH).toInt()
        val minBz = floor(pz - HALF_WIDTH).toInt()
        val maxBz = floor(pz + HALF_WIDTH).toInt()
        for (bx in minBx..maxBx) {
            for (bz in minBz..maxBz) {
                if (getBlock(bx, checkY, bz).isSolid) return true
            }
        }
        return false
    }

    private fun collidesWithWorld(px: Float, py: Float, pz: Float, getBlock: (Int, Int, Int) -> BlockType): Boolean {
        val minBx = floor(px - HALF_WIDTH + 0.001f).toInt()
        val maxBx = floor(px + HALF_WIDTH - 0.001f).toInt()
        val minBy = floor(py + 0.001f).toInt()
        val maxBy = floor(py + PLAYER_HEIGHT - 0.001f).toInt()
        val minBz = floor(pz - HALF_WIDTH + 0.001f).toInt()
        val maxBz = floor(pz + HALF_WIDTH - 0.001f).toInt()

        for (by in minBy..maxBy) {
            for (bz in minBz..maxBz) {
                for (bx in minBx..maxBx) {
                    if (getBlock(bx, by, bz).isSolid) return true
                }
            }
        }
        return false
    }

    companion object {
        const val HALF_WIDTH = 0.30f
        const val PLAYER_HEIGHT = 1.78f
        const val GRAVITY = 24.5f
        const val JUMP_VELOCITY = 8.4f
    }
}
