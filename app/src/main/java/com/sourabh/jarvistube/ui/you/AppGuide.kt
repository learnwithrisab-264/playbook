package com.sourabh.jarvistube.ui.you

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** One area of the app and what you can do there. */
private class GuideSection(val icon: ImageVector, val title: String, val points: List<String>)

private val GUIDE = listOf(
    GuideSection(Icons.Rounded.Home, "Home", listOf(
        "Recommendations from your YouTube account and the topics you choose (Settings › Feed and topics).",
        "Search with smart suggestions and your recent searches.",
        "Continue watching: the video you left halfway, one tap to carry on.",
        "Pull down to refresh."
    )),
    GuideSection(Icons.Rounded.PlayCircle, "Watching videos", listOf(
        "No ads; sponsor segments are skipped by themselves.",
        "Best picture: AV1 / VP9 and clear Opus sound; pick a quality with HQ.",
        "Double-tap the sides to go back or forward 10 s; drag the bar to jump.",
        "Speed, captions with spoken-word highlight, volume Boost, loop and queue.",
        "Floating player while you browse, picture-in-picture, background play.",
        "Download videos or just the sound to watch offline.",
        "When a video ends it stops, with a Replay button. Nothing plays on its own."
    )),
    GuideSection(Icons.Rounded.Whatshot, "Shorts", listOf(
        "Tap to pause; hold the left or right edge for 2×.",
        "Drag the line at the bottom or double-tap the sides to move in a Short.",
        "Quality, Comments, Captions, Save (one tap to Watch later) and Share at the top.",
        "Choose channels for your Shorts; similar channels are suggested for you."
    )),
    GuideSection(Icons.Rounded.Subscriptions, "My Feed", listOf(
        "Only the channels you choose (My Channels), newest first. No algorithm."
    )),
    GuideSection(Icons.Rounded.LibraryMusic, "Music", listOf(
        "A Spotify-style player for songs from YouTube Music, sound only.",
        "Made for you mixes that change every time you open the tab.",
        "Synced lyrics, liked songs, playlists, offline downloads, artist pages.",
        "Sleep timer, song speed, Even volume and your Year in music."
    )),
    GuideSection(Icons.Rounded.Lightbulb, "Visual Study", listOf(
        "Type a doubt or paste a JEE question: the best animated explanation is found for you.",
        "📷 Photo of a question: it reads the question and searches it.",
        "Chapters, interactive simulations and \"what you need first\" for each concept.",
        "Visual Study mode and lock (Settings › Visual Study) to study without distractions."
    )),
    GuideSection(Icons.Rounded.School, "Saved (study tools)", listOf(
        "Study plan for today and the week, focus sessions and the Study Session lock.",
        "Daily limits and a scheduled focus time."
    )),
    GuideSection(Icons.Rounded.AccountCircle, "You", listOf(
        "History and your YouTube history, playlists, subscriptions and downloads.",
        "Several Google accounts; switch any time."
    )),
    GuideSection(Icons.Rounded.Tune, "Sidebar and data", listOf(
        "The sidebar: swipe the thin bar on the left edge (or tap it). Your tabs, Search and Settings slide over the app; Menu shows Downloads, History, Saved and switches.",
        "Low data mode: lower quality, lighter pictures and no preloading, automatic on mobile data."
    )),
)

/** Settings › What this app can do: every area, in plain words. */
fun LazyListScope.appGuideItems() {
    GUIDE.forEach { s ->
        item(key = "guide:" + s.title) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(s.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.size(12.dp))
                    Text(s.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.size(8.dp))
                s.points.forEach { p ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text("•", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
                        Text(p, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
