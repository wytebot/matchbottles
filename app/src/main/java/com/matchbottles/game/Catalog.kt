package com.matchbottles.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class BottleType(val label: String) { DRINKS("World drinks"), COLORS("Color bottles") }

private enum class Vessel { BOTTLE, GLASS, CUP }
private data class Drink(val name: String, val flag: String, val liquid: Long, val vessel: Vessel)
private fun bottle(name: String, flag: String, liquid: Long) = Drink(name, flag, liquid, Vessel.BOTTLE)
private fun glass(name: String, flag: String, liquid: Long) = Drink(name, flag, liquid, Vessel.GLASS)
private fun cup(name: String, flag: String, liquid: Long) = Drink(name, flag, liquid, Vessel.CUP)

private val drinks = listOf(
    // Asia
    glass("Mango Lassi", "🇮🇳", 0xFFFFB300), cup("Masala Chai", "🇮🇳", 0xFFC68642), cup("Matcha", "🇯🇵", 0xFF8BC34A),
    bottle("Ramune", "🇯🇵", 0xFF81D4FA), glass("Bubble Tea", "🇹🇼", 0xFFBC8F6F), glass("Sikhye", "🇰🇷", 0xFFEFE3BF),
    bottle("Soy Milk", "🇨🇳", 0xFFF3E9CF), glass("Thai Tea", "🇹🇭", 0xFFF4802A), cup("Egg Coffee", "🇻🇳", 0xFFE8B94A),
    cup("Teh Tarik", "🇲🇾", 0xFFD29A5C), glass("Cendol", "🇮🇩", 0xFF66BB6A), glass("Buko Juice", "🇵🇭", 0xFFE0F2F1),
    glass("Cane Juice", "🇵🇰", 0xFFC0CA33), glass("Borhani", "🇧🇩", 0xFFC5E1A5), bottle("King Coconut", "🇱🇰", 0xFFFF9800),
    // Middle East
    glass("Ayran", "🇹🇷", 0xFFFAFAFA), cup("Salep", "🇹🇷", 0xFFFFE0B2), glass("Doogh", "🇮🇷", 0xFFDCEDC8),
    glass("Jallab", "🇱🇧", 0xFF6D2E46), cup("Qahwa", "🇸🇦", 0xFFB8860B),
    // Africa
    cup("Mint Tea", "🇲🇦", 0xFF9CCC65), glass("Karkade", "🇪🇬", 0xFFB71C3A), bottle("Bissap", "🇸🇳", 0xFF880E4F),
    bottle("Zobo", "🇳🇬", 0xFF7B1F3A), glass("Chapman", "🇳🇬", 0xFFE53935), bottle("Sobolo", "🇬🇭", 0xFFAD1457),
    cup("Buna", "🇪🇹", 0xFF4E342E), cup("Rooibos", "🇿🇦", 0xFFBF4A1F), bottle("Tangawizi", "🇹🇿", 0xFFD4A017),
    // Europe
    cup("Espresso", "🇮🇹", 0xFF3E2723), bottle("Chinotto", "🇮🇹", 0xFF5D2A18), glass("Horchata", "🇪🇸", 0xFFF5EBD0),
    glass("Frappé", "🇬🇷", 0xFFA1745A), bottle("Apfelschorle", "🇩🇪", 0xFFE6B84C), glass("Kompot", "🇺🇦", 0xFFD84360),
    bottle("Elderflower", "🇬🇧", 0xFFF0F4C3),
    // Americas and Caribbean
    bottle("Root Beer", "🇺🇸", 0xFF5D4037), glass("Lemonade", "🇺🇸", 0xFFFFEB3B), cup("Maple Latte", "🇨🇦", 0xFFCD853F),
    glass("Agua Fresca", "🇲🇽", 0xFFFF5C6C), bottle("Ginger Beer", "🇯🇲", 0xFFD7B46A), glass("Sorrel", "🇯🇲", 0xFFC2185B),
    glass("Mauby", "🇧🇧", 0xFF8D4F2A), bottle("Guaraná", "🇧🇷", 0xFFC77800), glass("Chicha Morada", "🇵🇪", 0xFF5E2A75),
    cup("Mate", "🇦🇷", 0xFF7C8B3A), glass("Tereré", "🇵🇾", 0xFF558B2F), glass("Lulada", "🇨🇴", 0xFFAFB42B),
    // Oceania
    cup("Flat White", "🇳🇿", 0xFFB08968)
)

private data class NamedColor(val name: String, val value: Long)
private val colors = listOf(
    NamedColor("Red", 0xFFE53935), NamedColor("Crimson", 0xFFB0003A), NamedColor("Maroon", 0xFF7B1C1C), NamedColor("Coral", 0xFFFF7F66),
    NamedColor("Salmon", 0xFFFFA8A0), NamedColor("Orange", 0xFFFB8C00), NamedColor("Amber", 0xFFFFC107), NamedColor("Yellow", 0xFFFFEB3B),
    NamedColor("Gold", 0xFFC9A227), NamedColor("Olive", 0xFF808000), NamedColor("Lime", 0xFFC0F000), NamedColor("Green", 0xFF43A047),
    NamedColor("Forest", 0xFF1B5E20), NamedColor("Mint", 0xFFA5F2C8), NamedColor("Teal", 0xFF00897B), NamedColor("Turquoise", 0xFF26D9CE),
    NamedColor("Cyan", 0xFF00E5FF), NamedColor("Sky", 0xFF81C7F5), NamedColor("Blue", 0xFF1E88E5), NamedColor("Royal", 0xFF2949D6),
    NamedColor("Navy", 0xFF12216B), NamedColor("Indigo", 0xFF4B0FA8), NamedColor("Violet", 0xFF8E24AA), NamedColor("Lavender", 0xFFC9B3F5),
    NamedColor("Plum", 0xFF5C1A4A), NamedColor("Magenta", 0xFFFF00C8), NamedColor("Pink", 0xFFEC407A), NamedColor("Blush", 0xFFFFC1D9),
    NamedColor("Brown", 0xFF795548), NamedColor("Tan", 0xFFD2B48C), NamedColor("Cream", 0xFFFFF4C2), NamedColor("White", 0xFFFFFFFF),
    NamedColor("Silver", 0xFFB8C0C8), NamedColor("Gray", 0xFF707880), NamedColor("Black", 0xFF0A0A0A)
)

/** Rough perceptual distance between two ARGB colors. */
private fun distance(a: Long, b: Long): Int {
    fun channel(value: Long, shift: Int) = ((value shr shift) and 0xFF).toInt()
    val r = channel(a, 16) - channel(b, 16)
    val g = channel(a, 8) - channel(b, 8)
    val blue = channel(a, 0) - channel(b, 0)
    return 3 * r * r + 4 * g * g + 2 * blue * blue
}

/** A fresh mix for one round. Colors in the same round are kept easy to tell apart. */
fun pickPalette(type: BottleType, count: Int): List<Int> {
    // Without names, each drink needs its own flag and a clearly different liquid.
    if (type == BottleType.DRINKS) return spread(drinks.size, count) { a, b ->
        drinks[a].flag != drinks[b].flag && distance(drinks[a].liquid, drinks[b].liquid) > 12_000
    }
    return spread(colors.size, count) { a, b -> distance(colors[a].value, colors[b].value) > 30_000 }
}

/** Picks [count] random items that all differ from each other, retrying if a draw runs short. */
private fun spread(size: Int, count: Int, differs: (Int, Int) -> Boolean): List<Int> {
    var best = emptyList<Int>()
    repeat(50) {
        val order = (0 until size).shuffled()
        val chosen = mutableListOf<Int>()
        order.forEach { i -> if (chosen.size < count && chosen.all { differs(i, it) }) chosen.add(i) }
        if (chosen.size == count) return chosen
        if (chosen.size > best.size) best = chosen
    }
    return best + (0 until size).filter { it !in best }.shuffled().take(count - best.size)
}

@Composable
fun Bottle(index: Int, type: BottleType) {
    val drink = if (type == BottleType.DRINKS) drinks[index] else null
    val color = Color(drink?.liquid ?: colors[index].value)
    // The name is only read out by screen readers.
    val name = drink?.name ?: colors[index].name
    Box(Modifier.size(width = 48.dp, height = 60.dp).semantics { contentDescription = name }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(width = 30.dp, height = 54.dp)) { drawVessel(drink?.vessel ?: Vessel.BOTTLE, color) }
        if (drink != null) Text(drink.flag, fontSize = 14.sp, modifier = Modifier.align(Alignment.TopEnd))
    }
}

private fun DrawScope.drawVessel(vessel: Vessel, liquid: Color) {
    val w = size.width
    val h = size.height
    val outline = Color(0xFFF5F0E7)
    val line = Stroke(width = 2f)
    fun body(top: Float, left: Float, width: Float, radius: Float) {
        val corner = CornerRadius(radius, radius)
        drawRoundRect(liquid, Offset(left, top), Size(width, h - top), corner)
        // The outline keeps dark liquids visible on the dark tile.
        drawRoundRect(outline, Offset(left, top), Size(width, h - top), corner, style = line)
    }
    when (vessel) {
        Vessel.BOTTLE -> {
            drawRect(outline, Offset(w * .32f, 0f), Size(w * .36f, h * .10f))
            drawRect(liquid, Offset(w * .36f, h * .10f), Size(w * .28f, h * .22f))
            drawRect(outline, Offset(w * .36f, h * .10f), Size(w * .28f, h * .22f), style = line)
            body(h * .30f, 0f, w, w * .28f)
        }
        Vessel.GLASS -> {
            drawLine(outline, Offset(w * .55f, h * .30f), Offset(w * .85f, 0f), strokeWidth = 4f)
            body(h * .28f, w * .08f, w * .84f, w * .12f)
        }
        Vessel.CUP -> {
            drawCircle(outline, radius = w * .22f, center = Offset(w * .82f, h * .70f), style = Stroke(width = 4f))
            body(h * .48f, 0f, w * .82f, w * .25f)
        }
    }
}
