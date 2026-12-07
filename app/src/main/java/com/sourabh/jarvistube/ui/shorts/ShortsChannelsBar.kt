package com.sourabh.jarvistube.ui.shorts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sourabh.jarvistube.data.ChannelRef
import com.sourabh.jarvistube.data.ShortsChannels
import com.sourabh.jarvistube.ui.common.Avatar
import kotlinx.coroutines.launch

/**
 * Above the Shorts grid: the channels your Shorts come from (tap ✕ to drop one, + to add), and
 * channels that make the same kind of Shorts, one tap to add.
 */
@Composable
fun ShortsChannelsBar(onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    // Suggestions follow your channels: found again whenever the list changes.
    LaunchedEffect(ShortsChannels.chosen.size) {
        if (ShortsChannels.chosen.isNotEmpty()) ShortsChannels.refreshSimilar()
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            if (ShortsChannels.chosen.isEmpty()) "Pick channels for your Shorts" else "Your Shorts channels",
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
            item { AddChip { adding = true } }
            items(ShortsChannels.chosen.distinctBy { it.url }, key = { "c:" + it.url }) { c ->
                ChannelChip(c, trailing = Icons.Rounded.Close, chosen = true) { ShortsChannels.remove(c); onChanged() }
            }
        }
        if (ShortsChannels.chosen.isNotEmpty() && (ShortsChannels.similar.isNotEmpty() || ShortsChannels.similarLoading)) {
            Text(
                "Similar channels",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                if (ShortsChannels.similarLoading && ShortsChannels.similar.isEmpty()) item {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                }
                items(ShortsChannels.similar.distinctBy { it.url }, key = { "s:" + it.url }) { c ->
                    ChannelChip(c, trailing = Icons.Rounded.Add, chosen = false) { ShortsChannels.add(c); onChanged() }
                }
            }
        }
    }
    if (adding) AddChannelDialog(onAdd = { ShortsChannels.add(it); onChanged() }, onDismiss = { adding = false })
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(4.dp))
        Text("Add", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ChannelChip(c: ChannelRef, trailing: androidx.compose.ui.graphics.vector.ImageVector, chosen: Boolean, onTrailing: () -> Unit) {
    Row(
        Modifier.clip(CircleShape)
            .background(if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onTrailing)
            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(c.name, 28, c.avatar)
        Spacer(Modifier.size(6.dp))
        Text(c.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 4.dp))
        Icon(trailing, if (chosen) "Remove ${c.name}" else "Add ${c.name}", modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun AddChannelDialog(onAdd: (ChannelRef) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val found = remember { mutableStateListOf<Pair<ChannelRef, Long>>() }
    fun go() {
        if (q.isBlank()) return
        busy = true
        scope.launch {
            found.clear()
            found += runCatching { ShortsChannels.searchWithSubs(q.trim()) }.getOrDefault(emptyList()).take(15)
            busy = false
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a channel to Shorts") },
        text = {
            Column {
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    placeholder = { Text("Channel name or @handle") },
                    trailingIcon = { Icon(Icons.Rounded.Search, "Search", Modifier.clickable { go() }) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { go() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                if (busy) Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(found, key = { it.first.url }) { (c, subs) ->
                        val added = ShortsChannels.chosen.any { it.url == c.url }
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = !added) { onAdd(c) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(c.name, 36, c.avatar)
                            Spacer(Modifier.size(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (subs > 0) Text(
                                    when { subs >= 1_000_000 -> "%.1fM".format(subs / 1e6); subs >= 1_000 -> "${subs / 1000}K"; else -> "$subs" } + " subscribers",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(if (added) "Added" else "Add", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

/** "Saved Shorts": the ones you saved, newest first, one tap to watch them in a row. */
@Composable
fun SavedShortsRow(onPlay: (com.sourabh.jarvistube.data.VideoItem) -> Unit) {
    val saved = com.sourabh.jarvistube.data.SavedShorts.items
    if (saved.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(
            "Saved Shorts · ${saved.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
            items(saved.distinctBy { it.url }, key = { "saved:" + it.url }) { v ->
                Box(Modifier.size(width = 108.dp, height = 192.dp).clip(MaterialTheme.shapes.medium).clickable { onPlay(v) }) {
                    com.sourabh.jarvistube.ui.common.Thumb(v.thumb, Modifier.fillMaxWidth().heightIn(min = 192.dp))
                    Text(
                        v.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.align(Alignment.BottomStart)
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f))
                            .fillMaxWidth().padding(6.dp)
                    )
                }
            }
        }
    }
}
