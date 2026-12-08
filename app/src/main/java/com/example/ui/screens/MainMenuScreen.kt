package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.WorldEntity
import com.example.engine.player.PlayerSkin
import com.example.ui.components.PlayerSkinPreviewCanvas
import com.example.ui.components.PlayerSkinWardrobeModal
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.HudGlass
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MossStoneSurface
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment
import java.text.DateFormat
import java.util.Date

@Composable
fun MainMenuScreen(
    latestWorld: WorldEntity?,
    worldCount: Int,
    selectedSkin: PlayerSkin = PlayerSkin.RANGER,
    onSelectSkin: (PlayerSkin) -> Unit = {},
    onContinueLatest: (String) -> Unit,
    onCreateWorld: () -> Unit,
    onMyWorlds: () -> Unit,
    onMultiplayer: () -> Unit = {},
    onSettings: () -> Unit,
    onAbout: () -> Unit
) {
    var showWardrobe by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize()) {
        // Dusk frontier artwork backdrop
        Image(
            painter = painterResource(id = R.drawable.img_menu_frontier_1796582422160),
            contentDescription = stringResource(R.string.cd_backdrop),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Atmospheric directional vignette so menu typography stays razor-sharp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            DeepObsidian.copy(alpha = 0.92f),
                            DeepObsidian.copy(alpha = 0.70f),
                            DeepObsidian.copy(alpha = 0.38f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Primary Navigation Column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MossStoneSurface)
                            .border(1.5.dp, SunlitAmber.copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terrain,
                            contentDescription = null,
                            tint = SunlitAmber,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.brand_title),
                            style = MaterialTheme.typography.displayLarge,
                            color = WarmParchment
                        )
                        Text(
                            text = stringResource(R.string.brand_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = SunlitAmber
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Primary CTA: Continue latest world OR Start New World
                if (latestWorld != null) {
                    Button(
                        onClick = { onContinueLatest(latestWorld.worldId) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MossEmerald,
                            contentColor = WarmParchment
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                            .height(52.dp)
                            .testTag("menu_play_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.menu_play)}: ${latestWorld.name}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    Button(
                        onClick = onCreateWorld,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MossEmerald,
                            contentColor = WarmParchment
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                            .height(52.dp)
                            .testTag("menu_start_new_button")
                    ) {
                        Icon(Icons.Filled.Explore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.menu_new_adventure),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCreateWorld,
                        border = BorderStroke(1.dp, StoneBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = HudGlass,
                            contentColor = WarmParchment
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("menu_create_world_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.menu_create_world), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onMyWorlds,
                        border = BorderStroke(1.dp, StoneBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = HudGlass,
                            contentColor = WarmParchment
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("menu_my_worlds_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${stringResource(R.string.menu_my_worlds)} ($worldCount)", maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onMultiplayer,
                    border = BorderStroke(1.dp, MossEmerald.copy(alpha = 0.8f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MossStoneSurface.copy(alpha = 0.88f),
                        contentColor = WarmParchment
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp)
                        .height(48.dp)
                        .testTag("menu_multiplayer_button")
                ) {
                    Icon(Icons.Filled.Lan, contentDescription = null, tint = MossEmerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.menu_multiplayer), maxLines = 1)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 360.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSettings,
                        border = BorderStroke(1.dp, StoneBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = HudGlass,
                            contentColor = WarmParchment
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("menu_settings_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.menu_settings), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onAbout,
                        border = BorderStroke(1.dp, StoneBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = HudGlass,
                            contentColor = MutedLichen
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("menu_about_button")
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.menu_about), maxLines = 1)
                    }
                }
            }

            // Right Column: Frontier Summary + Explorer Skin Wardrobe Card
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .widthIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = HudGlass),
                    border = BorderStroke(1.dp, StoneBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (latestWorld != null) "LAST EXPEDITION" else "FRONTIER SANDBOX",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunlitAmber
                        )
                        if (latestWorld != null) {
                            Text(
                                text = latestWorld.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = WarmParchment,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = MossEmerald.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, MossEmerald.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = latestWorld.gameMode,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmParchment,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, StoneBorder)
                                ) {
                                    Text(
                                        text = "Seed ${latestWorld.seed}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedLichen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Last played: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(latestWorld.lastPlayedAt))}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedLichen
                            )
                        } else {
                            Text(
                                text = "Procedural 3D Sandbox",
                                style = MaterialTheme.typography.titleLarge,
                                color = WarmParchment,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Mine deep ores, craft gear, trade with frontier settlers, open portals, and customize your explorer skin.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedLichen
                            )
                        }
                    }
                }

                // Player Skin Preview + Wardrobe Trigger Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = HudGlass),
                    border = BorderStroke(1.dp, SunlitAmber.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 50.dp, height = 74.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(DeepObsidian.copy(alpha = 0.8f))
                                .border(1.dp, StoneBorder, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayerSkinPreviewCanvas(
                                skin = selectedSkin,
                                modifier = Modifier.size(width = 40.dp, height = 64.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "EXPLORER SKIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = SunlitAmber
                            )
                            Text(
                                text = selectedSkin.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = WarmParchment,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedSkin.tagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedLichen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { showWardrobe = true },
                            border = BorderStroke(1.dp, SunlitAmber),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MossStoneSurface,
                                contentColor = SunlitAmber
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("menu_skin_button")
                        ) {
                            Icon(Icons.Filled.Checkroom, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Skins")
                        }
                    }
                }
            }
        }

        if (showWardrobe) {
            PlayerSkinWardrobeModal(
                currentSkin = selectedSkin,
                onSelectSkin = onSelectSkin,
                onClose = { showWardrobe = false }
            )
        }
    }
}
