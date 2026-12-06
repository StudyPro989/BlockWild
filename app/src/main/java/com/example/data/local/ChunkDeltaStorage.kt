package com.example.data.local

import com.example.engine.crafting.BlockPosKey
import com.example.engine.crafting.ChestState
import com.example.engine.crafting.ContainerManager
import com.example.engine.crafting.FurnaceState
import com.example.engine.player.ItemStack
import com.example.engine.world.ChunkCoord
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Stores modified block deltas per chunk in compact binary files,
 * plus placed chests and furnaces per world.
 */
class ChunkDeltaStorage(private val rootFilesDir: File) {

    private fun worldDir(worldId: String): File =
        File(File(rootFilesDir, "worlds"), worldId)

    private fun chunkDir(worldId: String): File =
        File(worldDir(worldId), "chunks")

    private fun chunkFile(worldId: String, coord: ChunkCoord): File =
        File(chunkDir(worldId), "c_${coord.cx}_${coord.cz}.bin")

    private fun containersFile(worldId: String): File =
        File(worldDir(worldId), "containers.dat")

    fun saveChunkDeltas(worldId: String, coord: ChunkCoord, deltas: Map<Int, Byte>) {
        if (deltas.isEmpty()) return
        val dir = chunkDir(worldId)
        if (!dir.exists()) dir.mkdirs()

        val target = chunkFile(worldId, coord)
        val tmp = File(dir, "${target.name}.tmp")

        DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
            out.writeInt(MAGIC)
            out.writeShort(VERSION)
            out.writeInt(deltas.size)
            for ((idx, blockId) in deltas) {
                out.writeInt(idx)
                out.writeByte(blockId.toInt())
            }
            out.flush()
        }
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    fun loadChunkDeltas(worldId: String, coord: ChunkCoord): Map<Int, Byte> {
        val file = chunkFile(worldId, coord)
        if (!file.exists()) return emptyMap()
        return try {
            DataInputStream(BufferedInputStream(file.inputStream())).use { inp ->
                val magic = inp.readInt()
                if (magic != MAGIC) return emptyMap()
                val version = inp.readShort().toInt()
                if (version != VERSION) return emptyMap()
                val count = inp.readInt()
                val map = HashMap<Int, Byte>(count)
                for (i in 0 until count) {
                    val idx = inp.readInt()
                    val blockId = inp.readByte()
                    map[idx] = blockId
                }
                map
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveContainers(worldId: String, manager: ContainerManager) {
        val dir = worldDir(worldId)
        if (!dir.exists()) dir.mkdirs()
        val target = containersFile(worldId)
        val tmp = File(dir, "containers.dat.tmp")

        DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { out ->
            out.writeInt(CONTAINER_MAGIC)
            out.writeShort(VERSION)

            // Chests
            out.writeInt(manager.chests.size)
            for ((pos, chest) in manager.chests) {
                out.writeInt(pos.x)
                out.writeInt(pos.y)
                out.writeInt(pos.z)
                for (slot in chest.slots) {
                    writeStack(out, slot)
                }
            }

            // Furnaces
            out.writeInt(manager.furnaces.size)
            for ((pos, f) in manager.furnaces) {
                out.writeInt(pos.x)
                out.writeInt(pos.y)
                out.writeInt(pos.z)
                writeStack(out, f.input)
                writeStack(out, f.fuel)
                writeStack(out, f.output)
                out.writeFloat(f.fuelRemaining)
                out.writeFloat(f.fuelMax)
                out.writeFloat(f.cookProgress)
                out.writeFloat(f.cookDuration)
            }
            out.flush()
        }
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    fun loadContainers(worldId: String, manager: ContainerManager) {
        val file = containersFile(worldId)
        if (!file.exists()) return
        try {
            DataInputStream(BufferedInputStream(file.inputStream())).use { inp ->
                if (inp.readInt() != CONTAINER_MAGIC) return
                if (inp.readShort().toInt() != VERSION) return

                val chestCount = inp.readInt()
                for (i in 0 until chestCount) {
                    val pos = BlockPosKey(inp.readInt(), inp.readInt(), inp.readInt())
                    val slots = Array<ItemStack?>(ChestState.CHEST_SIZE) { readStack(inp) }
                    manager.chests[pos] = ChestState(slots)
                }

                val furnaceCount = inp.readInt()
                for (i in 0 until furnaceCount) {
                    val pos = BlockPosKey(inp.readInt(), inp.readInt(), inp.readInt())
                    val input = readStack(inp)
                    val fuel = readStack(inp)
                    val output = readStack(inp)
                    val fuelRem = inp.readFloat()
                    val fuelMax = inp.readFloat()
                    val cookProg = inp.readFloat()
                    val cookDur = inp.readFloat()
                    manager.furnaces[pos] = FurnaceState(
                        input = input,
                        fuel = fuel,
                        output = output,
                        fuelRemaining = fuelRem,
                        fuelMax = fuelMax,
                        cookProgress = cookProg,
                        cookDuration = cookDur
                    )
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun writeStack(out: DataOutputStream, stack: ItemStack?) {
        if (stack == null) {
            out.writeInt(-1)
        } else {
            out.writeInt(stack.itemId)
            out.writeInt(stack.count)
            out.writeInt(stack.durability)
        }
    }

    private fun readStack(inp: DataInputStream): ItemStack? {
        val id = inp.readInt()
        if (id < 0) return null
        val count = inp.readInt()
        val dur = inp.readInt()
        return if (count > 0) ItemStack(id, count, dur) else null
    }

    fun deleteWorldData(worldId: String) {
        val wDir = worldDir(worldId)
        if (wDir.exists()) {
            wDir.deleteRecursively()
        }
    }

    companion object {
        private const val MAGIC = 0x42574344 // "BWCD"
        private const val CONTAINER_MAGIC = 0x42574354 // "BWCT"
        private const val VERSION = 1
    }
}
