package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.engine.block.BlockType
import com.example.engine.block.ItemKind
import com.example.engine.block.ItemType
import com.example.engine.player.ItemStack
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.SunlitAmber

@Composable
fun ItemStackIcon(
    stack: ItemStack,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val item = stack.itemType
    val maxDur = item?.maxDurability ?: -1
    Box(modifier = modifier.size(size)) {
        ItemIdIcon(itemId = stack.itemId, size = size)
        if (maxDur > 0 && stack.durability in 0 until maxDur) {
            val frac = (stack.durability.toFloat() / maxDur.toFloat()).coerceIn(0f, 1f)
            val barColor = when {
                frac > 0.5f -> MossEmerald
                frac > 0.25f -> SunlitAmber
                else -> CrimsonHeart
            }
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                drawRect(Color(0xAA111512), topLeft = Offset.Zero, size = this.size)
                drawRect(barColor, topLeft = Offset.Zero, size = Size(this.size.width * frac, this.size.height))
            }
        }
    }
}

@Composable
fun ItemIdIcon(
    itemId: Int,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val block = BlockType.fromItemId(itemId)
    if (block != null) {
        BlockSwatch(block = block, modifier = modifier, size = size)
        return
    }
    val item = ItemType.fromId(itemId)
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val color = Color(item?.swatchColor ?: 0xFFA0A0A0L)
        when (item?.kind) {
            ItemKind.TOOL -> {
                // Handle diagonal
                drawLine(Color(0xFF7D5A36), Offset(w * 0.2f, h * 0.85f), Offset(w * 0.72f, h * 0.32f), strokeWidth = w * 0.14f)
                if (item == ItemType.WOOD_AXE || item == ItemType.STONE_AXE) {
                    // Axe head
                    drawRect(color, topLeft = Offset(w * 0.48f, h * 0.12f), size = Size(w * 0.36f, h * 0.34f))
                } else {
                    // Pickaxe curved bar
                    drawLine(color, Offset(w * 0.30f, h * 0.18f), Offset(w * 0.85f, h * 0.48f), strokeWidth = w * 0.16f)
                }
            }
            ItemKind.WEAPON -> {
                drawLine(Color(0xFF7D5A36), Offset(w * 0.18f, h * 0.84f), Offset(w * 0.65f, h * 0.36f), strokeWidth = w * 0.12f)
                drawRect(color, topLeft = Offset(w * 0.58f, h * 0.12f), size = Size(w * 0.28f, h * 0.28f))
            }
            ItemKind.FOOD -> {
                if (item == ItemType.WILD_BERRIES) {
                    drawCircle(Color(0xFF3E6832), radius = w * 0.26f, center = Offset(w * 0.5f, h * 0.46f))
                    drawCircle(color, radius = w * 0.14f, center = Offset(w * 0.36f, h * 0.56f))
                    drawCircle(color, radius = w * 0.14f, center = Offset(w * 0.62f, h * 0.54f))
                    drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.50f, h * 0.36f))
                } else if (item == ItemType.MUSHROOM_STEW) {
                    drawRect(Color(0xFF7A5A39), topLeft = Offset(w * 0.18f, h * 0.48f), size = Size(w * 0.64f, h * 0.32f))
                    drawRect(color, topLeft = Offset(w * 0.24f, h * 0.40f), size = Size(w * 0.52f, h * 0.16f))
                } else {
                    drawCircle(color, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.54f))
                    drawRect(Color(0xFF6B4C35), topLeft = Offset(w * 0.46f, h * 0.12f), size = Size(w * 0.10f, h * 0.18f))
                }
            }
            else -> {
                if (item == ItemType.STICK) {
                    drawLine(color, Offset(w * 0.22f, h * 0.82f), Offset(w * 0.78f, h * 0.20f), strokeWidth = w * 0.18f)
                } else if (item == ItemType.COAL || item == ItemType.AMBER_SHARD || item == ItemType.CRYSTAL_SHARD || item == ItemType.CORAL_PEARL) {
                    drawCircle(color, radius = w * 0.32f, center = Offset(w * 0.5f, h * 0.5f))
                } else {
                    // Ingot bar
                    drawRect(color, topLeft = Offset(w * 0.14f, h * 0.30f), size = Size(w * 0.72f, h * 0.42f))
                    drawRect(Color.White.copy(alpha = 0.28f), topLeft = Offset(w * 0.20f, h * 0.35f), size = Size(w * 0.48f, h * 0.12f))
                }
            }
        }
    }
}

/**
 * Renders a crisp miniature voxel tile swatch matching the block's earthy procedural texture.
 */
@Composable
fun BlockSwatch(
    block: BlockType,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val base = Color(block.swatchColor)
        val topTint = when (block) {
            BlockType.GRASS -> Color(0xFF5A8445)
            BlockType.SNOW -> Color(0xFFE7EEF2)
            else -> Color(
                red = (base.red * 1.18f).coerceAtMost(1f),
                green = (base.green * 1.18f).coerceAtMost(1f),
                blue = (base.blue * 1.18f).coerceAtMost(1f),
                alpha = base.alpha
            )
        }
        val darkTint = Color(
            red = (base.red * 0.72f).coerceAtLeast(0f),
            green = (base.green * 0.72f).coerceAtLeast(0f),
            blue = (base.blue * 0.72f).coerceAtLeast(0f),
            alpha = base.alpha
        )

        drawRect(color = base, topLeft = Offset.Zero, size = Size(w, h))
        drawRect(color = topTint, topLeft = Offset.Zero, size = Size(w, h * 0.30f))
        drawRect(color = darkTint, topLeft = Offset(w * 0.84f, 0f), size = Size(w * 0.16f, h))
        drawRect(color = darkTint, topLeft = Offset(0f, h * 0.84f), size = Size(w, h * 0.16f))

        when (block) {
            BlockType.COPPER_ORE, BlockType.IRONSTONE_ORE, BlockType.GOLD_ORE, BlockType.AMBER_CRYSTAL, BlockType.COAL_ORE, BlockType.CRYSTAL_CLUSTER -> {
                drawRect(color = Color(0xFF707571), topLeft = Offset.Zero, size = Size(w, h))
                drawRect(color = base, topLeft = Offset(w * 0.2f, h * 0.22f), size = Size(w * 0.22f, h * 0.22f))
                drawRect(color = topTint, topLeft = Offset(w * 0.56f, h * 0.45f), size = Size(w * 0.24f, h * 0.22f))
                drawRect(color = base, topLeft = Offset(w * 0.25f, h * 0.62f), size = Size(w * 0.18f, h * 0.18f))
            }
            BlockType.SHROOM_CAP, BlockType.GLOW_SHROOM -> {
                drawCircle(Color(0xFFE6DEC9), radius = w * 0.14f, center = Offset(w * 0.30f, h * 0.35f))
                drawCircle(Color(0xFFE6DEC9), radius = w * 0.14f, center = Offset(w * 0.68f, h * 0.65f))
            }
            BlockType.LANTERN, BlockType.CAMPFIRE -> {
                drawRect(color = Color(0xFF3A342E), topLeft = Offset.Zero, size = Size(w, h))
                drawRect(color = Color(0xFFF5C156), topLeft = Offset(w * 0.22f, h * 0.22f), size = Size(w * 0.56f, h * 0.56f))
            }
            BlockType.FURNACE -> {
                drawRect(color = Color(0xFF5B5F5D), topLeft = Offset.Zero, size = Size(w, h))
                drawRect(color = Color(0xFFE86F24), topLeft = Offset(w * 0.28f, h * 0.44f), size = Size(w * 0.44f, h * 0.38f))
            }
            BlockType.STORAGE_CHEST -> {
                drawRect(color = Color(0xFF8C633A), topLeft = Offset.Zero, size = Size(w, h))
                drawRect(color = Color(0xFF45311E), topLeft = Offset(0f, h * 0.38f), size = Size(w, h * 0.10f))
                drawRect(color = Color(0xFFE3B644), topLeft = Offset(w * 0.42f, h * 0.36f), size = Size(w * 0.16f, h * 0.18f))
            }
            BlockType.CRAFTING_WORKBENCH -> {
                drawRect(color = Color(0xFFA88051), topLeft = Offset.Zero, size = Size(w, h))
                drawRect(color = Color(0xFF5A3F25), topLeft = Offset(0f, 0f), size = Size(w, h * 0.14f))
                drawRect(color = Color(0xFF6B4B2E), topLeft = Offset(w * 0.46f, 0f), size = Size(w * 0.08f, h))
            }
            BlockType.BERRY_BUSH -> {
                drawRect(color = Color(0xFF3F6933), topLeft = Offset.Zero, size = Size(w, h))
                drawCircle(Color(0xFFC7385C), radius = w * 0.12f, center = Offset(w * 0.3f, h * 0.35f))
                drawCircle(Color(0xFFC7385C), radius = w * 0.12f, center = Offset(w * 0.7f, h * 0.65f))
            }
            BlockType.GLASS -> {
                drawRect(color = Color(0x55C6E2EC), topLeft = Offset.Zero, size = Size(w, h))
                drawRect(color = Color(0xFFDCEEF5), topLeft = Offset(w * 0.16f, h * 0.16f), size = Size(w * 0.25f, h * 0.1f))
            }
            BlockType.PLANKS, BlockType.THATCH_ROOF -> {
                drawRect(color = darkTint, topLeft = Offset(0f, h * 0.32f), size = Size(w, h * 0.08f))
                drawRect(color = darkTint, topLeft = Offset(0f, h * 0.66f), size = Size(w, h * 0.08f))
            }
            else -> Unit
        }
    }
}
