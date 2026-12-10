package com.sourabh.jarvistube.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import com.sourabh.jarvistube.AppSettings
import com.sourabh.jarvistube.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** What YouTube Music suggests while you type: fixed spellings, songs to play now, artists. */
data class MusicSuggest(val texts: List<String>, val songs: List<VideoItem>, val artists: List<Pair<String, String?>>)

/**
 * YouTube Music's own search box and lyrics (no account needed): instant suggestions that fix typos
 * ("arjit sing" → Arijit Singh), and the lyrics YouTube Music shows for the exact song, timed line
 * by line for most songs. Recent Music searches are kept on the phone only.
 */
object YtMusic {
    private lateinit var prefs: SharedPreferences

    /** Your recent Music searches, newest first. */
    val recent = mutableStateListOf<String>()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("music_search", Context.MODE_PRIVATE)
        runCatching {
            val a = JSONArray(prefs.getString("recent", "[]"))
            for (i in 0 until a.length()) recent += a.getString(i)
        }
    }

    fun remember(q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        recent.removeAll { it.equals(t, ignoreCase = true) }
        recent.add(0, t)
        while (recent.size > 12) recent.removeAt(recent.lastIndex)
        save()
    }

    fun forget(q: String) { recent.remove(q); save() }

    private fun save() { if (::prefs.isInitialized) prefs.edit().putString("recent", JSONArray(recent.toList()).toString()).apply() }

    // ---------------------------------------------------------------- InnerTube

    private val WEB = JSONObject().put("clientName", "WEB_REMIX").put("clientVersion", "1.20241127.01.00").put("hl", "en")
        .put("gl", AppSettings.contentCountry().countryCode)
    private val ANDROID = JSONObject().put("clientName", "ANDROID_MUSIC").put("clientVersion", "7.27.52")
        .put("androidSdkVersion", 34).put("hl", "en").put("gl", AppSettings.contentCountry().countryCode)

    private fun post(endpoint: String, body: JSONObject, client: JSONObject = WEB): JSONObject? = runCatching {
        body.put("context", JSONObject().put("client", client))
        val req = Request.Builder().url("https://music.youtube.com/youtubei/v1/$endpoint?prettyPrint=false")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .header(
                "User-Agent",
                if (client === ANDROID) "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 14) gzip" else "Mozilla/5.0"
            )
            .header("Origin", "https://music.youtube.com")
            .build()
        Graph.http.newCall(req).execute().use { r -> if (r.isSuccessful) JSONObject(r.body?.string() ?: return@runCatching null) else null }
    }.getOrNull()

    /** Every value under [key], anywhere in [o]. */
    private fun all(o: Any?, key: String, out: MutableList<Any> = ArrayList()): MutableList<Any> {
        when (o) {
            is JSONObject -> o.keys().forEach { k -> val v = o.opt(k); if (k == key && v != null) out += v; all(v, key, out) }
            is JSONArray -> for (i in 0 until o.length()) all(o.opt(i), key, out)
        }
        return out
    }

    private fun runs(o: JSONObject?): String {
        val r = o?.optJSONArray("runs") ?: return ""
        return (0 until r.length()).joinToString("") { r.optJSONObject(it)?.optString("text").orEmpty() }
    }

    private fun bestThumb(o: JSONObject): String? {
        val ts = all(o, "thumbnails").firstOrNull() as? JSONArray ?: return null
        return ts.optJSONObject(ts.length() - 1)?.optString("url")?.takeIf { it.isNotEmpty() }
    }

    /** Suggestions for what you are typing. */
    suspend fun suggest(input: String): MusicSuggest = withContext(Dispatchers.IO) {
        val j = post("music/get_search_suggestions", JSONObject().put("input", input))
            ?: return@withContext MusicSuggest(emptyList(), emptyList(), emptyList())
        val texts = all(j, "searchSuggestionRenderer").mapNotNull { (it as JSONObject).optJSONObject("suggestion")?.let(::runs) }
            .filter { it.isNotBlank() }.distinct().take(6)
        val songs = ArrayList<VideoItem>()
        val artists = ArrayList<Pair<String, String?>>()
        for (it in all(j, "musicResponsiveListItemRenderer")) {
            val item = it as JSONObject
            val cols = item.optJSONArray("flexColumns") ?: continue
            fun col(i: Int) = runs(cols.optJSONObject(i)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text"))
            val title = col(0)
            val sub = col(1)
            val videoId = all(item, "videoId").firstOrNull() as? String
                when {
                videoId != null && sub.startsWith("Song") -> {
                    // "Song • Arijit Singh • 997M plays"
                    val artist = sub.split(" • ").getOrNull(1).orEmpty()
                    val v = VideoItem(
                        url = "https://www.youtube.com/watch?v=$videoId", title = title, channel = artist,
                        thumb = bestThumb(item) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                        durationSec = 0, views = 0, uploaded = null, isLive = false
                    )
                    if (!ContentFilter.hides(v)) songs += v
                }
                videoId == null && !sub.contains(" • ") && title.isNotBlank() -> artists += title to bestThumb(item)
            }
        }
        MusicSuggest(texts, songs.distinctBy { it.url }.take(4), artists.distinctBy { it.first }.take(2))
    }

    /**
     * YouTube Music's lyrics for the song with [videoId]: timed when YouTube Music has timings
     * (and they fit [lengthSec]), plain lines otherwise. Null when it has none.
     */
    fun lyrics(videoId: String, lengthSec: Long): Lyrics? {
        val next = post("next", JSONObject().put("videoId", videoId)) ?: return null
        val browseId = all(next, "browseId").firstOrNull { (it as? String)?.startsWith("MPLY") == true } as? String ?: return null
        // The Android app's answer carries the timings; the web one only the words.
        post("browse", JSONObject().put("browseId", browseId), ANDROID)?.let { a ->
            val data = all(a, "timedLyricsData").firstOrNull() as? JSONArray
            if (data != null && data.length() > 0) {
                val lines = (0 until data.length()).mapNotNull { i ->
                    val o = data.optJSONObject(i) ?: return@mapNotNull null
                    val text = o.optString("lyricLine").trim().let { if (it == "♪") "" else it }
                    val start = o.optJSONObject("cueRange")?.optString("startTimeMilliseconds")?.toLongOrNull()
                    LyricLine(start ?: -1, text)
                }
                val timed = lines.all { it.timeMs >= 0 }
                val last = lines.maxOfOrNull { it.timeMs } ?: 0
                if (timed && (lengthSec <= 0 || last / 1000 <= lengthSec + 5)) {
                    return Lyrics(lines.sortedBy { it.timeMs }.dropWhile { it.text.isEmpty() }, synced = true)
                }
                val words = lines.filter { it.text.isNotBlank() }.map { LyricLine(-1, it.text) }
                if (words.isNotEmpty()) return Lyrics(words, synced = false)
            }
        }
        val web = post("browse", JSONObject().put("browseId", browseId)) ?: return null
        val shelf = all(web, "musicDescriptionShelfRenderer").firstOrNull() as? JSONObject ?: return null
        val words = runs(shelf.optJSONObject("description")).lines().map { it.trim() }.filter { it.isNotEmpty() }
        return if (words.isEmpty()) null else Lyrics(words.map { LyricLine(-1, it) }, synced = false)
    }
}
