package com.example.engine.world

import com.example.engine.block.BlockType

class ChunkMeshData(
    val opaqueVertices: FloatArray,
    val opaqueIndices: IntArray,
    val translucentVertices: FloatArray,
    val translucentIndices: IntArray
) {
    val isEmpty: Boolean
        get() = opaqueIndices.isEmpty() && translucentIndices.isEmpty()
}

/**
 * Pure-Kotlin greedy mesher with visible-face culling and 4-corner vertex Ambient Occlusion.
 *
 * Vertex layout (12 floats per vertex):
 *  0..2: x, y, z (world-chunk local coordinates)
 *  3..4: localU, localV (tile repeat units for greedy merged quads)
 *  5..6: tileU, tileV (origin inside 8x8 texture atlas)
 *  7..9: nx, ny, nz (face normal)
 * 10:    aoShade (0.45..1.0)
 * 11:    emissive (0.0..1.0)
 */
object ChunkMesher {
    private const val ATLAS_GRID = 8f

    private class MeshBuilder {
        var verts = FloatArray(4096)
        var vCount = 0
        var indices = IntArray(2048)
        var iCount = 0

        fun ensureVerts(extraFloats: Int) {
            if (vCount + extraFloats > verts.size) {
                verts = verts.copyOf(verts.size * 2 + extraFloats)
            }
        }

        fun ensureIndices(extraInts: Int) {
            if (iCount + extraInts > indices.size) {
                indices = indices.copyOf(indices.size * 2 + extraInts)
            }
        }

        fun addVertex(
            x: Float, y: Float, z: Float,
            lu: Float, lv: Float,
            tu: Float, tv: Float,
            nx: Float, ny: Float, nz: Float,
            ao: Float, emissive: Float
        ): Int {
            val baseIdx = vCount / 12
            ensureVerts(12)
            verts[vCount++] = x
            verts[vCount++] = y
            verts[vCount++] = z
            verts[vCount++] = lu
            verts[vCount++] = lv
            verts[vCount++] = tu
            verts[vCount++] = tv
            verts[vCount++] = nx
            verts[vCount++] = ny
            verts[vCount++] = nz
            verts[vCount++] = ao
            verts[vCount++] = emissive
            return baseIdx
        }

        fun addQuad(
            i0: Int, i1: Int, i2: Int, i3: Int,
            flipDiag: Boolean
        ) {
            ensureIndices(6)
            if (!flipDiag) {
                indices[iCount++] = i0
                indices[iCount++] = i1
                indices[iCount++] = i2
                indices[iCount++] = i0
                indices[iCount++] = i2
                indices[iCount++] = i3
            } else {
                indices[iCount++] = i1
                indices[iCount++] = i2
                indices[iCount++] = i3
                indices[iCount++] = i1
                indices[iCount++] = i3
                indices[iCount++] = i0
            }
        }

        fun toVertArray(): FloatArray = verts.copyOf(vCount)
        fun toIndexArray(): IntArray = indices.copyOf(iCount)
    }

    fun buildMesh(
        chunk: ChunkData,
        northNeighbor: ChunkData?,
        southNeighbor: ChunkData?,
        eastNeighbor: ChunkData?,
        westNeighbor: ChunkData?,
        enableAmbientOcclusion: Boolean
    ): ChunkMeshData {
        val opaque = MeshBuilder()
        val translucent = MeshBuilder()

        fun sampleBlock(lx: Int, y: Int, lz: Int): Byte {
            if (y < 0) return BlockType.BEDROCK.id
            if (y >= ChunkData.CHUNK_HEIGHT) return BlockType.AIR.id
            return when {
                lx < 0 -> westNeighbor?.getBlock(lx + ChunkData.CHUNK_SIZE, y, lz) ?: BlockType.STONE.id
                lx >= ChunkData.CHUNK_SIZE -> eastNeighbor?.getBlock(lx - ChunkData.CHUNK_SIZE, y, lz) ?: BlockType.STONE.id
                lz < 0 -> northNeighbor?.getBlock(lx, y, lz + ChunkData.CHUNK_SIZE) ?: BlockType.STONE.id
                lz >= ChunkData.CHUNK_SIZE -> southNeighbor?.getBlock(lx, y, lz - ChunkData.CHUNK_SIZE) ?: BlockType.STONE.id
                else -> chunk.getBlock(lx, y, lz)
            }
        }

        fun isOccluding(lx: Int, y: Int, lz: Int): Boolean {
            val b = BlockType.fromId(sampleBlock(lx, y, lz))
            return b != BlockType.AIR && !b.isTransparent
        }

        fun cornerAo(s1: Boolean, s2: Boolean, c: Boolean): Int {
            if (s1 && s2) return 0
            return 3 - ((if (s1) 1 else 0) + (if (s2) 1 else 0) + (if (c) 1 else 0))
        }

        fun aoValue(level: Int): Float = when (level) {
            0 -> 0.50f
            1 -> 0.68f
            2 -> 0.84f
            else -> 1.0f
        }

        // Greedy meshing across 6 face directions:
        // 0: +Y, 1: -Y, 2: +Z, 3: -Z, 4: +X, 5: -X
        val sizes = intArrayOf(ChunkData.CHUNK_SIZE, ChunkData.CHUNK_HEIGHT, ChunkData.CHUNK_SIZE)
        val mask = IntArray(ChunkData.CHUNK_HEIGHT * ChunkData.CHUNK_SIZE)

        for (face in 0..5) {
            val axis = when (face) {
                0, 1 -> 1 // Y
                2, 3 -> 2 // Z
                else -> 0 // X
            }
            val uAxis = when (axis) {
                0 -> 2 // Z
                1 -> 0 // X
                else -> 0 // X
            }
            val vAxis = when (axis) {
                0 -> 1 // Y
                1 -> 2 // Z
                else -> 1 // Y
            }
            val dir = if (face % 2 == 0) 1 else -1
            val nx = if (axis == 0) dir.toFloat() else 0f
            val ny = if (axis == 1) dir.toFloat() else 0f
            val nz = if (axis == 2) dir.toFloat() else 0f

            val uSize = sizes[uAxis]
            val vSize = sizes[vAxis]
            val dSize = sizes[axis]

            val pos = IntArray(3)
            for (d in 0 until dSize) {
                // Build visibility + greedy merge key mask for slice d
                for (v in 0 until vSize) {
                    for (u in 0 until uSize) {
                        pos[axis] = d
                        pos[uAxis] = u
                        pos[vAxis] = v
                        val x = pos[0]
                        val y = pos[1]
                        val z = pos[2]

                        val blockId = chunk.getBlock(x, y, z)
                        val idx = v * uSize + u
                        if (blockId == BlockType.AIR.id) {
                            mask[idx] = 0
                            continue
                        }
                        val block = BlockType.fromId(blockId)
                        val nId = sampleBlock(x + nx.toInt(), y + ny.toInt(), z + nz.toInt())
                        val neighbor = BlockType.fromId(nId)

                        val visible = if (block.isTranslucentPass) {
                            nId != blockId && (neighbor == BlockType.AIR || !neighbor.isSolid)
                        } else {
                            neighbor == BlockType.AIR || neighbor.isTransparent
                        }

                        if (!visible) {
                            mask[idx] = 0
                            continue
                        }

                        val aoPacked = if (enableAmbientOcclusion && !block.isTranslucentPass) {
                            computeFaceAo(face, x, y, z, ::isOccluding, ::cornerAo)
                        } else {
                            0xFF // all 3s -> (3,3,3,3)
                        }
                        // Pack (blockId 1..255) and 8-bit AO into mask int (always > 0)
                        mask[idx] = ((blockId.toInt() and 0xFF) shl 8) or aoPacked
                    }
                }

                // Greedy quad merging on mask
                for (v in 0 until vSize) {
                    var u = 0
                    while (u < uSize) {
                        val key = mask[v * uSize + u]
                        if (key == 0) {
                            u++
                            continue
                        }
                        var w = 1
                        while (u + w < uSize && mask[v * uSize + u + w] == key) {
                            w++
                        }
                        var h = 1
                        outer@ while (v + h < vSize) {
                            for (k in 0 until w) {
                                if (mask[(v + h) * uSize + u + k] != key) {
                                    break@outer
                                }
                            }
                            h++
                        }

                        // Clear merged cells
                        for (dv in 0 until h) {
                            for (du in 0 until w) {
                                mask[(v + dv) * uSize + u + du] = 0
                            }
                        }

                        val blockId = ((key ushr 8) and 0xFF).toByte()
                        val block = BlockType.fromId(blockId)
                        val aoPacked = key and 0xFF
                        val ao0 = aoValue((aoPacked ushr 6) and 3)
                        val ao1 = aoValue((aoPacked ushr 4) and 3)
                        val ao2 = aoValue((aoPacked ushr 2) and 3)
                        val ao3 = aoValue(aoPacked and 3)

                        val tile = block.tileForFace(face)
                        val tileU = (tile % 8) / ATLAS_GRID
                        val tileV = (tile / 8) / ATLAS_GRID

                        val target = if (block.isTranslucentPass) translucent else opaque

                        val slicePos = d + (if (dir > 0) 1f else 0f)
                        val waterDrop = if (block == BlockType.WATER && face == 0) -0.12f else 0f

                        emitGreedyQuad(
                            builder = target,
                            face = face,
                            slicePos = slicePos,
                            uStart = u.toFloat(),
                            vStart = v.toFloat(),
                            width = w.toFloat(),
                            height = h.toFloat(),
                            waterDrop = waterDrop,
                            tileU = tileU,
                            tileV = tileV,
                            nx = nx,
                            ny = ny,
                            nz = nz,
                            ao0 = ao0,
                            ao1 = ao1,
                            ao2 = ao2,
                            ao3 = ao3,
                            emissive = block.lightEmission,
                            flipDiag = (ao0 + ao2 < ao1 + ao3)
                        )

                        u += w
                    }
                }
            }
        }

        return ChunkMeshData(
            opaqueVertices = opaque.toVertArray(),
            opaqueIndices = opaque.toIndexArray(),
            translucentVertices = translucent.toVertArray(),
            translucentIndices = translucent.toIndexArray()
        )
    }

    private inline fun computeFaceAo(
        face: Int,
        x: Int,
        y: Int,
        z: Int,
        isOcc: (Int, Int, Int) -> Boolean,
        cornerAo: (Boolean, Boolean, Boolean) -> Int
    ): Int {
        // Sample the 8 neighbors around the face plane
        val (c0, c1, c2, c3) = when (face) {
            0 -> { // +Y (u=X, v=Z) at y+1
                val ny = y + 1
                val xm = isOcc(x - 1, ny, z)
                val xp = isOcc(x + 1, ny, z)
                val zm = isOcc(x, ny, z - 1)
                val zp = isOcc(x, ny, z + 1)
                QuadAo(
                    cornerAo(xm, zp, isOcc(x - 1, ny, z + 1)),
                    cornerAo(xp, zp, isOcc(x + 1, ny, z + 1)),
                    cornerAo(xp, zm, isOcc(x + 1, ny, z - 1)),
                    cornerAo(xm, zm, isOcc(x - 1, ny, z - 1))
                )
            }
            1 -> { // -Y at y-1
                val ny = y - 1
                val xm = isOcc(x - 1, ny, z)
                val xp = isOcc(x + 1, ny, z)
                val zm = isOcc(x, ny, z - 1)
                val zp = isOcc(x, ny, z + 1)
                QuadAo(
                    cornerAo(xm, zm, isOcc(x - 1, ny, z - 1)),
                    cornerAo(xp, zm, isOcc(x + 1, ny, z - 1)),
                    cornerAo(xp, zp, isOcc(x + 1, ny, z + 1)),
                    cornerAo(xm, zp, isOcc(x - 1, ny, z + 1))
                )
            }
            2 -> { // +Z at z+1
                val nz = z + 1
                val xm = isOcc(x - 1, y, nz)
                val xp = isOcc(x + 1, y, nz)
                val ym = isOcc(x, y - 1, nz)
                val yp = isOcc(x, y + 1, nz)
                QuadAo(
                    cornerAo(xm, ym, isOcc(x - 1, y - 1, nz)),
                    cornerAo(xp, ym, isOcc(x + 1, y - 1, nz)),
                    cornerAo(xp, yp, isOcc(x + 1, y + 1, nz)),
                    cornerAo(xm, yp, isOcc(x - 1, y + 1, nz))
                )
            }
            3 -> { // -Z at z-1
                val nz = z - 1
                val xm = isOcc(x - 1, y, nz)
                val xp = isOcc(x + 1, y, nz)
                val ym = isOcc(x, y - 1, nz)
                val yp = isOcc(x, y + 1, nz)
                QuadAo(
                    cornerAo(xp, ym, isOcc(x + 1, y - 1, nz)),
                    cornerAo(xm, ym, isOcc(x - 1, y - 1, nz)),
                    cornerAo(xm, yp, isOcc(x - 1, y + 1, nz)),
                    cornerAo(xp, yp, isOcc(x + 1, y + 1, nz))
                )
            }
            4 -> { // +X at x+1
                val nx = x + 1
                val zm = isOcc(nx, y, z - 1)
                val zp = isOcc(nx, y, z + 1)
                val ym = isOcc(nx, y - 1, z)
                val yp = isOcc(nx, y + 1, z)
                QuadAo(
                    cornerAo(zp, ym, isOcc(nx, y - 1, z + 1)),
                    cornerAo(zm, ym, isOcc(nx, y - 1, z - 1)),
                    cornerAo(zm, yp, isOcc(nx, y + 1, z - 1)),
                    cornerAo(zp, yp, isOcc(nx, y + 1, z + 1))
                )
            }
            else -> { // -X at x-1
                val nx = x - 1
                val zm = isOcc(nx, y, z - 1)
                val zp = isOcc(nx, y, z + 1)
                val ym = isOcc(nx, y - 1, z)
                val yp = isOcc(nx, y + 1, z)
                QuadAo(
                    cornerAo(zm, ym, isOcc(nx, y - 1, z - 1)),
                    cornerAo(zp, ym, isOcc(nx, y - 1, z + 1)),
                    cornerAo(zp, yp, isOcc(nx, y + 1, z + 1)),
                    cornerAo(zm, yp, isOcc(nx, y + 1, z - 1))
                )
            }
        }
        return (c0 shl 6) or (c1 shl 4) or (c2 shl 2) or c3
    }

    private data class QuadAo(val a: Int, val b: Int, val c: Int, val d: Int)

    private fun emitGreedyQuad(
        builder: MeshBuilder,
        face: Int,
        slicePos: Float,
        uStart: Float,
        vStart: Float,
        width: Float,
        height: Float,
        waterDrop: Float,
        tileU: Float,
        tileV: Float,
        nx: Float,
        ny: Float,
        nz: Float,
        ao0: Float,
        ao1: Float,
        ao2: Float,
        ao3: Float,
        emissive: Float,
        flipDiag: Boolean
    ) {
        val i0: Int
        val i1: Int
        val i2: Int
        val i3: Int
        when (face) {
            0 -> { // +Y (CCW looking from +Y: (x, z+h), (x+w, z+h), (x+w, z), (x, z))
                val y = slicePos + waterDrop
                i0 = builder.addVertex(uStart, y, vStart + height, 0f, height, tileU, tileV, nx, ny, nz, ao0, emissive)
                i1 = builder.addVertex(uStart + width, y, vStart + height, width, height, tileU, tileV, nx, ny, nz, ao1, emissive)
                i2 = builder.addVertex(uStart + width, y, vStart, width, 0f, tileU, tileV, nx, ny, nz, ao2, emissive)
                i3 = builder.addVertex(uStart, y, vStart, 0f, 0f, tileU, tileV, nx, ny, nz, ao3, emissive)
            }
            1 -> { // -Y
                val y = slicePos
                i0 = builder.addVertex(uStart, y, vStart, 0f, 0f, tileU, tileV, nx, ny, nz, ao0, emissive)
                i1 = builder.addVertex(uStart + width, y, vStart, width, 0f, tileU, tileV, nx, ny, nz, ao1, emissive)
                i2 = builder.addVertex(uStart + width, y, vStart + height, width, height, tileU, tileV, nx, ny, nz, ao2, emissive)
                i3 = builder.addVertex(uStart, y, vStart + height, 0f, height, tileU, tileV, nx, ny, nz, ao3, emissive)
            }
            2 -> { // +Z
                val z = slicePos
                i0 = builder.addVertex(uStart, vStart, z, 0f, height, tileU, tileV, nx, ny, nz, ao0, emissive)
                i1 = builder.addVertex(uStart + width, vStart, z, width, height, tileU, tileV, nx, ny, nz, ao1, emissive)
                i2 = builder.addVertex(uStart + width, vStart + height, z, width, 0f, tileU, tileV, nx, ny, nz, ao2, emissive)
                i3 = builder.addVertex(uStart, vStart + height, z, 0f, 0f, tileU, tileV, nx, ny, nz, ao3, emissive)
            }
            3 -> { // -Z
                val z = slicePos
                i0 = builder.addVertex(uStart + width, vStart, z, 0f, height, tileU, tileV, nx, ny, nz, ao0, emissive)
                i1 = builder.addVertex(uStart, vStart, z, width, height, tileU, tileV, nx, ny, nz, ao1, emissive)
                i2 = builder.addVertex(uStart, vStart + height, z, width, 0f, tileU, tileV, nx, ny, nz, ao2, emissive)
                i3 = builder.addVertex(uStart + width, vStart + height, z, 0f, 0f, tileU, tileV, nx, ny, nz, ao3, emissive)
            }
            4 -> { // +X
                val x = slicePos
                i0 = builder.addVertex(x, vStart, uStart + width, 0f, height, tileU, tileV, nx, ny, nz, ao0, emissive)
                i1 = builder.addVertex(x, vStart, uStart, width, height, tileU, tileV, nx, ny, nz, ao1, emissive)
                i2 = builder.addVertex(x, vStart + height, uStart, width, 0f, tileU, tileV, nx, ny, nz, ao2, emissive)
                i3 = builder.addVertex(x, vStart + height, uStart + width, 0f, 0f, tileU, tileV, nx, ny, nz, ao3, emissive)
            }
            else -> { // -X
                val x = slicePos
                i0 = builder.addVertex(x, vStart, uStart, 0f, height, tileU, tileV, nx, ny, nz, ao0, emissive)
                i1 = builder.addVertex(x, vStart, uStart + width, width, height, tileU, tileV, nx, ny, nz, ao1, emissive)
                i2 = builder.addVertex(x, vStart + height, uStart + width, width, 0f, tileU, tileV, nx, ny, nz, ao2, emissive)
                i3 = builder.addVertex(x, vStart + height, uStart, 0f, 0f, tileU, tileV, nx, ny, nz, ao3, emissive)
            }
        }
        builder.addQuad(i0, i1, i2, i3, flipDiag)
    }
}
