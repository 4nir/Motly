package com.motly.scl

import org.json.JSONArray
import org.json.JSONObject

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val artwork: String?,
    val durationMs: Long,
    val streamUrl: String?,
    val streamKind: String?,
    val trackAuth: String?,
    val permalink: String?,
    val plays: Long
) {
    val playable: Boolean get() = streamUrl != null
}

data class Playlist(
    val id: Long,
    val title: String,
    val artwork: String?,
    val count: Int,
    val artist: String,
    val tracks: List<Track> = emptyList()
)

object Parse {

    private fun str(o: JSONObject, key: String, def: String): String {
        val v = o.optString(key, "")
        return if (v.isEmpty() || v == "null") def else v
    }

    private fun artOf(o: JSONObject): String? {
        val a = o.optString("artwork_url", "")
        if (a.isNotEmpty() && a != "null") return a.replace("-large", "-t500x500")
        val u = o.optJSONObject("user")?.optString("avatar_url", "") ?: ""
        if (u.isNotEmpty() && u != "null") return u.replace("-large", "-t500x500")
        return null
    }

    fun stream(t: JSONObject): Triple<String, String, String?>? {
        val media = t.optJSONObject("media") ?: return null
        val arr = media.optJSONArray("transcodings") ?: return null
        var hlsSq: String? = null
        var hlsAny: String? = null
        var prog: String? = null
        for (i in 0 until arr.length()) {
            val tr = arr.optJSONObject(i) ?: continue
            val url = tr.optString("url", "")
            if (url.isEmpty()) continue
            val proto = tr.optJSONObject("format")?.optString("protocol", "") ?: ""
            val preset = tr.optString("preset", "")
            if (proto == "hls") {
                if ((preset == "abr_sq" || preset == "aac_160k") && hlsSq == null) hlsSq = url
                if (hlsAny == null) hlsAny = url
            } else if (proto == "progressive" && prog == null) {
                prog = url
            }
        }
        val auth = t.optString("track_authorization", "").let { if (it.isEmpty()) null else it }
        hlsSq?.let { return Triple(it, "hls", auth) }
        hlsAny?.let { return Triple(it, "hls", auth) }
        prog?.let { return Triple(it, "progressive", auth) }
        return null
    }

    fun track(t: JSONObject): Track? {
        if (t.optString("kind", "") == "playlist") return null
        val id = t.optLong("id", 0L)
        if (id == 0L) return null
        val st = stream(t)
        val full = t.optLong("full_duration", 0L)
        val dur = if (full > 0) full else t.optLong("duration", 0L)
        return Track(
            id = id,
            title = str(t, "title", "بدون عنوان"),
            artist = t.optJSONObject("user")?.let { str(it, "username", "") } ?: "",
            artwork = artOf(t),
            durationMs = dur,
            streamUrl = st?.first,
            streamKind = st?.second,
            trackAuth = st?.third,
            permalink = str(t, "permalink_url", ""),
            plays = t.optLong("playback_count", 0L)
        )
    }

    fun tracks(arr: JSONArray?): List<Track> {
        if (arr == null) return emptyList()
        val out = ArrayList<Track>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            track(o)?.let { out.add(it) }
        }
        return out
    }

    fun playlist(p: JSONObject): Playlist? {
        val id = p.optLong("id", 0L)
        if (id == 0L) return null
        return Playlist(
            id = id,
            title = str(p, "title", "قائمة"),
            artwork = artOf(p),
            count = p.optInt("track_count", 0),
            artist = p.optJSONObject("user")?.let { str(it, "username", "") } ?: "",
            tracks = tracks(p.optJSONArray("tracks"))
        )
    }
}
