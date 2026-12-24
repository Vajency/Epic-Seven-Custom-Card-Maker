package com.itusbot.cards

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.Switch
import android.widget.TextView
import java.io.File

// the same look as itu's bot
const val BG = 0xFF0C1227.toInt()
const val PANEL_BG = 0xF20E1A38.toInt()
const val PANEL = 0xFF14244A.toInt()
const val EDGE = 0xFF24395F.toInt()
const val ACCENT = 0xFF3C82F5.toInt()
const val TEXT = 0xFFDBE7FF.toInt()
const val TITLE = 0xFF7FE3F0.toInt()
const val MUTED = 0xFF7F93B8.toInt()
const val GOLD = 0xFFFFD666.toInt()
const val OK = 0xFF7EE2A8.toInt()
const val BAD = 0xFFFF8DA1.toInt()
const val STOP_RED = 0xFFE0566F.toInt()

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.box(color: Int, radius: Int = 16, stroke: Int? = null) = GradientDrawable().apply {
    setColor(color); setCornerRadius(dp(radius).toFloat())
    if (stroke != null) setStroke(dp(1), stroke)
}

fun Context.gradient(from: Int, to: Int, stroke: Int, radius: Int = 14) =
    GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(from, to)).apply {
        setCornerRadius(dp(radius).toFloat()); setStroke(dp(1), stroke)
    }

fun Context.label(t: String, size: Float = 12f, color: Int = TEXT, bold: Boolean = false) = TextView(this).apply {
    text = t; setTextSize(TypedValue.COMPLEX_UNIT_DIP, size); setTextColor(color)
    typeface = if (bold) Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) else Typeface.MONOSPACE
}

/** [color] picks the style: ACCENT = bright blue, STOP_RED = red, anything else = navy. */
fun Context.button(t: String, color: Int, onTap: () -> Unit) = label(t, 14f, Color.WHITE, true).apply {
    gravity = Gravity.CENTER
    setPadding(dp(10), dp(13), dp(10), dp(13))
    val face = when (color) {
        ACCENT -> gradient(0xFF4293FE.toInt(), 0xFF2F6BCB.toInt(), 0xFF7BB4FF.toInt())
        STOP_RED -> gradient(0xFFF06A82.toInt(), 0xFFB83C55.toInt(), 0xFFFF9DB0.toInt())
        else -> gradient(0xFF234078.toInt(), 0xFF17305A.toInt(), 0xFF2F4C80.toInt())
    }
    background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), face, null)
    setOnClickListener { onTap() }
}

/** A label with a pill switch on the right. */
fun Context.toggle(t: String, on: Boolean, change: (Boolean) -> Unit) = Switch(this).apply {
    text = t; setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f); setTextColor(TEXT)
    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
    trackDrawable = box(Color.WHITE, 14).apply { setSize(dp(46), dp(26)) }
    trackTintList = ColorStateList(states, intArrayOf(ACCENT, EDGE))
    thumbDrawable = InsetDrawable(GradientDrawable().apply {
        setShape(GradientDrawable.OVAL); setColor(Color.WHITE); setSize(dp(20), dp(20))
    }, dp(3))
    setPadding(0, dp(6), 0, dp(6))
    isChecked = on
    setOnCheckedChangeListener { _, v -> change(v) }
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
    var lifeLayers: Int
        get() = p.getInt("lifeLayers", 0)
        set(v) = p.edit().putInt("lifeLayers", v).apply()
    var lifeCards: Int
        get() = p.getInt("lifeCards", 0)
        set(v) = p.edit().putInt("lifeCards", v).apply()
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
