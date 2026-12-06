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

    suspend fun search(query: String): List<ChannelRef> = ChannelRepo.searchChannels(query)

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
     * The next Shorts: a page from every chosen channel and from up to three similar ones,
     * best performing first, taking turns so no channel floods the feed.
     */
    suspend fun next(): List<VideoItem> = coroutineScope {
        val sources = chosen.toList() + similar.take(3)
        val pages = sources.map { c -> async { runCatching { page(c) }.getOrDefault(emptyList()) } }.awaitAll()
            .map { l -> l.sortedByDescending { it.views } }
        val out = ArrayList<VideoItem>()
        var i = 0
        while (pages.any { i < it.size }) {
            pages.forEach { l -> l.getOrNull(i)?.let(out::add) }
            i++
        }
        ContentFilter.filter(out.distinctBy { it.url })
    }

    val hasMore: Boolean get() = (chosen + similar.take(3)).any { cursors[it.url]?.done != true }

    /** New suggestions: channels found by the words their Shorts are about. */
    suspend fun refreshSimilar() {
        if (chosen.isEmpty() || similarLoading) return
        similarLoading = true
        try {
            val found = withContext(Dispatchers.IO) {
                coroutineScope {
                    chosen.toList().map { c ->
                        async {
                            val titles = runCatching { page(c).map { it.title } }.getOrDefault(emptyList())
                            cursors.remove(c.url) // the feed starts this channel from the top again
                            val q = keywords(titles, c.name).joinToString(" ")
                            if (q.isBlank()) emptyList() else runCatching { search("$q shorts") }.getOrDefault(emptyList())
                        }
                    }.awaitAll().flatten()
                }
            }
            val mine = chosen.map { it.url }.toSet()
            val names = chosen.map { it.name.lowercase() }.toSet()
            val fresh = found.distinctBy { it.url }.filter { it.url !in mine && it.name.lowercase() !in names }.take(8)
            if (fresh.isNotEmpty()) { similar.clear(); similar += fresh; save() }
        } finally {
            similarLoading = false
        }
    }

    private val STOP = setOf(
        "the", "and", "for", "you", "your", "this", "that", "with", "how", "what", "why", "are", "was", "his", "her",
        "shorts", "short", "video", "viral", "trending", "subscribe", "like", "new", "best", "top", "part", "from",
        "have", "has", "just", "get", "got", "can", "will", "not", "all", "out", "one", "who", "its", "it's", "into"
    )

    /** The two or three words a channel's Shorts keep coming back to. */
    private fun keywords(titles: List<String>, channel: String): List<String> {
        val own = channel.lowercase().split(Regex("[^a-z0-9]+")).toSet()
        val counts = HashMap<String, Int>()
        titles.forEach { t ->
            t.lowercase().split(Regex("[^a-z0-9#]+")).map { it.removePrefix("#") }
                .filter { it.length >= 3 && it !in STOP && it !in own && !it.all(Char::isDigit) }
                .distinct().forEach { counts[it] = (counts[it] ?: 0) + 1 }
        }
        return counts.entries.sortedByDescending { it.value }.take(3).map { it.key }
    }

    /** Shorts like [short]: same words in their titles, the most watched first. */
    suspend fun relatedTo(short: VideoItem): List<VideoItem> {
        val q = keywords(listOf(short.title), short.channel).take(3).joinToString(" ")
        if (q.isBlank()) return emptyList()
        return runCatching { ShortsSearch(q, ShortsSearch.SORTS[0]).load() }.getOrDefault(emptyList())
            .filter { it.url != short.url }.sortedByDescending { it.views }
    }
}
