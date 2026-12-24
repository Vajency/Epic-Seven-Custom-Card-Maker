package com.itusbot.cards

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private class Stop(message: String) : Exception(message)

/** Shows the cat panel and sends the taps and drags. It never reads what is on screen. */
class CardService : AccessibilityService() {
    companion object {
        @Volatile var instance: CardService? = null
    }

    private val ui = Handler(Looper.getMainLooper())
    private val wm by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val store by lazy { Store(this) }

    private var panel: LinearLayout? = null
    private var bubble: ImageView? = null
    private var calibration: View? = null
    private lateinit var status: TextView
    private lateinit var cat: ImageView
    private lateinit var panelParams: WindowManager.LayoutParams
    private var stopFlag = AtomicBoolean(false)
    @Volatile private var working = false

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { quit(); instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { quit(); instance = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onConfigurationChanged(newConfig: Configuration) { stopFlag.set(true) }

    @Suppress("DEPRECATION")
    private fun screen(): Point {
        val p = Point()
        (getSystemService(DISPLAY_SERVICE) as android.hardware.display.DisplayManager)
            .getDisplay(Display.DEFAULT_DISPLAY).getRealSize(p)
        return p
    }

    private fun params(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }

    private fun remove(v: View?) { if (v?.parent != null) wm.removeView(v) }

    fun quit() {
        stopFlag.set(true)
        remove(panel); remove(bubble); remove(calibration)
        panel = null; bubble = null; calibration = null
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showPanel() {
        remove(bubble); bubble = null
        remove(panel)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(BG, 3, ACCENT)
            setPadding(dp(10), dp(8), dp(10), dp(10))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        cat = ImageView(this).apply { setImageDrawable(pixel(R.drawable.cat_a)) }
        header.addView(cat, LinearLayout.LayoutParams(dp(32), dp(32)))
        header.addView(label("  itu's card bot", 14f, TEXT, true))
        root.addView(header)

        val opts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(PANEL)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            visibility = View.GONE
        }
        fun check(t: String, on: Boolean, change: (Boolean) -> Unit) = CheckBox(this).apply {
            text = t; textSize = 12f; setTextColor(TEXT)
            buttonTintList = ColorStateList.valueOf(ACCENT)
            isChecked = on
            setOnCheckedChangeListener { _, v -> change(v) }
        }
        opts.addView(check("slow phone mode", store.slow) { store.slow = it })
        opts.addView(check("arrows grow both sides", store.bothSides) { store.bothSides = it })
        opts.addView(button("CALIBRATE", EDGE) { calibrate() })
        opts.addView(button("start over at layer 1", EDGE) { store.next = 0; showPanel() },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        val tabs = LinearLayout(this)
        fun tab(t: String, onTap: () -> Unit) = tabs.addView(
            button(t, PANEL, onTap), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
        tab("opts") { opts.visibility = if (opts.visibility == View.GONE) View.VISIBLE else View.GONE }
        tab("hide") { showBubble(false) }
        tab("quit") { quit() }
        root.addView(tabs, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        val card = store.card()
        status = label(
            if (card == null) "import a card.json in the app first"
            else "${card.name}: next layer ${(store.next + 1).coerceAtMost(card.layers.size)} of ${card.layers.size}" +
                if (card.skippedTexts > 0) "\n(${card.skippedTexts} text layers are skipped for now)" else "",
            12f, MUTED,
        ).apply { setPadding(0, dp(6), 0, dp(2)) }
        root.addView(status)
        root.addView(opts, LinearLayout.LayoutParams(-1, -2))

        val row = LinearLayout(this)
        row.addView(button("TEST 1", EDGE) { run(1) }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        row.addView(button("START", ACCENT) { run(130) }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        panelParams = params(dp(230), WindowManager.LayoutParams.WRAP_CONTENT).apply { x = dp(8); y = dp(8) }
        var sx = 0f; var sy = 0f; var px = 0; var py = 0
        header.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { sx = e.rawX; sy = e.rawY; px = panelParams.x; py = panelParams.y }
            if (e.action == MotionEvent.ACTION_MOVE) {
                panelParams.x = px + (e.rawX - sx).toInt(); panelParams.y = py + (e.rawY - sy).toInt()
                wm.updateViewLayout(root, panelParams)
            }
            true
        }
        panel = root
        wm.addView(root, panelParams)
    }

    /** The small cat in the bottom left. While drawing it is the STOP button. */
    private fun showBubble(running: Boolean) {
        remove(panel); remove(bubble)
        val s = screen()
        val size = (s.y * 0.10).toInt()
        val b = ImageView(this).apply {
            setImageDrawable(pixel(if (running) R.drawable.cat_b else R.drawable.cat_a))
            background = box(BG, 3, if (running) STOP_RED else ACCENT)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            setOnClickListener { if (working) stopFlag.set(true) else showPanel() }
        }
        bubble = b
        wm.addView(b, params(size, size).apply { x = 0; y = s.y - size })
    }

    private fun run(count: Int) {
        if (working) return
        val card = store.card() ?: return
        val s = screen()
        if (s.y > s.x) { status.text = "turn the game to landscape first"; status.setTextColor(BAD); return }
        if (store.next >= card.layers.size) store.next = 0
        val layout = store.layout(s.x, s.y)
        val both = store.bothSides
        val slow = store.slow
        val stop = AtomicBoolean(false)
        stopFlag = stop
        working = true
        showBubble(true)
        Thread {
            var message: String
            var color = OK
            try {
                pause(800, stop)
                val end = minOf(card.layers.size, store.next + count)
                while (store.next < end) {
                    for (step in planLayer(card.layers[store.next], layout, both)) {
                        if (stop.get()) throw Stop("stopped")
                        send(step, slow)
                        pause(if (slow) 450L else 220L, stop)
                    }
                    store.next += 1
                }
                message = "done: ${store.next} of ${card.layers.size} layers"
            } catch (e: Stop) {
                message = "${e.message} at layer ${store.next + 1}. undo the unfinished layer before START."
                color = BAD
            } catch (e: Exception) {
                message = "error: ${e.message}"; color = BAD
            }
            ui.post {
                working = false
                if (instance != null && bubble != null) {
                    showPanel(); status.text = message; status.setTextColor(color)
                }
            }
        }.also { it.isDaemon = true }.start()
    }

    private fun pause(ms: Long, stop: AtomicBoolean) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (stop.get()) throw Stop("stopped")
            Thread.sleep(20)
        }
    }

    private fun send(step: Step, slow: Boolean) {
        when (step) {
            is Step.Tap -> gesture(GestureDescription.StrokeDescription(path(listOf(step.at)), 0, 60))
            is Step.Drag -> {
                // move, then hold still briefly so the game does not treat it as a flick
                val move = GestureDescription.StrokeDescription(path(step.path), 0, if (slow) 900L else 500L, true)
                gesture(move)
                gesture(move.continueStroke(path(listOf(step.path.last())), 0, 120, false))
            }
        }
    }

    private fun path(points: List<Pt>) = Path().apply {
        val s = screen()
        fun x(p: Pt) = p.x.toFloat().coerceIn(0f, s.x - 1f)
        fun y(p: Pt) = p.y.toFloat().coerceIn(0f, s.y - 1f)
        moveTo(x(points[0]), y(points[0]))
        for (p in points.drop(1)) lineTo(x(p), y(p))
    }

    private fun gesture(stroke: GestureDescription.StrokeDescription) {
        val latch = CountDownLatch(1)
        var ok = false
        val sent = dispatchGesture(
            GestureDescription.Builder().addStroke(stroke).build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) { ok = true; latch.countDown() }
                override fun onCancelled(g: GestureDescription?) { latch.countDown() }
            }, null,
        )
        if (!sent || !latch.await(5, TimeUnit.SECONDS) || !ok) throw Stop("a touch was cancelled")
    }

    /** Four markers to drag onto the card corners and two colour swatches. Open the colour view first. */
    @SuppressLint("ClickableViewAccessibility")
    private fun calibrate() {
        remove(panel)
        val s = screen()
        val l = store.layout(s.x, s.y)
        val points = mutableListOf(l.cardTL, l.cardBR, l.black, l.navy)
        val names = listOf("card top left", "card bottom right", "black swatch", "top row, last swatch")
        var active = -1
        var grab = Pt(0.0, 0.0)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(12).toFloat() }
        val marks = object : View(this) {
            override fun onDraw(c: Canvas) {
                val at = IntArray(2); getLocationOnScreen(at)
                c.drawColor(0x33000000)
                points.forEachIndexed { i, p ->
                    val x = (p.x - at[0]).toFloat(); val y = (p.y - at[1]).toFloat()
                    paint.color = GOLD; paint.strokeWidth = dp(1).toFloat(); paint.style = Paint.Style.STROKE
                    c.drawCircle(x, y, dp(14).toFloat(), paint)
                    c.drawLine(x - dp(20), y, x + dp(20), y, paint); c.drawLine(x, y - dp(20), x, y + dp(20), paint)
                    paint.style = Paint.Style.FILL
                    c.drawText(names[i], x - dp(30), y - dp(24), paint)
                }
            }
        }
        marks.setOnTouchListener { v, e ->
            val p = Pt(e.rawX.toDouble(), e.rawY.toDouble())
            if (e.action == MotionEvent.ACTION_DOWN) {
                active = points.indices.minByOrNull { Math.hypot(points[it].x - p.x, points[it].y - p.y) } ?: -1
                grab = points[active] - p
            }
            if (e.action == MotionEvent.ACTION_MOVE && active >= 0) { points[active] = p + grab; v.invalidate() }
            true
        }
        val frame = FrameLayout(this)
        frame.addView(marks)
        val bar = LinearLayout(this)
        fun done() { remove(frame); calibration = null; showPanel() }
        bar.addView(button("SAVE", ACCENT) { store.saveLayout(s.x, s.y, points); done() })
        bar.addView(button("RESET", EDGE) { store.resetLayout(s.x, s.y); done() })
        bar.addView(button("CANCEL", EDGE) { done() })
        frame.addView(bar, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        calibration = frame
        wm.addView(frame, params(s.x, s.y))
    }
}
