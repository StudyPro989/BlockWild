package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChunkDeltaStorage
import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.crafting.BlockPosKey
import com.example.engine.crafting.ContainerManager
import com.example.engine.player.ItemStack
import com.example.engine.world.ChunkCoord
import com.example.engine.world.ChunkData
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
}
