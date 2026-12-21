package com.anonamit.emptyjar.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.Amber
import com.anonamit.emptyjar.ui.theme.AmberDark
import com.anonamit.emptyjar.ui.theme.AmberDarker
import com.anonamit.emptyjar.ui.theme.InkDeep
import com.anonamit.emptyjar.ui.theme.NightAmber

/**
 * Floating glass chrome: the header pill that replaces the top app bar,
 * and the bottom navigation pill with a raised centre "add slip" action.
 * Both float over the ambient scene so the jar stays centre-stage.
 */

/**
 * Floating header: optional back button, serif title, and actions,
 * all inside a glass pill. Screens add status-bar padding above it.
 */
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    GlassPill(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Spacer(Modifier.width(6.dp))
            } else {
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            actions()
        }
    }
}

/** One destination in the floating bottom navigation. */
private data class NavItemSpec(
    val route: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Floating bottom navigation pill: Jar, Notes, a raised amber
 * "add slip" action in the centre, Wrapped, and Settings.
 * The selected destination glows amber; every target is 48dp+.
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
    val items = listOf(
        NavItemSpec("home", "Jar", Icons.Filled.Liquor),
        NavItemSpec("notes", "Notes", Icons.Filled.StickyNote2)
    )
    val trailing = listOf(
        NavItemSpec("wrapped", "Wrapped", Icons.Filled.AutoAwesome),
        NavItemSpec("settings", "Settings", Icons.Filled.Settings)
    )
    val callbacks = mapOf(
        "home" to onJar,
        "notes" to onNotes,
        "wrapped" to onWrapped,
        "settings" to onSettings
    )

    Box(modifier = modifier) {
        GlassPill(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    NavItem(
                        spec = item,
                        selected = currentRoute == item.route,
                        onClick = callbacks.getValue(item.route),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.width(64.dp))
                trailing.forEach { item ->
                    NavItem(
                        spec = item,
                        selected = currentRoute == item.route,
                        onClick = callbacks.getValue(item.route),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Raised centre action: drop a new slip in the jar.
        val palette = glassPalette()
        val dark = isGlassDark()
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(58.dp)
                .glassPressScale(interactionSource, GlassMotion.PRESS_SCALE_STRONG)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = palette.shadow,
                    spotColor = palette.shadow
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        if (dark) listOf(NightAmber, Amber)
                        else listOf(AmberDark, AmberDarker)
                    )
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
                    onClick = onAdd
                )
                .semantics { contentDescription = "Add a slip" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = if (dark) InkDeep else Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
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
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
        } else {
            Color.Transparent
        },
        animationSpec = GlassMotion.sheetSpring(),
        label = "navBg"
    )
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
            .heightIn(min = 52.dp)
            .glassPressScale(interactionSource)
            .clip(RoundedCornerShape(GlassRadius.pill))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics {
                contentDescription = spec.label + if (selected) ", selected" else ""
            }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = spec.icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}
