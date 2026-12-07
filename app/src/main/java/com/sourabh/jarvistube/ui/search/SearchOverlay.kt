package com.sourabh.jarvistube.ui.search

import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.PlayArrow

import com.sourabh.jarvistube.R
import androidx.compose.ui.res.stringResource
import com.sourabh.jarvistube.ui.common.feedItems
import com.sourabh.jarvistube.ui.common.LoadMoreEffect
import com.sourabh.jarvistube.ui.common.TopicChip
import com.sourabh.jarvistube.ui.shorts.rememberShortsBlockLeft
import com.sourabh.jarvistube.ui.shorts.ShortsGrid
import com.sourabh.jarvistube.ui.shorts.ShortsLocked
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sourabh.jarvistube.TubeViewModel

/** Full-screen search like YouTube's: back arrow + field, then suggestions, then results. */
@Composable
fun SearchOverlay(vm: TubeViewModel, bottomPadding: Dp = 0.dp) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val shortsGrid = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val submitted = vm.submittedQuery
    val showResults = submitted != null && vm.query.trim() == submitted

    // Focus (and the keyboard) only right after you open search: coming back from picture-in-
    // picture or another app redraws this screen, and must not pop the keyboard up again.
    LaunchedEffect(Unit) {
        if (vm.searchWantsFocus && !showResults) requester.requestFocus()
        vm.searchWantsFocus = false
    }

    fun submit(text: String) {
        focus.clearFocus()
        keyboard?.hide()
        vm.submitSearch(text)
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::closeSearch) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            TextField(
                value = vm.query,
                onValueChange = { vm.query = it; vm.updateSuggestions(it) },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_playbook)) },
                trailingIcon = {
                    if (vm.query.isNotEmpty()) {
                        IconButton(onClick = { vm.clearSearch(); vm.suggestions.clear(); requester.requestFocus() }) {
                            Icon(Icons.Rounded.Close, "Clear")
                        }
                    }
                },
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit(vm.query) }),
                modifier = Modifier.weight(1f).focusRequester(requester)
            )
        }

        if (showResults) {
            // Two sections, never mixed. No Shorts section during a study session or lock.
            val shortsOpen = vm.searchShowsShorts && vm.shortsAllowed
            if (vm.shortsAllowed) Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TopicChip("Videos", !shortsOpen) { vm.searchShowsShorts = false }
                TopicChip("Shorts", shortsOpen) { vm.searchShowsShorts = true }
            }
            if (shortsOpen) {
                val blockedFor = rememberShortsBlockLeft()
                if (blockedFor > 0) ShortsLocked(blockedFor)
                else ShortsGrid(
                    vm.shortsResults, shortsGrid, bottomPadding,
                    onRetry = { vm.submitSearch(submitted!!) },
                    onPlay = { v -> vm.openShorts({ vm.shortsResults.items }, v, vm::loadMoreSearchShorts) },
                    onMore = vm::loadMoreSearchShorts,
                    emptyBody = "No Shorts matched this search.",
                    modifier = Modifier.fillMaxSize(),
                    header = {
                        // The whole search as a full-screen reels feed, from the first one.
                        if (vm.shortsResults.items.isNotEmpty()) androidx.compose.material3.Button(
                            onClick = {
                                vm.shortsResults.items.firstOrNull()?.let { first ->
                                    vm.openShorts({ vm.shortsResults.items }, first, vm::loadMoreSearchShorts)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.size(8.dp))
                            Text("Play as reels")
                        }
                    }
                )
            } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding + 24.dp)) {
                vm.searchCorrected?.let { fixed ->
                    item(key = "corrected") {
                        Text(
                            "Showing results for \"$fixed\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
                vm.searchChannel?.let { c ->
                    item(key = "channel:" + c.url) {
                        // The channel you searched for, like YouTube shows it at the top.
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                                .clip(com.sourabh.jarvistube.ui.theme.Corners.large)
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .clickable { vm.openChannel(c.url, c.name) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.sourabh.jarvistube.ui.common.Avatar(c.name, 56, c.avatar)
                            Spacer(Modifier.size(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                if (c.subscribers >= 0) Text(
                                    "${com.sourabh.jarvistube.ui.common.compact(c.subscribers)} subscribers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text("View channel", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                feedItems(vm.results, onRetry = { vm.submitSearch(submitted!!) }, onPlay = vm::play)
            }
            LoadMoreEffect(listState, vm.results.items.size, vm::loadMoreSearch)
            }
        } else {
            // Empty box: your recent searches. Typing: matching past searches, YouTube's
            // suggestions (the part you haven't typed in bold) and the top videos.
            val typed = vm.query.trim()
            val past = if (typed.isEmpty()) vm.recents.toList() else vm.matchingRecents(typed)
            val more = if (typed.isEmpty()) emptyList() else vm.suggestions.filter { sg -> past.none { it.equals(sg, true) } }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomPadding + 24.dp)) {
                if (typed.isEmpty() && past.isNotEmpty()) item(key = "recentHeader") {
                    Text(
                        "Recent searches", style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
                    )
                }
                if (typed.isEmpty() && past.isEmpty()) item(key = "hint") {
                    Text(
                        "Search videos, channels and topics. Your searches show here.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                items(past.map { it to true } + more.map { it to false }, key = { (text, recent) -> "$recent:$text" }) { (text, recent) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { submit(text) }.padding(start = 16.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (recent) Icons.Rounded.History else Icons.Rounded.Search, null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(20.dp))
                        Text(
                            completion(text, typed), Modifier.weight(1f).padding(vertical = 14.dp),
                            style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { vm.query = "$text "; vm.updateSuggestions(text) }) {
                            Icon(Icons.Rounded.NorthWest, "Use as search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (recent) {
                            IconButton(onClick = { vm.removeRecent(text) }) {
                                Icon(Icons.Rounded.Close, "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (typed.isNotEmpty() && vm.quickVideos.isNotEmpty()) {
                    item(key = "videosHeader") {
                        Text(
                            "Top videos", style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                        )
                    }
                    items(vm.quickVideos.distinctBy { it.url }, key = { "qv:" + it.url }) { v ->
                        Row(
                            Modifier.fillMaxWidth().clickable { focus.clearFocus(); keyboard?.hide(); vm.play(v) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.sourabh.jarvistube.ui.common.Thumb(
                                v.thumb, Modifier.size(width = 128.dp, height = 72.dp).clip(com.sourabh.jarvistube.ui.theme.Corners.small)
                            )
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(v.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text(
                                    v.channel, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "how to lea|rn python": what you typed stays plain, the rest is bold, as YouTube shows it. */
@Composable
private fun completion(text: String, typed: String): androidx.compose.ui.text.AnnotatedString =
    androidx.compose.ui.text.buildAnnotatedString {
        val bold = androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        if (typed.isNotEmpty() && text.startsWith(typed, ignoreCase = true)) {
            append(text.substring(0, typed.length))
            pushStyle(bold); append(text.substring(typed.length)); pop()
        } else {
            append(text)
        }
    }
