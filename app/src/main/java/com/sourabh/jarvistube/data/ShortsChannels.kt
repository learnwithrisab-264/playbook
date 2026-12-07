package com.sourabh.jarvistube.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import okhttp3.MediaType.Companion.toMediaTypeOrNull

/**
 * The channels you chose for the Shorts tab. When there are any, Shorts come only from them
 * (their best ones first) and from channels that make the same kind of Shorts, which are
 * suggested to you as "Similar channels".
 */
object ShortsChannels {
    private lateinit var p: SharedPreferences
    val chosen = mutableStateListOf<ChannelRef>()
    val similar = mutableStateListOf<ChannelRef>()
    var similarLoading by mutableStateOf(false); private set

    /** Each channel's Shorts tab, and where its next page is. */
    private class Cursor(var next: String?, var done: Boolean = false)
    private val cursors = HashMap<String, Cursor>()
    private val shortsParams = HashMap<String, String>()

    fun init(context: Context) {
        p = context.getSharedPreferences("shorts_channels", Context.MODE_PRIVATE)
        chosen.clear(); chosen += read("chosen")
        similar.clear(); similar += read("similar")
    }

    private fun read(key: String): List<ChannelRef> = runCatching {
        val a = JSONArray(p.getString(key, "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }
            .map { ChannelRef(it.getString("url"), it.getString("name"), it.optString("avatar").ifBlank { null }) }
    }.getOrDefault(emptyList())

    private fun save() {
        fun json(l: List<ChannelRef>) = JSONArray().apply {
            l.forEach { put(JSONObject().put("url", it.url).put("name", it.name).put("avatar", it.avatar ?: "")) }
        }.toString()
        p.edit().putString("chosen", json(chosen)).putString("similar", json(similar)).apply()
    }

    fun add(c: ChannelRef) {
        if (chosen.none { it.url == c.url }) chosen += c
        similar.removeAll { it.url == c.url }
        cursors.clear()
        save()
    }

    fun remove(c: ChannelRef) {
        chosen.removeAll { it.url == c.url }
        cursors.clear()
        save()
    }

    suspend fun search(query: String): List<ChannelRef> = searchWithSubs(query).map { it.first }

    /**
     * Channels for the Add search: an exact name or @handle first, then the biggest audiences
     * (with their subscriber counts), searched for your region.
     */
    suspend fun searchWithSubs(query: String): List<Pair<ChannelRef, Long>> {
        val q = query.trim().removePrefix("@").lowercase()
        val found = runCatching { searchChannelsIn(query.trim(), Locale("en", com.sourabh.jarvistube.AppSettings.region)) }
            .getOrDefault(emptyList()).distinctBy { it.first.url }
        fun squash(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        return found.sortedWith(compareByDescending<Pair<ChannelRef, Long>> { squash(it.first.name) == squash(q) }
            .thenByDescending { squash(it.first.name).startsWith(squash(q)) }
            .thenByDescending { it.second })
    }

    /** A channel's first page of Shorts, read on its own (the feed's place in each channel is left alone). */
    private suspend fun firstPage(c: ChannelRef): List<VideoItem> {
        val id = idOf(c) ?: return emptyList()
        val params = shortsParams[id] ?: ChannelBrowse.header(id).first.tabs.firstOrNull { it.title == "Shorts" }?.params
            ?.also { shortsParams[id] = it } ?: return emptyList()
        return ChannelBrowse.tab(id, params).shorts
    }

    /** The channel id (UC…) of a channel link, asking YouTube when the link is a @handle. */
    private suspend fun idOf(c: ChannelRef): String? =
        channelIdOf(c.url) ?: runCatching { channelIdOf(ChannelRepo.page(c.url).ref.url) }.getOrNull()

    /** One page of a channel's Shorts (the first call starts at its newest). */
    private suspend fun page(c: ChannelRef): List<VideoItem> {
        val cur = cursors.getOrPut(c.url) { Cursor(null) }
        if (cur.done) return emptyList()
        val page = if (cur.next != null) ChannelBrowse.more(cur.next!!) else {
            val id = idOf(c) ?: return emptyList()
            val params = shortsParams[id] ?: ChannelBrowse.header(id).first.tabs.firstOrNull { it.title == "Shorts" }?.params
                ?.also { shortsParams[id] = it } ?: run { cur.done = true; return emptyList() }
            ChannelBrowse.tab(id, params)
        }
        cur.next = page.next
        if (page.next == null) cur.done = true
        // Channel name and link on each Short (the grid of a channel doesn't carry them).
        return page.shorts.map { it.copy(channel = it.channel.ifBlank { c.name }, channelUrl = it.channelUrl ?: c.url, avatar = it.avatar ?: c.avatar) }
    }

    /**
     * The next Shorts: a page from every channel you chose (only those), best performing first,
     * taking turns so no channel floods the feed.
     */
    suspend fun next(): List<VideoItem> = coroutineScope {
        val pages = chosen.toList().map { c -> async { runCatching { page(c) }.getOrDefault(emptyList()) } }.awaitAll()
            // Per channel: Shorts you haven't seen first, best performing first; seen ones stay, later.
            .map { l -> SeenVideos.unseenFirst(Feed.Shorts, l.sortedByDescending { it.views }) }
        val out = ArrayList<VideoItem>()
        var i = 0
        while (pages.any { i < it.size }) {
            // Each round in a new order, so the feed doesn't follow a fixed pattern.
            pages.shuffled().forEach { l -> l.getOrNull(i)?.let(out::add) }
            i++
        }
        val mixed = ContentFilter.filter(out.distinctBy { it.url }).toMutableList()
        // Never two from the same channel in a row when another channel can go between.
        for (k in 1 until mixed.size) {
            if (mixed[k].channel == mixed[k - 1].channel) {
                val j = (k + 1 until mixed.size).firstOrNull { mixed[it].channel != mixed[k - 1].channel } ?: continue
                mixed.add(k, mixed.removeAt(j))
            }
        }
        mixed
    }

    val hasMore: Boolean get() = chosen.any { cursors[it.url]?.done != true }

    /** A fresh start (pull to refresh, opening the tab): every channel from its newest Short again. */
    fun restart() = cursors.clear()

    // ---- Similar channels: same language and region, same subjects, real audiences ----

    /** Language and region a channel's Shorts are in, from their titles. */
    private data class Locale(val hl: String, val gl: String)
    private val HINGLISH = setOf("hai", "kya", "kaise", "kaisa", "nahi", "mein", "aur", "bhai", "yaar", "kyu", "kyun", "sabse", "wala", "wali", "karo", "ho", "tha", "thi")
    private val INDIA = setOf("india", "indian", "rs", "₹", "lakh", "crore", "delhi", "mumbai", "bengaluru", "bangalore", "desi", "jio", "airtel", "upi", "flipkart")
    private fun localeOf(titles: List<String>): Locale {
        if (titles.isEmpty()) return Locale("en", com.sourabh.jarvistube.AppSettings.region)
        val text = titles.joinToString(" ").lowercase()
        val words = text.split(Regex("[^\\p{L}\\p{N}₹]+"))
        val devanagari = titles.count { t -> t.any { it in '\u0900'..'\u097F' } }
        return when {
            devanagari * 3 >= titles.size -> Locale("hi", "IN")
            words.count { it in HINGLISH } >= 3 -> Locale("hi", "IN")
            words.any { it in INDIA } -> Locale("en", "IN")
            else -> Locale("en", "US")
        }
    }
    private fun sameLanguage(a: Locale, b: Locale) = a.hl == b.hl && (a.gl == b.gl || a.hl == "hi")

    /** YouTube's channel search, asked as someone in that region and language would ask it. */
    private suspend fun searchChannelsIn(query: String, loc: Locale): List<Pair<ChannelRef, Long>> = withContext(Dispatchers.IO) {
        val body = JSONObject().put("query", query).put("params", "EgIQAg%3D%3D").put("context", JSONObject().put("client", JSONObject()
            .put("clientName", "WEB")
            .put("clientVersion", org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.getClientVersion())
            .put("hl", loc.hl).put("gl", loc.gl)))
        val req = okhttp3.Request.Builder().url("https://www.youtube.com/youtubei/v1/search?prettyPrint=false")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36")
            .post(okhttp3.RequestBody.create("application/json".toMediaTypeOrNull(), body.toString().replace("%3D", "=")))
            .build()
        val json = com.sourabh.jarvistube.Graph.http.newCall(req).execute().use { r -> if (!r.isSuccessful) return@withContext emptyList(); JSONObject(r.body!!.string()) }
        val out = ArrayList<Pair<ChannelRef, Long>>()
        fun text(o: JSONObject?): String = o?.optString("simpleText")?.takeIf { it.isNotBlank() }
            ?: o?.optJSONArray("runs")?.let { a -> (0 until a.length()).joinToString("") { a.optJSONObject(it)?.optString("text").orEmpty() } }.orEmpty()
        fun walk(n: Any?) {
            when (n) {
                is JSONObject -> {
                    val c = n.optJSONObject("channelRenderer")
                    if (c != null) {
                        val id = c.optString("channelId")
                        val name = text(c.optJSONObject("title"))
                        val thumbs = c.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                        val avatar = thumbs?.optJSONObject(thumbs.length() - 1)?.optString("url")?.let { if (it.startsWith("//")) "https:$it" else it }
                        val subsText = listOf(text(c.optJSONObject("videoCountText")), text(c.optJSONObject("subscriberCountText")))
                            .firstOrNull { it.contains("subscriber", true) }.orEmpty()
                        if (id.startsWith("UC") && name.isNotBlank()) out += ChannelRef("https://www.youtube.com/channel/$id", name, avatar) to LibraryParser.viewsOf(subsText)
                    } else for (k in n.keys()) walk(n.opt(k))
                }
                is JSONArray -> for (i in 0 until n.length()) walk(n.opt(i))
            }
        }
        walk(json)
        out
    }

    /**
     * New suggestions. For each of your channels: the language and region of its Shorts and the
     * words they keep coming back to; channels found by those words in that region; then each
     * candidate's own Shorts are checked: same language, same subjects, a real audience (10K+).
     */
    suspend fun refreshSimilar() {
        if (chosen.isEmpty() || similarLoading) return
        similarLoading = true
        try {
            val mine = chosen.map { it.url }.toSet()
            val names = chosen.map { it.name.lowercase() }.toSet()
            val scored = HashMap<String, Pair<ChannelRef, Double>>()
            for (c in chosen.toList()) {
                val titles = runCatching { firstPage(c).map { it.title } }.getOrDefault(emptyList())
                val loc = localeOf(titles)
                val kws = keywords(titles, c.name, 8)
                if (kws.isEmpty()) continue
                // A few searches from different pairs of its main words.
                val queries = listOf(kws.take(2), kws.drop(1).take(2), listOf(kws[0]) + kws.drop(2).take(1))
                    .filter { it.isNotEmpty() }.map { it.joinToString(" ") }.distinct()
                val found = coroutineScope {
                    queries.map { q -> async { runCatching { searchChannelsIn(q, loc) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                }
                val freq = found.groupingBy { it.first.url }.eachCount()
                val candidates = found.distinctBy { it.first.url }
                    .filter { (r, subs) -> r.url !in mine && r.name.lowercase() !in names && subs >= 10_000 }
                    .sortedByDescending { (r, subs) -> (freq[r.url] ?: 0) * 10 + kotlin.math.log10(subs.toDouble()) }
                    .take(16)
                // Check each candidate's own Shorts: same language, same subjects.
                coroutineScope {
                    candidates.map { (r, subs) ->
                        async {
                            val theirs = runCatching { firstPage(r).map { it.title } }.getOrDefault(emptyList())
                            if (theirs.size < 3 || !sameLanguage(loc, localeOf(theirs))) return@async null
                            val text = theirs.joinToString(" ").lowercase()
                            val overlap = kws.count { text.contains(it) }
                            if (overlap < 1) return@async null
                            // Only creators who post Reels on Instagram too.
                            val id = channelIdOf(r.url) ?: return@async null
                            if (!runCatching { ChannelBrowse.onInstagram(id) }.getOrDefault(false)) return@async null
                            // More subjects in common counts most.
                            r to (overlap * 5.0 + (freq[r.url] ?: 0) * 2.0 + kotlin.math.log10(subs.toDouble()))
                        }
                    }.awaitAll().filterNotNull()
                }.forEach { (r, score) ->
                    val prev = scored[r.url]
                    if (prev == null || prev.second < score) scored[r.url] = r to score
                }
            }
            val fresh = scored.values.sortedByDescending { it.second }.map { it.first }.take(8)
            // Only what passed every check (no old suggestions left behind).
            similar.clear(); similar += fresh; save()
        } finally {
            similarLoading = false
        }
    }

    /**
     * Shorts from [pool] (your channels' feed) about the same thing as [current]: the ones sharing
     * the most words with it first, the same channel breaking ties.
     */
    fun relatedIn(current: VideoItem, pool: List<VideoItem>): List<VideoItem> {
        val kws = keywords(listOf(current.title), current.channel, 6).toSet()
        if (kws.isEmpty()) return emptyList()
        return pool.filter { it.url != current.url }
            .map { v -> v to (v.title.lowercase().split(Regex("[^a-z0-9]+")).count { it in kws } * 2 + if (v.channel == current.channel) 1 else 0) }
            .filter { it.second >= 2 }
            .sortedByDescending { it.second }.map { it.first }
    }

    private val STOP = setOf(
        "the", "and", "for", "you", "your", "this", "that", "with", "how", "what", "why", "are", "was", "his", "her",
        "shorts", "short", "video", "viral", "trending", "subscribe", "like", "new", "best", "top", "part", "from",
        "have", "has", "just", "get", "got", "can", "will", "not", "all", "out", "one", "who", "its", "it's", "into"
    )

    /** The two or three words a channel's Shorts keep coming back to. */
    private fun keywords(titles: List<String>, channel: String, n: Int = 3): List<String> {
        val own = channel.lowercase().split(Regex("[^a-z0-9]+")).toSet()
        val counts = HashMap<String, Int>()
        titles.forEach { t ->
            t.lowercase().split(Regex("[^a-z0-9#]+")).map { it.removePrefix("#") }
                .filter { it.length >= 3 && it !in STOP && it !in own && !it.all(Char::isDigit) }
                .distinct().forEach { counts[it] = (counts[it] ?: 0) + 1 }
        }
        return counts.entries.sortedByDescending { it.value }.take(n).map { it.key }
    }

    /** Shorts like [short]: same words in their titles, the most watched first. */
    suspend fun relatedTo(short: VideoItem): List<VideoItem> {
        val q = keywords(listOf(short.title), short.channel).take(3).joinToString(" ")
        if (q.isBlank()) return emptyList()
        return runCatching { ShortsSearch(q, ShortsSearch.SORTS[0]).load() }.getOrDefault(emptyList())
            .filter { it.url != short.url }.sortedByDescending { it.views }
    }
}
