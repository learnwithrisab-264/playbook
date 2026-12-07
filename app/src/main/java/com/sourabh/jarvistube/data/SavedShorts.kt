package com.sourabh.jarvistube.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * Shorts you saved (the Save button in Shorts), newest first. Kept on the phone and shown in
 * the Shorts tab; each one also goes to your YouTube Watch later.
 */
object SavedShorts {
    private lateinit var p: SharedPreferences
    val items = mutableStateListOf<VideoItem>()

    fun init(context: Context) {
        p = context.getSharedPreferences("saved_shorts", Context.MODE_PRIVATE)
        items.clear()
        runCatching {
            val a = JSONArray(p.getString("items", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                items += VideoItem(
                    url = o.getString("url"), title = o.optString("title"), channel = o.optString("channel"),
                    thumb = o.optString("thumb").ifBlank { null }, durationSec = 0, views = o.optLong("views", -1),
                    uploaded = null, isLive = false, isShort = true
                )
            }
        }
    }

    fun has(url: String) = items.any { it.url == url }

    fun add(v: VideoItem) {
        if (has(v.url)) return
        items.add(0, v.copy(isShort = true))
        save()
    }

    fun remove(url: String) {
        items.removeAll { it.url == url }
        save()
    }

    private fun save() {
        val a = JSONArray()
        items.take(300).forEach {
            a.put(JSONObject().put("url", it.url).put("title", it.title).put("channel", it.channel)
                .put("thumb", it.thumb ?: "").put("views", it.views))
        }
        p.edit().putString("items", a.toString()).apply()
    }
}
