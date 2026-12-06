package com.example.engine.world

import com.example.engine.block.BlockType

data class ChunkCoord(val cx: Int, val cz: Int)

class ChunkData(val coord: ChunkCoord) {
    val blocks = ByteArray(CHUNK_SIZE * CHUNK_HEIGHT * CHUNK_SIZE)

    private val lock = Any()
    private val modifiedBlocks = HashMap<Int, Byte>()

    @Volatile
    var isGenerated: Boolean = false

    @Volatile
    var isMeshDirty: Boolean = true

    @Volatile
    var hasUnsavedChanges: Boolean = false

    fun getBlock(lx: Int, y: Int, lz: Int): Byte {
        if (lx !in 0 until CHUNK_SIZE || lz !in 0 until CHUNK_SIZE || y !in 0 until CHUNK_HEIGHT) {
            return BlockType.AIR.id
        }
        return blocks[index(lx, y, lz)]
    }

    fun setBlockRaw(lx: Int, y: Int, lz: Int, blockId: Byte) {
        if (lx !in 0 until CHUNK_SIZE || lz !in 0 until CHUNK_SIZE || y !in 0 until CHUNK_HEIGHT) return
        blocks[index(lx, y, lz)] = blockId
    }

    fun setModifiedBlock(lx: Int, y: Int, lz: Int, blockId: Byte) {
        if (lx !in 0 until CHUNK_SIZE || lz !in 0 until CHUNK_SIZE || y !in 0 until CHUNK_HEIGHT) return
        val idx = index(lx, y, lz)
        blocks[idx] = blockId
        synchronized(lock) {
            modifiedBlocks[idx] = blockId
        }
        hasUnsavedChanges = true
        isMeshDirty = true
    }

    fun applyLoadedDeltas(deltas: Map<Int, Byte>) {
        if (deltas.isEmpty()) return
        synchronized(lock) {
            for ((idx, blockId) in deltas) {
                if (idx in blocks.indices) {
                    blocks[idx] = blockId
                    modifiedBlocks[idx] = blockId
                }
            }
        }
        isMeshDirty = true
    }

    fun snapshotDeltas(): Map<Int, Byte> = synchronized(lock) {
        HashMap(modifiedBlocks)
    }

    fun hasDeltas(): Boolean = synchronized(lock) {
        modifiedBlocks.isNotEmpty()
    }

    companion object {
        const val CHUNK_SIZE = 16
        const val CHUNK_HEIGHT = 128
        const val SEA_LEVEL = 42

        fun index(lx: Int, y: Int, lz: Int): Int = (y shl 8) or (lz shl 4) or lx

        fun worldToChunk(w: Int): Int = Math.floorDiv(w, CHUNK_SIZE)

        fun worldToLocal(w: Int): Int = Math.floorMod(w, CHUNK_SIZE)
    }
}
