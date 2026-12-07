package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.player.ItemStack
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

val McPanelBg = Color(0xFF232B25)
val McPanelBevelLight = Color(0xFF536356)
val McPanelBevelDark = Color(0xFF101411)
val McSlotRecessedBg = Color(0xFF1A211C)
val McSlotShadowEdge = Color(0xFF0A0D0B)
val McSlotLightEdge = Color(0xFF556658)
val McHotbarBg = Color(0xE6161C18)

/**
 * Classic Minecraft tactile beveled window panel (outer dark border + top-left highlight + bottom-right shadow).
 */
@Composable
fun MinecraftWindowCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(McPanelBg)
            .drawBehind {
                val edge = 3.dp.toPx()
                drawLine(McPanelBevelLight, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = edge)
                drawLine(McPanelBevelLight, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = edge)
                drawLine(McPanelBevelDark, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = edge)
                drawLine(McPanelBevelDark, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = edge)
            }
            .border(2.dp, Color(0xFF0B0E0C), RoundedCornerShape(10.dp))
    ) {
        content()
    }
}

@Composable
fun TouchModeTogglePill(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (active) accent.copy(alpha = 0.28f) else McSlotRecessedBg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, if (active) accent else StoneBorder),
        modifier = modifier
            .height(36.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) accent else MutedLichen
            )
        }
    }
}

@Composable
fun HeldCursorBanner(
    cursor: ItemStack?,
    emptyHint: String,
    onReturnCursor: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (cursor != null) Color(0xFF283A2C) else McSlotRecessedBg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, if (cursor != null) SunlitAmber else StoneBorder),
        modifier = modifier
            .clickable(enabled = cursor != null, onClick = onReturnCursor)
            .testTag("held_cursor_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (cursor != null) {
                ItemStackIcon(stack = cursor, size = 20.dp)
                Text(
                    text = "${cursor.displayName} ×${cursor.count}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SunlitAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedLichen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Renders proportional square slots in clean columns so Minecraft Pack/Hotbar/Chest grids
 * never stretch into wide rectangles on tablets or wide landscape screens.
 */
@Composable
fun MinecraftSquareGrid(
    rows: Int,
    columns: Int,
    maxSlotSize: Dp = 46.dp,
    spacing: Dp = 4.dp,
    modifier: Modifier = Modifier,
    slotContent: @Composable (row: Int, col: Int, slotSize: Dp) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val totalSpacing = spacing * (columns - 1)
        val computed = ((maxWidth - totalSpacing) / columns).coerceAtMost(maxSlotSize).coerceAtLeast(32.dp)
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            for (r in 0 until rows) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (c in 0 until columns) {
                        slotContent(r, c, computed)
                    }
                }
            }
        }
    }
}

/**
 * Classic Minecraft recessed 3D-bevel slot with tap, long-press, durability bar, drop-shadow stack count, and ghost hint.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinecraftSlotBox(
    stack: ItemStack?,
    selected: Boolean,
    accentAmber: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit = {},
    ghostItemId: Int = 0,
    hideCount: Boolean = false,
    slotNumberHint: Int? = null,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var isFocused by remember { mutableStateOf(false) }
    val outerBorderColor = when {
        isFocused -> Color(0xFF7CF5EE)
        accentAmber -> WarmParchment
        selected -> SunlitAmber
        ghostItemId > 0 -> SunlitAmber.copy(alpha = 0.55f)
        else -> McSlotShadowEdge
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (accentAmber || isFocused) Color(0xFF28312A) else McSlotRecessedBg)
            .drawBehind {
                val stroke = 2.dp.toPx()
                drawLine(McSlotShadowEdge, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = stroke)
                drawLine(McSlotShadowEdge, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = stroke)
                drawLine(McSlotLightEdge, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = stroke)
                drawLine(McSlotLightEdge, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = stroke)
            }
            .border(if (isFocused || selected || accentAmber) 2.dp else 1.dp, outerBorderColor, RoundedCornerShape(3.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .combinedClickable(
                onClick = onTap,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        if (slotNumberHint != null) {
            Text(
                text = slotNumberHint.toString(),
                fontSize = 9.sp,
                lineHeight = 9.sp,
                color = MutedLichen.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 1.dp)
            )
        }

        if (stack != null) {
            ItemStackIcon(stack = stack, size = 28.dp)
            if (!hideCount && stack.count > 1) {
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
        } else if (ghostItemId > 0) {
            Box(modifier = Modifier.alpha(0.36f)) {
                ItemIdIcon(itemId = ghostItemId, size = 26.dp)
            }
        }
    }
}
