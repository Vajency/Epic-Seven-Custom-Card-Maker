package com.itusbot.cards

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

/** A rough picture of the card, so you can tell you picked the right file. Shapes are approximations. */
class Preview(context: Context, private val card: Card) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = minOf(MeasureSpec.getSize(widthSpec), context.dp(240))
        setMeasuredDimension(w, (w * CARD_H / CARD_W).toInt())
    }

    /** Shape inside a -1..1 square. */
    private fun shape(type: String) = Path().apply {
        fun poly(vararg v: Float) {
            moveTo(v[0], v[1]); for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1]); close()
        }
        when (type) {
            "circle", "glow" -> addCircle(0f, 0f, 1f, Path.Direction.CW)
            "square" -> addRect(-1f, -1f, 1f, 1f, Path.Direction.CW)
            "roundedSquare" -> addRoundRect(-1f, -1f, 1f, 1f, .2f, .2f, Path.Direction.CW)
            "triangle" -> poly(0f, -1f, 1f, .75f, -1f, .75f)
            "star" -> poly(0f, -1f, .24f, -.31f, .95f, -.31f, .38f, .12f, .59f, .81f, 0f, .4f, -.59f, .81f, -.38f, .12f, -.95f, -.31f, -.24f, -.31f)
            "heart" -> { moveTo(0f, .9f); cubicTo(-1.7f, -.2f, -.7f, -1.4f, 0f, -.5f); cubicTo(.7f, -1.4f, 1.7f, -.2f, 0f, .9f) }
            "cross" -> poly(0f, -1f, .15f, -.15f, 1f, 0f, .15f, .15f, 0f, 1f, -.15f, .15f, -1f, 0f, -.15f, -.15f)
            "balloon" -> { moveTo(0f, 1f); cubicTo(-1.3f, -.1f, -.9f, -1f, 0f, -1f); cubicTo(.9f, -1f, 1.3f, -.1f, 0f, 1f) }
            "halfCircle" -> { arcTo(-1f, -.5f, 1f, 1.5f, 180f, 180f, true); close() }
            "moonCurve" -> { moveTo(-1f, 0f); quadTo(0f, .7f, 1f, 0f); quadTo(0f, .4f, -1f, 0f) }
            "moonEdge" -> { moveTo(-.5f, -1f); quadTo(-.6f, .7f, .5f, 1f); quadTo(-.1f, 1f, -.4f, .4f); close() }
            "pill" -> addRoundRect(-1f, -.4f, 1f, .4f, .4f, .4f, Path.Direction.CW)
        }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(236, 232, 233))
        for (l in card.layers) {
            paint.color = Color.parseColor(PALETTE[l.color])
            paint.shader = if (l.type == "glow")
                RadialGradient(0f, 0f, 1f, paint.color, paint.color and 0x00FFFFFF, Shader.TileMode.CLAMP) else null
            paint.alpha = l.opacity * 255 / 100
            c.save()
            c.translate((l.x * width).toFloat(), (l.y * height).toFloat())
            c.rotate(l.rotation.toFloat())
            c.scale((l.width * width / 2).toFloat(), (l.height * height / 2).toFloat())
            c.drawPath(shape(l.type), paint)
            c.restore()
        }
    }
}
