package com.sourabh.jarvistube.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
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

/** One tab in the sidebar. */
class SidebarTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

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
        // The handle: a soft bar on the left edge, where a thumb finds it.
        if (!QuickPanel.open) Box(
            Modifier.align(Alignment.TopStart).offset(y = maxHeight * 0.32f).width(22.dp).height(110.dp)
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
            Box(Modifier.padding(start = 3.dp).width(5.dp).height(64.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)))
        }

        BackHandler(enabled = QuickPanel.open) { QuickPanel.open = false }
        // Behind the sidebar: the app, blurred (by MainActivity) and dimmed a little.
        AnimatedVisibility(QuickPanel.open, enter = fadeIn(), exit = fadeOut()) {
            Box(
                // The app stays as it is behind the sidebar: no blur, no dimming (taps outside close it).
                Modifier.fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { QuickPanel.open = false }
            )
        }
        AnimatedVisibility(
            QuickPanel.open,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut()
        ) {
            val cs = MaterialTheme.colorScheme
            Column(
                // See-through, with a soft glow of the theme colour around it.
                Modifier.fillMaxHeight().width(88.dp)
                    .shadow(
                        28.dp, RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
                        ambientColor = cs.primary, spotColor = cs.primary
                    )
                    .clip(RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp))
                    .background(cs.surfaceContainerLow.compositeOver(cs.background).copy(alpha = 0.94f))
                    .border(
                        1.5.dp, cs.primary.copy(alpha = 0.55f), RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp)
                    )
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Shortcuts.
                RailItem(Icons.Rounded.Search, "Search", false) { QuickPanel.open = false; leaveOverlays(); vm.openSearch() }
                RailItem(Icons.Rounded.Download, "Downloads", false) { you("downloads") }
                RailItem(Icons.Rounded.History, "History", false) { you("main") }
                RailItem(Icons.Rounded.School, "Saved", false) { you("study") }
                RailItem(Icons.Rounded.Settings, "Settings", false) { you("settings") }
                RailItem(Icons.AutoMirrored.Rounded.HelpOutline, "Help", false) { you("guide") }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.width(36.dp).height(1.dp).background(cs.outlineVariant))
                Spacer(Modifier.height(12.dp))
                // Switches: highlighted when on, a tap flips them.
                RailItem(Icons.Rounded.DataSaverOn, "Low data\n" + if (AppSettings.lowData) "On" else "Off", AppSettings.lowData) {
                    AppSettings.updateDataSaver(if (AppSettings.lowData) "off" else "on")
                }
                RailItem(Icons.Rounded.Lightbulb, "Study mode\n" + if (VisualMode.locked) "Locked" else if (VisualMode.on) "On" else "Off", VisualMode.on) {
                    if (!VisualMode.locked) VisualMode.switch(!VisualMode.on)
                }
                RailItem(Icons.Rounded.PlayCircle, "Shorts tab\n" + if (AppSettings.showShorts) "On" else "Off", AppSettings.showShorts) {
                    AppSettings.updateShowShorts(!AppSettings.showShorts)
                }
                RailItem(Icons.Rounded.LibraryMusic, "Music tab\n" + if (AppSettings.showMusic) "On" else "Off", AppSettings.showMusic) {
                    AppSettings.updateShowMusic(!AppSettings.showMusic)
                }
                RailItem(Icons.Rounded.Lightbulb, "Study tab\n" + if (VisualMode.tabShown) "On" else "Off", VisualMode.tabShown) {
                    VisualMode.showTab(!VisualMode.tabShown)
                }
                RailItem(Icons.Rounded.VideoLibrary, "Related\n" + if (vm.showRelated) "On" else "Off", vm.showRelated) { vm.showRelated = !vm.showRelated }
            }
        }
    }
}

/** An icon with its name under it, highlighted when it's where you are (or switched on). */
@Composable
private fun RailItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.width(88.dp).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.width(56.dp).height(32.dp).clip(RoundedCornerShape(16.dp))
                .background(if (selected) cs.secondaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant, modifier = Modifier.size(24.dp)) }
        Text(
            label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
        )
    }
}
