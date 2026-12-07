package com.sourabh.jarvistube.ui.shorts

import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.FastRewind
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.automirrored.rounded.Comment
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.Share

import com.sourabh.jarvistube.ui.theme.Brand
import com.sourabh.jarvistube.ui.theme.OnVideo
import com.sourabh.jarvistube.ui.common.Thumb
import com.sourabh.jarvistube.ui.player.PlayerUi
import android.app.Activity
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.sourabh.jarvistube.Graph
import com.sourabh.jarvistube.R
import com.sourabh.jarvistube.ShortsViewer
import com.sourabh.jarvistube.TubeViewModel
import com.sourabh.jarvistube.data.Repo
import com.sourabh.jarvistube.data.VideoItem

/**
 * YouTube-style Shorts: the video fills the whole screen. Swipe up or down for the next or
 * previous Short, tap to pause, Back to leave. Each Short loops until you swipe. Every Short
 * still goes through vm.playShort, so the filter, study rules and daily limit apply.
 */
@Composable
fun ShortsViewerScreen(vm: TubeViewModel, viewer: ShortsViewer, ui: PlayerUi) {
    val items = viewer.items()
    val pager = rememberPagerState(initialPage = viewer.start) { items.size }
    val player = Graph.player.player
    val activity = LocalContext.current as? Activity
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    BackHandler { vm.closeShorts() }

    // Full screen with no system bars; loop each Short; pause if you leave the app.
    DisposableEffect(Unit) {
        val window = activity?.window
        val bars = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        player.repeatMode = Player.REPEAT_MODE_ONE
        val pauseOnLeave = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) player.pause() }
        lifecycle.addObserver(pauseOnLeave)
        onDispose {
            lifecycle.removeObserver(pauseOnLeave)
            player.repeatMode = if (ui.loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            bars?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Study sessions and locks close the viewer, like they hide the Shorts tab.
    LaunchedEffect(vm.shortsAllowed) { if (!vm.shortsAllowed) vm.closeShorts() }

    LaunchedEffect(pager.settledPage, items.size) {
        val page = pager.settledPage
        items.getOrNull(page)?.let(vm::playShort)
        // The next Shorts follow this one (Shorts like it, right after it).
        items.getOrNull(page)?.let(vm::shortsFollow)
        if (page >= items.size - 4) viewer.onMore()
    }
    // Ready the next three (details and the first moments of video) so a swipe starts at once.
    // Runs again whenever the Shorts after this one change (they follow what you watch).
    LaunchedEffect(pager.settledPage, items.getOrNull(pager.settledPage + 1)?.url, items.getOrNull(pager.settledPage + 2)?.url) {
        val page = pager.settledPage
        items.getOrNull(page + 1)?.let { Repo.prefetchShort(it.url, it) }
        items.getOrNull(page + 2)?.let { Repo.prefetchShort(it.url, it) }
        items.getOrNull(page + 3)?.let { Repo.prefetchShort(it.url, it) }
    }

    // Comments: the Short shrinks into the space above them and keeps playing, like YouTube.
    var commentsFor by remember { mutableStateOf<VideoItem?>(null) }
    val compact = commentsFor != null
    // Back closes the comments first (declared after the viewer's own Back, so it wins).
    BackHandler(enabled = compact) { commentsFor = null }
    val videoHeight by androidx.compose.animation.core.animateFloatAsState(
        if (compact) 0.34f else 1f, androidx.compose.animation.core.tween(250), label = "shortHeight"
    )
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VerticalPager(
            state = pager, key = { items[it].url }, userScrollEnabled = !compact,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(videoHeight)
        ) { page ->
            ShortPage(
                items[page], ui, playing = page == pager.settledPage, compact = compact,
                onComments = { commentsFor = items[page] },
                onChannel = { url, name -> vm.closeShorts(); vm.openChannel(url, name) }
            )
        }
        commentsFor?.let { v ->
            val state = com.sourabh.jarvistube.ui.player.rememberComments(v.url)
            val links = com.sourabh.jarvistube.ui.player.rememberLinkActions(vm, v.url)
            com.sourabh.jarvistube.ui.player.CommentsPanel(
                state, links,
                channelName = v.channel,
                channelAvatar = v.avatar,
                onClose = { commentsFor = null },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.66f)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            )
        }
        IconButton(
            onClick = vm::closeShorts,
            modifier = Modifier.statusBarsPadding().padding(4.dp)
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun ShortPage(
    video: VideoItem,
    ui: PlayerUi,
    playing: Boolean,
    /** Comments are open: the Short sits small above them, without its title and buttons. */
    compact: Boolean = false,
    onComments: () -> Unit = {},
    onChannel: (String, String) -> Unit = { _, _ -> }
) {
    val controller = Graph.player
    val now by controller.now.collectAsStateWithLifecycle()
    val firstFrame by controller.firstFrameUrl.collectAsStateWithLifecycle()
    val current = now?.takeIf { playing && it.video.url == video.url }
    val showVideo = current != null && !controller.audioOnly

    // One tap pauses or plays, like YouTube. Press and hold near the left or right edge:
    // 2x while you hold (letting go of a hold doesn't count as a tap).
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var fast by remember { mutableStateOf(false) }
    var heldFast by remember { mutableStateOf(false) }
    // Double-tap the left or right side: back or forward 10 s (taps in a row add up).
    // A single tap there still pauses, just a moment later; the middle pauses at once.
    var pendingTap by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var lastSide by remember { mutableStateOf(0) }
    var lastSeekAt by remember { mutableStateOf(0L) }
    var seekBadge by remember { mutableStateOf<Pair<Int, Int>?>(null) } // side, seconds
    var seekBadgeAt by remember { mutableStateOf(0L) }
    LaunchedEffect(seekBadgeAt) {
        if (seekBadge != null) { kotlinx.coroutines.delay(700); seekBadge = null }
    }
    // Dragging the seek bar: where it would land (shown big in the middle).
    var scrubTo by remember { mutableStateOf<Long?>(null) }
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(current != null) {
            detectTapGestures(
                onTap = { o ->
                    if (heldFast) { heldFast = false; return@detectTapGestures }
                    if (current == null) return@detectTapGestures
                    val side = when {
                        o.x < size.width * 0.3f -> -1
                        o.x > size.width * 0.7f -> 1
                        else -> 0
                    }
                    val t = android.os.SystemClock.uptimeMillis()
                    val seeking = side != 0 && side == lastSide && t - lastSeekAt < 650
                    if (side == 0) {
                        pendingTap?.cancel(); lastSide = 0
                        controller.togglePlay()
                    } else if (pendingTap?.isActive == true && side == lastSide || seeking) {
                        // Second (or later) tap on the same side: seek instead of pausing.
                        pendingTap?.cancel()
                        controller.seekBy(side * 10_000L)
                        if (!controller.player.playWhenReady) controller.player.play()
                        val before = seekBadge?.takeIf { it.first == side && seeking }?.second ?: 0
                        seekBadge = side to before + 10
                        seekBadgeAt = t
                        lastSeekAt = t
                    } else {
                        lastSide = side
                        lastSeekAt = 0L
                        pendingTap = scope.launch {
                            kotlinx.coroutines.delay(260)
                            controller.togglePlay()
                        }
                    }
                },
                onPress = { o ->
                    heldFast = false // a new touch: a tap again, unless it turns into a hold
                    val edge = o.x < size.width * 0.2f || o.x > size.width * 0.8f
                    if (current == null || !edge) return@detectTapGestures
                    val before = controller.player.playbackParameters.speed
                    val hold = scope.launch {
                        kotlinx.coroutines.delay(350)
                        // Marked now, while still held: the tap check on release then knows
                        // this was a hold (marking it after release raced the tap and paused).
                        heldFast = true
                        fast = true
                        controller.player.setPlaybackSpeed(2f)
                        if (!controller.player.playWhenReady) controller.player.play()
                    }
                    tryAwaitRelease()
                    hold.cancel()
                    if (fast) {
                        fast = false
                        controller.player.setPlaybackSpeed(before)
                        // Keep playing after a 2x hold, whatever happened meanwhile.
                        if (!controller.player.playWhenReady) controller.player.play()
                    }
                }
            )
        }
    ) {
        if (showVideo) {
            // Only the Short on screen holds the video picture.
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_player_short, null) as PlayerView).also { view ->
                        view.player = controller.player
                        // Every Short in its own shape: nothing is cropped to fill the screen.
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        val fit = object : Player.Listener {
                            override fun onVideoSizeChanged(size: VideoSize) {
                                view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        }
                        view.tag = fit
                        controller.player.addListener(fit)
                    }
                },
                onRelease = {
                    (it.tag as? Player.Listener)?.let(controller.player::removeListener)
                    it.player = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        // The thumbnail covers the screen until the first frame of this Short is drawn.
        if (!showVideo || firstFrame != video.url) Thumb(video.thumb, Modifier.fillMaxSize())

        // No spinner for a normal start: the thumbnail covers it. Only a real wait (1.5 s) shows one.
        val waiting = current != null && (current.loading || ui.isBuffering)
        var slow by remember(video.url) { mutableStateOf(false) }
        LaunchedEffect(waiting, video.url) {
            slow = false
            if (waiting) { kotlinx.coroutines.delay(1500); slow = true }
        }
        if (waiting && slow) {
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(44.dp), color = Color.White, strokeWidth = 3.dp)
        } else if (current != null && !ui.isPlaying) {
            Icon(
                Icons.Rounded.PlayArrow, "Paused", tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(72.dp).clip(CircleShape)
                    .background(OnVideo.scrimLight).padding(12.dp)
            )
        }
        current?.error?.let {
            Text(it, color = Color.White, modifier = Modifier.align(Alignment.Center).padding(32.dp))
        }

        if (!compact) Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, OnVideo.scrim)))
                .navigationBarsPadding().padding(top = 40.dp, bottom = 18.dp)
        ) {
            // Timeline first, the text under it. Before the Short starts, a gap of the same height
            // keeps the text from jumping.
            if (current != null) ShortSeekBar(ui, onScrub = { scrubTo = it }, modifier = Modifier)
            else Spacer(Modifier.height(40.dp))
            // While dragging, the text fades out (kept in place so the bar doesn't move).
            Column(Modifier.padding(horizontal = 16.dp).alpha(if (scrubTo != null) 0f else 1f)) {
            val channel = current?.info?.uploaderName ?: video.channel
            val channelUrl = current?.info?.uploaderUrl?.takeIf { it.isNotBlank() } ?: video.channelUrl
            if (channel.isNotBlank()) {
                // Tap the channel to open it.
                Text(
                    "@" + channel.removePrefix("@"),
                    color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.clickable(enabled = channelUrl != null && !Graph.study.lockActive) {
                        channelUrl?.let { onChannel(it, channel) }
                    }
                )
            }
            Text(
                current?.info?.name ?: video.title,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            }
        }
        // Actions at the top right, in this order: Quality, Comments, Save, Share (no captions in Shorts).
        // Captions (one clean line) when turned on with the CC button.
        if (current != null) com.sourabh.jarvistube.ui.player.CaptionOverlay(bottomInset = 140.dp, modifier = Modifier.matchParentSize())
        // Quality and Comments right of the back arrow; Save and Share at the top right.
        if (!compact && scrubTo == null) Row(
            Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 56.dp, top = 2.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
        ) {
            // Quality: the resolutions this Short really offers (Auto picks from the network).
            var qualityMenu by remember { mutableStateOf(false) }
            Box {
                val h = current?.playingHeight ?: 0
                ReelAction(Icons.Rounded.HighQuality, when {
                    current == null -> "Quality"
                    current.autoQuality -> if (h > 0) "Auto ${h}p" else "Auto"
                    h > 0 -> "${h}p"
                    else -> "Quality"
                }) {
                    if (current?.heights?.isNotEmpty() == true) qualityMenu = true
                }
                current?.let { com.sourabh.jarvistube.ui.player.QualityMenu(it, qualityMenu) { qualityMenu = false } }
            }
            ReelAction(Icons.AutoMirrored.Rounded.Comment, "Comments", onComments)
        }
        if (!compact && scrubTo == null) Row(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 6.dp, top = 2.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
        ) {
            // Captions on/off (English first), just left of Save.
            val ccContext = LocalContext.current
            val ccOn = current?.subtitleId != null
            ReelAction(if (ccOn) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff, if (ccOn) "Captions on" else "Captions") {
                current?.let { cur ->
                    if (ccOn) controller.setSubtitle(null)
                    else (cur.subtitles.firstOrNull { it.id == "en" } ?: cur.subtitles.firstOrNull())?.let { controller.setSubtitle(it.id) }
                        ?: android.widget.Toast.makeText(ccContext, "No captions for this Short", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            val saveContext = LocalContext.current
            // Save, like Instagram: a tap saves (into "Saved Shorts" in the Shorts tab, and your
            // YouTube Watch later when signed in); a tap on Saved takes it out again.
            val saved = com.sourabh.jarvistube.data.SavedShorts.has(video.url)
            ReelAction(
                if (saved) androidx.compose.material.icons.Icons.Rounded.Bookmark else androidx.compose.material.icons.Icons.Rounded.BookmarkBorder,
                if (saved) "Saved" else "Save"
            ) {
                val id = com.sourabh.jarvistube.data.videoIdOf(video.url)
                val signedIn = com.sourabh.jarvistube.data.Session.isSignedIn && id.length == 11
                fun toast(t: String) = android.widget.Toast.makeText(saveContext, t, android.widget.Toast.LENGTH_SHORT).show()
                if (saved) {
                    com.sourabh.jarvistube.data.SavedShorts.remove(video.url)
                    toast("Removed from Saved Shorts")
                    if (signedIn) scope.launch { runCatching { com.sourabh.jarvistube.data.InnerTube.removeFromPlaylist("WL", id, null) } }
                } else {
                    com.sourabh.jarvistube.data.SavedShorts.add(video.copy(title = current?.info?.name ?: video.title,
                        channel = current?.info?.uploaderName ?: video.channel))
                    toast("Saved · find it in the Shorts tab")
                    if (signedIn) scope.launch { runCatching { com.sourabh.jarvistube.data.InnerTube.addToPlaylist("WL", id) } }
                }
            }
            val context = LocalContext.current
            ReelAction(Icons.Rounded.Share, "Share") {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, video.url)
                }
                context.startActivity(android.content.Intent.createChooser(send, "Share"))
            }
        }
        if (current != null && compact) ShortProgress(ui, Modifier.align(Alignment.BottomStart))
        // While dragging the bar: the time it will jump to.
        scrubTo?.let { to ->
            Text(
                clock(to) + " / " + clock(ui.duration),
                color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.align(Alignment.Center).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
        // Double-tap seek: "-10s" on the left or "+10s" on the right.
        seekBadge?.let { (side, secs) ->
            Row(
                Modifier.align(if (side < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 36.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (side < 0) Icon(Icons.Rounded.FastRewind, null, tint = Color.White, modifier = Modifier.size(22.dp))
                Text(
                    (if (side < 0) " -" else "+") + secs + "s" + if (side > 0) " " else "",
                    color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium
                )
                if (side > 0) Icon(Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        // While held: a "2x ▶▶" badge at the top, as YouTube shows it.
        if (fast) Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("2x", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.size(4.dp))
            Icon(Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

private fun clock(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(t / 60, t % 60)
}

/**
 * The line at the bottom you can drag (or tap) to go back or forward, like YouTube Shorts.
 * It grows while held; [onScrub] gets the target time while dragging, null when let go.
 */
@Composable
private fun ShortSeekBar(ui: PlayerUi, onScrub: (Long?) -> Unit, modifier: Modifier) {
    val player = Graph.player.player
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = ui.duration
    val progress = drag ?: if (dur > 0) (ui.position.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier.fillMaxWidth().height(40.dp).pointerInput(dur) {
            if (dur <= 0) return@pointerInput
            awaitEachGesture {
                // Taken here (consumed), so the Short doesn't pause and the pager doesn't scroll.
                val down = awaitFirstDown()
                down.consume()
                fun at(x: Float) = (x / size.width).coerceIn(0f, 1f)
                drag = at(down.position.x); onScrub((drag!! * dur).toLong())
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    c.consume()
                    if (!c.pressed) break
                    drag = at(c.position.x); onScrub((drag!! * dur).toLong())
                }
                drag?.let {
                    player.setSeekParameters(androidx.media3.exoplayer.SeekParameters.EXACT)
                    player.seekTo((it * dur).toLong())
                    player.setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
                    if (!player.playWhenReady) player.play()
                }
                drag = null; onScrub(null)
            }
        },
        contentAlignment = Alignment.CenterStart
    ) {
        val h = if (drag != null) 6.dp else 3.dp
        Box(Modifier.fillMaxWidth().height(h).background(Color.White.copy(alpha = if (drag != null) 0.35f else 0.25f)))
        Box(Modifier.fillMaxWidth(progress).height(h).background(primary))
        if (drag != null) Box(
            Modifier.fillMaxWidth(progress).height(14.dp).padding(bottom = 0.dp),
            contentAlignment = Alignment.CenterEnd
        ) { Box(Modifier.size(14.dp).clip(CircleShape).background(primary)) }
    }
}

/** Its own composable so position updates redraw only this line. */
@Composable
private fun ShortProgress(ui: PlayerUi, modifier: Modifier) {
    val progress = if (ui.duration > 0) (ui.position.toFloat() / ui.duration).coerceIn(0f, 1f) else 0f
    Box(modifier.fillMaxWidth(progress).height(2.dp).background(androidx.compose.material3.MaterialTheme.colorScheme.primary))
}


@Composable
private fun ReelAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    // Icon only, like the video player's buttons (48 dp to tap, 24 dp icon); the name stays for TalkBack.
    IconButton(onClick = onClick) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp)) }
}
