package com.matchbottles.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Every drink, five to a brand. One more is unlocked for each level completed. */
@Composable
internal fun ShelfScreen(levelsDone: Int, onBack: () -> Unit) {
    val total = shelfBrands.sumOf { it.size }
    ScreenFrame("TASTING SHELF", onBack) {
        Text("${levelsDone.coerceAtMost(total)} of $total drinks collected. Complete a level to add the next one.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(shelfBrands) { row, brand ->
                GameCard(brand.first().brand.uppercase()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        brand.forEachIndexed { column, drink ->
                            val number = row * brand.size + column + 1
                            val owned = number <= levelsDone
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(painterResource(drink.image), if (owned) "${drink.brand} ${drink.name}" else "Locked drink", Modifier.height(56.dp).fillMaxWidth(), contentScale = ContentScale.Fit,
                                    colorFilter = if (owned) null else ColorFilter.tint(Color(0xFF1D4A73)))
                                Text(if (owned) drink.name else "$number levels", color = if (owned) Color.White else Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
