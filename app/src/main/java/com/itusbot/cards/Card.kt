package com.itusbot.cards

import org.json.JSONObject

/** x, y = centre of the layer, 0..1 from the card's top left. width, height = fraction of the card. */
data class Layer(
    val type: String, val x: Double, val y: Double, val width: Double, val height: Double,
    val rotation: Double, val color: Int, val opacity: Int,
)

data class Card(val name: String, val layers: List<Layer>, val skippedTexts: Int)

const val CARD_W = 378.0
const val CARD_H = 558.0

/** Same order as the game's shape grid (4 per row). */
val SHAPES = listOf(
    "circle", "square", "roundedSquare", "triangle", "star", "heart", "cross",
    "balloon", "halfCircle", "moonCurve", "moonEdge", "pill", "glow",
)

/** Size of a freshly added shape, in card units (measurements from the E7gear PC tool). */
val SPAWN = mapOf("square" to 216.0, "roundedSquare" to 216.0, "triangle" to 266.0, "heart" to 254.0, "cross" to 294.0)
fun spawnSize(type: String) = SPAWN[type] ?: 240.0

/** The game's 26 colours, in swatch order (7 per row). */
val PALETTE = listOf(
    "#000000", "#586a8b", "#fe9dbe", "#e43032", "#fff355", "#11d4bd", "#3f48bb",
    "#ffffff", "#8649d6", "#ff65bb", "#fb983b", "#c4e437", "#26cbf8", "#99cdff",
    "#a0a0a0", "#da80fb", "#e6226e", "#ffc315", "#009432", "#0053dd", "#713e27",
    "#eba27f", "#fae6e1", "#ff35c2", "#4cfdff", "#68ff4c",
)

fun parseCard(text: String, fallbackName: String = "card"): Card {
    val root = JSONObject(text.removePrefix("\uFEFF"))
    require(root.optString("application") == "epic-seven-profile-card-studio" && root.optInt("version") == 1) {
        "Not a profile card file (card.json)."
    }
    val list = root.getJSONArray("layers")
    require(list.length() in 1..130) { "A card needs 1 to 130 layers." }
    val layers = (0 until list.length()).map { i ->
        val o = list.getJSONObject(i)
        fun num(key: String): Double {
            val v = o.getDouble(key)
            require(!v.isNaN() && !v.isInfinite()) { "Layer ${i + 1}: bad $key" }
            return v
        }
        val type = o.getString("type")
        require(type in SHAPES) { "Layer ${i + 1}: unknown shape $type" }
        val color = PALETTE.indexOf(o.getString("color").lowercase())
        require(color >= 0) { "Layer ${i + 1}: not one of the game colours" }
        Layer(
            type, num("x").coerceIn(0.0, 1.0), num("y").coerceIn(0.0, 1.0),
            num("width").coerceIn(10 / CARD_W, 680 / CARD_W), num("height").coerceIn(10 / CARD_H, 1004 / CARD_H),
            ((num("rotation") % 360) + 360) % 360, color,
            Math.round(num("opacity").coerceIn(0.01, 1.0) * 100).toInt(),
        )
    }
    return Card(root.optString("sourceName", fallbackName), layers, root.optJSONArray("texts")?.length() ?: 0)
}
