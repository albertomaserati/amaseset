package com.amasesoft.amaseset.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.amasesoft.amaseset.theme.AppTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.amasesoft.amaseset.resources.Res
import com.amasesoft.amaseset.resources.ic_fitness
import com.amasesoft.amaseset.resources.ic_timer
import com.amasesoft.amaseset.resources.tab_routines
import com.amasesoft.amaseset.resources.tab_timer

/** Top-level destinations, shown in the bottom bar. */
enum class MainTab(val label: StringResource, val icon: DrawableResource) {
    Timer(Res.string.tab_timer, Res.drawable.ic_timer),
    Routines(Res.string.tab_routines, Res.drawable.ic_fitness),
}

/**
 * "HIIT | Routines" bar. It is part of each top-level screen's Scaffold (not of a scaffold
 * around the NavHost), so it leaves together with its screen when a detail screen is opened,
 * and those screens keep the whole height.
 *
 * The items are drawn here instead of using `NavigationBarItem`, whose active indicator is
 * always a pill (no shape parameter): this one uses `shapes.small` like the rest of the app.
 */
@Composable
fun MainTabsBar(selected: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier = modifier) {
        MainTab.entries.forEach { tab ->
            TabItem(
                tab = tab,
                selected = tab == selected,
                onClick = { if (tab != selected) onSelect(tab) },
            )
        }
    }
}

@Composable
private fun RowScope.TabItem(tab: MainTab, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val indicator by animateColorAsState(if (selected) colors.secondaryContainer else Color.Transparent)
    val iconTint by animateColorAsState(if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant)
    val labelColor by animateColorAsState(if (selected) colors.onSurface else colors.onSurfaceVariant)
    Column(
        modifier = Modifier
            .weight(1f)
            .height(80.dp) // NavigationBar only sets a minimum height
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 32.dp)
                .clip(MaterialTheme.shapes.small)
                .background(indicator)
                .indication(interactionSource, ripple()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(tab.icon), contentDescription = null, tint = iconTint)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(tab.label),
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview
@Composable
private fun MainTabsBarPreview() {
    AppTheme { MainTabsBar(selected = MainTab.Routines, onSelect = {}) }
}
