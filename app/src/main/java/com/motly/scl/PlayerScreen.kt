package com.motly.scl

import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.media3.common.Player

class PlayerScreen(private val act: MainActivity) {
    val view = LinearLayout(act)
    private val art = ImageView(act)
    private val title = TextView(act)
    private val artist = TextView(act)
    private val seek = SeekBar(act)
    private val posText = TextView(act)
    private val durText = TextView(act)
    private val playBtn = ImageView(act)
    private val shuffleBtn = ImageView(act)
    private val repeatBtn = ImageView(act)
    private var dragging = false
    private var lastArt: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, 400)
        }
    }
    private val onChange: () -> Unit = { update() }

    init {
        view.orientation = LinearLayout.VERTICAL
        view.setBackgroundColor(Theme.BG)
        view.setPadding(act.dp(20), act.dp(10), act.dp(20), act.dp(18))

        val top = LinearLayout(act)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        val close = icon(act, R.drawable.ic_close, Theme.TEXT, 22)
        close.setOnClickListener { act.back() }
        top.addView(close, LinearLayout.LayoutParams(act.dp(40), act.dp(40)))
        val nowLabel = TextView(act)
        nowLabel.text = "بيتشغل الآن"
        nowLabel.setTextColor(Theme.DIM)
        nowLabel.textSize = 12f
        nowLabel.gravity = Gravity.CENTER
        top.addView(nowLabel, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val queue = icon(act, R.drawable.ic_queue, Theme.TEXT, 22)
        queue.setOnClickListener { act.push(QueueScreen(act).view) }
        top.addView(queue, LinearLayout.LayoutParams(act.dp(40), act.dp(40)))
        view.addView(top)

        art.scaleType = ImageView.ScaleType.FIT_CENTER
        view.addView(art, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        title.setTextColor(Theme.TEXT)
        title.textSize = 19f
        title.setTypeface(title.typeface, Typeface.BOLD)
        title.maxLines = 2
        title.ellipsize = android.text.TextUtils.TruncateAt.END
        title.gravity = Gravity.CENTER
        title.text = "مفيش حاجة بتشتغل"
        val tp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        tp.topMargin = act.dp(12)
        view.addView(title, tp)

        artist.setTextColor(Theme.DIM)
        artist.textSize = 14f
        artist.gravity = Gravity.CENTER
        artist.maxLines = 1
        val ap = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        ap.topMargin = act.dp(4)
        view.addView(artist, ap)

        val seekRow = LinearLayout(act)
        seekRow.orientation = LinearLayout.HORIZONTAL
        seekRow.gravity = Gravity.CENTER_VERTICAL
        val srp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        srp.topMargin = act.dp(14)
        posText.setTextColor(Theme.DIM)
        posText.textSize = 11f
        posText.text = "0:00"
        durText.setTextColor(Theme.DIM)
        durText.textSize = 11f
        durText.text = "0:00"
        seekRow.addView(posText, LinearLayout.LayoutParams(act.dp(38), LinearLayout.LayoutParams.WRAP_CONTENT))
        seekRow.addView(seek, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        seekRow.addView(durText, LinearLayout.LayoutParams(act.dp(38), LinearLayout.LayoutParams.WRAP_CONTENT))
        durText.gravity = Gravity.END
        view.addView(seekRow, srp)

        val controls = LinearLayout(act)
        controls.orientation = LinearLayout.HORIZONTAL
        controls.gravity = Gravity.CENTER
        val cp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        cp.topMargin = act.dp(10)
        shuffleBtn.setImageResource(R.drawable.ic_shuffle)
        shuffleBtn.setColorFilter(Theme.DIM)
        shuffleBtn.setOnClickListener {
            val c = act.controller ?: return@setOnClickListener
            c.shuffleModeEnabled = !c.shuffleModeEnabled
            update()
        }
        val prev = icon(act, R.drawable.ic_prev, Theme.TEXT, 26)
        prev.setOnClickListener { act.controller?.seekToPreviousMediaItem() }
        playBtn.setImageResource(R.drawable.ic_play)
        playBtn.setColorFilter(Theme.BG)
        playBtn.background = rounded(Theme.ACCENT, 28, act)
        playBtn.setPadding(act.dp(16), act.dp(16), act.dp(16), act.dp(16))
        playBtn.setOnClickListener { act.toggle() }
        val next = icon(act, R.drawable.ic_next, Theme.TEXT, 26)
        next.setOnClickListener { act.controller?.seekToNextMediaItem() }
        repeatBtn.setImageResource(R.drawable.ic_repeat)
        repeatBtn.setColorFilter(Theme.DIM)
        repeatBtn.setOnClickListener {
            val c = act.controller ?: return@setOnClickListener
            c.repeatMode = when (c.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            update()
        }
        controls.addView(shuffleBtn, LinearLayout.LayoutParams(act.dp(34), act.dp(34)))
        val m1 = LinearLayout.LayoutParams(act.dp(52), act.dp(52))
        m1.leftMargin = act.dp(10)
        m1.rightMargin = act.dp(10)
        controls.addView(prev, m1)
        val m2 = LinearLayout.LayoutParams(act.dp(56), act.dp(56))
        m2.leftMargin = act.dp(8)
        m2.rightMargin = act.dp(8)
        controls.addView(playBtn, m2)
        val m3 = LinearLayout.LayoutParams(act.dp(52), act.dp(52))
        m3.leftMargin = act.dp(10)
        m3.rightMargin = act.dp(10)
        controls.addView(next, m3)
        controls.addView(repeatBtn, LinearLayout.LayoutParams(act.dp(34), act.dp(34)))
        view.addView(controls, cp)

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) posText.text = fmtTime(p.toLong())
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {
                dragging = true
            }

            override fun onStopTrackingTouch(sb: SeekBar?) {
                dragging = false
                val p = sb?.progress ?: 0
                act.controller?.seekTo(p.toLong())
            }
        })

        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                PlayerHub.addListener(onChange)
                handler.post(ticker)
            }

            override fun onViewDetachedFromWindow(v: View) {
                PlayerHub.removeListener(onChange)
                handler.removeCallbacks(ticker)
            }
        })
        update()
    }

    private fun update() {
        val c = act.controller
        val idx = c?.currentMediaItemIndex ?: -1
        val t = PlayerHub.queue.getOrNull(idx)
        val md = c?.currentMediaItem?.mediaMetadata
        title.text = md?.title ?: "مفيش حاجة بتشتغل"
        artist.text = md?.artist ?: ""
        if (t?.artwork != lastArt) {
            lastArt = t?.artwork
            Art.load(t?.artwork, art)
        }
        if (!dragging) {
            val d = c?.duration ?: 0L
            if (d > 0 && d < Int.MAX_VALUE.toLong()) {
                seek.max = d.toInt()
                seek.progress = (c?.currentPosition ?: 0L).toInt()
                durText.text = fmtTime(d)
                posText.text = fmtTime(c?.currentPosition ?: 0L)
            }
        }
        playBtn.setImageResource(if (c?.isPlaying == true) R.drawable.ic_pause else R.drawable.ic_play)
        shuffleBtn.setColorFilter(if (c?.shuffleModeEnabled == true) Theme.ACCENT else Theme.DIM)
        val rm = c?.repeatMode ?: Player.REPEAT_MODE_OFF
        repeatBtn.setColorFilter(if (rm != Player.REPEAT_MODE_OFF) Theme.ACCENT else Theme.DIM)
    }
}

class QueueScreen(private val act: MainActivity) {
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
        view.addView(headerRow(act, "قائمة التشغيل"))

        val body = ListBody(act)
        view.addView(body.view, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val cur = act.controller?.currentMediaItemIndex ?: -1
        val rows = PlayerHub.queue.mapIndexed { i, t ->
            Row(
                t.title, t.artist, t.artwork,
                if (i == cur) "شغال" else fmtTime(t.durationMs),
                highlight = i == cur
            ) {
                act.controller?.seekToDefaultPosition(i)
                act.controller?.play()
                act.back()
            }
        }
        body.show(rows, "القائمة فاضية")
    }
}
