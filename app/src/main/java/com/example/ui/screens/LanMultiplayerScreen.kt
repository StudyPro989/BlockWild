package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.WorldEntity
import com.example.engine.multiplayer.LanProtocol
import com.example.engine.multiplayer.LanSessionUiState
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MossStoneSurface
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.SlateTimber
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

@Composable
fun LanMultiplayerScreen(
    uiState: LanSessionUiState,
    savedWorlds: List<WorldEntity>,
    selectedWorldId: String? = null,
    initialPlayerName: String,
    isConnecting: Boolean,
    onRefreshWifi: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onSelectWorld: (String) -> Unit = {},
    onCreateWorld: () -> Unit = {},
    onHostWorld: (worldId: String?, playerName: String) -> Unit,
    onJoinHost: (hostIp: String, tcpPort: Int, playerName: String) -> Unit,
    onBack: () -> Unit
) {
    var playerName by remember(initialPlayerName) { mutableStateOf(initialPlayerName) }
    var manualIp by remember { mutableStateOf("") }
    var manualPort by remember { mutableStateOf(LanProtocol.DEFAULT_TCP_PORT.toString()) }
    val orderedWorlds = remember(savedWorlds) {
        val own = savedWorlds.filterNot { it.name.startsWith("LAN: ") }
        val joinedCopies = savedWorlds.filter { it.name.startsWith("LAN: ") }
        own + joinedCopies
    }
    var chosenWorldId by remember(orderedWorlds, selectedWorldId) {
        val initial = selectedWorldId?.takeIf { id -> orderedWorlds.any { it.worldId == id } }
            ?: orderedWorlds.firstOrNull()?.worldId
        mutableStateOf(initial)
    }
    val chosenWorld = orderedWorlds.firstOrNull { it.worldId == chosenWorldId } ?: orderedWorlds.firstOrNull()

    DisposableEffect(uiState.wifiStatus.isConnectedToWifi) {
        if (uiState.wifiStatus.isConnectedToWifi) {
            onStartScan()
        }
        onDispose {
            onStopScan()
        }
    }

    val wifiReady = uiState.wifiStatus.isConnectedToWifi

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        ScreenTopBar(
            title = stringResource(R.string.multiplayer_title),
            onBack = onBack,
            trailing = {
                Surface(
                    color = if (wifiReady) MossEmerald.copy(alpha = 0.22f) else CrimsonHeart.copy(alpha = 0.20f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (wifiReady) MossEmerald else CrimsonHeart),
                    modifier = Modifier.testTag("wifi_status_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (wifiReady) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = if (wifiReady) MossEmerald else CrimsonHeart,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (wifiReady) {
                                "Same Wi-Fi Ready • ${uiState.wifiStatus.localIpv4}/${uiState.wifiStatus.prefixLength}"
                            } else {
                                "Wi-Fi Required (Blocked)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmParchment
                        )
                        IconButton(
                            onClick = {
                                onRefreshWifi()
                                onStartScan()
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("refresh_wifi_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.multiplayer_refresh_wifi),
                                tint = SunlitAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        )

        uiState.errorMessage?.let { err ->
            Surface(
                color = CrimsonHeart.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, CrimsonHeart),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("lan_error_banner")
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmParchment,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left column: Callsign, Host Game on Wi-Fi, Direct Same-Wi-Fi IP Connect
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateTimber),
                    border = BorderStroke(1.dp, StoneBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "EXPLORER PROFILE & HOST",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunlitAmber
                        )
                        OutlinedTextField(
                            value = playerName,
                            onValueChange = { playerName = it.take(18) },
                            label = { Text(stringResource(R.string.multiplayer_player_name_label)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MossEmerald,
                                unfocusedBorderColor = StoneBorder,
                                focusedTextColor = WarmParchment,
                                unfocusedTextColor = WarmParchment
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lan_player_name_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CHOOSE YOUR WORLD TO HOST",
                                style = MaterialTheme.typography.labelSmall,
                                color = SunlitAmber
                            )
                            OutlinedButton(
                                onClick = onCreateWorld,
                                border = BorderStroke(1.dp, SunlitAmber.copy(alpha = 0.7f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("host_create_world_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = SunlitAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New World", style = MaterialTheme.typography.labelMedium, color = SunlitAmber)
                            }
                        }

                        if (orderedWorlds.isEmpty()) {
                            Surface(
                                color = MossStoneSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, StoneBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("host_world_empty_notice")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, tint = MutedLichen, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "No saved worlds yet. Tap + New World to design your own, or Host will generate a fresh Frontier world.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedLichen
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 176.dp)
                                    .verticalScroll(rememberScrollState())
                                    .testTag("host_world_picker"),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                orderedWorlds.forEach { world ->
                                    val isSelected = world.worldId == chosenWorld?.worldId
                                    val isJoinedCopy = world.name.startsWith("LAN: ")
                                    Surface(
                                        color = if (isSelected) MossEmerald.copy(alpha = 0.22f) else MossStoneSurface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) MossEmerald else StoneBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                chosenWorldId = world.worldId
                                                onSelectWorld(world.worldId)
                                            }
                                            .testTag("host_world_option_${world.worldId}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (isSelected) MossEmerald else MutedLichen,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = world.name,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WarmParchment,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${world.gameMode} • ${world.difficulty} • Seed ${world.seed}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MutedLichen,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                color = if (isJoinedCopy) SlateTimber else MossEmerald.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isJoinedCopy) "Joined Copy" else "Made World",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isJoinedCopy) MutedLichen else SunlitAmber,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { onHostWorld(chosenWorld?.worldId, playerName) },
                            enabled = wifiReady && !isConnecting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MossEmerald,
                                contentColor = WarmParchment
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("host_lan_button")
                        ) {
                            Icon(Icons.Filled.Lan, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (chosenWorld != null) {
                                    "Host \"${chosenWorld.name}\" on Wi-Fi"
                                } else {
                                    "Host New Frontier on Wi-Fi"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Text(
                            text = uiState.wifiStatus.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (wifiReady) MutedLichen else CrimsonHeart
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateTimber),
                    border = BorderStroke(1.dp, StoneBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "DIRECT SAME-WI-FI IP CONNECT",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunlitAmber
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualIp,
                                onValueChange = { manualIp = it },
                                label = { Text("Host Wi-Fi IP") },
                                placeholder = { Text("192.168.1.25") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MossEmerald,
                                    unfocusedBorderColor = StoneBorder,
                                    focusedTextColor = WarmParchment,
                                    unfocusedTextColor = WarmParchment
                                ),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("manual_host_ip_input")
                            )
                            OutlinedTextField(
                                value = manualPort,
                                onValueChange = { manualPort = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MossEmerald,
                                    unfocusedBorderColor = StoneBorder,
                                    focusedTextColor = WarmParchment,
                                    unfocusedTextColor = WarmParchment
                                ),
                                modifier = Modifier
                                    .weight(0.6f)
                                    .testTag("manual_host_port_input")
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val port = manualPort.toIntOrNull() ?: LanProtocol.DEFAULT_TCP_PORT
                                onJoinHost(manualIp.trim(), port, playerName)
                            },
                            enabled = wifiReady && manualIp.isNotBlank() && !isConnecting,
                            border = BorderStroke(1.dp, SunlitAmber),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MossStoneSurface,
                                contentColor = SunlitAmber
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("manual_join_button")
                        ) {
                            Text(if (isConnecting) "Connecting..." else "Join Same-Wi-Fi IP")
                        }
                    }
                }
            }

            // Right column: Live Same-Wi-Fi Host Discovery List
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTimber),
                border = BorderStroke(1.dp, StoneBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (uiState.isScanning && wifiReady) MossEmerald else MutedLichen)
                            )
                            Text(
                                text = "NEARBY WORLDS ON THIS WI-FI",
                                style = MaterialTheme.typography.labelSmall,
                                color = SunlitAmber
                            )
                        }
                        OutlinedButton(
                            onClick = onStartScan,
                            enabled = wifiReady,
                            border = BorderStroke(1.dp, StoneBorder),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("scan_lan_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Scan Wi-Fi")
                        }
                    }

                    if (!wifiReady) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WifiOff,
                                    contentDescription = null,
                                    tint = CrimsonHeart,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "Same-Wi-Fi Required",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmParchment
                                )
                                Text(
                                    text = "Multiplayer only operates when devices share the same Wi-Fi network. Connect to Wi-Fi and tap refresh.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedLichen
                                )
                            }
                        }
                    } else if (uiState.discoveredHosts.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                if (uiState.isScanning) {
                                    CircularProgressIndicator(
                                        color = MossEmerald,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = "Listening for BlockWild hosts on ${uiState.wifiStatus.localIpv4}/${uiState.wifiStatus.prefixLength}...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarmParchment
                                )
                                Text(
                                    text = "Have another player tap Host on the same Wi-Fi router, or enter their Wi-Fi IP on the left.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedLichen
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.discoveredHosts, key = { it.hostId }) { host ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MossStoneSurface),
                                    border = BorderStroke(1.dp, MossEmerald.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lan_host_card_${host.hostId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = host.worldName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = WarmParchment,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Host: ${host.hostName} • ${host.gameMode.label} • ${host.playerCount}/${host.maxPlayers} Players",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SunlitAmber
                                            )
                                            Text(
                                                text = "${host.hostIp}:${host.tcpPort} • Same Wi-Fi Verified",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedLichen
                                            )
                                        }
                                        Button(
                                            onClick = { onJoinHost(host.hostIp, host.tcpPort, playerName) },
                                            enabled = !isConnecting,
                                            colors = ButtonDefaults.buttonColors(containerColor = MossEmerald),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("join_host_${host.hostId}")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Join")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
