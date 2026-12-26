package com.matchbottles.game

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale

@Composable internal fun SplashScreen(onDone: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val zoom = remember { Animatable(0.9f) }
    LaunchedEffect(Unit) { zoom.animateTo(1.03f, tween(1200, easing = LinearOutSlowInEasing)) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(400))
        delay(550)
        alpha.animateTo(0f, tween(250))
        onDone()
    }
    Box(Modifier.fillMaxSize().background(Ink).clickable { onDone() }, contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.wyte_logo), contentDescription = "Wyte Games. Play beyond white.", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth(0.72f).graphicsLayer { this.alpha = alpha.value; scaleX = zoom.value; scaleY = zoom.value })
    }
}

@Composable internal fun ScreenFrame(title: String, onBack: (() -> Unit)? = null, scene: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
    if (scene != null) Backdrop(scene, Modifier.matchParentSize())
    Column((if (scene == null) Modifier.fillMaxSize().gameBackground() else Modifier.fillMaxSize()).systemBarsPadding().padding(18.dp), content = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.padding(end = 10.dp).size(40.dp).background(Color.White.copy(.08f), CircleShape)) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text(title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 23.sp, letterSpacing = 1.sp)
        }
        Spacer(Modifier.height(12.dp)); content()
    })
    }
}

@Composable internal fun Note(text: String) { Text(text, color = Color.LightGray, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)) }

@Composable internal fun pulseScale(): Float =
    if (LocalReduceMotion.current) 1f else rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, 1.08f, infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulseScale"
    ).value
