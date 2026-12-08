package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChunkDeltaStorage
import com.example.data.local.SavedDimensionState
import com.example.data.local.SavedPlayerPose
import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.crafting.BlockPosKey
import com.example.engine.crafting.ContainerManager
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory
import com.example.engine.player.PlayerSkin
import com.example.engine.world.ChunkCoord
import com.example.engine.world.ChunkData
import com.example.engine.world.WorldDimension
import com.example.ui.components.MinecraftCraftingInventoryModal
import com.example.ui.components.MinecraftCreativeInventoryModal
import com.example.ui.screens.LanMultiplayerScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.theme.BlockWildTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("BlockWild", appName)
    }

    @Test
    fun `chunk delta storage roundtrip persists modified blocks`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ChunkDeltaStorage(File(context.filesDir, "test_storage"))
        val worldId = "test-world-1"
        val coord = ChunkCoord(2, -1)
        val chunk = ChunkData(coord)
        chunk.setModifiedBlock(3, 45, 7, BlockType.LANTERN.id)
        chunk.setModifiedBlock(4, 45, 7, BlockType.STONE_BRICKS.id)

        storage.saveChunkDeltas(worldId, coord, chunk.snapshotDeltas())
        val loaded = storage.loadChunkDeltas(worldId, coord)

        assertEquals(2, loaded.size)
        assertEquals(BlockType.LANTERN.id, loaded[ChunkData.index(3, 45, 7)])
        assertEquals(BlockType.STONE_BRICKS.id, loaded[ChunkData.index(4, 45, 7)])
        storage.deleteWorldData(worldId)
    }

    @Test
    fun `container storage roundtrip persists chest slots and furnace state`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ChunkDeltaStorage(File(context.filesDir, "test_containers"))
        val worldId = "test-world-containers"

        val savedManager = ContainerManager()
        val chestPos = BlockPosKey(10, 42, -5)
        val chest = savedManager.getOrCreateChest(chestPos)
        chest.slots[0] = ItemStack(ItemType.IRONSTONE_PICKAXE.id, 1, 240)
        chest.slots[5] = ItemStack(BlockType.PLANKS.id.toInt(), 32)

        val furnacePos = BlockPosKey(12, 42, -5)
        val furnace = savedManager.getOrCreateFurnace(furnacePos)
        furnace.input = ItemStack(BlockType.COPPER_ORE.id.toInt(), 4)
        furnace.fuel = ItemStack(ItemType.COAL.id, 3)
        furnace.output = ItemStack(ItemType.COPPER_INGOT.id, 2)
        furnace.fuelRemaining = 14.5f
        furnace.cookProgress = 2.25f

        storage.saveContainers(worldId, savedManager)

        val loadedManager = ContainerManager()
        storage.loadContainers(worldId, loadedManager)

        val loadedChest = loadedManager.chests[chestPos]!!
        assertEquals(ItemType.IRONSTONE_PICKAXE.id, loadedChest.slots[0]?.itemId)
        assertEquals(240, loadedChest.slots[0]?.durability)
        assertEquals(32, loadedChest.slots[5]?.count)

        val loadedFurnace = loadedManager.furnaces[furnacePos]!!
        assertEquals(4, loadedFurnace.input?.count)
        assertEquals(3, loadedFurnace.fuel?.count)
        assertEquals(2, loadedFurnace.output?.count)
        assertEquals(14.5f, loadedFurnace.fuelRemaining, 0.01f)
        assertEquals(2.25f, loadedFurnace.cookProgress, 0.01f)

        storage.deleteWorldData(worldId)
    }

    @Test
    fun `main menu displays primary actions and triggers create world`() {
        var createClicked = false
        composeTestRule.setContent {
            BlockWildTheme {
                MainMenuScreen(
                    latestWorld = null,
                    worldCount = 0,
                    onContinueLatest = {},
                    onCreateWorld = { createClicked = true },
                    onMyWorlds = {},
                    onSettings = {},
                    onAbout = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_start_new_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_create_world_button").performClick()
        assertTrue(createClicked)
    }

    @Test
    fun `dimension storage isolates chunk deltas and persists active dimension poses`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ChunkDeltaStorage(File(context.filesDir, "test_dimensions"))
        val worldId = "test-world-dims"
        val coord = ChunkCoord(0, 0)

        val ashenChunk = ChunkData(coord)
        ashenChunk.setModifiedBlock(2, 43, 2, BlockType.ASHEN_PORTAL.id)
        val voidChunk = ChunkData(coord)
        voidChunk.setModifiedBlock(2, 43, 2, BlockType.VOID_PORTAL.id)

        storage.saveChunkDeltas(worldId, WorldDimension.ASHEN_DEPTHS, coord, ashenChunk.snapshotDeltas())
        storage.saveChunkDeltas(worldId, WorldDimension.VOID_EXPANSE, coord, voidChunk.snapshotDeltas())

        assertEquals(
            BlockType.ASHEN_PORTAL.id,
            storage.loadChunkDeltas(worldId, WorldDimension.ASHEN_DEPTHS, coord)[ChunkData.index(2, 43, 2)]
        )
        assertEquals(
            BlockType.VOID_PORTAL.id,
            storage.loadChunkDeltas(worldId, WorldDimension.VOID_EXPANSE, coord)[ChunkData.index(2, 43, 2)]
        )
        assertTrue(storage.loadChunkDeltas(worldId, WorldDimension.OVERLAND, coord).isEmpty())

        val state = SavedDimensionState(
            activeDimension = WorldDimension.DROWNED_KINGDOM,
            poses = mapOf(
                WorldDimension.OVERLAND to SavedPlayerPose(12f, 65f, -4f, 1.2f, -0.1f),
                WorldDimension.DROWNED_KINGDOM to SavedPlayerPose(8.5f, 70f, 8.5f, 0f, 0f)
            )
        )
        storage.saveDimensionState(worldId, state)
        val restored = storage.loadDimensionState(worldId)
        assertEquals(WorldDimension.DROWNED_KINGDOM, restored.activeDimension)
        assertEquals(12f, restored.poses[WorldDimension.OVERLAND]!!.x, 0.01f)
        assertEquals(70f, restored.poses[WorldDimension.DROWNED_KINGDOM]!!.y, 0.01f)

        storage.deleteWorldData(worldId)
    }

    @Test
    fun `main menu skin wardrobe opens and equips selected player skin`() {
        var currentSkin = PlayerSkin.RANGER
        composeTestRule.setContent {
            BlockWildTheme {
                MainMenuScreen(
                    latestWorld = null,
                    worldCount = 0,
                    selectedSkin = currentSkin,
                    onSelectSkin = { currentSkin = it },
                    onContinueLatest = {},
                    onCreateWorld = {},
                    onMyWorlds = {},
                    onSettings = {},
                    onAbout = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("menu_skin_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("skin_option_forgeknight").assertIsDisplayed().performClick()
        assertEquals(PlayerSkin.FORGEKNIGHT, currentSkin)
    }

    @Test
    fun `minecraft crafting inventory modal displays skin portrait and square slots`() {
        val inv = PlayerInventory.createStarterInventory(com.example.engine.player.GameMode.SURVIVAL)
        var wardrobeOpened = false
        composeTestRule.setContent {
            BlockWildTheme {
                MinecraftCraftingInventoryModal(
                    isWorkbench = false,
                    openRecipeBookInitially = false,
                    inventory = inv,
                    inventorySnapshot = inv.snapshot(),
                    selectedHotbarSlot = 0,
                    health = 20,
                    hunger = 20,
                    selectedSkin = PlayerSkin.VOID_WANDERER,
                    onSelectHotbarSlot = {},
                    onInventoryMutated = {},
                    onOpenSkinWardrobe = { wardrobeOpened = true },
                    onClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("craft_grid_slot_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("craft_output_slot").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inv_pack_slot_8").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inv_hotbar_slot_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_skin_wardrobe_button").performClick()
        assertTrue(wardrobeOpened)
    }

    @Test
    fun `about screen lists phase 7 same-wifi multiplayer as implemented`() {
        composeTestRule.setContent {
            BlockWildTheme {
                com.example.ui.screens.AboutScreen(onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PHASES 1 – 7 — IMPLEMENTED").assertIsDisplayed()
    }

    @Test
    fun `settings screen toggles dynamic weather and exposes audio volume sliders`() {
        var settings = com.example.data.settings.GameSettings()
        composeTestRule.setContent {
            BlockWildTheme {
                com.example.ui.screens.SettingsScreen(
                    settings = settings,
                    onApplyPreset = {},
                    onUpdateSettings = { transform -> settings = transform(settings) },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("weather_enabled_switch").assertIsDisplayed().performClick()
        assertEquals(false, settings.weatherEnabled)
        composeTestRule.onNodeWithTag("sfx_volume_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_volume_slider").assertIsDisplayed()
    }

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    @Test
    fun `every weapon and combat relic renders its dedicated pixel-art image icon`() {
        val weapons = ItemType.entries.filter {
            it.kind == com.example.engine.block.ItemKind.WEAPON ||
                it == ItemType.TITAN_HAMMER ||
                it == ItemType.ELDER_GREATAXE
        }
        composeTestRule.setContent {
            BlockWildTheme {
                androidx.compose.foundation.layout.FlowRow {
                    for (weapon in weapons) {
                        com.example.ui.components.ItemIdIcon(itemId = weapon.id)
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        for (weapon in weapons) {
            composeTestRule.onNodeWithContentDescription(weapon.displayName).assertIsDisplayed()
        }
    }

    @Test
    fun `settings screen configures console hud mode and gamepad motion handler reads dual sticks`() {
        var settings = com.example.data.settings.GameSettings()
        composeTestRule.setContent {
            BlockWildTheme {
                com.example.ui.screens.SettingsScreen(
                    settings = settings,
                    onApplyPreset = {},
                    onUpdateSettings = { transform -> settings = transform(settings) },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hud_mode_chip_console").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(com.example.data.settings.ConsoleHudMode.CONSOLE, settings.consoleHudMode)
        composeTestRule.onNodeWithTag("gamepad_sensitivity_slider").performScrollTo().assertIsDisplayed()

        // Verify MotionEvent dual-stick + trigger mapping via Robolectric MotionEvent
        val handler = com.example.engine.player.GamepadInputHandler()
        var primaryTaps = 0
        var breaking = false
        val actions = object : com.example.engine.player.ConsoleControllerActions {
            override fun onPrimaryActionTap() { primaryTaps++ }
            override fun onJumpChanged(held: Boolean) {}
            override fun onBreakChanged(held: Boolean) { breaking = held }
            override fun onSneakToggle() {}
            override fun onHotbarStep(delta: Int) {}
            override fun onHotbarSelect(slot: Int) {}
            override fun onOpenInventory() {}
            override fun onOpenCrafting() {}
            override fun onToggleCamera() {}
            override fun onToggleFlight() {}
            override fun onPauseOrBack() {}
        }

        val props = arrayOf(
            android.view.MotionEvent.PointerProperties().apply { id = 0 },
        )
        val coords = arrayOf(
            android.view.MotionEvent.PointerCoords().apply {
                setAxisValue(android.view.MotionEvent.AXIS_X, 0.8f)
                setAxisValue(android.view.MotionEvent.AXIS_Y, -0.9f)
                setAxisValue(android.view.MotionEvent.AXIS_Z, 0.7f)
                setAxisValue(android.view.MotionEvent.AXIS_RZ, -0.5f)
                setAxisValue(android.view.MotionEvent.AXIS_LTRIGGER, 0.9f)
                setAxisValue(android.view.MotionEvent.AXIS_RTRIGGER, 0.9f)
            }
        )
        val motion = android.view.MotionEvent.obtain(
            0L, 10L, android.view.MotionEvent.ACTION_MOVE,
            1, props, coords, 0, 0, 1f, 1f, 0, 0,
            android.view.InputDevice.SOURCE_JOYSTICK, 0
        )
        assertTrue(handler.handleMotionEvent(motion, true, actions))
        val axes = handler.currentAxes()
        assertTrue(axes.moveForward > 0.7f)
        assertTrue(axes.moveStrafe > 0.6f)
        assertTrue(axes.lookYaw > 0.3f)
        assertTrue(axes.lookPitch < -0.1f)
        assertTrue(breaking)
        assertEquals(1, primaryTaps)
        motion.recycle()
    }

    @Test
    fun `lan multiplayer screen blocks host and join controls when off wifi and enables them on same wifi`() {
        composeTestRule.setContent {
            BlockWildTheme {
                LanMultiplayerScreen(
                    uiState = com.example.engine.multiplayer.LanSessionUiState(
                        wifiStatus = com.example.engine.multiplayer.WifiStatusSnapshot(
                            isConnectedToWifi = false,
                            statusMessage = "Same-Wi-Fi multiplayer requires an active Wi-Fi connection (cellular/mobile data is blocked)."
                        )
                    ),
                    savedWorlds = emptyList(),
                    initialPlayerName = "Explorer",
                    isConnecting = false,
                    onRefreshWifi = {},
                    onStartScan = {},
                    onStopScan = {},
                    onHostWorld = { _, _ -> },
                    onJoinHost = { _, _, _ -> },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wifi_status_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("host_lan_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("manual_join_button").assertIsNotEnabled()
    }

    @Test
    fun `lan multiplayer screen lists same-wifi discovered host and joins on click`() {
        var joinedIp: String? = null
        val host = com.example.engine.multiplayer.DiscoveredLanHost(
            hostId = "host99",
            hostIp = "192.168.1.44",
            tcpPort = 31747,
            hostName = "RangerHost",
            worldName = "Sunpeak Valley",
            seed = 555L,
            gameMode = com.example.engine.player.GameMode.SURVIVAL,
            difficulty = com.example.engine.player.Difficulty.STANDARD,
            dimensionOrdinal = 0,
            playerCount = 1,
            maxPlayers = 6,
            lastSeenAtMs = System.currentTimeMillis()
        )
        composeTestRule.setContent {
            BlockWildTheme {
                LanMultiplayerScreen(
                    uiState = com.example.engine.multiplayer.LanSessionUiState(
                        wifiStatus = com.example.engine.multiplayer.WifiStatusSnapshot(
                            isConnectedToWifi = true,
                            localIpv4 = "192.168.1.25",
                            prefixLength = 24,
                            statusMessage = "Wi-Fi Ready • 192.168.1.25/24"
                        ),
                        discoveredHosts = listOf(host),
                        isScanning = true
                    ),
                    savedWorlds = emptyList(),
                    initialPlayerName = "Scout",
                    isConnecting = false,
                    onRefreshWifi = {},
                    onStartScan = {},
                    onStopScan = {},
                    onHostWorld = { _, _ -> },
                    onJoinHost = { ip, _, _ -> joinedIp = ip },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("host_lan_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("lan_host_card_host99").assertIsDisplayed()
        composeTestRule.onNodeWithTag("join_host_host99").performClick()
        assertEquals("192.168.1.44", joinedIp)
    }

    @Test
    fun `lan multiplayer session rejects host and join attempts without active wifi`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val session = com.example.engine.multiplayer.LanMultiplayerSession(context)
        try {
            val hostStarted = session.startHosting(
                metaProvider = {
                    com.example.engine.multiplayer.LanMultiplayerSession.HostWorldMeta(
                        hostName = "Tester",
                        worldName = "LocalTest",
                        seed = 1L,
                        gameMode = com.example.engine.player.GameMode.SURVIVAL,
                        difficulty = com.example.engine.player.Difficulty.STANDARD,
                        dimensionOrdinal = 0
                    )
                },
                initialDeltasExporter = { emptyMap() },
                onBlockEdit = { _, _, _, _ -> }
            )
            assertEquals(false, hostStarted)
            assertTrue(session.uiState.value.errorMessage != null)

            val joinResult = kotlinx.coroutines.runBlocking {
                session.joinLanHost("192.168.1.50", 31747, "Guest", PlayerSkin.RANGER.id) { _, _, _, _ -> }
            }
            assertTrue(joinResult.isFailure)
            assertEquals(com.example.engine.multiplayer.MultiplayerRole.OFFLINE, session.uiState.value.role)
        } finally {
            session.release()
        }
    }

    @Test
    fun `firearms recipe book category and creative guns tab display all gun types`() {
        val inventory = PlayerInventory()
        composeTestRule.setContent {
            BlockWildTheme {
                MinecraftCraftingInventoryModal(
                    isWorkbench = true,
                    openRecipeBookInitially = true,
                    inventory = inventory,
                    inventorySnapshot = inventory.snapshot(),
                    selectedHotbarSlot = 0,
                    health = 20,
                    hunger = 20,
                    selectedSkin = PlayerSkin.RANGER,
                    onSelectHotbarSlot = {},
                    onInventoryMutated = {},
                    onOpenSkinWardrobe = {},
                    onClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Firearms").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recipe_book_item_gunpowder").assertExists()
        composeTestRule.onNodeWithTag("recipe_book_list")
            .performScrollToNode(hasTestTag("recipe_book_item_flintlock_pistol"))
        composeTestRule.onNodeWithTag("recipe_book_item_flintlock_pistol").assertExists()
        composeTestRule.onNodeWithTag("recipe_book_list")
            .performScrollToNode(hasTestTag("recipe_book_item_rocket_launcher"))
        composeTestRule.onNodeWithTag("recipe_book_item_rocket_launcher").assertExists()
    }

    @Test
    fun `creative guns and ammo tab displays firearms catalog`() {
        val inventory = PlayerInventory()
        composeTestRule.setContent {
            BlockWildTheme {
                MinecraftCreativeInventoryModal(
                    slots = inventory.snapshot(),
                    selectedHotbarSlot = 0,
                    onSwapSlots = { _, _ -> },
                    onAssignCreativeItemId = { _, _ -> },
                    onClearSlot = {},
                    onSelectHotbarSlot = {},
                    onClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Guns & Ammo").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creative_item_${ItemType.GUNPOWDER.id}").assertExists()
        composeTestRule.onNodeWithTag("creative_item_${ItemType.FLINTLOCK_PISTOL.id}").assertExists()
        composeTestRule.onNodeWithTag("creative_item_${ItemType.ASSAULT_RIFLE.id}").assertExists()
    }

    @Test
    fun `wildlife drop items render icons and appear in survival crafting recipe book`() {
        val inventory = PlayerInventory()
        composeTestRule.setContent {
            BlockWildTheme {
                MinecraftCraftingInventoryModal(
                    isWorkbench = false,
                    openRecipeBookInitially = true,
                    inventory = inventory,
                    inventorySnapshot = inventory.snapshot(),
                    selectedHotbarSlot = 0,
                    health = 20,
                    hunger = 20,
                    selectedSkin = PlayerSkin.RANGER,
                    onSelectHotbarSlot = {},
                    onInventoryMutated = {},
                    onOpenSkinWardrobe = {},
                    onClose = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recipe_book_list")
            .performScrollToNode(hasTestTag("recipe_book_item_honey_ration"))
        composeTestRule.onNodeWithTag("recipe_book_item_honey_ration").assertExists()
        composeTestRule.onNodeWithTag("recipe_book_list")
            .performScrollToNode(hasTestTag("recipe_book_item_fleece_campfire"))
        composeTestRule.onNodeWithTag("recipe_book_item_fleece_campfire").assertExists()
    }

    private fun makeWorldEntity(
        worldId: String,
        name: String,
        seed: Long,
        gameMode: String = "SURVIVAL",
        difficulty: String = "STANDARD",
        lastPlayedAt: Long = 1000L
    ) = com.example.data.local.WorldEntity(
        worldId = worldId,
        name = name,
        seed = seed,
        gameMode = gameMode,
        difficulty = difficulty,
        playerX = 8f,
        playerY = 66f,
        playerZ = 8f,
        yawRad = 0f,
        pitchRad = 0f,
        timeOfDay = 0.25f,
        health = 20,
        hunger = 20,
        selectedSlot = 0,
        inventoryJson = "{}",
        createdAt = 500L,
        lastPlayedAt = lastPlayedAt
    )

    @Test
    fun `lan multiplayer screen lets player choose among multiple made worlds to host`() {
        val lanCopy = makeWorldEntity(
            worldId = "world_lan_copy",
            name = "LAN: Friend Base",
            seed = 111L,
            lastPlayedAt = 3000L
        )
        val worldAlpha = makeWorldEntity(
            worldId = "world_alpha",
            name = "Pine Haven",
            seed = 222L,
            lastPlayedAt = 2000L
        )
        val worldBeta = makeWorldEntity(
            worldId = "world_beta",
            name = "Desert Keep",
            seed = 333L,
            gameMode = "CREATIVE",
            difficulty = "PEACEFUL",
            lastPlayedAt = 1000L
        )
        var hostedWorldId: String? = null
        var selectedCallbackId: String? = null
        var createWorldClicked = false

        composeTestRule.setContent {
            BlockWildTheme {
                LanMultiplayerScreen(
                    uiState = com.example.engine.multiplayer.LanSessionUiState(
                        wifiStatus = com.example.engine.multiplayer.WifiStatusSnapshot(
                            isConnectedToWifi = true,
                            localIpv4 = "192.168.1.30",
                            prefixLength = 24,
                            statusMessage = "Same Wi-Fi Ready"
                        )
                    ),
                    savedWorlds = listOf(lanCopy, worldAlpha, worldBeta),
                    selectedWorldId = null,
                    initialPlayerName = "Builder",
                    isConnecting = false,
                    onRefreshWifi = {},
                    onStartScan = {},
                    onStopScan = {},
                    onSelectWorld = { selectedCallbackId = it },
                    onCreateWorld = { createWorldClicked = true },
                    onHostWorld = { worldId, _ -> hostedWorldId = worldId },
                    onJoinHost = { _, _, _ -> },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        // Player's own made world is prioritized over LAN guest copies by default
        composeTestRule.onNodeWithTag("host_lan_button").performScrollTo()
        composeTestRule.onNodeWithText("Host \"Pine Haven\" on Wi-Fi").assertIsDisplayed()

        // Switch selection to Desert Keep and host it
        composeTestRule.onNodeWithTag("host_world_option_world_beta").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("world_beta", selectedCallbackId)
        composeTestRule.onNodeWithTag("host_lan_button").performScrollTo()
        composeTestRule.onNodeWithText("Host \"Desert Keep\" on Wi-Fi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("host_lan_button").performClick()
        assertEquals("world_beta", hostedWorldId)

        // Verify "+ New World" shortcut from Multiplayer
        composeTestRule.onNodeWithTag("host_create_world_button").performScrollTo().performClick()
        assertTrue(createWorldClicked)
    }

    @Test
    fun `my worlds screen host shortcut dispatches chosen world id`() {
        val world = makeWorldEntity(
            worldId = "world_custom_99",
            name = "My Redstone Fort",
            seed = 999L,
            lastPlayedAt = 5000L
        )
        var hostedId: String? = null
        composeTestRule.setContent {
            BlockWildTheme {
                com.example.ui.screens.MyWorldsScreen(
                    worlds = listOf(world),
                    onBack = {},
                    onCreateWorld = {},
                    onPlayWorld = {},
                    onHostWorld = { hostedId = it },
                    onRenameWorld = { _, _ -> },
                    onDeleteWorld = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("host_world_world_custom_99").assertIsDisplayed().performClick()
        assertEquals("world_custom_99", hostedId)
    }
}
