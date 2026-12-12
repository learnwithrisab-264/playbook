package com.sourabh.jarvistube.ui.music

import androidx.compose.material.icons.rounded.Speed
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sourabh.jarvistube.Graph
import com.sourabh.jarvistube.data.MusicCard
import com.sourabh.jarvistube.data.MusicForYou
import com.sourabh.jarvistube.data.MusicVolume
import com.sourabh.jarvistube.data.VideoItem
import com.sourabh.jarvistube.ui.common.Thumb
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- Player ⋮ menu

/** ⋮ in the music player: Even volume and the sleep timer. */
@Composable
internal fun MusicPlayerMenu() {
    var open by remember { mutableStateOf(false) }
    var sleep by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(false) }
    val controller = Graph.player
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Color.White) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Even volume")
                        Text("Every song at the same loudness", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Equalizer, null) },
                trailingIcon = { Switch(checked = MusicVolume.enabled, onCheckedChange = { MusicVolume.update(it) }) },
                onClick = { MusicVolume.update(!MusicVolume.enabled) }
            )
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Playback speed")
                        Text(speedLabel(controller.player.playbackParameters.speed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Speed, null) },
                onClick = { open = false; speed = true }
            )
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Sleep timer")
                        if (controller.sleepEndAt > 0) Text(
                            "Stops in ${sleepLeft(controller.sleepEndAt)}",
                            style = MaterialTheme.typography.bodySmall, color = SpotGreen
                        )
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Bedtime, null) },
                onClick = { open = false; sleep = true }
            )
        }
    }
    if (sleep) SleepTimerDialog(onDismiss = { sleep = false })
    if (speed) SpeedDialog(onDismiss = { speed = false })
}

private fun speedLabel(x: Float) = (if (x % 1f == 0f) "${x.toInt()}" else "$x") + "x" + if (x == 1f) " (normal)" else ""

/** Song speed, from 0.5x to 2x. */
@Composable
private fun SpeedDialog(onDismiss: () -> Unit) {
    val player = Graph.player.player
    val now = player.playbackParameters.speed
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Speed, null) },
        title = { Text("Playback speed") },
        text = {
            Column {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { x ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { player.setPlaybackSpeed(x); onDismiss() }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.RadioButton(selected = now == x, onClick = { player.setPlaybackSpeed(x); onDismiss() })
                        Spacer(Modifier.width(8.dp))
                        Text(speedLabel(x), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private fun sleepLeft(endAt: Long): String {
    val m = ((endAt - System.currentTimeMillis()) / 60_000).coerceAtLeast(0)
    return if (m < 1) "less than a minute" else "$m min"
}

/** Stop the music after a while, or at the end of the song. */
@Composable
private fun SleepTimerDialog(onDismiss: () -> Unit) {
    val controller = Graph.player
    val options = listOf(5, 10, 15, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Bedtime, null) },
        title = { Text("Sleep timer") },
        text = {
            Column {
                options.forEach { m ->
                    Text(
                        "$m minutes", style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .clickable { controller.setSleepTimer(m); onDismiss() }.padding(vertical = 12.dp, horizontal = 4.dp)
                    )
                }
                Text(
                    "End of this song", style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                        // Minutes, rounded up, until the song ends.
                        val left = (controller.player.duration - controller.player.currentPosition).coerceAtLeast(0)
                        controller.setSleepTimer(((left + 59_999) / 60_000).toInt().coerceAtLeast(1))
                        onDismiss()
                    }.padding(vertical = 12.dp, horizontal = 4.dp)
                )
            }
        },
        confirmButton = {
            if (controller.sleepEndAt > 0) TextButton(onClick = { controller.setSleepTimer(0); onDismiss() }) { Text("Turn off timer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------------------------------------------------------------- Search

/**
 * Under the Music search box, like Spotify's and YouTube Music's: while you type, the songs you
 * probably mean (one tap plays), the artist, and fixed spellings; with an empty box, your recent
 * searches.
 */
@Composable
internal fun MusicSuggestions(query: String, onSearch: (String) -> Unit, onPlay: (VideoItem, List<VideoItem>) -> Unit) {
    val q = query.trim()
    if (q.isEmpty()) {
        val recent = com.sourabh.jarvistube.data.YtMusic.recent
        if (recent.isEmpty()) return
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Recent searches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            recent.take(8).forEach { r ->
                Row(Modifier.fillMaxWidth().clickable { onSearch(r) }.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(r, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { com.sourabh.jarvistube.data.YtMusic.forget(r) }) {
                        Icon(Icons.Rounded.Close, "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        return
    }
    val found by produceState<com.sourabh.jarvistube.data.MusicSuggest?>(null, q) {
        delay(150) // wait for a pause in typing
        value = runCatching { com.sourabh.jarvistube.data.YtMusic.suggest(q) }.getOrNull()
    }
    val f = found ?: return
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        f.songs.forEach { s -> SongRow(s, onClick = { com.sourabh.jarvistube.data.YtMusic.remember(q); onPlay(s, f.songs) }) }
        f.artists.forEach { (name, art) ->
            Row(
                Modifier.fillMaxWidth().clickable { com.sourabh.jarvistube.data.YtMusic.remember(name); MusicUi.artist = name }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Thumb(art, Modifier.size(52.dp).clip(CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Artist", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        f.texts.forEach { t ->
            Row(Modifier.fillMaxWidth().clickable { onSearch(t) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(t, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Search results like Spotify's: Songs (best match first), Artists, Albums and Playlists.
 * Albums and playlists open as song lists; artists open their page.
 */
@Composable
internal fun MusicSearchPage(
    query: String,
    bottomPadding: Dp,
    onBack: () -> Unit,
    openWith: (String, suspend () -> List<VideoItem>) -> Unit
) {
    val context = LocalContext.current
    var tab by rememberSaveable(query) { mutableStateOf(0) }
    val tabs = listOf("Songs", "Artists", "Albums", "Playlists")
    BackHandler(enabled = !MusicUi.playerOpen && MusicUi.artist == null, onBack = onBack)
    val songs by produceState<List<VideoItem>?>(null, query) { value = runCatching { MusicForYou.searchSongs(query) }.getOrDefault(emptyList()) }
    val cards by produceState<List<MusicCard>?>(null, query, tab) {
        value = null
        value = runCatching {
            when (tab) {
                1 -> MusicForYou.searchArtists(query)
                2 -> MusicForYou.searchAlbums(query)
                3 -> MusicForYou.searchPlaylists(query)
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = bottomPadding + 16.dp)) {
        item {
            Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text("“$query”", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(tabs) { i, t -> FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(t) }) }
            }
        }
        val loading = if (tab == 0) songs == null else cards == null
        if (loading) item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        else if (tab == 0) {
            val list = songs.orEmpty()
            if (list.isEmpty()) item { Text("No songs found.", modifier = Modifier.padding(24.dp)) }
            items(list.distinctBy { it.url }, key = { "s:" + it.url }) { s -> SongRow(s, onClick = { playSong(context, s, list, "“$query”") }) }
        } else {
            val list = cards.orEmpty()
            if (list.isEmpty()) item { Text("Nothing found.", modifier = Modifier.padding(24.dp)) }
            items(list, key = { "c:" + it.title + (it.playlistId ?: "") }) { c ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (tab == 1) MusicUi.artist = c.title
                        else openWith(c.title) { MusicForYou.open(c) }
                    }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Artists in a circle, albums and playlists square, like Spotify.
                    Thumb(c.art, Modifier.size(56.dp).clip(if (tab == 1) CircleShape else RoundedCornerShape(4.dp)))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(c.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
