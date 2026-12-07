package com.sourabh.jarvistube

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sourabh.jarvistube.data.ContentFilter
import com.sourabh.jarvistube.data.Feed
import com.sourabh.jarvistube.data.FeedStore
import com.sourabh.jarvistube.data.SearchSession
import com.sourabh.jarvistube.data.SeenVideos
import com.sourabh.jarvistube.data.VideoItem
import com.sourabh.jarvistube.data.interleave
import com.sourabh.jarvistube.data.looksShort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

data class FeedState(
    val items: List<VideoItem> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    /** Where each page starts in [items]; page dots show one slice at a time from memory. */
    val pageStarts: List<Int> = listOf(0),
    val page: Int = 0
) {
    val pageCount: Int get() = pageStarts.size

    /** The videos of the page being shown. */
    fun pageItems(): List<VideoItem> {
        val start = pageStarts.getOrElse(page) { 0 }.coerceIn(0, items.size)
        val end = (pageStarts.getOrNull(page + 1) ?: items.size).coerceIn(start, items.size)
        return items.subList(start, end)
    }

    /** Adds what Load more fetched as a new page and shows it. Nothing new = stay where you are. */
    fun withNewPage(merged: List<VideoItem>): FeedState =
        if (merged.size > items.size) copy(items = merged, pageStarts = pageStarts + items.size, page = pageStarts.size, loadingMore = false)
        else copy(loadingMore = false)

    fun showPage(i: Int): FeedState = copy(page = i.coerceIn(0, pageStarts.size - 1))
}

class TubeViewModel(app: Application) : AndroidViewModel(app) {

    val topics = listOf(
        "Mathematics", "Physics", "Chemistry", "Biology", "Programming",
        "Computer Science", "History", "Economics", "Languages", "Exam prep"
    )

    var searchOpen by mutableStateOf(false)
    val suggestions = mutableStateListOf<String>()
    private var suggestJob: Job? = null

    var query by mutableStateOf("")
    var submittedQuery by mutableStateOf<String?>(null); private set
    var results by mutableStateOf(FeedState()); private set
    private var searchSession: SearchSession? = null
    /** Search shows two separate sections; this one holds the Shorts. */
    var shortsResults by mutableStateOf(FeedState()); private set
    var searchShowsShorts by mutableStateOf(false)
    private var shortsSearch: com.sourabh.jarvistube.data.ShortsSearch? = null
    private var shortsSearchJob: Job? = null
    private var searchJob: Job? = null
    val recents = mutableStateListOf<String>()

    /** Pages stacked above the tabs (Back pops them): channel, playlist, study-channel picker. */
    val pages = mutableStateListOf<Page>()

    fun openChannel(url: String, name: String) {
        if (Graph.study.lockActive) return // a locked session stays on its video
        val page = Page.Channel(url, name)
        if (pages.lastOrNull() != page) pages.add(page)
        playerExpanded = false
    }

    fun openPlaylist(url: String, title: String) {
        if (Graph.study.lockActive) return
        val page = Page.Playlist(url, title)
        if (pages.lastOrNull() != page) pages.add(page)
        playerExpanded = false
    }

    fun openStudyChannels() {
        if (pages.lastOrNull() != Page.StudyChannels) pages.add(Page.StudyChannels)
    }

    fun popPage() {
        if (pages.isNotEmpty()) pages.removeAt(pages.lastIndex)
    }

    var playerExpanded by mutableStateOf(false)
    private val prefs = app.getSharedPreferences("tube", Context.MODE_PRIVATE)

    /** Related videos under the player: hidden until you reveal them, then they stay shown. */
    private val showRelatedState = mutableStateOf(prefs.getBoolean("showRelated", false))
    var showRelated: Boolean
        get() = showRelatedState.value
        set(value) { showRelatedState.value = value; prefs.edit().putBoolean("showRelated", value).apply() }

    /** Each account has its own recent searches. */
    private var recentsKey = "recents"

    private fun loadRecents(key: String) {
        recentsKey = "recents:$key"
        recents.clear()
        recents.addAll(prefs.getString(recentsKey, "").orEmpty().split("\n").filter { it.isNotBlank() })
    }

    /** Runs when the account changes: nothing from the previous account stays on screen. */
    private val accountChanged: (String) -> Unit = { key ->
        // Recommended: drop the old account's list, next-page token and any load still running,
        // so nothing of it can be shown, continued with the new login, or saved as the new account's.
        recommendedJob?.cancel()
        recommended = FeedState()
        recommendedSource = null
        recommendedKey = null
        homeToken = null
        trending = null
        resumeHome = false
        loadRecents(key)
        // Shorts and their saved list belong to one account; each feed reloads for the new one.
        shortsJob?.cancel()
        shortsSessions = emptyList()
        shorts = FeedState()
        studyFeed = FeedState()
        channelFilter = null
        clearSearch()
        ensureStudyFeed()
    }

    init {
        // The old shared list goes to the account in use.
        prefs.getString("recents", null)?.let { shared ->
            prefs.edit().putString("recents:" + com.sourabh.jarvistube.data.Session.dataKey, shared).remove("recents").apply()
        }
        loadRecents(com.sourabh.jarvistube.data.Session.dataKey)
        com.sourabh.jarvistube.data.Session.onDataKeyChange(accountChanged)
    }

    override fun onCleared() {
        com.sourabh.jarvistube.data.Session.removeDataKeyListener(accountChanged)
    }

    fun play(video: VideoItem) {
        (com.sourabh.jarvistube.data.ContentFilter.blockReason(null, video.channel, video.title, video.url)
            ?: Graph.study.blockReason(video))?.let {
            Toast.makeText(getApplication(), it, Toast.LENGTH_LONG).show()
            return
        }
        Graph.player.leaveMusic()
        Graph.player.play(video)
        playerExpanded = true
    }

    fun playLocal(item: com.sourabh.jarvistube.data.SavedItem) {
        Graph.player.leaveMusic()
        val probe = VideoItem(item.url, item.title, item.channel, item.thumb, item.durationSec, -1, null, false)
        Graph.study.blockReason(probe)?.let {
            Toast.makeText(getApplication(), it, Toast.LENGTH_LONG).show()
            return
        }
        Graph.player.playLocal(item)
        playerExpanded = true
    }

    // ---- Home: new videos from "My Study Channels" (no recommendations) ----
    var studyFeed by mutableStateOf(FeedState()); private set
    /** Channel URL the Home chips are filtered to; null = All. */
    var channelFilter by mutableStateOf<String?>(null)
    private var studyJob: Job? = null

    private var studySessions: List<com.sourabh.jarvistube.data.ChannelVideos> = emptyList()

    /** Account + channels the shown list belongs to. */
    private var studyKey: String? = null
    private fun studyChannelsKey() = com.sourabh.jarvistube.data.StudyChannels.list.joinToString("|") { it.url }

    /** Finds the saved list again. New videos load only without one, or when your channels change. */
    fun ensureStudyFeed() {
        val channels = studyChannelsKey()
        val key = com.sourabh.jarvistube.data.Session.dataKey + "|" + channels
        if (key == studyKey) return
        studyKey = key
        val saved = FeedStore.load(Feed.MyFeed)?.takeIf { it.note == channels }
        if (saved == null) return loadStudyFeed()
        studyJob?.cancel()
        studySessions = emptyList()
        studyFeed = FeedState(items = ContentFilter.filter(saved.items))
    }

    private fun saveStudyFeed() {
        if (studyFeed.error == null) FeedStore.save(Feed.MyFeed, studyFeed.items, note = studyChannelsKey())
    }

    /** What Pull to refresh runs. */
    fun loadStudyFeed() {
        studyJob?.cancel()
        // A different set of channels leads each time; the others wait for Load more.
        val sessions = com.sourabh.jarvistube.data.StudyChannels.list.toList().shuffled()
            .map { com.sourabh.jarvistube.data.ChannelVideos(it.url) }
        studySessions = sessions
        if (sessions.isEmpty()) {
            studyFeed = FeedState()
            return
        }
        studyJob = viewModelScope.launch {
            studyFeed = studyFeed.copy(loading = true, error = null) // keep what is shown while refreshing
            studyFeed = runCatchingFeed(fallback = studyFeed) {
                val all = channelPages(sessions.take(15))
                if (all.isEmpty()) throw java.io.IOException("Couldn't load videos from your channels")
                FeedState(items = arrangeMyFeed(all))
            }
            saveStudyFeed()
            studyFeed.items.take(3).forEach { com.sourabh.jarvistube.data.Repo.prefetch(it.url) }
        }
    }

    fun loadMoreStudy() {
        val cur = studyFeed
        // After a saved list comes back there are no pages open yet, and at the end of every
        // channel's list a fresh start finds what you haven't seen: start them now.
        if (studySessions.none { it.hasMore }) {
            studySessions = com.sourabh.jarvistube.data.StudyChannels.list.toList().shuffled()
                .map { com.sourabh.jarvistube.data.ChannelVideos(it.url) }
        }
        val sessions = studySessions.filter { it.hasMore }.shuffled().take(8)
        if (cur.loading || cur.loadingMore || sessions.isEmpty() || cur.items.isEmpty()) return
        studyJob = viewModelScope.launch {
            studyFeed = cur.copy(loadingMore = true)
            studyFeed = runCatchingFeed(fallback = cur) {
                val more = SeenVideos.unseen(Feed.MyFeed, channelPages(sessions)).shuffled()
                cur.withNewPage((cur.items + more).distinctBy { it.url })
            }
            saveStudyFeed()
        }
    }

    /** One or more pages from each channel: older pages are read until a few unseen videos turn up. */
    private suspend fun channelPages(sessions: List<com.sourabh.jarvistube.data.ChannelVideos>): List<VideoItem> =
        coroutineScope {
            sessions.map { s ->
                async {
                    runCatching {
                        val got = ArrayList<VideoItem>()
                        repeat(3) { if (s.hasMore && SeenVideos.unseen(Feed.MyFeed, got).size < 6) got += s.load() }
                        got.toList()
                    }.getOrDefault(emptyList())
                }
            }.awaitAll().flatten().distinctBy { it.url }
        }

    /** Uploads from the last two days stay on top; the rest change order each time. */
    private fun arrangeMyFeed(all: List<VideoItem>): List<VideoItem> {
        val fresh = SeenVideos.unseen(Feed.MyFeed, all)
        val cutoff = System.currentTimeMillis() - 2 * 24 * 60 * 60 * 1000L
        val (recent, older) = fresh.partition { (it.uploadedAt ?: 0L) >= cutoff }
        val arranged = when (kotlin.random.Random.nextInt(3)) {
            0 -> older.sortedByDescending { it.uploadedAt ?: 0L }
            1 -> older.shuffled()
            else -> interleave(older.groupBy { it.channel }.values.shuffled())
        }
        val shown = recent.sortedByDescending { it.uploadedAt } + arranged
        return if (fresh.size >= 12) shown else shown + (all - fresh.toSet())
    }

    /** Subjects plus your own channels, each with a changing angle, so searches differ every time. */
    private fun rotatedTerms(count: Int, mine: List<String> = AppSettings.userTopics.toList()): List<String> {
        if (mine.isNotEmpty()) {
            // Your topics only: each one comes round in turn, sometimes as it is, sometimes with an
            // angle ("explained", "for beginners"), so the feed stays varied but on topic.
            val picks = (mine.shuffled() + mine.shuffled() + mine.shuffled()).take(maxOf(count, 1))
            return picks.map { if (kotlin.random.Random.nextBoolean()) it else "$it ${searchAngles.random()}" }
        }
        val pool = topics + com.sourabh.jarvistube.data.StudyChannels.list.map { it.name }
        return pool.shuffled().take(count).map { "$it ${searchAngles.random()}" }
    }

    /** Your topics changed: recommendations and Shorts start again from the new ones. */
    fun topicsChanged() {
        recommendedKey = null
        homeToken = null
        trending = null
        if (recommendedAllowed) loadRecommended()
        shortsJob?.cancel()
        shortsSessions = emptyList()
        shorts = FeedState()
        if (shortsAllowed) loadShorts()
    }

    private val searchAngles = listOf(
        "explained", "for beginners", "crash course", "full lecture", "tips and tricks",
        "in simple words", "important concepts", "practice problems"
    )

    // ---- Recommended tab: the account's YouTube home feed, or Trending when signed out ----
    var recommended by mutableStateOf(FeedState()); private set
    /** Small line above the list naming where the videos come from. */
    var recommendedSource by mutableStateOf<String?>(null); private set
    private var recommendedJob: Job? = null
    /** Account + region the shown list was loaded for; a change reloads it. */
    private var recommendedKey: String? = null
    private var homeToken: String? = null
    private var trending: com.sourabh.jarvistube.data.TrendingSession? = null

    /** Never during a study session, multi-day lock, scheduled window or timed video lock. */
    val recommendedAllowed: Boolean
        get() = !Graph.study.active && !Graph.study.lockActive

    private fun recommendedKeyNow() =
        "${com.sourabh.jarvistube.data.Session.dataKey}|${AppSettings.region}|${AppSettings.userTopics.joinToString(",")}"
    /** A saved list came back: the next Load more starts from the top of YouTube's home feed. */
    private var resumeHome = false

    /** Saves the list as [owner]'s, the account it was loaded for. A switch since then drops it. */
    private fun saveRecommended(owner: String) {
        if (owner != com.sourabh.jarvistube.data.Session.dataKey) return
        if (recommended.error == null) {
            FeedStore.save(Feed.Recommended, recommended.items, AppSettings.region, recommendedSource.orEmpty(), owner)
        }
    }

    /** Finds the saved list again. New videos load only without one: never just by opening the tab. */
    fun ensureRecommended() {
        val key = recommendedKeyNow()
        if (recommendedKey == key || !recommendedAllowed) return
        // A list saved before your topics changed doesn't match them any more.
        val saved = FeedStore.load(Feed.Recommended, AppSettings.region)
            ?.takeIf { AppSettings.userTopics.isEmpty() || it.note.startsWith("Based on your topics") }
            ?: return loadRecommended()
        recommendedJob?.cancel()
        recommendedKey = key
        recommended = FeedState(items = saved.items)
        recommendedSource = saved.note.ifEmpty { null }
        homeToken = null
        trending = null
        resumeHome = com.sourabh.jarvistube.data.Session.isSignedIn
    }

    fun loadRecommended() {
        if (!recommendedAllowed) return
        recommendedJob?.cancel()
        val key = recommendedKeyNow()
        // Same source: keep what is shown while refreshing. New account/region: start clean.
        recommended = if (key == recommendedKey) recommended.copy(loading = true, error = null) else FeedState(loading = true)
        resumeHome = false
        recommendedKey = key
        val startedFor = com.sourabh.jarvistube.data.Session.dataKey
        recommendedJob = viewModelScope.launch {
            val loaded = runCatchingFeed(fallback = recommended) { FeedState(items = firstRecommendedPage()) }
            if (startedFor != com.sourabh.jarvistube.data.Session.dataKey) return@launch // switched meanwhile
            recommended = loaded
            saveRecommended(startedFor)
            recommended.items.take(3).forEach { com.sourabh.jarvistube.data.Repo.prefetch(it.url) }
        }
    }

    /** A page dot was tapped: show that page again from memory. */
    fun showRecommendedPage(i: Int) { recommended = recommended.showPage(i) }
    fun showStudyPage(i: Int) { studyFeed = studyFeed.showPage(i) }

    fun loadMoreRecommended() {
        if (!recommendedAllowed) return
        val cur = recommended
        val token = homeToken
        val session = trending
        if (cur.loading || cur.loadingMore || cur.items.isEmpty()) return
        val startedFor = com.sourabh.jarvistube.data.Session.dataKey
        recommendedJob = viewModelScope.launch {
            recommended = cur.copy(loadingMore = true)
            val loaded = runCatchingFeed(fallback = cur) {
                val next = when {
                    session?.hasMore == true -> session.loadMore()
                    token != null -> homeFeed(token)
                    resumeHome -> homeFeed(null).also { resumeHome = false }
                    else -> emptyList()
                }
                // At the end of YouTube's list, or with nothing new on the page, new searches carry on.
                val more = SeenVideos.unseen(Feed.Recommended, next).ifEmpty { subjectMix() }
                cur.withNewPage((cur.items + more).distinctBy { it.url })
            }
            if (startedFor != com.sourabh.jarvistube.data.Session.dataKey) return@launch // switched meanwhile
            recommended = loaded
            saveRecommended(startedFor)
        }
    }

    /** Signed in: the account's home feed. Signed out, or if that fails: Trending for the region. */
    private suspend fun firstRecommendedPage(): List<VideoItem> {
        // Your topics come first: then everything here is about what you chose to watch.
        if (AppSettings.userTopics.isNotEmpty()) {
            homeToken = null
            trending = null
            val mixed = subjectMix()
            recommendedSource = "Based on your topics: " + AppSettings.userTopics.take(4).joinToString(", ") +
                (if (AppSettings.userTopics.size > 4) " and more" else "")
            return mixed
        }
        if (com.sourabh.jarvistube.data.Session.isSignedIn) {
            try {
                val items = homeFeed(null)
                trending = null
                recommendedSource = "From your YouTube account"
                // YouTube repeats itself: searches on your subjects fill the gap.
                if (items.size >= 12) return items
                return (items + runCatching { subjectMix() }.getOrDefault(emptyList())).distinctBy { it.url }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Expired login, watch history off (empty home feed), network hiccup: fall back to
                // Trending. Never sign out here.
            }
        }
        homeToken = null
        val session = com.sourabh.jarvistube.data.TrendingSession().also { trending = it }
        try {
            val items = SeenVideos.pick(Feed.Recommended, session.loadFirst(), 8)
            recommendedSource = (if (session.isTrending) "Trending in " else "Popular in ") + AppSettings.regionName
            return items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // YouTube removed its Trending page (NewPipe v0.26.5 can't load it): show popular
            // study videos for the region instead of an error.
        }
        trending = null
        val mixed = subjectMix()
        recommendedSource = "Popular study videos in ${AppSettings.regionName}"
        return mixed
    }

    /** One or two pages for five rotating searches, interleaved so no subject dominates. */
    /**
     * Your topics deserve the best videos: real videos (3+ minutes, not live) that many people
     * watched (50k+ views, or 10k+ for a niche topic), most watched first.
     */
    private fun topQuality(list: List<VideoItem>): List<VideoItem> {
        val real = list.filter { !it.isLive && !it.looksShort && (it.durationSec <= 0 || it.durationSec >= 180) }
        val strong = real.filter { it.views >= 50_000 }.ifEmpty { real.filter { it.views >= 10_000 } }.ifEmpty { real }
        return strong.distinctBy { it.url }.sortedByDescending { it.views }
    }

    private suspend fun subjectMix(): List<VideoItem> = coroutineScope {
        val pages = rotatedTerms(5).map { term ->
            async {
                runCatching {
                    val s = SearchSession(term)
                    val first = s.loadFirst()
                    val all = if (s.hasMore) first + s.loadMore() else first
                    topQuality(all)
                }.getOrDefault(emptyList())
            }
        }.awaitAll()
        val mixed = interleave(pages)
        if (mixed.isEmpty()) throw java.io.IOException("No videos could be loaded")
        SeenVideos.pick(Feed.Recommended, mixed, 8)
    }

    /**
     * Unseen videos from the signed-in home feed (FEwhat_to_watch), filtered and shuffled. Follows
     * continuations until there are enough, so what you have seen doesn't leave a short list.
     */
    private suspend fun homeFeed(start: String?): List<VideoItem> {
        var token = start
        var sawVideos = false
        val found = ArrayList<VideoItem>()
        for (i in 0 until 6) {
            val json = if (token == null) com.sourabh.jarvistube.data.InnerTube.browse("FEwhat_to_watch")
            else com.sourabh.jarvistube.data.InnerTube.browse(continuation = token)
            val page = com.sourabh.jarvistube.data.LibraryParser.parse(json)
            // Shorts have their own tab: they never appear in Recommended.
            val videos = page.items.filterIsInstance<com.sourabh.jarvistube.data.LibVideo>().map { it.video }
                .filterNot { it.looksShort }
            if (videos.isNotEmpty()) sawVideos = true
            token = page.next
            found += SeenVideos.unseen(Feed.Recommended, ContentFilter.filter(videos))
            if (found.size >= 20 || token == null) break
        }
        if (start == null && !sawVideos) throw java.io.IOException("Your YouTube home feed is empty")
        homeToken = token
        return found.distinctBy { it.url }.shuffled()
    }

    // ---- Shorts tab: Shorts about the study subjects, loaded the first time the tab opens ----
    var shorts by mutableStateOf(FeedState()); private set
    private var shortsSessions: List<com.sourabh.jarvistube.data.ShortsSearch> = emptyList()
    private var shortsJob: Job? = null

    /** The full-screen Shorts viewer, while it is open. */
    var shortsViewer by mutableStateOf<ShortsViewer?>(null); private set

    fun openShorts(items: () -> List<VideoItem>, video: VideoItem, onMore: () -> Unit) {
        if (!shortsAllowed) return
        playerExpanded = false
        shortsViewer = ShortsViewer(items, items().indexOfFirst { it.url == video.url }.coerceAtLeast(0), onMore)
    }

    /**
     * Watching a Short: the next ones become Shorts like it (same subject, most watched first),
     * put right after it, so the feed follows what you are watching.
     */
    private var relatedJob: kotlinx.coroutines.Job? = null
    private val relatedDone = HashSet<String>()
    fun shortsFollow(current: VideoItem) {
        if (!relatedDone.add(current.url)) return
        relatedJob?.cancel()
        relatedJob = viewModelScope.launch {
            kotlinx.coroutines.delay(2500) // only for a Short you actually watch, not one you swipe past
            val items = shorts.items
            val at = items.indexOfFirst { it.url == current.url }
            if (at < 0) return@launch
            if (com.sourabh.jarvistube.data.ShortsChannels.chosen.isNotEmpty()) {
                // Your channels only: their Shorts about the same thing move up to play next.
                val ahead = items.drop(at + 1)
                val like = com.sourabh.jarvistube.data.ShortsChannels.relatedIn(current, ahead)
                if (like.isEmpty()) return@launch
                shorts = shorts.copy(items = items.take(at + 1) + like + ahead.filter { it !in like })
            } else {
                val related = com.sourabh.jarvistube.data.ShortsChannels.relatedTo(current)
                val fresh = SeenVideos.unseen(Feed.Shorts, related).filter { v -> items.none { it.url == v.url } }
                if (fresh.isEmpty()) return@launch
                shorts = shorts.copy(items = items.take(at + 1) + fresh + items.drop(at + 1))
            }
        }
    }

    fun closeShorts() {
        if (shortsViewer == null) return
        shortsViewer = null
        Graph.player.stop()
    }

    /** The same checks as play(), without opening the normal player. */
    fun playShort(video: VideoItem) {
        val reason = ContentFilter.blockReason(null, video.channel, video.title, video.url) ?: Graph.study.blockReason(video)
        if (reason != null) Toast.makeText(getApplication(), reason, Toast.LENGTH_LONG).show()
        else {
            SeenVideos.mark(Feed.Shorts, listOf(video.url))
            // A Short is a video: out of music mode (or it would play without picture and
            // land in the Music tab's Recently played).
            Graph.player.leaveMusic()
            Graph.player.play(video)
        }
    }

    /** Like Recommended: never during a study session, multi-day lock, schedule or video lock. */
    val shortsAllowed: Boolean get() = !Graph.study.active && !Graph.study.lockActive

    /** Signed in, Shorts come from the YouTube account (see AccountShorts); otherwise from topics. */
    private var accountShorts: com.sourabh.jarvistube.data.AccountShorts? = null
    /** The account had nothing new: topic searches carry on until the next refresh. */
    private var accountShortsDone = false

    /** The saved list belongs to where it came from: this account, or topics for the region. */
    private fun shortsTag() = when {
        // Your Shorts channels: the saved feed belongs to exactly this set of channels.
        com.sourabh.jarvistube.data.ShortsChannels.chosen.isNotEmpty() ->
            "channels:" + com.sourabh.jarvistube.data.ShortsChannels.chosen.map { it.url }.sorted().joinToString(",").hashCode()
        AppSettings.effectiveShortsTopics.isNotEmpty() ->
            "topics:" + AppSettings.effectiveShortsTopics.joinToString(",").lowercase().hashCode() + ":" + AppSettings.region
        com.sourabh.jarvistube.data.Session.isSignedIn -> "account:" + com.sourabh.jarvistube.data.Session.dataKey
        else -> AppSettings.region
    }

    /** Shorts come from the account only when no Shorts topics are picked. */
    private val shortsFromAccount: Boolean
        get() = AppSettings.effectiveShortsTopics.isEmpty() && com.sourabh.jarvistube.data.Session.isSignedIn

    /** "Your topics Shorts" changed: the Shorts tab starts again from them. */
    fun shortsTopicsChanged() {
        shortsJob?.cancel()
        shortsSessions = emptyList()
        accountShorts = null
        shorts = FeedState()
        if (shortsAllowed) loadShorts()
    }

    private fun saveShorts() {
        if (shorts.error == null) FeedStore.save(Feed.Shorts, shorts.items, shortsTag())
    }

    /** Readies the first Shorts, so tapping one starts at once instead of after 2-3 seconds. */
    private fun prepareFirstShorts() {
        shorts.items.take(3).forEach { com.sourabh.jarvistube.data.Repo.prefetchShort(it.url) }
    }

    fun ensureShorts() {
        if (shortsSessions.isNotEmpty() || shorts.items.isNotEmpty() || shorts.loading) return
        // New Shorts load only without a saved list: never just by opening the tab.
        val saved = FeedStore.load(Feed.Shorts, shortsTag())?.items?.let(ContentFilter::filter).orEmpty()
        if (saved.isEmpty()) return loadShorts()
        shorts = FeedState(items = saved)
        prepareFirstShorts()
    }

    /** Shorts searches: "Your topics Shorts" if picked, else Your topics, else the study pool. */
    private fun newShortsSessions() = rotatedTerms(5, AppSettings.effectiveShortsTopics.ifEmpty { AppSettings.userTopics.toList() }).map {
        // Topic Shorts: by relevance or most viewed, never "newest" (fresh uploads are hit and miss).
        com.sourabh.jarvistube.data.ShortsSearch(it, listOf(
            com.sourabh.jarvistube.data.ShortsSearch.SORTS[0],
            com.sourabh.jarvistube.data.ShortsSearch.SORTS[3],
            com.sourabh.jarvistube.data.ShortsSearch.SORTS[3]
        ).random())
    }

    /** Pages of one search, read until a few unseen Shorts turn up. */
    private suspend fun freshShorts(s: com.sourabh.jarvistube.data.ShortsSearch): List<VideoItem> {
        val got = ArrayList<VideoItem>()
        repeat(3) { if (s.hasMore && SeenVideos.unseen(Feed.Shorts, got).size < 8) got += s.load() }
        return premiumShorts(got)
    }

    /**
     * Reels-level Shorts for your topics: proven ones first. 200k+ views where there are enough,
     * else 50k+, most watched first; ones without a view count go last.
     */
    private fun premiumShorts(list: List<VideoItem>): List<VideoItem> {
        val all = list.distinctBy { it.url }
        val top = all.filter { it.views >= 200_000 }
        val good = if (top.size >= 4) top else all.filter { it.views >= 50_000 }.ifEmpty { all }
        return good.sortedByDescending { it.views }
    }

    /** What Pull to refresh runs. Signed in: the account's Shorts; if that fails, topic searches. */
    fun loadShorts() {
        if (!shortsAllowed) return
        shortsJob?.cancel()
        accountShortsDone = false
        // Channels chosen for Shorts: only theirs (and similar channels').
        if (com.sourabh.jarvistube.data.ShortsChannels.chosen.isNotEmpty()) {
            accountShorts = null
            shortsJob = viewModelScope.launch {
                shorts = shorts.copy(loading = true, error = null)
                com.sourabh.jarvistube.data.ShortsChannels.restart()
                val got = runCatching { com.sourabh.jarvistube.data.ShortsChannels.next() }.getOrDefault(emptyList())
                // Already mixed (your channels taking turns, unseen first): keep it as it is.
                val fresh = got
                shorts = if (fresh.isEmpty()) FeedState(error = "No Shorts from your channels right now. Pull down to try again.")
                    else FeedState(items = fresh)
                if (fresh.isNotEmpty()) { saveShorts(); prepareFirstShorts() }
            }
            return
        }
        if (shortsFromAccount) {
            val src = com.sourabh.jarvistube.data.AccountShorts().also { accountShorts = it }
            shortsJob = viewModelScope.launch {
                shorts = shorts.copy(loading = true, error = null)
                val got = try {
                    src.next()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyList()
                }
                val fresh = SeenVideos.pick(Feed.Shorts, got, 8)
                if (fresh.isNotEmpty()) {
                    shorts = FeedState(items = fresh)
                    saveShorts()
                    prepareFirstShorts()
                } else {
                    accountShorts = null
                    accountShortsDone = true
                    loadTopicShorts()
                }
            }
            return
        }
        accountShorts = null
        loadTopicShorts()
    }

    /** Shorts from searches on your topics (signed out, or when the account gives none). */
    private fun loadTopicShorts() {
        val sessions = newShortsSessions()
        shortsSessions = sessions
        shortsJob = viewModelScope.launch {
            shorts = shorts.copy(loading = true, error = null)
            val arrived = ArrayList<List<VideoItem>>()
            // Every search shows as soon as it answers, instead of waiting for the slowest.
            sessions.map { s ->
                async {
                    val page = try {
                        freshShorts(s)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList()
                    }
                    arrived += page
                    val fresh = SeenVideos.unseen(Feed.Shorts, interleave(arrived))
                    if (fresh.isNotEmpty()) {
                        val first = shorts.items.isEmpty() || arrived.size == 1
                        shorts = FeedState(items = fresh, loading = arrived.size < sessions.size)
                        if (first) {
                            prepareFirstShorts()
                        }
                    }
                }
            }.awaitAll()
            val fresh = SeenVideos.pick(Feed.Shorts, interleave(arrived), 8)
            shorts = if (fresh.isEmpty()) shorts.copy(loading = false) else FeedState(items = fresh)
            if (fresh.isNotEmpty()) saveShorts()
            prepareFirstShorts()
        }
    }

    fun loadMoreShorts() {
        val cur = shorts
        if (!shortsAllowed || cur.loading || cur.loadingMore || cur.items.isEmpty()) return
        if (com.sourabh.jarvistube.data.ShortsChannels.chosen.isNotEmpty()) {
            shortsJob = viewModelScope.launch {
                shorts = cur.copy(loadingMore = true)
                val more = runCatching { com.sourabh.jarvistube.data.ShortsChannels.next() }.getOrDefault(emptyList())
                    .filter { v -> cur.items.none { it.url == v.url } }
                shorts = cur.copy(items = cur.items + more, loadingMore = false)
                saveShorts()
            }
            return
        }
        // Signed in: more of the account's own Shorts feed while it lasts.
        val acct = accountShorts
            ?: if (shortsFromAccount && !accountShortsDone) com.sourabh.jarvistube.data.AccountShorts().also { accountShorts = it } else null
        if (acct != null && acct.hasMore) {
            shortsJob = viewModelScope.launch {
                shorts = cur.copy(loadingMore = true)
                val more = runCatching { acct.next() }.getOrDefault(emptyList())
                    .let { SeenVideos.unseen(Feed.Shorts, it) }.filterNot { it in cur.items }
                shorts = cur.copy(items = (cur.items + more).distinctBy { it.url }, loadingMore = false)
                if (more.isEmpty() || !acct.hasMore) { accountShorts = null; accountShortsDone = true }
                saveShorts()
            }
            return
        }
        // Searches that have run out are replaced by new ones, so the list never ends.
        val sessions = shortsSessions.filter { it.hasMore }.ifEmpty { newShortsSessions().also { shortsSessions = it } }
        shortsJob = viewModelScope.launch {
            shorts = cur.copy(loadingMore = true)
            shorts = runCatchingFeed(fallback = cur) {
                var pages = sessions.map { s -> async { runCatching { freshShorts(s) }.getOrDefault(emptyList()) } }.awaitAll()
                var more = SeenVideos.unseen(Feed.Shorts, interleave(pages)).filterNot { it in cur.items }
                if (more.isEmpty()) {
                    val again = newShortsSessions().also { shortsSessions = it }
                    pages = again.map { s -> async { runCatching { freshShorts(s) }.getOrDefault(emptyList()) } }.awaitAll()
                    more = SeenVideos.unseen(Feed.Shorts, interleave(pages))
                }
                cur.copy(items = (cur.items + more).distinctBy { it.url }, loadingMore = false)
            }
            saveShorts()
        }
    }

    // ---- Search suggestions (the autocomplete list under the search box) ----
    /** The best few videos for what you are typing, shown under the suggestions. */
    var quickVideos by mutableStateOf<List<VideoItem>>(emptyList()); private set
    private var quickJob: Job? = null

    fun updateSuggestions(text: String) {
        suggestJob?.cancel()
        quickJob?.cancel()
        if (text.isBlank() || ContentFilter.isSuggestiveOrBlocked(text)) {
            suggestions.clear()
            quickVideos = emptyList()
            return
        }
        suggestJob = viewModelScope.launch {
            delay(120)
            val list = withContext(Dispatchers.IO) {
                runCatching {
                    org.schabi.newpipe.extractor.ServiceList.YouTube.suggestionExtractor.suggestionList(text)
                }.getOrDefault(emptyList())
            }
            suggestions.clear()
            suggestions.addAll(list.filterNot { ContentFilter.isSuggestiveOrBlocked(it) }.distinct().take(10))
        }
        // Once you pause typing: the top videos, so one tap plays the right one.
        val suggesting = suggestJob
        if (text.trim().length >= 3) quickJob = viewModelScope.launch {
            delay(550)
            suggesting?.join() // this text's suggestions first, so the top one is for what you typed
            // For a half-typed word ("how to lea") the top suggestion says what you mean.
            val best = suggestions.firstOrNull()?.takeIf { it.startsWith(text.trim(), ignoreCase = true) } ?: text.trim()
            val found = runCatching {
                com.sourabh.jarvistube.data.SearchSession(best, asApp = true).loadFirst()
            }.getOrDefault(emptyList())
            if (query.trim() == text.trim()) quickVideos = found.filter { !it.isShort }.take(3)
        }
    }

    /** Past searches that match what you are typing (newest first). */
    fun matchingRecents(text: String): List<String> {
        val t = text.trim().lowercase()
        if (t.isEmpty()) return emptyList()
        return recents.filter { it.lowercase() != t && (it.lowercase().startsWith(t) || it.lowercase().contains(" $t")) }.take(3)
    }

    /** The search box takes focus (and the keyboard) once, when you open search, never again by itself. */
    var searchWantsFocus by mutableStateOf(false)

    fun openSearch() {
        if (Graph.study.lockActive) return
        clearSearch()
        searchOpen = true
        searchWantsFocus = true
    }

    fun closeSearch() {
        searchOpen = false
        suggestions.clear()
    }

    // ---- Search ----
    fun submitSearch(q: String = query) {
        val rawText = q.trim()
        if (rawText.isEmpty()) return
        val text = ContentFilter.sanitizeQuery(rawText)
        query = rawText
        submittedQuery = rawText
        recents.remove(rawText)
        recents.add(0, rawText)
        while (recents.size > 30) recents.removeAt(recents.lastIndex)
        prefs.edit().putString(recentsKey, recents.joinToString("\n")).apply()

        searchJob?.cancel()
        searchShowsShorts = false
        val session = SearchSession(text, asApp = true).also { searchSession = it }
        val shortsSession = com.sourabh.jarvistube.data.ShortsSearch(text).also { shortsSearch = it }
        shortsSearchJob?.cancel()
        shortsSearchJob = viewModelScope.launch {
            shortsResults = FeedState(loading = true)
            shortsResults = runCatchingFeed { FeedState(items = shortsSession.load().distinctBy { it.url }) }
        }
        searchJob = viewModelScope.launch {
            results = FeedState(loading = true)
            searchChannel = null
            searchCorrected = null
            results = runCatchingFeed { FeedState(items = session.loadFirst().distinctBy { it.url }) }
            searchChannel = session.topChannel
            searchCorrected = session.correctedTo
            results.items.take(4).forEach { com.sourabh.jarvistube.data.Repo.prefetch(it.url) }
        }
    }

    /** The channel your search names, and YouTube's spelling correction, shown above the results. */
    var searchChannel by mutableStateOf<com.sourabh.jarvistube.data.ChannelResult?>(null); private set
    var searchCorrected by mutableStateOf<String?>(null); private set

    fun loadMoreSearch() {
        val session = searchSession ?: return
        val cur = results
        if (cur.loading || cur.loadingMore || !session.hasMore || cur.items.isEmpty()) return
        searchJob = viewModelScope.launch {
            results = cur.copy(loadingMore = true)
            results = runCatchingFeed(fallback = cur) {
                cur.copy(items = (cur.items + session.loadMore()).distinctBy { it.url }, loadingMore = false)
            }
        }
    }

    fun loadMoreSearchShorts() {
        val session = shortsSearch ?: return
        val cur = shortsResults
        if (cur.loading || cur.loadingMore || !session.hasMore || cur.items.isEmpty()) return
        shortsSearchJob = viewModelScope.launch {
            shortsResults = cur.copy(loadingMore = true)
            shortsResults = runCatchingFeed(fallback = cur) {
                cur.copy(items = (cur.items + session.load()).distinctBy { it.url }, loadingMore = false)
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        query = ""
        shortsSearchJob?.cancel()
        shortsResults = FeedState()
        submittedQuery = null
        results = FeedState()
    }

    fun clearRecents() {
        recents.clear()
        prefs.edit().remove(recentsKey).apply()
    }

    fun removeRecent(text: String) {
        recents.remove(text)
        prefs.edit().putString(recentsKey, recents.joinToString("\n")).apply()
    }

    private suspend fun runCatchingFeed(fallback: FeedState = FeedState(), block: suspend () -> FeedState): FeedState =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fallback.copy(loading = false, loadingMore = false, error = e.message ?: e.javaClass.simpleName)
        }
}

/** What the Shorts viewer is showing: a live list, where to start, and how to load more. */
class ShortsViewer(val items: () -> List<VideoItem>, val start: Int, val onMore: () -> Unit)

sealed interface Page {
    data class Channel(val url: String, val name: String) : Page
    data class Playlist(val url: String, val title: String) : Page
    data object StudyChannels : Page
}
