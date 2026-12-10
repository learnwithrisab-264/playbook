package com.sourabh.jarvistube.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sourabh.jarvistube.data.SavedItem
import com.sourabh.jarvistube.data.SkipSegment
import com.sourabh.jarvistube.data.SponsorBlock
import kotlinx.coroutines.delay
import java.io.File
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.common.MimeTypes
import com.sourabh.jarvistube.data.BROWSER_UA
import com.sourabh.jarvistube.Graph
import com.sourabh.jarvistube.data.Repo
import com.sourabh.jarvistube.data.VideoItem
import com.sourabh.jarvistube.data.toVideoItem
import com.sourabh.jarvistube.data.bestUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream

data class NowPlaying(
    val video: VideoItem,
    val info: StreamInfo? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val quality: Int = 720,
    val heights: List<Int> = emptyList(),
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val audioTrackId: String? = null,
    /** true = "Auto" quality (picked from the network); false = a resolution the user chose. */
    val autoQuality: Boolean = true,
    /** Height of the stream actually playing (may be below [quality] if that isn't offered). */
    val playingHeight: Int = 0,
    val subtitles: List<SubtitleOption> = emptyList(),
    val subtitleId: String? = null
)

/** One selectable audio language/dub. [original] marks the video's own (undubbed) track. */
data class AudioTrackOption(val id: String, val label: String, val original: Boolean)

/** One caption language. [id] distinguishes manual from auto-generated captions. */
data class SubtitleOption(val id: String, val label: String, val language: String, val url: String, val mime: String)

/** Owns the single ExoPlayer for the whole app; the foreground service just publishes it. */
@OptIn(UnstableApi::class)
class PlayerController(val app: Context, http: OkHttpClient) {

    val player: ExoPlayer = ExoPlayer.Builder(app)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        // Rewind / Forward on the notification, lock screen and headphones.
        .setSeekBackIncrementMs(10_000)
        .setSeekForwardIncrementMs(10_000)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        // Smoothness: async codec queueing keeps the decoder fed without main-thread hops,
        // decoder fallback avoids hard failures on picky hardware, and a deeper buffer rides
        // out network dips so playback doesn't stall.
        .setRenderersFactory(
            object : androidx.media3.exoplayer.DefaultRenderersFactory(app) {
                // Side-loaded YouTube captions (TTML/WebVTT) reach the text renderer as raw
                // samples; Media3 1.4+ refuses those unless legacy decoding is switched on.
                override fun buildTextRenderers(
                    context: Context,
                    output: androidx.media3.exoplayer.text.TextOutput,
                    outputLooper: android.os.Looper,
                    extensionRendererMode: Int,
                    out: ArrayList<androidx.media3.exoplayer.Renderer>
                ) {
                    super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, out)
                    out.filterIsInstance<androidx.media3.exoplayer.text.TextRenderer>()
                        .forEach { it.experimentalSetLegacyDecodingEnabled(true) }
                }
            }
                .setEnableDecoderFallback(true)
                .forceEnableMediaCodecAsynchronousQueueing()
        )
        .setLoadControl(
            androidx.media3.exoplayer.DefaultLoadControl.Builder()
                // Load about 30 s ahead, not the whole video: less data, and quality changes or
                // a new video don't wait for a huge buffer. Start after half a second of video.
                .setBufferDurationsMs(20_000, 30_000, 500, 1_500)
                // Keep the last minute in memory: "back 10 s" (and any short jump back) plays at
                // once instead of downloading what was just watched again.
                .setBackBuffer(60_000, true)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        )
        // Seeks land on the nearest keyframe (as YouTube does) instead of decoding up to the exact
        // millisecond, so a jump far into a long lecture needs less data before the picture shows.
        .setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dataSource = OkHttpDataSource.Factory(http).setUserAgent(BROWSER_UA)
    private val chunkedFactory = androidx.media3.datasource.DataSource.Factory {
        ChunkedHttpDataSource(dataSource.createDataSource())
    }

    /**
     * What you have watched stays on disk (up to 400 MB, oldest dropped first). ExoPlayer can only
     * jump inside its memory buffer while it is still downloading; once that buffer is full it
     * pauses, and a jump back (back 10 s) restarts the stream. With this cache the restart reads
     * from the phone instead of the network, so it is instant. Same for switching back to a
     * quality you already watched.
     */
    private val mediaCache by lazy {
        androidx.media3.datasource.cache.SimpleCache(
            java.io.File(app.cacheDir, "media"),
            androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor(400L * 1024 * 1024),
            androidx.media3.database.StandaloneDatabaseProvider(app)
        )
    }
    private val cachedFactory by lazy {
        androidx.media3.datasource.cache.CacheDataSource.Factory()
            .setCache(mediaCache)
            .setUpstreamDataSourceFactory(chunkedFactory)
            .setFlags(androidx.media3.datasource.cache.CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
    private var job: Job? = null

    private val _now = MutableStateFlow<NowPlaying?>(null)
    val now: StateFlow<NowPlaying?> = _now

    /** Caption lines for the chosen language (drawn by CaptionOverlay); empty when captions are off. */
    private val _captionLines = MutableStateFlow<List<CaptionLine>>(emptyList())
    val captionLines: StateFlow<List<CaptionLine>> = _captionLines
    private var captionJob: kotlinx.coroutines.Job? = null

    private var preferredQuality = 720

    private val prefs = app.getSharedPreferences("player", Context.MODE_PRIVATE)
    private val resume = app.getSharedPreferences("resume", Context.MODE_PRIVATE)

    /** SponsorBlock is always on (no longer a setting). */
    val sponsorBlock: Boolean get() = true
    /** "Listen" mode: sound only. The video track isn't loaded at all (saves data and battery). Remembered. */
    var audioOnly by mutableStateOf(prefs.getBoolean("audioOnly", false)); private set
    /** True while songs from the Music tab are playing. Your Listen setting is left as it is. */
    var musicMode by mutableStateOf(false); private set
    var sleepEndAt by mutableLongStateOf(0L); private set
    private var sleepJob: Job? = null
    /** SponsorBlock segments of the loaded video, for skipping and the seek-bar marks. */
    var segments by mutableStateOf<List<SkipSegment>>(emptyList()); private set
    /** Which SponsorBlock categories are skipped. The others are only marked on the seek bar. */
    var skipCategories by mutableStateOf(
        prefs.getStringSet("sbCategories", null)?.toSet() ?: com.sourabh.jarvistube.data.DEFAULT_SKIP_CATEGORIES
    ); private set

    /** URL of the video whose first frame has been drawn; until then the UI shows its thumbnail. */
    private val _firstFrameUrl = MutableStateFlow<String?>(null)
    val firstFrameUrl: StateFlow<String?> = _firstFrameUrl

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice

    init {
        applyAudioOnly() // a saved Listen mode applies from the first song
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val networkish = error.errorCode in 2000..2999
                if (networkish && autoRecoveries < 2 && _now.value?.info != null) {
                    autoRecoveries++
                    showNotice("Reconnecting…")
                    retry()
                    return
                }
                _now.update { it?.copy(loading = false, error = "Playback error: ${error.errorCodeName}") }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) savePosition()
                else autoRecoveries = 0
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                // You dragged the seek bar into a segment on purpose: let it play this time.
                if (reason != Player.DISCONTINUITY_REASON_SEEK) return
                val mine = ownSeekTo >= 0 && kotlin.math.abs(newPosition.positionMs - ownSeekTo) < 1500
                ownSeekTo = -1
                if (mine) return
                val p = newPosition.positionMs
                watchAnyway = watchAnyway + segments.filter { p >= (it.start * 1000).toLong() && p < (it.end * 1000).toLong() }
            }

            override fun onRenderedFirstFrame() {
                _firstFrameUrl.value = _now.value?.video?.url
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    preparedUrl?.let(::forgetPosition)
                    preparedUrl?.let(com.sourabh.jarvistube.data.StudyPlan::markWatched)
                    // Ended within moments of resuming = a stale resume point at the very end:
                    // start the video from the beginning instead of skipping to the next one.
                    if (resumedFrom > 0 && android.os.SystemClock.elapsedRealtime() - preparedAt < 5_000) {
                        resumedFrom = 0
                        player.seekTo(0)
                        player.play()
                    } else if (musicMode) {
                        // Songs go on through the Music tab's queue.
                        playNext()
                    }
                    // Videos simply end (Replay shows); nothing plays on its own, not even the queue.
                }
            }
        })
        // Study clock, focus time and the free-time limit, once a second for the
        // whole app (not tied to the screen), so background playback is counted and stopped too.
        scope.launch {
            while (true) {
                delay(1000)
                val study = Graph.study
                if (study.onSecond(player.isPlaying)) {
                    stop()
                    study.saveUsage()
                    android.widget.Toast.makeText(app, "Daily free-time limit reached.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
        // Periodic resume-position saving.
        scope.launch {
            while (true) {
                delay(4800)
                if (player.isPlaying) savePosition()
            }
        }
        // SponsorBlock: instead of looking every 0.4 s (which let a bit of each segment play,
        // more at 2x speed), it waits exactly until the next segment starts, then jumps.
        scope.launch {
            while (true) {
                if (!sponsorBlock || !player.isPlaying || segments.isEmpty()) { delay(250); continue }
                val pos = player.currentPosition
                if (checkSkip(pos)) { delay(300); continue }
                val next = segments.firstOrNull { it.category in skipCategories && it !in watchAnyway && it.start * 1000 > pos }
                val speed = player.playbackParameters.speed.coerceAtLeast(0.25f)
                val wait = next?.let { ((it.start * 1000 - pos) / speed).toLong() } ?: 400L
                delay(wait.coerceIn(10L, 400L))
            }
        }
    }

    // ---- Queue (a video ending only advances to what you queued; no autoplay recommendations) ----
    val queue = androidx.compose.runtime.mutableStateListOf<VideoItem>()

    /** What played before the current item (most recent last), for Previous. */
    private val history = ArrayDeque<VideoItem>()

    /** Each account keeps its own queue while the app runs; Previous never crosses accounts. */
    private val queues = HashMap<String, List<VideoItem>>()
    private var queueOwner = com.sourabh.jarvistube.data.Session.dataKey

    init {
        com.sourabh.jarvistube.data.Session.onDataKeyChange { key ->
            queues[queueOwner] = queue.toList()
            queueOwner = key
            queue.clear()
            addedByYou.clear()
            queue.addAll(queues[key].orEmpty())
            history.clear()
        }
    }

    /** Songs and videos you added yourself; they wait at the front of the queue, before a playlist's. */
    private val addedByYou = HashSet<String>()

    /** How many items at the front of the queue are ones you added. */
    private fun yoursAtFront() = queue.indexOfFirst { it.url !in addedByYou }.let { if (it < 0) queue.size else it }

    /**
     * "Add to queue": plays after what is playing and after what you queued before, ahead of the
     * rest of the playlist or mix (moving it up if that list already has it).
     */
    fun enqueue(video: VideoItem) {
        if (_now.value?.video?.url == video.url || video.url in addedByYou && queue.any { it.url == video.url }) return
        queue.removeAll { it.url == video.url }
        val at = yoursAtFront()
        addedByYou += video.url
        queue.add(at, video)
    }

    /** A playlist's or mix's songs: they go at the end, after what you queued. */
    fun enqueueAll(videos: List<VideoItem>) = videos.forEach { v ->
        if (queue.none { it.url == v.url } && _now.value?.video?.url != v.url) queue.add(v)
    }

    /** "Play next": puts [video] at the very front of the queue (moving it there if already queued). */
    fun playNextUp(video: VideoItem) {
        if (_now.value?.video?.url == video.url) return
        queue.removeAll { it.url == video.url }
        addedByYou += video.url
        queue.add(0, video)
    }

    fun removeFromQueue(index: Int) {
        if (index in queue.indices) queue.removeAt(index)
    }

    /** Moves a queued item (reordering in the queue sheet). */
    fun moveInQueue(from: Int, to: Int) {
        if (from !in queue.indices || to !in queue.indices || from == to) return
        queue.add(to, queue.removeAt(from))
    }

    fun clearQueue() { queue.clear(); addedByYou.clear() }

    /**
     * The same gate as tapping a video (TubeViewModel.play): study session / lock / break /
     * daily free-time limit. Null = allowed.
     */
    private fun blockReason(v: VideoItem): String? =
        Graph.study.blockReason(v)

    /** Plays the next allowed item in the queue. Returns false if nothing was played. */
    fun playNext(): Boolean {
        while (queue.isNotEmpty()) {
            val next = queue.removeAt(0)
            addedByYou.remove(next.url)
            if (blockReason(next) == null) {
                play(next)
                return true
            }
        }
        return false
    }

    /**
     * The Next button (mini-player, notification, lock screen, earphones): the next queued item;
     * with an empty queue, a related video, else the channel's next upload. Anything the study
     * rules or the filter would block is skipped, so during a session or lock Next never lands on
     * something that isn't allowed.
     */
    fun skipNext() {
        if (playNext()) return
        val cur = _now.value ?: return
        nextJob?.cancel()
        nextJob = scope.launch {
            showNotice("Finding the next video…", 1500)
            val pick = try {
                fallbackNext(cur)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (pick != null) play(pick)
            else showNotice(
                if (Graph.study.lockActive) "Study lock: only the locked video can play until the timer ends."
                else "Nothing else allowed to play. Add videos to the queue."
            )
        }
    }
    private var nextJob: Job? = null

    /** Runs on the main thread; only the channel fetch goes to the network. */
    private suspend fun fallbackNext(cur: NowPlaying): VideoItem? {
        if (Graph.study.lockActive) return null // only the locked video may play
        val seen = history.map { it.url }.toSet() + cur.video.url
        fun ok(v: VideoItem) = v.url !in seen && v.durationSec !in 1L..60L && blockReason(v) == null
        val related = com.sourabh.jarvistube.data.Related.of(cur.info, cur.video)
        related.firstOrNull(::ok)?.let { return it }
        // The channel's uploads: the one just older than this video, else any not played yet.
        val channelUrl = cur.info?.uploaderUrl?.takeIf { it.isNotBlank() } ?: cur.video.channelUrl ?: return null
        val uploads = com.sourabh.jarvistube.data.ChannelRepo.latestVideos(channelUrl)
        val idx = uploads.indexOfFirst { it.url == cur.video.url }
        val after = if (idx >= 0) uploads.drop(idx + 1) + uploads.take(idx) else uploads
        return after.firstOrNull(::ok)
    }

    /**
     * The Previous button: restarts the current item after its first 5 seconds (like YouTube
     * Music); otherwise goes back to the last item played (the current one is put back at the
     * front of the queue, so Next returns to it).
     */
    fun skipPrevious() {
        if (player.currentPosition > 5_000 || history.isEmpty()) {
            player.seekTo(0)
            return
        }
        while (history.isNotEmpty()) {
            val prev = history.removeLast()
            if (blockReason(prev) == null) {
                _now.value?.video?.let { cur -> queue.removeAll { it.url == cur.url }; queue.add(0, cur) }
                play(prev, record = false)
                return
            }
        }
        player.seekTo(0)
    }

    /** Segments you sought into yourself: they play instead of being skipped (this video only). */
    private var watchAnyway: Set<SkipSegment> = emptySet()
    /** Where the last skip jumped to, so that jump isn't mistaken for your own seek. */
    private var ownSeekTo = -1L

    private fun checkSkip(pos: Long): Boolean {
        val skippable = segments.filter { it !in watchAnyway && it.category in skipCategories }
        val s = com.sourabh.jarvistube.data.segmentToSkip(skippable, pos, skipCategories) ?: return false
        // Segments that touch (sponsor, then intro, then self-promo) go in one jump, not three.
        var end = s.end
        val labels = linkedSetOf(s.label)
        while (true) {
            val more = skippable.firstOrNull { it.start <= end + 1.0 && it.end > end } ?: break
            end = more.end
            labels += more.label
        }
        ownSeekTo = (end * 1000).toLong()
        // Land exactly at the end. The usual nearest-keyframe seek could land back inside the
        // segment (e.g. 1:13 for one ending at 1:16) and skip again and again: the stutter.
        player.setSeekParameters(androidx.media3.exoplayer.SeekParameters.EXACT)
        player.seekTo(ownSeekTo)
        player.setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
        showNotice("Skipped ${labels.joinToString(" + ")} (${((end - s.start) + 0.5).toInt()} s)")
        return true
    }

    private fun showNotice(msg: String, ms: Long = 3000) {
        _notice.value = msg
        scope.launch {
            delay(ms)
            if (_notice.value == msg) _notice.value = null
        }
    }

    // Which video the player actually has loaded. _now switches to a new video the instant it is
    // tapped, while the old media keeps playing until the new one is prepared; saving against
    // _now therefore stored the OLD position under the NEW video (wrong resume points, and
    // "instantly ended" videos when that position was past the new video's end).
    private val _loadedUrl = MutableStateFlow<String?>(null)
    /** URL of the media really loaded in the player (the UI only shows progress for that one). */
    val loadedUrl: StateFlow<String?> = _loadedUrl
    private var preparedUrl: String?
        get() = _loadedUrl.value
        set(value) { _loadedUrl.value = value }
    private var preparedAt = 0L
    private var resumedFrom = 0L

    private fun savePosition() {
        val url = preparedUrl ?: return
        val pos = player.currentPosition
        val dur = player.duration
        val nearEnd = dur != C.TIME_UNSET && dur > 0 && pos > dur - 10_000
        if (pos > 10_000 && !nearEnd) resume.edit().putLong(resumeKey(url), pos).apply()
        else if (nearEnd) {
            forgetPosition(url)
            com.sourabh.jarvistube.data.StudyPlan.markWatched(url)
        }
    }

    // Each account has its own place in a video. A position saved before this existed has no account.
    private fun resumeKey(url: String) = com.sourabh.jarvistube.data.Session.dataKey + "|" + url

    private fun forgetPosition(url: String) { resume.edit().remove(resumeKey(url)).remove(url).apply() }

    /** Where you left [url] (0 when unwatched or finished): for progress bars and "Resume at". */
    fun resumePositionMs(url: String): Long = savedPosition(url)

    private fun savedPosition(url: String): Long =
        (resume.getLong(resumeKey(url), 0L).takeIf { it > 0 } ?: resume.getLong(url, 0L)).takeIf { it > 10_000 } ?: 0L

    fun updateAudioOnly(on: Boolean) {
        if (audioOnly == on) return
        audioOnly = on
        prefs.edit().putBoolean("audioOnly", on).apply()
        applyAudioOnly()
        // The playing video switches between sound only and sound with picture, where it is.
        val cur = _now.value
        val info = cur?.info
        if (cur != null && info != null && !musicMode && preparedUrl == cur.video.url) {
            runCatching { prepare(info, cur.video, cur.quality, player.currentPosition) }
        }
    }

    /** With the video track disabled ExoPlayer stops downloading the separate video stream. */
    private fun applyAudioOnly() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, audioOnly || musicMode).build()
    }

    // ---- Music tab: songs play as sound only, in the Spotify-style player, not the video player.
    /** Where the songs came from, shown as "Playing from …" in the music player. */
    var musicSource by mutableStateOf(""); private set
    /** The video speed, put back when you leave the Music tab's songs. */
    private var videoSpeed = 1f

    /** Plays [song] from the Music tab, with [upNext] queued after it. */
    fun playMusic(song: VideoItem, upNext: List<VideoItem>, source: String) {
        musicSource = source
        if (!musicMode) {
            // Music keeps its own speed (normal unless you change it there); the video speed waits.
            videoSpeed = player.playbackParameters.speed
            player.setPlaybackSpeed(prefs.getFloat("musicSpeed", 1f))
            musicMode = true
            applyAudioOnly()
        }
        // What you queued yourself stays on top, whatever playlist you start; the old list goes.
        val yours = queue.take(yoursAtFront()).filter { it.url != song.url }
        queue.clear()
        addedByYou.retainAll(yours.map { it.url }.toSet())
        queue.addAll(yours)
        enqueueAll(upNext.filter { it.url != song.url })
        // Tapping the song that's already loaded starts it again, like Spotify (not mid-song).
        if (_now.value?.video?.url == song.url) player.seekTo(0)
        play(song)
    }

    /** A video was chosen: back to the normal video player. */
    fun leaveMusic() {
        if (!musicMode) return
        prefs.edit().putFloat("musicSpeed", player.playbackParameters.speed).apply()
        player.setPlaybackSpeed(videoSpeed)
        musicMode = false
        // The songs' Up next belongs to the Music tab: a video starts with an empty queue.
        queue.clear()
        addedByYou.clear()
        history.clear()
        applyAudioOnly()
    }

    /** Shuffles what's up next. */
    fun shuffleQueue() {
        // What you queued yourself stays first, in your order.
        val n = yoursAtFront()
        val mixed = queue.take(n) + queue.drop(n).shuffled()
        queue.clear()
        queue.addAll(mixed)
    }

    /** minutes = 0 cancels the timer. */
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            sleepEndAt = 0L
            return
        }
        sleepEndAt = System.currentTimeMillis() + minutes * 60_000L
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            player.pause()
            sleepEndAt = 0L
        }
    }


    /** [record] = remember the outgoing item for Previous (false when Previous itself plays). */
    fun play(video: VideoItem, record: Boolean = true) {
        // Music tab: a song saved for offline plays from the phone (no data, no waiting).
        if (musicMode && _now.value?.video?.url != video.url) {
            com.sourabh.jarvistube.data.MusicLibrary.offline(video.url)?.let { saved ->
                if (record) _now.value?.video?.let { out -> history.removeAll { it.url == out.url }; history.addLast(out) }
                playLocal(saved)
                return
            }
        }
        if (_now.value?.video?.url == video.url && _now.value?.error == null) {
            player.playWhenReady = true
            return
        }
        if (record) _now.value?.video?.let { out ->
            history.removeAll { it.url == out.url }
            history.addLast(out)
            while (history.size > 50) history.removeFirst()
        }
        nextJob?.cancel()
        job?.cancel()
        savePosition() // remember where the outgoing video was, against its own URL
        segments = emptyList()
        val default = com.sourabh.jarvistube.AppSettings.defaultQuality
        val auto = default <= 0
        preferredQuality = if (auto) autoHeight() else default
        // Low data mode: videos start at 360p at most (HQ can still raise it for this video).
        if (com.sourabh.jarvistube.AppSettings.lowData) preferredQuality = minOf(preferredQuality, 360)
        // Shorts follow your quality too: qualityOf() reads "360p" as the short side, so an
        // upright Short gets the same quality as any other video.
        _now.value = NowPlaying(video, quality = preferredQuality, autoQuality = auto)
        app.startService(Intent(app, PlaybackService::class.java))
        // Shorts and songs always start at the beginning; only videos resume where you left them.
        job = scope.launch { resolve(video, if (video.isShort || musicMode) 0L else savedPosition(video.url)) }
        queue.firstOrNull()?.let { com.sourabh.jarvistube.data.Repo.prefetch(it.url) }
    }

    /**
     * The next Shorts start from the phone, not the network: their first ~half a megabyte of
     * picture and sound goes into the media cache ahead of time (the same files and cache keys
     * playback uses), so a swipe plays at once instead of showing a spinner.
     */
    fun preloadShort(video: VideoItem, info: StreamInfo, bytes: Long = 512L * 1024) {
        // Shorts always start at once; in low data mode the bit loaded ahead is low quality (small).
        val default = com.sourabh.jarvistube.AppSettings.defaultQuality
        val quality = (if (default <= 0) autoHeight() else default)
            .let { if (com.sourabh.jarvistube.AppSettings.lowData) minOf(it, 360) else it }
        val v = pickVideo(info, quality)
        val a = pickAudio(info)
        fun key(url: String, itag: Int, extra: String = ""): String {
            val clen = runCatching { url.toUri().getQueryParameter("clen") }.getOrNull().orEmpty()
            return "${video.url}|$itag|$clen|$extra"
        }
        val jobs = listOfNotNull(
            v?.takeIf { it.isVideoOnly }?.let { it.content to key(it.content, it.itag) },
            a?.let { it.content to key(it.content, it.itag, it.audioTrackId.orEmpty()) }
        )
        scope.launch(Dispatchers.IO) {
            jobs.forEach { (url, k) ->
                runCatching {
                    val spec = androidx.media3.datasource.DataSpec.Builder()
                        .setUri(url).setPosition(0).setLength(bytes).setKey(k).build()
                    androidx.media3.datasource.cache.CacheWriter(cachedFactory.createDataSource(), spec, null, null).cache()
                }
            }
        }
    }

    /** Plays a downloaded file. */
    fun playLocal(item: SavedItem) {
        job?.cancel()
        segments = emptyList()
        val video = VideoItem(item.url, item.title, item.channel, item.thumb, item.durationSec, -1, null, false)
        _now.value = NowPlaying(video, loading = false, quality = 0)
        if (!musicMode) com.sourabh.jarvistube.data.WatchHistory.add(video)
        app.startService(Intent(app, PlaybackService::class.java))
        val meta = MediaMetadata.Builder().setTitle(item.title).setArtist(item.channel)
            .setArtworkUri(item.thumb?.toUri()).build()
        val start = if (musicMode) 0L else savedPosition(item.url)
        preparedUrl = item.url
        preparedAt = android.os.SystemClock.elapsedRealtime()
        resumedFrom = start
        player.setMediaItem(
            MediaItem.Builder()
                .setUri(if (com.sourabh.jarvistube.data.Downloads.isContent(item.path)) Uri.parse(item.path) else Uri.fromFile(File(item.path)))
                .setMediaMetadata(meta).build(),
            start
        )
        player.prepare()
        player.playWhenReady = true
    }

    /** Reloads the current video with fresh stream links, at the position it was at (never 0:00). */
    fun retry() {
        val cur = _now.value ?: return
        val pos = if (preparedUrl == cur.video.url) player.currentPosition else savedPosition(cur.video.url)
        job?.cancel()
        com.sourabh.jarvistube.data.Repo.forget(cur.video.url)
        _now.value = cur.copy(loading = true, error = null)
        job = scope.launch { resolve(cur.video, pos) }
    }

    // A far seek can hit an expired or failing stream link; reconnect quietly at the same spot.
    private var autoRecoveries = 0

    /** [height] <= 0 means Auto. */
    fun setQuality(height: Int) {
        val cur = _now.value ?: return
        val info = cur.info ?: return
        val auto = height <= 0
        // The quality you pick becomes the default for every next video (Settings shows it too).
        com.sourabh.jarvistube.AppSettings.updateDefaultQuality(if (auto) 0 else height)
        preferredQuality = if (auto) autoHeight() else height
        val pos = player.currentPosition
        _now.value = cur.copy(quality = preferredQuality, autoQuality = auto)
        try {
            prepare(info, cur.video, preferredQuality, pos)
        } catch (e: Exception) {
            _now.update { it?.copy(error = e.message) }
        }
    }

    /**
     * Back / forward by [deltaMs], landing exactly there. Short jumps stay inside what is already
     * loaded (30 s ahead, a minute behind), so an exact seek costs nothing and never lands a few
     * seconds off like a keyframe seek can.
     */
    fun seekBy(deltaMs: Long) {
        val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, (dur - 500).coerceAtLeast(0L))
        player.setSeekParameters(androidx.media3.exoplayer.SeekParameters.EXACT)
        player.seekTo(target)
        player.setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
    }

    fun togglePlay() {
        // playWhenReady is what you asked for; isPlaying is also false while buffering, which made
        // Pause do nothing mid-buffer.
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            player.pause()
            return
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.play()
    }

    fun stop() {
        job?.cancel()
        savePosition()
        segments = emptyList()
        player.stop()
        player.clearMediaItems()
        preparedUrl = null
        _now.value = null
        // Closing the player ends the background service, and with it the notification.
        app.stopService(Intent(app, PlaybackService::class.java))
    }

    /**
     * The video's details, without making you wait on a stalled connection: a request that hasn't
     * answered in 8 s is dropped and asked again (fresh connection), and a failed one is tried
     * again once, before any error shows.
     */
    private suspend fun loadInfo(url: String): StreamInfo {
        for (limit in longArrayOf(8_000, 15_000)) {
            try {
                return kotlinx.coroutines.withTimeout(limit) { Repo.streamInfo(url) }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                Repo.forget(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Repo.forget(url)
            }
        }
        return Repo.streamInfo(url)
    }

    private suspend fun resolve(video: VideoItem, startMs: Long) {
        try {
            val info = loadInfo(video.url)
            // Saved here, for every video that really starts, with its full title and channel.
            // Songs from the Music tab never go into History (the Music tab has Recently played).
            if (!musicMode) com.sourabh.jarvistube.data.WatchHistory.add(
                video.copy(
                    title = info.name?.takeIf { it.isNotBlank() } ?: video.title,
                    channel = info.uploaderName?.takeIf { it.isNotBlank() } ?: video.channel,
                    channelUrl = info.uploaderUrl?.takeIf { it.isNotBlank() } ?: video.channelUrl,
                    thumb = video.thumb ?: runCatching { info.thumbnails.bestUrl() }.getOrNull(),
                    durationSec = if (video.durationSec > 0) video.durationSec else info.duration
                )
            )
            val heights = availableHeights(info)
            // Always start on the original-language track; other dubs are an opt-in choice.
            _now.update {
                it?.copy(
                    info = info, heights = heights, loading = false,
                    audioTracks = audioTracksOf(info), audioTrackId = defaultAudioTrackId(info),
                    subtitles = subtitleOptionsOf(info), subtitleId = null
                )
            }
            // Captions stay on from video to video in the language last chosen.
            com.sourabh.jarvistube.AppSettings.captionLanguage?.let { lang ->
                if (subtitleOptionsOf(info).any { it.id == lang }) setSubtitle(lang, remember = false)
            }
            prepare(info, video, preferredQuality, startMs)
            com.sourabh.jarvistube.data.Related.prefetch(info, video)
            SponsorBlock.videoId(video.url)?.let { id ->
                scope.launch {
                    watchAnyway = emptySet()
                    segments = runCatching { SponsorBlock.segments(id) }.getOrDefault(emptyList())
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _now.update { it?.copy(loading = false, error = e.message ?: e.javaClass.simpleName) }
        }
    }

    private fun prepare(info: StreamInfo, video: VideoItem, quality: Int, startMs: Long) {
        val meta = MediaMetadata.Builder()
            .setTitle(info.name)
            .setArtist(info.uploaderName)
            // Notification / lock-screen artwork; links opened without a thumbnail use YouTube's.
            .setArtworkUri((video.thumb ?: runCatching { info.thumbnails.bestUrl() }.getOrNull())?.toUri())
            .build()

        fun item(url: String, key: String? = null) =
            MediaItem.Builder().setUri(url).setMediaMetadata(meta).setCustomCacheKey(key).build()
        // Stream links change every time they are fetched; the cache key (video, format, size)
        // doesn't, so a part already watched is found again on disk.
        fun progressive(url: String, key: String): MediaSource =
            ProgressiveMediaSource.Factory(cachedFactory).createMediaSource(item(url, key))
        fun keyOf(url: String, itag: Int, extra: String = ""): String {
            val clen = runCatching { url.toUri().getQueryParameter("clen") }.getOrNull().orEmpty()
            return "${video.url}|$itag|$clen|$extra"
        }

        // Only the caption track the user picked is attached (loading every language up front
        // would slow every video start). It is a side-loaded WebVTT or TTML file from YouTube.
        // Captions are not given to ExoPlayer: PlayBook loads and draws them itself (see Captions).

        val hls = info.hlsUrl
        var playingHeight = 0
        val parts = ArrayList<MediaSource>()
        if (info.streamType == StreamType.LIVE_STREAM && !hls.isNullOrEmpty()) {
            parts.add(HlsMediaSource.Factory(dataSource).createMediaSource(item(hls)))
        } else {
            val audio = pickAudio(info, _now.value?.audioTrackId)
            // Songs and "Audio only": the sound alone. The picture's stream isn't even opened.
            val soundOnly = (musicMode || audioOnly) && audio != null
            val video0 = if (soundOnly) null else pickVideo(info, quality)
            playingHeight = video0?.let { qualityOf(it) } ?: 0
            when {
                video0 != null && video0.isVideoOnly && audio != null -> {
                    parts.add(progressive(video0.content, keyOf(video0.content, video0.itag)))
                    parts.add(progressive(audio.content, keyOf(audio.content, audio.itag, audio.audioTrackId.orEmpty())))
                }
                video0 != null -> parts.add(progressive(video0.content, keyOf(video0.content, video0.itag)))
                audio != null -> parts.add(progressive(audio.content, keyOf(audio.content, audio.itag, audio.audioTrackId.orEmpty())))
                else -> throw IllegalStateException("No playable streams found")
            }
        }
        val source = if (parts.size == 1) parts[0] else MergingMediaSource(*parts.toTypedArray())

        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        _now.update { it?.copy(playingHeight = playingHeight) }
        preparedUrl = video.url
        preparedAt = android.os.SystemClock.elapsedRealtime()
        resumedFrom = startMs
        player.setMediaSource(source, startMs)
        player.prepare()
        player.playWhenReady = true
    }

    /**
     * Only English and Hindi. For each: a real caption track if the video has one (made by people
     * before auto-generated), otherwise YouTube's own translation of the video's original track.
     */
    fun subtitleOptionsOf(info: StreamInfo): List<SubtitleOption> {
        val subs = info.subtitles.filter { it.isUrl && it.content.isNotEmpty() }
        fun isAuto(s: org.schabi.newpipe.extractor.stream.SubtitlesStream) = s.isAutoGenerated || s.content.contains("kind=asr")
        // The spoken-language track (auto-generated follows the audio) is what gets translated.
        val original = subs.firstOrNull(::isAuto) ?: subs.firstOrNull()
        return listOf("en" to "English", "hi" to "Hindi").mapNotNull { (lang, name) ->
            val own = subs.filter { it.languageTag.lowercase().let { t -> t == lang || t.startsWith("$lang-") } }
                .sortedBy { isAuto(it) }.firstOrNull()
            when {
                own != null -> SubtitleOption(
                    id = lang, label = if (isAuto(own)) "$name (auto-generated)" else name,
                    language = lang, url = Captions.json3Url(own.content), mime = "json3"
                )
                original != null -> SubtitleOption(
                    id = lang, label = "$name (auto-translated)",
                    language = lang, url = Captions.json3Url(original.content, translateTo = lang), mime = "json3"
                )
                else -> null
            }
        }
    }

    /** null turns captions off. Loads the lines in the background; the video keeps playing. */
    fun setSubtitle(id: String?, remember: Boolean = true) {
        val cur = _now.value ?: return
        if (remember) com.sourabh.jarvistube.AppSettings.updateCaptionLanguage(id)
        captionJob?.cancel()
        _captionLines.value = emptyList()
        _now.value = cur.copy(subtitleId = id)
        val option = cur.subtitles.firstOrNull { it.id == id } ?: return
        val forUrl = cur.video.url
        captionJob = scope.launch {
            runCatching { Captions.load(option.url) }
                .onSuccess { lines -> if (_now.value?.video?.url == forUrl) _captionLines.value = lines }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) return@onFailure
                    if (_now.value?.video?.url == forUrl) _now.update { it?.copy(subtitleId = null) }
                    android.widget.Toast.makeText(app, "Couldn't load ${option.label} captions", android.widget.Toast.LENGTH_SHORT).show()
                }
        }
    }

    /**
     * Best audio for [trackId] (no id: the original language). For playback that is YouTube's
     * best: Opus (~160 kbps) over AAC (128 kbps), and never the "DRC" copy whose loudness is
     * squashed. [m4aOnly] is for downloads, which are saved as MP4.
     */
    fun pickAudio(info: StreamInfo, trackId: String? = null, m4aOnly: Boolean = false): AudioStream? {
        val id = trackId ?: defaultAudioTrackId(info)
        val all = info.audioStreams.filter { it.isUrl && it.content.isNotEmpty() }.ifEmpty { info.audioStreams }
        val pool = if (id != null) all.filter { it.audioTrackId == id }.ifEmpty { all } else all
        fun drc(a: AudioStream) = a.content.contains("drc", ignoreCase = true) || a.itag in setOf(250 + 1000, 251 + 1000)
        val normal = pool.filterNot(::drc).ifEmpty { pool }
        if (m4aOnly) return (normal.filter { it.format == MediaFormat.M4A }.ifEmpty { normal }).maxByOrNull { it.averageBitrate }
        fun kbps(a: AudioStream) = (a.averageBitrate.takeIf { b -> b > 0 } ?: a.bitrate) / 1000
        val order = compareBy<AudioStream>({ kbps(it) }, { if (it.format == MediaFormat.WEBMA_OPUS) 1 else 0 })
        // On mobile data or in low data mode: YouTube's ~70 kbps Opus, as the YouTube app uses
        // there (it sounds close to Spotify's 96 kbps "Normal" and uses less data than either).
        // On Wi-Fi: the best there is.
        val saving = com.sourabh.jarvistube.AppSettings.lowData || com.sourabh.jarvistube.AppSettings.onMobileData
        if (saving) {
            val known = normal.filter { kbps(it) > 0 }
            return known.filter { kbps(it) <= 80 }.maxWithOrNull(order) ?: known.minWithOrNull(order) ?: normal.firstOrNull()
        }
        return normal.maxWithOrNull(order)
    }

    /** Distinct audio languages the video offers, original first. Empty when there's only one. */
    fun audioTracksOf(info: StreamInfo): List<AudioTrackOption> =
        info.audioStreams.filter { it.audioTrackId != null }
            .groupBy { it.audioTrackId!! }
            .map { (id, list) ->
                val s = list.first()
                val name = s.audioTrackName?.takeIf { it.isNotBlank() }
                    ?: s.audioLocale?.displayLanguage?.takeIf { it.isNotBlank() }
                    ?: id
                AudioTrackOption(id, name, s.audioTrackType == AudioTrackType.ORIGINAL)
            }
            .sortedByDescending { it.original }

    fun defaultAudioTrackId(info: StreamInfo): String? =
        audioTracksOf(info).let { t -> (t.firstOrNull { it.original } ?: t.firstOrNull())?.id }

    fun setAudioTrack(id: String) {
        val cur = _now.value ?: return
        val info = cur.info ?: return
        val pos = player.currentPosition
        _now.value = cur.copy(audioTrackId = id)
        try {
            prepare(info, cur.video, cur.quality, pos)
        } catch (e: Exception) {
            _now.update { it?.copy(error = e.message) }
        }
    }

    /** Video-only streams this phone can decode smoothly (includes VP9/AV1 for 1440p/4K). */
    fun playableVideoOnly(info: StreamInfo): List<VideoStream> =
        info.videoOnlyStreams.filter { it.isUrl && it.content.isNotEmpty() && VideoCodecs.canPlay(it) }

    /** The real resolutions on offer for this video on this device, highest first. */
    /**
     * A stream's quality as YouTube names it ("360p"): the short side of the picture. For an
     * upright Short a 360p stream is 360 x 640, so its height alone would read as 640p and the
     * wrong stream got picked.
     */
    fun qualityOf(s: VideoStream): Int {
        Regex("(\\d+)p").find(s.resolution.orEmpty())?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        return if (s.width > 0 && s.height > 0) minOf(s.width, s.height) else s.height
    }

    fun availableHeights(info: StreamInfo): List<Int> =
        playableVideoOnly(info).map { qualityOf(it) }
            .ifEmpty { info.videoStreams.map { qualityOf(it) } }
            .filter { it > 0 }
            .distinct()
            .sortedDescending()

    /**
     * Best stream at or below [quality]. At equal height: AVC before VP9 before AV1, then higher
     * frame rate, then bitrate. [avcOnly] is for downloads, which are muxed into MP4.
     */
    fun pickVideo(info: StreamInfo, quality: Int, avcOnly: Boolean = false): VideoStream? {
        val pool = playableVideoOnly(info)
            .filter { !avcOnly || VideoCodecs.mimeOf(it) == VideoCodecs.AVC }
            .ifEmpty { info.videoStreams }
        if (pool.isEmpty()) return null
        val height = pool.filter { qualityOf(it) <= quality }.maxOfOrNull { qualityOf(it) }
            ?: pool.minOf { qualityOf(it) }
        return pool.filter { qualityOf(it) == height }
            .minWithOrNull(compareBy<VideoStream>({ VideoCodecs.rank(it) }, { -it.fps }, { -it.bitrate }))
    }

    /** "Auto": up to 1080p on Wi-Fi, 720p on mobile data (sharp on a phone screen). 4K is always a manual choice. */
    fun autoHeight(): Int {
        val cm = app.getSystemService(android.net.ConnectivityManager::class.java)
        return if (cm?.isActiveNetworkMetered == true) 720 else 1080
    }
}
