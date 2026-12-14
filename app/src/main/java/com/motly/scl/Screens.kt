package com.motly.scl

import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject

interface Refreshable {
    fun refresh()
}

fun trackRow(act: MainActivity, t: Track, onPlay: () -> Unit): Row = Row(
    title = t.title,
    subtitle = t.artist,
    art = t.artwork,
    badge = if (t.playable) fmtTime(t.durationMs) else "محمي",
    onClick = {
        if (t.playable) onPlay() else act.toast("المقطع ده محمي ومش متاح للتشغيل")
    }
)

fun headerRow(act: MainActivity, text: String, action: View? = null): LinearLayout {
    val row = LinearLayout(act).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(act.dp(16), act.dp(14), act.dp(16), act.dp(8))
    }
    val t = label(act, text, 21f, Theme.TEXT, true)
    row.addView(t, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    if (action != null) row.addView(action)
    return row
}

class HomeScreen(private val act: MainActivity) : Refreshable {
    val view = LinearLayout(act)
    private val body = ListBody(act)
    private val chipRow = LinearLayout(act)
    private val chips = ArrayList<TextView>()
    private var selected = 0

    private val options = listOf(
        "الترند" to "",
        "راب" to "راب",
        "مهرجانات" to "مهرجانات",
        "لو فاي" to "lofi",
        "إلكتروني" to "electronic",
        "عربي" to "عربي"
    )

    init {
        view.orientation = LinearLayout.VERTICAL
        view.setBackgroundColor(Theme.BG)
        val settings = icon(act, R.drawable.ic_settings, Theme.DIM, 22)
        settings.setOnClickListener { act.push(SettingsScreen(act).view) }
        val sp = LinearLayout.LayoutParams(act.dp(36), act.dp(36))
        settings.layoutParams = sp
        view.addView(headerRow(act, "الرئيسية", settings))

        val scroller = android.widget.HorizontalScrollView(act)
        scroller.isHorizontalScrollBarEnabled = false
        chipRow.orientation = LinearLayout.HORIZONTAL
        chipRow.setPadding(act.dp(12), 0, act.dp(12), act.dp(8))
        scroller.addView(chipRow)
        view.addView(scroller, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        for ((i, o) in options.withIndex()) {
            val chip = TextView(act)
            chip.text = o.first
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            chip.setPadding(act.dp(14), act.dp(7), act.dp(14), act.dp(7))
            chip.isClickable = true
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.rightMargin = act.dp(8)
            chipRow.addView(chip, lp)
            chips.add(chip)
            chip.setOnClickListener {
                selected = i
                paintChips()
                load()
            }
        }
        paintChips()

        view.addView(body.view, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        load()
    }

    private fun paintChips() {
        for ((i, c) in chips.withIndex()) {
            val on = i == selected
            c.setTextColor(if (on) Theme.BG else Theme.TEXT)
            c.background = rounded(if (on) Theme.ACCENT else Theme.SURFACE2, 16, act)
        }
    }

    fun load() {
        val q = options[selected].second
        act.loadAsync(body, "مفيش نتايج") {
            val tracks = if (q.isEmpty()) Net.charts("soundcloud:genres:all-music", 40)
            else Net.searchTracks(q, 0)
            tracks.map { t -> trackRow(act, t) { act.playQueue(tracks, t.id) } }
        }
    }

    override fun refresh() = load()
}

class SearchScreen(private val act: MainActivity) : Refreshable {
    val view = LinearLayout(act)
    private val body = ListBody(act)
    private val input = EditText(act)
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var mode = 0
    private val tabs = ArrayList<TextView>()

    init {
        view.orientation = LinearLayout.VERTICAL
        view.setBackgroundColor(Theme.BG)

        input.hint = "ابحث عن مقطع أو فنان أو قائمة"
        input.setTextColor(Theme.TEXT)
        input.setHintTextColor(Theme.DIM)
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        input.setSingleLine(true)
        input.imeOptions = EditorInfo.IME_ACTION_SEARCH
        input.setPadding(act.dp(16), act.dp(10), act.dp(16), act.dp(10))
        input.background = rounded(Theme.SURFACE2, 20, act)
        val ip = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        ip.leftMargin = act.dp(16)
        ip.rightMargin = act.dp(16)
        ip.topMargin = act.dp(14)
        view.addView(input, ip)

        val row = LinearLayout(act)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(act.dp(16), act.dp(10), act.dp(16), act.dp(6))
        for (i in 0..1) {
            val t = TextView(act)
            t.text = if (i == 0) "مقاطع" else "قوائم التشغيل"
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            t.setPadding(act.dp(14), act.dp(7), act.dp(14), act.dp(7))
            t.isClickable = true
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.rightMargin = act.dp(8)
            row.addView(t, lp)
            tabs.add(t)
            val index = i
            t.setOnClickListener {
                mode = index
                paintTabs()
                run()
            }
        }
        view.addView(row)
        paintTabs()

        view.addView(body.view, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                pending?.let { handler.removeCallbacks(it) }
                val r = Runnable { run() }
                pending = r
                handler.postDelayed(r, 500)
            }
        })
    }

    private fun paintTabs() {
        for ((i, t) in tabs.withIndex()) {
            val on = i == mode
            t.setTextColor(if (on) Theme.BG else Theme.TEXT)
            t.background = rounded(if (on) Theme.ACCENT else Theme.SURFACE2, 16, act)
        }
    }

    override fun refresh() {}

    fun run() {
        val q = input.text.toString().trim()
        if (q.isEmpty()) {
            body.show(emptyList(), "اكتب حاجة في البحث")
            return
        }
        act.loadAsync(body, "مفيش نتايج") {
            if (mode == 0) {
                val tracks = Net.searchTracks(q, 0)
                tracks.map { t -> trackRow(act, t) { act.playQueue(tracks, t.id) } }
            } else {
                Net.searchPlaylists(q, 0).map { p ->
                    Row(p.title, p.artist, p.artwork, "${p.count} مقطع") {
                        act.push(PlaylistScreen(act, p.id, p.title).view)
                    }
                }
            }
        }
    }
}

class LibraryScreen(private val act: MainActivity) : Refreshable {
    val view = LinearLayout(act)
    private val body = ListBody(act)
    private val count = TextView(act)

    init {
        view.orientation = LinearLayout.VERTICAL
        view.setBackgroundColor(Theme.BG)
        count.setTextColor(Theme.DIM)
        count.textSize = 12.5f
        count.text = "امسح"
        count.setPadding(act.dp(10), act.dp(6), act.dp(10), act.dp(6))
        count.isClickable = true
        count.setOnClickListener {
            Store.clearHistory()
            refresh()
            act.toast("اتمسح السجل")
        }
        view.addView(headerRow(act, "مكتبتي", count))
        view.addView(body.view, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        refresh()
    }

    override fun refresh() {
        val items = Store.history()
        val rows = items.map { o ->
            val id = o.optLong("id", 0L)
            val title = o.optString("title", "")
            val artist = o.optString("artist", "")
            val art = o.optString("art", "").let { if (it.isEmpty()) null else it }
            val dur = o.optLong("dur", 0L)
            Row(title, artist, art, fmtTime(dur)) {
                act.loadAndPlay(id, title)
            }
        }
        body.show(rows, "لسه مسمعتش حاجة، ابدأ من الرئيسية")
    }
}

class PlaylistScreen(
    private val act: MainActivity,
    private val playlistId: Long,
    private val titleHint: String
) {
    val view = LinearLayout(act)
    private val body = ListBody(act)
    private val art = ImageView(act)
    private val name = TextView(act)
    private val meta = TextView(act)
    private val playAll = TextView(act)
    private var tracks: List<Track> = emptyList()

    init {
        view.orientation = LinearLayout.VERTICAL
        view.setBackgroundColor(Theme.BG)

        val top = LinearLayout(act)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(act.dp(8), act.dp(10), act.dp(8), act.dp(4))
        val back = icon(act, R.drawable.ic_back, Theme.TEXT, 22)
        back.setOnClickListener { act.back() }
        top.addView(back, LinearLayout.LayoutParams(act.dp(40), act.dp(40)))
        view.addView(top)

        val head = LinearLayout(act)
        head.orientation = LinearLayout.HORIZONTAL
        head.setPadding(act.dp(16), act.dp(4), act.dp(16), act.dp(10))
        art.layoutParams = LinearLayout.LayoutParams(act.dp(96), act.dp(96))
        art.scaleType = ImageView.ScaleType.CENTER_CROP
        art.setBackgroundColor(Theme.SURFACE2)
        head.addView(art)

        val col = LinearLayout(act)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(act.dp(14), 0, 0, 0)
        name.setTextColor(Theme.TEXT)
        name.textSize = 17f
        name.setTypeface(name.typeface, Typeface.BOLD)
        name.maxLines = 2
        name.ellipsize = android.text.TextUtils.TruncateAt.END
        name.text = titleHint
        meta.setTextColor(Theme.DIM)
        meta.textSize = 12.5f
        meta.text = "بيتحمّل..."
        playAll.text = "شغّل الكل"
        playAll.setTextColor(Theme.BG)
        playAll.textSize = 13f
        playAll.setPadding(act.dp(16), act.dp(8), act.dp(16), act.dp(8))
        playAll.background = rounded(Theme.ACCENT, 18, act)
        playAll.isClickable = true
        playAll.setOnClickListener {
            if (tracks.isNotEmpty()) act.playQueue(tracks, tracks.first().id)
        }
        val pap = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        pap.topMargin = act.dp(10)
        col.addView(name)
        col.addView(meta)
        col.addView(playAll, pap)
        head.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        view.addView(head)

        view.addView(body.view, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        body.loading(true)
        Thread {
            try {
                val p = Net.playlist(playlistId)
                act.runOnUiThread {
                    if (p == null) {
                        body.show(emptyList(), "مش قادر أفتح القائمة")
                        return@runOnUiThread
                    }
                    tracks = p.tracks
                    name.text = p.title
                    meta.text = "${p.tracks.size} مقطع · ${p.artist}"
                    Art.load(p.artwork, art)
                    body.show(p.tracks.map { t ->
                        trackRow(act, t) { act.playQueue(p.tracks, t.id) }
                    }, "القائمة فاضية")
                }
            } catch (e: Exception) {
                act.runOnUiThread { body.show(emptyList(), "مشكلة في الاتصال، جرب تاني") }
            }
        }.start()
    }
}

class SettingsScreen(private val act: MainActivity) {
    val view = LinearLayout(act)

    init {
        view.orientation = LinearLayout.VERTICAL
        view.setBackgroundColor(Theme.BG)
        val top = LinearLayout(act)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.setPadding(act.dp(8), act.dp(10), act.dp(8), act.dp(4))
        val back = icon(act, R.drawable.ic_back, Theme.TEXT, 22)
        back.setOnClickListener { act.back() }
        top.addView(back, LinearLayout.LayoutParams(act.dp(40), act.dp(40)))
        view.addView(top)
        view.addView(headerRow(act, "الإعدادات"))

        view.addView(settingLine("نسخة التطبيق", "1.0.0"))
        view.addView(settingLine("المصدر", "SoundCloud"))
        view.addView(settingLine("التشغيل في الخلفية", "شغال"))

        val about = TextView(act)
        about.setTextColor(Theme.DIM)
        about.textSize = 13f
        about.setLineSpacing(act.dp(4).toFloat(), 1f)
        about.setPadding(act.dp(16), act.dp(16), act.dp(16), act.dp(16))
        about.text = "مشغل ساوند كلاود خفيف للأندرويد. بيدور على المقاطع ويشغلها من ساوند كلاود مباشرة، ومن غير إعلانات جوه التطبيق."
        view.addView(about)

        val clear = TextView(act)
        clear.text = "مسح سجل الاستماع"
        clear.setTextColor(Theme.ACCENT)
        clear.textSize = 14f
        clear.setPadding(act.dp(16), act.dp(12), act.dp(16), act.dp(12))
        clear.isClickable = true
        clear.setOnClickListener {
            Store.clearHistory()
            act.toast("اتمسح السجل")
        }
        view.addView(clear)
    }

    private fun settingLine(k: String, v: String): LinearLayout {
        val row = LinearLayout(act)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(act.dp(16), act.dp(14), act.dp(16), act.dp(14))
        val a = label(act, k, 14.5f, Theme.TEXT)
        val b = label(act, v, 13f, Theme.DIM)
        row.addView(a, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(b)
        return row
    }
}
