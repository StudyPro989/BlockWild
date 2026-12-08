package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.multiplayer.MultiplayerRole
import com.example.engine.player.GameMode
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory
import com.example.engine.player.PlayerSkin
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.SlateTimber
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

@Composable
fun InventoryModal(
    gameMode: GameMode,
    inventory: PlayerInventory,
    slots: List<ItemStack?>,
    selectedHotbarSlot: Int,
    health: Int,
    hunger: Int,
    selectedSkin: PlayerSkin = PlayerSkin.RANGER,
    onSwapSlots: (Int, Int) -> Unit,
    onAssignCreativeItemId: (Int, Int) -> Unit,
    onClearSlot: (Int) -> Unit,
    onSelectHotbarSlot: (Int) -> Unit,
    onInventoryMutated: () -> Unit,
    onOpenSkinWardrobe: () -> Unit = {},
    onClose: () -> Unit
) {
    if (gameMode == GameMode.CREATIVE) {
        MinecraftCreativeInventoryModal(
            slots = slots,
            selectedHotbarSlot = selectedHotbarSlot,
            onSwapSlots = onSwapSlots,
            onAssignCreativeItemId = onAssignCreativeItemId,
            onClearSlot = onClearSlot,
            onSelectHotbarSlot = onSelectHotbarSlot,
            onClose = onClose
        )
    } else {
        MinecraftCraftingInventoryModal(
            isWorkbench = false,
            openRecipeBookInitially = false,
            inventory = inventory,
            inventorySnapshot = slots,
            selectedHotbarSlot = selectedHotbarSlot,
            health = health,
            hunger = hunger,
            selectedSkin = selectedSkin,
            onSelectHotbarSlot = onSelectHotbarSlot,
            onInventoryMutated = onInventoryMutated,
            onOpenSkinWardrobe = onOpenSkinWardrobe,
            onClose = onClose
        )
    }
}

@Composable
fun InventorySlotBox(
    stack: ItemStack?,
    selected: Boolean,
    accentAmber: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    MinecraftSlotBox(
        stack = stack,
        selected = selected,
        accentAmber = accentAmber,
        onTap = onClick,
        modifier = modifier
    )
}

@Composable
fun PauseModal(
    worldName: String,
    currentMode: GameMode,
    multiplayerRole: MultiplayerRole = MultiplayerRole.OFFLINE,
    isSameWifiReady: Boolean = false,
    lanStatusBanner: String? = null,
    onToggleLanHost: () -> Unit = {},
    onResume: () -> Unit,
    onSaveWorld: () -> Unit,
    onToggleMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val nextMode = if (currentMode == GameMode.SURVIVAL) GameMode.CREATIVE else GameMode.SURVIVAL
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateTimber),
            border = BorderStroke(1.5.dp, StoneBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(min = 320.dp, max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.pause_title), style = MaterialTheme.typography.headlineMedium)
                Text(worldName, style = MaterialTheme.typography.bodyMedium, color = SunlitAmber)

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = MossEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_resume_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_resume))
                }

                OutlinedButton(
                    onClick = onSaveWorld,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, tint = SunlitAmber)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_save_world), color = WarmParchment)
                }

                OutlinedButton(
                    onClick = onToggleMode,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_toggle_mode_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = MossEmerald)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_toggle_mode, nextMode.label), color = WarmParchment)
                }

                OutlinedButton(
                    onClick = onToggleLanHost,
                    enabled = multiplayerRole != MultiplayerRole.OFFLINE || isSameWifiReady,
                    border = BorderStroke(
                        1.dp,
                        if (multiplayerRole != MultiplayerRole.OFFLINE) MossEmerald else StoneBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_lan_button")
                ) {
                    Icon(
                        Icons.Filled.Lan,
                        contentDescription = null,
                        tint = if (multiplayerRole != MultiplayerRole.OFFLINE || isSameWifiReady) SunlitAmber else MutedLichen
                    )
                    Spacer(Modifier.width(8.dp))
                    val lanLabel = when (multiplayerRole) {
                        MultiplayerRole.HOST -> "Stop Wi-Fi Hosting"
                        MultiplayerRole.CLIENT -> "Disconnect Wi-Fi Session"
                        MultiplayerRole.OFFLINE -> if (isSameWifiReady) "Open to Same Wi-Fi" else "Same Wi-Fi Required for LAN"
                    }
                    Text(lanLabel, color = WarmParchment)
                }

                if (lanStatusBanner != null) {
                    Text(
                        text = lanStatusBanner,
                        style = MaterialTheme.typography.labelSmall,
                        color = MossEmerald
                    )
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, tint = MutedLichen)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_settings), color = WarmParchment)
                }

                OutlinedButton(
                    onClick = onExitToMenu,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_exit_button")
                ) {
                    Icon(Icons.Filled.ExitToApp, contentDescription = null, tint = MutedLichen)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_exit), color = WarmParchment)
                }
            }
        }
    }
}
