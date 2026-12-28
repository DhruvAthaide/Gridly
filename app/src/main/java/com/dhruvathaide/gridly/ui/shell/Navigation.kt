package com.dhruvathaide.gridly.ui.shell

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ripple
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhruvathaide.gridly.R
import com.dhruvathaide.gridly.ui.theme.BorderSubtle
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary

enum class Tab(val label: String, @DrawableRes val icon: Int) {
    HOME("Home", R.drawable.ic_flag_checkered),
    PIT_WALL("Pit Wall", R.drawable.ic_speed),
    STANDINGS("Standings", R.drawable.ic_trophy),
    CIRCUIT("Circuit", R.drawable.ic_circuit),
    SETTINGS("Settings", R.drawable.ic_settings)
}

private val BAR_HEIGHT: Dp = 64.dp
private val RAIL_WIDTH: Dp = 92.dp

/** Above these, the longest label no longer fits in a fifth of the bar. */
private const val MAX_LABEL_FONT_SCALE = 1.25f
private const val NARROW_LABEL_FONT_SCALE = 1f
private val NARROW_ITEM_WIDTH: Dp = 72.dp

@Composable
private fun CappedFontScale(maxScale: Float, content: @Composable () -> Unit) {
    val density: Density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(maxScale)),
        content = content
    )
}

@Composable
fun GridlyBottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(CarbonFiber)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(BorderSubtle))
        BoxWithConstraints(Modifier.fillMaxWidth().height(BAR_HEIGHT)) {
            val itemWidth: Dp = maxWidth / Tab.entries.size
            val indicatorStart: Dp by animateDpAsState(
                targetValue = itemWidth * selected.ordinal,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
                label = "indicator"
            )
            Box(
                Modifier
                    .offset(x = indicatorStart + itemWidth / 4)
                    .size(width = itemWidth / 2, height = 3.dp)
                    .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                Tab.entries.forEach { tab ->
                    val maxScale: Float = if (itemWidth < NARROW_ITEM_WIDTH) NARROW_LABEL_FONT_SCALE else MAX_LABEL_FONT_SCALE
                    NavigationItem(tab, tab == selected, onSelect, maxScale, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

/** For wide screens. Scrolls, because a phone in landscape is wide but short. */
@Composable
fun GridlyRail(selected: Tab, onSelect: (Tab) -> Unit) {
    Row(Modifier.fillMaxHeight().background(CarbonFiber)) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                .width(RAIL_WIDTH)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .selectableGroup()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
        ) {
            Tab.entries.forEach { tab ->
                val pill: Color by animateColorAsState(
                    targetValue = if (tab == selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    label = "pill"
                )
                NavigationItem(
                    tab, tab == selected, onSelect, MAX_LABEL_FONT_SCALE,
                    Modifier.padding(horizontal = 8.dp).fillMaxWidth().height(52.dp)
                        .clip(RoundedCornerShape(14.dp)).background(pill)
                )
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(BorderSubtle))
    }
}

@Composable
private fun NavigationItem(
    tab: Tab,
    isSelected: Boolean,
    onSelect: (Tab) -> Unit,
    maxLabelScale: Float,
    modifier: Modifier
) {
    val scale: Float by animateFloatAsState(
        targetValue = if (isSelected) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scale"
    )
    val tint: Color by animateColorAsState(if (isSelected) TextPrimary else TextSecondary, label = "tint")
    Column(
        modifier = modifier.selectable(
            selected = isSelected,
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(),
            role = Role.Tab,
            onClick = { onSelect(tab) }
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp).graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        )
        CappedFontScale(maxLabelScale) {
            Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 11.sp,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp)
            )
        }
    }
}
