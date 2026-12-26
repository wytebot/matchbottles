package com.matchbottles.game

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.graphics.graphicsLayer

@Composable internal fun HowToScreen(onBack: () -> Unit) {
    ScreenFrame("HOW TO PLAY", onBack) {
        listOf("Tap one bottle, then another, to swap them.", "Match the hidden order to open the carton.", "On Medium and Hard, press and hold a slot to pin it, and again to unpin.", "The Daily puzzle changes every day. Solve it on consecutive days to build a streak.", "Easy shows right and wrong slots. Medium shows right slots only. Hard shows just the match count.", "Multiplayer: two players take turns. Solving wins, then most matched, fewest moves and fastest time.", "From level 21, a level has several cartons to crack in a row, sharing one timer.", "From level 6, single player adds one new trick per level, up to level 10. From level 11, frozen bottles, move limits, mystery bottles and sneaky swaps join in. Later levels combine them.").forEach {
            Text(it, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
    }
}

@Composable internal fun LevelsScreen(unlocked: Int, completed: Set<Int>, stars: (Int) -> Int, onBack: () -> Unit, onShelf: () -> Unit, onSelect: (Int) -> Unit) {
    ScreenFrame("LEVELS", onBack) {
        GameButton("TASTING SHELF", onShelf, Modifier.fillMaxWidth().padding(bottom = 8.dp), color = Cream, icon = Icons.Default.LocalDrink)
        Text("Tap any level to play it. Yellow edge: completed. Green edge: not completed. The pulsing level is next.", color = Color.LightGray, fontSize = 12.sp)
        // Built once, not on every frame: the chapter split and each chapter's tricks.
        val chapters = remember { (1..MAX_LEVEL).chunked(10) }
        val chapterTricks = remember { chapters.map { levels -> levels.flatMap { challengesFor(it) }.distinct().sortedBy { it.ordinal } } }
        LazyVerticalGrid(state = rememberLazyGridState(((unlocked - 1) / 10) * 11), columns = GridCells.Fixed(4), modifier = Modifier.fillMaxSize().padding(top = 14.dp), contentPadding = PaddingValues(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val names = chapterNames
            chapters.forEachIndexed { chapter, levels ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    // Every trick that appears anywhere in this chapter, shown as its badge icon.
                    val tricks = chapterTricks[chapter]
                    Column(Modifier.padding(top = 8.dp)) {
                        Text("Chapter ${chapter + 1}: ${names[chapter % names.size]}  ·  ${levels.count { it in completed }}/${levels.size}", color = Orange, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        if (tricks.isNotEmpty()) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            tricks.forEach { trick ->
                                Box(Modifier.clip(CircleShape).background(Color(0xCC0B2347)).border(1.dp, Orange, CircleShape).padding(6.dp)) { TrickBadge(trick) }
                            }
                        }
                    }
                }
                items(levels) { n ->
                    val done = n in completed
                    val edge = if (done) Yellow else Green
                    // The next level to play gently pulses.
                    val pulse = if (n == unlocked) pulseScale() else 1f
                    Column(Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }.aspectRatio(1f).clip(RoundedCornerShape(15.dp)).background(Panel2).border(3.dp, edge, RoundedCornerShape(15.dp)).clickable { onSelect(n) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(if (done) Icons.Default.CheckCircle else Icons.Default.Inventory2, if (done) "Completed" else "Not completed", tint = edge)
                        Text("$n", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        val earned = remember(n, completed) { stars(n) }
                        if (earned > 0) Row { repeat(3) { Star(it < earned, 13.dp) } }
                    }
                }
            }
        }
    }
}

@Composable internal fun SettingsScreen(music: Boolean, onMusic: (Boolean) -> Unit, sound: Boolean, haptics: Boolean, timer: Boolean, pro: Boolean, onBack: () -> Unit, onSound: (Boolean) -> Unit, onHaptics: (Boolean) -> Unit, onTimer: (Boolean) -> Unit, onPro: () -> Unit, onRestore: () -> Unit, account: String?, signingIn: Boolean, onSignIn: () -> Unit, onSignOut: () -> Unit, onHowTo: () -> Unit, reduceMotion: Boolean = false, onReduceMotion: (Boolean) -> Unit = {}) {
    ScreenFrame("SETTINGS", onBack) {
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Text("ACCOUNT", color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text(account?.let { "Signed in as $it" } ?: "Playing as guest", color = Color.White, modifier = Modifier.padding(vertical = 6.dp))
        Text("Progress is saved on this device.", color = Color.LightGray, fontSize = 11.sp)
        Button(onClick = if (account == null) onSignIn else onSignOut, enabled = !signingIn, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(if (signingIn) "SIGNING IN…" else if (account == null) "SIGN IN WITH GOOGLE" else "SIGN OUT", color = Ink, fontWeight = FontWeight.Bold)
        }
        Text("GAMEPLAY", color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        SettingSwitch("Level timer", "Turn the countdown on or off", timer, onTimer)
        HorizontalDivider(color = Color.White.copy(.1f))
        Spacer(Modifier.height(8.dp)); Text("AUDIO & FEEDBACK", color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        SettingSwitch("Music", "Gentle background tune", music, onMusic)
        SettingSwitch("Sound effects", "Tap and success feedback", sound, onSound)
        SettingSwitch("Haptic feedback", "Small vibration on actions", haptics, onHaptics)
        SettingSwitch("Reduced motion", "Fewer animations for smoother play on older phones", reduceMotion, onReduceMotion)
        Spacer(Modifier.height(18.dp)); Text("MATCH BOTTLES PRO", color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) { Text(if (pro) "You're on Pro" else "$3 / month", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black); Text("Remove ads and ad-based level gates. Billed monthly by card through Flutterwave.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)); Button(onClick = onPro, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Orange)) { Text(if (pro) "MANAGE SUBSCRIPTION" else "GET PRO · $3 / MONTH", color = Ink, fontWeight = FontWeight.Bold) }
                TextButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) { Text("RESTORE PURCHASES", color = Color.White) } }
        }
        OutlinedButton(onClick = onHowTo, modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) { Text("HOW TO PLAY") }
        Spacer(Modifier.height(18.dp)); Text("ABOUT", color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text("Match Bottles · Version ${BuildConfig.VERSION_NAME} · A Wyte Games title", color = Color.LightGray, fontSize = 12.sp)
      }
    }
}

@Composable private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) { Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Color.LightGray, fontSize = 11.sp) }; Switch(checked, onCheckedChange = onChange) } }
