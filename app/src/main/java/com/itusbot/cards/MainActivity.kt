package com.itusbot.cards

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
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

    private fun build() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }
        col.addView(ImageView(this).apply { setImageDrawable(pixel(R.drawable.cat_a)) },
            LinearLayout.LayoutParams(dp(80), dp(80)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(label("itu's card bot", 24f, TEXT, true).apply { gravity = Gravity.CENTER })
        col.addView(label("profile card drawer", 12f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(18)) })

        fun section(title: String, body: String, state: TextView?, btn: TextView, extra: android.view.View? = null) {
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = box(PANEL, 4, EDGE)
                setPadding(dp(14), dp(12), dp(14), dp(14))
            }
            c.addView(label(title, 15f, TEXT, true))
            c.addView(label(body, 12f, MUTED).apply { setPadding(0, dp(2), 0, dp(6)) })
            state?.let { c.addView(it) }
            extra?.let { c.addView(it, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8) }) }
            c.addView(btn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            col.addView(c, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        }

        val acc = accessibilityOn()
        section("1. accessibility", "turn on \"itu's card bot\". Android 13+: App info > \u22ee > Allow restricted settings first.",
            label(if (acc) "on" else "off", 12f, if (acc) OK else BAD),
            button("OPEN SETTINGS", EDGE) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })

        val card = store.card()
        section("2. your card", "pick a card.json from your phone.",
            label(
                if (card == null) "no card yet" else "${card.name}: ${card.layers.size} shapes" +
                    if (card.skippedTexts > 0) ", ${card.skippedTexts} texts (skipped for now)" else "",
                12f, if (card == null) MUTED else OK,
            ),
            button("IMPORT CARD", EDGE) {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_CARD)
            },
            card?.let { Preview(this, it) })

        section("3. draw", "open a blank profile card in Epic Seven, on the shapes tab. TEST 1 first.", null,
            button("START THE CAT", ACCENT) {
                val service = CardService.instance
                if (service == null) Toast.makeText(this, "turn on accessibility first", Toast.LENGTH_SHORT).show()
                else { service.showPanel(); moveTaskToBack(true) }
            })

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
