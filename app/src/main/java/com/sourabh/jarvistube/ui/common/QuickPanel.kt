package com.sourabh.jarvistube.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.compositeOver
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

/**
 * The app's sidebar, like the phone's own: a thin handle on the left edge. Swipe it in (or tap
 * it) and a strip slides over the app, which blurs behind it (nothing on screen moves): Search,
 * Downloads, History, Saved, Settings, Help, and the main switches. The tabs stay in the bottom
 * bar. Hidden while a video is full screen, in Shorts and in picture-in-picture.
 */
@Composable
fun QuickPanelHost(vm: TubeViewModel) {
    // Always there (tabs, video page, music player, Shorts); only not in picture-in-picture.
    val hidden = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 320
    if (hidden) { QuickPanel.open = false; return }
    /** Leave what's open on top (Shorts, the music player, the video page) and go to a page of You. */
    fun leaveOverlays() {
        if (vm.shortsViewer != null) vm.closeShorts()
        com.sourabh.jarvistube.ui.music.MusicUi.playerOpen = false
        vm.playerExpanded = false
    }
    fun you(route: String) { QuickPanel.open = false; leaveOverlays(); QuickPanel.youRoute = route; QuickPanel.goTab = "you" }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The handle: a soft bar high on the left edge, where the phone's own sidebar handle sits.
        if (!QuickPanel.open) Box(
            Modifier.align(Alignment.TopStart).offset(y = maxHeight * 0.17f).width(22.dp).height(100.dp)
                // This bit of the edge belongs to the handle: swiping it opens the sidebar, not "back".
                .systemGestureExclusion()
                .pointerInput(Unit) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onHorizontalDrag = { change, d -> change.consume(); dx += d; if (dx > 24f) QuickPanel.open = true }
                    )
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { QuickPanel.open = true },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.padding(start = 3.dp).width(5.dp).height(58.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)))
        }

        BackHandler(enabled = QuickPanel.open) { QuickPanel.open = false }
        // The app stays as it is behind the sidebar (no blur, no dimming); a tap outside closes it.
        AnimatedVisibility(QuickPanel.open, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { QuickPanel.open = false })
        }
        val maxCard = maxHeight * 0.82f
        AnimatedVisibility(
            QuickPanel.open,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it },
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 10.dp, top = 44.dp)
        ) {
            val cs = MaterialTheme.colorScheme
            val shape = RoundedCornerShape(30.dp)
            // A floating card like the phone's sidebar: see-through, with a glowing theme-coloured edge.
            Column(
                Modifier.width(252.dp).heightIn(max = maxCard)
                    // Glowing shadow in the theme colour; with it, the 95% surface shows the app softly
                    // through (the look you picked).
                    .shadow(30.dp, shape, ambientColor = cs.primary, spotColor = cs.primary)
                    .clip(shape)
                    // Built in sRGB (the theme's colours live in another colour space).
                    .background(cs.surfaceContainerLow.convert(androidx.compose.ui.graphics.colorspace.ColorSpaces.Srgb).let {
                        Color(it.red, it.green, it.blue, 0.95f)
                    })
                    .border(1.5.dp, androidx.compose.ui.graphics.Brush.linearGradient(listOf(cs.primary, cs.tertiary, cs.primary.copy(alpha = 0.4f))), shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .verticalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(cs.onSurfaceVariant.copy(alpha = 0.35f)))
                Spacer(Modifier.height(12.dp))
                WideTile(Icons.Rounded.Search, "Search", Color(0xFF1E88E5)) { QuickPanel.open = false; leaveOverlays(); vm.openSearch() }
                Spacer(Modifier.height(8.dp))
                WideTile(Icons.Rounded.Download, "Downloads", Color(0xFF43A047)) { you("downloads") }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(cs.outlineVariant.copy(alpha = 0.7f)))
                Spacer(Modifier.height(6.dp))
                GridRow {
                    GridIcon(Icons.Rounded.History, "History", Color(0xFF00897B)) { you("main") }
                    GridIcon(Icons.Rounded.School, "Saved", Color(0xFFEF6C00)) { you("study") }
                }
                GridRow {
                    GridIcon(Icons.Rounded.Settings, "Settings", Color(0xFF546E7A)) { you("settings") }
                    GridIcon(Icons.AutoMirrored.Rounded.HelpOutline, "Help", Color(0xFF5E35B1)) { you("guide") }
                }
                Text("QUICK SWITCHES", style = MaterialTheme.typography.labelSmall, color = cs.primary, fontWeight = FontWeight.Bold,
                    letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
                    modifier = Modifier.fillMaxWidth().padding(start = 6.dp, top = 10.dp, bottom = 2.dp))
                // Switches: coloured when on, grey when off; a tap flips them.
                GridRow {
                    GridIcon(Icons.Rounded.DataSaverOn, "Low data", Color(0xFF0288D1), on = AppSettings.lowData) {
                        AppSettings.updateDataSaver(if (AppSettings.lowData) "off" else "on")
                    }
                    GridIcon(Icons.Rounded.Lightbulb, if (VisualMode.locked) "Study mode · Locked" else "Study mode", Color(0xFFF9A825), on = VisualMode.on) {
                        if (!VisualMode.locked) VisualMode.switch(!VisualMode.on)
                    }
                }
                GridRow {
                    GridIcon(Icons.Rounded.PlayCircle, "Shorts tab", Color(0xFFE53935), on = AppSettings.showShorts) {
                        AppSettings.updateShowShorts(!AppSettings.showShorts)
                    }
                    GridIcon(Icons.Rounded.LibraryMusic, "Music tab", Color(0xFF1DB954), on = AppSettings.showMusic) {
                        AppSettings.updateShowMusic(!AppSettings.showMusic)
                    }
                }
                GridRow {
                    GridIcon(Icons.Rounded.Lightbulb, "Study tab", Color(0xFFD81B60), on = VisualMode.tabShown) {
                        VisualMode.showTab(!VisualMode.tabShown)
                    }
                    Spacer(Modifier.width(104.dp))
                }
            }
        }
    }
}

@Composable
private fun GridRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly, content = content)
}

/** A wide tile: coloured icon square and a name, like the phone sidebar's top tiles. */
@Composable
private fun WideTile(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.size(12.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** A round, colourful icon with its name; a switch shows On / Off and is grey when off. */
@Composable
private fun GridIcon(icon: ImageVector, label: String, color: Color, on: Boolean? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val lit = on != false
    Column(
        Modifier.width(104.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(if (lit) color else cs.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = if (lit) Color.White else cs.onSurfaceVariant, modifier = Modifier.size(26.dp)) }
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
        if (on != null) Text(if (on) "On" else "Off", style = MaterialTheme.typography.labelSmall,
            color = if (on) color else cs.onSurfaceVariant, fontWeight = FontWeight.Bold)
    }
}
