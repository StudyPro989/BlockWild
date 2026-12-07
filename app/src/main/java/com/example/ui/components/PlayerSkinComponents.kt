package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.player.BackAccessory
import com.example.engine.player.HeadgearStyle
import com.example.engine.player.PlayerSkin
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MossStoneSurface
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

@Composable
fun PlayerSkinPreviewCanvas(
    skin: PlayerSkin,
    heldItemId: Int = 0,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val outline = Color(0xFF0E120F)

            val skinC = Color(skin.skinColor)
            val hairHelmC = Color(skin.hairOrHelmColor)
            val eyeC = Color(skin.eyeColor)
            val tunicC = Color(skin.tunicColor)
            val accentC = Color(skin.tunicAccentColor)
            val sleeveC = Color(skin.sleeveColor)
            val trouserC = Color(skin.trouserColor)
            val bootC = Color(skin.bootColor)
            val backC = Color(skin.backAccessoryColor)

            // Subtle floor shadow
            drawOval(
                color = Color(0x55000000),
                topLeft = Offset(w * 0.16f, h * 0.90f),
                size = Size(w * 0.68f, h * 0.08f)
            )

            // Back Accessory peeking behind shoulders
            when (skin.backAccessory) {
                BackAccessory.CAPE -> {
                    drawRect(backC, Offset(w * 0.16f, h * 0.36f), Size(w * 0.68f, h * 0.44f))
                    drawRect(outline, Offset(w * 0.16f, h * 0.36f), Size(w * 0.68f, h * 0.44f), style = Stroke(2f))
                }
                BackAccessory.TRAVEL_PACK -> {
                    drawRect(backC, Offset(w * 0.17f, h * 0.31f), Size(w * 0.66f, h * 0.24f))
                    drawRect(accentC, Offset(w * 0.17f, h * 0.31f), Size(w * 0.66f, h * 0.06f))
                }
                BackAccessory.QUIVER -> {
                    drawRect(backC, Offset(w * 0.66f, h * 0.22f), Size(w * 0.14f, h * 0.24f))
                    drawRect(accentC, Offset(w * 0.68f, h * 0.18f), Size(w * 0.10f, h * 0.06f))
                }
            }

            // Legs (Trousers + Boots)
            drawRect(trouserC, Offset(w * 0.26f, h * 0.65f), Size(w * 0.22f, h * 0.20f))
            drawRect(trouserC, Offset(w * 0.52f, h * 0.65f), Size(w * 0.22f, h * 0.20f))
            drawRect(bootC, Offset(w * 0.25f, h * 0.83f), Size(w * 0.23f, h * 0.11f))
            drawRect(bootC, Offset(w * 0.52f, h * 0.83f), Size(w * 0.23f, h * 0.11f))
            drawRect(outline, Offset(w * 0.26f, h * 0.65f), Size(w * 0.22f, h * 0.29f), style = Stroke(2f))
            drawRect(outline, Offset(w * 0.52f, h * 0.65f), Size(w * 0.22f, h * 0.29f), style = Stroke(2f))

            // Torso & Accent Belt / Collar
            drawRect(tunicC, Offset(w * 0.24f, h * 0.33f), Size(w * 0.52f, h * 0.33f))
            drawRect(accentC, Offset(w * 0.24f, h * 0.55f), Size(w * 0.52f, h * 0.06f))
            drawRect(accentC.copy(alpha = 0.85f), Offset(w * 0.36f, h * 0.33f), Size(w * 0.28f, h * 0.07f))
            drawRect(outline, Offset(w * 0.24f, h * 0.33f), Size(w * 0.52f, h * 0.33f), style = Stroke(2f))

            // Left & Right Arms (Sleeves + Hands)
            drawRect(sleeveC, Offset(w * 0.08f, h * 0.33f), Size(w * 0.15f, h * 0.20f))
            drawRect(skinC, Offset(w * 0.09f, h * 0.52f), Size(w * 0.14f, h * 0.12f))
            drawRect(outline, Offset(w * 0.08f, h * 0.33f), Size(w * 0.15f, h * 0.31f), style = Stroke(2f))

            drawRect(sleeveC, Offset(w * 0.77f, h * 0.33f), Size(w * 0.15f, h * 0.20f))
            drawRect(skinC, Offset(w * 0.77f, h * 0.52f), Size(w * 0.14f, h * 0.12f))
            drawRect(outline, Offset(w * 0.77f, h * 0.33f), Size(w * 0.15f, h * 0.31f), style = Stroke(2f))

            // Head
            drawRect(skinC, Offset(w * 0.26f, h * 0.08f), Size(w * 0.48f, h * 0.25f))
            drawRect(outline, Offset(w * 0.26f, h * 0.08f), Size(w * 0.48f, h * 0.25f), style = Stroke(2f))

            // Eyes
            drawRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.33f, h * 0.19f), Size(w * 0.10f, h * 0.055f))
            drawRect(Color.White.copy(alpha = 0.85f), Offset(w * 0.57f, h * 0.19f), Size(w * 0.10f, h * 0.055f))
            drawRect(eyeC, Offset(w * 0.36f, h * 0.19f), Size(w * 0.07f, h * 0.055f))
            drawRect(eyeC, Offset(w * 0.57f, h * 0.19f), Size(w * 0.07f, h * 0.055f))

            // Headgear Style
            when (skin.headgearStyle) {
                HeadgearStyle.HAIR_CAP -> {
                    drawRect(hairHelmC, Offset(w * 0.24f, h * 0.05f), Size(w * 0.52f, h * 0.10f))
                    drawRect(hairHelmC, Offset(w * 0.24f, h * 0.12f), Size(w * 0.07f, h * 0.09f))
                    drawRect(hairHelmC, Offset(w * 0.69f, h * 0.12f), Size(w * 0.07f, h * 0.09f))
                }
                HeadgearStyle.VISOR_HELM -> {
                    drawRect(hairHelmC, Offset(w * 0.23f, h * 0.05f), Size(w * 0.54f, h * 0.11f))
                    drawRect(hairHelmC, Offset(w * 0.23f, h * 0.14f), Size(w * 0.08f, h * 0.19f))
                    drawRect(hairHelmC, Offset(w * 0.69f, h * 0.14f), Size(w * 0.08f, h * 0.19f))
                    drawRect(accentC, Offset(w * 0.44f, h * 0.01f), Size(w * 0.12f, h * 0.07f))
                }
                HeadgearStyle.HOOD, HeadgearStyle.FUR_HOOD -> {
                    drawRect(hairHelmC, Offset(w * 0.22f, h * 0.04f), Size(w * 0.56f, h * 0.11f))
                    drawRect(hairHelmC, Offset(w * 0.21f, h * 0.12f), Size(w * 0.08f, h * 0.22f))
                    drawRect(hairHelmC, Offset(w * 0.71f, h * 0.12f), Size(w * 0.08f, h * 0.22f))
                }
                HeadgearStyle.BANDANA -> {
                    drawRect(hairHelmC, Offset(w * 0.24f, h * 0.06f), Size(w * 0.52f, h * 0.09f))
                    drawRect(accentC, Offset(w * 0.24f, h * 0.13f), Size(w * 0.52f, h * 0.045f))
                }
                HeadgearStyle.WORK_CAP -> {
                    drawRect(hairHelmC, Offset(w * 0.24f, h * 0.05f), Size(w * 0.52f, h * 0.09f))
                    drawRect(accentC, Offset(w * 0.22f, h * 0.12f), Size(w * 0.58f, h * 0.04f))
                }
            }
        }

        if (heldItemId > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 14.dp, end = 1.dp)
            ) {
                ItemIdIcon(itemId = heldItemId, size = 18.dp)
            }
        }
    }
}

@Composable
fun PlayerSkinWardrobeModal(
    currentSkin: PlayerSkin,
    onSelectSkin: (PlayerSkin) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.84f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        MinecraftWindowCard(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Explorer Wardrobe",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = WarmParchment
                        )
                        Text(
                            text = "Choose your voxel skin for 3rd-person, held hand, and inventory preview",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedLichen
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_skin_wardrobe_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Wardrobe", tint = WarmParchment)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Left: Spotlight Live Preview
                    Surface(
                        color = Color(0xFF19201B),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.5.dp, SunlitAmber.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "EQUIPPED SKIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = SunlitAmber
                            )
                            PlayerSkinPreviewCanvas(
                                skin = currentSkin,
                                modifier = Modifier.size(width = 110.dp, height = 160.dp)
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = currentSkin.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmParchment
                                )
                                Text(
                                    text = currentSkin.tagline,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedLichen,
                                    maxLines = 2
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        currentSkin.tunicColor,
                                        currentSkin.tunicAccentColor,
                                        currentSkin.hairOrHelmColor,
                                        currentSkin.backAccessoryColor
                                    ).forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(1.dp, WarmParchment.copy(alpha = 0.5f), CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Right: Selectable Skin Cards
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(0.62f)
                            .fillMaxHeight()
                    ) {
                        items(PlayerSkin.entries, key = { it.id }) { skin ->
                            val selected = skin == currentSkin
                            Surface(
                                color = if (selected) MossEmerald.copy(alpha = 0.24f) else MossStoneSurface,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) SunlitAmber else StoneBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSkin(skin) }
                                    .testTag("skin_option_${skin.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 48.dp, height = 72.dp)
                                            .background(Color(0xFF171D19), RoundedCornerShape(6.dp))
                                            .border(1.dp, StoneBorder, RoundedCornerShape(6.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PlayerSkinPreviewCanvas(
                                            skin = skin,
                                            modifier = Modifier.size(width = 40.dp, height = 62.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = skin.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = WarmParchment,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = "Equipped",
                                                    tint = SunlitAmber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = skin.tagline,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedLichen,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
