package com.motly.scl

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

class MainActivity : Activity() {

    var controller: MediaController? = null
        private set

    private lateinit var content: FrameLayout
    private lateinit var chrome: LinearLayout
    private lateinit var barArt: ImageView
    private lateinit var barTitle: TextView
    private lateinit var barArtist: TextView
    private lateinit var barPlay: ImageView
    private val tabIcons = ArrayList<ImageView>()
    private val tabLabels = ArrayList<TextView>()
    private val screens = arrayOfNulls<View>(3)

    private class Entry(val v: View, val full: Boolean)
    private val stack = ArrayList<Entry>()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refreshBar()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val i = controller?.currentMediaItemIndex ?: -1
            PlayerHub.queue.getOrNull(i)?.let { Store.addHistory(it) }
            refreshBar()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Net.init(this)
        Store.init(this)

        val root = FrameLayout(this)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        root.setBackgroundColor(Theme.BG)

        chrome = LinearLayout(this)
        chrome.orientation = LinearLayout.VERTICAL

        content = FrameLayout(this)
        chrome.addView(content, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        chrome.addView(buildBar(), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(60)))
        chrome.addView(buildNav(), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(58)))

        root.addView(chrome, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }

        connect()
        selectTab(0)
    }

    private fun buildBar(): LinearLayout {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(12), dp(6), dp(12), dp(6))
        bar.setBackgroundColor(Theme.SURFACE)
        bar.isClickable = true
        bar.setOnClickListener { openPlayer() }

        barArt = ImageView(this)
        barArt.scaleType = ImageView.ScaleType.CENTER_CROP
        barArt.setBackgroundColor(Theme.SURFACE2)
        bar.addView(barArt, LinearLayout.LayoutParams(dp(44), dp(44)))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(12), 0, dp(8), 0)
        barTitle = label(this, "مفيش حاجة بتشتغل", 13.5f, Theme.TEXT, true)
        barArtist = label(this, "دوس على أي مقطع تسمعه", 11.5f, Theme.DIM)
        col.addView(barTitle)
        col.addView(barArtist)
        bar.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        barPlay = icon(this, R.drawable.ic_play, Theme.TEXT, 24)
        barPlay.setOnClickListener { toggle() }
        bar.addView(barPlay, LinearLayout.LayoutParams(dp(40), dp(40)))

        val next = icon(this, R.drawable.ic_next, Theme.TEXT, 22)
        next.setOnClickListener { controller?.seekToNextMediaItem() }
        bar.addView(next, LinearLayout.LayoutParams(dp(40), dp(40)))
        return bar
    }

    private fun buildNav(): LinearLayout {
        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.setBackgroundColor(Theme.SURFACE)
        nav.gravity = Gravity.CENTER_VERTICAL
        val defs = listOf(
            Triple(R.drawable.ic_home, "الرئيسية", 0),
            Triple(R.drawable.ic_search, "بحث", 1),
            Triple(R.drawable.ic_library, "مكتبتي", 2)
        )
        for (d in defs) {
            val tab = LinearLayout(this)
            tab.orientation = LinearLayout.VERTICAL
            tab.gravity = Gravity.CENTER
            tab.isClickable = true
            val ic = icon(this, d.first, Theme.DIM, 21)
            val lb = label(this, d.second, 10.5f, Theme.DIM)
            lb.gravity = Gravity.CENTER
            tab.addView(ic)
            tab.addView(lb)
            tab.setOnClickListener { selectTab(d.third) }
            nav.addView(tab, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            tabIcons.add(ic)
            tabLabels.add(lb)
        }
        return nav
    }

    fun selectTab(i: Int) {
        var v = screens[i]
        if (v == null) {
            v = when (i) {
                0 -> HomeScreen(this).view
                1 -> SearchScreen(this).view
                else -> LibraryScreen(this).view
            }
            screens[i] = v
        }
        if (i != 0) (v as? Refreshable)?.refresh()
        stack.clear()
        stack.add(Entry(v, false))
        showTop()
        paintTabs(i)
    }

    private fun paintTabs(selected: Int) {
        for (i in tabIcons.indices) {
            val on = i == selected
            tabIcons[i].setColorFilter(if (on) Theme.ACCENT else Theme.DIM)
            tabLabels[i].setTextColor(if (on) Theme.ACCENT else Theme.DIM)
        }
    }

    private fun showTop() {
        if (stack.isEmpty()) return
        val e = stack[stack.size - 1]
        content.removeAllViews()
        content.addView(e.v, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        chrome.visibility = if (e.full) View.GONE else View.VISIBLE
    }

    fun push(v: View, full: Boolean = false) {
        stack.add(Entry(v, full))
        showTop()
    }

    fun back() {
        if (stack.size > 1) {
            stack.removeAt(stack.size - 1)
            showTop()
        }
    }

    private fun openPlayer() {
        push(PlayerScreen(this).view, true)
    }

    override fun onBackPressed() {
        if (stack.size > 1) back() else super.onBackPressed()
    }

    private fun connect() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener({
            try {
                val c = future.get()
                controller = c
                c.addListener(listener)
                refreshBar()
            } catch (e: Exception) {
                toast("تعذر تشغيل المشغل")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    fun toggle() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun toItem(t: Track): MediaItem {
        val uri = try {
            Net.streamUri(t) ?: ""
        } catch (e: Exception) {
            ""
        }
        val md = MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist)
        t.artwork?.let { md.setArtworkUri(Uri.parse(it)) }
        return MediaItem.Builder()
            .setMediaId(t.id.toString())
            .setUri(uri)
            .setMimeType(if (t.streamKind == "hls") MimeTypes.APPLICATION_M3U8 else MimeTypes.AUDIO_MPEG)
            .setMediaMetadata(md.build())
            .build()
    }

    fun playQueue(tracks: List<Track>, startId: Long) {
        val playable = tracks.filter { it.playable }
        if (playable.isEmpty()) {
            toast("مفيش مقاطع قابلة للتشغيل هنا")
            return
        }
        val c = controller
        if (c == null) {
            toast("المشغل لسه بيجهز، جرب تاني")
            return
        }
        var idx = playable.indexOfFirst { it.id == startId }
        if (idx < 0) idx = 0
        PlayerHub.queue = playable
        try {
            c.setMediaItems(playable.map { toItem(it) }, idx, 0L)
            c.prepare()
            c.play()
            Store.addHistory(playable[idx])
        } catch (e: Exception) {
            toast("مش قادر يشغل المقطع")
        }
        refreshBar()
    }

    fun loadAndPlay(id: Long, title: String) {
        toast("بيجهز: $title")
        Thread {
            try {
                val t = Net.trackById(id)
                runOnUiThread {
                    if (t == null) toast("المقطع مش متاح") else playQueue(listOf(t), t.id)
                }
            } catch (e: Exception) {
                runOnUiThread { toast("مشكلة في الاتصال، جرب تاني") }
            }
        }.start()
    }

    fun loadAsync(body: ListBody, empty: String, work: () -> List<Row>) {
        body.loading(true)
        Thread {
            try {
                val rows = work()
                runOnUiThread { body.show(rows, empty) }
            } catch (e: Exception) {
                runOnUiThread { body.show(emptyList(), "مشكلة في الاتصال، جرب تاني") }
            }
        }.start()
    }

    private var lastBarArt: String? = null

    fun refreshBar() {
        val c = controller
        val md = c?.currentMediaItem?.mediaMetadata
        barTitle.text = md?.title ?: "مفيش حاجة بتشتغل"
        barArtist.text = md?.artist ?: "دوس على أي مقطع تسمعه"
        barPlay.setImageResource(if (c?.isPlaying == true) R.drawable.ic_pause else R.drawable.ic_play)
        val idx = c?.currentMediaItemIndex ?: -1
        val t = PlayerHub.queue.getOrNull(idx)
        if (t?.artwork != lastBarArt) {
            lastBarArt = t?.artwork
            Art.load(t?.artwork, barArt)
        }
        PlayerHub.fire()
    }

    fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        controller?.let {
            it.removeListener(listener)
            it.release()
        }
        controller = null
        super.onDestroy()
    }
}
