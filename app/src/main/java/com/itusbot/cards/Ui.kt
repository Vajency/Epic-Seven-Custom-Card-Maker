package com.itusbot.cards

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import java.io.File

// the same look as itu's bot
const val BG = 0xF00A1328.toInt()
const val PANEL = 0xFF111F3D.toInt()
const val EDGE = 0xFF1E3A6B.toInt()
const val ACCENT = 0xFF3B82F6.toInt()
const val TEXT = 0xFFDBE7FF.toInt()
const val MUTED = 0xFF7F93B8.toInt()
const val GOLD = 0xFFFFD666.toInt()
const val OK = 0xFF7EE2A8.toInt()
const val BAD = 0xFFFF8DA1.toInt()
const val STOP_RED = 0xFFE0566F.toInt()

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.box(color: Int, radius: Int = 3, stroke: Int? = null) = GradientDrawable().apply {
    setColor(color); setCornerRadius(dp(radius).toFloat())
    if (stroke != null) setStroke(dp(2), stroke)
}

fun Context.label(t: String, size: Float = 12f, color: Int = TEXT, bold: Boolean = false) = TextView(this).apply {
    text = t; setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); setTextColor(color)
    typeface = if (bold) Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) else Typeface.MONOSPACE
}

fun Context.button(t: String, color: Int, onTap: () -> Unit) = label(t, 13f, Color.WHITE, true).apply {
    gravity = Gravity.CENTER
    setPadding(dp(8), dp(10), dp(8), dp(10))
    background = box(color)
    setOnClickListener { onTap() }
}

fun Context.pixel(id: Int) = BitmapDrawable(resources, BitmapFactory.decodeResource(resources, id))
    .apply { isFilterBitmap = false }

/** The imported card and the next layer to draw. */
class Store(private val context: Context) {
    private val p = context.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    private val file = File(context.filesDir, "card.json")

    fun save(json: String) { file.writeText(json); next = 0 }
    fun card(): Card? = try { if (file.exists()) parseCard(file.readText()) else null } catch (_: Exception) { null }

    var next: Int
        get() = p.getInt("next", 0)
        set(v) = p.edit().putInt("next", v).apply()
    var slow: Boolean
        get() = p.getBoolean("slow", false)
        set(v) = p.edit().putBoolean("slow", v).apply()
    var bothSides: Boolean
        get() = p.getBoolean("bothSides", true)
        set(v) = p.edit().putBoolean("bothSides", v).apply()

    fun layout(w: Int, h: Int): Layout {
        val d = Layout.default(w.toDouble(), h.toDouble())
        val s = p.getString("cal_${w}x$h", null)?.split(",")?.map { it.toDouble() } ?: return d
        return d.copy(cardTL = Pt(s[0], s[1]), cardBR = Pt(s[2], s[3]), black = Pt(s[4], s[5]), navy = Pt(s[6], s[7]))
    }

    fun saveLayout(w: Int, h: Int, points: List<Pt>) =
        p.edit().putString("cal_${w}x$h", points.joinToString(",") { "${it.x},${it.y}" }).apply()

    fun resetLayout(w: Int, h: Int) = p.edit().remove("cal_${w}x$h").apply()
}
