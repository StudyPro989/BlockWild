package com.example.engine.multiplayer

import android.content.Context
import android.net.wifi.WifiManager
import com.example.engine.player.Difficulty
import com.example.engine.player.GameMode
import com.example.engine.player.PlayerSkin
import com.example.engine.world.ChunkCoord
import com.example.engine.world.WorldDimension
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class MultiplayerRole {
    OFFLINE,
    HOST,
    CLIENT
}

data class DiscoveredLanHost(
    val hostId: String,
    val hostIp: String,
    val tcpPort: Int,
    val hostName: String,
    val worldName: String,
    val seed: Long,
    val gameMode: GameMode,
    val difficulty: Difficulty,
    val dimensionOrdinal: Int,
    val playerCount: Int,
    val maxPlayers: Int,
    val lastSeenAtMs: Long
)

data class RemotePlayerState(
    val playerId: String,
    val name: String,
    val skinId: String,
    val dimension: WorldDimension,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val walkPhase: Float,
    val heldItemId: Int,
    val isBreaking: Boolean,
    val isSneaking: Boolean,
    val isSprinting: Boolean,
    val lastUpdatedMs: Long
)

data class LanChatMessage(
    val sender: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class LanJoinedWorldPayload(
    val worldName: String,
    val seed: Long,
    val gameMode: GameMode,
    val difficulty: Difficulty,
    val hostIp: String,
    val initialDeltas: Map<ChunkCoord, Map<Int, Byte>>
)

data class LanSessionUiState(
    val role: MultiplayerRole = MultiplayerRole.OFFLINE,
    val wifiStatus: WifiStatusSnapshot = WifiStatusSnapshot(),
    val hostPort: Int = LanProtocol.DEFAULT_TCP_PORT,
    val connectedPeers: List<RemotePlayerState> = emptyList(),
    val discoveredHosts: List<DiscoveredLanHost> = emptyList(),
    val chatMessages: List<LanChatMessage> = emptyList(),
    val isScanning: Boolean = false,
    val statusBanner: String? = null,
    val errorMessage: String? = null
)

object LanProtocol {
    const val DISCOVERY_UDP_PORT = 31746
    const val DEFAULT_TCP_PORT = 31747
    const val MAX_PLAYERS = 6
    private const val BEACON_PREFIX = "BW_HOST_V1"

    fun sanitizeField(raw: String): String =
        raw.replace("|", " ").replace("\n", " ").replace("\r", " ").trim()

    fun encodeBeacon(
        hostId: String,
        tcpPort: Int,
        hostName: String,
        worldName: String,
        seed: Long,
        gameMode: GameMode,
        difficulty: Difficulty,
        dimensionOrdinal: Int,
        playerCount: Int,
        maxPlayers: Int = MAX_PLAYERS
    ): String = listOf(
        BEACON_PREFIX,
        sanitizeField(hostId),
        tcpPort.toString(),
        sanitizeField(hostName).ifBlank { "Explorer" },
        sanitizeField(worldName).ifBlank { "BlockWild LAN" },
        seed.toString(),
        gameMode.name,
        difficulty.name,
        dimensionOrdinal.toString(),
        playerCount.toString(),
        maxPlayers.toString()
    ).joinToString("|")

    fun parseBeacon(raw: String, senderIp: String, nowMs: Long = System.currentTimeMillis()): DiscoveredLanHost? {
        val parts = raw.trim().split('|')
        if (parts.size < 11 || parts[0] != BEACON_PREFIX) return null
        val tcpPort = parts[2].toIntOrNull() ?: return null
        val seed = parts[5].toLongOrNull() ?: return null
        val mode = GameMode.entries.firstOrNull { it.name == parts[6] } ?: GameMode.SURVIVAL
        val diff = Difficulty.entries.firstOrNull { it.name == parts[7] } ?: Difficulty.STANDARD
        val dimOrd = parts[8].toIntOrNull() ?: 0
        val playerCount = parts[9].toIntOrNull() ?: 1
        val maxPlayers = parts[10].toIntOrNull() ?: MAX_PLAYERS
        return DiscoveredLanHost(
            hostId = parts[1],
            hostIp = senderIp,
            tcpPort = tcpPort,
            hostName = parts[3],
            worldName = parts[4],
            seed = seed,
            gameMode = mode,
            difficulty = diff,
            dimensionOrdinal = dimOrd,
            playerCount = playerCount,
            maxPlayers = maxPlayers,
            lastSeenAtMs = nowMs
        )
    }

    fun encodePose(p: RemotePlayerState): String = listOf(
        "POSE",
        sanitizeField(p.playerId),
        sanitizeField(p.name).ifBlank { "Explorer" },
        sanitizeField(p.skinId),
        p.dimension.ordinal.toString(),
        "%.3f".format(p.x),
        "%.3f".format(p.y),
        "%.3f".format(p.z),
        "%.3f".format(p.yawRad),
        "%.3f".format(p.walkPhase),
        p.heldItemId.toString(),
        if (p.isBreaking) "1" else "0",
        if (p.isSneaking) "1" else "0",
        if (p.isSprinting) "1" else "0"
    ).joinToString("|")

    fun parsePose(line: String, nowMs: Long = System.currentTimeMillis()): RemotePlayerState? {
        val parts = line.split('|')
        if (parts.size < 14 || parts[0] != "POSE") return null
        val dimOrd = parts[4].toIntOrNull() ?: 0
        val dim = WorldDimension.entries.getOrElse(dimOrd) { WorldDimension.OVERLAND }
        return RemotePlayerState(
            playerId = parts[1],
            name = parts[2],
            skinId = PlayerSkin.fromId(parts[3]).id,
            dimension = dim,
            x = parts[5].toFloatOrNull() ?: return null,
            y = parts[6].toFloatOrNull() ?: return null,
            z = parts[7].toFloatOrNull() ?: return null,
            yawRad = parts[8].toFloatOrNull() ?: 0f,
            walkPhase = parts[9].toFloatOrNull() ?: 0f,
            heldItemId = parts[10].toIntOrNull() ?: 0,
            isBreaking = parts[11] == "1",
            isSneaking = parts[12] == "1",
            isSprinting = parts[13] == "1",
            lastUpdatedMs = nowMs
        )
    }

    fun encodeBlock(wx: Int, wy: Int, wz: Int, blockId: Byte): String =
        "BLOCK|$wx|$wy|$wz|${blockId.toInt()}"

    fun parseBlock(line: String): QuadBlockEdit? {
        val parts = line.split('|')
        if (parts.size < 5 || parts[0] != "BLOCK") return null
        return QuadBlockEdit(
            wx = parts[1].toIntOrNull() ?: return null,
            wy = parts[2].toIntOrNull() ?: return null,
            wz = parts[3].toIntOrNull() ?: return null,
            blockId = (parts[4].toIntOrNull() ?: return null).toByte()
        )
    }

    fun encodeChat(sender: String, text: String): String =
        "CHAT|${sanitizeField(sender)}|${sanitizeField(text)}"

    fun parseChat(line: String, nowMs: Long = System.currentTimeMillis()): LanChatMessage? {
        val parts = line.split('|', limit = 3)
        if (parts.size < 3 || parts[0] != "CHAT") return null
        return LanChatMessage(sender = parts[1], text = parts[2], timestampMs = nowMs)
    }
}

data class QuadBlockEdit(
    val wx: Int,
    val wy: Int,
    val wz: Int,
    val blockId: Byte
)

class LanMultiplayerSession(private val context: Context) {

    val localPlayerId: String = UUID.randomUUID().toString().take(8)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(
        LanSessionUiState(wifiStatus = WifiLanGuard.inspectWifiStatus(context))
    )
    val uiState: StateFlow<LanSessionUiState> = _uiState.asStateFlow()

    private val peers = ConcurrentHashMap<String, RemotePlayerState>()
    private val hostClientWriters = ConcurrentHashMap<String, BufferedWriter>()
    private val discoveredMap = ConcurrentHashMap<String, DiscoveredLanHost>()

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var beaconJob: Job? = null
    private var acceptJob: Job? = null
    private var scanJob: Job? = null
    private var clientReadJob: Job? = null

    private var onRemoteBlockEdit: ((wx: Int, wy: Int, wz: Int, blockId: Byte) -> Unit)? = null
    private var exportInitialDeltas: (() -> Map<ChunkCoord, Map<Int, Byte>>)? = null
    private var hostMetadataProvider: (() -> HostWorldMeta)? = null

    private var lastPoseSentMs = 0L

    private val unregisterWifiObserver: () -> Unit = WifiLanGuard.registerWifiObserver(context) { latest ->
        val currentRole = _uiState.value.role
        if (!latest.isConnectedToWifi && currentRole != MultiplayerRole.OFFLINE) {
            stopSession(reason = "Disconnected: Wi-Fi connection lost. Same-Wi-Fi LAN multiplayer stopped.")
        } else {
            _uiState.value = _uiState.value.copy(wifiStatus = latest)
        }
    }

    data class HostWorldMeta(
        val hostName: String,
        val worldName: String,
        val seed: Long,
        val gameMode: GameMode,
        val difficulty: Difficulty,
        val dimensionOrdinal: Int
    )

    fun refreshWifiStatus(): WifiStatusSnapshot {
        val status = WifiLanGuard.inspectWifiStatus(context)
        _uiState.value = _uiState.value.copy(wifiStatus = status)
        return status
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, statusBanner = null)
    }

    fun startLanDiscoveryScan() {
        val wifi = refreshWifiStatus()
        if (!wifi.isConnectedToWifi) {
            _uiState.value = _uiState.value.copy(
                isScanning = false,
                discoveredHosts = emptyList(),
                errorMessage = wifi.statusMessage
            )
            return
        }
        if (scanJob?.isActive == true) return
        _uiState.value = _uiState.value.copy(isScanning = true, errorMessage = null)

        scanJob = scope.launch {
            var socket: DatagramSocket? = null
            var lock: WifiManager.MulticastLock? = null
            try {
                val wifiMgr = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                lock = wifiMgr?.createMulticastLock("blockwild_lan_scan")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(LanProtocol.DISCOVERY_UDP_PORT))
                    soTimeout = 900
                }
                val buf = ByteArray(1024)
                val packet = DatagramPacket(buf, buf.size)
                while (isActive) {
                    val liveWifi = WifiLanGuard.inspectWifiStatus(context)
                    if (!liveWifi.isConnectedToWifi) {
                        discoveredMap.clear()
                        _uiState.value = _uiState.value.copy(
                            wifiStatus = liveWifi,
                            discoveredHosts = emptyList(),
                            isScanning = false,
                            errorMessage = liveWifi.statusMessage
                        )
                        break
                    }
                    try {
                        socket.receive(packet)
                        val senderIp = (packet.address as? Inet4Address)?.hostAddress
                        // Strict same-Wi-Fi subnet check on every incoming discovery beacon
                        if (WifiLanGuard.isSameWifiSubnet(liveWifi.localIpv4, liveWifi.prefixLength, senderIp)) {
                            val raw = String(packet.data, 0, packet.length, Charsets.UTF_8)
                            val parsed = LanProtocol.parseBeacon(raw, senderIp!!, System.currentTimeMillis())
                            if (parsed != null && parsed.hostId != localPlayerId) {
                                discoveredMap[parsed.hostId] = parsed
                            }
                        }
                    } catch (_: Exception) {
                        // Socket timeout tick — prune stale hosts > 4s old
                    }
                    val now = System.currentTimeMillis()
                    val fresh = discoveredMap.values.filter { now - it.lastSeenAtMs < 4500L }
                    discoveredMap.entries.removeIf { now - it.value.lastSeenAtMs >= 4500L }
                    _uiState.value = _uiState.value.copy(
                        wifiStatus = liveWifi,
                        discoveredHosts = fresh.sortedBy { it.worldName }
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isScanning = false,
                    errorMessage = "LAN scan error: ${e.message ?: "Port busy"}"
                )
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
                try {
                    if (lock?.isHeld == true) lock.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopLanDiscoveryScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.value = _uiState.value.copy(isScanning = false)
    }

    fun startHosting(
        metaProvider: () -> HostWorldMeta,
        initialDeltasExporter: () -> Map<ChunkCoord, Map<Int, Byte>>,
        onBlockEdit: (wx: Int, wy: Int, wz: Int, blockId: Byte) -> Unit
    ): Boolean {
        val wifi = refreshWifiStatus()
        if (!wifi.isConnectedToWifi) {
            _uiState.value = _uiState.value.copy(errorMessage = wifi.statusMessage)
            return false
        }
        stopSession()
        onRemoteBlockEdit = onBlockEdit
        exportInitialDeltas = initialDeltasExporter
        hostMetadataProvider = metaProvider

        val srv = try {
            ServerSocket(LanProtocol.DEFAULT_TCP_PORT)
        } catch (_: Exception) {
            try {
                ServerSocket(0)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = "Unable to open LAN socket: ${e.message}")
                return false
            }
        }
        serverSocket = srv
        val boundPort = srv.localPort
        _uiState.value = _uiState.value.copy(
            role = MultiplayerRole.HOST,
            wifiStatus = wifi,
            hostPort = boundPort,
            connectedPeers = emptyList(),
            statusBanner = "Hosting LAN on ${wifi.localIpv4}:$boundPort (Same Wi-Fi Only)",
            errorMessage = null
        )

        acceptJob = scope.launch {
            while (isActive && !srv.isClosed) {
                try {
                    val client = srv.accept()
                    handleIncomingClient(client)
                } catch (_: Exception) {
                    if (srv.isClosed) break
                }
            }
        }

        beaconJob = scope.launch {
            val udp = try {
                DatagramSocket().apply { broadcast = true }
            } catch (_: Exception) {
                null
            }
            try {
                while (isActive) {
                    val liveWifi = WifiLanGuard.inspectWifiStatus(context)
                    if (!liveWifi.isConnectedToWifi) {
                        stopSession(reason = "Hosting stopped: Wi-Fi disconnected.")
                        break
                    }
                    val meta = hostMetadataProvider?.invoke()
                    if (meta != null && udp != null) {
                        val payload = LanProtocol.encodeBeacon(
                            hostId = localPlayerId,
                            tcpPort = boundPort,
                            hostName = meta.hostName,
                            worldName = meta.worldName,
                            seed = meta.seed,
                            gameMode = meta.gameMode,
                            difficulty = meta.difficulty,
                            dimensionOrdinal = meta.dimensionOrdinal,
                            playerCount = 1 + peers.size
                        ).toByteArray(Charsets.UTF_8)

                        val targets = listOfNotNull(
                            liveWifi.subnetBroadcastIpv4,
                            "255.255.255.255"
                        ).distinct()
                        for (addrStr in targets) {
                            try {
                                val inet = InetAddress.getByName(addrStr)
                                udp.send(DatagramPacket(payload, payload.size, inet, LanProtocol.DISCOVERY_UDP_PORT))
                            } catch (_: Exception) {
                            }
                        }
                    }
                    delay(900L)
                }
            } finally {
                try {
                    udp?.close()
                } catch (_: Exception) {
                }
            }
        }
        return true
    }

    private fun handleIncomingClient(socket: Socket) {
        scope.launch {
            val liveWifi = WifiLanGuard.inspectWifiStatus(context)
            val remoteIp = (socket.inetAddress as? Inet4Address)?.hostAddress
            // Strict same-Wi-Fi subnet validation on every incoming TCP connection
            if (!liveWifi.isConnectedToWifi || !WifiLanGuard.isSameWifiSubnet(liveWifi.localIpv4, liveWifi.prefixLength, remoteIp)) {
                try {
                    BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)).apply {
                        write("ERROR|SAME_WIFI_REQUIRED\n")
                        flush()
                    }
                } catch (_: Exception) {
                }
                try {
                    socket.close()
                } catch (_: Exception) {
                }
                return@launch
            }

            if (peers.size >= LanProtocol.MAX_PLAYERS - 1) {
                try {
                    BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)).apply {
                        write("ERROR|WORLD_FULL\n")
                        flush()
                    }
                    socket.close()
                } catch (_: Exception) {
                }
                return@launch
            }

            var peerId: String? = null
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                val hello = reader.readLine() ?: return@launch
                val hParts = hello.split('|')
                if (hParts.size < 4 || hParts[0] != "HELLO") return@launch
                val pId = hParts[1].ifBlank { UUID.randomUUID().toString().take(6) }
                val pName = hParts[2].ifBlank { "Player" }
                val pSkin = PlayerSkin.fromId(hParts[3]).id
                peerId = pId

                val meta = hostMetadataProvider?.invoke() ?: return@launch
                val deltas = exportInitialDeltas?.invoke() ?: emptyMap()
                val totalDeltas = deltas.values.sumOf { it.size }
                writer.write("WELCOME|${LanProtocol.sanitizeField(meta.worldName)}|${meta.seed}|${meta.gameMode.name}|${meta.difficulty.name}|$localPlayerId|$totalDeltas\n")
                for ((coord, blockMap) in deltas) {
                    for ((idx, bId) in blockMap) {
                        writer.write("DELTA|${coord.cx}|${coord.cz}|$idx|${bId.toInt()}\n")
                    }
                }
                writer.write("WELCOME_DONE\n")
                writer.flush()

                hostClientWriters[pId] = writer
                val initialPeer = RemotePlayerState(
                    playerId = pId,
                    name = pName,
                    skinId = pSkin,
                    dimension = WorldDimension.OVERLAND,
                    x = 8f,
                    y = 65f,
                    z = 8f,
                    yawRad = 0f,
                    walkPhase = 0f,
                    heldItemId = 0,
                    isBreaking = false,
                    isSneaking = false,
                    isSprinting = false,
                    lastUpdatedMs = System.currentTimeMillis()
                )
                peers[pId] = initialPeer
                syncPeerListToState()
                appendChat(LanChatMessage("LAN", "$pName joined from same Wi-Fi ($remoteIp)"))
                broadcastLine(LanProtocol.encodeChat("LAN", "$pName joined the frontier!"), excludeId = pId)

                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("POSE|") -> {
                            LanProtocol.parsePose(line)?.let { pose ->
                                peers[pId] = pose
                                syncPeerListToState()
                                broadcastLine(line, excludeId = pId)
                            }
                        }
                        line.startsWith("BLOCK|") -> {
                            LanProtocol.parseBlock(line)?.let { edit ->
                                onRemoteBlockEdit?.invoke(edit.wx, edit.wy, edit.wz, edit.blockId)
                                broadcastLine(line, excludeId = pId)
                            }
                        }
                        line.startsWith("CHAT|") -> {
                            LanProtocol.parseChat(line)?.let { chat ->
                                appendChat(chat)
                                broadcastLine(line, excludeId = pId)
                            }
                        }
                        line == "LEAVE" -> break
                    }
                }
            } catch (_: Exception) {
            } finally {
                val removedId = peerId
                if (removedId != null) {
                    hostClientWriters.remove(removedId)
                    val old = peers.remove(removedId)
                    syncPeerListToState()
                    if (old != null) {
                        appendChat(LanChatMessage("LAN", "${old.name} left the world"))
                        broadcastLine(LanProtocol.encodeChat("LAN", "${old.name} left the world"))
                    }
                }
                try {
                    socket.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    suspend fun joinLanHost(
        hostIp: String,
        tcpPort: Int,
        playerName: String,
        skinId: String,
        onBlockEdit: (wx: Int, wy: Int, wz: Int, blockId: Byte) -> Unit
    ): Result<LanJoinedWorldPayload> = withContext(Dispatchers.IO) {
        val wifi = refreshWifiStatus()
        if (!wifi.isConnectedToWifi) {
            _uiState.value = _uiState.value.copy(errorMessage = wifi.statusMessage)
            return@withContext Result.failure(IllegalStateException(wifi.statusMessage))
        }
        if (!WifiLanGuard.isSameWifiSubnet(wifi.localIpv4, wifi.prefixLength, hostIp)) {
            val msg = "Blocked: Host $hostIp is not on your Wi-Fi network (${wifi.localIpv4}/${wifi.prefixLength})."
            _uiState.value = _uiState.value.copy(errorMessage = msg)
            return@withContext Result.failure(SecurityException(msg))
        }

        stopSession()
        onRemoteBlockEdit = onBlockEdit

        val sock = Socket()
        try {
            sock.connect(InetSocketAddress(hostIp, tcpPort), 3500)
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))

            val cleanName = LanProtocol.sanitizeField(playerName).ifBlank { "Explorer" }
            writer.write("HELLO|$localPlayerId|$cleanName|${PlayerSkin.fromId(skinId).id}\n")
            writer.flush()

            val firstLine = reader.readLine()
                ?: throw IllegalStateException("Host closed connection")
            if (firstLine.startsWith("ERROR|")) {
                val reason = firstLine.removePrefix("ERROR|")
                val msg = if (reason == "SAME_WIFI_REQUIRED") {
                    "Rejected: Host requires both players on the exact same Wi-Fi network."
                } else {
                    "Unable to join host: $reason"
                }
                throw IllegalStateException(msg)
            }

            val wParts = firstLine.split('|')
            if (wParts.size < 6 || wParts[0] != "WELCOME") {
                throw IllegalStateException("Invalid LAN handshake response")
            }
            val worldName = wParts[1]
            val seed = wParts[2].toLongOrNull() ?: 1001L
            val gameMode = GameMode.entries.firstOrNull { it.name == wParts[3] } ?: GameMode.SURVIVAL
            val difficulty = Difficulty.entries.firstOrNull { it.name == wParts[4] } ?: Difficulty.STANDARD

            val initialDeltas = HashMap<ChunkCoord, MutableMap<Int, Byte>>()
            while (true) {
                val line = reader.readLine() ?: throw IllegalStateException("Handshake interrupted")
                if (line == "WELCOME_DONE") break
                if (line.startsWith("DELTA|")) {
                    val dParts = line.split('|')
                    if (dParts.size >= 5) {
                        val cx = dParts[1].toIntOrNull()
                        val cz = dParts[2].toIntOrNull()
                        val idx = dParts[3].toIntOrNull()
                        val bId = dParts[4].toIntOrNull()?.toByte()
                        if (cx != null && cz != null && idx != null && bId != null) {
                            initialDeltas.getOrPut(ChunkCoord(cx, cz)) { HashMap() }[idx] = bId
                        }
                    }
                }
            }

            clientSocket = sock
            clientWriter = writer
            _uiState.value = _uiState.value.copy(
                role = MultiplayerRole.CLIENT,
                wifiStatus = wifi,
                hostPort = tcpPort,
                connectedPeers = emptyList(),
                statusBanner = "Connected to $worldName over Wi-Fi ($hostIp)",
                errorMessage = null
            )

            clientReadJob = scope.launch {
                try {
                    while (isActive && !sock.isClosed) {
                        val line = reader.readLine() ?: break
                        when {
                            line.startsWith("POSE|") -> {
                                LanProtocol.parsePose(line)?.let { pose ->
                                    if (pose.playerId != localPlayerId) {
                                        peers[pose.playerId] = pose
                                        syncPeerListToState()
                                    }
                                }
                            }
                            line.startsWith("BLOCK|") -> {
                                LanProtocol.parseBlock(line)?.let { edit ->
                                    onRemoteBlockEdit?.invoke(edit.wx, edit.wy, edit.wz, edit.blockId)
                                }
                            }
                            line.startsWith("CHAT|") -> {
                                LanProtocol.parseChat(line)?.let { appendChat(it) }
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    if (_uiState.value.role == MultiplayerRole.CLIENT) {
                        stopSession(reason = "Disconnected from LAN host")
                    }
                }
            }

            Result.success(
                LanJoinedWorldPayload(
                    worldName = worldName,
                    seed = seed,
                    gameMode = gameMode,
                    difficulty = difficulty,
                    hostIp = hostIp,
                    initialDeltas = initialDeltas
                )
            )
        } catch (e: Exception) {
            try {
                sock.close()
            } catch (_: Exception) {
            }
            val msg = e.message ?: "Failed to connect on Wi-Fi"
            _uiState.value = _uiState.value.copy(errorMessage = msg)
            Result.failure(e)
        }
    }

    fun attachClientBlockCallback(onBlockEdit: (wx: Int, wy: Int, wz: Int, blockId: Byte) -> Unit) {
        onRemoteBlockEdit = onBlockEdit
    }

    fun sendLocalPose(
        playerName: String,
        skinId: String,
        dimension: WorldDimension,
        x: Float,
        y: Float,
        z: Float,
        yawRad: Float,
        walkPhase: Float,
        heldItemId: Int,
        isBreaking: Boolean,
        isSneaking: Boolean,
        isSprinting: Boolean
    ) {
        val role = _uiState.value.role
        if (role == MultiplayerRole.OFFLINE) return
        val now = System.currentTimeMillis()
        if (now - lastPoseSentMs < 50L) return // ~20 Hz network sync
        lastPoseSentMs = now

        val pose = RemotePlayerState(
            playerId = localPlayerId,
            name = playerName,
            skinId = skinId,
            dimension = dimension,
            x = x,
            y = y,
            z = z,
            yawRad = yawRad,
            walkPhase = walkPhase,
            heldItemId = heldItemId,
            isBreaking = isBreaking,
            isSneaking = isSneaking,
            isSprinting = isSprinting,
            lastUpdatedMs = now
        )
        val encoded = LanProtocol.encodePose(pose)
        if (role == MultiplayerRole.HOST) {
            broadcastLine(encoded)
        } else {
            sendClientLine(encoded)
        }
    }

    fun sendLocalBlockEdit(wx: Int, wy: Int, wz: Int, blockId: Byte) {
        val role = _uiState.value.role
        if (role == MultiplayerRole.OFFLINE) return
        val encoded = LanProtocol.encodeBlock(wx, wy, wz, blockId)
        if (role == MultiplayerRole.HOST) {
            broadcastLine(encoded)
        } else {
            sendClientLine(encoded)
        }
    }

    fun sendChatMessage(senderName: String, text: String) {
        val role = _uiState.value.role
        if (role == MultiplayerRole.OFFLINE || text.isBlank()) return
        val msg = LanChatMessage(LanProtocol.sanitizeField(senderName), LanProtocol.sanitizeField(text))
        appendChat(msg)
        val encoded = LanProtocol.encodeChat(msg.sender, msg.text)
        if (role == MultiplayerRole.HOST) {
            broadcastLine(encoded)
        } else {
            sendClientLine(encoded)
        }
    }

    fun snapshotPeersInDimension(dimension: WorldDimension): List<RemotePlayerState> =
        peers.values.filter { it.dimension == dimension }

    fun stopSession(reason: String? = null) {
        beaconJob?.cancel()
        beaconJob = null
        acceptJob?.cancel()
        acceptJob = null
        clientReadJob?.cancel()
        clientReadJob = null

        try {
            clientWriter?.write("LEAVE\n")
            clientWriter?.flush()
        } catch (_: Exception) {
        }
        try {
            clientSocket?.close()
        } catch (_: Exception) {
        }
        clientSocket = null
        clientWriter = null

        for (w in hostClientWriters.values) {
            try {
                w.close()
            } catch (_: Exception) {
            }
        }
        hostClientWriters.clear()
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null

        peers.clear()
        _uiState.value = _uiState.value.copy(
            role = MultiplayerRole.OFFLINE,
            connectedPeers = emptyList(),
            statusBanner = null,
            errorMessage = reason
        )
    }

    fun release() {
        stopLanDiscoveryScan()
        stopSession()
        unregisterWifiObserver()
    }

    private fun broadcastLine(line: String, excludeId: String? = null) {
        scope.launch {
            for ((id, writer) in hostClientWriters) {
                if (id == excludeId) continue
                try {
                    synchronized(writer) {
                        writer.write(line)
                        writer.write("\n")
                        writer.flush()
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun sendClientLine(line: String) {
        val writer = clientWriter ?: return
        scope.launch {
            try {
                synchronized(writer) {
                    writer.write(line)
                    writer.write("\n")
                    writer.flush()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun syncPeerListToState() {
        val snapshot = peers.values.toList()
        _uiState.update { it.copy(connectedPeers = snapshot) }
    }

    private fun appendChat(msg: LanChatMessage) {
        _uiState.update { it.copy(chatMessages = (it.chatMessages + msg).takeLast(14)) }
    }
}
