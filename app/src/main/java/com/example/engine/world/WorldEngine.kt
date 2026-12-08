package com.example.engine.world

import com.example.data.local.ChunkDeltaStorage
import com.example.data.local.SavedDimensionState
import com.example.data.local.SavedPlayerPose
import com.example.data.local.WorldEntity
import com.example.data.settings.GameSettings
import com.example.data.settings.GraphicsPreset
import com.example.engine.audio.ProceduralAudioEngine
import com.example.engine.audio.SoundEffect
import com.example.engine.block.BlockType
import com.example.engine.block.GunCatalog
import com.example.engine.block.GunSfxType
import com.example.engine.block.GunStats
import com.example.engine.block.ItemType
import com.example.engine.block.ToolPreference
import com.example.engine.crafting.BlockPosKey
import com.example.engine.crafting.ContainerManager
import com.example.engine.crafting.CraftingRecipe
import com.example.engine.crafting.RecipeDatabase
import com.example.engine.creature.BossHudState
import com.example.engine.creature.CreatureDisposition
import com.example.engine.creature.CreatureEntity
import com.example.engine.creature.CreatureManager
import com.example.engine.creature.CreatureSpecies
import com.example.engine.creature.NpcProfession
import com.example.engine.creature.TraderOffer
import com.example.engine.multiplayer.LanChatMessage
import com.example.engine.multiplayer.LanMultiplayerSession
import com.example.engine.multiplayer.MultiplayerRole
import com.example.engine.player.Difficulty
import com.example.engine.player.GameMode
import com.example.engine.player.InputSnapshot
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerController
import com.example.engine.player.PlayerInventory
import com.example.engine.player.PlayerSkin
import com.example.engine.player.RaycastHit
import com.example.engine.player.VoxelRaycast
import com.example.engine.render.RemotePlayerRenderData
import com.example.engine.render.RenderSnapshot
import com.example.engine.render.VoxelRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.random.Random

sealed interface ActiveStation {
    data object HandCraft : ActiveStation
    data object Workbench : ActiveStation
    data class Furnace(val pos: BlockPosKey) : ActiveStation
    data class Chest(val pos: BlockPosKey) : ActiveStation
    data class NpcTalk(
        val creatureId: Int,
        val species: CreatureSpecies,
        val profession: NpcProfession
    ) : ActiveStation
}

data class HudState(
    val worldName: String = "",
    val gameMode: GameMode = GameMode.SURVIVAL,
    val difficulty: Difficulty = Difficulty.STANDARD,
    val health: Int = 20,
    val hunger: Int = 20,
    val isDead: Boolean = false,
    val playerHurtFlash: Boolean = false,
    val selectedHotbarSlot: Int = 0,
    val inventorySlots: List<ItemStack?> = List(PlayerInventory.TOTAL_SLOTS) { null },
    val playerX: Int = 0,
    val playerY: Int = 60,
    val playerZ: Int = 0,
    val biomeLabel: String = "Open Plains",
    val targetLabel: String? = null,
    val targetHint: String? = null,
    val primaryActionLabel: String = "PLACE",
    val breakProgress: Float = 0f,
    val isFlying: Boolean = false,
    val isThirdPerson: Boolean = false,
    val isInWater: Boolean = false,
    val timePhaseLabel: String = "Morning",
    val weatherLabel: String = "Clear",
    val lightningFlash: Float = 0f,
    val dimension: WorldDimension = WorldDimension.OVERLAND,
    val dimensionBanner: String? = null,
    val activeBoss: BossHudState? = null,
    val fps: Int = 60,
    val loadedChunkCount: Int = 0,
    val isLoadingInitialChunks: Boolean = true,
    val activeStation: ActiveStation? = null,
    val stationTickVersion: Int = 0,
    val multiplayerRole: MultiplayerRole = MultiplayerRole.OFFLINE,
    val lanPeerCount: Int = 0,
    val lanPeerNames: List<String> = emptyList(),
    val lanStatusBanner: String? = null,
    val lanChatMessages: List<LanChatMessage> = emptyList(),
    val isSameWifiReady: Boolean = false,
    val heldGunAmmoCount: Int? = null,
    val heldGunAmmoName: String? = null
)

class WorldEngine(
    val worldEntity: WorldEntity,
    private val chunkStorage: ChunkDeltaStorage,
    initialSettings: GameSettings,
    val lanSession: LanMultiplayerSession? = null,
    @Volatile var localPlayerName: String = "Explorer"
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dimensionLock = Any()
    private val chunks = ConcurrentHashMap<ChunkCoord, ChunkData>()
    private val pendingRemoteDeltas = ConcurrentHashMap<ChunkCoord, MutableMap<Int, Byte>>()
    private val dropRng = Random(worldEntity.seed xor 0x99A1B2C3L)

    val containers = ContainerManager()
    val creatureManager = CreatureManager(worldEntity.seed)
    val weatherEngine = WeatherEngine(worldEntity.seed)
    val audioEngine = ProceduralAudioEngine()

    @Volatile
    var currentDimension: WorldDimension = WorldDimension.OVERLAND
        private set

    @Volatile
    private var generator = WorldGenerator(worldEntity.seed, WorldDimension.OVERLAND)
    private val dimensionPoses = mutableMapOf<WorldDimension, SavedPlayerPose>()

    var gameMode: GameMode = GameMode.entries.firstOrNull { it.name == worldEntity.gameMode } ?: GameMode.SURVIVAL
        private set
    val difficulty: Difficulty = Difficulty.entries.firstOrNull { it.name == worldEntity.difficulty } ?: Difficulty.STANDARD

    val player = PlayerController(
        x = worldEntity.playerX,
        y = worldEntity.playerY,
        z = worldEntity.playerZ,
        yawRad = worldEntity.yawRad,
        pitchRad = worldEntity.pitchRad,
        health = worldEntity.health,
        hunger = worldEntity.hunger
    )
    val inventory = PlayerInventory.fromJson(worldEntity.inventoryJson, gameMode)

    @Volatile
    var settings: GameSettings = initialSettings

    @Volatile
    var isPaused: Boolean = false

    @Volatile
    var isDead: Boolean = false
        private set

    @Volatile
    private var selectedSlot: Int = worldEntity.selectedSlot.coerceIn(0, PlayerInventory.HOTBAR_SIZE - 1)

    @Volatile
    private var timeOfDay: Float = worldEntity.timeOfDay

    @Volatile
    private var measuredFps: Int = 60

    @Volatile
    private var inputSnapshot = InputSnapshot()

    @Volatile
    private var activeStation: ActiveStation? = null

    private var stationTickVersion = 0

    private val lookLock = Any()
    private var pendingLookYaw = 0f
    private var pendingLookPitch = 0f
    private var pendingUseOrPlace = false

    @Volatile
    private var gamepadLookYawRate = 0f
    @Volatile
    private var gamepadLookPitchRate = 0f

    private var currentTarget: RaycastHit? = null
    private var targetCreature: CreatureEntity? = null
    private var targetCreatureName: String? = null
    private var targetHint: String? = null
    private var breakingCoord: Triple<Int, Int, Int>? = null
    private var breakElapsed = 0f
    private var attackCooldown = 0f
    private var gunFireCooldown = 0f
    private var playerHurtTimer = 0f
    private var portalStepCooldown = 2.0f
    private var dimensionBanner: String? = null
    private var dimensionBannerTimer = 0f
    private var actionSwingTimer = 0f
    private var equipDipTimer = 0f

    private var hudSyncTimer = 0f
    private var workerJob: Job? = null

    private val _hudState = MutableStateFlow(
        HudState(
            worldName = worldEntity.name,
            gameMode = gameMode,
            difficulty = difficulty,
            health = player.health,
            hunger = player.hunger,
            selectedHotbarSlot = selectedSlot,
            inventorySlots = inventory.snapshot()
        )
    )
    val hudState: StateFlow<HudState> = _hudState.asStateFlow()

    val renderer = VoxelRenderer(
        onTickFrame = ::tickFrame,
        onFpsMeasured = { fps -> measuredFps = fps }
    )

    init {
        val savedDims = chunkStorage.loadDimensionState(worldEntity.worldId)
        currentDimension = savedDims.activeDimension
        dimensionPoses.putAll(savedDims.poses)
        generator = WorldGenerator(worldEntity.seed, currentDimension)
        savedDims.poses[currentDimension]?.let { pose ->
            player.x = pose.x
            player.y = pose.y
            player.z = pose.z
            player.yawRad = pose.yawRad
            player.pitchRad = pose.pitchRad
        }
        chunkStorage.loadContainers(worldEntity.worldId, currentDimension, containers)
        if (lanSession?.uiState?.value?.role == MultiplayerRole.CLIENT) {
            lanSession.attachClientBlockCallback(::applyRemoteBlockEdit)
        }
    }

    fun start() {
        if (workerJob != null) return
        audioEngine.masterVolume = settings.masterVolume
        audioEngine.musicVolume = settings.musicVolume
        audioEngine.dimension = currentDimension
        audioEngine.start()
        val spawnCx = ChunkData.worldToChunk(floor(player.x).toInt())
        val spawnCz = ChunkData.worldToChunk(floor(player.z).toInt())
        ensureChunkGeneratedSync(ChunkCoord(spawnCx, spawnCz))
        if (getBlockAt(floor(player.x).toInt(), floor(player.y).toInt(), floor(player.z).toInt()).isSolid) {
            player.y = generator.findSafeSpawnY(floor(player.x).toInt(), floor(player.z).toInt()).toFloat()
        }

        workerJob = scope.launch {
            while (isActive) {
                stepChunkStreaming()
                delay(28L)
            }
        }
    }

    fun stop() {
        workerJob?.cancel()
        workerJob = null
        audioEngine.stop()
        saveDirtyChunksSync()
        renderer.clearAllChunkMeshes()
        scope.cancel()
    }

    fun updateInput(snapshot: InputSnapshot) {
        inputSnapshot = snapshot
    }

    fun addLookDelta(rawDx: Float, rawDy: Float) {
        val sens = settings.lookSensitivity * 0.0042f
        val ySign = if (settings.invertY) -1f else 1f
        synchronized(lookLock) {
            pendingLookYaw += rawDx * sens
            pendingLookPitch += rawDy * sens * ySign
        }
    }

    fun setGamepadLookInput(yawNormalized: Float, pitchNormalized: Float) {
        gamepadLookYawRate = yawNormalized
        gamepadLookPitchRate = pitchNormalized
    }

    fun requestPlaceBlock() {
        pendingUseOrPlace = true
    }

    fun openHandCrafting() {
        activeStation = ActiveStation.HandCraft
        emitHudState()
    }

    fun closeStation() {
        activeStation = null
        emitHudState()
    }

    fun craftRecipe(recipe: CraftingRecipe): Boolean {
        val ok = RecipeDatabase.craft(recipe, inventory)
        if (ok) {
            audioEngine.play(SoundEffect.CRAFT_SUCCESS)
            emitHudState()
        }
        return ok
    }

    fun playCraftSuccessSound() {
        audioEngine.play(SoundEffect.CRAFT_SUCCESS)
    }

    fun executeTrade(offer: TraderOffer): Boolean {
        if (inventory.countItem(offer.costItemId) < offer.costCount) return false
        if (!inventory.removeItem(offer.costItemId, offer.costCount)) return false
        inventory.addItem(offer.rewardItemId, offer.rewardCount)
        audioEngine.play(SoundEffect.CRAFT_SUCCESS)
        stationTickVersion++
        emitHudState()
        return true
    }

    fun depositToChest(chestPos: BlockPosKey, playerSlot: Int) {
        val chest = containers.getOrCreateChest(chestPos)
        val stack = inventory.getSlot(playerSlot) ?: return
        var remaining = stack.count
        if (stack.maxStack > 1) {
            for (i in chest.slots.indices) {
                val c = chest.slots[i]
                if (c != null && c.itemId == stack.itemId && c.count < c.maxStack) {
                    val add = minOf(remaining, c.maxStack - c.count)
                    chest.slots[i] = c.copy(count = c.count + add)
                    remaining -= add
                    if (remaining == 0) break
                }
            }
        }
        if (remaining > 0) {
            for (i in chest.slots.indices) {
                if (chest.slots[i] == null) {
                    chest.slots[i] = stack.copy(count = remaining)
                    remaining = 0
                    break
                }
            }
        }
        inventory.setSlot(playerSlot, if (remaining > 0) stack.copy(count = remaining) else null)
        stationTickVersion++
        emitHudState()
    }

    fun withdrawFromChest(chestPos: BlockPosKey, chestSlot: Int) {
        val chest = containers.getOrCreateChest(chestPos)
        val stack = chest.slots.getOrNull(chestSlot) ?: return
        if (inventory.addItem(stack.itemId, stack.count, stack.durability)) {
            chest.slots[chestSlot] = null
            stationTickVersion++
            emitHudState()
        }
    }

    fun insertFurnaceInput(furnacePos: BlockPosKey, playerSlot: Int) {
        val f = containers.getOrCreateFurnace(furnacePos)
        val stack = inventory.getSlot(playerSlot) ?: return
        if (RecipeDatabase.findSmeltingRecipe(stack.itemId) == null) return
        val existing = f.input
        if (existing == null) {
            f.input = stack
            inventory.setSlot(playerSlot, null)
        } else if (existing.itemId == stack.itemId && existing.count < 64) {
            val add = minOf(stack.count, 64 - existing.count)
            f.input = existing.copy(count = existing.count + add)
            val rem = stack.count - add
            inventory.setSlot(playerSlot, if (rem > 0) stack.copy(count = rem) else null)
        }
        stationTickVersion++
        emitHudState()
    }

    fun insertFurnaceFuel(furnacePos: BlockPosKey, playerSlot: Int) {
        val f = containers.getOrCreateFurnace(furnacePos)
        val stack = inventory.getSlot(playerSlot) ?: return
        if (ItemType.fuelDurationFor(stack.itemId) <= 0f) return
        val existing = f.fuel
        if (existing == null) {
            f.fuel = stack
            inventory.setSlot(playerSlot, null)
        } else if (existing.itemId == stack.itemId && existing.count < 64) {
            val add = minOf(stack.count, 64 - existing.count)
            f.fuel = existing.copy(count = existing.count + add)
            val rem = stack.count - add
            inventory.setSlot(playerSlot, if (rem > 0) stack.copy(count = rem) else null)
        }
        stationTickVersion++
        emitHudState()
    }

    fun collectFurnaceOutput(furnacePos: BlockPosKey) {
        val f = containers.getOrCreateFurnace(furnacePos)
        val out = f.output ?: return
        if (inventory.addItem(out.itemId, out.count, out.durability)) {
            f.output = null
            stationTickVersion++
            emitHudState()
        }
    }

    fun selectHotbarSlot(slot: Int) {
        val clamped = slot.coerceIn(0, PlayerInventory.HOTBAR_SIZE - 1)
        if (clamped != selectedSlot) {
            selectedSlot = clamped
            equipDipTimer = 0.20f
        }
        emitHudState()
    }

    fun stepHotbarSlot(delta: Int) {
        val size = PlayerInventory.HOTBAR_SIZE
        val next = ((selectedSlot + delta) % size + size) % size
        selectHotbarSlot(next)
    }

    fun toggleCameraMode() {
        player.isThirdPerson = !player.isThirdPerson
        emitHudState()
    }

    fun toggleFlight() {
        if (gameMode == GameMode.CREATIVE) {
            player.isFlying = !player.isFlying
            if (player.isFlying) player.vy = 0f
            emitHudState()
        }
    }

    fun toggleGameMode() {
        gameMode = if (gameMode == GameMode.SURVIVAL) GameMode.CREATIVE else GameMode.SURVIVAL
        if (gameMode == GameMode.SURVIVAL) {
            player.isFlying = false
        } else {
            player.health = 20
            player.hunger = 20
            isDead = false
        }
        emitHudState()
    }

    fun swapInventorySlots(a: Int, b: Int) {
        inventory.swapSlots(a, b)
        emitHudState()
    }

    fun notifyInventoryMutated() {
        emitHudState()
    }

    fun clearInventorySlot(slot: Int) {
        inventory.setSlot(slot, null)
        emitHudState()
    }

    fun assignCreativeBlockToSlot(block: BlockType, slot: Int) {
        if (gameMode != GameMode.CREATIVE) return
        inventory.setSlot(slot, ItemStack(block.id.toInt(), 64))
        emitHudState()
    }

    fun assignCreativeItemToSlot(item: ItemType, slot: Int) {
        if (gameMode != GameMode.CREATIVE) return
        inventory.setSlot(slot, ItemStack(item.id, item.maxStack, item.maxDurability))
        emitHudState()
    }

    fun respawnPlayer() {
        val sx = 8
        val sz = 8
        val sy = generator.findSafeSpawnY(sx, sz).toFloat()
        player.x = sx + 0.5f
        player.y = sy
        player.z = sz + 0.5f
        player.vx = 0f
        player.vy = 0f
        player.vz = 0f
        player.health = 20
        player.hunger = 20
        isDead = false
        emitHudState()
    }

    fun saveDirtyChunksSync(): WorldEntity {
        synchronized(dimensionLock) {
            for ((coord, chunk) in chunks) {
                if (chunk.hasUnsavedChanges && chunk.hasDeltas()) {
                    chunkStorage.saveChunkDeltas(worldEntity.worldId, currentDimension, coord, chunk.snapshotDeltas())
                    chunk.hasUnsavedChanges = false
                }
            }
            chunkStorage.saveContainers(worldEntity.worldId, currentDimension, containers)
            dimensionPoses[currentDimension] = SavedPlayerPose(
                x = player.x,
                y = player.y,
                z = player.z,
                yawRad = player.yawRad,
                pitchRad = player.pitchRad
            )
            chunkStorage.saveDimensionState(
                worldEntity.worldId,
                SavedDimensionState(currentDimension, dimensionPoses.toMap())
            )
        }
        return worldEntity.copy(
            gameMode = gameMode.name,
            difficulty = difficulty.name,
            playerX = player.x,
            playerY = player.y,
            playerZ = player.z,
            yawRad = player.yawRad,
            pitchRad = player.pitchRad,
            timeOfDay = timeOfDay,
            health = player.health,
            hunger = player.hunger,
            selectedSlot = selectedSlot,
            inventoryJson = inventory.toJson()
        )
    }

    fun targetDimensionForPortal(block: BlockType): WorldDimension? = when (block) {
        BlockType.ASHEN_PORTAL -> WorldDimension.ASHEN_DEPTHS
        BlockType.VOID_PORTAL -> WorldDimension.VOID_EXPANSE
        BlockType.DROWNED_PORTAL -> WorldDimension.DROWNED_KINGDOM
        BlockType.RETURN_PORTAL -> WorldDimension.OVERLAND
        else -> null
    }

    fun bossSpeciesForAltar(block: BlockType): CreatureSpecies? = when (block) {
        BlockType.ELDER_ALTAR -> CreatureSpecies.ELDERROOT
        BlockType.CINDER_ALTAR -> CreatureSpecies.CINDER_TITAN
        BlockType.TIDE_ALTAR -> CreatureSpecies.TIDE_SOVEREIGN
        BlockType.VOID_ALTAR -> CreatureSpecies.VOIDWING
        else -> null
    }

    private fun summonBossFromAltar(bx: Int, by: Int, bz: Int, altarBlock: BlockType): Boolean {
        val species = bossSpeciesForAltar(altarBlock) ?: return false
        val pedestal = when (altarBlock) {
            BlockType.ELDER_ALTAR -> BlockType.ANCIENT_STONE
            BlockType.CINDER_ALTAR -> BlockType.SLATE_TILES
            BlockType.TIDE_ALTAR -> BlockType.TIDE_BRICK
            BlockType.VOID_ALTAR -> BlockType.VOID_STONE
            else -> BlockType.ANCIENT_STONE
        }
        setBlockAt(bx, by, bz, pedestal)
        val spawnY = (by + 1.5f).coerceAtMost((ChunkData.CHUNK_HEIGHT - 6).toFloat())
        val dx = player.x - (bx + 0.5f)
        val dz = player.z - (bz + 0.5f)
        val yawToPlayer = kotlin.math.atan2(dx, -dz)
        creatureManager.summonBoss(
            species = species,
            x = bx + 0.5f,
            y = spawnY,
            z = bz + 0.5f,
            yawRad = yawToPlayer
        )
        audioEngine.play(SoundEffect.BOSS_ROAR)
        weatherEngine.emitBurst(bx + 0.5f, spawnY + 1.0f, bz + 0.5f, 0.96f, 0.45f, 0.25f, count = 22, speed = 4.8f, size = 0.18f, gravity = 6f)
        dimensionBanner = "Awakened ${species.displayName}!"
        dimensionBannerTimer = 3.6f
        emitHudState()
        return true
    }

    fun warpToDimension(targetDimension: WorldDimension) {
        if (targetDimension == currentDimension) return
        synchronized(dimensionLock) {
            for ((coord, chunk) in chunks) {
                if (chunk.hasUnsavedChanges && chunk.hasDeltas()) {
                    chunkStorage.saveChunkDeltas(worldEntity.worldId, currentDimension, coord, chunk.snapshotDeltas())
                    chunk.hasUnsavedChanges = false
                }
            }
            chunkStorage.saveContainers(worldEntity.worldId, currentDimension, containers)
            dimensionPoses[currentDimension] = SavedPlayerPose(
                x = player.x,
                y = player.y,
                z = player.z,
                yawRad = player.yawRad,
                pitchRad = player.pitchRad
            )

            renderer.clearAllChunkMeshes()
            chunks.clear()
            containers.chests.clear()
            containers.furnaces.clear()
            creatureManager.clear()
            breakingCoord = null
            breakElapsed = 0f
            currentTarget = null
            targetCreature = null
            activeStation = null

            currentDimension = targetDimension
            generator = WorldGenerator(worldEntity.seed, targetDimension)
            chunkStorage.loadContainers(worldEntity.worldId, targetDimension, containers)

            val restoredPose = dimensionPoses[targetDimension]
            if (restoredPose != null) {
                player.x = restoredPose.x
                player.y = restoredPose.y
                player.z = restoredPose.z
                player.yawRad = restoredPose.yawRad
                player.pitchRad = restoredPose.pitchRad
            } else {
                val safeY = generator.findSafeSpawnY(8, 8).toFloat()
                player.x = 8.5f
                player.y = safeY
                player.z = 8.5f
                player.yawRad = 1.5708f
                player.pitchRad = -0.1f
            }
            player.vx = 0f
            player.vy = 0f
            player.vz = 0f

            val spawnCx = ChunkData.worldToChunk(floor(player.x).toInt())
            val spawnCz = ChunkData.worldToChunk(floor(player.z).toInt())
            ensureChunkGeneratedSync(ChunkCoord(spawnCx, spawnCz))
            if (getBlockAt(floor(player.x).toInt(), floor(player.y).toInt(), floor(player.z).toInt()).isSolid) {
                player.y = generator.findSafeSpawnY(floor(player.x).toInt(), floor(player.z).toInt()).toFloat()
            }

            portalStepCooldown = 3.5f
            audioEngine.play(SoundEffect.PORTAL_WARP)
            dimensionBanner = "Entered ${targetDimension.displayName}"
            dimensionBannerTimer = 3.2f
            dimensionPoses[targetDimension] = SavedPlayerPose(player.x, player.y, player.z, player.yawRad, player.pitchRad)
            chunkStorage.saveDimensionState(
                worldEntity.worldId,
                SavedDimensionState(currentDimension, dimensionPoses.toMap())
            )
            emitHudState()
        }
    }

    fun getBlockAt(wx: Int, wy: Int, wz: Int): BlockType {
        if (wy < 0) return BlockType.BEDROCK
        if (wy >= ChunkData.CHUNK_HEIGHT) return BlockType.AIR
        val coord = ChunkCoord(ChunkData.worldToChunk(wx), ChunkData.worldToChunk(wz))
        val chunk = chunks[coord] ?: return BlockType.AIR
        if (!chunk.isGenerated) return BlockType.AIR
        val lx = ChunkData.worldToLocal(wx)
        val lz = ChunkData.worldToLocal(wz)
        return BlockType.fromId(chunk.getBlock(lx, wy, lz))
    }

    fun setBlockAt(wx: Int, wy: Int, wz: Int, block: BlockType, broadcastToLan: Boolean = true) {
        if (wy !in 1 until ChunkData.CHUNK_HEIGHT) return
        val cx = ChunkData.worldToChunk(wx)
        val cz = ChunkData.worldToChunk(wz)
        val coord = ChunkCoord(cx, cz)
        val lx = ChunkData.worldToLocal(wx)
        val lz = ChunkData.worldToLocal(wz)
        val chunk = chunks[coord]
        if (chunk != null) {
            chunk.setModifiedBlock(lx, wy, lz, block.id)
            if (lx == 0) chunks[ChunkCoord(cx - 1, cz)]?.isMeshDirty = true
            if (lx == ChunkData.CHUNK_SIZE - 1) chunks[ChunkCoord(cx + 1, cz)]?.isMeshDirty = true
            if (lz == 0) chunks[ChunkCoord(cx, cz - 1)]?.isMeshDirty = true
            if (lz == ChunkData.CHUNK_SIZE - 1) chunks[ChunkCoord(cx, cz + 1)]?.isMeshDirty = true
        } else {
            val map = pendingRemoteDeltas.computeIfAbsent(coord) { ConcurrentHashMap() }
            map[ChunkData.index(lx, wy, lz)] = block.id
        }
        if (broadcastToLan) {
            lanSession?.sendLocalBlockEdit(wx, wy, wz, block.id)
        }
    }

    fun applyRemoteBlockEdit(wx: Int, wy: Int, wz: Int, blockId: Byte) {
        setBlockAt(wx, wy, wz, BlockType.fromId(blockId), broadcastToLan = false)
    }

    fun exportAllModifiedDeltas(): Map<ChunkCoord, Map<Int, Byte>> {
        val result = HashMap<ChunkCoord, MutableMap<Int, Byte>>()
        synchronized(dimensionLock) {
            for ((coord, deltaMap) in pendingRemoteDeltas) {
                result.getOrPut(coord) { HashMap() }.putAll(deltaMap)
            }
            for ((coord, chunk) in chunks) {
                if (chunk.hasDeltas()) {
                    result.getOrPut(coord) { HashMap() }.putAll(chunk.snapshotDeltas())
                }
            }
        }
        return result
    }

    fun importInitialDeltas(deltas: Map<ChunkCoord, Map<Int, Byte>>) {
        if (deltas.isEmpty()) return
        synchronized(dimensionLock) {
            for ((coord, blockMap) in deltas) {
                val loaded = chunks[coord]
                if (loaded != null && loaded.isGenerated) {
                    loaded.applyLoadedDeltas(blockMap)
                    chunks[ChunkCoord(coord.cx - 1, coord.cz)]?.isMeshDirty = true
                    chunks[ChunkCoord(coord.cx + 1, coord.cz)]?.isMeshDirty = true
                    chunks[ChunkCoord(coord.cx, coord.cz - 1)]?.isMeshDirty = true
                    chunks[ChunkCoord(coord.cx, coord.cz + 1)]?.isMeshDirty = true
                } else {
                    val pending = pendingRemoteDeltas.computeIfAbsent(coord) { ConcurrentHashMap() }
                    pending.putAll(blockMap)
                }
            }
        }
    }

    private fun tickFrame(dt: Float): RenderSnapshot {
        val currentSettings = settings
        audioEngine.masterVolume = currentSettings.masterVolume
        audioEngine.musicVolume = currentSettings.musicVolume
        audioEngine.isPaused = isPaused || isDead
        audioEngine.dimension = currentDimension
        audioEngine.isInWater = player.isInWater

        if (!isPaused && !isDead) {
            val dYaw: Float
            val dPitch: Float
            synchronized(lookLock) {
                dYaw = pendingLookYaw
                dPitch = pendingLookPitch
                pendingLookYaw = 0f
                pendingLookPitch = 0f
            }
            val padSpeed = currentSettings.gamepadSensitivity * 2.5f
            val ySign = if (currentSettings.invertY) -1f else 1f
            val padYaw = gamepadLookYawRate * padSpeed * dt
            val padPitch = gamepadLookPitchRate * padSpeed * ySign * dt
            if (dYaw != 0f || dPitch != 0f || padYaw != 0f || padPitch != 0f) {
                player.addLookDelta(dYaw + padYaw, dPitch + padPitch)
            }

            timeOfDay = (timeOfDay + dt / 720f) % 1f
            if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
            if (gunFireCooldown > 0f) gunFireCooldown = (gunFireCooldown - dt).coerceAtLeast(0f)
            if (playerHurtTimer > 0f) playerHurtTimer = (playerHurtTimer - dt).coerceAtLeast(0f)
            if (portalStepCooldown > 0f) portalStepCooldown = (portalStepCooldown - dt).coerceAtLeast(0f)
            if (actionSwingTimer > 0f) actionSwingTimer = (actionSwingTimer - dt).coerceAtLeast(0f)
            if (equipDipTimer > 0f) equipDipTimer = (equipDipTimer - dt).coerceAtLeast(0f)
            if (dimensionBannerTimer > 0f) {
                dimensionBannerTimer = (dimensionBannerTimer - dt).coerceAtLeast(0f)
                if (dimensionBannerTimer <= 0f) dimensionBanner = null
            }

            // Tick furnaces & wildlife / NPCs / hostiles
            if (containers.tickAllFurnaces(dt)) {
                stationTickVersion++
            }
            val maxCreatures = when (currentSettings.graphicsPreset) {
                GraphicsPreset.LOW -> 12
                GraphicsPreset.MEDIUM -> 18
                GraphicsPreset.HIGH -> 24
            }
            val isNightTime = timeOfDay < 0.21f || timeOfDay > 0.83f
            val dimSnapshot = currentDimension
            val genSnapshot = generator
            val pxInt = floor(player.x).toInt()
            val pzInt = floor(player.z).toInt()
            val playerBiome = genSnapshot.sampleBiome(pxInt, pzInt, genSnapshot.sampleHeight(pxInt, pzInt))
            weatherEngine.update(
                dt = dt,
                enabled = currentSettings.weatherEnabled,
                dimension = dimSnapshot,
                biome = playerBiome,
                onLightningStrike = { audioEngine.play(SoundEffect.THUNDER, volumeScale = 0.85f) }
            )
            audioEngine.rainIntensity = if (
                weatherEngine.currentWeather == WeatherType.RAIN ||
                weatherEngine.currentWeather == WeatherType.STORM
            ) {
                weatherEngine.intensity
            } else 0f

            creatureManager.update(
                dt = dt,
                playerX = player.x,
                playerY = player.y,
                playerZ = player.z,
                isNight = isNightTime,
                difficulty = difficulty,
                isSurvival = gameMode == GameMode.SURVIVAL,
                maxCreatures = maxCreatures,
                dimension = dimSnapshot,
                biomeAt = { wx, wz -> genSnapshot.sampleBiome(wx, wz, genSnapshot.sampleHeight(wx, wz)) },
                nearestVillage = { wx, wz -> StructureGenerator.findNearestVillage(wx, wz, genSnapshot) },
                getBlock = ::getBlockAt,
                onPlayerAttacked = { dmg, kx, kz, _ ->
                    if (gameMode == GameMode.SURVIVAL && !isDead) {
                        player.health = (player.health - dmg).coerceAtLeast(0)
                        player.vx = kx * 5.2f
                        player.vz = kz * 5.2f
                        player.vy = 3.8f
                        playerHurtTimer = 0.28f
                        audioEngine.play(SoundEffect.PLAYER_HURT)
                        if (player.health <= 0) {
                            isDead = true
                        }
                        emitHudState()
                    }
                },
                onBossEvent = { msg ->
                    dimensionBanner = msg
                    dimensionBannerTimer = 2.6f
                    audioEngine.play(SoundEffect.BOSS_ROAR, volumeScale = 0.72f)
                }
            )
            audioEngine.isBossActive = creatureManager.activeBossNear(player.x, player.y, player.z) != null

            val prevHealth = player.health
            val input = inputSnapshot
            player.stepPhysics(
                dt = dt,
                input = input,
                mode = gameMode,
                difficulty = difficulty,
                getBlock = ::getBlockAt,
                onRespawn = {
                    if (gameMode == GameMode.SURVIVAL) {
                        isDead = true
                        emitHudState()
                    } else {
                        respawnPlayer()
                    }
                }
            )
            if (player.health < prevHealth && !isDead) {
                playerHurtTimer = 0.24f
                audioEngine.play(SoundEffect.PLAYER_HURT)
            }
            if (player.consumeFootstep()) {
                val underBlock = getBlockAt(pxInt, floor(player.y - 0.1f).toInt(), pzInt)
                val stepSfx = when {
                    player.isInWater -> SoundEffect.WATER_SPLASH
                    underBlock == BlockType.STONE || underBlock == BlockType.COBBLESTONE ||
                        underBlock == BlockType.STONE_BRICKS || underBlock == BlockType.BASALT ||
                        underBlock == BlockType.VOID_STONE || underBlock == BlockType.SLATE_TILES -> SoundEffect.FOOTSTEP_STONE
                    else -> SoundEffect.FOOTSTEP_SOFT
                }
                audioEngine.play(stepSfx, volumeScale = 0.55f)
            }

            // Step-onto-gateway automatic portal travel
            if (portalStepCooldown <= 0f) {
                val pbx = floor(player.x).toInt()
                val pby = floor(player.y).toInt()
                val pbz = floor(player.z).toInt()
                val portalUnder = getBlockAt(pbx, pby - 1, pbz)
                val portalDest = targetDimensionForPortal(portalUnder)
                if (portalDest != null && portalDest != currentDimension) {
                    warpToDimension(portalDest)
                }
            }

            val eyeY = player.eyeY(input.sneakHeld)
            val (lx, ly, lz) = player.lookDirection()

            // Check creature target before block target
            val hitCreature = creatureManager.raycastCreature(player.x, eyeY, player.z, lx, ly, lz, 4.4f)
            targetCreature = hitCreature
            targetCreatureName = hitCreature?.species?.displayName

            val hit = VoxelRaycast.cast(
                originX = player.x,
                originY = eyeY,
                originZ = player.z,
                dirX = lx,
                dirY = ly,
                dirZ = lz,
                maxDistance = 5.5f,
                getBlock = ::getBlockAt
            )
            currentTarget = hit

            val heldStack = inventory.getSlot(selectedSlot)
            val heldItem = heldStack?.itemType
            val heldPickTier = if (heldItem?.toolPreference == ToolPreference.PICKAXE) heldItem.toolTier else 0
            val portalTarget = hit?.let { targetDimensionForPortal(it.blockType) }
            val altarTarget = hit?.let { bossSpeciesForAltar(it.blockType) }

            targetHint = if (hitCreature != null) {
                when (hitCreature.species.disposition) {
                    CreatureDisposition.NPC -> if (hitCreature.species == CreatureSpecies.TRADER) "Tap TRADE to barter" else "Tap TALK to speak"
                    CreatureDisposition.HOSTILE -> "Tap/Hold BREAK to defend"
                    CreatureDisposition.NEUTRAL -> if (hitCreature.isProvoked) "Provoked! Defend yourself" else "Wild animal — fights back if struck"
                    CreatureDisposition.FRIENDLY -> "Tap/Hold BREAK to hunt"
                }
            } else if (altarTarget != null) {
                "Tap SUMMON to awaken ${altarTarget.displayName}"
            } else if (portalTarget != null) {
                "Tap ENTER to travel to ${portalTarget.displayName}"
            } else if (hit != null && hit.blockType.isInteractiveStation) {
                "Tap OPEN to use ${hit.blockType.displayName}"
            } else if (hit != null && gameMode == GameMode.SURVIVAL && hit.blockType.minPickaxeTier > heldPickTier) {
                if (hit.blockType.minPickaxeTier >= 3) "Needs Ironstone or Cinder Pick"
                else if (hit.blockType.minPickaxeTier >= 2) "Needs Stone or Copper Pick"
                else "Needs Timber Pickaxe"
            } else null

            // Attacking creature OR breaking block
            if (input.isBreaking) {
                if (hitCreature != null) {
                    breakingCoord = null
                    breakElapsed = 0f
                    if (attackCooldown <= 0f) {
                        attackCooldown = 0.42f
                        actionSwingTimer = 0.22f
                        val dmg = heldItem?.attackDamage ?: 2
                        val wasBoss = hitCreature.species.isBoss
                        val bossName = hitCreature.species.displayName
                        audioEngine.play(SoundEffect.ATTACK_HIT)
                        if (hitCreature.species.disposition == com.example.engine.creature.CreatureDisposition.NEUTRAL && !hitCreature.isProvoked) {
                            audioEngine.play(SoundEffect.ANIMAL_GROWL, volumeScale = 0.7f)
                        } else if (hitCreature.species == com.example.engine.creature.CreatureSpecies.MEADOWBIRD ||
                            hitCreature.species == com.example.engine.creature.CreatureSpecies.JUNGLE_PARROT ||
                            hitCreature.species == com.example.engine.creature.CreatureSpecies.SWAMP_FROG
                        ) {
                            audioEngine.play(SoundEffect.ANIMAL_CHIRP, volumeScale = 0.7f)
                        }
                        weatherEngine.emitBurst(
                            cx = hitCreature.x,
                            cy = hitCreature.y + hitCreature.species.height * 0.55f,
                            cz = hitCreature.z,
                            r = 0.96f, g = 0.36f, b = 0.28f,
                            count = 10,
                            speed = 3.8f,
                            size = 0.13f,
                            gravity = 10f
                        )
                        val drops = creatureManager.damageCreature(hitCreature, dmg, player.x, player.z)
                        for (drop in drops) {
                            inventory.addItem(drop.itemId, drop.count)
                        }
                        if (wasBoss && drops.isNotEmpty()) {
                            dimensionBanner = "Defeated $bossName! Relic Claimed"
                            dimensionBannerTimer = 4.2f
                            audioEngine.play(SoundEffect.CRAFT_SUCCESS)
                        }
                        if (gameMode == GameMode.SURVIVAL && heldItem != null && heldItem.maxDurability > 0) {
                            inventory.damageToolInSlot(selectedSlot)
                        }
                        emitHudState()
                    }
                } else if (hit != null && hit.blockType.isBreakable) {
                    val targetCoord = Triple(hit.blockX, hit.blockY, hit.blockZ)
                    if (breakingCoord != targetCoord) {
                        breakingCoord = targetCoord
                        breakElapsed = 0f
                    }

                    val speedMult = if (heldItem != null && heldItem.toolPreference == hit.blockType.preferredTool) {
                        heldItem.mineSpeedMultiplier
                    } else 1f
                    val tierPenalty = if (gameMode == GameMode.SURVIVAL && hit.blockType.minPickaxeTier > heldPickTier) 2.5f else 1f
                    val breakDuration = if (gameMode == GameMode.CREATIVE) {
                        0.14f
                    } else {
                        (hit.blockType.hardness / speedMult) * tierPenalty
                    }

                    breakElapsed += dt
                    if (breakElapsed >= breakDuration) {
                        val brokenType = hit.blockType
                        val canHarvest = gameMode == GameMode.CREATIVE || brokenType.minPickaxeTier <= heldPickTier

                        // Drop container contents if breaking a Furnace or Chest
                        if (brokenType == BlockType.FURNACE || brokenType == BlockType.STORAGE_CHEST) {
                            val droppedItems = containers.removeContainerAt(
                                BlockPosKey(hit.blockX, hit.blockY, hit.blockZ)
                            )
                            for (st in droppedItems) {
                                inventory.addItem(st.itemId, st.count, st.durability)
                            }
                        }

                        setBlockAt(hit.blockX, hit.blockY, hit.blockZ, BlockType.AIR)
                        audioEngine.play(SoundEffect.BLOCK_BREAK)
                        weatherEngine.emitBlockBreak(hit.blockX, hit.blockY, hit.blockZ, brokenType)

                        if (gameMode == GameMode.SURVIVAL && canHarvest && brokenType.dropItemId > 0) {
                            val count = if (brokenType == BlockType.BERRY_BUSH) dropRng.nextInt(1, 3) else 1
                            inventory.addItem(brokenType.dropItemId, count)
                            if (brokenType == BlockType.OAK_LEAVES && dropRng.nextInt(8) == 0) {
                                inventory.addItem(ItemType.APPLE.id, 1)
                            }
                        }

                        if (gameMode == GameMode.SURVIVAL && heldItem != null && heldItem.maxDurability > 0) {
                            inventory.damageToolInSlot(selectedSlot)
                        }

                        breakingCoord = null
                        breakElapsed = 0f
                        emitHudState()
                    }
                }
            } else {
                breakingCoord = null
                breakElapsed = 0f
            }

            // Primary Use / Talk to NPC / Summon Boss / Enter Gateway / Open Station / Fire Gun / Eat Food / Place Block
            val heldGunStats = GunCatalog.statsFor(heldItem)
            val triggerAutoFire = heldGunStats != null && heldGunStats.isAutomatic && input.isFiring
            if (pendingUseOrPlace || triggerAutoFire) {
                val hadExplicitTap = pendingUseOrPlace
                pendingUseOrPlace = false
                val portalDest = hit?.let { targetDimensionForPortal(it.blockType) }
                val hitInteractive = hitCreature?.species?.disposition == CreatureDisposition.NPC ||
                    (hit != null && hit.blockType.isBossAltar && !input.sneakHeld) ||
                    (portalDest != null && !input.sneakHeld && portalDest != currentDimension) ||
                    (hit != null && hit.blockType.isInteractiveStation && !input.sneakHeld)

                if (hadExplicitTap && hitCreature != null && hitCreature.species.disposition == CreatureDisposition.NPC) {
                    activeStation = ActiveStation.NpcTalk(
                        creatureId = hitCreature.id,
                        species = hitCreature.species,
                        profession = hitCreature.profession
                    )
                    emitHudState()
                } else if (hadExplicitTap && hit != null && hit.blockType.isBossAltar && !input.sneakHeld) {
                    summonBossFromAltar(hit.blockX, hit.blockY, hit.blockZ, hit.blockType)
                } else if (hadExplicitTap && portalDest != null && !input.sneakHeld && portalDest != currentDimension) {
                    warpToDimension(portalDest)
                } else if (hadExplicitTap && hit != null && hit.blockType.isInteractiveStation && !input.sneakHeld) {
                    val pos = BlockPosKey(hit.blockX, hit.blockY, hit.blockZ)
                    activeStation = when (hit.blockType) {
                        BlockType.CRAFTING_WORKBENCH -> ActiveStation.Workbench
                        BlockType.FURNACE -> {
                            containers.getOrCreateFurnace(pos)
                            ActiveStation.Furnace(pos)
                        }
                        BlockType.STORAGE_CHEST -> {
                            containers.getOrCreateChest(pos)
                            ActiveStation.Chest(pos)
                        }
                        else -> null
                    }
                    emitHudState()
                } else if (heldGunStats != null && (!hitInteractive || triggerAutoFire)) {
                    if (gunFireCooldown <= 0f) {
                        fireHeldGun(heldGunStats, eyeY, lx, ly, lz)
                    }
                } else if (hadExplicitTap && heldStack != null && heldStack.isFood && gameMode == GameMode.SURVIVAL && (player.hunger < 20 || player.health < 20)) {
                    val eaten = inventory.consumeFoodFromSlot(selectedSlot)
                    if (eaten != null) {
                        player.hunger = (player.hunger + eaten.hungerRestore).coerceAtMost(20)
                        player.health = (player.health + eaten.healthRestore).coerceAtMost(20)
                        actionSwingTimer = 0.22f
                        audioEngine.play(SoundEffect.EAT_FOOD)
                        emitHudState()
                    }
                } else if (hadExplicitTap && hit != null) {
                    val px = hit.blockX + hit.normalX
                    val py = hit.blockY + hit.normalY
                    val pz = hit.blockZ + hit.normalZ
                    if (py in 1 until ChunkData.CHUNK_HEIGHT && !player.intersectsBlock(px, py, pz)) {
                        val existing = getBlockAt(px, py, pz)
                        if (existing == BlockType.AIR || existing.isLiquid) {
                            val placedBlock = inventory.consumeFromSlot(selectedSlot, gameMode == GameMode.CREATIVE)
                            if (placedBlock != null) {
                                setBlockAt(px, py, pz, placedBlock)
                                actionSwingTimer = 0.22f
                                audioEngine.play(SoundEffect.BLOCK_PLACE)
                                if (placedBlock == BlockType.FURNACE) {
                                    containers.getOrCreateFurnace(BlockPosKey(px, py, pz))
                                } else if (placedBlock == BlockType.STORAGE_CHEST) {
                                    containers.getOrCreateChest(BlockPosKey(px, py, pz))
                                }
                                emitHudState()
                            }
                        }
                    }
                }
            }
        }

        val input = inputSnapshot
        val (camX, camY, camZ) = player.computeCameraPosition(input.sneakHeld, ::getBlockAt)
        val hit = currentTarget
        val breakProg = if (hit != null && breakingCoord != null) {
            val heldItem = inventory.getSlot(selectedSlot)?.itemType
            val heldPickTier = if (heldItem?.toolPreference == ToolPreference.PICKAXE) heldItem.toolTier else 0
            val speedMult = if (heldItem != null && heldItem.toolPreference == hit.blockType.preferredTool) {
                heldItem.mineSpeedMultiplier
            } else 1f
            val tierPenalty = if (gameMode == GameMode.SURVIVAL && hit.blockType.minPickaxeTier > heldPickTier) 2.5f else 1f
            val dur = if (gameMode == GameMode.CREATIVE) 0.14f else ((hit.blockType.hardness / speedMult) * tierPenalty).coerceAtLeast(0.1f)
            (breakElapsed / dur).coerceIn(0f, 1f)
        } else 0f

        hudSyncTimer += dt
        if (hudSyncTimer >= 0.12f) {
            hudSyncTimer = 0f
            emitHudState(breakProg)
        }

        val heldItemId = inventory.getSlot(selectedSlot)?.itemId ?: 0
        val skin = PlayerSkin.fromId(currentSettings.selectedSkinId)

        lanSession?.sendLocalPose(
            playerName = localPlayerName,
            skinId = skin.id,
            dimension = currentDimension,
            x = player.x,
            y = player.y,
            z = player.z,
            yawRad = player.yawRad,
            walkPhase = player.walkPhase,
            heldItemId = heldItemId,
            isBreaking = input.isBreaking,
            isSneaking = player.isSneaking,
            isSprinting = player.isSprinting
        )

        val peerRenderList = lanSession
            ?.snapshotPeersInDimension(currentDimension)
            ?.map { peer ->
                RemotePlayerRenderData(
                    playerId = peer.playerId,
                    name = peer.name,
                    skin = PlayerSkin.fromId(peer.skinId),
                    x = peer.x,
                    y = peer.y,
                    z = peer.z,
                    yawRad = peer.yawRad,
                    walkPhase = peer.walkPhase,
                    heldItemId = peer.heldItemId,
                    isBreaking = peer.isBreaking,
                    isSneaking = peer.isSneaking,
                    isSprinting = peer.isSprinting
                )
            }
            ?: emptyList()

        return RenderSnapshot(
            cameraX = camX,
            cameraY = camY,
            cameraZ = camZ,
            yawRad = player.yawRad,
            pitchRad = player.pitchRad,
            fovDegrees = (currentSettings.fovDegrees + player.dynamicFovOffset).coerceIn(52f, 108f),
            timeOfDay = timeOfDay,
            renderDistanceChunks = currentSettings.renderDistanceChunks,
            targetFps = currentSettings.targetFps,
            isThirdPerson = player.isThirdPerson,
            playerX = player.x,
            playerY = player.y,
            playerZ = player.z,
            playerYawRad = player.yawRad,
            walkPhase = player.walkPhase,
            playerSkin = skin,
            heldItemId = heldItemId,
            isBreaking = input.isBreaking,
            isSneaking = player.isSneaking,
            isSprinting = player.isSprinting,
            isInWater = player.isInWater,
            isFlying = player.isFlying,
            actionSwingProgress = if (actionSwingTimer > 0f) 1f - (actionSwingTimer / 0.22f) else 0f,
            equipDipProgress = if (equipDipTimer > 0f) 1f - (equipDipTimer / 0.20f) else 0f,
            hasTargetBlock = hit != null && targetCreatureName == null,
            targetX = hit?.blockX ?: 0,
            targetY = hit?.blockY ?: 0,
            targetZ = hit?.blockZ ?: 0,
            breakProgress = breakProg,
            dimension = currentDimension,
            weatherType = weatherEngine.currentWeather,
            weatherIntensity = weatherEngine.intensity,
            lightningFlash = weatherEngine.lightningFlash,
            particles = weatherEngine.snapshotParticles(),
            creatures = creatureManager.snapshotForRender(),
            remotePlayers = peerRenderList
        )
    }

    private fun emitHudState(breakProgressOverride: Float = 0f) {
        val timeLabel = when (currentDimension) {
            WorldDimension.OVERLAND -> when {
                timeOfDay < 0.2f || timeOfDay > 0.84f -> "Night"
                timeOfDay < 0.32f -> "Dawn"
                timeOfDay < 0.68f -> "Day"
                else -> "Dusk"
            }
            WorldDimension.ASHEN_DEPTHS -> "Ember Glow"
            WorldDimension.VOID_EXPANSE -> "Eternal Starlight"
            WorldDimension.DROWNED_KINGDOM -> "Abyssal Tide"
        }
        val hit = currentTarget
        val heldStack = inventory.getSlot(selectedSlot)
        val heldGunStats = GunCatalog.statsFor(heldStack?.itemType)
        val cTarget = targetCreature
        val primaryLabel = when {
            cTarget?.species == CreatureSpecies.TRADER -> "TRADE"
            cTarget?.species == CreatureSpecies.VILLAGER -> "TALK"
            hit != null && hit.blockType.isBossAltar -> "SUMMON"
            hit != null && hit.blockType.isPortalBlock -> "ENTER"
            hit != null && hit.blockType.isInteractiveStation -> "OPEN"
            heldGunStats != null -> "FIRE"
            heldStack?.isFood == true && gameMode == GameMode.SURVIVAL -> "EAT"
            else -> "PLACE"
        }

        val ammoCount = heldGunStats?.let { stats ->
            if (gameMode == GameMode.CREATIVE) 999 else inventory.countItem(stats.ammoItemId)
        }
        val ammoName = heldGunStats?.let { ItemType.displayNameFor(it.ammoItemId) }

        val pxInt = floor(player.x).toInt()
        val pzInt = floor(player.z).toInt()
        val lanUi = lanSession?.uiState?.value

        _hudState.value = HudState(
            worldName = worldEntity.name,
            gameMode = gameMode,
            difficulty = difficulty,
            health = player.health,
            hunger = player.hunger,
            isDead = isDead,
            playerHurtFlash = playerHurtTimer > 0f,
            selectedHotbarSlot = selectedSlot,
            inventorySlots = inventory.snapshot(),
            playerX = pxInt,
            playerY = floor(player.y).toInt(),
            playerZ = pzInt,
            biomeLabel = generator.biomeLabelAt(pxInt, pzInt),
            targetLabel = targetCreatureName ?: hit?.blockType?.displayName,
            targetHint = targetHint,
            primaryActionLabel = primaryLabel,
            breakProgress = breakProgressOverride,
            isFlying = player.isFlying,
            isThirdPerson = player.isThirdPerson,
            isInWater = player.isInWater,
            timePhaseLabel = timeLabel,
            weatherLabel = weatherEngine.currentWeather.label,
            lightningFlash = weatherEngine.lightningFlash,
            dimension = currentDimension,
            dimensionBanner = dimensionBanner,
            activeBoss = creatureManager.activeBossNear(player.x, player.y, player.z),
            fps = measuredFps,
            loadedChunkCount = chunks.size,
            isLoadingInitialChunks = chunks.size < 9,
            activeStation = activeStation,
            stationTickVersion = stationTickVersion,
            multiplayerRole = lanUi?.role ?: MultiplayerRole.OFFLINE,
            lanPeerCount = lanUi?.connectedPeers?.size ?: 0,
            lanPeerNames = lanUi?.connectedPeers?.map { it.name } ?: emptyList(),
            lanStatusBanner = lanUi?.statusBanner,
            lanChatMessages = lanUi?.chatMessages ?: emptyList(),
            isSameWifiReady = lanUi?.wifiStatus?.isConnectedToWifi == true,
            heldGunAmmoCount = ammoCount,
            heldGunAmmoName = ammoName
        )
    }

    /**
     * Fires [stats] from player eye position along ([lx], [ly], [lz]), consuming 1 ammo in Survival
     * and returning total damage inflicted across direct & explosive AoE hits.
     */
    fun fireHeldGun(
        stats: GunStats,
        eyeY: Float,
        lx: Float,
        ly: Float,
        lz: Float
    ): Int {
        if (gameMode == GameMode.SURVIVAL) {
            if (inventory.countItem(stats.ammoItemId) < 1) {
                gunFireCooldown = 0.25f
                audioEngine.play(SoundEffect.FOOTSTEP_STONE, volumeScale = 0.4f)
                dimensionBanner = "Out of ${ItemType.displayNameFor(stats.ammoItemId)}!"
                dimensionBannerTimer = 1.6f
                emitHudState()
                return 0
            }
            inventory.removeItem(stats.ammoItemId, 1)
            inventory.damageToolInSlot(selectedSlot)
        }

        gunFireCooldown = stats.fireCooldownSec
        actionSwingTimer = 0.18f

        val sfx = when (stats.sfxType) {
            GunSfxType.LIGHT_PISTOL -> SoundEffect.GUN_PISTOL
            GunSfxType.HEAVY_RIFLE -> SoundEffect.GUN_RIFLE
            GunSfxType.SHOTGUN -> SoundEffect.GUN_SHOTGUN
            GunSfxType.ENERGY -> SoundEffect.GUN_ENERGY
            GunSfxType.FLAMER -> SoundEffect.GUN_FLAMER
            GunSfxType.EXPLOSIVE -> SoundEffect.GUN_SHOTGUN
        }
        audioEngine.play(sfx)

        val muzzleX = player.x + lx * 0.72f
        val muzzleY = eyeY - 0.12f + ly * 0.72f
        val muzzleZ = player.z + lz * 0.72f
        weatherEngine.emitBurst(
            cx = muzzleX,
            cy = muzzleY,
            cz = muzzleZ,
            r = stats.muzzleR,
            g = stats.muzzleG,
            b = stats.muzzleB,
            count = if (stats.sfxType == GunSfxType.FLAMER) 6 else 4,
            speed = 2.4f,
            size = 0.11f,
            gravity = 2.5f
        )

        val hitDamageByEntity = LinkedHashMap<CreatureEntity, Int>()
        var blastPoint: Triple<Float, Float, Float>? = null

        for (pellet in 0 until stats.pellets) {
            val (dx, dy, dz) = GunCatalog.applyConeSpread(lx, ly, lz, stats.spreadDegrees, dropRng)
            val blockHit = VoxelRaycast.cast(
                originX = player.x,
                originY = eyeY,
                originZ = player.z,
                dirX = dx,
                dirY = dy,
                dirZ = dz,
                maxDistance = stats.rangeBlocks,
                getBlock = ::getBlockAt
            )
            val blockDist = blockHit?.distance ?: stats.rangeBlocks
            val creatureHit = creatureManager.raycastCreatureHit(
                ox = player.x,
                oy = eyeY,
                oz = player.z,
                dx = dx,
                dy = dy,
                dz = dz,
                maxDist = blockDist
            )

            val impactDist = creatureHit?.second ?: blockDist
            val ix = player.x + dx * impactDist
            val iy = eyeY + dy * impactDist
            val iz = player.z + dz * impactDist
            if (blastPoint == null) {
                blastPoint = Triple(ix, iy, iz)
            }

            // Tracer / flame particle beads along shot path
            val tracerSteps = if (stats.pellets > 1) 3 else 5
            for (step in 1..tracerSteps) {
                val frac = step.toFloat() / (tracerSteps + 1).toFloat()
                val distSample = (1.2f + (impactDist - 1.2f) * frac).coerceAtLeast(0.8f)
                weatherEngine.emitBurst(
                    cx = player.x + dx * distSample,
                    cy = eyeY - 0.08f + dy * distSample,
                    cz = player.z + dz * distSample,
                    r = stats.tracerR,
                    g = stats.tracerG,
                    b = stats.tracerB,
                    count = 1,
                    speed = if (stats.sfxType == GunSfxType.FLAMER) 1.6f else 0.45f,
                    size = if (stats.sfxType == GunSfxType.FLAMER) 0.18f else 0.08f,
                    gravity = if (stats.sfxType == GunSfxType.FLAMER) -1.2f else 0.5f
                )
            }

            if (creatureHit != null) {
                val target = creatureHit.first
                hitDamageByEntity[target] = (hitDamageByEntity[target] ?: 0) + stats.damagePerPellet
            } else if (blockHit != null) {
                weatherEngine.emitBurst(
                    cx = ix - dx * 0.08f,
                    cy = iy - dy * 0.08f,
                    cz = iz - dz * 0.08f,
                    r = stats.tracerR,
                    g = stats.tracerG,
                    b = stats.tracerB,
                    count = 4,
                    speed = 2.6f,
                    size = 0.09f,
                    gravity = 10f
                )
            }
        }

        // Explosive splash damage around first pellet's impact point
        if (stats.explosiveRadius > 0f && blastPoint != null) {
            val (bx, by, bz) = blastPoint
            audioEngine.play(SoundEffect.EXPLOSION, volumeScale = 0.92f)
            weatherEngine.emitBurst(
                cx = bx,
                cy = by + 0.15f,
                cz = bz,
                r = 1.0f,
                g = 0.52f,
                b = 0.16f,
                count = 20,
                speed = 5.4f,
                size = 0.22f,
                gravity = 8f
            )
            val splashTargets = creatureManager.findCreaturesInRadius(bx, by, bz, stats.explosiveRadius)
            for (c in splashTargets) {
                if (!hitDamageByEntity.containsKey(c)) {
                    val midY = c.y + c.species.height * 0.5f
                    val dist = kotlin.math.sqrt(
                        (c.x - bx) * (c.x - bx) +
                            (midY - by) * (midY - by) +
                            (c.z - bz) * (c.z - bz)
                    )
                    val falloff = (1f - (dist / (stats.explosiveRadius + c.species.halfWidth + 0.5f))).coerceIn(0.35f, 1f)
                    val splashDmg = (stats.damagePerPellet * falloff).toInt().coerceAtLeast(3)
                    hitDamageByEntity[c] = splashDmg
                }
            }
        }

        var totalDamageDealt = 0
        for ((entity, dmg) in hitDamageByEntity) {
            if (entity.health <= 0) continue
            totalDamageDealt += dmg
            val wasBoss = entity.species.isBoss
            val bossName = entity.species.displayName
            weatherEngine.emitBurst(
                cx = entity.x,
                cy = entity.y + entity.species.height * 0.55f,
                cz = entity.z,
                r = 0.98f,
                g = 0.34f,
                b = 0.24f,
                count = 8,
                speed = 3.6f,
                size = 0.13f,
                gravity = 10f
            )
            val drops = creatureManager.damageCreature(entity, dmg, player.x, player.z)
            for (drop in drops) {
                inventory.addItem(drop.itemId, drop.count)
            }
            if (wasBoss && drops.isNotEmpty()) {
                dimensionBanner = "Defeated $bossName! Relic Claimed"
                dimensionBannerTimer = 4.2f
                audioEngine.play(SoundEffect.CRAFT_SUCCESS)
            }
        }

        emitHudState()
        return totalDamageDealt
    }

    private fun ensureChunkGeneratedSync(coord: ChunkCoord): ChunkData {
        return chunks.computeIfAbsent(coord) {
            val dim = currentDimension
            val gen = generator
            ChunkData(coord).also { c ->
                val (lootChests, _) = gen.generateChunk(c)
                val deltas = chunkStorage.loadChunkDeltas(worldEntity.worldId, dim, coord)
                c.applyLoadedDeltas(deltas)
                pendingRemoteDeltas.remove(coord)?.let { remote ->
                    c.applyLoadedDeltas(remote)
                }
                for (loot in lootChests) {
                    val lx = ChunkData.worldToLocal(loot.pos.x)
                    val lz = ChunkData.worldToLocal(loot.pos.z)
                    if (c.getBlock(lx, loot.pos.y, lz) == BlockType.STORAGE_CHEST.id &&
                        !containers.chests.containsKey(loot.pos)
                    ) {
                        val chest = containers.getOrCreateChest(loot.pos)
                        loot.items.forEachIndexed { idx, stack ->
                            if (idx < chest.slots.size) chest.slots[idx] = stack
                        }
                    }
                }
            }
        }
    }

    private fun stepChunkStreaming() {
        val currentSettings = settings
        synchronized(dimensionLock) {
            val dim = currentDimension
            val pCx = ChunkData.worldToChunk(floor(player.x).toInt())
            val pCz = ChunkData.worldToChunk(floor(player.z).toInt())
            val genRadius = currentSettings.renderDistanceChunks + 1
            val unloadRadius = currentSettings.renderDistanceChunks + 3

            val toRemove = ArrayList<ChunkCoord>()
            for ((coord, chunk) in chunks) {
                if (abs(coord.cx - pCx) > unloadRadius || abs(coord.cz - pCz) > unloadRadius) {
                    if (chunk.hasUnsavedChanges && chunk.hasDeltas()) {
                        chunkStorage.saveChunkDeltas(worldEntity.worldId, dim, coord, chunk.snapshotDeltas())
                        chunk.hasUnsavedChanges = false
                    }
                    toRemove.add(coord)
                }
            }
            for (coord in toRemove) {
                chunks.remove(coord)
                renderer.enqueueChunkUnload(coord)
            }

            val missing = ArrayList<ChunkCoord>()
            for (dz in -genRadius..genRadius) {
                for (dx in -genRadius..genRadius) {
                    val coord = ChunkCoord(pCx + dx, pCz + dz)
                    if (!chunks.containsKey(coord)) {
                        missing.add(coord)
                    }
                }
            }
            missing.sortBy { (it.cx - pCx) * (it.cx - pCx) + (it.cz - pCz) * (it.cz - pCz) }
            for (coord in missing.take(3)) {
                ensureChunkGeneratedSync(coord)
            }

            val dirty = chunks.values
                .filter {
                    it.isGenerated &&
                        it.isMeshDirty &&
                        abs(it.coord.cx - pCx) <= currentSettings.renderDistanceChunks &&
                        abs(it.coord.cz - pCz) <= currentSettings.renderDistanceChunks
                }
                .sortedBy { (it.coord.cx - pCx) * (it.coord.cx - pCx) + (it.coord.cz - pCz) * (it.coord.cz - pCz) }

            val enableAo = currentSettings.graphicsPreset.enableAmbientOcclusion
            for (chunk in dirty.take(3)) {
                val c = chunk.coord
                val mesh = ChunkMesher.buildMesh(
                    chunk = chunk,
                    northNeighbor = chunks[ChunkCoord(c.cx, c.cz - 1)],
                    southNeighbor = chunks[ChunkCoord(c.cx, c.cz + 1)],
                    eastNeighbor = chunks[ChunkCoord(c.cx + 1, c.cz)],
                    westNeighbor = chunks[ChunkCoord(c.cx - 1, c.cz)],
                    enableAmbientOcclusion = enableAo
                )
                chunk.isMeshDirty = false
                renderer.enqueueMeshUpload(c, mesh)
            }
        }
    }
}
