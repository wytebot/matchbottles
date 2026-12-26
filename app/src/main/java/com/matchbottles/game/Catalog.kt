package com.matchbottles.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlin.random.Random

enum class BottleType(val label: String) { DRINKS("World drinks"), COLORS("Color bottles") }

private data class Drink(val brand: String, val name: String, val color: Long, val image: Int)

/** The catalogue in brand order, for the Tasting Shelf. */
internal data class ShelfDrink(val brand: String, val name: String, val image: Int)
internal val shelfBrands: List<List<ShelfDrink>> get() = drinks.map { ShelfDrink(it.brand, it.name, it.image) }.chunked(5)

// Invented brands and original artwork.
private val drinks = listOf(
    Drink("Zuva", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_001),
    Drink("Zuva", "Lime Mint", 0xFF2DAA46, R.drawable.drink_002),
    Drink("Zuva", "Blue Ice", 0xFF1969D7, R.drawable.drink_003),
    Drink("Zuva", "Bubblegum", 0xFFE64696, R.drawable.drink_004),
    Drink("Zuva", "Lagoon", 0xFF009696, R.drawable.drink_005),
    Drink("Brizzo", "Cherry", 0xFFCD1E2D, R.drawable.drink_006),
    Drink("Brizzo", "Lemon", 0xFFEBC814, R.drawable.drink_007),
    Drink("Brizzo", "Cola", 0xFF5F2D1E, R.drawable.drink_008),
    Drink("Brizzo", "Midnight", 0xFF23263E, R.drawable.drink_009),
    Drink("Brizzo", "Mango", 0xFFF5960A, R.drawable.drink_010),
    Drink("Mellu", "Bubblegum", 0xFFE64696, R.drawable.drink_011),
    Drink("Mellu", "Lagoon", 0xFF009696, R.drawable.drink_012),
    Drink("Mellu", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_013),
    Drink("Mellu", "Lime Mint", 0xFF2DAA46, R.drawable.drink_014),
    Drink("Mellu", "Blue Ice", 0xFF1969D7, R.drawable.drink_015),
    Drink("Tangaro", "Midnight", 0xFF23263E, R.drawable.drink_016),
    Drink("Tangaro", "Mango", 0xFFF5960A, R.drawable.drink_017),
    Drink("Tangaro", "Cherry", 0xFFCD1E2D, R.drawable.drink_018),
    Drink("Tangaro", "Lemon", 0xFFEBC814, R.drawable.drink_019),
    Drink("Tangaro", "Cola", 0xFF5F2D1E, R.drawable.drink_020),
    Drink("Lumora", "Lime Mint", 0xFF2DAA46, R.drawable.drink_021),
    Drink("Lumora", "Blue Ice", 0xFF1969D7, R.drawable.drink_022),
    Drink("Lumora", "Bubblegum", 0xFFE64696, R.drawable.drink_023),
    Drink("Lumora", "Lagoon", 0xFF009696, R.drawable.drink_024),
    Drink("Lumora", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_025),
    Drink("Quori", "Lemon", 0xFFEBC814, R.drawable.drink_026),
    Drink("Quori", "Cola", 0xFF5F2D1E, R.drawable.drink_027),
    Drink("Quori", "Midnight", 0xFF23263E, R.drawable.drink_028),
    Drink("Quori", "Mango", 0xFFF5960A, R.drawable.drink_029),
    Drink("Quori", "Cherry", 0xFFCD1E2D, R.drawable.drink_030),
    Drink("Fizzwick", "Lagoon", 0xFF009696, R.drawable.drink_031),
    Drink("Fizzwick", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_032),
    Drink("Fizzwick", "Lime Mint", 0xFF2DAA46, R.drawable.drink_033),
    Drink("Fizzwick", "Blue Ice", 0xFF1969D7, R.drawable.drink_034),
    Drink("Fizzwick", "Bubblegum", 0xFFE64696, R.drawable.drink_035),
    Drink("Nubo", "Mango", 0xFFF5960A, R.drawable.drink_036),
    Drink("Nubo", "Cherry", 0xFFCD1E2D, R.drawable.drink_037),
    Drink("Nubo", "Lemon", 0xFFEBC814, R.drawable.drink_038),
    Drink("Nubo", "Cola", 0xFF5F2D1E, R.drawable.drink_039),
    Drink("Nubo", "Midnight", 0xFF23263E, R.drawable.drink_040),
    Drink("Kazoo", "Blue Ice", 0xFF1969D7, R.drawable.drink_041),
    Drink("Kazoo", "Bubblegum", 0xFFE64696, R.drawable.drink_042),
    Drink("Kazoo", "Lagoon", 0xFF009696, R.drawable.drink_043),
    Drink("Kazoo", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_044),
    Drink("Kazoo", "Lime Mint", 0xFF2DAA46, R.drawable.drink_045),
    Drink("Orbeli", "Cola", 0xFF5F2D1E, R.drawable.drink_046),
    Drink("Orbeli", "Midnight", 0xFF23263E, R.drawable.drink_047),
    Drink("Orbeli", "Mango", 0xFFF5960A, R.drawable.drink_048),
    Drink("Orbeli", "Cherry", 0xFFCD1E2D, R.drawable.drink_049),
    Drink("Orbeli", "Lemon", 0xFFEBC814, R.drawable.drink_050),
    Drink("Vantu", "Mango", 0xFFF5960A, R.drawable.drink_051),
    Drink("Vantu", "Cherry", 0xFFCD1E2D, R.drawable.drink_052),
    Drink("Vantu", "Lemon", 0xFFEBC814, R.drawable.drink_053),
    Drink("Vantu", "Cola", 0xFF5F2D1E, R.drawable.drink_054),
    Drink("Vantu", "Midnight", 0xFF23263E, R.drawable.drink_055),
    Drink("Glimm", "Blue Ice", 0xFF1969D7, R.drawable.drink_056),
    Drink("Glimm", "Bubblegum", 0xFFE64696, R.drawable.drink_057),
    Drink("Glimm", "Lagoon", 0xFF009696, R.drawable.drink_058),
    Drink("Glimm", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_059),
    Drink("Glimm", "Lime Mint", 0xFF2DAA46, R.drawable.drink_060),
    Drink("Skoosh", "Cola", 0xFF5F2D1E, R.drawable.drink_061),
    Drink("Skoosh", "Midnight", 0xFF23263E, R.drawable.drink_062),
    Drink("Skoosh", "Mango", 0xFFF5960A, R.drawable.drink_063),
    Drink("Skoosh", "Cherry", 0xFFCD1E2D, R.drawable.drink_064),
    Drink("Skoosh", "Lemon", 0xFFEBC814, R.drawable.drink_065),
    Drink("Wavvy", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_066),
    Drink("Wavvy", "Lime Mint", 0xFF2DAA46, R.drawable.drink_067),
    Drink("Wavvy", "Blue Ice", 0xFF1969D7, R.drawable.drink_068),
    Drink("Wavvy", "Bubblegum", 0xFFE64696, R.drawable.drink_069),
    Drink("Wavvy", "Lagoon", 0xFF009696, R.drawable.drink_070),
    Drink("Rokko", "Cherry", 0xFFCD1E2D, R.drawable.drink_071),
    Drink("Rokko", "Lemon", 0xFFEBC814, R.drawable.drink_072),
    Drink("Rokko", "Cola", 0xFF5F2D1E, R.drawable.drink_073),
    Drink("Rokko", "Midnight", 0xFF23263E, R.drawable.drink_074),
    Drink("Rokko", "Mango", 0xFFF5960A, R.drawable.drink_075),
    Drink("Jambu", "Bubblegum", 0xFFE64696, R.drawable.drink_076),
    Drink("Jambu", "Lagoon", 0xFF009696, R.drawable.drink_077),
    Drink("Jambu", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_078),
    Drink("Jambu", "Lime Mint", 0xFF2DAA46, R.drawable.drink_079),
    Drink("Jambu", "Blue Ice", 0xFF1969D7, R.drawable.drink_080),
    Drink("Frostel", "Midnight", 0xFF23263E, R.drawable.drink_081),
    Drink("Frostel", "Mango", 0xFFF5960A, R.drawable.drink_082),
    Drink("Frostel", "Cherry", 0xFFCD1E2D, R.drawable.drink_083),
    Drink("Frostel", "Lemon", 0xFFEBC814, R.drawable.drink_084),
    Drink("Frostel", "Cola", 0xFF5F2D1E, R.drawable.drink_085),
    Drink("Kinto", "Lime Mint", 0xFF2DAA46, R.drawable.drink_086),
    Drink("Kinto", "Blue Ice", 0xFF1969D7, R.drawable.drink_087),
    Drink("Kinto", "Bubblegum", 0xFFE64696, R.drawable.drink_088),
    Drink("Kinto", "Lagoon", 0xFF009696, R.drawable.drink_089),
    Drink("Kinto", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_090),
    Drink("Pebblo", "Lemon", 0xFFEBC814, R.drawable.drink_091),
    Drink("Pebblo", "Cola", 0xFF5F2D1E, R.drawable.drink_092),
    Drink("Pebblo", "Midnight", 0xFF23263E, R.drawable.drink_093),
    Drink("Pebblo", "Mango", 0xFFF5960A, R.drawable.drink_094),
    Drink("Pebblo", "Cherry", 0xFFCD1E2D, R.drawable.drink_095),
    Drink("Yazzi", "Lagoon", 0xFF009696, R.drawable.drink_096),
    Drink("Yazzi", "Berry Burst", 0xFF7C2DBE, R.drawable.drink_097),
    Drink("Yazzi", "Lime Mint", 0xFF2DAA46, R.drawable.drink_098),
    Drink("Yazzi", "Blue Ice", 0xFF1969D7, R.drawable.drink_099),
    Drink("Yazzi", "Bubblegum", 0xFFE64696, R.drawable.drink_100)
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
fun pickPalette(type: BottleType, count: Int, seed: Int = Random.nextInt()): List<Int> {
    val random = Random(seed)
    // Brand and colour both differ within a round, so no two cans look alike.
    if (type == BottleType.DRINKS) return spread(drinks.size, count, random) { a, b -> drinks[a].brand != drinks[b].brand && distance(drinks[a].color, drinks[b].color) > 12_000 }
    return spread(colors.size, count, random) { a, b -> distance(colors[a].value, colors[b].value) > 30_000 }
}

/** Picks [count] random items that all differ from each other, retrying if a draw runs short. */
private fun spread(size: Int, count: Int, random: Random, differs: (Int, Int) -> Boolean): List<Int> {
    var best = emptyList<Int>()
    repeat(50) {
        val order = (0 until size).shuffled(random)
        val chosen = mutableListOf<Int>()
        order.forEach { i -> if (chosen.size < count && chosen.all { differs(i, it) }) chosen.add(i) }
        if (chosen.size == count) return chosen
        if (chosen.size > best.size) best = chosen
    }
    return best + (0 until size).filter { it !in best }.shuffled(random).take(count - best.size)
}

@Composable
fun Bottle(index: Int, type: BottleType) {
    Box(Modifier.size(width = 48.dp, height = 60.dp), contentAlignment = Alignment.Center) {
        if (type == BottleType.DRINKS) {
            val drink = drinks[index]
            Image(painterResource(drink.image), "${drink.brand} ${drink.name}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            val color = Color(colors[index].value)
            // The name is only read out by screen readers.
            val name = colors[index].name
            Canvas(Modifier.size(width = 30.dp, height = 54.dp).semantics { contentDescription = name }) { drawBottle(color) }
        }
    }
}

private fun DrawScope.drawBottle(liquid: Color) {
    val w = size.width
    val h = size.height
    // Narrow neck flowing into curved shoulders and a rounded base.
    val glass = Path().apply {
        moveTo(w * .36f, h * .08f)
        lineTo(w * .64f, h * .08f)
        lineTo(w * .64f, h * .24f)
        cubicTo(w * .64f, h * .34f, w, h * .34f, w, h * .48f)
        lineTo(w, h * .92f)
        quadraticBezierTo(w, h, w * .82f, h)
        lineTo(w * .18f, h)
        quadraticBezierTo(0f, h, 0f, h * .92f)
        lineTo(0f, h * .48f)
        cubicTo(0f, h * .34f, w * .36f, h * .34f, w * .36f, h * .24f)
        close()
    }
    drawPath(glass, Color(0x33FFFFFF))
    clipPath(glass) {
        drawRect(liquid, Offset(0f, h * .30f), Size(w, h * .70f))
        drawRect(Color.White.copy(alpha = .45f), Offset(0f, h * .30f), Size(w, h * .025f))
        drawRect(Color.Black.copy(alpha = .22f), Offset(w * .74f, 0f), Size(w * .26f, h))
        drawRect(Color.White.copy(alpha = .35f), Offset(w * .12f, h * .36f), Size(w * .13f, h * .56f))
        drawRect(Color(0xFFF5F0E7), Offset(0f, h * .58f), Size(w, h * .19f))
        drawCircle(liquid, w * .14f, Offset(w * .5f, h * .675f))
        listOf(.66f to .50f, .40f to .86f, .60f to .91f).forEach { (x, y) -> drawCircle(Color.White.copy(alpha = .5f), w * .045f, Offset(w * x, h * y)) }
    }
    drawPath(glass, Color(0xFFF5F0E7), style = Stroke(width = 2f))
    // Ridged cap.
    drawRoundRect(Color(0xFFFFB02E), Offset(w * .30f, 0f), Size(w * .40f, h * .09f), CornerRadius(w * .06f, w * .06f))
    repeat(3) { i -> drawLine(Color(0x66000000), Offset(w * (.40f + i * .10f), h * .015f), Offset(w * (.40f + i * .10f), h * .075f), 1.5f) }
}
