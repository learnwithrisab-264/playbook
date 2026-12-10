package com.sourabh.jarvistube.data

import com.sourabh.jarvistube.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray

/** One lyric line and when it starts (ms, or -1 when the lyrics have no timing). */
data class LyricLine(val timeMs: Long, val text: String)

/** A song's lyrics: [synced] when each line has a time, so the screen can follow the song. */
data class Lyrics(val lines: List<LyricLine>, val synced: Boolean)

/**
 * Lyrics for the Music tab, like Spotify's: time-synced lines from LRCLIB (free, no account).
 * Only the song's name and artist are sent; nothing about you.
 */
object LyricsRepo {
    private val cache = HashMap<String, Lyrics?>()

    /**
     * Lyrics for [song]. [lengthSec] is the song's real length (from the player when the list
     * didn't give one): timed lyrics are only used when they fit it, so they stay in sync.
     */
    suspend fun forSong(song: VideoItem, lengthSec: Long = song.durationSec): Lyrics? {
        if (cache.containsKey(song.url)) return cache[song.url]
        val found = withContext(Dispatchers.IO) { best(song, lengthSec) }
        cache[song.url] = found
        return found
    }

    /**
     * The best lyrics from two places: LRCLIB, and YouTube Music's own lyrics for this exact song.
     * Timed beats untimed; on a tie, lines in English letters beat Hindi/Punjabi script (LRCLIB's
     * often are), and YouTube Music's (made for this very song) beat LRCLIB's.
     */
    private fun best(song: VideoItem, lengthSec: Long): Lyrics? {
        val lrc = runCatching { load(song, lengthSec) }.getOrNull()
        if (lrc?.synced == true && !nativeScript(lrc)) return lrc
        val id = SponsorBlock.videoId(song.url)
        val ytm = id?.let { runCatching { YtMusic.lyrics(it, lengthSec) }.getOrNull() }
        return when {
            ytm?.synced == true -> ytm
            lrc?.synced == true -> lrc
            ytm != null && lrc != null && nativeScript(ytm) && !nativeScript(lrc) -> lrc
            else -> ytm ?: lrc
        }
    }

    private fun nativeScript(l: Lyrics) = l.lines.any { line -> line.text.any { it.code in 0x0900..0x0DFF } }

    private class Hit(val id: Long, val track: String, val artist: String, val duration: Double, val synced: String?, val plain: String?)

    /**
     * Finds the right song on LRCLIB, never just one with the same name: the title AND an artist
     * must match ("Forever" by Jas Dhaliwal never gets "FOREVER, forever" by San Holo). Titles like
     * "Arijit Singh - Kesariya | Brahmastra" are tried part by part. No match = no lyrics, which
     * beats wrong ones.
     */
    private fun load(song: VideoItem, lengthSec: Long): Lyrics? {
        val artists = splitArtists(song.channel)
        val forms = titleForms(song.title, artists)
        if (forms.isEmpty()) return null
        val seen = HashSet<Long>()
        val hits = ArrayList<Hit>()
        fun add(list: List<Hit>) = list.forEach { if (seen.add(it.id)) hits += it }
        fun matching() = hits.filter { h ->
            forms.any { f -> titleOk(f, h.track) && norm(f) != norm(h.artist) } && artistOk(artists, h.artist, song.title)
        }
        // 1. Title with each listed artist.
        run {
            for (f in forms.take(2)) for (a in artists.take(3)) {
                add(search(track = f, artist = a))
                if (matching().isNotEmpty()) return@run
            }
        }
        // 2. Free text "title artist", then the title alone (still checked against the artist).
        if (matching().isEmpty()) for (f in forms.take(3)) {
            add(search(q = (f + " " + artists.firstOrNull().orEmpty()).trim()))
            add(search(track = f))
            if (matching().isNotEmpty()) break
        }
        val good = matching()
        if (good.isEmpty()) return null
        fun diff(h: Hit) = if (lengthSec > 0) kotlin.math.abs(h.duration - lengthSec) else 0.0
        // The lyrics' own timings must fit this song: some uploads carry another version's timings
        // under the wrong length (a "2 min" entry whose lines run to 5:29).
        fun lastLineSec(h: Hit) = STAMP.findAll(h.synced.orEmpty()).maxOfOrNull { it.groupValues[1].toLong() * 60 + it.groupValues[2].toLong() } ?: 0L
        fun fits(h: Hit) = h.synced != null && (lengthSec <= 0 || lastLineSec(h) in (lengthSec / 2)..(lengthSec + 5))
        // Timed lyrics that fit the length, English letters before Hindi/Punjabi script, closest length.
        fun native(h: Hit) = (h.synced ?: h.plain).orEmpty().any { it.code in 0x0900..0x0DFF }
        val best = good.sortedWith(
            compareBy<Hit>({ !fits(it) }, { it.synced == null }, { lengthSec > 0 && diff(it) > 4 }, { native(it) }, { diff(it) })
        ).first()
        // Timings from another version (a different length) would drift: those show untimed.
        val timed = fits(best) && (lengthSec <= 0 || diff(best) <= 8)
        // Untimed lyrics only when this is surely the song: its length matches too.
        if (!timed && (lengthSec <= 0 || diff(best) > 8)) return null
        val lines = if (timed) parseLrc(best.synced!!)
        else (best.plain ?: best.synced?.let { lrc -> parseLrc(lrc).joinToString("\n") { it.text } })
            ?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }?.map { LyricLine(-1, it) }
        if (lines == null || lines.none { it.text.isNotBlank() }) return null
        return Lyrics(lines, synced = timed)
    }

    private fun search(track: String? = null, artist: String? = null, q: String? = null): List<Hit> = runCatching {
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder().apply {
            track?.let { addQueryParameter("track_name", it) }
            artist?.let { addQueryParameter("artist_name", it) }
            q?.let { addQueryParameter("q", it) }
        }.build()
        val body = Graph.http.newCall(
            Request.Builder().url(url).header("User-Agent", "PlayBook (https://github.com)").build()
        ).execute().use { if (it.isSuccessful) it.body?.string() else null } ?: return@runCatching emptyList()
        val arr = JSONArray(body)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            if (o.optBoolean("instrumental")) return@mapNotNull null
            Hit(
                o.optLong("id"), o.optString("trackName"), o.optString("artistName"),
                o.optDouble("duration", 0.0),
                o.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" },
                o.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
            )
        }
    }.getOrDefault(emptyList())

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private val NOISE = Regex(
        """\b(official|video|audio|lyrics?|lyrical|full song|song|hd|4k|remastered|music video|visualizer|with lyrics)\b""",
        RegexOption.IGNORE_CASE
    )
    /** Record labels and channels aren't artists ("T-Series", "Sony Music India", "Coke Studio"). */
    private val LABEL = Regex("music|records|series|studio|official|entertainment|films|vevo|productions", RegexOption.IGNORE_CASE)
    private val BRACKETS = Regex("""\([^)]*\)|\[[^]]*]""")

    private fun splitArtists(a: String): List<String> =
        a.removeSuffix(" - Topic").split(Regex(""",|&| x | X |\bfeat\.?|\bft\.?| and """))
            .map { it.trim() }.filter { it.isNotEmpty() && !LABEL.containsMatchIn(it) }

    /** The title as given, and its parts ("Artist - Song | Film"), without words like "Official Video". */
    private fun titleForms(t: String, artists: List<String>): List<String> {
        val base = t.replace(BRACKETS, " ")
        val parts = base.split(Regex("""\s[|\-–—]\s|\|""")).map { it.trim() }.filter { it.isNotEmpty() }
        val out = ArrayList<String>()
        for (p in listOf(base) + parts) {
            val c = NOISE.replace(p, " ").replace(Regex("""\s+"""), " ").trim(' ', '-', '|')
            if (c.isEmpty() || artists.any { norm(it) == norm(c) } || c in out) continue
            out += c
        }
        return out.take(3)
    }

    private fun titleOk(form: String, candidate: String): Boolean {
        val a = norm(candidate.replace(BRACKETS, ""))
        val b = norm(form)
        return a.isNotEmpty() && b.isNotEmpty() && (a == b || (b.length >= 4 && (a.startsWith(b) || b.startsWith(a))))
    }

    private fun artistOk(artists: List<String>, candidate: String, title: String): Boolean {
        val c = norm(candidate)
        val parts = candidate.split(Regex("""[,&/;•]|feat\.?|ft\.?| x | and """)).map(::norm).filter { it.isNotEmpty() }
        for (a in artists) {
            val n = norm(a)
            if (n.isEmpty()) continue
            // Short names (EV, KR$NA) must be a whole artist; longer ones may sit in "A, B & C".
            if (n.length < 4) { if (n in parts) return true }
            else if (n in c || parts.any { it.length >= 4 && it in n }) return true
        }
        // Video titles often name the artist: "Arijit Singh - Kesariya".
        return c.length >= 4 && c.take(8) in norm(title)
    }

    private val STAMP = Regex("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]")

    private fun parseLrc(lrc: String): List<LyricLine> =
        lrc.lines().flatMap { line ->
            // "[00:10.5][01:20.0] chorus" appears at each of its times.
            val stamps = STAMP.findAll(line).toList()
            if (stamps.isEmpty()) return@flatMap emptyList()
            val text = line.substring(stamps.last().range.last + 1).trim()
            stamps.map { m ->
                val frac = m.groupValues[3].let { if (it.isEmpty()) 0L else (it + "00").take(3).toLong() }
                LyricLine(m.groupValues[1].toLong() * 60_000 + m.groupValues[2].toLong() * 1000 + frac, text)
            }
        }.sortedBy { it.timeMs }
            // Empty lines stay: they mark music breaks (shown as •••).
            .dropWhile { it.text.isEmpty() }
}
