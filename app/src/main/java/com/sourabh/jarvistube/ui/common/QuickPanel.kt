package com.sourabh.jarvistube.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sourabh.jarvistube.AppSettings
import com.sourabh.jarvistube.TubeViewModel
import com.sourabh.jarvistube.data.VisualMode

/** The in-app sidebar: open or not, and where it sends you (read by the screens that own those places). */
object QuickPanel {
    var open by mutableStateOf(false)
    /** A tab to switch to: "home", "shorts", "feed", "music", "visual", "you". */
    var goTab by mutableStateOf<String?>(null)
    /** A page inside You: "main", "downloads", "settings", "study", or "guide" (Settings › What this app can do). */
    var youRoute by mutableStateOf<String?>(null)
}

/** One shortcut in the sidebar's grid. */
private class Shortcut(val id: String, val label: String, val icon: ImageVector, val color: Color)

private val SHORTCUTS = listOf(
    Shortcut("home", "Home", Icons.Rounded.Home, Color(0xFFE53935)),
    Shortcut("shorts", "Shorts", Icons.Rounded.PlayCircle, Color(0xFFFF6D00)),
    Shortcut("feed", "My Feed", Icons.Rounded.Subscriptions, Color(0xFF1E88E5)),
    Shortcut("music", "Music", Icons.Rounded.LibraryMusic, Color(0xFF1DB954)),
    Shortcut("visual", "Visual Study", Icons.Rounded.Lightbulb, Color(0xFFF9A825)),
    Shortcut("you", "You", Icons.Rounded.AccountCircle, Color(0xFF5E35B1)),
    Shortcut("history", "History", Icons.Rounded.History, Color(0xFF00897B)),
    Shortcut("saved", "Saved", Icons.Rounded.School, Color(0xFF6D4C41)),
    Shortcut("lowdata", "Low data", Icons.Rounded.DataSaverOn, Color(0xFF546E7A)),
    Shortcut("related", "Related", Icons.Rounded.VideoLibrary, Color(0xFFD81B60)),
    Shortcut("settings", "Settings", Icons.Rounded.Settings, Color(0xFF607D8B)),
    Shortcut("guide", "Help", Icons.AutoMirrored.Rounded.HelpOutline, Color(0xFF3949AB)),
)
private val DEFAULT_GRID = listOf("home", "shorts", "music", "visual", "lowdata", "settings")

/**
 * Like the phone's own Smart Sidebar, inside this app only: a thin handle on the right edge.
 * Swipe it in (or tap it) for a floating card: two wide tiles (Search, Downloads), a grid of
 * shortcuts you pick with Edit. Hidden while a video is full screen and in Shorts.
 */
@Composable
fun QuickPanelHost(vm: TubeViewModel) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("sidebar", android.content.Context.MODE_PRIVATE) }
    val grid = remember {
        mutableStateListOf<String>().apply { addAll(prefs.getString("grid", null)?.split(",")?.filter { it.isNotBlank() } ?: DEFAULT_GRID) }
    }
    var editing by remember { mutableStateOf(false) }
    val hidden = vm.playerExpanded || vm.shortsViewer != null ||
        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 320 // picture-in-picture
    if (hidden) { QuickPanel.open = false; return }

    fun run(id: String) {
        QuickPanel.open = false
        when (id) {
            "home", "shorts", "feed", "music", "you" -> QuickPanel.goTab = id
            "visual" -> { if (!VisualMode.tabShown && !VisualMode.on) VisualMode.showTab(true); QuickPanel.goTab = "visual" }
            "history" -> { QuickPanel.youRoute = "main"; QuickPanel.goTab = "you" }
            "saved" -> { QuickPanel.youRoute = "study"; QuickPanel.goTab = "you" }
            "settings" -> { QuickPanel.youRoute = "settings"; QuickPanel.goTab = "you" }
            "guide" -> { QuickPanel.youRoute = "guide"; QuickPanel.goTab = "you" }
            "downloads" -> { QuickPanel.youRoute = "downloads"; QuickPanel.goTab = "you" }
            "search" -> vm.openSearch()
            "lowdata" -> { QuickPanel.open = true; AppSettings.updateDataSaver(if (AppSettings.lowData) "off" else "on") }
            "related" -> { QuickPanel.open = true; vm.showRelated = !vm.showRelated }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val handleY = maxHeight * 0.32f
        // The handle: a soft bar on the right edge, easy to catch with a thumb.
        if (!QuickPanel.open) Box(
            Modifier.align(Alignment.TopEnd).offset(y = handleY).width(22.dp).height(110.dp)
                // This bit of the edge belongs to the handle, so swiping it opens the sidebar
                // instead of Android's back gesture.
                .systemGestureExclusion()
                .pointerInput(Unit) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onHorizontalDrag = { change, d -> change.consume(); dx += d; if (dx < -24f) QuickPanel.open = true }
                    )
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { QuickPanel.open = true },
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(Modifier.padding(end = 3.dp).width(5.dp).height(64.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)))
        }

        BackHandler(enabled = QuickPanel.open) { QuickPanel.open = false }
        AnimatedVisibility(QuickPanel.open, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { QuickPanel.open = false }
            )
        }
        AnimatedVisibility(
            QuickPanel.open,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 56.dp, end = 10.dp)
        ) {
            val cs = MaterialTheme.colorScheme
            Column(
                Modifier.width(236.dp).clip(RoundedCornerShape(30.dp)).background(cs.surfaceContainerHigh)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.35f)))
                Spacer(Modifier.height(12.dp))
                WideTile(Icons.Rounded.Search, "Search", Color(0xFF1E88E5)) { run("search") }
                Spacer(Modifier.height(8.dp))
                WideTile(Icons.Rounded.Download, "Downloads", Color(0xFF43A047)) { run("downloads") }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(cs.outlineVariant))
                Spacer(Modifier.height(10.dp))
                // The grid: two shortcuts a row.
                val shown = grid.mapNotNull { id -> SHORTCUTS.firstOrNull { it.id == id } }
                shown.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        pair.forEach { s ->
                            val on = when (s.id) { "lowdata" -> AppSettings.lowData; "related" -> vm.showRelated; else -> null }
                            GridIcon(s, on) { run(s.id) }
                        }
                        if (pair.size == 1) Spacer(Modifier.width(96.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.width(160.dp).clip(CircleShape).background(cs.surfaceContainerHighest)
                        .clickable { editing = true }.padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Edit", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }

    if (editing) EditShortcuts(grid, onDone = {
        prefs.edit().putString("grid", grid.joinToString(",")).apply()
        editing = false
    })
}

@Composable
private fun WideTile(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.size(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

/** A round, colourful shortcut with its name; switches show On or Off. */
@Composable
private fun GridIcon(s: Shortcut, on: Boolean?, onClick: () -> Unit) {
    Column(
        Modifier.width(96.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(54.dp).clip(RoundedCornerShape(16.dp))
                .background(if (on == false) MaterialTheme.colorScheme.surfaceContainerHighest else s.color),
            contentAlignment = Alignment.Center
        ) { Icon(s.icon, null, tint = if (on == false) MaterialTheme.colorScheme.onSurfaceVariant else Color.White, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.height(6.dp))
        Text(
            if (on == null) s.label else s.label + if (on) " · On" else " · Off",
            style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2
        )
    }
}

/** Edit: pick the shortcuts the grid shows (in this order). */
@Composable
private fun EditShortcuts(grid: MutableList<String>, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Sidebar shortcuts") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SHORTCUTS.forEach { s ->
                    val checked = s.id in grid
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { if (checked) grid.remove(s.id) else grid.add(s.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { if (it) grid.add(s.id) else grid.remove(s.id) })
                        Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(s.color), contentAlignment = Alignment.Center) {
                            Icon(s.icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.size(12.dp))
                        Text(s.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Done") } }
    )
}
