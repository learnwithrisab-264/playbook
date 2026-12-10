package com.sourabh.jarvistube.data

/**
 * Takes out only what can't be watched (members-only or paid videos). The study filter that hid
 * music, films and other entertainment is gone: everything shows and plays.
 */
object ContentFilter {
    /** True if the item should never be listed. */
    fun hides(video: VideoItem): Boolean = video.membersOnly

    fun filter(videos: List<VideoItem>): List<VideoItem> = videos.filterNot(::hides)
}
