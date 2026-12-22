package com.anonamit.emptyjar.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Liquor
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJTouchTarget

/**
 * Floating glass chrome (v3): the toolbar row for pushed screens and
 * the compact floating nav dock. Top-level screens have no toolbar
 * and no back button — they use a large title in the content.
 */

/**
 * Toolbar for pushed screens: glass back/close control on the left,
 * centred title, optional actions on the right. Not a pill card —
 * just the floating controls over the studio background.
 * Screens add status-bar padding above it.
 */
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    backContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(GlassChromeSize.toolbarHeight)
    ) {
        if (onBack != null) {
            GlassIconButton(
                icon = backIcon,
                contentDescription = backContentDescription,
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 64.dp)
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            content = actions
        )
    }
}

/** One destination in the floating dock. [slot] counts the centre add action. */
private data class NavItemSpec(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val slot: Int
)

private val navItems = listOf(
    NavItemSpec("home", "Jar", Icons.Filled.Liquor, slot = 0),
    NavItemSpec("notes", "Memories", Icons.Filled.StickyNote2, slot = 1),
    NavItemSpec("wrapped", "Wrapped", Icons.Filled.AutoAwesome, slot = 3),
    NavItemSpec("settings", "Settings", Icons.Filled.Settings, slot = 4)
)

private const val DOCK_SLOTS = 5
private const val ADD_SLOT = 2

/**
 * Compact floating glass dock: Jar, Memories, a centred ice-blue
 * add-memory control, Wrapped, Settings. A muted indicator pill
 * glides behind the selected destination on a spring; the selected
 * icon/label take the accent. Every target is at least 48dp.
 * The caller positions it with navigation-bar insets.
 */
@Composable
fun GlassBottomNav(
    currentRoute: String?,
    onJar: () -> Unit,
    onNotes: () -> Unit,
    onAdd: () -> Unit,
    onWrapped: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val callbacks = mapOf(
        "home" to onJar,
        "notes" to onNotes,
        "wrapped" to onWrapped,
        "settings" to onSettings
    )
    val selectedSlot = navItems.firstOrNull { it.route == currentRoute }?.slot

    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(EJRadius.dock),
        shadowElevation = 14.dp,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val slotWidth = maxWidth / DOCK_SLOTS
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * (selectedSlot ?: 0),
                animationSpec = GlassMotion.sheetSpring(),
                label = "dockIndicator"
            )

            // Gliding active indicator.
            if (selectedSlot != null) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(GlassChromeSize.dockItemHeight)
                        .padding(horizontal = 3.dp)
                        .clip(RoundedCornerShape(EJRadius.pill))
                        .background(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (slot in 0 until DOCK_SLOTS) {
                    if (slot == ADD_SLOT) {
                        Box(
                            modifier = Modifier
                                .width(slotWidth)
                                .height(GlassChromeSize.dockItemHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            AddMemoryControl(onClick = onAdd)
                        }
                    } else {
                        val item = navItems.first { it.slot == slot }
                        NavItem(
                            spec = item,
                            selected = currentRoute == item.route,
                            onClick = callbacks.getValue(item.route),
                            modifier = Modifier.width(slotWidth)
                        )
                    }
                }
            }
        }
    }
}

/** The centred add-memory control: solid ice blue, glass rim, 48dp. */
@Composable
private fun AddMemoryControl(onClick: () -> Unit) {
    val palette = glassPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(EJTouchTarget.min)
            .glassPressScale(interactionSource, GlassMotion.PRESS_SCALE_STRONG)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = palette.shadow,
                spotColor = palette.shadow
            )
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .background(
                if (pressed) Color.Black.copy(alpha = 0.12f) else Color.Transparent
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(palette.borderTop, palette.borderBottom)
                ),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = "Add a memory" },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun NavItem(
    spec: NavItemSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember(spec.route) { MutableInteractionSource() }
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = GlassMotion.sheetSpring(),
        label = "navFg"
    )
    Column(
        modifier = modifier
            .height(GlassChromeSize.dockItemHeight)
            .glassPressScale(interactionSource)
            .clip(RoundedCornerShape(EJRadius.pill))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                contentDescription = spec.label
                this.selected = selected
            }
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(23.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = spec.label,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}
