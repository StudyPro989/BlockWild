package com.example.ui.screens

import android.content.Context
import android.hardware.input.InputManager
import android.opengl.GLSurfaceView
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.GameplayControllerListener
import com.example.R
import com.example.data.settings.ConsoleHudMode
import com.example.data.settings.GameSettings
import com.example.data.settings.GraphicsPreset
import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.creature.BossHudState
import com.example.engine.multiplayer.LanChatMessage
import com.example.engine.multiplayer.MultiplayerRole
import com.example.engine.player.ConsoleControllerActions
import com.example.engine.player.GameMode
import com.example.engine.player.GamepadInputHandler
import com.example.engine.player.InputSnapshot
import com.example.engine.player.PlayerInventory
import com.example.engine.player.PlayerSkin
import com.example.engine.world.ActiveStation
import com.example.engine.world.WorldEngine
import com.example.ui.components.ChestModal
import com.example.ui.components.CraftingModal
import com.example.ui.components.FurnaceModal
import com.example.ui.components.InventoryModal
import com.example.ui.components.ItemStackIcon
import com.example.ui.components.LookDragSurface
import com.example.ui.components.McHotbarBg
import com.example.ui.components.McPanelBevelDark
import com.example.ui.components.McPanelBevelLight
import com.example.ui.components.McSlotLightEdge
import com.example.ui.components.McSlotRecessedBg
import com.example.ui.components.McSlotShadowEdge
import com.example.ui.components.NpcDialogueAndTradeModal
import com.example.ui.components.PauseModal
import com.example.ui.components.PlayerSkinWardrobeModal
import com.example.ui.components.RespawnModal
import com.example.ui.components.VirtualJoystick
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.HarvestGold
import com.example.ui.theme.HudGlass
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment
import kotlinx.coroutines.delay

@Composable
fun GamePlayScreen(
    engine: WorldEngine,
    settings: GameSettings,
    saveBannerVisible: Boolean,
    onSaveWorld: () -> Unit,
    onApplyPreset: (GraphicsPreset) -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onToggleLanHost: () -> Unit = {},
    onSendLanChat: (String) -> Unit = {},
    onRegisterControllerListener: (GameplayControllerListener?) -> Unit = {},
    onExitToMenu: () -> Unit
) {
    val hud by engine.hudState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showPause by remember { mutableStateOf(false) }
    var showInventory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showSkinWardrobe by remember { mutableStateOf(false) }
    var showLanChat by remember { mutableStateOf(false) }
    val selectedSkin = remember(settings.selectedSkinId) { PlayerSkin.fromId(settings.selectedSkinId) }

    var gamepadConnected by remember { mutableStateOf(GamepadInputHandler.hasConnectedGamepad(context)) }
    val gamepadHandler = remember { GamepadInputHandler() }
    val isConsoleHud = when (settings.consoleHudMode) {
        ConsoleHudMode.CONSOLE -> true
        ConsoleHudMode.TOUCH -> false
        ConsoleHudMode.AUTO -> gamepadConnected
    }

    val heldStack = hud.inventorySlots.getOrNull(hud.selectedHotbarSlot)
    var showHeldItemToast by remember { mutableStateOf(false) }
    LaunchedEffect(hud.selectedHotbarSlot, heldStack?.itemId) {
        if (heldStack != null) {
            showHeldItemToast = true
            delay(1800L)
            showHeldItemToast = false
        } else {
            showHeldItemToast = false
        }
    }

    var joyForward by remember { mutableFloatStateOf(0f) }
    var joyStrafe by remember { mutableFloatStateOf(0f) }
    var jumpHeld by remember { mutableStateOf(false) }
    var padJumpHeld by remember { mutableStateOf(false) }
    var sneakToggled by remember { mutableStateOf(false) }
    var breakHeld by remember { mutableStateOf(false) }
    var padBreakHeld by remember { mutableStateOf(false) }
    var fireHeld by remember { mutableStateOf(false) }
    var padFireHeld by remember { mutableStateOf(false) }

    fun pushInputs() {
        val axes = gamepadHandler.currentAxes()
        engine.updateInput(
            InputSnapshot(
                moveForward = (joyForward + axes.moveForward).coerceIn(-1f, 1f),
                moveStrafe = (joyStrafe + axes.moveStrafe).coerceIn(-1f, 1f),
                jumpHeld = jumpHeld || padJumpHeld,
                sneakHeld = sneakToggled,
                isBreaking = breakHeld || padBreakHeld,
                isFiring = fireHeld || padFireHeld
            )
        )
        engine.setGamepadLookInput(axes.lookYaw, axes.lookPitch)
    }

    val isGameplayActive = !showPause && !showInventory && !showSettings && !showSkinWardrobe && !showLanChat && hud.activeStation == null && !hud.isDead
    val gameplayActiveState by rememberUpdatedState(isGameplayActive)

    LaunchedEffect(isGameplayActive) {
        val paused = !isGameplayActive
        engine.isPaused = paused
        if (paused) {
            joyForward = 0f
            joyStrafe = 0f
            jumpHeld = false
            padJumpHeld = false
            breakHeld = false
            padBreakHeld = false
            fireHeld = false
            padFireHeld = false
            gamepadHandler.reset()
            engine.setGamepadLookInput(0f, 0f)
            pushInputs()
        }
    }

    val controllerActions = remember(engine) {
        object : ConsoleControllerActions {
            override fun onPrimaryActionTap() {
                engine.requestPlaceBlock()
            }

            override fun onFireChanged(held: Boolean) {
                padFireHeld = held
                pushInputs()
            }

            override fun onJumpChanged(held: Boolean) {
                padJumpHeld = held
                pushInputs()
            }

            override fun onBreakChanged(held: Boolean) {
                padBreakHeld = held
                pushInputs()
            }

            override fun onSneakToggle() {
                sneakToggled = !sneakToggled
                pushInputs()
            }

            override fun onHotbarStep(delta: Int) {
                engine.stepHotbarSlot(delta)
            }

            override fun onHotbarSelect(slot: Int) {
                engine.selectHotbarSlot(slot)
            }

            override fun onOpenInventory() {
                showInventory = true
            }

            override fun onOpenCrafting() {
                engine.openHandCrafting()
            }

            override fun onToggleCamera() {
                engine.toggleCameraMode()
            }

            override fun onToggleFlight() {
                engine.toggleFlight()
            }

            override fun onPauseOrBack() {
                when {
                    showLanChat -> showLanChat = false
                    showSkinWardrobe -> showSkinWardrobe = false
                    showSettings -> showSettings = false
                    hud.activeStation != null -> engine.closeStation()
                    showInventory -> showInventory = false
                    showPause -> showPause = false
                    else -> showPause = true
                }
            }
        }
    }

    DisposableEffect(context) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                gamepadConnected = GamepadInputHandler.hasConnectedGamepad(context)
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                gamepadConnected = GamepadInputHandler.hasConnectedGamepad(context)
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                gamepadConnected = GamepadInputHandler.hasConnectedGamepad(context)
            }
        }
        im?.registerInputDeviceListener(listener, null)
        onDispose {
            im?.unregisterInputDeviceListener(listener)
        }
    }

    DisposableEffect(engine, controllerActions) {
        val listener = object : GameplayControllerListener {
            override fun onGamepadKeyEvent(event: KeyEvent): Boolean {
                if (GamepadInputHandler.isGamepadDevice(event.device)) {
                    gamepadConnected = true
                }
                val handled = gamepadHandler.handleKeyEvent(event, gameplayActiveState, controllerActions)
                if (handled) pushInputs()
                return handled
            }

            override fun onGamepadMotionEvent(event: MotionEvent): Boolean {
                if (GamepadInputHandler.isGamepadDevice(event.device)) {
                    gamepadConnected = true
                }
                val handled = gamepadHandler.handleMotionEvent(event, gameplayActiveState, controllerActions)
                if (handled) pushInputs()
                return handled
            }
        }
        onRegisterControllerListener(listener)
        onDispose {
            onRegisterControllerListener(null)
            engine.setGamepadLookInput(0f, 0f)
        }
    }

    BackHandler {
        when {
            showLanChat -> showLanChat = false
            showSkinWardrobe -> showSkinWardrobe = false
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

        if (!isConsoleHud) {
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = HudGlass,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(hud.dimension.accentColorHex).copy(alpha = 0.85f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(hud.dimension.accentColorHex))
                            )
                            Text(
                                text = hud.dimension.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmParchment
                            )
                        }
                    }

                    if (hud.multiplayerRole != MultiplayerRole.OFFLINE) {
                        Surface(
                            color = MossEmerald.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MossEmerald),
                            modifier = Modifier
                                .clickable { showLanChat = true }
                                .testTag("hud_lan_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Wifi,
                                    contentDescription = "Same Wi-Fi LAN active",
                                    tint = MossEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                val rolePrefix = if (hud.multiplayerRole == MultiplayerRole.HOST) "HOST" else "WI-FI"
                                Text(
                                    text = "$rolePrefix • ${1 + hud.lanPeerCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmParchment
                                )
                            }
                        }
                    }

                    if (settings.showCoordinates) {
                        Surface(
                            color = HudGlass,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, StoneBorder)
                        ) {
                            Text(
                                text = "XYZ ${hud.playerX}, ${hud.playerY}, ${hud.playerZ} • ${hud.biomeLabel} • ${hud.timePhaseLabel} • ${hud.weatherLabel} • ${hud.fps} FPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmParchment,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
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

                if (hud.multiplayerRole != MultiplayerRole.OFFLINE) {
                    IconButton(
                        onClick = { showLanChat = true },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(HudGlass)
                            .border(1.dp, MossEmerald.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                            .testTag("hud_lan_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Chat,
                            contentDescription = "Open LAN Chat",
                            tint = MossEmerald
                        )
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

            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(visible = saveBannerVisible || hud.dimensionBanner != null) {
                    val bannerText = hud.dimensionBanner ?: stringResource(R.string.world_saved_banner)
                    val bannerColor = if (hud.dimensionBanner != null) {
                        Color(hud.dimension.accentColorHex)
                    } else {
                        MossEmerald
                    }
                    Surface(
                        color = bannerColor,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelLarge,
                            color = WarmParchment,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                hud.activeBoss?.let { boss ->
                    BossHealthBarOverlay(boss = boss)
                }
            }

            if (!isConsoleHud) {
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
            } else {
                ConsolePromptPill(
                    prompts = listOf("L-Stick" to "Move", "A" to "Jump", "B" to if (sneakToggled) "Stand" else "Sneak", "R3" to "Cam"),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 6.dp)
                        .testTag("console_hud_prompts")
                )
            }

            // Bottom-Center: Minecraft-Style Beveled Hotbar + Held Item Name / Ammo Toast + Craft/Pack Controls
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val gunAmmoCount = hud.heldGunAmmoCount
                val gunAmmoName = hud.heldGunAmmoName
                if (gunAmmoCount != null && gunAmmoName != null) {
                    val isEmpty = hud.gameMode == GameMode.SURVIVAL && gunAmmoCount <= 0
                    val ammoText = if (hud.gameMode == GameMode.CREATIVE) {
                        "$gunAmmoName: ∞"
                    } else {
                        "$gunAmmoName: $gunAmmoCount"
                    }
                    Surface(
                        color = DeepObsidian.copy(alpha = 0.84f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (isEmpty) CrimsonHeart else SunlitAmber.copy(alpha = 0.8f)),
                        modifier = Modifier.testTag("hud_gun_ammo_pill")
                    ) {
                        Text(
                            text = ammoText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isEmpty) CrimsonHeart else WarmParchment,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showHeldItemToast && heldStack != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    heldStack?.let { stack ->
                        Surface(
                            color = DeepObsidian.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, SunlitAmber.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("hotbar_item_toast")
                        ) {
                            Text(
                                text = stack.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = WarmParchment,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(McHotbarBg)
                        .drawBehind {
                            val stroke = 2.dp.toPx()
                            drawLine(McPanelBevelLight, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = stroke)
                            drawLine(McPanelBevelLight, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = stroke)
                            drawLine(McPanelBevelDark, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = stroke)
                            drawLine(McPanelBevelDark, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = stroke)
                        }
                        .border(1.5.dp, Color(0xFF0A0D0B), RoundedCornerShape(8.dp))
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isConsoleHud) {
                        BumperBadge(text = "LB")
                    }
                    for (slot in 0 until PlayerInventory.HOTBAR_SIZE) {
                        val stack = hud.inventorySlots.getOrNull(slot)
                        val isSelected = hud.selectedHotbarSlot == slot
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 48.dp else 44.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isSelected) Color(0xFF2B352D) else McSlotRecessedBg)
                                .drawBehind {
                                    val stroke = 1.8.dp.toPx()
                                    drawLine(McSlotShadowEdge, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = stroke)
                                    drawLine(McSlotShadowEdge, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = stroke)
                                    drawLine(McSlotLightEdge, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = stroke)
                                    drawLine(McSlotLightEdge, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = stroke)
                                }
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) WarmParchment else McSlotShadowEdge,
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .clickable { engine.selectHotbarSlot(slot) }
                                .padding(3.dp)
                                .testTag("hotbar_slot_$slot"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (slot + 1).toString(),
                                fontSize = 8.sp,
                                lineHeight = 8.sp,
                                color = if (isSelected) SunlitAmber else MutedLichen.copy(alpha = 0.5f),
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                            if (stack != null) {
                                ItemStackIcon(stack = stack, size = if (isSelected) 28.dp else 26.dp)
                                if (hud.gameMode == GameMode.SURVIVAL && stack.maxStack > 1 && stack.count > 1) {
                                    Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                                        Text(
                                            text = stack.count.toString(),
                                            fontSize = 11.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF0A0D0B),
                                            modifier = Modifier.offset(x = 1.dp, y = 1.dp)
                                        )
                                        Text(
                                            text = stack.count.toString(),
                                            fontSize = 11.sp,
                                            lineHeight = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = WarmParchment
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isConsoleHud) {
                        BumperBadge(text = "RB")
                    }

                    Spacer(Modifier.width(2.dp))

                    IconButton(
                        onClick = { engine.openHandCrafting() },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(SunlitAmber.copy(alpha = 0.88f))
                            .border(1.5.dp, Color(0xFF0A0D0B), RoundedCornerShape(5.dp))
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
                            .size(46.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MossEmerald.copy(alpha = 0.90f))
                            .border(1.5.dp, Color(0xFF0A0D0B), RoundedCornerShape(5.dp))
                            .testTag("hud_inventory_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Backpack,
                            contentDescription = stringResource(R.string.cd_inventory),
                            tint = WarmParchment
                        )
                    }
                }
            }

            // Bottom-Right: Touch action buttons OR Console action prompts
            if (!isConsoleHud) {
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

                        if (hud.primaryActionLabel == "FIRE") {
                            HoldActionButton(
                                label = "FIRE",
                                size = btnSize,
                                accentColor = SunlitAmber,
                                progress = 0f,
                                onHoldChanged = { held ->
                                    fireHeld = held
                                    if (held) engine.requestPlaceBlock()
                                    pushInputs()
                                },
                                modifier = Modifier.testTag("hud_place_button")
                            )
                        } else {
                            TapActionButton(
                                label = hud.primaryActionLabel,
                                size = btnSize,
                                accentColor = when (hud.primaryActionLabel) {
                                    "SUMMON" -> Color(0xFFD94A38L)
                                    "ENTER" -> Color(0xFF9947E8L)
                                    "OPEN", "TALK", "TRADE" -> SunlitAmber
                                    else -> MossEmerald
                                },
                                highlighted = hud.primaryActionLabel == "ENTER" || hud.primaryActionLabel == "SUMMON",
                                onTap = { engine.requestPlaceBlock() },
                                modifier = Modifier.testTag("hud_place_button")
                            )
                        }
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
            } else {
                ConsolePromptPill(
                    prompts = listOf(
                        "L2" to "Break",
                        "R2" to hud.primaryActionLabel,
                        "X" to "Craft",
                        "Y" to "Pack",
                        "Start" to "Pause"
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 6.dp)
                )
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
                inventory = engine.inventory,
                slots = hud.inventorySlots,
                selectedHotbarSlot = hud.selectedHotbarSlot,
                health = hud.health,
                hunger = hud.hunger,
                selectedSkin = selectedSkin,
                onSwapSlots = { a, b -> engine.swapInventorySlots(a, b) },
                onAssignCreativeItemId = { itemId, slot ->
                    val b = BlockType.fromItemId(itemId)
                    if (b != null) {
                        engine.assignCreativeBlockToSlot(b, slot)
                    } else {
                        ItemType.fromId(itemId)?.let { engine.assignCreativeItemToSlot(it, slot) }
                    }
                },
                onClearSlot = { slot -> engine.clearInventorySlot(slot) },
                onSelectHotbarSlot = { slot -> engine.selectHotbarSlot(slot) },
                onInventoryMutated = { engine.notifyInventoryMutated() },
                onOpenSkinWardrobe = { showSkinWardrobe = true },
                onClose = { showInventory = false }
            )
        }

        when (val station = hud.activeStation) {
            ActiveStation.HandCraft -> {
                CraftingModal(
                    isWorkbench = false,
                    inventory = engine.inventory,
                    inventorySnapshot = hud.inventorySlots,
                    selectedHotbarSlot = hud.selectedHotbarSlot,
                    health = hud.health,
                    hunger = hud.hunger,
                    selectedSkin = selectedSkin,
                    onSelectHotbarSlot = { slot -> engine.selectHotbarSlot(slot) },
                    onInventoryMutated = { engine.notifyInventoryMutated() },
                    onOpenSkinWardrobe = { showSkinWardrobe = true },
                    onClose = { engine.closeStation() }
                )
            }
            ActiveStation.Workbench -> {
                CraftingModal(
                    isWorkbench = true,
                    inventory = engine.inventory,
                    inventorySnapshot = hud.inventorySlots,
                    selectedHotbarSlot = hud.selectedHotbarSlot,
                    health = hud.health,
                    hunger = hud.hunger,
                    selectedSkin = selectedSkin,
                    onSelectHotbarSlot = { slot -> engine.selectHotbarSlot(slot) },
                    onInventoryMutated = { engine.notifyInventoryMutated() },
                    onOpenSkinWardrobe = { showSkinWardrobe = true },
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
                    selectedHotbarSlot = hud.selectedHotbarSlot,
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

        if (showSkinWardrobe) {
            PlayerSkinWardrobeModal(
                currentSkin = selectedSkin,
                onSelectSkin = { chosen ->
                    onUpdateSettings { it.copy(selectedSkinId = chosen.id) }
                },
                onClose = { showSkinWardrobe = false }
            )
        }

        if (hud.lightningFlash > 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = (hud.lightningFlash * 0.25f).coerceIn(0f, 0.28f)))
            )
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
                multiplayerRole = hud.multiplayerRole,
                isSameWifiReady = hud.isSameWifiReady,
                lanStatusBanner = hud.lanStatusBanner,
                onToggleLanHost = onToggleLanHost,
                onResume = { showPause = false },
                onSaveWorld = onSaveWorld,
                onToggleMode = { engine.toggleGameMode() },
                onOpenSettings = { showSettings = true },
                onExitToMenu = onExitToMenu
            )
        }

        if (showLanChat) {
            LanQuickChatModal(
                messages = hud.lanChatMessages,
                peerNames = hud.lanPeerNames,
                onSend = onSendLanChat,
                onClose = { showLanChat = false }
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
private fun BossHealthBarOverlay(boss: BossHudState) {
    val accent = Color(boss.accentColorHex)
    val frac = (boss.health.toFloat() / boss.maxHealth.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Surface(
        color = DeepObsidian.copy(alpha = 0.86f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.5.dp, if (boss.isEnraged) CrimsonHeart else accent),
        modifier = Modifier
            .width(290.dp)
            .testTag("boss_health_bar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = boss.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = WarmParchment
                    )
                    if (boss.isEnraged) {
                        Surface(
                            color = CrimsonHeart,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "ENRAGED",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WarmParchment,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${boss.health}/${boss.maxHealth}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF141816))
                    .border(1.dp, StoneBorder, RoundedCornerShape(4.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(frac)
                        .background(if (boss.isEnraged) CrimsonHeart else accent)
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    for (seg in 1..9) {
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(DeepObsidian.copy(alpha = 0.55f))
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Text(
                text = boss.subtitle,
                fontSize = 10.sp,
                color = MutedLichen
            )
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

@Composable
private fun BumperBadge(text: String) {
    Surface(
        color = Color(0xFF1F2721),
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(1.dp, SunlitAmber.copy(alpha = 0.75f))
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = SunlitAmber,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ConsolePromptPill(
    prompts: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = DeepObsidian.copy(alpha = 0.80f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, StoneBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for ((button, label) in prompts) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF2B352D),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, SunlitAmber.copy(alpha = 0.75f))
                    ) {
                        Text(
                            text = button,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SunlitAmber,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = WarmParchment
                    )
                }
            }
        }
    }
}

@Composable
private fun LanQuickChatModal(
    messages: List<LanChatMessage>,
    peerNames: List<String>,
    onSend: (String) -> Unit,
    onClose: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.72f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DeepObsidian),
            border = BorderStroke(1.5.dp, MossEmerald),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .testTag("lan_chat_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (peerNames.isEmpty()) "Same-Wi-Fi Chat" else "Same-Wi-Fi Chat • Peers: ${peerNames.joinToString(", ")}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SunlitAmber
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close chat", tint = WarmParchment)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(HudGlass)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (messages.isEmpty()) {
                        Text(
                            text = "No messages yet. Say hello to explorers on your Wi-Fi!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedLichen
                        )
                    } else {
                        for (msg in messages.takeLast(6)) {
                            Text(
                                text = "${msg.sender}: ${msg.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (msg.sender == "LAN") MossEmerald else WarmParchment
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(120) },
                        placeholder = { Text("Type LAN message...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MossEmerald,
                            unfocusedBorderColor = StoneBorder,
                            focusedTextColor = WarmParchment,
                            unfocusedTextColor = WarmParchment
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lan_chat_input")
                    )
                    Button(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSend(draft.trim())
                                draft = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MossEmerald),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("lan_chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }
}

