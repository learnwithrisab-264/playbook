package com.sourabh.jarvistube.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sourabh.jarvistube.AppSettings
import com.sourabh.jarvistube.TubeViewModel
import com.sourabh.jarvistube.data.VisualMode

/** The quick panel (☰): open/close, and where it sends you (read by the screens that own those places). */
object QuickPanel {
    var open by mutableStateOf(false)
    /** A tab to switch to: "home", "shorts", "feed", "music", "visual", "you". */
    var goTab by mutableStateOf<String?>(null)
    /** A page inside You: "downloads", "settings", "study", or "guide" (Settings › What this app can do). */
    var youRoute by mutableStateOf<String?>(null)
}

/** The ☰ button that opens the sidebar (on every tab and page). */
@Composable
fun SidebarButton() {
    IconButton(onClick = { QuickPanel.open = true }) {
        Icon(Icons.Rounded.Menu, "Sidebar", Modifier.size(26.dp))
    }
}

@Composable
fun QuickPanelButton() = SidebarButton()

/**
 * A panel from the left side with the switches you change most and a way to every place in the
 * app, so nothing is more than two taps away.
 */
@Composable
fun QuickPanelHost(vm: TubeViewModel) {
    BackHandler(enabled = QuickPanel.open) { QuickPanel.open = false }
    AnimatedVisibility(QuickPanel.open, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                .clickable(interactionSource = androidx.compose.runtime.remember { MutableInteractionSource() }, indication = null) { QuickPanel.open = false }
        )
    }
    AnimatedVisibility(
        QuickPanel.open,
        enter = slideInHorizontally { -it },
        exit = slideOutHorizontally { -it }
    ) {
        Column(
            Modifier.fillMaxHeight().width(316.dp)
                .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(interactionSource = androidx.compose.runtime.remember { MutableInteractionSource() }, indication = null) {}
                .statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp)
        ) {
            fun go(tab: String) { QuickPanel.goTab = tab; QuickPanel.open = false }
            fun you(route: String) { QuickPanel.goTab = "you"; QuickPanel.youRoute = route; QuickPanel.open = false }
            // Header: the app, big and clear.
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(com.sourabh.jarvistube.R.drawable.osmium_badge), null,
                    Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("YouTube", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Made by Rishabh", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { QuickPanel.open = false }) { Icon(Icons.Rounded.Close, "Close sidebar") }
            }
            Spacer(Modifier.size(6.dp))

            Section("Quick switches")
            SwitchRow(Icons.Rounded.DataSaverOn, "Low data mode",
                when (AppSettings.dataSaver) { "on" -> "On"; "off" -> "Off"; else -> if (AppSettings.lowData) "Auto (on now)" else "Auto (on mobile data)" },
                checked = AppSettings.lowData,
                onChange = { AppSettings.updateDataSaver(if (it) "on" else "off") })
            SwitchRow(Icons.Rounded.Lightbulb, "Visual Study mode", if (VisualMode.locked) "Locked" else "Only Visual Study and You",
                checked = VisualMode.on, enabled = !VisualMode.locked, onChange = { VisualMode.switch(it) })
            SwitchRow(Icons.Rounded.PlayCircle, "Shorts tab", "Show Shorts in the bar",
                checked = AppSettings.showShorts, onChange = { AppSettings.updateShowShorts(it) })
            SwitchRow(Icons.Rounded.LibraryMusic, "Music tab", "Show Music in the bar",
                checked = AppSettings.showMusic, onChange = { AppSettings.updateShowMusic(it) })
            SwitchRow(Icons.Rounded.VideoLibrary, "Related videos", "Under every video",
                checked = vm.showRelated, onChange = { vm.showRelated = it })

            Section("Go to")
            NavRow(Icons.Rounded.Home, "Home") { go("home") }
            if (AppSettings.showShorts) NavRow(Icons.Rounded.PlayCircle, "Shorts") { go("shorts") }
            NavRow(Icons.Rounded.Subscriptions, "My Feed") { go("feed") }
            if (AppSettings.showMusic) NavRow(Icons.Rounded.LibraryMusic, "Music") { go("music") }
            NavRow(Icons.Rounded.Lightbulb, "Visual Study") { if (!VisualMode.tabShown) VisualMode.showTab(true); go("visual") }
            NavRow(Icons.Rounded.History, "History and playlists") { you("main") }

            Section("Shortcuts")
            NavRow(Icons.Rounded.Search, "Search") { QuickPanel.open = false; vm.openSearch() }
            NavRow(Icons.Rounded.Download, "Downloads") { you("downloads") }
            NavRow(Icons.Rounded.School, "Saved (plan, focus, locks)") { you("study") }
            NavRow(Icons.Rounded.Settings, "Settings") { you("settings") }
            NavRow(Icons.AutoMirrored.Rounded.HelpOutline, "What this app can do") { you("guide") }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold, letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp))
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, sub: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconChip(icon)
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconChip(icon)
        Spacer(Modifier.size(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

/** An icon on a soft tile of the theme colour. */
@Composable
private fun IconChip(icon: ImageVector) {
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp)) }
}
