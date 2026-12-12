package com.sourabh.jarvistube.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sourabh.jarvistube.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** A shelf from YouTube Music's home for your account ("Quick picks", "Mixed for you" …). */
data class MusicShelf(val title: String, val cards: List<MusicCard>)

/** One item on a shelf: a song (plays at once) or a mix/playlist/album (opens its songs). */
data class MusicCard(
    val title: String,
    val subtitle: String,
    val art: String?,
    val videoId: String? = null,
    val playlistId: String? = null,
    val albumId: String? = null
) {
    val isSong: Boolean get() = videoId != null && playlistId == null
    fun asSong(): VideoItem = VideoItem(
        url = "https://www.youtube.com/watch?v=$videoId", title = title,
        channel = subtitle.substringBefore(" • "), thumb = art, durationSec = 0,
        views = -1, uploaded = null, isLive = false
    )
}

/** An artist's page on YouTube Music: top songs, albums and singles. */
data class ArtistPage(
    val name: String,
    val art: String?,
    val songs: List<VideoItem>,
    val albums: List<MusicCard>,
    val singles: List<MusicCard>
)


/** A mix made from what you play in this app, opened like a playlist. */
data class LocalMix(val title: String, val subtitle: String, val art: String?, val load: suspend () -> List<VideoItem>)

/**
 * "Made for you" in the Music tab, from what you listen to:
 *  - in this app: play counts per song and artist (kept on the phone), turned into mixes of your
 *    top artists, "On repeat" and radios of songs you play most;
 *  - on your YouTube account: YouTube Music's own home for you (Quick picks, Mixed for you …),
 *    which already knows what you listen to on YouTube and YouTube Music.
 * Only the Music tab uses this; nothing else in the app changes.
 */
object MusicForYou {
    private lateinit var prefs: SharedPreferences
    private const val MUSIC = "https://music.youtube.com"
    private const val CLIENT_VERSION = "1.20250101.01.00"

    /** Plays per song (url → count and the song), newest last played first. */
    private val plays = LinkedHashMap<String, Pair<Int, VideoItem>>()

    /** Every play with its time and length, for "Your year in music". */
    private class Play(val url: String, val at: Long, val sec: Long)
    private val log = ArrayList<Play>()

    /**
     * Your YouTube Music Recaps (the year's and each season's playlists made for you). YouTube
     * shows them only now and then; they are kept on the phone for each account, so the Recap
     * section in the Music tab is always there.
     */
    var recaps by mutableStateOf<List<MusicCard>>(emptyList()); private set
    private var recapsFor: String? = null

    private fun recapKey(who: String) = "recaps:$who"

    private fun showRecapsOf(who: String) {
        if (recapsFor == who || !::prefs.isInitialized) return
        recapsFor = who
        recaps = runCatching {
            val a = JSONArray(prefs.getString(recapKey(who), "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                MusicCard(
                    o.getString("t"), o.optString("s"), o.optString("a").ifEmpty { null },
                    o.optString("v").ifEmpty { null }, o.optString("p").ifEmpty { null }, o.optString("al").ifEmpty { null }
                )
            }
        }.getOrDefault(emptyList())
    }

    /** New Recaps first; older ones stay (a season's Recap is still yours when YouTube stops showing it). */
    private fun keepRecaps(who: String, found: List<MusicCard>) {
        if (found.isEmpty() || !::prefs.isInitialized) return
        val merged = (found + recaps).distinctBy { it.playlistId ?: it.albumId ?: it.title }.take(12)
        recaps = merged
        val a = JSONArray()
        merged.forEach { c ->
            a.put(JSONObject().put("t", c.title).put("s", c.subtitle).put("a", c.art ?: "")
                .put("v", c.videoId ?: "").put("p", c.playlistId ?: "").put("al", c.albumId ?: ""))
        }
        prefs.edit().putString(recapKey(who), a.toString()).apply()
    }

    /**
     * Your Recaps straight from your account, for when the Music home doesn't show them: YouTube
     * Music's Recap page, else the Recap playlists in your library.
     */
    private suspend fun fetchRecaps(): List<MusicCard> {
        // The Recaps shelf sits further down YouTube Music's home: its "load more" pages.
        var json = post("browse", JSONObject().put("browseId", "FEmusic_home"), signedIn = true)
        repeat(5) {
            shelvesOf(json).filter { it.title.contains("recap", ignoreCase = true) }.flatMap { it.cards }
                .takeIf { it.isNotEmpty() }?.let { return it }
            var token: String? = null
            forEach(json, "nextContinuationData") { if (token == null) token = it.optString("continuation").ifEmpty { null } }
            json = post("browse", JSONObject().put("continuation", token ?: return emptyList()), signedIn = true)
        }
        return emptyList()
    }

    /** Account shelves, loaded once per app run (and on refresh). */
    var shelves by mutableStateOf<List<MusicShelf>>(emptyList()); private set
    var shelvesLoading by mutableStateOf(false); private set
    private var shelvesFor: String? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("music_plays", Context.MODE_PRIVATE)
        runCatching {
            val arr = JSONArray(prefs.getString("plays", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val v = VideoItem(
                    url = o.getString("url"), title = o.getString("title"), channel = o.optString("artist"),
                    thumb = o.optString("art").ifEmpty { null }, durationSec = o.optLong("dur"),
                    views = -1, uploaded = null, isLive = false
                )
                plays[v.url] = o.optInt("n", 1) to v
            }
        }
        runCatching {
            val arr = JSONArray(prefs.getString("log", "[]"))
            for (i in 0 until arr.length()) {
                val a = arr.optJSONArray(i) ?: continue
                log += Play(a.optString(0), a.optLong(1), a.optLong(2))
            }
        }
        // Plays counted before the log existed count as this year's.
        if (log.isEmpty() && plays.isNotEmpty()) {
            val now = System.currentTimeMillis()
            plays.values.forEach { (n, v) -> repeat(n) { log += Play(v.url, now, v.durationSec) } }
            saveLog()
        }
    }

    /** Every song played in the Music tab (kept out of History). */
    fun playedUrls(): Set<String> = plays.keys.toSet() + log.map { it.url }

    /** First run: what you already played (Recently played) starts your counts. */
    fun seedIfEmpty(recent: List<VideoItem>) {
        if (plays.isEmpty()) recent.asReversed().forEach(::played)
    }

    /** A song started in the Music tab: counted towards your taste. */
    fun played(song: VideoItem) {
        if (!::prefs.isInitialized) return
        val before = plays.remove(song.url)
        plays[song.url] = ((before?.first ?: 0) + 1) to song
        log += Play(song.url, System.currentTimeMillis(), song.durationSec)
        while (log.size > 5000) log.removeAt(0)
        saveLog()
        while (plays.size > 300) plays.remove(plays.keys.first())
        val arr = JSONArray()
        plays.values.forEach { (n, v) ->
            arr.put(JSONObject().put("url", v.url).put("title", v.title).put("artist", v.channel)
                .put("art", v.thumb.orEmpty()).put("dur", v.durationSec).put("n", n))
        }
        prefs.edit().putString("plays", arr.toString()).apply()
    }

    private fun saveLog() {
        val arr = JSONArray()
        log.forEach { arr.put(JSONArray().put(it.url).put(it.at).put(it.sec)) }
        prefs.edit().putString("log", arr.toString()).apply()
    }


    private fun mainArtist(v: VideoItem) = v.channel.split(",", "&", " x ", " feat", " ft.").first().trim()

    /** Mixes from what you played here: your top artists, On repeat, and a radio of your latest song. */
    /** Each mix's songs, loaded once per visit (see [prefetchMixes]): opening a mix is instant. */
    private val mixSongs = HashMap<String, kotlinx.coroutines.Deferred<List<VideoItem>>>()
    private val mixScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    private fun memo(key: String, block: suspend () -> List<VideoItem>): suspend () -> List<VideoItem> = {
        val d = synchronized(mixSongs) { mixSongs.getOrPut(key) { mixScope.async { block() } } }
        try { d.await() } catch (e: Exception) {
            synchronized(mixSongs) { if (mixSongs[key] === d) mixSongs.remove(key) } // a failed load is tried again
            throw e
        }
    }

    /** Starts loading the first mixes in the background, so they open at once when tapped. */
    fun prefetchMixes(mixes: List<LocalMix>) {
        mixes.take(4).forEach { m -> mixScope.launch { runCatching { m.load() } } }
    }

    fun localMixes(seed: Long = System.currentTimeMillis()): List<LocalMix> {
        if (plays.isEmpty()) return emptyList()
        synchronized(mixSongs) { mixSongs.keys.removeAll { !it.startsWith("$seed:") } }
        // A new seed every time the tab opens: other artists, another song to start from, new order.
        val rnd = kotlin.random.Random(seed)
        val songs = plays.values.toList().asReversed() // most recent first
        val played = plays.keys.toSet()
        /** Songs you haven't played come first, shuffled for this visit. */
        fun fresh(l: List<VideoItem>) = l.distinctBy { it.url }.partition { it.url !in played }.let { (new, old) -> new.shuffled(rnd) + old.shuffled(rnd) }
        val out = ArrayList<LocalMix>()
        // Artists by how often you play them (recent breaks ties).
        val byArtist = songs.groupBy { mainArtist(it.second) }.filterKeys { it.isNotBlank() }
            .mapValues { (_, list) -> list.sumOf { it.first } }
            .entries.sortedByDescending { it.value }.map { it.key }
        // Three of your top six artists, a different three most visits.
        byArtist.take(6).shuffled(rnd).take(3).forEachIndexed { i, artist ->
            val top = songs.filter { mainArtist(it.second) == artist }.maxByOrNull { it.first }!!.second
            val others = byArtist.filter { it != artist }.take(2)
            out += LocalMix(
                "Daily Mix ${i + 1}",
                (listOf(artist) + others).joinToString(", ") + " and more",
                top.thumb,
                memo("$seed:mix:$artist") {
                    // The artist's radio (songs like theirs) mixed with more of their own songs,
                    // both asked for at the same time.
                    kotlinx.coroutines.coroutineScope {
                        val radio = async { runCatching { radio(top) }.getOrDefault(emptyList()) }
                        val own = async { runCatching { Music.songs("$artist songs") }.getOrDefault(emptyList()) }
                        fresh(interleave(radio.await(), own.await())).take(50)
                    }
                }
            )
        }
        val repeat = songs.filter { it.first >= 2 }.sortedByDescending { it.first }.map { it.second }
        if (repeat.size >= 3) out += LocalMix("On repeat", "Songs you play again and again", repeat.first().thumb) { repeat }
        // "Because you listened to …": one of your last 15 songs, a different one each visit.
        songs.take(15).randomOrNull(rnd)?.second?.let { last ->
            out += LocalMix("Because you listened to ${last.title.substringBefore(" (")}", "Songs like it", last.thumb, memo("$seed:because:${last.url}") {
                fresh(radio(last))
            })
        }
        // Fresh finds: radios of two of your songs, only songs you have never played here.
        val seeds = songs.take(30).shuffled(rnd).take(2).map { it.second }
        if (seeds.isNotEmpty()) out += LocalMix("Fresh finds", "New songs picked for you today", seeds.first().thumb, memo("$seed:fresh:" + seeds.joinToString { it.url }) {
            val all = kotlinx.coroutines.coroutineScope {
                seeds.map { s -> async { runCatching { radio(s) }.getOrDefault(emptyList()) } }.flatMap { it.await() }
            }
            all.distinctBy { it.url }.filter { it.url !in played }.shuffled(rnd).take(40)
        })
        return out
    }

    private fun interleave(a: List<VideoItem>, b: List<VideoItem>): List<VideoItem> {
        val out = ArrayList<VideoItem>()
        for (i in 0 until maxOf(a.size, b.size)) {
            a.getOrNull(i)?.let(out::add)
            b.getOrNull(i)?.let(out::add)
        }
        return out
    }

    /**
     * How loud YouTube measured this song, in dB against its normal level (positive = louder).
     * Used by "Even volume"; null if it isn't known.
     */
    suspend fun loudnessDb(videoId: String): Double? = withContext(Dispatchers.IO) {
        runCatching {
            // YouTube's iOS client still returns the song's measured loudness without sign-in.
            val body = JSONObject().put("videoId", videoId).put(
                "context", JSONObject().put("client", JSONObject().put("clientName", "IOS").put("clientVersion", "20.03.02").put("hl", "en"))
            )
            val req = Request.Builder().url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2_1 like Mac OS X;)")
                .build()
            val json = Graph.http.newCall(req).execute().use { JSONObject(it.body?.string() ?: return@runCatching null) }
            val cfg = json.optJSONObject("playerConfig")?.optJSONObject("audioConfig") ?: return@runCatching null
            val track = cfg.optDouble("trackAbsoluteLoudnessLkfs", cfg.optDouble("perceptualLoudnessDb", Double.NaN))
            val target = cfg.optDouble("loudnessTargetLkfs", -14.0)
            when {
                !track.isNaN() -> track - target
                else -> cfg.optDouble("loudnessDb", Double.NaN).takeIf { !it.isNaN() }
            }
        }.getOrNull()
    }

    // ---- Search: songs (best match first), artists, albums, playlists ----

    /** Songs for what you typed, the ones naming your words (title and artist) first. */
    suspend fun searchSongs(query: String): List<VideoItem> {
        val words = query.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
        val found = Music.songs(query)
        val phrase = query.lowercase().filter { it.isLetterOrDigit() }
        return found.withIndex().sortedWith(compareBy({ -score(it.value, words, phrase) }, { it.index })).map { it.value }
    }

    /** Every word found counts; the whole query in the title counts more, and most at its start. */
    private fun score(v: VideoItem, words: List<String>, phrase: String): Int {
        val t = (v.title + " " + v.channel).lowercase()
        val title = v.title.lowercase().filter { it.isLetterOrDigit() }
        return words.count { t.contains(it) } * 2 +
            (if (phrase.length >= 3 && title.contains(phrase)) 3 else 0) +
            (if (phrase.length >= 3 && title.startsWith(phrase)) 2 else 0)
    }

    suspend fun searchArtists(query: String): List<MusicCard> = searchItems(query, "music_artists") { item ->
        (item as? org.schabi.newpipe.extractor.channel.ChannelInfoItem)?.let {
            MusicCard(it.name, "Artist", Music.art(it.thumbnails.maxByOrNull { t -> t.width }?.url))
        }
    }

    suspend fun searchAlbums(query: String): List<MusicCard> = searchItems(query, "music_albums", ::listCard)
    suspend fun searchPlaylists(query: String): List<MusicCard> = searchItems(query, "music_playlists", ::listCard)

    private fun listCard(item: org.schabi.newpipe.extractor.InfoItem): MusicCard? {
        val p = item as? org.schabi.newpipe.extractor.playlist.PlaylistInfoItem ?: return null
        val id = p.url.substringAfter("list=", "").substringBefore("&").ifEmpty { return null }
        return MusicCard(
            p.name, listOfNotNull(p.uploaderName?.removeSuffix(" - Topic")?.ifBlank { null }, if (p.streamCount > 0) "${p.streamCount} songs" else null).joinToString(" • "),
            Music.art(p.thumbnails.maxByOrNull { it.width }?.url), playlistId = id
        )
    }

    private suspend fun searchItems(
        query: String, filter: String, map: (org.schabi.newpipe.extractor.InfoItem) -> MusicCard?
    ): List<MusicCard> = withContext(Dispatchers.IO) {
        val ex = org.schabi.newpipe.extractor.ServiceList.YouTube.getSearchExtractor(query, listOf(filter), "")
        ex.fetchPage()
        ex.initialPage.items.mapNotNull(map)
    }

    /** "Song radio": YouTube Music's endless list of songs like [song]. */
    suspend fun radio(song: VideoItem): List<VideoItem> {
        val id = SponsorBlock.videoId(song.url) ?: return emptyList()
        return queue(id, "RDAMVM$id").filter { it.url != song.url }
    }

    /** The songs of a mix, playlist or radio (YouTube Music's "Up next" for it). */
    suspend fun queue(videoId: String?, playlistId: String?): List<VideoItem> {
        val body = JSONObject().put("isAudioOnly", true).put("enablePersistentPlaylistPanel", true)
            .put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL")
        videoId?.let { body.put("videoId", it) }
        playlistId?.let { body.put("playlistId", it) }
        val json = post("next", body)
        val out = ArrayList<VideoItem>()
        forEach(json, "playlistPanelVideoRenderer") { r ->
            val id = r.optString("videoId").ifEmpty { return@forEach }
            val title = runs(r.optJSONObject("title")).ifEmpty { return@forEach }
            out += VideoItem(
                url = "https://www.youtube.com/watch?v=$id",
                title = title,
                channel = r.optJSONObject("longBylineText")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty(),
                thumb = Music.art(lastThumb(r.optJSONObject("thumbnail"))),
                durationSec = clockSeconds(runs(r.optJSONObject("lengthText"))),
                views = -1, uploaded = null, isLive = false
            )
        }
        return onceEach(out).filterNot(ContentFilter::hides)
    }

    /** An album's songs: its playlist, then the queue. */
    suspend fun album(albumId: String, artist: String = "", art: String? = null): List<VideoItem> {
        val json = post("browse", JSONObject().put("browseId", albumId))
        // The album's own track list (its first shelf), not the "More by" and other sections.
        val tracks = ArrayList<VideoItem>()
        var shelfDone = false
        forEach(json, "musicShelfRenderer") { shelf ->
            if (shelfDone) return@forEach
            shelfDone = true
            val items = shelf.optJSONArray("contents") ?: return@forEach
            for (i in 0 until items.length()) {
                val r = items.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer") ?: continue
                val cols = r.optJSONArray("flexColumns") ?: continue
                fun col(k: Int) = runs(cols.optJSONObject(k)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text"))
                val id = r.optJSONObject("playlistItemData")?.optString("videoId")?.ifEmpty { null } ?: continue
                val title = col(0).ifEmpty { continue }
                val length = runs(r.optJSONArray("fixedColumns")?.optJSONObject(0)
                    ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")?.optJSONObject("text"))
                tracks += VideoItem(
                    url = "https://www.youtube.com/watch?v=$id", title = title,
                    channel = col(1).ifEmpty { artist },
                    thumb = Music.art(lastThumb(r.optJSONObject("thumbnail"))) ?: art,
                    durationSec = clockSeconds(length), views = -1, uploaded = null, isLive = false
                )
            }
        }
        if (tracks.isNotEmpty()) return tracks.filterNot(ContentFilter::hides)
        // Otherwise the album's playlist (its ids start with OLAK5uy).
        var pid: String? = null
        forEach(json, "watchPlaylistEndpoint") { w ->
            w.optString("playlistId").takeIf { it.startsWith("OLAK5uy") && pid == null }?.let { pid = it }
        }
        return pid?.let { queue(null, it) }.orEmpty()
    }

    /** YouTube Music's home for the signed-in account (once per run; [force] to refresh). */
    suspend fun loadShelves(force: Boolean = false) {
        val who = if (Session.isSignedIn) Session.dataKey else null
        if (who == null) { shelves = emptyList(); shelvesFor = null; recaps = emptyList(); recapsFor = null; return }
        showRecapsOf(who)
        if (!force && shelvesFor == who && shelves.isNotEmpty()) return
        if (shelvesFor != who) shelves = emptyList() // another account's shelves never show
        shelvesLoading = true
        try {
            // A weak network drops one try now and then: up to three, and what was showing stays
            // until a new load really has shelves.
            for (attempt in 0 until 3) {
                val got = runCatching { homeShelves() }.getOrNull()
                if (!got.isNullOrEmpty()) {
                    shelves = got.filterNot { it.title.contains("recap", ignoreCase = true) }
                    shelvesFor = who
                    val onHome = got.filter { it.title.contains("recap", ignoreCase = true) }.flatMap { it.cards }
                    keepRecaps(who, onHome.ifEmpty { if (recaps.isEmpty()) runCatching { fetchRecaps() }.getOrDefault(emptyList()) else emptyList() })
                    return
                }
                if (Session.dataKey != who) return
                kotlinx.coroutines.delay(1500L * (attempt + 1))
            }
        } finally {
            shelvesLoading = false
        }
    }

    private suspend fun homeShelves(): List<MusicShelf> =
        shelvesOf(post("browse", JSONObject().put("browseId", "FEmusic_home"), signedIn = true))

    /** The shelves (title and cards) in one page of YouTube Music's home. */
    private fun shelvesOf(json: JSONObject): List<MusicShelf> {
        val out = ArrayList<MusicShelf>()
        forEach(json, "musicCarouselShelfRenderer") { shelf ->
            val title = runs(
                shelf.optJSONObject("header")?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")?.optJSONObject("title")
            ).ifEmpty { return@forEach }
            // No trending sections in the Music tab, ever.
            if (title.contains("trending", ignoreCase = true)) return@forEach
            val cards = ArrayList<MusicCard>()
            val items = shelf.optJSONArray("contents") ?: return@forEach
            for (i in 0 until items.length()) {
                val it = items.optJSONObject(i) ?: continue
                it.optJSONObject("musicResponsiveListItemRenderer")?.let(::songCard)?.let(cards::add)
                it.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRowCard)?.let(cards::add)
            }
            if (cards.isNotEmpty()) out += MusicShelf(title, cards)
        }
        return out
    }

    private fun songCard(r: JSONObject): MusicCard? {
        val cols = r.optJSONArray("flexColumns") ?: return null
        fun col(i: Int) = runs(cols.optJSONObject(i)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text"))
        var id: String? = r.optJSONObject("playlistItemData")?.optString("videoId")?.ifEmpty { null }
        if (id == null) forEach(r, "watchEndpoint") { if (id == null) id = it.optString("videoId").ifEmpty { null } }
        val title = col(0).ifEmpty { return null }
        return MusicCard(title, col(1), Music.art(lastThumb(r.optJSONObject("thumbnail"))), videoId = id ?: return null)
    }

    private fun twoRowCard(r: JSONObject): MusicCard? {
        val title = runs(r.optJSONObject("title")).ifEmpty { return null }
        val subtitle = runs(r.optJSONObject("subtitle"))
        val art = Music.art(lastThumb(r.optJSONObject("thumbnailRenderer")))
        val nav = r.optJSONObject("navigationEndpoint") ?: return null
        nav.optJSONObject("watchEndpoint")?.let { w ->
            return MusicCard(title, subtitle, art, videoId = w.optString("videoId").ifEmpty { null }, playlistId = w.optString("playlistId").ifEmpty { null })
        }
        val browse = nav.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
        return when {
            browse.startsWith("VL") -> MusicCard(title, subtitle, art, playlistId = browse.removePrefix("VL"))
            browse.startsWith("MPRE") -> MusicCard(title, subtitle, art, albumId = browse)
            else -> null // artists, podcasts: not songs
        }
    }

    /** The YouTube Music page of the artist called [name] (best match). */
    suspend fun artist(name: String): ArtistPage {
        val id = artistId(name) ?: throw java.io.IOException("Artist not found")
        val json = post("browse", JSONObject().put("browseId", id))
        // Header: name and picture.
        var title = name
        var art: String? = null
        for (h in listOf("musicImmersiveHeaderRenderer", "musicVisualHeaderRenderer", "musicResponsiveHeaderRenderer")) {
            var found = false
            forEach(json, h) { hd ->
                if (found) return@forEach
                found = true
                runs(hd.optJSONObject("title")).takeIf { it.isNotBlank() }?.let { title = it }
                art = lastThumb(hd.optJSONObject("thumbnail") ?: hd.optJSONObject("foregroundThumbnail"))
            }
            if (found) break
        }
        // Top songs: the shelf, or (better) its full playlist.
        val shelfSongs = ArrayList<VideoItem>()
        var allSongs: String? = null
        forEach(json, "musicShelfRenderer") { shelf ->
            val items = shelf.optJSONArray("contents") ?: return@forEach
            for (i in 0 until items.length()) {
                items.optJSONObject(i)?.optJSONObject("musicResponsiveListItemRenderer")?.let(::songCard)?.let { shelfSongs += it.asSong() }
            }
            if (allSongs == null) forEach(shelf.optJSONObject("title"), "browseEndpoint") { b ->
                b.optString("browseId").takeIf { it.startsWith("VL") }?.let { allSongs = it.removePrefix("VL") }
            }
            if (allSongs == null) forEach(shelf.optJSONObject("bottomEndpoint"), "browseEndpoint") { b ->
                b.optString("browseId").takeIf { it.startsWith("VL") }?.let { allSongs = it.removePrefix("VL") }
            }
        }
        val songs = allSongs?.let { runCatching { queue(null, it) }.getOrNull() }?.takeIf { it.size > shelfSongs.size } ?: shelfSongs
        // Albums and singles.
        val albums = ArrayList<MusicCard>()
        val singles = ArrayList<MusicCard>()
        forEach(json, "musicCarouselShelfRenderer") { shelf ->
            val t = runs(shelf.optJSONObject("header")?.optJSONObject("musicCarouselShelfBasicHeaderRenderer")?.optJSONObject("title")).lowercase()
            val target = when {
                t.startsWith("album") -> albums
                t.startsWith("single") -> singles
                else -> return@forEach
            }
            val items = shelf.optJSONArray("contents") ?: return@forEach
            for (i in 0 until items.length()) items.optJSONObject(i)?.optJSONObject("musicTwoRowItemRenderer")?.let(::twoRowCard)?.let(target::add)
        }
        return ArtistPage(title, art, songs.distinctBy { it.url }, albums, singles)
    }

    /** The artist's channel id on YouTube Music, from a search for artists. */
    private suspend fun artistId(name: String): String? = withContext(Dispatchers.IO) {
        val ex = org.schabi.newpipe.extractor.ServiceList.YouTube.getSearchExtractor(name, listOf("music_artists"), "")
        ex.fetchPage()
        val items = ex.initialPage.items.filterIsInstance<org.schabi.newpipe.extractor.channel.ChannelInfoItem>()
        fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        val best = items.firstOrNull { norm(it.name) == norm(name) } ?: items.firstOrNull()
        best?.url?.substringAfter("/channel/")?.substringBefore("?")?.takeIf { it.startsWith("UC") }
    }

    /** The songs behind a card that isn't a single song. */
    suspend fun open(card: MusicCard): List<VideoItem> = when {
        card.albumId != null -> album(card.albumId)
        // A real playlist (yours, a Recap, an editor's): exactly its songs, in its order. Mixes
        // and radios ("RD…") only exist as an Up next list.
        card.playlistId != null && !card.playlistId.startsWith("RD") ->
            runCatching { playlist(card.playlistId) }.getOrDefault(emptyList()).ifEmpty { queue(card.videoId, card.playlistId) }
        else -> queue(card.videoId, card.playlistId)
    }

    /** A playlist's songs as the playlist lists them (all pages), each song once. */
    suspend fun playlist(playlistId: String): List<VideoItem> {
        val out = ArrayList<VideoItem>()
        var json = post("browse", JSONObject().put("browseId", "VL$playlistId"))
        repeat(10) { page ->
            // Page one: only the playlist's own list, not the "Suggestions" shelf under it.
            var scope: JSONObject = json
            if (page == 0) forEach(json, "musicPlaylistShelfRenderer") { scope = it }
            forEach(scope, "musicResponsiveListItemRenderer") { r ->
                songCard(r)?.asSong()?.let { song ->
                    val len = runs(r.optJSONArray("fixedColumns")?.optJSONObject(0)
                        ?.optJSONObject("musicResponsiveListItemFixedColumnRenderer")?.optJSONObject("text"))
                    out += song.copy(durationSec = clockSeconds(len))
                }
            }
            var token: String? = null
            forEach(json, "continuationItemRenderer") { c ->
                if (token == null) forEach(c, "continuationCommand") { token = it.optString("token").ifEmpty { null } }
            }
            if (token == null) forEach(json, "nextContinuationData") { if (token == null) token = it.optString("continuation").ifEmpty { null } }
            json = post("browse", JSONObject().put("continuation", token ?: return onceEach(out)))
        }
        return onceEach(out)
    }

    /**
     * Each song once: the same video, or the same song under another video (its music video,
     * a re-upload), which YouTube's lists often carry twice.
     */
    fun onceEach(songs: List<VideoItem>): List<VideoItem> {
        fun key(v: VideoItem) = v.title.lowercase().replace(Regex("""\(.*?\)|\[.*?]"""), "").filter { it.isLetterOrDigit() } +
            "|" + v.channel.substringBefore(",").substringBefore(" & ").lowercase().filter { it.isLetterOrDigit() }
        return songs.distinctBy { it.url }.distinctBy(::key)
    }

    // ---- YouTube Music's web API ----

    private suspend fun post(endpoint: String, body: JSONObject, signedIn: Boolean = Session.isSignedIn): JSONObject =
        withContext(Dispatchers.IO) {
            body.put(
                "context", JSONObject().put(
                    "client", JSONObject().put("clientName", "WEB_REMIX").put("clientVersion", CLIENT_VERSION)
                        .put("hl", "en").put("gl", com.sourabh.jarvistube.AppSettings.region)
                )
            )
            val req = Request.Builder()
                .url("$MUSIC/youtubei/v1/$endpoint?prettyPrint=false")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", WEB_UA)
                .header("Origin", MUSIC)
                .header("X-Origin", MUSIC)
                .header("X-Youtube-Client-Name", "67")
                .header("X-Youtube-Client-Version", CLIENT_VERSION)
            val cookie = Session.active?.cookie
            val sapisid = cookie?.let(Session::sapisidOf)
            if (signedIn && cookie != null && sapisid != null) {
                val ts = System.currentTimeMillis() / 1000
                req.header("Cookie", cookie)
                    .header("Authorization", "SAPISIDHASH ${ts}_${sha1("$ts $sapisid $MUSIC")}")
                    .header("X-Goog-AuthUser", "0")
            }
            // One more try after a dropped connection or a server hiccup (5xx), as a weak
            // network often gives; a 4xx answer won't change, so it isn't retried.
            val built = req.build()
            fun once(): JSONObject = Graph.http.newCall(built).execute().use { r ->
                if (!r.isSuccessful) throw (if (r.code >= 500) java.io.IOException("HTTP ${r.code}") else IllegalStateException("HTTP ${r.code}"))
                JSONObject(r.body?.string() ?: throw java.io.IOException("Empty response"))
            }
            try { once() } catch (e: java.io.IOException) { Thread.sleep(800); once() }
        }

    private fun runs(o: JSONObject?): String {
        if (o == null) return ""
        o.optString("simpleText").takeIf { it.isNotEmpty() }?.let { return it }
        val r = o.optJSONArray("runs") ?: return ""
        return (0 until r.length()).joinToString("") { r.optJSONObject(it)?.optString("text").orEmpty() }
    }

    private fun lastThumb(o: JSONObject?): String? {
        var url: String? = null
        forEach(o, "thumbnail") { t ->
            val arr = t.optJSONArray("thumbnails") ?: return@forEach
            arr.optJSONObject(arr.length() - 1)?.optString("url")?.let { url = it }
        }
        if (url == null) o?.optJSONArray("thumbnails")?.let { arr -> url = arr.optJSONObject(arr.length() - 1)?.optString("url") }
        return url
    }

    private fun clockSeconds(t: String): Long =
        t.split(":").mapNotNull { it.trim().toLongOrNull() }.fold(0L) { acc, n -> acc * 60 + n }

    private fun forEach(node: Any?, key: String, block: (JSONObject) -> Unit) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = node.opt(k)
                    if (k == key && v is JSONObject) block(v) else forEach(v, key, block)
                }
            }
            is JSONArray -> for (i in 0 until node.length()) forEach(node.opt(i), key, block)
        }
    }

    private fun sha1(s: String): String =
        MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
