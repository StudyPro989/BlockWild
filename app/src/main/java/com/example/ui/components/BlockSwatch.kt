package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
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
                drawRect(Color(0xCC0D100E), topLeft = Offset.Zero, size = this.size)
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
    if (item != null && (item.kind == ItemKind.WEAPON || item.kind == ItemKind.TOOL)) {
        val sprite = remember(item) { WeaponSpriteImages.bitmapFor(item) }
        if (sprite != null) {
            Image(
                bitmap = sprite,
                contentDescription = item.displayName,
                modifier = modifier.size(size),
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None
            )
            return
        }
    }
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val color = Color(item?.swatchColor ?: 0xFFA0A0A0L)
        val highlight = Color(
            red = (color.red * 1.28f).coerceAtMost(1f),
            green = (color.green * 1.28f).coerceAtMost(1f),
            blue = (color.blue * 1.28f).coerceAtMost(1f),
            alpha = 1f
        )
        val shade = Color(
            red = (color.red * 0.65f).coerceAtLeast(0f),
            green = (color.green * 0.65f).coerceAtLeast(0f),
            blue = (color.blue * 0.65f).coerceAtLeast(0f),
            alpha = 1f
        )
        val outline = Color(0xFF141815)

        when (item?.kind) {
            ItemKind.TOOL -> {
                val handleOutline = Stroke(width = w * 0.19f, cap = StrokeCap.Square)
                val handleCore = Stroke(width = w * 0.12f, cap = StrokeCap.Square)
                drawLine(outline, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.72f, h * 0.28f), strokeWidth = handleOutline.width, cap = StrokeCap.Square)
                drawLine(Color(0xFF7D5A36), Offset(w * 0.16f, h * 0.84f), Offset(w * 0.72f, h * 0.28f), strokeWidth = handleCore.width, cap = StrokeCap.Square)
                drawLine(Color(0xFFA47A4E), Offset(w * 0.20f, h * 0.80f), Offset(w * 0.66f, h * 0.34f), strokeWidth = w * 0.045f)

                if (item == ItemType.WOOD_AXE || item == ItemType.STONE_AXE || item == ItemType.ELDER_GREATAXE) {
                    val blade = Path().apply {
                        moveTo(w * 0.44f, h * 0.16f)
                        lineTo(w * 0.84f, h * 0.16f)
                        lineTo(w * 0.86f, h * 0.48f)
                        lineTo(w * 0.60f, h * 0.46f)
                        lineTo(w * 0.44f, h * 0.34f)
                        close()
                    }
                    drawPath(blade, color)
                    drawPath(blade, outline, style = Stroke(width = w * 0.06f, join = StrokeJoin.Miter))
                    drawLine(highlight, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.78f, h * 0.22f), strokeWidth = w * 0.06f)
                } else {
                    val pick = Path().apply {
                        moveTo(w * 0.24f, h * 0.22f)
                        lineTo(w * 0.48f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.24f)
                        lineTo(w * 0.88f, h * 0.52f)
                        lineTo(w * 0.76f, h * 0.58f)
                        lineTo(w * 0.68f, h * 0.36f)
                        lineTo(w * 0.46f, h * 0.28f)
                        lineTo(w * 0.24f, h * 0.34f)
                        close()
                    }
                    drawPath(pick, color)
                    drawPath(pick, outline, style = Stroke(width = w * 0.055f, join = StrokeJoin.Miter))
                    drawLine(highlight, Offset(w * 0.44f, h * 0.20f), Offset(w * 0.73f, h * 0.29f), strokeWidth = w * 0.05f)
                }
            }
            ItemKind.WEAPON -> {
                // Hilt & Guard
                drawLine(outline, Offset(w * 0.14f, h * 0.86f), Offset(w * 0.36f, h * 0.64f), strokeWidth = w * 0.16f, cap = StrokeCap.Square)
                drawLine(Color(0xFF6B4828), Offset(w * 0.14f, h * 0.86f), Offset(w * 0.36f, h * 0.64f), strokeWidth = w * 0.10f, cap = StrokeCap.Square)
                drawLine(outline, Offset(w * 0.26f, h * 0.50f), Offset(w * 0.50f, h * 0.74f), strokeWidth = w * 0.14f, cap = StrokeCap.Square)
                drawLine(Color(0xFFD4A359), Offset(w * 0.26f, h * 0.50f), Offset(w * 0.50f, h * 0.74f), strokeWidth = w * 0.08f, cap = StrokeCap.Square)
                // Sword blade
                val blade = Path().apply {
                    moveTo(w * 0.38f, h * 0.54f)
                    lineTo(w * 0.76f, h * 0.14f)
                    lineTo(w * 0.88f, h * 0.12f)
                    lineTo(w * 0.86f, h * 0.24f)
                    lineTo(w * 0.46f, h * 0.62f)
                    close()
                }
                drawPath(blade, color)
                drawPath(blade, outline, style = Stroke(width = w * 0.055f, join = StrokeJoin.Miter))
                drawLine(highlight, Offset(w * 0.44f, h * 0.54f), Offset(w * 0.82f, h * 0.16f), strokeWidth = w * 0.05f)
            }
            ItemKind.FOOD -> {
                when (item) {
                    ItemType.WILD_BERRIES -> {
                        drawCircle(Color(0xFF3E6832), radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.44f))
                        drawCircle(color, radius = w * 0.15f, center = Offset(w * 0.34f, h * 0.58f))
                        drawCircle(highlight, radius = w * 0.05f, center = Offset(w * 0.30f, h * 0.54f))
                        drawCircle(color, radius = w * 0.15f, center = Offset(w * 0.65f, h * 0.55f))
                        drawCircle(highlight, radius = w * 0.05f, center = Offset(w * 0.61f, h * 0.51f))
                        drawCircle(color, radius = w * 0.14f, center = Offset(w * 0.50f, h * 0.35f))
                    }
                    ItemType.MUSHROOM_STEW -> {
                        val bowl = Path().apply {
                            moveTo(w * 0.16f, h * 0.48f)
                            lineTo(w * 0.84f, h * 0.48f)
                            lineTo(w * 0.72f, h * 0.78f)
                            lineTo(w * 0.28f, h * 0.78f)
                            close()
                        }
                        drawPath(bowl, Color(0xFF8C5D34))
                        drawPath(bowl, outline, style = Stroke(width = w * 0.05f))
                        drawRect(color, topLeft = Offset(w * 0.22f, h * 0.40f), size = Size(w * 0.56f, h * 0.14f))
                        drawCircle(highlight, radius = w * 0.07f, center = Offset(w * 0.40f, h * 0.45f))
                        drawCircle(Color(0xFFE6DEC9), radius = w * 0.05f, center = Offset(w * 0.62f, h * 0.46f))
                    }
                    ItemType.TRAIL_BREAD -> {
                        val loaf = Path().apply {
                            moveTo(w * 0.14f, h * 0.66f)
                            lineTo(w * 0.22f, h * 0.36f)
                            lineTo(w * 0.78f, h * 0.36f)
                            lineTo(w * 0.86f, h * 0.66f)
                            close()
                        }
                        drawPath(loaf, color)
                        drawPath(loaf, outline, style = Stroke(width = w * 0.055f))
                        drawLine(shade, Offset(w * 0.34f, h * 0.40f), Offset(w * 0.42f, h * 0.54f), strokeWidth = w * 0.05f)
                        drawLine(shade, Offset(w * 0.56f, h * 0.40f), Offset(w * 0.64f, h * 0.54f), strokeWidth = w * 0.05f)
                    }
                    ItemType.RAW_MEAT, ItemType.COOKED_MEAT -> {
                        val meat = Path().apply {
                            moveTo(w * 0.20f, h * 0.58f)
                            lineTo(w * 0.36f, h * 0.30f)
                            lineTo(w * 0.78f, h * 0.34f)
                            lineTo(w * 0.80f, h * 0.66f)
                            lineTo(w * 0.38f, h * 0.74f)
                            close()
                        }
                        drawPath(meat, color)
                        drawPath(meat, outline, style = Stroke(width = w * 0.055f))
                        drawCircle(Color(0xFFEDE6D6), radius = w * 0.09f, center = Offset(w * 0.64f, h * 0.48f))
                    }
                    ItemType.HONEYCOMB -> {
                        val hex = Path().apply {
                            moveTo(w * 0.50f, h * 0.14f)
                            lineTo(w * 0.82f, h * 0.34f)
                            lineTo(w * 0.82f, h * 0.68f)
                            lineTo(w * 0.50f, h * 0.86f)
                            lineTo(w * 0.18f, h * 0.68f)
                            lineTo(w * 0.18f, h * 0.34f)
                            close()
                        }
                        drawPath(hex, color)
                        drawPath(hex, outline, style = Stroke(width = w * 0.055f, join = StrokeJoin.Miter))
                        drawCircle(shade, radius = w * 0.09f, center = Offset(w * 0.40f, h * 0.42f))
                        drawCircle(shade, radius = w * 0.09f, center = Offset(w * 0.60f, h * 0.42f))
                        drawCircle(highlight, radius = w * 0.09f, center = Offset(w * 0.50f, h * 0.60f))
                    }
                    else -> {
                        drawCircle(outline, radius = w * 0.35f, center = Offset(w * 0.5f, h * 0.55f))
                        drawCircle(color, radius = w * 0.30f, center = Offset(w * 0.5f, h * 0.55f))
                        drawCircle(highlight, radius = w * 0.09f, center = Offset(w * 0.40f, h * 0.44f))
                        drawRect(Color(0xFF6B4C35), topLeft = Offset(w * 0.46f, h * 0.14f), size = Size(w * 0.09f, h * 0.16f))
                        drawRect(MossEmerald, topLeft = Offset(w * 0.54f, h * 0.16f), size = Size(w * 0.18f, h * 0.10f))
                    }
                }
            }
            else -> {
                if (item == ItemType.GUNPOWDER) {
                    val mound = Path().apply {
                        moveTo(w * 0.16f, h * 0.78f)
                        lineTo(w * 0.36f, h * 0.34f)
                        lineTo(w * 0.56f, h * 0.28f)
                        lineTo(w * 0.84f, h * 0.78f)
                        close()
                    }
                    drawPath(mound, color)
                    drawPath(mound, outline, style = Stroke(width = w * 0.055f, join = StrokeJoin.Miter))
                    drawCircle(Color(0xFF8C9296), radius = w * 0.05f, center = Offset(w * 0.44f, h * 0.52f))
                    drawCircle(Color(0xFF282A2C), radius = w * 0.05f, center = Offset(w * 0.58f, h * 0.62f))
                    drawCircle(Color(0xFF9EA4A8), radius = w * 0.04f, center = Offset(w * 0.66f, h * 0.68f))
                } else if (item == ItemType.BULLET_AMMO) {
                    for (offsetX in floatArrayOf(0.24f, 0.46f, 0.68f)) {
                        drawRect(Color(0xFFD9B24C), topLeft = Offset(w * offsetX, h * 0.40f), size = Size(w * 0.13f, h * 0.42f))
                        drawRect(Color(0xFFC77346), topLeft = Offset(w * offsetX + w * 0.01f, h * 0.20f), size = Size(w * 0.11f, h * 0.20f))
                        drawRect(outline, topLeft = Offset(w * offsetX, h * 0.20f), size = Size(w * 0.13f, h * 0.62f), style = Stroke(width = w * 0.035f))
                    }
                } else if (item == ItemType.SHOTGUN_SHELLS) {
                    for (offsetX in floatArrayOf(0.24f, 0.54f)) {
                        drawRect(Color(0xFFD1453B), topLeft = Offset(w * offsetX, h * 0.20f), size = Size(w * 0.22f, h * 0.44f))
                        drawRect(Color(0xFFE3B644), topLeft = Offset(w * offsetX, h * 0.64f), size = Size(w * 0.22f, h * 0.18f))
                        drawRect(outline, topLeft = Offset(w * offsetX, h * 0.20f), size = Size(w * 0.22f, h * 0.62f), style = Stroke(width = w * 0.04f))
                    }
                } else if (item == ItemType.EXPLOSIVE_SHELLS) {
                    val rocket = Path().apply {
                        moveTo(w * 0.50f, h * 0.12f)
                        lineTo(w * 0.66f, h * 0.34f)
                        lineTo(w * 0.66f, h * 0.74f)
                        lineTo(w * 0.78f, h * 0.86f)
                        lineTo(w * 0.22f, h * 0.86f)
                        lineTo(w * 0.34f, h * 0.74f)
                        lineTo(w * 0.34f, h * 0.34f)
                        close()
                    }
                    drawPath(rocket, Color(0xFF6B7278))
                    drawPath(
                        Path().apply {
                            moveTo(w * 0.50f, h * 0.12f)
                            lineTo(w * 0.66f, h * 0.34f)
                            lineTo(w * 0.34f, h * 0.34f)
                            close()
                        },
                        Color(0xFFE87828)
                    )
                    drawPath(rocket, outline, style = Stroke(width = w * 0.05f, join = StrokeJoin.Miter))
                } else if (item == ItemType.ENERGY_CELLS) {
                    drawRect(Color(0xFF2B3540), topLeft = Offset(w * 0.26f, h * 0.18f), size = Size(w * 0.48f, h * 0.66f))
                    drawRect(Color(0xFF56E8E2), topLeft = Offset(w * 0.33f, h * 0.30f), size = Size(w * 0.34f, h * 0.42f))
                    drawRect(Color(0xFFD0FFFD), topLeft = Offset(w * 0.38f, h * 0.36f), size = Size(w * 0.12f, h * 0.30f))
                    drawRect(outline, topLeft = Offset(w * 0.26f, h * 0.18f), size = Size(w * 0.48f, h * 0.66f), style = Stroke(width = w * 0.05f))
                } else if (item == ItemType.WOOL_TUFT) {
                    drawCircle(Color(0xFFDAD5CD), radius = w * 0.24f, center = Offset(w * 0.36f, h * 0.54f))
                    drawCircle(Color(0xFFDAD5CD), radius = w * 0.24f, center = Offset(w * 0.64f, h * 0.54f))
                    drawCircle(Color(0xFFEFECE6), radius = w * 0.27f, center = Offset(w * 0.50f, h * 0.42f))
                    drawCircle(Color(0xFFFFFFFF), radius = w * 0.16f, center = Offset(w * 0.48f, h * 0.38f))
                    drawCircle(outline, radius = w * 0.33f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = w * 0.045f))
                } else if (item == ItemType.ANIMAL_HIDE) {
                    val pelt = Path().apply {
                        moveTo(w * 0.24f, h * 0.18f)
                        lineTo(w * 0.42f, h * 0.26f)
                        lineTo(w * 0.58f, h * 0.26f)
                        lineTo(w * 0.76f, h * 0.18f)
                        lineTo(w * 0.84f, h * 0.42f)
                        lineTo(w * 0.72f, h * 0.58f)
                        lineTo(w * 0.78f, h * 0.82f)
                        lineTo(w * 0.50f, h * 0.74f)
                        lineTo(w * 0.22f, h * 0.82f)
                        lineTo(w * 0.28f, h * 0.58f)
                        lineTo(w * 0.16f, h * 0.42f)
                        close()
                    }
                    drawPath(pelt, color)
                    drawPath(pelt, outline, style = Stroke(width = w * 0.055f, join = StrokeJoin.Miter))
                    drawLine(highlight, Offset(w * 0.36f, h * 0.38f), Offset(w * 0.62f, h * 0.62f), strokeWidth = w * 0.045f)
                } else if (item == ItemType.FEATHER) {
                    drawLine(outline, Offset(w * 0.20f, h * 0.82f), Offset(w * 0.78f, h * 0.18f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
                    val plume = Path().apply {
                        moveTo(w * 0.34f, h * 0.66f)
                        lineTo(w * 0.40f, h * 0.34f)
                        lineTo(w * 0.80f, h * 0.16f)
                        lineTo(w * 0.70f, h * 0.54f)
                        close()
                    }
                    drawPath(plume, color)
                    drawPath(plume, outline, style = Stroke(width = w * 0.045f, join = StrokeJoin.Miter))
                    drawLine(Color(0xFFC2CCD4), Offset(w * 0.22f, h * 0.80f), Offset(w * 0.76f, h * 0.20f), strokeWidth = w * 0.06f)
                } else if (item == ItemType.SLIME_GEL) {
                    drawCircle(color.copy(alpha = 0.85f), radius = w * 0.32f, center = Offset(w * 0.50f, h * 0.56f))
                    drawCircle(outline, radius = w * 0.32f, center = Offset(w * 0.50f, h * 0.56f), style = Stroke(width = w * 0.05f))
                    drawCircle(Color(0xFF9DF08A), radius = w * 0.16f, center = Offset(w * 0.48f, h * 0.52f))
                    drawCircle(Color(0xFFD6FFD0), radius = w * 0.07f, center = Offset(w * 0.40f, h * 0.42f))
                } else if (item == ItemType.STICK) {
                    drawLine(outline, Offset(w * 0.20f, h * 0.82f), Offset(w * 0.80f, h * 0.20f), strokeWidth = w * 0.22f, cap = StrokeCap.Square)
                    drawLine(color, Offset(w * 0.20f, h * 0.82f), Offset(w * 0.80f, h * 0.20f), strokeWidth = w * 0.14f, cap = StrokeCap.Square)
                    drawLine(highlight, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.74f, h * 0.26f), strokeWidth = w * 0.045f)
                } else if (item == ItemType.COAL || item == ItemType.AMBER_SHARD || item == ItemType.CRYSTAL_SHARD ||
                    item == ItemType.CORAL_PEARL || item == ItemType.VOID_SHARD || item == ItemType.TIDE_PEARL ||
                    item == ItemType.ELDER_HEART || item == ItemType.TITAN_EMBER ||
                    item == ItemType.ABYSSAL_CREST || item == ItemType.VOID_CROWN
                ) {
                    val gem = Path().apply {
                        moveTo(w * 0.50f, h * 0.14f)
                        lineTo(w * 0.82f, h * 0.40f)
                        lineTo(w * 0.70f, h * 0.84f)
                        lineTo(w * 0.30f, h * 0.84f)
                        lineTo(w * 0.18f, h * 0.40f)
                        close()
                    }
                    drawPath(gem, color)
                    drawPath(gem, outline, style = Stroke(width = w * 0.055f, join = StrokeJoin.Miter))
                    val topFacet = Path().apply {
                        moveTo(w * 0.50f, h * 0.18f)
                        lineTo(w * 0.72f, h * 0.40f)
                        lineTo(w * 0.50f, h * 0.52f)
                        lineTo(w * 0.28f, h * 0.40f)
                        close()
                    }
                    drawPath(topFacet, highlight.copy(alpha = 0.7f))
                } else {
                    // Isometric Minecraft-style ingot bar
                    val body = Path().apply {
                        moveTo(w * 0.24f, h * 0.32f)
                        lineTo(w * 0.74f, h * 0.24f)
                        lineTo(w * 0.88f, h * 0.48f)
                        lineTo(w * 0.74f, h * 0.74f)
                        lineTo(w * 0.24f, h * 0.78f)
                        lineTo(w * 0.12f, h * 0.54f)
                        close()
                    }
                    drawPath(body, shade)
                    val top = Path().apply {
                        moveTo(w * 0.24f, h * 0.32f)
                        lineTo(w * 0.74f, h * 0.24f)
                        lineTo(w * 0.86f, h * 0.44f)
                        lineTo(w * 0.36f, h * 0.52f)
                        close()
                    }
                    drawPath(top, highlight)
                    drawPath(body, outline, style = Stroke(width = w * 0.055f, join = StrokeJoin.Miter))
                }
            }
        }
    }
}

/**
 * Renders an iconic Minecraft-style 3D isometric cube swatch matching each BlockType's top/side faces and details.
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
        val cx = w * 0.5f

        val base = Color(block.swatchColor)
        val topTint = when (block) {
            BlockType.GRASS -> Color(0xFF5D8F47)
            BlockType.SNOW -> Color(0xFFF0F5F7)
            BlockType.ASTRAL_TURF -> Color(0xFF8C62BD)
            BlockType.OAK_LOG -> Color(0xFF9C7649)
            BlockType.PINE_LOG -> Color(0xFF7D5D3B)
            BlockType.CRAFTING_WORKBENCH -> Color(0xFFB38652)
            else -> Color(
                red = (base.red * 1.20f).coerceAtMost(1f),
                green = (base.green * 1.20f).coerceAtMost(1f),
                blue = (base.blue * 1.20f).coerceAtMost(1f),
                alpha = base.alpha
            )
        }
        val leftTint = when (block) {
            BlockType.GRASS -> Color(0xFF6B4C35)
            BlockType.SNOW -> Color(0xFF6B4C35)
            BlockType.ASTRAL_TURF -> Color(0xFF2E2740)
            else -> base
        }
        val rightTint = Color(
            red = (leftTint.red * 0.74f).coerceAtLeast(0f),
            green = (leftTint.green * 0.74f).coerceAtLeast(0f),
            blue = (leftTint.blue * 0.74f).coerceAtLeast(0f),
            alpha = leftTint.alpha
        )

        // Isometric cube vertices
        val topY = h * 0.08f
        val midTopY = h * 0.28f
        val midCenterY = h * 0.48f
        val botSideY = h * 0.72f
        val botY = h * 0.92f
        val leftX = w * 0.12f
        val rightX = w * 0.88f

        val topFace = Path().apply {
            moveTo(cx, topY)
            lineTo(rightX, midTopY)
            lineTo(cx, midCenterY)
            lineTo(leftX, midTopY)
            close()
        }
        val leftFace = Path().apply {
            moveTo(leftX, midTopY)
            lineTo(cx, midCenterY)
            lineTo(cx, botY)
            lineTo(leftX, botSideY)
            close()
        }
        val rightFace = Path().apply {
            moveTo(cx, midCenterY)
            lineTo(rightX, midTopY)
            lineTo(rightX, botSideY)
            lineTo(cx, botY)
            close()
        }

        drawPath(topFace, topTint)
        drawPath(leftFace, leftTint)
        drawPath(rightFace, rightTint)

        // Block-specific isometric face details
        when (block) {
            BlockType.GRASS, BlockType.SNOW, BlockType.ASTRAL_TURF -> {
                val capLeft = Path().apply {
                    moveTo(leftX, midTopY)
                    lineTo(cx, midCenterY)
                    lineTo(cx, midCenterY + h * 0.12f)
                    lineTo(leftX, midTopY + h * 0.12f)
                    close()
                }
                val capRight = Path().apply {
                    moveTo(cx, midCenterY)
                    lineTo(rightX, midTopY)
                    lineTo(rightX, midTopY + h * 0.12f)
                    lineTo(cx, midCenterY + h * 0.12f)
                    close()
                }
                drawPath(capLeft, topTint.copy(alpha = 0.92f))
                drawPath(capRight, Color(topTint.red * 0.82f, topTint.green * 0.82f, topTint.blue * 0.82f))
            }
            BlockType.COPPER_ORE, BlockType.IRONSTONE_ORE, BlockType.GOLD_ORE,
            BlockType.AMBER_CRYSTAL, BlockType.COAL_ORE, BlockType.CRYSTAL_CLUSTER,
            BlockType.CINDER_ORE, BlockType.VOID_CRYSTAL_ORE -> {
                val hostColor = when (block) {
                    BlockType.CINDER_ORE -> Color(0xFF2B282B)
                    BlockType.VOID_CRYSTAL_ORE -> Color(0xFF262134)
                    else -> Color(0xFF707571)
                }
                drawPath(topFace, Color(hostColor.red * 1.15f, hostColor.green * 1.15f, hostColor.blue * 1.15f))
                drawPath(leftFace, hostColor)
                drawPath(rightFace, Color(hostColor.red * 0.75f, hostColor.green * 0.75f, hostColor.blue * 0.75f))
                // Ore flecks
                drawRect(base, topLeft = Offset(w * 0.22f, h * 0.44f), size = Size(w * 0.11f, h * 0.11f))
                drawRect(base, topLeft = Offset(w * 0.34f, h * 0.62f), size = Size(w * 0.10f, h * 0.10f))
                drawRect(topTint, topLeft = Offset(w * 0.60f, h * 0.50f), size = Size(w * 0.11f, h * 0.11f))
                drawRect(base, topLeft = Offset(w * 0.45f, h * 0.24f), size = Size(w * 0.11f, h * 0.08f))
            }
            BlockType.LANTERN, BlockType.CAMPFIRE, BlockType.SUNKEN_LANTERN -> {
                val core = if (block == BlockType.SUNKEN_LANTERN) Color(0xFF7CF2E8) else Color(0xFFF5C156)
                drawPath(leftFace, Color(0xFF26302E))
                drawPath(rightFace, Color(0xFF1A211F))
                drawRect(core, topLeft = Offset(w * 0.24f, h * 0.48f), size = Size(w * 0.16f, h * 0.22f))
                drawRect(core.copy(alpha = 0.85f), topLeft = Offset(w * 0.60f, h * 0.48f), size = Size(w * 0.16f, h * 0.22f))
            }
            BlockType.FURNACE -> {
                drawPath(topFace, Color(0xFF747876))
                drawPath(leftFace, Color(0xFF5D605E))
                drawPath(rightFace, Color(0xFF434745))
                drawRect(Color(0xFF242220), topLeft = Offset(w * 0.21f, h * 0.52f), size = Size(w * 0.20f, h * 0.22f))
                drawRect(Color(0xFFE86F24), topLeft = Offset(w * 0.24f, h * 0.58f), size = Size(w * 0.14f, h * 0.12f))
            }
            BlockType.STORAGE_CHEST -> {
                drawLine(Color(0xFF45311E), Offset(leftX, midTopY + h * 0.14f), Offset(cx, midCenterY + h * 0.14f), strokeWidth = h * 0.055f)
                drawLine(Color(0xFF45311E), Offset(cx, midCenterY + h * 0.14f), Offset(rightX, midTopY + h * 0.14f), strokeWidth = h * 0.055f)
                drawRect(Color(0xFFE3B644), topLeft = Offset(w * 0.27f, h * 0.47f), size = Size(w * 0.08f, h * 0.14f))
            }
            BlockType.CRAFTING_WORKBENCH -> {
                // Dark grid lines across top & saw/tool marks on side
                drawLine(Color(0xFF5A3F25), Offset(cx - w * 0.13f, h * 0.18f), Offset(cx + w * 0.13f, h * 0.38f), strokeWidth = 1.5f)
                drawLine(Color(0xFF5A3F25), Offset(cx + w * 0.13f, h * 0.18f), Offset(cx - w * 0.13f, h * 0.38f), strokeWidth = 1.5f)
                drawRect(Color(0xFF5A3F25), topLeft = Offset(w * 0.22f, h * 0.50f), size = Size(w * 0.18f, h * 0.16f))
            }
            BlockType.ASHEN_PORTAL, BlockType.VOID_PORTAL, BlockType.DROWNED_PORTAL, BlockType.RETURN_PORTAL -> {
                drawPath(topFace, Color(0xFF24212B))
                drawPath(leftFace, base)
                drawPath(rightFace, rightTint)
                drawCircle(Color.White.copy(alpha = 0.78f), radius = w * 0.09f, center = Offset(w * 0.31f, h * 0.58f))
            }
            BlockType.ELDER_ALTAR, BlockType.CINDER_ALTAR, BlockType.TIDE_ALTAR, BlockType.VOID_ALTAR -> {
                drawPath(topFace, Color(0xFF2A302C))
                drawPath(leftFace, Color(0xFF202422))
                drawPath(rightFace, Color(0xFF151817))
                drawCircle(base, radius = w * 0.13f, center = Offset(cx, h * 0.28f))
                drawRect(base, topLeft = Offset(w * 0.24f, h * 0.46f), size = Size(w * 0.16f, h * 0.24f))
                drawRect(topTint, topLeft = Offset(w * 0.60f, h * 0.46f), size = Size(w * 0.16f, h * 0.24f))
            }
            BlockType.GLASS -> {
                drawPath(topFace, Color(0x66DCEEF5))
                drawPath(leftFace, Color(0x44B8D4DD))
                drawPath(rightFace, Color(0x3394B7C2))
                drawLine(Color.White.copy(alpha = 0.85f), Offset(w * 0.22f, h * 0.44f), Offset(w * 0.36f, h * 0.58f), strokeWidth = 2f)
            }
            BlockType.PLANKS, BlockType.THATCH_ROOF -> {
                drawLine(rightTint, Offset(leftX, midTopY + h * 0.14f), Offset(cx, midCenterY + h * 0.14f), strokeWidth = 1.4f)
                drawLine(rightTint, Offset(leftX, midTopY + h * 0.28f), Offset(cx, midCenterY + h * 0.28f), strokeWidth = 1.4f)
            }
            else -> Unit
        }

        // Crisp dark isometric outline + inner ridge highlight
        val outer = Path().apply {
            moveTo(cx, topY)
            lineTo(rightX, midTopY)
            lineTo(rightX, botSideY)
            lineTo(cx, botY)
            lineTo(leftX, botSideY)
            lineTo(leftX, midTopY)
            close()
        }
        drawPath(outer, Color(0xCC111512), style = Stroke(width = w * 0.045f, join = StrokeJoin.Miter))
        drawLine(Color.White.copy(alpha = 0.22f), Offset(leftX, midTopY), Offset(cx, midCenterY), strokeWidth = 1f)
        drawLine(Color.White.copy(alpha = 0.18f), Offset(cx, midCenterY), Offset(rightX, midTopY), strokeWidth = 1f)
    }
}
