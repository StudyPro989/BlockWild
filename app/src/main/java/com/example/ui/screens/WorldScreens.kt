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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.WorldEntity
import com.example.engine.player.Difficulty
import com.example.engine.player.GameMode
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MossStoneSurface
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.SlateTimber
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment
import java.text.DateFormat
import java.util.Date
import kotlin.random.Random

@Composable
fun ScreenTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("screen_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = WarmParchment
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = WarmParchment
            )
        }
        trailing()
    }
}

@Composable
fun CreateWorldScreen(
    submitLabel: String? = null,
    onBack: () -> Unit,
    onCreateWorld: (name: String, seed: String, mode: GameMode, difficulty: Difficulty) -> Unit
) {
    var worldName by remember { mutableStateOf("") }
    var seedText by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(GameMode.SURVIVAL) }
    var selectedDifficulty by remember { mutableStateOf(Difficulty.STANDARD) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        ScreenTopBar(
            title = stringResource(R.string.create_world_title),
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Left: Name & Seed
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTimber),
                border = BorderStroke(1.dp, StoneBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = worldName,
                        onValueChange = { worldName = it },
                        label = { Text(stringResource(R.string.world_name_label)) },
                        placeholder = { Text(stringResource(R.string.world_name_placeholder)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MossEmerald,
                            unfocusedBorderColor = StoneBorder,
                            focusedTextColor = WarmParchment,
                            unfocusedTextColor = WarmParchment
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("world_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = seedText,
                            onValueChange = { seedText = it },
                            label = { Text(stringResource(R.string.world_seed_label)) },
                            placeholder = { Text(stringResource(R.string.world_seed_hint)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MossEmerald,
                                unfocusedBorderColor = StoneBorder,
                                focusedTextColor = WarmParchment,
                                unfocusedTextColor = WarmParchment
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("world_seed_input")
                        )
                        OutlinedButton(
                            onClick = { seedText = Random.nextInt(100000, 99999999).toString() },
                            border = BorderStroke(1.dp, StoneBorder),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("randomize_seed_button")
                        ) {
                            Icon(Icons.Filled.Casino, contentDescription = stringResource(R.string.randomize_seed), tint = SunlitAmber)
                        }
                    }
                }
            }

            // Right: Mode, Difficulty & Launch
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTimber),
                border = BorderStroke(1.dp, StoneBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.game_mode_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmParchment
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GameMode.entries.forEach { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MossEmerald,
                                    selectedLabelColor = WarmParchment
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("mode_chip_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.difficulty_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmParchment
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Difficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = selectedDifficulty == diff,
                                onClick = { selectedDifficulty = diff },
                                label = { Text(diff.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SunlitAmber,
                                    selectedLabelColor = DeepObsidian
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("difficulty_chip_${diff.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = { onCreateWorld(worldName, seedText, selectedMode, selectedDifficulty) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MossEmerald,
                            contentColor = WarmParchment
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("enter_world_button")
                    ) {
                        Icon(Icons.Filled.Explore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(submitLabel ?: stringResource(R.string.launch_world), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun MyWorldsScreen(
    worlds: List<WorldEntity>,
    onBack: () -> Unit,
    onCreateWorld: () -> Unit,
    onPlayWorld: (String) -> Unit,
    onHostWorld: ((String) -> Unit)? = null,
    onRenameWorld: (String, String) -> Unit,
    onDeleteWorld: (String) -> Unit
) {
    var renamingTarget by remember { mutableStateOf<WorldEntity?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deletingTarget by remember { mutableStateOf<WorldEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        ScreenTopBar(
            title = stringResource(R.string.my_worlds_title),
            onBack = onBack,
            trailing = {
                Button(
                    onClick = onCreateWorld,
                    colors = ButtonDefaults.buttonColors(containerColor = MossEmerald),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("worlds_create_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.menu_create_world))
                }
            }
        )

        if (worlds.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateTimber),
                    border = BorderStroke(1.dp, StoneBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = SunlitAmber,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(stringResource(R.string.no_worlds_title), style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.no_worlds_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLichen
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(worlds, key = { it.worldId }) { world ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SlateTimber),
                        border = BorderStroke(1.dp, StoneBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("world_card_${world.worldId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = world.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = WarmParchment,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        color = MossStoneSurface,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "${world.gameMode} • ${world.difficulty}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SunlitAmber,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = "Seed ${world.seed} • ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(world.lastPlayedAt))}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedLichen
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        renamingTarget = world
                                        renameInput = world.name
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("rename_world_${world.worldId}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_rename), tint = MutedLichen)
                                }
                                IconButton(
                                    onClick = { deletingTarget = world },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_world_${world.worldId}")
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete), tint = CrimsonHeart)
                                }
                                if (onHostWorld != null) {
                                    OutlinedButton(
                                        onClick = { onHostWorld(world.worldId) },
                                        border = BorderStroke(1.dp, SunlitAmber.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("host_world_${world.worldId}")
                                    ) {
                                        Icon(Icons.Filled.Lan, contentDescription = null, tint = SunlitAmber, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Host", color = SunlitAmber)
                                    }
                                }
                                Button(
                                    onClick = { onPlayWorld(world.worldId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MossEmerald),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("play_world_${world.worldId}")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.action_continue))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renamingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            title = { Text(stringResource(R.string.rename_world_title)) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.world_name_label)) }
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameWorld(target.worldId, renameInput)
                    renamingTarget = null
                }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    deletingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingTarget = null },
            title = { Text(stringResource(R.string.confirm_delete_title)) },
            text = { Text(stringResource(R.string.confirm_delete_body, target.name)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonHeart),
                    onClick = {
                        onDeleteWorld(target.worldId)
                        deletingTarget = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        ScreenTopBar(title = stringResource(R.string.about_title), onBack = onBack)

        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTimber),
                border = BorderStroke(1.dp, StoneBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("PHASES 1 – 7 — IMPLEMENTED", style = MaterialTheme.typography.labelSmall, color = MossEmerald)
                    Text("Engine, Bosses, Audio & Same-Wi-Fi LAN", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "• OpenGL ES 3.0 chunks with greedy meshing, frustum culling & deep fog\n" +
                            "• 10 Overland Biomes, Crystal Caves, Coral Reefs, Villages & Gateway Shrines\n" +
                            "• Ashen Depths, Void Expanse & Drowned Kingdom dimensions with Portals\n" +
                            "• Elderroot, Cinder Titan, Tide Sovereign & Voidwing bosses with Altars & Relics\n" +
                            "• Procedural SFX & adaptive ambient audio, dynamic weather & 3D particle bursts\n" +
                            "• Same-Wi-Fi LAN multiplayer with live pose, skin, block sync & quick chat",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = SlateTimber),
                border = BorderStroke(1.dp, StoneBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("ALL 7 PHASES COMPLETE", style = MaterialTheme.typography.labelSmall, color = SunlitAmber)
                    Text("Console & Local Wi-Fi Architecture", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "• Phase 7 enforces strict Same-Wi-Fi IPv4 subnet verification (cellular/WAN blocked)\n" +
                            "• Real-time 3D teammate avatars with custom skins & 3D weapon viewmodels\n" +
                            "• Full dual-stick gamepad, trigger & TV HUD support + Minecraft-style crafting",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedLichen
                    )
                }
            }
        }
    }
}
