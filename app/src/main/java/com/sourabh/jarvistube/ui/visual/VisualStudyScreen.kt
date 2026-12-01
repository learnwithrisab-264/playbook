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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sourabh.jarvistube.Graph
import com.sourabh.jarvistube.TubeViewModel
import com.sourabh.jarvistube.data.VideoItem
import com.sourabh.jarvistube.ui.common.LocalTabActive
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
    val web = remember {
        VisualStudyWeb.create(context, onPlay = { vm.play(it) }, onInWatch = { inWatch = it })
    }
    // Back from a result goes to Visual Study's start page (the player, pages and search come first).
    BackHandler(enabled = active && inWatch && !vm.playerExpanded && vm.pages.isEmpty() && !vm.searchOpen) {
        web.evaluateJavascript("pbBack()", null)
    }
    AndroidView(
        factory = { web },
        modifier = Modifier.fillMaxSize().background(Color(0xFF0E1116)).statusBarsPadding().padding(bottom = bottomPadding)
    )
}

private object VisualStudyWeb {
    const val HOST = "appassets.androidplatform.net"
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36"

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    fun create(context: Context, onPlay: (VideoItem) -> Unit, onInWatch: (Boolean) -> Unit): WebView {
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
                fun play(id: String, title: String, channel: String, thumb: String, seconds: Double, views: Double) {
                    if (!Regex("[\\w-]{11}").matches(id)) return
                    val v = VideoItem(
                        url = "https://www.youtube.com/watch?v=$id",
                        title = title, channel = channel,
                        thumb = thumb.ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" },
                        durationSec = seconds.toLong(), views = views.toLong(),
                        uploaded = null, isLive = false
                    )
                    main.post { onPlay(v) }
                }

                @JavascriptInterface
                fun inWatch(on: Boolean) { main.post { onInWatch(on) } }
            }, "PlayBook")
            webViewClient = object : WebViewClient() {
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
