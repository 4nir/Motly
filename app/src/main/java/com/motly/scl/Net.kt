package com.motly.scl

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class HttpError(val code: Int, msg: String) : IOException(msg)

object Net {
    const val API = "https://api-v2.soundcloud.com"
    const val WEB = "https://soundcloud.com"
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private var prefs: SharedPreferences? = null

    @Volatile
    private var cid: String? = null

    fun init(ctx: Context) {
        prefs = ctx.applicationContext.getSharedPreferences("motly", Context.MODE_PRIVATE)
        cid = prefs?.getString("cid", null)
    }

    private fun rawGet(url: String, accept: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 25000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept", accept)
            conn.setRequestProperty("Accept-Language", "ar,en;q=0.8")
            conn.setRequestProperty("Origin", WEB)
            conn.setRequestProperty("Referer", "$WEB/")
            val code = conn.responseCode
            if (code < 200 || code > 299) {
                try { conn.errorStream?.close() } catch (ignored: Exception) {}
                throw HttpError(code, "HTTP $code")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun withCid(url: String, id: String): String {
        if (url.contains("client_id=")) return url
        val sep = if (url.contains("?")) "&" else "?"
        return url + sep + "client_id=" + id
    }

    private fun validate(candidate: String): Boolean {
        return try {
            rawGet("$API/search/tracks?q=a&limit=1&client_id=$candidate", "application/json")
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun accept(candidate: String): String {
        cid = candidate
        prefs?.edit()?.putString("cid", candidate)?.apply()
        return candidate
    }

    @Synchronized
    fun clientId(): String {
        cid?.let { return it }
        val html = rawGet("$WEB/", "text/html")
        val candidates = ArrayList<String>()
        Regex("\"hydratable\"\\s*:\\s*\"apiClient\"\\s*,\\s*\"data\"\\s*:\\s*\\{\\s*\"id\"\\s*:\\s*\"([A-Za-z0-9]+)\"")
            .find(html)?.let { candidates.add(it.groupValues[1]) }
        Regex("client_id[\"']?\\s*[:=]\\s*[\"']([A-Za-z0-9]{24,40})[\"']")
            .find(html)?.let { candidates.add(it.groupValues[1]) }
        Regex("[A-Za-z0-9]{32}").findAll(html).take(8).forEach { candidates.add(it.value) }
        for (c in candidates.distinct()) {
            if (validate(c)) return accept(c)
        }
        val bundles = Regex("src=\"(https://a-v2\\.sndcdn\\.com/assets/[^\"]+\\.js)\"")
            .findAll(html).take(6).map { it.groupValues[1] }.toList()
        for (b in bundles) {
            val js = try {
                rawGet(b, "application/javascript")
            } catch (e: Exception) {
                continue
            }
            val m = Regex("client_id\\s*[:=]\\s*[\"']([A-Za-z0-9]{24,40})[\"']").find(js)
            val c = m?.groupValues?.get(1) ?: continue
            if (validate(c)) return accept(c)
        }
        throw IOException("تعذر الاتصال بسون كلاود")
    }

    fun get(pathOrUrl: String): String {
        val url = if (pathOrUrl.startsWith("http")) pathOrUrl else API + pathOrUrl
        var id = clientId()
        try {
            return rawGet(withCid(url, id), "application/json")
        } catch (e: HttpError) {
            if (e.code == 401 || e.code == 403) {
                cid = null
                prefs?.edit()?.remove("cid")?.apply()
                id = clientId()
                return rawGet(withCid(url, id), "application/json")
            }
            throw e
        }
    }

    fun json(pathOrUrl: String): JSONObject = JSONObject(get(pathOrUrl))

    fun jsonArray(pathOrUrl: String): JSONArray = JSONArray(get(pathOrUrl))

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    fun charts(genre: String, limit: Int): List<Track> {
        val j = json("/charts?kind=trending&genre=${enc(genre)}&limit=$limit")
        val arr = j.optJSONArray("collection") ?: return emptyList()
        val out = ArrayList<Track>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val t = item.optJSONObject("track") ?: continue
            Parse.track(t)?.let { out.add(it) }
        }
        return out
    }

    fun searchTracks(q: String, offset: Int): List<Track> {
        val j = json("/search/tracks?q=${enc(q)}&limit=30&offset=$offset&access=playable,preview,blocked")
        return Parse.tracks(j.optJSONArray("collection"))
    }

    fun searchPlaylists(q: String, offset: Int): List<Playlist> {
        val j = json("/search/playlists?q=${enc(q)}&limit=30&offset=$offset")
        val arr = j.optJSONArray("collection") ?: return emptyList()
        val out = ArrayList<Playlist>()
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let { o -> Parse.playlist(o)?.let { out.add(it) } }
        }
        return out
    }

    fun trackById(id: Long): Track? = Parse.track(json("/tracks/$id?access=playable,preview,blocked"))

    fun playlist(id: Long): Playlist? {
        val j = json("/playlists/$id?representation=full&access=playable,preview,blocked")
        val p = Parse.playlist(j) ?: return null
        val missing = p.tracks.filter { it.streamUrl == null }.map { it.id }.take(120)
        if (missing.isEmpty()) return p
        val found = HashMap<Long, Track>()
        for (chunk in missing.chunked(40)) {
            try {
                val arr = jsonArray("/tracks?ids=${chunk.joinToString(",")}&access=playable,preview,blocked")
                for (t in Parse.tracks(arr)) found[t.id] = t
            } catch (ignored: Exception) {
            }
        }
        if (found.isEmpty()) return p
        return p.copy(tracks = p.tracks.map { found[it.id] ?: it })
    }

    fun streamUri(t: Track): String? {
        val base = t.streamUrl ?: return null
        val sb = StringBuilder(withCid(base, clientId()))
        t.trackAuth?.let { sb.append("&track_authorization=").append(it) }
        return sb.toString()
    }

    fun resolveStream(transcodingUrl: String): String {
        val j = JSONObject(rawGet(transcodingUrl, "application/json"))
        val u = j.optString("url", "")
        if (u.isEmpty()) throw IOException("stream unavailable")
        return u
    }
}
