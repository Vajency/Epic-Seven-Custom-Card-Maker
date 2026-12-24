package com.itusbot.cards

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

private const val REQ_CARD = 7

class MainActivity : Activity() {
    private val store by lazy { Store(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG
    }

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun accessibilityOn(): Boolean {
        if (CardService.instance != null) return true
        val on = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return on.contains("$packageName/")
    }

    private fun open(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
    }

    private fun linkBox(title: String, shown: String, fill: Int, line: Int, hi: Int) = LinearLayout(this).apply {
        setGravity(Gravity.CENTER_VERTICAL)
        background = box(fill, 16, line)
        setPadding(dp(16), dp(12), dp(16), dp(12))
        addView(View(context).apply { background = box(line, 3) }, LinearLayout.LayoutParams(dp(6), dp(36)).apply { rightMargin = dp(14) })
        val text = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        text.addView(label(title, 11f, MUTED))
        text.addView(label(shown, 14f, hi, true))
        addView(text)
        setOnClickListener { open("https://$shown") }
    }

    private fun copyDebugInfo() {
        val s = resources.displayMetrics
        val info = "itu's card bot 0.2\nandroid ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}\n" +
            "app area ${s.widthPixels}x${s.heightPixels}, density ${s.densityDpi}\n" +
            "slow ${store.slow}, both sides ${store.bothSides}, accessibility ${accessibilityOn()}"
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("itu's card bot", info))
        Toast.makeText(this, "copied", Toast.LENGTH_SHORT).show()
    }

    private fun build() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }
        fun add(v: View, gap: Int = 12) = col.addView(v, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(gap) })

        col.addView(ImageView(this).apply { setImageDrawable(pixel(R.drawable.cat_a)) },
            LinearLayout.LayoutParams(dp(84), dp(84)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        add(label("itu's card bot", 24f, TEXT, true).apply { gravity = Gravity.CENTER }, 2)
        add(label("profile card drawer for epic seven", 12f, MUTED).apply { gravity = Gravity.CENTER }, 18)

        fun section(title: String, body: String, vararg content: View) {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = gradient(0xFF122241.toInt(), 0xFF152443.toInt(), EDGE, 18)
                setPadding(dp(16), dp(14), dp(16), dp(16))
            }
            c.addView(label(title, 16f, TITLE, true))
            c.addView(label(body, 12f, MUTED).apply { setPadding(0, dp(4), 0, dp(4)) })
            for (v in content) {
                val wrap = v is Preview
                c.addView(v, LinearLayout.LayoutParams(if (wrap) -2 else -1, -2).apply {
                    topMargin = dp(8); if (wrap) gravity = Gravity.CENTER_HORIZONTAL
                })
            }
            add(c)
        }

        val acc = accessibilityOn()
        section("1. accessibility",
            "so it can tap and drag for you, and float the cat over the game. on android 13 and up you may first need app info, the three dot menu, then allow restricted settings.",
            label(if (acc) "on" else "off", 12f, if (acc) OK else BAD),
            button("open accessibility settings", EDGE) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })

        val card = store.card()
        val info = label(
            if (card == null) "no card yet" else "${card.name}: ${card.layers.size} shapes" +
                if (card.skippedTexts > 0) ", ${card.skippedTexts} texts (skipped for now)" else "",
            12f, if (card == null) MUTED else OK,
        )
        val pick = button("import card", EDGE) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_CARD)
        }
        if (card == null) section("2. your card", "pick a card.json from your phone.", info, pick)
        else section("2. your card", "pick a card.json from your phone.", info, Preview(this, card), pick)

        section("3. start", "open a blank profile card on the shapes tab, then press start on the cat panel. try test 1 first.",
            button("start itu's card bot", ACCENT) {
                val service = CardService.instance
                if (service == null) Toast.makeText(this, "turn on accessibility first", Toast.LENGTH_SHORT).show()
                else { service.showPanel(); moveTaskToBack(true) }
            })

        section("settings", "change these if shapes land wrong or taps get missed.",
            toggle("slow phone mode", store.slow) { store.slow = it },
            toggle("arrows grow both sides", store.bothSides) { store.bothSides = it })

        section("all time", "layers drawn ${store.lifeLayers}   cards finished ${store.lifeCards}",
            button("reset", EDGE) { store.lifeLayers = 0; store.lifeCards = 0; build() })

        add(linkBox("discord server", "discord.gg/EpUtBnFBbg", 0xFF1B2250.toInt(), 0xFF5865F2.toInt(), 0xFFB4BCFF.toInt()), 10)
        add(linkBox("youtube channel", "youtube.com/@vajenc", 0xFF3A1420.toInt(), 0xFFFF4D5E.toInt(), 0xFFFFB3BC.toInt()), 10)
        add(linkBox("website", "vajency.github.io", 0xFF12323A.toInt(), 0xFF2FB8A8.toInt(), 0xFF9FF3E8.toInt()), 10)
        add(linkBox("twitch", "www.twitch.tv/vajenc", 0xFF2A1A4A.toInt(), 0xFF9146FF.toInt(), 0xFFD9C2FF.toInt()))
        add(label("important: join the discord to stay up to date.", 12f, GOLD, true).apply { gravity = Gravity.CENTER })
        add(button("copy debug info", EDGE) { copyDebugInfo() })

        setContentView(ScrollView(this).apply { setBackgroundColor(BG); addView(col) })
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != REQ_CARD || resultCode != RESULT_OK || uri == null) return
        try {
            val bytes = contentResolver.openInputStream(uri)!!.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    require(out.size() <= 1_000_000) { "file too big" }
                }
                out.toByteArray()
            }
            val json = String(bytes, Charsets.UTF_8)
            parseCard(json)
            store.save(json)
        } catch (e: Exception) {
            Toast.makeText(this, "couldn't read that card: ${e.message}", Toast.LENGTH_LONG).show()
        }
        build()
    }
}
