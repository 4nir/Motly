package com.motly.scl

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

object Theme {
    const val BG = 0xFF0B0B0D.toInt()
    const val SURFACE = 0xFF16161A.toInt()
    const val SURFACE2 = 0xFF202027.toInt()
    const val ACCENT = 0xFFFF5500.toInt()
    const val TEXT = 0xFFF4F4F6.toInt()
    const val DIM = 0xFF9A9AA3.toInt()
    const val LINE = 0xFF26262C.toInt()
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun rounded(color: Int, radiusDp: Int, ctx: Context): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = ctx.dp(radiusDp).toFloat()
    }

fun label(ctx: Context, text: String, sizeSp: Float, color: Int, bold: Boolean = false): TextView =
    TextView(ctx).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        includeFontPadding = false
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }

fun vspace(ctx: Context, dp: Int): View = View(ctx).apply {
    layoutParams = LinearLayout.LayoutParams(1, ctx.dp(dp))
}

fun hline(ctx: Context): View = View(ctx).apply {
    setBackgroundColor(Theme.LINE)
    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ctx.dp(1))
}

fun icon(ctx: Context, res: Int, tint: Int, sizeDp: Int): android.widget.ImageView =
    android.widget.ImageView(ctx).apply {
        setImageResource(res)
        setColorFilter(tint)
        layoutParams = LinearLayout.LayoutParams(ctx.dp(sizeDp), ctx.dp(sizeDp))
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
    }

fun fmtTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    val m = total / 60
    val s = total % 60
    return if (s < 10) "$m:0$s" else "$m:$s"
}
