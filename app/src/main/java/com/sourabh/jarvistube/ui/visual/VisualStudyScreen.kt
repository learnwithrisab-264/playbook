package com.sourabh.jarvistube.ui.visual

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AColor
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sourabh.jarvistube.Graph
import com.sourabh.jarvistube.TubeViewModel
import com.sourabh.jarvistube.data.VideoItem
import com.sourabh.jarvistube.ui.common.LocalTabActive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import java.io.ByteArrayInputStream

/**
 * Visual Study, the user's own study app, as a PlayBook tab: type a doubt (or paste a JEE
 * question) and it finds the best animated explanation. Its web files live in assets/visualstudy,
 * served from a virtual https origin; /yt?q= is answered here (YouTube's search page, no CORS).
 * Videos it picks play in PlayBook's own player.
 */
@Composable
fun VisualStudyScreen(vm: TubeViewModel, bottomPadding: Dp) {
    val context = LocalContext.current
    val active = LocalTabActive.current
    var inWatch by remember { mutableStateOf(false) }
    var askPhoto by remember { mutableStateOf(false) }
    val web = remember {
        VisualStudyWeb.create(context, onPlay = { vm.play(it) }, onInWatch = { inWatch = it }, onPhoto = { askPhoto = true })
    }
    // Photo of a question: read its text on the phone, then Visual Study searches it.
    fun read(uri: android.net.Uri) {
        web.evaluateJavascript("pbPhotoStatus('Reading the question from your photo…', false)", null)
        val image = runCatching { com.google.mlkit.vision.common.InputImage.fromFilePath(context, uri) }.getOrElse {
            web.evaluateJavascript("pbPhotoStatus('Couldn\\'t open that photo.', true)", null); return
        }
        VisualStudyWeb.initTextReader(context)
        com.google.mlkit.vision.text.TextRecognition.getClient(com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(image)
            .addOnSuccessListener { r -> web.evaluateJavascript("pbPhotoText(${org.json.JSONObject.quote(r.text)})", null) }
            .addOnFailureListener { e ->
                val msg = if (e.message.orEmpty().contains("download", true)) "The text reader is still getting ready. Try again in a minute."
                    else "Couldn\'t read the photo. Try a sharper, closer photo."
                web.evaluateJavascript("pbPhotoStatus(${org.json.JSONObject.quote(msg)}, true)", null)
            }
    }
    val gallery = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(::read) }
    var shotUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture()
    ) { ok -> if (ok) shotUri?.let(::read) }
    if (askPhoto) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askPhoto = false },
        title = { androidx.compose.material3.Text("Photo of a question") },
        text = { androidx.compose.material3.Text("Take a photo of the question, or pick a screenshot. Only the question is read; the answer options are left out.") },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                askPhoto = false
                val dir = java.io.File(context.cacheDir, "questions").apply { mkdirs() }
                val file = java.io.File(dir, "question.jpg")
                val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".photos", file)
                shotUri = uri
                runCatching { camera.launch(uri) }
            }) { androidx.compose.material3.Text("Take photo") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = {
                askPhoto = false
                gallery.launch(androidx.activity.result.PickVisualMediaRequest(
                    androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                ))
            }) { androidx.compose.material3.Text("Choose from gallery") }
        }
    )
    // Back from a result goes to Visual Study's start page (the player, pages and search come first).
    BackHandler(enabled = active && inWatch && !vm.playerExpanded && vm.pages.isEmpty() && !vm.searchOpen) {
        web.evaluateJavascript("pbBack()", null)
    }
    // Videos Visual Study started: start at the chapter about your topic, show the chapters,
    // and tell it when you have watched most of one (its channel then ranks higher for you).
    // Only runs while a video Visual Study started is the one playing; otherwise it just waits.
    LaunchedEffect(web) {
        var handled: String? = null
        var finished: String? = null
        Graph.player.now.collectLatest { cur ->
          val w0 = cur?.video?.url?.let { VisualStudyWeb.watches[it] } ?: return@collectLatest
          while (true) {
            kotlinx.coroutines.delay(500)
            val np = Graph.player.now.value ?: break
            val url = np.video.url
            val w = VisualStudyWeb.watches[url] ?: break
            if (w !== w0) break
            val p = Graph.player.player
            if (handled != url && p.duration > 0 && p.playbackState == androidx.media3.common.Player.STATE_READY) {
                handled = url
                // Chapters straight from YouTube (the stream data used for playback doesn't carry them).
                val segs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { VisualStudyWeb.chapters(w.id) }.getOrNull().orEmpty()
                }
                if (segs.size >= 2 && Graph.player.now.value?.video?.url == url) {
                    // Jump only when the video is broader than your topic and one chapter is about it.
                    val title = np.video.title.ifBlank { np.info?.name.orEmpty() }
                    val jump = if (VisualStudyWeb.coversTopic(title, w.topic)) -1
                        else VisualStudyWeb.bestChapter(segs.map { it.second }, segs.map { it.first }, w.topic)
                    if (jump >= 0 && p.currentPosition < 5_000) {
                        p.seekTo(segs[jump].first * 1000L)
                        android.widget.Toast.makeText(context, "Jumped to: " + segs[jump].second, android.widget.Toast.LENGTH_SHORT).show()
                    }
                    val list = org.json.JSONArray()
                    segs.forEach { list.put(org.json.JSONObject().put("t", it.first).put("title", it.second)) }
                    web.evaluateJavascript("pbChapters(${org.json.JSONObject.quote(w.id)}, $list, $jump)", null)
                }
            }
            if (finished != url && p.duration > 0 && p.currentPosition > p.duration * 0.7) {
                finished = url
                web.evaluateJavascript("pbFinished(${org.json.JSONObject.quote(w.channel)})", null)
            }
          }
        }
    }
    // Leaving the tab pauses the page (no work in the background); coming back resumes it.
    LaunchedEffect(active) { if (active) web.onResume() else web.onPause() }
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background).statusBarsPadding().padding(bottom = bottomPadding)
    ) {
        // The page takes the app's own colours (and follows them when you change theme).
        val cs = androidx.compose.material3.MaterialTheme.colorScheme
        val themeJs = remember(cs) {
            fun hex(c: Color) = "#%06X".format(0xFFFFFF and c.toArgb())
            val vars = mapOf(
                "--bg" to cs.background, "--panel" to cs.surfaceContainer, "--panel-2" to cs.surfaceContainerHighest,
                "--text" to cs.onBackground, "--muted" to cs.onSurfaceVariant, "--accent" to cs.primary,
                "--accent-2" to cs.tertiary, "--border" to cs.outlineVariant, "--on-accent" to cs.onPrimary
            )
            "(function(){var r=document.documentElement.style;" +
                vars.entries.joinToString("") { (k, v) -> "r.setProperty('$k','${hex(v)}');" } +
                "document.querySelector('meta[name=theme-color]')&&document.querySelector('meta[name=theme-color]').setAttribute('content','${hex(cs.background)}');})()"
        }
        LaunchedEffect(themeJs) {
            VisualStudyWeb.themeJs = themeJs
            web.setBackgroundColor(cs.background.toArgb())
            web.evaluateJavascript(themeJs, null)
        }
        // Title row with the sidebar button, like every other tab.
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().padding(end = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            com.sourabh.jarvistube.ui.common.SidebarButton()
            androidx.compose.material3.Text(
                "Visual Study", style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
        }
        // While locked: how long is left.
        if (com.sourabh.jarvistube.data.VisualMode.locked) androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().background(Color(0xFF1F2630)).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Rounded.Lock, null,
                tint = Color(0xFF22D3EE), modifier = Modifier.size(18.dp)
            )
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
            androidx.compose.material3.Text(
                "Visual Study locked · " + com.sourabh.jarvistube.data.VisualMode.leftText() + " left",
                color = Color(0xFFE6EDF3), style = androidx.compose.material3.MaterialTheme.typography.labelLarge
            )
        }
        AndroidView(factory = { web }, modifier = Modifier.fillMaxWidth().weight(1f))
    }
}

/** A Visual Study simulation is on screen (the floating video hides meanwhile). */
object VisualStudySim {
    var open by mutableStateOf(false)
}

private object VisualStudyWeb {
    /** The app's colours as CSS, put on the page each time it loads. */
    var themeJs: String? = null
    private var textReaderReady = false
    /** The text reader starts on first use (its auto-start at app launch is switched off in the manifest). */
    fun initTextReader(context: Context) {
        if (textReaderReady) return
        runCatching { com.google.mlkit.common.MlKit.initialize(context.applicationContext) }
        textReaderReady = true
    }

    /** A video Visual Study asked to play: what it was for. */
    class Watch(val id: String, val topic: String, val channel: String)
    val watches = java.util.concurrent.ConcurrentHashMap<String, Watch>()

    private val STOP = setOf(
        "the", "and", "for", "with", "how", "what", "why", "does", "work", "works", "explained", "part",
        "introduction", "intro", "concept", "jee", "basics", "about", "into", "from", "your", "this", "that"
    )

    private fun words(t: String) = t.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in STOP }

    /** The video's own title already names every word of the topic: the whole video is about it. */
    fun coversTopic(title: String, topic: String): Boolean {
        val w = words(topic)
        val tw = words(title)
        return w.isNotEmpty() && w.all { x -> tw.any { it.startsWith(x.take(5)) } }
    }

    /** A video's chapters as (start seconds, title), from YouTube's web "next" response. */
    fun chapters(id: String): List<Pair<Int, String>> {
        val body = org.json.JSONObject()
            .put("videoId", id)
            .put("context", org.json.JSONObject().put("client", org.json.JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.getClientVersion())
                .put("hl", "en")))
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/next?prettyPrint=false")
            .header("User-Agent", UA)
            .post(okhttp3.RequestBody.create("application/json".toMediaType(), body.toString()))
            .build()
        val json = Graph.http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return emptyList()
            org.json.JSONObject(res.body!!.string())
        }
        val out = ArrayList<Pair<Int, String>>()
        fun walk(n: Any?) {
            when (n) {
                is org.json.JSONObject -> {
                    val c = n.optJSONObject("chapterRenderer")
                    if (c != null) {
                        val title = c.optJSONObject("title")?.optString("simpleText").orEmpty()
                        val ms = c.optLong("timeRangeStartMillis", -1)
                        if (title.isNotBlank() && ms >= 0) out += (ms / 1000).toInt() to title
                    } else for (k in n.keys()) walk(n.opt(k))
                }
                is org.json.JSONArray -> for (i in 0 until n.length()) walk(n.opt(i))
            }
        }
        walk(json)
        // The same list can appear twice in the response (panel + player bar).
        return out.distinctBy { it.first }.sortedBy { it.first }
    }

    /**
     * The chapter whose title is most about [topic] (words in common, word starts count),
     * or -1. The first chapter never counts (that would be no jump at all).
     */
    fun bestChapter(titles: List<String>, starts: List<Int>, topic: String): Int {
        val words = topic.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in STOP }
        if (words.isEmpty()) return -1
        var best = -1
        var bestScore = 0
        titles.forEachIndexed { i, t ->
            if (i == 0 || starts[i] <= 0) return@forEachIndexed
            val tw = t.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
            if (tw.any { it == "intro" || it == "introduction" || it == "outro" || it == "sponsor" }) return@forEachIndexed
            val score = words.count { w -> tw.any { it.startsWith(w.take(5)) || w.startsWith(it.take(5)) } }
            if (score > bestScore) { best = i; bestScore = score }
        }
        return best
    }

    const val HOST = "appassets.androidplatform.net"
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    fun create(context: Context, onPlay: (VideoItem) -> Unit, onInWatch: (Boolean) -> Unit, onPhoto: () -> Unit): WebView {
        val main = Handler(Looper.getMainLooper())
        return WebView(context).apply {
            setBackgroundColor(AColor.parseColor("#0E1116"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            addJavascriptInterface(object {
                @JavascriptInterface
                fun play(id: String, title: String, channel: String, thumb: String, seconds: Double, views: Double, topic: String) {
                    if (!Regex("[\\w-]{11}").matches(id)) return
                    watches["https://www.youtube.com/watch?v=$id"] = Watch(id, topic, channel)
                    val v = VideoItem(
                        url = "https://www.youtube.com/watch?v=$id",
                        title = title, channel = channel,
                        thumb = thumb.ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" },
                        durationSec = seconds.toLong(), views = views.toLong(),
                        uploaded = null, isLive = false
                    )
                    main.post { onPlay(v) }
                }

                /** A chapter tapped in Visual Study: jump there if that video is playing. */
                @JavascriptInterface
                fun seek(id: String, ms: Double) {
                    main.post {
                        val now = Graph.player.now.value ?: return@post
                        if (now.video.url.contains(id)) Graph.player.player.seekTo(ms.toLong())
                    }
                }

                /** A simulation opened (the video pauses) or closed. */
                @JavascriptInterface
                fun simOpen(on: Boolean) {
                    main.post {
                        VisualStudySim.open = on
                        if (on) Graph.player.player.pause()
                    }
                }

                /** The camera button in Visual Study's search bar. */
                @JavascriptInterface
                fun photo() { main.post { onPhoto() } }

                @JavascriptInterface
                fun inWatch(on: Boolean) { main.post { onInWatch(on) } }
            }, "PlayBook")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    themeJs?.let { view.evaluateJavascript(it, null) }
                }

                override fun shouldInterceptRequest(view: WebView, req: WebResourceRequest): WebResourceResponse? {
                    val u = req.url
                    if (u.host != HOST) return null
                    var path = u.path ?: "/"
                    if (path == "/yt") return search(u.getQueryParameter("q"))
                    if (path == "/") path = "/index.html"
                    if (path.contains("..")) return error(403, "Forbidden")
                    return try {
                        WebResourceResponse(mime(path), "utf-8", context.assets.open("visualstudy$path"))
                    } catch (e: Exception) {
                        error(404, "Not found")
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                    if (req.url.host == HOST) return false
                    // A YouTube link plays here; anything else opens outside.
                    val id = req.url.getQueryParameter("v")
                    if (req.url.host?.contains("youtube.com") == true && id != null && Regex("[\\w-]{11}").matches(id)) {
                        onPlay(VideoItem("https://www.youtube.com/watch?v=$id", "", "", null, 0, -1, null, false))
                        return true
                    }
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, req.url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    return true
                }
            }
            loadUrl("https://$HOST/index.html")
        }
    }

    /** YouTube's search page for [q] (videos only), as Visual Study's engine expects. */
    private fun search(q: String?): WebResourceResponse {
        if (q.isNullOrBlank()) return error(400, "Missing q")
        return try {
            val url = "https://www.youtube.com/results?search_query=" + java.net.URLEncoder.encode(q.trim(), "UTF-8") +
                "&sp=EgIQAQ%253D%253D&hl=en"
            val req = Request.Builder().url(url)
                .header("User-Agent", UA)
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Cookie", "CONSENT=YES+1")
                .build()
            Graph.http.newCall(req).execute().use { res ->
                val body = res.body?.bytes() ?: ByteArray(0)
                WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(body)).apply {
                    setStatusCodeAndReasonPhrase(res.code, if (res.isSuccessful) "OK" else "Error")
                }
            }
        } catch (e: Exception) {
            error(502, "Network error: ${e.message}")
        }
    }

    private fun error(code: Int, msg: String) = WebResourceResponse(
        "text/plain", "utf-8", code, if (code == 404) "Not Found" else "Error",
        mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(msg.toByteArray())
    )

    private fun mime(path: String) = when {
        path.endsWith(".html") -> "text/html"
        path.endsWith(".js") -> "text/javascript"
        path.endsWith(".css") -> "text/css"
        path.endsWith(".svg") -> "image/svg+xml"
        path.endsWith(".png") -> "image/png"
        path.endsWith(".json") -> "application/json"
        else -> "application/octet-stream"
    }
}
