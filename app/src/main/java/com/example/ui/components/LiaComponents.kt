package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalLiaColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@DrawableRes
fun characterDrawableForId(id: String): Int = when (id) {
    "headphones" -> R.drawable.img_lia_headphones_1797514371916
    "saree" -> R.drawable.img_lia_saree_1797514372465
    else -> R.drawable.img_lia_original_1797514371304
}

@Composable
fun GlowingOrbCanvas(
    modifier: Modifier = Modifier,
    orbStyle: String = "Classic",
    audioLevel: Float = 0f,
    isActive: Boolean = false,
    reduceMotion: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "orb_transition")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reduceMotion) 8000 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reduceMotion) 4000 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val (coreColor, midColor, outerGlow) = when (orbStyle) {
        "Nebula" -> Triple(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF38BDF8))
        "Aurora" -> Triple(Color(0xFF38BDF8), Color(0xFF2DD4BF), Color(0xFFA855F7))
        else -> Triple(Color(0xFFD8B4FE), Color(0xFF8B5CF6), Color(0xFF38BDF8))
    }

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val audioBoost = if (isActive) (1f + audioLevel * 0.16f) else 1f
        val dynamicScale = (if (reduceMotion) 1f else pulse) * audioBoost

        // Outer ambient halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    midColor.copy(alpha = 0.45f),
                    outerGlow.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 1.15f * dynamicScale
            ),
            radius = radius * 1.15f * dynamicScale,
            center = center
        )

        // Core sphere
        val highlightOffset = Offset(
            center.x - radius * 0.22f + (if (reduceMotion) 0f else cos(phase) * radius * 0.06f),
            center.y - radius * 0.24f + (if (reduceMotion) 0f else sin(phase) * radius * 0.06f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.92f),
                    coreColor,
                    midColor,
                    Color(0xFF241354)
                ),
                center = highlightOffset,
                radius = radius * 0.88f
            ),
            radius = radius * 0.78f * dynamicScale,
            center = center
        )

        // Swirling energy ring
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    outerGlow.copy(alpha = 0.85f),
                    coreColor.copy(alpha = 0.4f),
                    Color(0xFFF5B73B).copy(alpha = 0.7f),
                    outerGlow.copy(alpha = 0.85f)
                ),
                center = center
            ),
            radius = radius * 0.82f * dynamicScale,
            center = center,
            style = Stroke(width = (radius * 0.06f).coerceAtLeast(2f))
        )
    }
}

@Composable
fun LiaGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalLiaColors.current.cardBorder,
    backgroundColor: Color = LocalLiaColors.current.surfaceCard.copy(alpha = 0.92f),
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(content = content)
    }
}

@Composable
fun LiaIconTile(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    containerColor: Color = Color(0xFF6D35E8),
    size: Dp = 40.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(containerColor, containerColor.copy(alpha = 0.75f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun LiaTopBackBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val liaColors = LocalLiaColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = liaColors.surfaceCard,
            border = BorderStroke(1.dp, liaColors.cardBorder)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Navigate back",
                    tint = liaColors.textPrimary
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = liaColors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        trailingContent?.invoke()
    }
}

@Composable
fun LiaSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val liaColors = LocalLiaColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = liaColors.accentViolet,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = liaColors.textPrimary,
            letterSpacing = 1.sp,
            modifier = Modifier.weight(1f)
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = liaColors.textSecondary
            )
        }
    }
}

@Composable
fun AudioWaveformLine(
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    audioLevel: Float = 0f,
    reduceMotion: Boolean = false
) {
    val liaColors = LocalLiaColors.current
    val transition = rememberInfiniteTransition(label = "wave")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (reduceMotion) 3200 else 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_shift"
    )

    Canvas(modifier = modifier.height(22.dp)) {
        val barCount = 34
        val step = size.width / barCount
        val midY = size.height / 2f
        for (i in 0 until barCount) {
            val normDist = kotlin.math.abs(i - barCount / 2f) / (barCount / 2f)
            val envelope = (1f - normDist * 0.7f)
            val waveVal = if (isActive && !reduceMotion) {
                (sin(shift + i * 0.55f) * 0.5f + 0.5f) * (0.4f + audioLevel * 0.6f)
            } else {
                if (i % 4 == 0) 0.5f else 0.16f
            }
            val barH = (size.height * waveVal * envelope).coerceAtLeast(3f)
            drawLine(
                color = liaColors.accentViolet.copy(alpha = if (isActive) 0.9f else 0.55f),
                start = Offset(i * step + step / 2f, midY - barH / 2f),
                end = Offset(i * step + step / 2f, midY + barH / 2f),
                strokeWidth = 3f
            )
        }
    }
}

enum class MainNavTab { HOME, CHAT, HISTORY, SETTINGS }

@Composable
fun FloatingBottomNavBar(
    selectedTab: MainNavTab,
    orbStyle: String,
    reduceMotion: Boolean,
    onTabSelected: (MainNavTab) -> Unit,
    onOrbClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liaColors = LocalLiaColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(16.dp, RoundedCornerShape(34.dp)),
            shape = RoundedCornerShape(34.dp),
            color = liaColors.navCapsuleBg.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, liaColors.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavTabItem(
                    label = "Home",
                    selected = selectedTab == MainNavTab.HOME,
                    activeIcon = Icons.Rounded.Home,
                    inactiveIcon = Icons.Outlined.Home,
                    testTag = "nav_home",
                    onClick = { onTabSelected(MainNavTab.HOME) },
                    modifier = Modifier.weight(1f)
                )
                NavTabItem(
                    label = "Chat",
                    selected = selectedTab == MainNavTab.CHAT,
                    activeIcon = Icons.Rounded.ChatBubble,
                    inactiveIcon = Icons.Outlined.ChatBubbleOutline,
                    testTag = "nav_chat",
                    onClick = { onTabSelected(MainNavTab.CHAT) },
                    modifier = Modifier.weight(1f)
                )
                // Center spacer for floating Orb button
                Spacer(modifier = Modifier.width(68.dp))
                NavTabItem(
                    label = "History",
                    selected = selectedTab == MainNavTab.HISTORY,
                    activeIcon = Icons.Rounded.History,
                    inactiveIcon = Icons.Outlined.History,
                    testTag = "nav_history",
                    onClick = { onTabSelected(MainNavTab.HISTORY) },
                    modifier = Modifier.weight(1f)
                )
                NavTabItem(
                    label = "Settings",
                    selected = selectedTab == MainNavTab.SETTINGS,
                    activeIcon = Icons.Rounded.Settings,
                    inactiveIcon = Icons.Outlined.Settings,
                    testTag = "nav_settings",
                    onClick = { onTabSelected(MainNavTab.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Protruding Glowing Orb Button in Center
        Box(
            modifier = Modifier
                .offset(y = (-22).dp)
                .size(66.dp)
                .clip(CircleShape)
                .background(liaColors.background)
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(liaColors.accentGold, liaColors.accentViolet)),
                    shape = CircleShape
                )
                .clickable(onClick = onOrbClicked)
                .testTag("nav_center_orb"),
            contentAlignment = Alignment.Center
        ) {
            GlowingOrbCanvas(
                modifier = Modifier.size(56.dp),
                orbStyle = orbStyle,
                reduceMotion = reduceMotion
            )
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    selected: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liaColors = LocalLiaColors.current
    val tint = if (selected) liaColors.accentGold else liaColors.textSecondary
    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) activeIcon else inactiveIcon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint
        )
        if (selected) {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(liaColors.accentGold)
            )
        }
    }
}
