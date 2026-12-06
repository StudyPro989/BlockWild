package com.example.ui.screens

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.settings.GameSettings
import com.example.data.settings.GraphicsPreset
import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.player.GameMode
import com.example.engine.player.InputSnapshot
import com.example.engine.player.PlayerInventory
import com.example.engine.world.ActiveStation
import com.example.engine.world.WorldEngine
import com.example.ui.components.ChestModal
import com.example.ui.components.CraftingModal
import com.example.ui.components.FurnaceModal
import com.example.ui.components.InventoryModal
import com.example.ui.components.ItemStackIcon
import com.example.ui.components.LookDragSurface
import com.example.ui.components.NpcDialogueAndTradeModal
import com.example.ui.components.PauseModal
import com.example.ui.components.RespawnModal
import com.example.ui.components.VirtualJoystick
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.HarvestGold
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudSlotBg
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

@Composable
fun GamePlayScreen(
    engine: WorldEngine,
    settings: GameSettings,
    saveBannerVisible: Boolean,
    onSaveWorld: () -> Unit,
    onApplyPreset: (GraphicsPreset) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onExitToMenu: () -> Unit
) {
    val hud by engine.hudState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showPause by remember { mutableStateOf(false) }
    var showInventory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    var joyForward by remember { mutableFloatStateOf(0f) }
    var joyStrafe by remember { mutableFloatStateOf(0f) }
    var jumpHeld by remember { mutableStateOf(false) }
    var sneakToggled by remember { mutableStateOf(false) }
    var breakHeld by remember { mutableStateOf(false) }

    fun pushInputs() {
        engine.updateInput(
            InputSnapshot(
                moveForward = joyForward,
                moveStrafe = joyStrafe,
                jumpHeld = jumpHeld,
                sneakHeld = sneakToggled,
                isBreaking = breakHeld
            )
        )
    }

    LaunchedEffect(showPause, showInventory, showSettings, hud.activeStation, hud.isDead) {
        val paused = showPause || showInventory || showSettings || hud.activeStation != null || hud.isDead
        engine.isPaused = paused
        if (paused) {
            joyForward = 0f
            joyStrafe = 0f
            jumpHeld = false
            breakHeld = false
            pushInputs()
        }
    }

    BackHandler {
        when {
            showSettings -> showSettings = false
            hud.activeStation != null -> engine.closeStation()
            showInventory -> showInventory = false
            showPause -> showPause = false
            else -> showPause = true
        }
    }

    val glView = remember(engine) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            preserveEGLContextOnPause = true
            setRenderer(engine.renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    onSaveWorld()
                    glView.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        Row(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.weight(0.45f))
            LookDragSurface(
                onLookDelta = { dx, dy -> engine.addLookDelta(dx, dy) },
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .testTag("look_drag_surface")
            )
        }

        // Center Crosshair, Target Name & Hint
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(modifier = Modifier.size(20.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val arm = 7.dp.toPx()
                    drawLine(WarmParchment.copy(alpha = 0.85f), Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), strokeWidth = 2.dp.toPx())
                    drawLine(WarmParchment.copy(alpha = 0.85f), Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), strokeWidth = 2.dp.toPx())
                }
                hud.targetLabel?.let { label ->
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, StoneBorder)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmParchment
                            )
                            hud.targetHint?.let { hint ->
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SunlitAmber
                                )
                            }
                        }
                    }
                }
            }
        }

        // Safe-Area Landscape HUD Layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (hud.gameMode == GameMode.SURVIVAL) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusBarPill(label = "HP", value = hud.health, max = 20, fillColor = CrimsonHeart)
                        StatusBarPill(label = "FOOD", value = hud.hunger, max = 20, fillColor = HarvestGold)
                    }
                }
                if (settings.showCoordinates) {
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StoneBorder)
                    ) {
                        Text(
                            text = "XYZ ${hud.playerX}, ${hud.playerY}, ${hud.playerZ} • ${hud.biomeLabel} • ${hud.timePhaseLabel} • ${hud.fps} FPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmParchment,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hud.gameMode == GameMode.CREATIVE) {
                    Surface(
                        color = if (hud.isFlying) SunlitAmber else HudGlass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StoneBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { engine.toggleFlight() }
                            .testTag("hud_fly_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.FlightTakeoff,
                                contentDescription = stringResource(R.string.hud_fly),
                                tint = if (hud.isFlying) DeepObsidian else WarmParchment,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.hud_fly),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.isFlying) DeepObsidian else WarmParchment
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { engine.toggleCameraMode() },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (hud.isThirdPerson) MossEmerald else HudGlass)
                        .border(1.dp, StoneBorder, RoundedCornerShape(10.dp))
                        .testTag("hud_camera_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = stringResource(R.string.cd_camera_toggle),
                        tint = WarmParchment
                    )
                }

                IconButton(
                    onClick = { showPause = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(HudGlass)
                        .border(1.dp, StoneBorder, RoundedCornerShape(10.dp))
                        .testTag("hud_pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = stringResource(R.string.cd_pause),
                        tint = WarmParchment
                    )
                }
            }

            AnimatedVisibility(
                visible = saveBannerVisible,
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Surface(
                    color = MossEmerald,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.world_saved_banner),
                        style = MaterialTheme.typography.labelLarge,
                        color = WarmParchment,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            val scaledJoy = (128f * settings.hudScale).dp
            VirtualJoystick(
                size = scaledJoy,
                onMoveVector = { fwd, strafe ->
                    joyForward = fwd
                    joyStrafe = strafe
                    pushInputs()
                },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 4.dp)
            )

            // Bottom-Center: 8-Slot Hotbar + Craft & Inventory Buttons
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .background(HudGlass, RoundedCornerShape(12.dp))
                    .border(1.dp, StoneBorder, RoundedCornerShape(12.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (slot in 0 until PlayerInventory.HOTBAR_SIZE) {
                    val stack = hud.inventorySlots.getOrNull(slot)
                    val isSelected = hud.selectedHotbarSlot == slot
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(HudSlotBg)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) SunlitAmber else StoneBorder,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { engine.selectHotbarSlot(slot) }
                            .testTag("hotbar_slot_$slot"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (stack != null) {
                            ItemStackIcon(stack = stack, size = 26.dp)
                            if (hud.gameMode == GameMode.SURVIVAL && stack.maxStack > 1) {
                                Text(
                                    text = stack.count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmParchment,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 2.dp)
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { engine.openHandCrafting() },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SunlitAmber.copy(alpha = 0.85f))
                        .testTag("hud_craft_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Build,
                        contentDescription = "Open Crafting",
                        tint = DeepObsidian
                    )
                }

                IconButton(
                    onClick = { showInventory = true },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MossEmerald.copy(alpha = 0.85f))
                        .testTag("hud_inventory_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Backpack,
                        contentDescription = stringResource(R.string.cd_inventory),
                        tint = WarmParchment
                    )
                }
            }

            // Bottom-Right: Break (Hold), Place/Eat/Open (Tap), Jump (Hold), Sneak (Toggle)
            val btnSize = (58f * settings.hudScale).dp
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldActionButton(
                        label = stringResource(R.string.hud_break),
                        size = btnSize,
                        accentColor = CrimsonHeart,
                        progress = hud.breakProgress,
                        onHoldChanged = { held ->
                            breakHeld = held
                            pushInputs()
                        },
                        modifier = Modifier.testTag("hud_break_button")
                    )

                    TapActionButton(
                        label = hud.primaryActionLabel,
                        size = btnSize,
                        accentColor = if (hud.primaryActionLabel == "OPEN" || hud.primaryActionLabel == "TALK" || hud.primaryActionLabel == "TRADE") SunlitAmber else MossEmerald,
                        onTap = { engine.requestPlaceBlock() },
                        modifier = Modifier.testTag("hud_place_button")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TapActionButton(
                        label = stringResource(R.string.hud_sneak),
                        size = btnSize,
                        accentColor = if (sneakToggled) SunlitAmber else StoneBorder,
                        highlighted = sneakToggled,
                        onTap = {
                            sneakToggled = !sneakToggled
                            pushInputs()
                        },
                        modifier = Modifier.testTag("hud_sneak_button")
                    )

                    HoldActionButton(
                        label = stringResource(R.string.hud_jump),
                        size = btnSize,
                        accentColor = SunlitAmber,
                        progress = 0f,
                        onHoldChanged = { held ->
                            jumpHeld = held
                            pushInputs()
                        },
                        modifier = Modifier.testTag("hud_jump_button")
                    )
                }
            }
        }

        if (hud.isLoadingInitialChunks) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepObsidian.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = SunlitAmber, modifier = Modifier.size(24.dp))
                    Text(
                        text = "Generating ${hud.worldName}...",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmParchment
                    )
                }
            }
        }

        if (showInventory) {
            InventoryModal(
                gameMode = hud.gameMode,
                slots = hud.inventorySlots,
                selectedHotbarSlot = hud.selectedHotbarSlot,
                onSwapSlots = { a, b -> engine.swapInventorySlots(a, b) },
                onAssignCreativeItemId = { itemId, slot ->
                    val b = BlockType.fromItemId(itemId)
                    if (b != null) {
                        engine.assignCreativeBlockToSlot(b, slot)
                    } else {
                        ItemType.fromId(itemId)?.let { engine.assignCreativeItemToSlot(it, slot) }
                    }
                },
                onSelectHotbarSlot = { slot -> engine.selectHotbarSlot(slot) },
                onClose = { showInventory = false }
            )
        }

        when (val station = hud.activeStation) {
            ActiveStation.HandCraft -> {
                CraftingModal(
                    isWorkbench = false,
                    inventory = engine.inventory,
                    inventorySnapshot = hud.inventorySlots,
                    onCraft = { engine.craftRecipe(it) },
                    onClose = { engine.closeStation() }
                )
            }
            ActiveStation.Workbench -> {
                CraftingModal(
                    isWorkbench = true,
                    inventory = engine.inventory,
                    inventorySnapshot = hud.inventorySlots,
                    onCraft = { engine.craftRecipe(it) },
                    onClose = { engine.closeStation() }
                )
            }
            is ActiveStation.Furnace -> {
                FurnaceModal(
                    pos = station.pos,
                    engine = engine,
                    tickVersion = hud.stationTickVersion,
                    inventorySlots = hud.inventorySlots,
                    onClose = { engine.closeStation() }
                )
            }
            is ActiveStation.Chest -> {
                ChestModal(
                    pos = station.pos,
                    engine = engine,
                    tickVersion = hud.stationTickVersion,
                    inventorySlots = hud.inventorySlots,
                    onClose = { engine.closeStation() }
                )
            }
            is ActiveStation.NpcTalk -> {
                NpcDialogueAndTradeModal(
                    species = station.species,
                    profession = station.profession,
                    inventorySlots = hud.inventorySlots,
                    onTrade = { offer -> engine.executeTrade(offer) },
                    onClose = { engine.closeStation() }
                )
            }
            null -> Unit
        }

        if (hud.playerHurtFlash) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CrimsonHeart.copy(alpha = 0.22f))
            )
        }

        if (hud.isDead) {
            RespawnModal(
                worldName = hud.worldName,
                onRespawn = { engine.respawnPlayer() },
                onExitToMenu = onExitToMenu
            )
        }

        if (showPause && !showSettings) {
            PauseModal(
                worldName = hud.worldName,
                currentMode = hud.gameMode,
                onResume = { showPause = false },
                onSaveWorld = onSaveWorld,
                onToggleMode = { engine.toggleGameMode() },
                onOpenSettings = { showSettings = true },
                onExitToMenu = onExitToMenu
            )
        }

        if (showSettings) {
            SettingsScreen(
                settings = settings,
                onApplyPreset = onApplyPreset,
                onUpdateSettings = onUpdateSettings,
                onBack = { showSettings = false }
            )
        }
    }
}

@Composable
private fun StatusBarPill(
    label: String,
    value: Int,
    max: Int,
    fillColor: Color
) {
    Surface(
        color = HudGlass,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, StoneBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedLichen)
            Box(
                modifier = Modifier
                    .width(68.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(DeepObsidian)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((value.toFloat() / max.toFloat()).coerceIn(0f, 1f))
                        .background(fillColor)
                )
            }
            Text("$value", style = MaterialTheme.typography.labelSmall, color = WarmParchment)
        }
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    size: Dp,
    accentColor: Color,
    progress: Float,
    onHoldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) accentColor.copy(alpha = 0.65f) else HudGlass)
            .border(1.5.dp, accentColor, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onHoldChanged(true)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                    } while (true)
                    pressed = false
                    onHoldChanged(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (progress > 0.02f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = SunlitAmber,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = WarmParchment
        )
    }
}

@Composable
private fun TapActionButton(
    label: String,
    size: Dp,
    accentColor: Color,
    highlighted: Boolean = false,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (highlighted) accentColor.copy(alpha = 0.5f) else HudGlass)
            .border(1.5.dp, accentColor, CircleShape)
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = WarmParchment
        )
    }
}
