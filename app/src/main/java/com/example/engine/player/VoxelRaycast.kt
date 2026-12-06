package com.example.engine.player

import com.example.engine.block.BlockType
import kotlin.math.abs
import kotlin.math.floor

data class RaycastHit(
    val blockX: Int,
    val blockY: Int,
    val blockZ: Int,
    val normalX: Int,
    val normalY: Int,
    val normalZ: Int,
    val distance: Float,
    val blockType: BlockType
)

/**
 * 3D DDA voxel ray traversal (Amanatides & Woo).
 */
object VoxelRaycast {
    fun cast(
        originX: Float,
        originY: Float,
        originZ: Float,
        dirX: Float,
        dirY: Float,
        dirZ: Float,
        maxDistance: Float,
        getBlock: (Int, Int, Int) -> BlockType
    ): RaycastHit? {
        val len = kotlin.math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ)
        if (len < 1e-6f) return null
        val dx = dirX / len
        val dy = dirY / len
        val dz = dirZ / len

        var vx = floor(originX).toInt()
        var vy = floor(originY).toInt()
        var vz = floor(originZ).toInt()

        val stepX = if (dx > 0f) 1 else if (dx < 0f) -1 else 0
        val stepY = if (dy > 0f) 1 else if (dy < 0f) -1 else 0
        val stepZ = if (dz > 0f) 1 else if (dz < 0f) -1 else 0

        val tDeltaX = if (stepX != 0) abs(1f / dx) else Float.MAX_VALUE
        val tDeltaY = if (stepY != 0) abs(1f / dy) else Float.MAX_VALUE
        val tDeltaZ = if (stepZ != 0) abs(1f / dz) else Float.MAX_VALUE

        var tMaxX = if (stepX > 0) (vx + 1f - originX) * tDeltaX else if (stepX < 0) (originX - vx) * tDeltaX else Float.MAX_VALUE
        var tMaxY = if (stepY > 0) (vy + 1f - originY) * tDeltaY else if (stepY < 0) (originY - vy) * tDeltaY else Float.MAX_VALUE
        var tMaxZ = if (stepZ > 0) (vz + 1f - originZ) * tDeltaZ else if (stepZ < 0) (originZ - vz) * tDeltaZ else Float.MAX_VALUE

        var nx = 0
        var ny = 0
        var nz = 0
        var t = 0f

        var steps = 0
        while (t <= maxDistance && steps < 64) {
            steps++
            val b = getBlock(vx, vy, vz)
            if (b != BlockType.AIR && !b.isLiquid) {
                return RaycastHit(vx, vy, vz, nx, ny, nz, t, b)
            }

            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                t = tMaxX
                tMaxX += tDeltaX
                vx += stepX
                nx = -stepX
                ny = 0
                nz = 0
            } else if (tMaxY < tMaxZ) {
                t = tMaxY
                tMaxY += tDeltaY
                vy += stepY
                nx = 0
                ny = -stepY
                nz = 0
            } else {
                t = tMaxZ
                tMaxZ += tDeltaZ
                vz += stepZ
                nx = 0
                ny = 0
                nz = -stepZ
            }
        }
        return null
    }
}
