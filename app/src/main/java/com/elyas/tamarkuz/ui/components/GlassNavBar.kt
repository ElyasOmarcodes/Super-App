package com.elyas.tamarkuz.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.elyas.tamarkuz.ui.theme.Brand
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

data class NavItem(val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val badge: Boolean = false)

/**
 * A floating pill of frosted glass, like the tab bars of iOS 26 and the new
 * Telegram: the content scrolls underneath and shows through blurred, and a
 * lens of light springs to the selected tab.
 */
@Composable
fun GlassNavBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val dark = MaterialTheme.colorScheme.background.red < 0.3f
    val shape = RoundedCornerShape(32.dp)
    val glass = MaterialTheme.colorScheme.surface
    val rim = if (dark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.85f)

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(68.dp)
            .shadow(24.dp, shape, ambientColor = Color(0x337F52FF), spotColor = Color(0x2A2A0E77))
            .clip(shape)
            .hazeEffect(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = glass,
                    tints = listOf(HazeTint(glass.copy(alpha = if (dark) 0.62f else 0.58f))),
                    blurRadius = 26.dp,
                    noiseFactor = 0.06f,
                ),
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(rim, rim.copy(alpha = rim.alpha * 0.25f))),
                shape,
            )
            .padding(6.dp)
    ) {
        val itemWidth = maxWidth / items.size
        val lensX by animateDpAsState(itemWidth * selected, spring(dampingRatio = 0.68f, stiffness = 380f), label = "lens")

        // The lens: a brighter pill of tinted glass under the selected tab.
        Box(
            Modifier
                .offset(x = lensX)
                .width(itemWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.30f else 0.16f),
                            MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.18f else 0.09f),
                        )
                    )
                )
                .border(0.8.dp, Color.White.copy(alpha = if (dark) 0.10f else 0.7f), RoundedCornerShape(26.dp))
        )

        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
            items.forEachIndexed { i, item ->
                val isSelected = i == selected
                val tint by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "tabTint",
                )
                val scale by animateFloatAsState(if (isSelected) 1.08f else 1f, spring(dampingRatio = 0.4f, stiffness = 500f), label = "tabScale")
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (!isSelected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box {
                        Icon(
                            if (isSelected) item.selectedIcon else item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(24.dp).scale(scale),
                        )
                        if (item.badge) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 3.dp, y = (-2).dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Brand.Coral)
                                    .border(1.5.dp, glass, CircleShape)
                            )
                        }
                    }
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
            }
        }
    }
}
