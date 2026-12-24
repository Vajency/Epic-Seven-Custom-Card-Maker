package com.itusbot.cards

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class Pt(val x: Double, val y: Double) {
    operator fun plus(o: Pt) = Pt(x + o.x, y + o.y)
    operator fun minus(o: Pt) = Pt(x - o.x, y - o.y)
    operator fun times(k: Double) = Pt(x * k, y * k)
    /** Clockwise on screen (y grows downwards). */
    fun rotated(deg: Double): Pt {
        val r = Math.toRadians(deg)
        return Pt(x * cos(r) - y * sin(r), x * sin(r) + y * cos(r))
    }
}

sealed class Step {
    data class Tap(val at: Pt) : Step()
    data class Drag(val path: List<Pt>) : Step()
}

/**
 * Where things are on this screen, in real pixels. Four anchors are enough: two corners of the card,
 * and the first and seventh colour swatch (they fix the position and size of the right-hand panel).
 */
data class Layout(
    val cardTL: Pt, val cardBR: Pt, val black: Pt, val navy: Pt,
    val screenW: Double, val screenH: Double,
) {
    // Reference numbers below were measured on a 2048x946 screenshot.
    private fun panel(x: Double, y: Double): Pt {
        val k = (navy.x - black.x) / (REF_NAVY.x - REF_BLACK.x)
        return black + Pt(x - REF_BLACK.x, y - REF_BLACK.y) * k
    }

    fun shapeTab() = panel(1879.0, 195.0)
    fun shape(index: Int) =
        if (index == 12) panel(1545.0, 690.0)
        else panel(1545.0 + 136.0 * (index % 4), listOf(295.0, 427.0, 556.0)[index / 4])
    fun swatch(index: Int) = panel(1513.5 + 78.75 * (index % 7), 390.0 + 75.0 * (index / 7))
    fun opacity(percent: Int) = panel(1911.0 - (100 - percent) * 3.02, 691.0)
    /** Left edge of the right-hand panel: resize drags stay left of it. */
    fun panelLeft() = panel(1450.0, 390.0).x

    /** Screen pixels per card unit. */
    val unit get() = (cardBR.x - cardTL.x) / CARD_W
    fun card(x: Double, y: Double) = Pt(cardTL.x + x * (cardBR.x - cardTL.x), cardTL.y + y * (cardBR.y - cardTL.y))

    /** Bottom-left corner kept free for the STOP bubble. */
    fun bubbleSize() = screenH * 0.11

    companion object {
        val REF_BLACK = Pt(1513.5, 390.0)
        val REF_NAVY = Pt(1986.0, 390.0)

        fun default(w: Double, h: Double): Layout {
            val k = h / 946.0
            // the card is placed relative to the left of the screen, the panel relative to the right
            val cardShift = (w - 2048.0 * k) / 2
            fun left(x: Double, y: Double) = Pt(x * k + cardShift, y * k)
            fun right(p: Pt) = Pt(w - (2048.0 - p.x) * k, p.y * k)
            return Layout(left(590.0, 150.0), left(1086.5, 883.0), right(REF_BLACK), right(REF_NAVY), w, h)
        }
    }
}

/** Padding between the shape and its selection box, on each side, in card units. */
const val PAD = 30.0

/**
 * The taps and drags that add one layer. [bothSides]: true if dragging a side arrow grows the shape
 * in both directions (centre stays put), false if the opposite side stays where it is.
 */
fun planLayer(layer: Layer, l: Layout, bothSides: Boolean = true): List<Step> {
    val u = l.unit
    val spawn = spawnSize(layer.type)
    val start = l.card(192.0 / CARD_W, 276.0 / CARD_H)
    val steps = mutableListOf<Step>(
        Step.Tap(l.shapeTab()),
        Step.Tap(l.shape(SHAPES.indexOf(layer.type))),
        Step.Tap(l.swatch(layer.color)),
        Step.Drag(listOf(l.opacity(100), l.opacity(layer.opacity))),
    )

    // 1. rotate while the shape is still spawn sized, so the rotate handle is on screen
    var angle = layer.rotation
    if (angle > 180) angle -= 360
    if (abs(angle) >= 0.3) {
        val half = (spawn / 2 + PAD) * u
        val handle = Pt(-half, half)
        val n = ceil(abs(angle) / 10).toInt()
        steps += Step.Drag((0..n).map { start + handle.rotated(angle * it / n) })
    } else angle = 0.0

    // 2. resize, after moving to a spot where both arrow drags stay on screen
    val targetW = layer.width * CARD_W
    val targetH = layer.height * CARD_H

    fun inside(p: Pt): Boolean {
        val bubble = l.bubbleSize()
        return p.x >= 8 && p.x <= l.panelLeft() && p.y >= 8 && p.y <= l.screenH - 8 &&
            !(p.x < bubble && p.y > l.screenH - bubble)
    }

    class Resize(val drags: List<Step.Drag>, val end: Pt, val onScreen: Boolean)

    fun resizeFrom(at: Pt): Resize {
        var c = at
        var w = spawn
        var h = spawn
        var ok = true
        val drags = mutableListOf<Step.Drag>()
        for (horizontal in listOf(true, false)) {
            val delta = if (horizontal) targetW - w else targetH - h
            if (abs(delta) < 0.5) continue
            val half = ((if (horizontal) w else h) / 2 + PAD) * u
            // try the left/top arrow first, then the right/bottom one
            val options = listOf(-1.0, 1.0).map { side ->
                val dir = (if (horizontal) Pt(side, 0.0) else Pt(0.0, side)).rotated(angle)
                val from = c + dir * half
                val to = from + dir * (delta * u / (if (bothSides) 2 else 1))
                Triple(from, to, dir)
            }
            val pick = options.firstOrNull { inside(it.first) && inside(it.second) }
            if (pick == null) ok = false
            val (from, to, dir) = pick ?: options[0]
            drags += Step.Drag(listOf(from, to))
            if (!bothSides) c += dir * (delta * u / 2)
            if (horizontal) w = targetW else h = targetH
        }
        return Resize(drags, c, ok)
    }

    val target = l.card(layer.x, layer.y)
    val needsResize = abs(targetW - spawn) >= 0.5 || abs(targetH - spawn) >= 0.5
    var at = start
    if (needsResize) {
        var plan = resizeFrom(start)
        if (!plan.onScreen) {
            for (spot in listOf(0.5 to 0.85, 0.85 to 0.85, 0.15 to 0.85, 0.85 to 0.5, 0.5 to 0.15, 0.85 to 0.15, 0.15 to 0.5)) {
                val p = l.card(spot.first, spot.second)
                val other = resizeFrom(p)
                if (other.onScreen) { plan = other; at = p; break }
            }
        }
        if (at != start) steps += Step.Drag(listOf(start, at))
        steps += plan.drags
        at = plan.end
    }

    // 3. move into place
    if (hypot(target.x - at.x, target.y - at.y) >= 0.75) steps += Step.Drag(listOf(at, target))
    return steps
}
