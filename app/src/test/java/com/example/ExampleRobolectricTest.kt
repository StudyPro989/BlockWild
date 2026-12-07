package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    fun `about screen lists phase 6 audio and weather as implemented`() {
        composeTestRule.setContent {
            BlockWildTheme {
                com.example.ui.screens.AboutScreen(onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PHASES 1 – 6 — IMPLEMENTED").assertIsDisplayed()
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

    @Test
    fun `every weapon and combat relic renders its dedicated pixel-art image icon`() {
        val weapons = ItemType.entries.filter {
            it.kind == com.example.engine.block.ItemKind.WEAPON ||
                it == ItemType.TITAN_HAMMER ||
                it == ItemType.ELDER_GREATAXE
        }
        composeTestRule.setContent {
            BlockWildTheme {
                androidx.compose.foundation.layout.Row {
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
}
