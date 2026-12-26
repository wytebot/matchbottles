package com.matchbottles.game

import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

@Composable internal fun RoomsMenuScreen(onCreate: () -> Unit, onJoin: () -> Unit, onBack: () -> Unit) {
    ScreenFrame("RACE A FRIEND", onBack) {
        GameCard("HOW IT WORKS") {
            Text("Race through the levels with up to five friends on the same Wi-Fi or a hotspot. The first to reach the target level wins.", color = Color.White, fontSize = 14.sp)
        }
        GameButton("CREATE A ROOM", onCreate, Modifier.fillMaxWidth().padding(top = 6.dp), color = Orange, icon = Icons.Default.Add)
        Spacer(Modifier.height(12.dp))
        GameButton("JOIN A ROOM", onJoin, Modifier.fillMaxWidth(), color = Cream, icon = Icons.Default.Groups)
    }
}

@Composable private fun RowScope.RuleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(label, color = if (selected) Ink else Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (selected) Orange else Color(0xFF0B2347)).border(1.5.dp, if (selected) Yellow else Color(0xFF2F7F9E), RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 10.dp))
}

@Composable internal fun CreateRoomScreen(name: String, target: Int, difficulty: Difficulty, bottles: BottleType, onRules: (Int, Difficulty, BottleType) -> Unit, onCreate: (String) -> Unit, onBack: () -> Unit) {
    var hostName by remember { mutableStateOf(name) }
    ScreenFrame("CREATE A ROOM", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GameCard("YOUR NAME") {
                OutlinedTextField(value = hostName, onValueChange = { hostName = it.take(16) }, singleLine = true, label = { Text("Shown to your friends") }, modifier = Modifier.fillMaxWidth())
            }
            GameCard("RACE TO LEVEL") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 20, 30, 50).forEach { n -> RuleChip("$n", target == n) { onRules(n, difficulty, bottles) } }
                }
            }
            GameCard("DIFFICULTY") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Difficulty.values().forEach { d -> RuleChip(d.label, difficulty == d) { onRules(target, d, bottles) } }
                }
            }
            GameCard("BOTTLES") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BottleType.values().forEach { t -> RuleChip(t.label, bottles == t) { onRules(target, difficulty, t) } }
                }
            }
            GameButton("CREATE ROOM", { onCreate(hostName.trim()) }, Modifier.fillMaxWidth().padding(top = 18.dp), color = Orange, enabled = hostName.isNotBlank())
        }
    }
}

@Composable internal fun JoinRoomScreen(status: String, onFind: (String, String) -> Unit, onJoin: (String, String, String) -> Unit, onBack: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    ScreenFrame("JOIN A ROOM", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (status.isNotEmpty()) Text(status, color = Yellow, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            GameCard("FIND BY CODE") {
                OutlinedTextField(value = name, onValueChange = { name = it.take(16) }, singleLine = true, label = { Text("Your name (shown to the host and friends)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6) }, singleLine = true, label = { Text("Room code (6 characters)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                GameButton("FIND ROOM", { onFind(code, name.trim()) }, Modifier.fillMaxWidth().padding(top = 10.dp), color = Orange, enabled = code.length == 6 && name.isNotBlank())
            }
            GameCard("JOIN BY ADDRESS") {
                Text("If the room is not found, type the host's address.", color = Color.LightGray, fontSize = 12.sp)
                OutlinedTextField(value = address, onValueChange = { address = it.trim().take(45) }, singleLine = true, label = { Text("Host address, e.g. 192.168.43.1") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                GameButton("JOIN BY ADDRESS", { onJoin(address, code, name.trim()) }, Modifier.fillMaxWidth().padding(top = 8.dp), color = Cream, enabled = address.isNotBlank() && code.length == 6 && name.isNotBlank())
            }
        }
    }
}

@Composable internal fun RoomLobbyScreen(code: String, players: List<String>, isHost: Boolean, rules: String, status: String, canStart: Boolean, onShare: () -> Unit, onStart: () -> Unit, onLeave: () -> Unit) {
    ScreenFrame(if (isHost) "YOUR ROOM" else "ROOM LOBBY", onLeave) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GameCard("ROOM CODE") {
                Text(code, color = Color.White, fontWeight = FontWeight.Black, fontSize = 40.sp, letterSpacing = 6.sp, modifier = Modifier.padding(bottom = 4.dp))
                Text(rules, color = Color.LightGray, fontSize = 13.sp)
            }
            if (isHost) HostAddress()
            GameCard("PLAYERS (${players.size} OF ${MAX_GUESTS + 1})") {
                players.forEachIndexed { index, player ->
                    Text(if (index == 0) "${index + 1}. $player (host)" else "${index + 1}. $player", color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
            Text(status, color = Yellow, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            if (isHost) {
                GameButton("START RACE", onStart, Modifier.fillMaxWidth().padding(top = 12.dp), color = Green, enabled = canStart)
                GameButton("SHARE CODE", onShare, Modifier.fillMaxWidth().padding(top = 10.dp), color = Cream)
                TextButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text("CANCEL ROOM", color = Red) }
            } else {
                GameButton("LEAVE ROOM", onLeave, Modifier.fillMaxWidth().padding(top = 12.dp), color = Cream)
            }
        }
    }
}

/** The address friends type if searching by code finds nothing. */
@Composable private fun HostAddress() {
    val context = LocalContext.current
    var address by remember { mutableStateOf(localAddress()) }
    // Checked again now and then, in case the hotspot is switched on after the room opens.
    LaunchedEffect(Unit) { while (true) { delay(3000); address = localAddress() } }
    val shown = address
    GameCard("YOUR ADDRESS (FOR JOIN BY ADDRESS)") {
        if (shown == null) Note("No network address found. Connect to Wi-Fi or turn on your hotspot.")
        else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(shown, color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Room address", shown))
                Toast.makeText(context, "Address copied", Toast.LENGTH_SHORT).show()
            }) { Text("COPY", color = Orange, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable internal fun RaceResultsScreen(board: List<RaceEntry>, winner: String?, isHost: Boolean, canRematch: Boolean, onRematch: () -> Unit, onDone: () -> Unit) {
    ScreenFrame("RESULTS", null) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            GameCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EmojiEvents, null, tint = Yellow, modifier = Modifier.size(34.dp))
                    Text(if (winner != null) "$winner wins!" else "Race in progress", color = Yellow, fontWeight = FontWeight.Black, fontSize = 22.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
            board.forEachIndexed { index, entry ->
                GameCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RankBadge(index + 1)
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(entry.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            Text(if (entry.finished) "Reached the target in ${formatRaceTime(entry.ms)}" else "Reached level ${entry.level}", color = Color.LightGray, fontSize = 12.sp)
                        }
                    }
                }
            }
            val behind = board.count { !it.finished }
            if (winner != null && behind > 0) Text("$behind player(s) did not reach the target before the winner.", color = Color.LightGray, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
            if (winner != null) {
                if (isHost) GameButton("REMATCH", onRematch, Modifier.fillMaxWidth().padding(top = 12.dp), color = Orange, enabled = canRematch, icon = Icons.Default.Refresh)
                else Note("Stay here for a rematch: the host can start one.")
            }
            GameButton(if (isHost) "CLOSE ROOM" else "BACK TO HOME", onDone, Modifier.fillMaxWidth().padding(top = 12.dp), color = Green, enabled = winner != null)
        }
    }
}
