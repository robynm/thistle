// Pieces shared by the tabs: the header, the primary pill button and the bottom nav.
package net.robynm.thistle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class MenuItem(val label: String, val onClick: () -> Unit)

@Composable
fun ScreenHeader(title: String, subtitle: String, menu: List<MenuItem>, action: (@Composable () -> Unit)? = null) {
    val c = Thistle.colors
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = c.muted, fontSize = 12.sp)
        }
        action?.invoke()
        Box {
            IconButton(onClick = { open = true }) {
                Icon(Icons.Outlined.MoreHoriz, contentDescription = "Menu", tint = c.ink)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                for (item in menu) {
                    DropdownMenuItem(
                        text = { Text(item.label) },
                        onClick = {
                            open = false
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

// The yellow button for a screen's main action.
@Composable
fun PrimaryButton(label: String, icon: ImageVector?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Thistle.colors
    Row(
        modifier.height(40.dp).clip(CircleShape).background(c.brand).clickable(onClick = onClick)
            .padding(start = if (icon != null) 12.dp else 18.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c.onBrand, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = c.onBrand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

enum class Tab(val label: String) { TIMERS("Timers"), COUNTERS("Counters"), HISTORY("History") }

// Icon plus label; the active tab gets a yellow pill behind its icon.
@Composable
fun BottomNav(current: Tab, icons: Map<Tab, ImageVector>, onSelect: (Tab) -> Unit) {
    val c = Thistle.colors
    Column(Modifier.fillMaxWidth().background(c.bg).navigationBarsPadding()) {
        HorizontalDivider(color = c.line)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            for (tab in Tab.entries) {
                val active = tab == current
                Column(
                    Modifier.weight(1f).clickable { onSelect(tab) }.padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.clip(CircleShape).background(if (active) c.brand else c.bg).padding(horizontal = 18.dp, vertical = 4.dp),
                    ) {
                        Icon(icons.getValue(tab), contentDescription = null, tint = if (active) c.onBrand else c.muted, modifier = Modifier.size(22.dp))
                    }
                    Text(
                        tab.label,
                        color = if (active) c.ink else c.muted,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
