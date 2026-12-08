package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.data.local.BlockWildDatabase
import com.example.data.local.ChunkDeltaStorage
import com.example.data.local.WorldEntity
import com.example.data.repository.WorldRepository
import com.example.data.settings.GameSettings
import com.example.data.settings.GraphicsPreset
import com.example.data.settings.SettingsRepository
import com.example.engine.multiplayer.LanMultiplayerSession
import com.example.engine.multiplayer.LanSessionUiState
import com.example.engine.player.Difficulty
import com.example.engine.player.GameMode
import com.example.engine.world.WorldEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BlockWildViewModel(application: Application) : AndroidViewModel(application) {

    private val db = Room.databaseBuilder(
        application,
        BlockWildDatabase::class.java,
        "blockwild_worlds.db"
    ).build()

    private val chunkStorage = ChunkDeltaStorage(application.filesDir)
    private val worldRepository = WorldRepository(db.worldDao(), chunkStorage)
    private val settingsRepository = SettingsRepository(application)

    val lanSession = LanMultiplayerSession(application)
    val lanUiState: StateFlow<LanSessionUiState> = lanSession.uiState

    val worlds: StateFlow<List<WorldEntity>> = worldRepository.allWorlds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val settings: StateFlow<GameSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GameSettings()
    )

    private val _activeEngine = MutableStateFlow<WorldEngine?>(null)
    val activeEngine: StateFlow<WorldEngine?> = _activeEngine.asStateFlow()

    private val _saveBannerVisible = MutableStateFlow(false)
    val saveBannerVisible: StateFlow<Boolean> = _saveBannerVisible.asStateFlow()

    private val _lanConnecting = MutableStateFlow(false)
    val lanConnecting: StateFlow<Boolean> = _lanConnecting.asStateFlow()

    private val _selectedMultiplayerWorldId = MutableStateFlow<String?>(null)
    val selectedMultiplayerWorldId: StateFlow<String?> = _selectedMultiplayerWorldId.asStateFlow()

    var localPlayerName: String = "Explorer"
        private set

    init {
        viewModelScope.launch {
            settings.collectLatest { latest ->
                _activeEngine.value?.settings = latest
            }
        }
    }

    fun updatePlayerName(name: String) {
        val clean = name.trim().take(18)
        if (clean.isNotEmpty()) {
            localPlayerName = clean
            _activeEngine.value?.localPlayerName = clean
        }
    }

    fun createAndLaunchWorld(
        name: String,
        seedInput: String,
        mode: GameMode,
        difficulty: Difficulty,
        onReady: () -> Unit
    ) {
        viewModelScope.launch {
            lanSession.stopSession()
            val entity = worldRepository.createWorld(name, seedInput, mode, difficulty)
            startEngineForWorld(entity)
            onReady()
        }
    }

    fun launchWorld(worldId: String, onReady: () -> Unit) {
        viewModelScope.launch {
            lanSession.stopSession()
            val entity = worldRepository.getWorld(worldId) ?: return@launch
            startEngineForWorld(entity)
            onReady()
        }
    }

    fun refreshLanWifiStatus() {
        lanSession.refreshWifiStatus()
    }

    fun startLanScan() {
        lanSession.startLanDiscoveryScan()
    }

    fun stopLanScan() {
        lanSession.stopLanDiscoveryScan()
    }

    fun selectMultiplayerWorld(worldId: String?) {
        _selectedMultiplayerWorldId.value = worldId
    }

    fun createWorldForMultiplayer(
        name: String,
        seedInput: String,
        mode: GameMode,
        difficulty: Difficulty,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val entity = worldRepository.createWorld(name, seedInput, mode, difficulty)
            _selectedMultiplayerWorldId.value = entity.worldId
            onCreated(entity.worldId)
        }
    }

    fun hostWorldOnLan(worldId: String?, playerName: String, onReady: () -> Unit) {
        updatePlayerName(playerName)
        viewModelScope.launch {
            val wifi = lanSession.refreshWifiStatus()
            if (!wifi.isConnectedToWifi) return@launch

            lanSession.stopLanDiscoveryScan()
            val current = _activeEngine.value
            val engine = if (current != null && (worldId == null || current.worldEntity.worldId == worldId)) {
                current.localPlayerName = localPlayerName
                current
            } else {
                val targetEntity = if (worldId != null) {
                    worldRepository.getWorld(worldId)
                } else {
                    worlds.value.firstOrNull { !it.name.startsWith("LAN: ") } ?: worlds.value.firstOrNull()
                } ?: worldRepository.createWorld("Frontier LAN", "", GameMode.SURVIVAL, Difficulty.STANDARD)
                startEngineForWorld(targetEntity)
            }

            val started = lanSession.startHosting(
                metaProvider = {
                    LanMultiplayerSession.HostWorldMeta(
                        hostName = localPlayerName,
                        worldName = engine.worldEntity.name,
                        seed = engine.worldEntity.seed,
                        gameMode = engine.gameMode,
                        difficulty = engine.difficulty,
                        dimensionOrdinal = engine.currentDimension.ordinal
                    )
                },
                initialDeltasExporter = { engine.exportAllModifiedDeltas() },
                onBlockEdit = { wx, wy, wz, bId -> engine.applyRemoteBlockEdit(wx, wy, wz, bId) }
            )
            if (started) {
                onReady()
            }
        }
    }

    fun joinLanHost(hostIp: String, tcpPort: Int, playerName: String, onReady: () -> Unit) {
        updatePlayerName(playerName)
        if (_lanConnecting.value) return
        viewModelScope.launch {
            _lanConnecting.value = true
            try {
                val joinResult = lanSession.joinLanHost(
                    hostIp = hostIp.trim(),
                    tcpPort = tcpPort,
                    playerName = localPlayerName,
                    skinId = settings.value.selectedSkinId,
                    onBlockEdit = { wx, wy, wz, bId -> _activeEngine.value?.applyRemoteBlockEdit(wx, wy, wz, bId) }
                )
                joinResult.onSuccess { payload ->
                    lanSession.stopLanDiscoveryScan()
                    val guestEntity = worldRepository.createWorld(
                        name = "LAN: ${payload.worldName}",
                        seedInput = payload.seed.toString(),
                        gameMode = payload.gameMode,
                        difficulty = payload.difficulty
                    )
                    val engine = startEngineForWorld(guestEntity)
                    engine.importInitialDeltas(payload.initialDeltas)
                    onReady()
                }
            } finally {
                _lanConnecting.value = false
            }
        }
    }

    fun stopLanMultiplayer() {
        lanSession.stopSession()
    }

    fun sendLanChat(text: String) {
        lanSession.sendChatMessage(localPlayerName, text)
    }

    private fun startEngineForWorld(entity: WorldEntity): WorldEngine {
        _activeEngine.value?.stop()
        val engine = WorldEngine(
            worldEntity = entity,
            chunkStorage = chunkStorage,
            initialSettings = settings.value,
            lanSession = lanSession,
            localPlayerName = localPlayerName
        )
        engine.start()
        _activeEngine.value = engine
        return engine
    }

    fun renameWorld(worldId: String, newName: String) {
        viewModelScope.launch {
            worldRepository.renameWorld(worldId, newName)
        }
    }

    fun deleteWorld(worldId: String) {
        viewModelScope.launch {
            worldRepository.deleteWorld(worldId)
        }
    }

    fun saveActiveWorld(showBanner: Boolean = true) {
        val engine = _activeEngine.value ?: return
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                engine.saveDirtyChunksSync()
            }
            worldRepository.saveWorldMetadata(updated)
            if (showBanner) {
                _saveBannerVisible.value = true
                delay(1800L)
                _saveBannerVisible.value = false
            }
        }
    }

    fun exitActiveWorld(onExited: () -> Unit) {
        val engine = _activeEngine.value
        lanSession.stopSession()
        if (engine == null) {
            onExited()
            return
        }
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                engine.saveDirtyChunksSync()
            }
            worldRepository.saveWorldMetadata(updated)
            engine.stop()
            _activeEngine.value = null
            onExited()
        }
    }

    fun applyGraphicsPreset(preset: GraphicsPreset) {
        viewModelScope.launch {
            settingsRepository.applyGraphicsPreset(preset)
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch {
            settingsRepository.updateSettings(transform)
        }
    }

    override fun onCleared() {
        super.onCleared()
        lanSession.release()
        _activeEngine.value?.stop()
        _activeEngine.value = null
    }
}
