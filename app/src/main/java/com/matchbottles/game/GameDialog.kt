package com.matchbottles.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Navy game card with a gold rim, used in place of the stock Material alert. */
@Composable
fun GameDialog(onDismissRequest: () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit, confirmButton: @Composable () -> Unit, dismissButton: @Composable (() -> Unit)? = null) {
    Dialog(onDismissRequest) {
        val shape = RoundedCornerShape(26.dp)
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF17477A), Color(0xFF0B2347))), shape).border(3.dp, Color(0xFFFFB02E), shape).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ProvideTextStyle(androidx.compose.ui.text.TextStyle(color = Color(0xFFFFB02E), fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)) { title() }
            Spacer(Modifier.height(12.dp))
            ProvideTextStyle(androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)) { text() }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}
