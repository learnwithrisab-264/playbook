package com.sourabh.jarvistube

import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.rounded.Subscriptions
import com.sourabh.jarvistube.ui.theme.Motion
import android.Manifest
import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import com.sourabh.jarvistube.ui.home.HomeScreen
import com.sourabh.jarvistube.ui.common.LocalTabActive
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import com.sourabh.jarvistube.ui.home.RecommendedScreen
import com.sourabh.jarvistube.ui.shorts.ShortsScreen
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.rounded.Explore
import com.sourabh.jarvistube.ui.you.YouScreen
import com.sourabh.jarvistube.ui.channel.PageHost
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.launch
import com.sourabh.jarvistube.ui.common.LocalOpenChannel
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import com.sourabh.jarvistube.ui.search.SearchOverlay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.blur
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sourabh.jarvistube.ui.you.LoginScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sourabh.jarvistube.ui.player.MiniPlayer
import com.sourabh.jarvistube.ui.player.FloatingPlayer
import androidx.compose.foundation.layout.statusBars
import com.sourabh.jarvistube.ui.player.PlayerScreen
import com.sourabh.jarvistube.ui.study.StudyScreen
import com.sourabh.jarvistube.ui.player.rememberPlayerUi
import com.sourabh.jarvistube.ui.theme.JarvisTubeTheme

private enum class Tab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    Home("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    Study("Study", Icons.Rounded.School, Icons.Outlined.School),
    Shorts("Shorts", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
    /** Videos only from the channels you chose (My Channels). */
    Feed("My Feed", Icons.Rounded.Subscriptions, Icons.Outlined.Subscriptions),
    /** Visual Study: your own app; type a doubt, get the best animated explanation. */
    Visual("Visual Study", Icons.Rounded.Lightbulb, Icons.Outlined.Lightbulb),
    /** Spotify-style music: songs from YouTube Music, sound only. */
    Music("Music", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    You("You", Icons.Rounded.AccountCircle, Icons.Outlined.AccountCircle)
}

/**
 * A tab kept alive in the background: still laid out (so showing it again needs no new layout),
 * but invisible, unreachable by touch and hidden from accessibility. The visible tab sits above
 * it (zIndex 1).
 */
private fun Modifier.notShown(): Modifier = this
    .graphicsLayer { alpha = 0f }
    .clearAndSetSemantics { }
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    .changes.forEach { it.consume() }
            }
        }
    }

/**
 * The bottom bar: a soft lamp-lit pill glides under the tab you are on (the diya's glow, now a
 * light that travels with you), the icon fills in and lifts slightly, and its label firms up.
 */
@Composable
private fun BottomBar(tabs: List<Tab>, current: Tab, onSelect: (Tab) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val touch = com.sourabh.jarvistube.ui.theme.rememberTouch()
    val index = tabs.indexOf(current).coerceAtLeast(0)
    Column(Modifier.fillMaxWidth().background(cs.background)) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outlineVariant.copy(alpha = 0.5f)))
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxWidth().navigationBarsPadding().height(BAR_HEIGHT)
        ) {
            val cell = maxWidth / tabs.size.coerceAtLeast(1)
            val pillW = 60.dp
            val x by androidx.compose.animation.core.animateDpAsState(
                cell * index + (cell - pillW) / 2,
                if (Motion.NORMAL == 0) androidx.compose.animation.core.snap()
                else androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 520f),
                label = "pill"
            )
            // The travelling lamp: a tinted pill with a warm glow at its heart.
            Box(
                Modifier.padding(top = 7.dp).offset(x = x).size(pillW, 32.dp)
                    .clip(com.sourabh.jarvistube.ui.theme.Corners.pill)
                    .background(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(cs.primary.copy(alpha = 0.30f), cs.primary.copy(alpha = 0.14f))
                        )
                    )
            )
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Top) {
                tabs.forEach { t ->
                    val selected = t == current
                    val tint by animateColorAsState(
                        if (selected) cs.primary else cs.onSurfaceVariant, tween(Motion.FAST), label = "tab"
                    )
                    val labelTint by animateColorAsState(
                        if (selected) cs.onSurface else cs.onSurfaceVariant, tween(Motion.FAST), label = "tabLabel"
                    )
                    val lift by androidx.compose.animation.core.animateFloatAsState(
                        if (selected) 1.08f else 1f,
                        androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 600f),
                        label = "lift"
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { if (!selected) touch(); onSelect(t) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.padding(top = 7.dp).size(60.dp, 32.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                if (selected) t.selectedIcon else t.unselectedIcon, t.label,
                                tint = tint,
                                modifier = Modifier.size(24.dp).graphicsLayer { scaleX = lift; scaleY = lift }
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            // Five tabs: slightly smaller labels so "Recommended" fits whole.
                            t.label, fontSize = if (tabs.size >= 5) 10.sp else 11.sp, color = labelTint, maxLines = 1, softWrap = false,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            letterSpacing = 0.1.sp
                        )
                    }
                }
            }
        }
    }
}

/** The bar's own height, above the navigation inset. */
private val BAR_HEIGHT = 64.dp

private const val PIP_ACTION = "com.sourabh.jarvistube.PIP_BUTTON"

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // The study lock's guard trusts this over the usage log.
        com.sourabh.jarvistube.lock.OwnScreen.onResume()
    }

    override fun onPause() {
        com.sourabh.jarvistube.lock.OwnScreen.onPause()
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // The home-screen icon follows the theme; switched only while PlayBook is in the background.
        com.sourabh.jarvistube.ui.theme.AppIcon.apply(this)
    }

    private val vm: TubeViewModel by viewModels()
    private var inPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handlePlayExtra(intent)
        // App pinning is no longer used for the study lock: it also blocked alarms, calls, the
        // dialer and quick settings. StudyLockService (lock/AppGuard) enforces the lock instead and leaves those alone.
        // Unpin in case an older build left the app pinned.
        unpinIfPinned()
        val filter = android.content.IntentFilter(PIP_ACTION)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(pipButtons, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("UnspecifiedRegisterReceiverFlag") registerReceiver(pipButtons, filter)
        Graph.player.player.addListener(pipState)
        setContent {
            JarvisTubeTheme {
                val askNotifications = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                AppRoot(vm, inPip)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handlePlayExtra(intent)
    }

    /** Opens a video from a new-upload notification, which carries its link as play_url. */
    private fun handlePlayExtra(intent: android.content.Intent?) {
        val url = intent?.getStringExtra("play_url") ?: return
        vm.play(com.sourabh.jarvistube.data.VideoItem(url, "Video", "", null, 0, -1, null, false))
    }

    private fun unpinIfPinned() {
        val am = getSystemService(android.app.ActivityManager::class.java) ?: return
        if (am.lockTaskModeState != android.app.ActivityManager.LOCK_TASK_MODE_NONE) runCatching { stopLockTask() }
    }

    override fun onDestroy() {
        unregisterReceiver(pipButtons)
        Graph.player.player.removeListener(pipState)
        super.onDestroy()
    }

    /** The buttons on the PiP window. */
    private val pipButtons = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
            when (intent.getStringExtra("button")) {
                "previous" -> Graph.player.skipPrevious()
                "toggle" -> Graph.player.togglePlay()
                "next" -> Graph.player.skipNext()
            }
        }
    }

    /** Keeps the PiP Play/Pause icon matching the player, whatever changed it. */
    private val pipState = object : androidx.media3.common.Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (isInPictureInPictureMode) setPictureInPictureParams(pipParams())
        }
    }

    private fun pipAction(button: String, icon: Int, label: String, code: Int): android.app.RemoteAction {
        val intent = android.content.Intent(PIP_ACTION).setPackage(packageName).putExtra("button", button)
        val pending = android.app.PendingIntent.getBroadcast(
            this, code, intent, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        return android.app.RemoteAction(android.graphics.drawable.Icon.createWithResource(this, icon), label, label, pending)
    }

    private fun pipParams(): PictureInPictureParams {
        val playing = Graph.player.player.playWhenReady
        val actions = listOf(
            pipAction("previous", R.drawable.ic_media_previous, "Previous", 1),
            if (playing) pipAction("toggle", R.drawable.ic_media_pause, "Pause", 2)
            else pipAction("toggle", R.drawable.ic_media_play, "Play", 2),
            pipAction("next", R.drawable.ic_media_next, "Next", 3)
        )
        return PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).setActions(actions).build()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // No picture-in-picture during a study lock: the locked video stays full-screen. A video
        // in the in-app floating window carries on in system PiP when you leave the app.
        // In Listen mode there is no picture to float: the sound simply carries on in the background.
        val showingVideo = !Graph.player.audioOnly && !Graph.player.musicMode && vm.shortsViewer == null
        if (showingVideo && Graph.player.player.isPlaying && !Graph.study.lockActive) {
            enterPictureInPictureMode(
                pipParams()
            )
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            // Expanding returns to the same video and position in the full player. Dismissing
            // the window stops the Activity: that means stop watching, so playback pauses.
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) vm.playerExpanded = Graph.player.now.value != null
            else Graph.player.player.pause()
        }
    }
}

@Composable
private fun AppRoot(vm: TubeViewModel, inPip: Boolean) {
    val controller = Graph.player
    val now by controller.now.collectAsStateWithLifecycle()
    val ui = rememberPlayerUi(controller.player)
    // Keep the display on while a video is actually playing (not for audio-only).
    val window = (androidx.compose.ui.platform.LocalContext.current as? android.app.Activity)?.window
    LaunchedEffect(ui.isPlaying, controller.audioOnly, controller.musicMode) {
        val flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (ui.isPlaying && !controller.audioOnly && !controller.musicMode) window?.addFlags(flag) else window?.clearFlags(flag)
    }
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    // The quick panel (☰) can switch tabs.
    LaunchedEffect(com.sourabh.jarvistube.ui.common.QuickPanel.goTab) {
        when (com.sourabh.jarvistube.ui.common.QuickPanel.goTab) {
            "home" -> tab = Tab.Home; "shorts" -> tab = Tab.Shorts; "feed" -> tab = Tab.Feed
            "music" -> tab = Tab.Music; "visual" -> tab = Tab.Visual; "you" -> tab = Tab.You
        }
        if (com.sourabh.jarvistube.ui.common.QuickPanel.goTab != null) { vm.playerExpanded = false; com.sourabh.jarvistube.ui.common.QuickPanel.goTab = null }
    }
    val homeState = rememberLazyListState()
    val expanded = vm.playerExpanded && now != null
    val lib: LibraryViewModel = viewModel()
    var showLogin by rememberSaveable { mutableStateOf(false) }

    val study = Graph.study
    // Recommended is gone while the setting is off and during any session, multi-day lock,
    // scheduled window or timed video lock (the bar stays visible during a video lock).
    // Home (recommendations or your channels), Shorts and You. Study lives in Settings; it takes
    // the whole screen only while a focus session runs.
    val visual = com.sourabh.jarvistube.data.VisualMode
    // Visual Study lock: only Visual Study. Visual Study mode: Visual Study and You (to switch it off).
    val tabs = when {
        visual.locked -> listOf(Tab.Visual)
        visual.on -> listOf(Tab.Visual, Tab.You)
        else -> Tab.entries.filter {
            (it != Tab.Shorts || (vm.shortsAllowed && AppSettings.showShorts)) && it != Tab.Study &&
                (it != Tab.Visual || visual.tabShown) && (it != Tab.Music || AppSettings.showMusic) &&
                (it != Tab.Music || (!study.active && !study.lockActive))
        }
    }
    // The lock's countdown, and its end, while the app is open.
    LaunchedEffect(visual.locked) {
        while (visual.locked) { visual.tick(); kotlinx.coroutines.delay(1000) }
    }
    /** Home is recommendations; during a session or lock it shows only your channels instead. */
    val homeRecommends = vm.recommendedAllowed
    val feedState = rememberLazyListState()
    val shownTab = when {
        study.active -> Tab.Study
        tab !in tabs -> tabs.first()
        else -> tab
    }
    val recommendedState = rememberLazyListState()
    val barScope = androidx.compose.runtime.rememberCoroutineScope()
    val shortsState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    // Don't jump back to Recommended when a lock ends: the user lands on Home instead.
    LaunchedEffect(tabs) { if (tab !in tabs) tab = tabs.first() }

    LaunchedEffect(now == null) { if (now == null) vm.playerExpanded = false }
    // A video took over (or playback stopped): the music player closes.
    LaunchedEffect(controller.musicMode, now == null) {
        if (!controller.musicMode || now == null) com.sourabh.jarvistube.ui.music.MusicUi.playerOpen = false
    }

    // Lock Study Session: (re)open the locked video full-screen, including after a crash or reboot.
    // Runs again if the player ever closes, or anything else hides it, while the session runs.
    LaunchedEffect(study.lockActive, now == null, vm.playerExpanded, vm.pages.size, vm.searchOpen) {
        if (study.lockActive) {
            vm.pages.clear()
            vm.closeSearch()
        }
        if (study.lockActive) study.lockedVideo()?.let { v ->
            if (controller.now.value?.video?.url != v.url) vm.play(v)
            vm.playerExpanded = true
        }
    }
    // A session just started: drop anything that isn't allowed.
    LaunchedEffect(study.active) {
        val v = controller.now.value?.video
        if (study.active && v != null && !study.isAllowed(v.channel, v.channelUrl)) controller.stop()
    }
    // Declared before the player's handler so Back collapses the player first, then closes search.
    BackHandler(enabled = vm.searchOpen) { vm.closeSearch() }
    BackHandler(enabled = vm.pages.isNotEmpty()) { vm.popPage() }
    BackHandler(enabled = expanded && !study.lockActive) { vm.playerExpanded = false }

    // The mini-player lives at the top level (not inside the tab Scaffold) so it stays visible
    // above search and channel pages too. Leaving the full player therefore always leaves a
    // visible, controllable mini-player instead of audio playing with nothing on screen.
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val overlayOpen = vm.searchOpen || vm.pages.isNotEmpty()
    // Collapsed player: video keeps playing in a floating window above every screen; in audio-only
    // mode (nothing to show) the bottom mini-player bar is used instead. Never during a study
    // lock, where the locked video stays full-screen.
    val collapsed = now != null && !expanded && !inPip && !study.lockActive && vm.shortsViewer == null
    val music = controller.musicMode
    val showFloating = collapsed && !controller.audioOnly && !music &&
        // A Visual Study simulation is open: it gets the whole screen (the video waits, paused).
        !(com.sourabh.jarvistube.ui.visual.VisualStudySim.open && shownTab == Tab.Visual)
    val showMini = collapsed && controller.audioOnly && !music
    val showMusicBar = collapsed && music && !com.sourabh.jarvistube.ui.music.MusicUi.playerOpen
    // No bottom bar: the tabs are in the sidebar (the thin handle on the left edge).
    val barHeight = 0.dp
    val miniPad = if (showMini || showMusicBar) 72.dp else 0.dp
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val imeInset = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    CompositionLocalProvider(
        LocalOpenChannel provides { v: com.sourabh.jarvistube.data.VideoItem ->
            v.channelUrl?.let { vm.openChannel(it, v.channel) }
        }
    ) {
    Box(Modifier.fillMaxSize()) {
        if (!inPip) {
            Scaffold(
                // The sidebar lies over the app; behind it, the app is softly blurred.
                modifier = if (com.sourabh.jarvistube.ui.common.QuickPanel.open) Modifier.blur(14.dp) else Modifier,
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0),
                bottomBar = { Spacer(Modifier.navigationBarsPadding()) }
            ) { padding ->
                val bottom = padding.calculateBottomPadding() + miniPad
                // Tabs you have opened stay composed (just not drawn), so switching back is
                // instant instead of rebuilding the whole screen, like YouTube's own tabs.
                // Plain set (not state): it only changes together with shownTab/tabs, which already
                // recompose this. Recommended is dropped as soon as a lock hides it.
                val opened = remember { LinkedHashSet<Tab>() }
                opened.add(shownTab)
                opened.retainAll { it in tabs || it == shownTab }
                Box(Modifier.fillMaxSize()) {
                    opened.toList().forEach { t ->
                        key(t) {
                            val active = t == shownTab
                            Box(Modifier.fillMaxSize().then(if (active) Modifier.zIndex(1f) else Modifier.notShown())) {
                                CompositionLocalProvider(LocalTabActive provides active) {
                                    when (t) {
                                        Tab.Home -> if (homeRecommends) RecommendedScreen(vm, recommendedState, bottom, onProfile = { tab = Tab.You })
                                            else HomeScreen(vm, homeState, bottom, onProfile = { tab = Tab.You })
                                        Tab.Feed -> HomeScreen(vm, feedState, bottom, onProfile = { tab = Tab.You })
                                        Tab.Study -> StudyScreen(vm, lib, bottom)
                                        Tab.Shorts -> ShortsScreen(vm, shortsState, bottom, onProfile = { tab = Tab.You })
                                        Tab.You -> YouScreen(vm, lib, bottom, onSignIn = { showLogin = true })
                                        Tab.Music -> com.sourabh.jarvistube.ui.music.MusicScreen(bottom)
                                        Tab.Visual -> com.sourabh.jarvistube.ui.visual.VisualStudyScreen(vm, bottom)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = vm.searchOpen && !inPip,
            enter = fadeIn(tween(Motion.FAST)) + slideInVertically(tween(Motion.NORMAL)) { it / 12 },
            exit = fadeOut(tween(Motion.FAST))
        ) {
            SearchOverlay(vm, bottomPadding = navInset + miniPad)
        }

        // Channel / playlist / study-channel pages, stacked above the tabs and search.
        PageHost(vm, lib, bottomPadding = navInset + miniPad, visible = !inPip)

        AnimatedVisibility(
            visible = showMini,
            enter = slideInVertically(tween(Motion.NORMAL)) { it } + fadeIn(tween(Motion.FAST)),
            exit = slideOutVertically(tween(Motion.NORMAL)) { it } + fadeOut(tween(Motion.FAST)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (overlayOpen) navInset else navInset + barHeight)
        ) {
            now?.let { MiniPlayer(it, ui, onExpand = { vm.playerExpanded = true }) }
        }

        // Music: an artist's page (from "Go to artist" or the player), under the music bar.
        // The tabs stay visible below it.
        AnimatedVisibility(
            visible = com.sourabh.jarvistube.ui.music.MusicUi.artist != null && !inPip,
            enter = slideInVertically(tween(Motion.NORMAL)) { it / 8 } + fadeIn(tween(Motion.FAST)),
            exit = fadeOut(tween(Motion.FAST)),
            modifier = Modifier.padding(bottom = navInset + barHeight)
        ) {
            com.sourabh.jarvistube.ui.music.MusicUi.artist?.let { name ->
                com.sourabh.jarvistube.ui.music.ArtistScreen(
                    name, bottomPadding = miniPad,
                    onBack = { com.sourabh.jarvistube.ui.music.MusicUi.artist = null }
                )
            }
        }

        // Music: the slim bar above the tabs, and the big Spotify-style player.
        AnimatedVisibility(
            visible = showMusicBar,
            enter = slideInVertically(tween(Motion.NORMAL)) { it } + fadeIn(tween(Motion.FAST)),
            exit = slideOutVertically(tween(Motion.NORMAL)) { it } + fadeOut(tween(Motion.FAST)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (overlayOpen) navInset else navInset + barHeight)
        ) {
            com.sourabh.jarvistube.ui.music.MusicMiniBar(ui, onOpen = { com.sourabh.jarvistube.ui.music.MusicUi.playerOpen = true })
        }
        AnimatedVisibility(
            visible = music && now != null && com.sourabh.jarvistube.ui.music.MusicUi.playerOpen && !inPip,
            enter = slideInVertically(tween(Motion.NORMAL)) { it } + fadeIn(tween(Motion.FAST)),
            exit = slideOutVertically(tween(Motion.NORMAL)) { it } + fadeOut(tween(Motion.FAST))
        ) {
            com.sourabh.jarvistube.ui.music.MusicPlayerScreen(ui, onClose = { com.sourabh.jarvistube.ui.music.MusicUi.playerOpen = false; com.sourabh.jarvistube.ui.music.MusicUi.lyricsOpen = false })
        }

        // In-app picture-in-picture: above the tabs, search and pages; below the full player.
        AnimatedVisibility(
            visible = showFloating,
            enter = fadeIn(tween(Motion.NORMAL)),
            exit = fadeOut(tween(Motion.FAST))
        ) {
            now?.let {
                FloatingPlayer(
                    it, ui,
                    topInset = statusInset,
                    // The keyboard (search) covers the screen rather than shrinking it, so the
                    // window rises above it instead of hiding underneath, then settles back.
                    bottomInset = maxOf(if (overlayOpen) navInset else navInset + barHeight, imeInset),
                    onExpand = { vm.playerExpanded = true }
                )
            }
        }

        AnimatedVisibility(
            visible = expanded || (inPip && now != null),
            // Short and front-loaded so the player feels instant, like YouTube's.
            enter = slideInVertically(tween(Motion.NORMAL, easing = LinearOutSlowInEasing)) { it / 4 } + fadeIn(tween(Motion.FAST)),
            exit = slideOutVertically(tween(Motion.NORMAL, easing = FastOutLinearInEasing)) { it / 3 } + fadeOut(tween(Motion.FAST))
        ) {
            PlayerScreen(vm, ui, inPip)
        }

        AnimatedVisibility(
            visible = showLogin,
            enter = slideInVertically(tween(Motion.NORMAL)) { it } + fadeIn(),
            exit = slideOutVertically(tween(Motion.NORMAL)) { it } + fadeOut()
        ) {
            LoginScreen(
                onCookie = { lib.onSignedIn(it); showLogin = false },
                onClose = { showLogin = false }
            )
        }
        // Full-screen Shorts sit above every screen.
        vm.shortsViewer?.let { com.sourabh.jarvistube.ui.shorts.ShortsViewerScreen(vm, it, ui) }
        com.sourabh.jarvistube.ui.you.SaveToPlaylistHost()
        if (!study.active) com.sourabh.jarvistube.ui.common.QuickPanelHost(vm, tabs.map { t ->
            com.sourabh.jarvistube.ui.common.SidebarTab(
                label = when (t) { Tab.Visual -> "Study"; else -> t.label },
                icon = t.unselectedIcon, selectedIcon = t.selectedIcon, selected = t == shownTab,
                onClick = {
                    // Switching tabs leaves an open artist page (it belongs to Music), search and pages.
                    com.sourabh.jarvistube.ui.music.MusicUi.artist = null
                    if (vm.searchOpen) vm.closeSearch()
                    while (vm.pages.isNotEmpty()) vm.popPage()
                    // Tapping the tab you're on takes its feed back to the top.
                    if (t == shownTab) barScope.launch {
                        when (t) {
                            Tab.Home -> (if (homeRecommends) recommendedState else homeState).animateScrollToItem(0)
                            Tab.Feed -> feedState.animateScrollToItem(0)
                            Tab.Shorts -> shortsState.animateScrollToItem(0)
                            else -> Unit
                        }
                    }
                    tab = t
                }
            )
        })
        com.sourabh.jarvistube.ui.downloads.DownloadSheetHost()
    }
    }
}
