package com.matchbottles.game

import android.app.Activity
import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject
import android.content.Intent
import android.os.SystemClock
import kotlinx.coroutines.Job

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MatchBottlesApp() }
    }
}

@Composable
private fun MatchBottlesApp() {
    val context = LocalContext.current
    val prefs = remember { SaveStore(context.applicationContext) }
    val auth = remember { GoogleAuth(context as Activity) }
    val scope = rememberCoroutineScope()
    var account by remember { mutableStateOf(prefs.getString("account")) }
    var signingIn by remember { mutableStateOf(false) }
    val ads = remember { AdsManager(context.applicationContext) }
    var billingProState by remember { mutableStateOf(prefs.getBoolean("pro", false)) }
    val billing = remember {
        BillingManager(context.applicationContext,
            onEntitlementChanged = { active ->
                billingProState = active
                prefs.putBoolean("pro", active)
            },
            onMessage = { message -> Toast.makeText(context, message, Toast.LENGTH_LONG).show() })
    }
    LaunchedEffect(Unit) { ads.initialize(); billing.connect() }
    DisposableEffect(billing) { onDispose { billing.close() } }
    val pro = billingProState
    // Coming back from the browser checkout refreshes Pro.
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) { if (windowFocused) billing.restore() }
    var page by remember { mutableStateOf(Page.SPLASH) }
    var unlocked by remember { mutableIntStateOf(prefs.getInt("unlocked", 1).coerceIn(1, MAX_LEVEL)) }
    // Saves from before this list existed count every level below the current one as completed.
    var completed by remember { mutableStateOf(prefs.getString("completed")?.split(",")?.mapNotNull { it.toIntOrNull() }?.toSet() ?: (1 until unlocked).toSet()) }
    // Star counts are read once per change of the completed set, not once per level tile per frame.
    val starCounts = remember(completed) { completed.associateWith { prefs.getInt("stars_$it", 0) } }
    var bestMoves by remember { mutableIntStateOf(prefs.getInt("best_moves", 0)) }
    var music by remember { mutableStateOf(prefs.getBoolean("music_on", true)) }
    BackgroundMusic(context as ComponentActivity, music && page != Page.SPLASH)
    var sound by remember { mutableStateOf(prefs.getBoolean("sound", true)) }
    var haptics by remember { mutableStateOf(prefs.getBoolean("haptics", true)) }
    // Animations are on unless the player turns them off in Settings.
    var reduceMotion by remember {
        mutableStateOf(prefs.getBoolean("reduce_motion", false))
    }
    var timerEnabled by remember { mutableStateOf(prefs.getBoolean("timer", true)) }
    var difficulty by remember { mutableStateOf(Difficulty.values().getOrElse(prefs.getInt("difficulty", 0)) { Difficulty.EASY }) }
    var bottleType by remember { mutableStateOf(BottleType.values().getOrElse(prefs.getInt("bottles", 0)) { BottleType.DRINKS }) }
    var multiplayer by remember { mutableStateOf(prefs.getBoolean("multiplayer", false)) }
    var level by remember { mutableIntStateOf(unlocked) }
    var player by remember { mutableIntStateOf(1) }
    var firstScore by remember { mutableStateOf<Score?>(null) }
    var matchResult by remember { mutableStateOf<String?>(null) }
    var showHandoff by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }
    var showUnlock by remember { mutableStateOf(false) }
    var watchingAd by remember { mutableStateOf(false) }
    // Multiplayer and race turns each get their own free hint.
    var turnHintUsed by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var elapsed by remember { mutableIntStateOf(0) }
    var moves by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var feedback by remember { mutableStateOf("Ready when you are") }
    // The order before the player's last swap, while it can still be undone.
    var undoOrder by remember { mutableStateOf<List<Int>?>(null) }
    // Set only when this round completed a new level that lands on an interstitial.
    var adEarned by remember { mutableStateOf(false) }
    // Consecutive swaps that gained a match, and where and when to celebrate the latest.
    var combo by remember { mutableIntStateOf(0) }
    var sparkPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var sparkTick by remember { mutableIntStateOf(0) }
    var daily by remember { mutableStateOf(false) }
    var dailyDay by remember { mutableIntStateOf(0) }
    var dailyStreak by remember { mutableIntStateOf(prefs.getInt("daily_streak", 0)) }
    var dailyLast by remember { mutableIntStateOf(prefs.getInt("daily_last", 0)) }
    var shelfFrom by remember { mutableStateOf(Page.HOME) }
    var pins by remember { mutableStateOf(setOf<Int>()) }
    var tutorialDone by remember { mutableStateOf(prefs.getBoolean("tutorial_done", false)) }
    // The last tutorial step the player closed.
    var tutorialSeen by remember { mutableIntStateOf(0) }
    // Set by the host for each race, so a rematch deals new puzzles. The round number drops late messages.
    var raceSeed by remember { mutableIntStateOf(0) }
    var raceRound by remember { mutableIntStateOf(0) }
    var raceHintsLeft by remember { mutableIntStateOf(RACE_HINTS) }
    var target by remember { mutableStateOf(listOf<Int>()) }
    var arrangement by remember { mutableStateOf(listOf<Int>()) }
    var frozenId by remember { mutableIntStateOf(-1) }
    var hidden by remember { mutableStateOf(setOf<Int>()) }
    var palette by remember { mutableStateOf(listOf<Int>()) }
    var carton by remember { mutableIntStateOf(0) }
    var advancing by remember { mutableStateOf(false) }
    // Bottles of each carton already cracked this level, in their solved order.
    var cracked by remember { mutableStateOf(listOf<List<Int>>()) }
    // The "LEVEL n" popup shown before play begins.
    var showIntro by remember { mutableStateOf(false) }
    var showComplete by remember { mutableStateOf(false) }
    // Horizontal offset of the play area, in screen widths.
    val slide = remember { Animatable(0f) }
    var earlierMoves by remember { mutableIntStateOf(0) }
    // The two slots a sneaky swap just moved, and a counter that replays the arc.
    var sneakyPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var sneakyTick by remember { mutableIntStateOf(0) }
    // Race rooms over Wi-Fi or a hotspot.
    var roomHost by remember { mutableStateOf<RoomHost?>(null) }
    var roomGuest by remember { mutableStateOf<RoomGuest?>(null) }
    var roomCode by remember { mutableStateOf<String?>(null) }
    var roomIsHost by remember { mutableStateOf(false) }
    var myName by remember { mutableStateOf("") }
    var roomPlayers by remember { mutableStateOf<List<String>>(emptyList()) }
    var roomRules by remember { mutableStateOf("") }
    var roomStatus by remember { mutableStateOf("") }
    var countdownJob by remember { mutableStateOf<Job?>(null) }
    var raceTarget by remember { mutableIntStateOf(50) }
    var raceActive by remember { mutableStateOf(false) }
    var raceStartAt by remember { mutableLongStateOf(0L) }
    var raceNowMs by remember { mutableLongStateOf(0L) }
    var raceCountdown by remember { mutableIntStateOf(0) }
    var raceBoard by remember { mutableStateOf<List<RaceEntry>>(emptyList()) }
    var raceWinner by remember { mutableStateOf<String?>(null) }
    // Host's record of every player, and who finished in what order.
    val raceEntries = remember { mutableStateMapOf<String, RaceEntry>() }
    val raceFinishOrder = remember { mutableStateListOf<String>() }
    // The daily puzzle is the same for everyone: Medium, world drinks, no tricks.
    val cartons = if (multiplayer || daily) 1 else cartonsFor(level)
    val challenges = if (multiplayer || daily) emptySet() else challengesFor(level)
    val playDifficulty = if (daily) Difficulty.MEDIUM else difficulty
    val playBottles = if (daily) BottleType.DRINKS else bottleType
    val frozenSlot = if (moves < FROZEN_SWAPS) arrangement.indexOf(frozenId) else -1
    val spec = levelSpec(if (multiplayer || daily) 1 else level, playDifficulty)
    val limit = if (Challenge.MOVE_LIMIT in challenges) moveLimit(spec.count) else 0
    val correct = arrangement.indices.count { arrangement[it] == target.getOrNull(it) }
    val haptic = LocalHapticFeedback.current

    val sounds = remember { SoundManager(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { sounds.release() } }
    fun play(sfx: Sfx, rate: Float = 1f) { if (sound) sounds.play(sfx, rate) }
    fun tick() = play(Sfx.PICKUP)
    fun vibrate() { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    // Deals the current carton: a new hidden order, bottles and tricks.
    fun loadCarton() {
        moves = 0; selected = -1; undoOrder = null; frozenId = -1; hidden = emptySet(); sneakyPair = null
        combo = 0; sparkPair = null; sparkTick = 0
        pins = emptySet()
        // Reads the state directly: this can run before the screen has caught up with a mode change.
        val count = levelSpec(if (multiplayer || daily) 1 else level, if (daily) Difficulty.MEDIUM else difficulty).count
        val type = if (daily) BottleType.DRINKS else bottleType
        val seed = if (daily) dailyDay * 7907 else if (raceActive) raceSeed else 0
        val number = if (daily) 1 else level
        // Each multiplayer turn gets its own puzzle, so watching player 1 gives nothing away.
        target = (0 until count).toList().shuffled(if (multiplayer) Random(System.nanoTime()) else Random(number * 104729 + carton + seed))
        palette = pickPalette(type, count, number * 131 + carton + seed)
        arrangement = shuffledStart(target, number * 977L + carton + seed)
        val active = if (multiplayer || daily) emptySet() else challengesFor(level)
        // Freeze a misplaced bottle, so it can't be a free answer.
        if (Challenge.FROZEN in active) frozenId = arrangement.filterIndexed { i, id -> id != target[i] }.random(Random(level * 31 + carton + seed))
        if (Challenge.MYSTERY in active) hidden = arrangement.shuffled(Random(level * 17 + carton + seed)).take(2).toSet()
        if (Challenge.FOG in active) hidden = (0 until count).toSet()
    }
    // Levels 10, 13, 16, ... ask for a rewarded video until it has been watched once.
    fun needsRewardedAd(n: Int) = !pro && n >= 10 && (n - 10) % 3 == 0 && !prefs.getBoolean("gate_$n", false)
    fun startRound(unlockedByAd: Boolean = false) {
        started = false; showPause = false
        // Ask for the video before showing the board, so no empty carton sits behind the dialog.
        if (!daily && !multiplayer && !raceActive && !unlockedByAd && needsRewardedAd(level)) {
            if (page == Page.GAME) page = Page.LEVELS
            showUnlock = true
            return
        }
        finished = false; timedOut = false; adEarned = false
        advancing = false; showIntro = false; scope.launch { slide.snapTo(0f) }
        elapsed = 0; moves = 0; selected = -1; undoOrder = null; turnHintUsed = false
        target = emptyList(); arrangement = emptyList(); frozenId = -1; hidden = emptySet(); tutorialSeen = 0
        page = Page.GAME
        carton = 0; earlierMoves = 0; cracked = emptyList()
        loadCarton()
        started = true; feedback = "Find the hidden arrangement"
        if (multiplayer) tick() else showIntro = true
    }
    fun endIntro() {
        if (!showIntro) return
        showIntro = false; tick()
    }
    fun startDaily() {
        dailyDay = epochDay(); daily = true; multiplayer = false
        carton = 0
        startRound()
    }
    fun startMatch() { daily = false; player = 1; firstScore = null; matchResult = null; showHandoff = false; startRound() }
    // ---- Race rooms ----
    fun rulesText(): String = "Race to level $raceTarget · ${difficulty.label} · ${bottleType.label}"
    fun raceLine(): String? = if (raceActive) "RACE ${formatRaceTime(raceNowMs)} · level $level of $raceTarget" else null

    // A room's rules are for that race only; the player's own choices come back afterwards.
    fun restoreSoloRules() {
        difficulty = Difficulty.values().getOrElse(prefs.getInt("difficulty", 0)) { Difficulty.EASY }
        bottleType = BottleType.values().getOrElse(prefs.getInt("bottles", 0)) { BottleType.DRINKS }
    }

    fun leaveRoom() {
        countdownJob?.cancel(); countdownJob = null
        roomHost?.close(); roomHost = null
        roomGuest?.leave(); roomGuest = null
        if (roomCode != null) { multiplayer = true; restoreSoloRules() }
        roomCode = null; roomIsHost = false; roomPlayers = emptyList(); roomRules = ""; roomStatus = ""
        raceActive = false; raceWinner = null; raceBoard = emptyList(); raceCountdown = 0
        raceEntries.clear(); raceFinishOrder.clear()
        raceSeed = 0; raceRound = 0
        if (daily) { daily = false; multiplayer = prefs.getBoolean("multiplayer", false) }
    }

    fun applyBoard(board: List<RaceEntry>, winner: String?) {
        raceBoard = board
        raceWinner = winner
        // The first finisher ends the race for everyone: the results page takes over.
        // The beaten players' rounds stop too, so no clock or dialog carries on behind the results.
        if (winner != null) { started = false; showPause = false; showIntro = false; page = Page.RESULTS }
    }

    fun publishBoard() {
        val board = orderBoard(raceEntries, raceFinishOrder)
        val winner = raceFinishOrder.firstOrNull()
        roomHost?.broadcast(JSONObject().put("t", "board").put("winner", winner ?: "")
            .put("entries", JSONArray(board.map { it.toJson() })))
        applyBoard(board, winner)
    }

    fun hostRecord(name: String, reached: Int, ms: Long, finished: Boolean) {
        val before = raceEntries[name]
        raceEntries[name] = RaceEntry(
            name,
            maxOf(before?.level ?: 1, reached),
            if (finished) ms else (before?.ms ?: 0L),
            (before?.finished ?: false) || finished
        )
        if (finished && before?.finished != true) raceFinishOrder.add(name)
        publishBoard()
    }

    fun reportRace(reached: Int, ms: Long, finished: Boolean) {
        if (roomIsHost) hostRecord(myName, reached, ms, finished)
        else roomGuest?.send(JSONObject().put("t", if (finished) "finish" else "progress").put("level", reached).put("ms", ms).put("round", raceRound))
    }

    fun beginRace() {
        raceActive = true; raceWinner = null; raceBoard = emptyList()
        raceEntries.clear(); raceFinishOrder.clear()
        if (roomIsHost) hostRecord(myName, 1, 0L, false)
        raceStartAt = SystemClock.elapsedRealtime()
        multiplayer = false
        level = 1
        raceHintsLeft = RACE_HINTS
        startRound()
    }

    // Counts in, so every phone starts on the same beat.
    fun raceCountdownThen(waitMs: Int) {
        countdownJob?.cancel()
        roomStatus = "Get ready..."
        countdownJob = scope.launch {
            for (step in (waitMs / 1000) downTo 1) {
                raceCountdown = step
                delay(1000)
            }
            raceCountdown = 0
            beginRace()
        }
    }

    fun startRace() {
        val host = roomHost ?: return
        if (host.roster().size < 2) {
            roomStatus = "Waiting for at least one friend to join."
            return
        }
        host.lock()
        raceSeed = Random.nextInt(1, 1_000_000); raceRound++
        host.broadcast(JSONObject().put("t", "start").put("countdown", 3000).put("target", raceTarget).put("seed", raceSeed).put("round", raceRound)
            .put("difficulty", difficulty.name).put("bottles", bottleType.name))
        raceCountdownThen(3000)
    }

    fun endTurn(score: Score) {
        if (!raceActive || !score.solved) return
        val ms = SystemClock.elapsedRealtime() - raceStartAt
        if (level >= raceTarget) reportRace(raceTarget, ms, finished = true)
        else reportRace(level + 1, ms, finished = false)
    }

    fun onRoomMessage(message: JSONObject, from: String) {
        when (message.optString("t")) {
            "welcome" -> roomStatus = "You're in. Waiting for the host to start the game..."
            "reject" -> {
                Toast.makeText(context, message.optString("reason"), Toast.LENGTH_LONG).show()
                leaveRoom(); page = Page.HOME
            }
            "roster" -> roomPlayers = message.getJSONArray("players").toStringList()
            "rules" -> roomRules = message.optString("text")
            "start" -> {
                raceTarget = message.optInt("target", 50)
                difficulty = Difficulty.valueOf(message.getString("difficulty"))
                bottleType = BottleType.valueOf(message.getString("bottles"))
                raceSeed = message.optInt("seed"); raceRound = message.optInt("round")
                raceCountdownThen(message.optInt("countdown", 3000))
            }
            "progress" -> if (message.optInt("round") == raceRound) hostRecord(from, message.optInt("level"), message.optLong("ms"), finished = false)
            "finish" -> if (message.optInt("round") == raceRound) hostRecord(from, raceTarget, message.optLong("ms"), finished = true)
            "board" -> {
                val entries = message.getJSONArray("entries")
                val board = List(entries.length()) { entries.getJSONObject(it).toRaceEntry() }
                applyBoard(board, message.optString("winner").ifEmpty { null })
            }
            "closed" -> {
                Toast.makeText(context, "The host closed the room.", Toast.LENGTH_LONG).show()
                leaveRoom(); page = Page.HOME
            }
        }
    }

    fun createRoom(hostName: String) {
        leaveRoom()
        val code = newRoomCode()
        val host = RoomHost(context.applicationContext, code, hostName)
        host.onMessage = { message, sender -> onRoomMessage(message, sender) }
        host.onRoster = { players ->
            roomPlayers = players
            host.broadcast(JSONObject().put("t", "rules").put("text", rulesText()))
        }
        if (!host.open()) {
            Toast.makeText(context, "Couldn't open the room. Turn off other Wi-Fi sharing apps and try again.", Toast.LENGTH_LONG).show()
            return
        }
        roomHost = host; roomCode = code; roomIsHost = true; myName = hostName
        roomPlayers = listOf(hostName); roomRules = rulesText()
        roomStatus = "Share the code with friends. They join from Join a room."
        page = Page.LOBBY
    }

    fun connectGuest(guest: RoomGuest, address: String, code: String, name: String) {
        guest.onMessage = { message -> onRoomMessage(message, "host") }
        guest.onDisconnected = { reason ->
            Toast.makeText(context, reason, Toast.LENGTH_LONG).show()
            leaveRoom(); page = Page.HOME
        }
        roomStatus = "Joining..."
        guest.join(address, code, name)
    }

    fun findRoom(code: String, name: String) {
        leaveRoom()
        val guest = RoomGuest(context.applicationContext)
        roomGuest = guest; roomCode = code; myName = name; roomIsHost = false
        roomStatus = "Searching for room $code on this Wi-Fi or hotspot..."
        page = Page.LOBBY
        var joined = false
        guest.discovery.find { foundCode, address ->
            if (foundCode == code && !joined && roomGuest === guest) {
                joined = true
                guest.discovery.stopFinding()
                connectGuest(guest, address, code, name)
            }
        }
    }

    fun joinByAddress(address: String, code: String, name: String) {
        leaveRoom()
        val guest = RoomGuest(context.applicationContext)
        roomGuest = guest; roomCode = code; myName = name; roomIsHost = false
        page = Page.LOBBY
        connectGuest(guest, address, code, name)
    }

    fun shareRoomCode() {
        val text = "Join my Match Bottles race! Room code: $roomCode. In the app, tap Friends, then Join a room, and type this code."
        context.startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) },
            "Share room code"
        ))
    }

    // Counts down only while the app is in front, so a full-screen ad can't hide the popup.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(showIntro, focused, showPause) {
        if (showIntro && focused && !showPause) { delay(1500); endIntro() }
    }
    // In a race, trick choices are seeded, so two phones in the same position get the same result.
    fun trickRandom(step: Int): Random = if (raceActive) Random(level * 7919L + carton * 1009L + step + raceSeed * 31L) else Random.Default
    // Tremor: a correctly placed bottle is knocked into its neighbour's slot.
    fun tremor() {
        val list = arrangement.toMutableList()
        val placed = list.indices.filter { list[it] == target.getOrNull(it) && it != frozenSlot }
        if (placed.isEmpty()) return
        val a = placed.random(trickRandom(elapsed))
        val b = if (a + 1 < list.size) a + 1 else a - 1
        if (b == frozenSlot || b !in list.indices) return
        val held = list[a]; list[a] = list[b]; list[b] = held
        arrangement = list.toList(); sneakyPair = Pair(a, b); sneakyTick++
        if (selected == a || selected == b) selected = -1
        // Undo must not reverse a tremor.
        undoOrder = null
        feedback = "Tremor! A bottle got knocked out of place"
    }
    // Every racer plays with the level clock on, and pausing doesn't stop it in a race.
    val timerOn = timerEnabled || raceActive
    val paused = showPause && !raceActive
    LaunchedEffect(started, paused, showIntro, advancing, elapsed, watchingAd) {
        if (started && !paused && !showIntro && !advancing && !watchingAd) {
            delay(1000); elapsed++
            if (Challenge.TREMOR in challenges && elapsed % TREMOR_EVERY == 0) tremor()
            if (timerOn && elapsed >= spec.seconds * cartons) {
                started = false; timedOut = true; selected = -1
                feedback = "Time is up"
                endTurn(Score(false, correct, moves, elapsed))
            }
        }
    }
    // Slides the new round in. Launched on the outer scope so a state change can't cancel it midway.
    fun slideIn() { scope.launch { slide.snapTo(1f); slide.animateTo(0f, tween(320, easing = FastOutSlowInEasing)) } }
    // No interstitial when the next level already asks for a rewarded video.
    // finishMove sets adEarned on every third distinct level (3, 6, 9...), so replays never repeat an ad.
    fun adDue() = !pro && !raceActive && adEarned && !needsRewardedAd(level + 1)
    fun nextLevel() {
        if (raceActive) { if (level < raceTarget) { level++; startRound() }; return }
        if (adDue()) ads.showInterstitial(context as Activity)
        adEarned = false
        if (level < MAX_LEVEL) { level++; startRound() } else page = Page.LEVELS
    }
    LaunchedEffect(advancing, showPause, page) {
        if (advancing && !showPause && page == Page.GAME && started) {
            delay(900)
            slide.animateTo(-1f, tween(260))
            cracked = cracked + listOf(target.map { palette[it] })
            earlierMoves += moves; carton++
            loadCarton()
            feedback = "Find the hidden arrangement"
            slideIn()
            advancing = false
        }
    }
    LaunchedEffect(finished, page) {
        showComplete = false
        // A short pause so the opened carton is seen before the popup covers it.
        if (finished && page == Page.GAME && !multiplayer && !raceActive && !daily) { delay(1200); showComplete = true }
    }
    LaunchedEffect(raceActive, raceStartAt) {
        while (raceActive && raceStartAt > 0L) {
            raceNowMs = SystemClock.elapsedRealtime() - raceStartAt
            delay(100)
        }
    }
    BackHandler(page != Page.HOME && page != Page.SPLASH) {
        when {
            page == Page.GAME && started -> showPause = !showPause
            page == Page.HOWTO -> page = Page.SETTINGS
            page == Page.SHELF -> page = shelfFrom
            page == Page.CREATE -> { restoreSoloRules(); page = Page.ROOMS }
            page == Page.JOIN -> page = Page.ROOMS
            else -> { leaveRoom(); page = Page.HOME }
        }
    }

    // Scores the board after bottles have moved, whether by a swap or by a hint.
    fun finishMove(list: List<Int>, shifted: Boolean) {
            val now = list.indices.count { list[it] == target[it] }
            // The chime climbs as more bottles land in the right place.
            if (now > correct) play(Sfx.MATCH, 0.9f + 0.5f * now / list.size) else play(Sfx.PLACE, if (now < correct) 0.75f else 1f)
            if (now == list.size) play(Sfx.WIN)
            vibrate()
            if (now == list.size && carton + 1 < cartons) {
                advancing = true
                feedback = "Carton ${carton + 1} of $cartons cracked!"
            } else if (now == list.size) {
                started = false; finished = true; feedback = "Perfect arrangement!"
                if (daily) {
                    dailyStreak = streakAfterSolve(dailyLast, dailyStreak, dailyDay); dailyLast = dailyDay
                    prefs.putInt("daily_streak", dailyStreak); prefs.putInt("daily_last", dailyLast)
                }
                // Races and the daily puzzle never touch level progress.
                if (!multiplayer && !raceActive && !daily) {
                    if (level !in completed && (completed.size + 1) % 3 == 0) adEarned = true
                    completed = completed + level
                    // Keep the best star result for each level.
                    val total = earlierMoves + moves
                    val par = spec.count * cartons
                    val stars = if (total <= par) 3 else if (total <= par * 2) 2 else 1
                    prefs.putInt("stars_$level", maxOf(stars, prefs.getInt("stars_$level", 0)))
                    prefs.putString("completed", completed.joinToString(","))
                    // The level to continue from is the first one not yet completed.
                    while (unlocked in completed && unlocked < MAX_LEVEL) unlocked++
                    prefs.putInt("unlocked", unlocked)
                    if (bestMoves == 0 || earlierMoves + moves < bestMoves) { bestMoves = earlierMoves + moves; prefs.putInt("best_moves", bestMoves) }
                }
                endTurn(Score(true, now, earlierMoves + moves, elapsed))
            } else if (limit > 0 && moves >= limit) {
                started = false; timedOut = true; feedback = "Out of moves"
            } else {
                feedback = if (shifted) "Sneaky! Two bottles traded places · $now correct" else "$now correct · ${list.size - now} to fix"
            }
    }
    // The two-step guide ends once the player is past their first two swaps.
    LaunchedEffect(moves, finished) {
        if (!tutorialDone && level == 1 && !daily && !raceActive && (moves >= 3 || finished)) { tutorialDone = true; prefs.putBoolean("tutorial_done", true) }
    }
    val tutorialStep = if (!tutorialDone && level == 1 && !daily && !raceActive && !multiplayer && started && moves in 1..2 && moves > tutorialSeen) moves else 0
    fun togglePin(slot: Int) {
        if (!started || advancing) return
        pins = if (slot in pins) pins - slot else pins + slot
        vibrate()
    }
    // One free hint per level (per turn in multiplayer). After that one rewarded video gives 2 hints. Pro never watches.
    var levelHintUsed by remember(level) { mutableStateOf(prefs.getBoolean("hint_free_$level", false)) }
    var hintBank by remember { mutableIntStateOf(prefs.getInt("hint_bank", 0)) }
    fun freeHintReady() = if (multiplayer) !turnHintUsed else !levelHintUsed
    fun setHintBank(n: Int) { hintBank = n; prefs.putInt("hint_bank", n) }
    // The slot a hint can fill next, preferring one that fixes exactly one bottle. -1 when ice blocks every choice.
    fun hintSlot(): Int {
        val open = arrangement.indices.filter { arrangement[it] != target[it] && it != frozenSlot && arrangement.indexOf(target[it]) != frozenSlot }
        return open.firstOrNull { arrangement[it] != target[arrangement.indexOf(target[it])] } ?: open.firstOrNull() ?: -1
    }
    fun placeHint() {
        if (!started || advancing) return
        val to = hintSlot()
        if (to < 0) return
        val from = arrangement.indexOf(target[to])
        val list = arrangement.toMutableList()
        list[to] = arrangement[from]; list[from] = arrangement[to]
        hidden = hidden - setOf(list[to], list[from])
        selected = -1; sneakyPair = null; arrangement = list.toList()
        undoOrder = null
        combo = 0
        // In a race a hint costs a move, so it can't get round a move limit.
        if (raceActive) moves += if (Challenge.DOUBLE in challenges) 2 else 1
        finishMove(list, false)
    }
    fun useHint() {
        if (!started || advancing || watchingAd) return
        if (hintSlot() < 0) { feedback = "No hint until the ice breaks"; return }
        // A race has its own equal allowance: no Pro extras, no banked or ad hints.
        if (raceActive) {
            if (raceHintsLeft > 0) { raceHintsLeft--; placeHint() }
        }
        else if (pro) placeHint()
        else if (freeHintReady()) {
            if (multiplayer) turnHintUsed = true else { levelHintUsed = true; prefs.putBoolean("hint_free_$level", true) }
            placeHint()
        }
        else if (hintBank > 0) { setHintBank(hintBank - 1); placeHint() }
        else {
            // The level clock waits while the video is on screen. A race clock keeps running.
            watchingAd = true
            ads.showRewarded(context as Activity,
                // One of the two hints is used straight away; the other is saved.
                onReward = { if (started && !advancing && hintSlot() >= 0) { setHintBank(hintBank + 1); placeHint() } else setHintBank(hintBank + 2) },
                onUnavailable = { watchingAd = false; Toast.makeText(context, "An internet connection is required for rewards. Connect and try again; if already connected, the video may still be loading.", Toast.LENGTH_LONG).show() },
                onClosed = { watchingAd = false })
        }
    }
    fun swap(from: Int, to: Int) {
        if (!started || advancing || from !in arrangement.indices || to !in arrangement.indices) return
        if (from == frozenSlot || to == frozenSlot) { selected = -1; feedback = "That bottle is still frozen"; play(Sfx.ICE); return }
            val list = arrangement.toMutableList()
            list[from] = arrangement[to]; list[to] = arrangement[from]
            // Fog: touching a bottle reveals it.
            hidden = hidden - setOf(arrangement[from], arrangement[to])
            val before = arrangement
            arrangement = list.toList(); selected = -1; moves += if (Challenge.DOUBLE in challenges) 2 else 1
            if (Challenge.ECHO in challenges && moves % ECHO_EVERY == 0) {
                // Echo: this swap is undone. It still counts as a move.
                list.clear(); list.addAll(before); arrangement = before
                sneakyPair = Pair(from, to); sneakyTick++
            } else if (Challenge.MIRROR in challenges && moves % MIRROR_EVERY == 0) {
                // Mirror: the slots opposite this swap's slots trade places too, unless that touches the same slots.
                val mf = list.size - 1 - from
                val mt = list.size - 1 - to
                val clash = setOf(mf, mt).any { it == from || it == to }
                if (!clash && mf != mt && mf != frozenSlot && mt != frozenSlot) {
                    val held = list[mf]; list[mf] = list[mt]; list[mt] = held
                    arrangement = list.toList(); sneakyPair = Pair(mf, mt); sneakyTick++
                }
            }
            var shifted = false
            if (Challenge.SNEAKY in challenges && moves % SNEAKY_EVERY == 0 && list != target) {
                val wrong = list.indices.filter { list[it] != target[it] && !(moves < FROZEN_SWAPS && list[it] == frozenId) }.shuffled(trickRandom(moves))
                // Never let the trick finish the puzzle or place a bottle for the player.
                val pair = wrong.flatMap { a -> wrong.map { b -> a to b } }.firstOrNull { (a, b) -> a != b && list[b] != target[a] && list[a] != target[b] }
                if (pair != null) {
                    val (a, b) = pair
                    val held = list[a]; list[a] = list[b]; list[b] = held
                    arrangement = list.toList(); shifted = true
                    sneakyPair = a to b; sneakyTick++
                }
            }
            // A legal swap (including every challenge modifier) must remain a permutation of
            // the original bottle IDs. Roll back rather than ever dropping or duplicating one.
            if (list.size != target.size || list.toSet() != target.toSet()) {
                arrangement = before
                moves = (moves - (if (Challenge.DOUBLE in challenges) 2 else 1)).coerceAtLeast(0)
                selected = -1
                feedback = "Swap cancelled: bottle positions were restored"
                return
            }
            arrangement = list.toList()
            undoOrder = if (list == before) null else before
            // Only the player's own gains are celebrated. The sparks mark the swapped slots, so they give nothing away.
            if (list.indices.count { list[it] == target[it] } > correct) { combo++; sparkPair = from to to; sparkTick++ } else combo = 0
            finishMove(list, shifted)
    }
    fun moveCost() = if (Challenge.DOUBLE in challenges) 2 else 1
    // Undo counts as a move, so it can't be used to test a swap for free. It is
    // blocked when that move is due to set off a trick, so it can't be used to dodge one.
    fun canUndo(): Boolean {
        if (undoOrder == null) return false
        val next = moves + moveCost()
        return !(Challenge.ECHO in challenges && next % ECHO_EVERY == 0) &&
            !(Challenge.MIRROR in challenges && next % MIRROR_EVERY == 0) &&
            !(Challenge.SNEAKY in challenges && next % SNEAKY_EVERY == 0)
    }
    fun undoSwap() {
        val previous = undoOrder ?: return
        if (!started || advancing || !canUndo()) return
        undoOrder = null; selected = -1; sneakyPair = null; combo = 0
        moves += moveCost()
        arrangement = previous
        finishMove(previous, false)
    }
    fun pick(index: Int) {
        if (!started || advancing) return
        play(Sfx.PICKUP)
        when (selected) {
            -1 -> selected = index
            index -> selected = -1
            else -> swap(selected, index)
        }
    }

    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Orange, background = Ink, surface = Panel, onSurface = Color.White)) {
        Box(Modifier.fillMaxSize().background(Ink)) {
            AnimatedContent(targetState = page, label = "page", transitionSpec = { val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1; (slideInHorizontally(tween(320)) { direction * it / 4 } + fadeIn(tween(320))) togetherWith (slideOutHorizontally(tween(220)) { -direction * it / 6 } + fadeOut(tween(180))) }) { screen ->
                when (screen) {
                    Page.SPLASH -> SplashScreen { page = Page.HOME }
                    Page.HOME -> HomeScreen(unlocked, bestMoves, pro, difficulty, bottleType, multiplayer,
                        onDifficulty = { difficulty = it; prefs.putInt("difficulty", it.ordinal) },
                        onBottles = { bottleType = it; prefs.putInt("bottles", it.ordinal) },
                        onMultiplayer = { multiplayer = it; prefs.putBoolean("multiplayer", it) },
                        onStart = { if (multiplayer) page = Page.ROOMS else { level = unlocked; startMatch() } }, onLevels = { page = Page.LEVELS }, onSettings = { page = Page.SETTINGS },
                        streak = liveStreak(dailyLast, dailyStreak, epochDay()), dailyDone = dailyLast == epochDay(), onDaily = { startDaily() }, onShelf = { shelfFrom = Page.HOME; page = Page.SHELF })
                    Page.LEVELS -> LevelsScreen(unlocked, completed, stars = { starCounts[it] ?: 0 }, onBack = { page = Page.HOME }, onShelf = { shelfFrom = Page.LEVELS; page = Page.SHELF }, onSelect = { level = it; multiplayer = false; startMatch() })
                    Page.SETTINGS -> SettingsScreen(music, onMusic = { music = it; prefs.putBoolean("music_on", it) }, sound = sound, haptics = haptics, timer = timerEnabled, pro = pro, onBack = { page = Page.HOME }, onSound = { sound = it; prefs.putBoolean("sound", it) }, onHaptics = { haptics = it; prefs.putBoolean("haptics", it) }, onTimer = { timerEnabled = it; prefs.putBoolean("timer", it) }, onPro = { billing.buy() }, onRestore = { billing.restore(announce = true) },
                        account = account, signingIn = signingIn,
                        onSignIn = {
                            if (!signingIn) scope.launch {
                                signingIn = true
                                auth.signIn()
                                    .onSuccess { name -> account = name; prefs.putString("account", name) }
                                    .onFailure { Toast.makeText(context, it.message ?: "Sign-in failed", Toast.LENGTH_LONG).show() }
                                signingIn = false
                            }
                        },
                        onSignOut = { scope.launch { auth.signOut(); account = null; prefs.putString("account", null) } },
                        onHowTo = { page = Page.HOWTO }, reduceMotion = reduceMotion, onReduceMotion = { reduceMotion = it; prefs.putBoolean("reduce_motion", it) })
                    Page.ROOMS -> RoomsMenuScreen(onCreate = { page = Page.CREATE }, onJoin = { page = Page.JOIN }, onBack = { page = Page.HOME })
                    Page.CREATE -> CreateRoomScreen(name = prefs.getString("account") ?: "", target = raceTarget, difficulty = difficulty, bottles = bottleType,
                        onRules = { t, d, b -> raceTarget = t; difficulty = d; bottleType = b },
                        onCreate = { createRoom(it) }, onBack = { restoreSoloRules(); page = Page.ROOMS })
                    Page.JOIN -> JoinRoomScreen(status = roomStatus, onFind = { code, name -> findRoom(code, name) },
                        onJoin = { address, code, name -> joinByAddress(address, code, name) }, onBack = { page = Page.ROOMS })
                    Page.LOBBY -> RoomLobbyScreen(code = roomCode.orEmpty(), players = roomPlayers, isHost = roomIsHost, rules = roomRules, status = roomStatus,
                        canStart = roomPlayers.size >= 2, onShare = { shareRoomCode() }, onStart = { startRace() }, onLeave = { leaveRoom(); page = Page.HOME })
                    Page.RESULTS -> RaceResultsScreen(board = raceBoard, winner = raceWinner, isHost = roomIsHost, canRematch = roomPlayers.size >= 2 && raceCountdown == 0, onRematch = { startRace() }, onDone = { leaveRoom(); page = Page.HOME })
                    Page.SHELF -> ShelfScreen(completed.size) { page = shelfFrom }
                    Page.HOWTO -> HowToScreen { page = Page.SETTINGS }
                    Page.GAME -> GameScreen(if (daily) "DAILY" else if (multiplayer) "PLAYER $player" else "LEVEL $level", spec, playBottles, playDifficulty, multiplayer, arrangement, target, selected, started, finished, timedOut,
                        if (timerOn) (spec.seconds * cartons - elapsed).coerceAtLeast(0) else elapsed, if (timerOn) (spec.seconds * cartons - elapsed).toFloat() / (spec.seconds * cartons) else -1f, moves, correct, feedback,
                        onBack = { if (started) showPause = true else { leaveRoom(); page = Page.HOME } },
                        onPick = { pick(it) }, onSwap = { from, to -> swap(from, to) }, haptics = haptics, challenges = challenges, frozenSlot = frozenSlot, hidden = hidden, limit = limit, palette = palette, carton = carton, cartons = cartons, advancing = advancing, cracked = cracked, slide = { slide.value }, sneaky = sneakyPair, sneakyTick = sneakyTick, rival = raceLine(), racers = if (raceActive) roomPlayers.map { name -> name to (raceBoard.firstOrNull { it.name == name }?.level ?: 1) } else emptyList(), raceTarget = raceTarget, combo = combo, sparks = sparkPair, sparkTick = sparkTick, hintLabel = if (raceActive) (if (raceHintsLeft > 0) "HINT · $raceHintsLeft LEFT" else "NO HINTS LEFT") else if (pro) "HINT" else if (freeHintReady()) "HINT · FREE" else if (hintBank > 0) "HINT · $hintBank LEFT" else "WATCH AD · 2 HINTS", onHint = { useHint() }, hintAvailable = !raceActive || raceHintsLeft > 0, waitingForResults = raceActive && level >= raceTarget,
                        canUndo = canUndo(), onUndo = { undoSwap() },
                        onReset = { startRound(unlockedByAd = true) },
                        onPause = { showPause = true },
                        onNext = { nextLevel() },
                        onHome = { leaveRoom(); page = Page.HOME },
                        daily = daily, streak = dailyStreak, pins = pins, onPin = { togglePin(it) }, tutorialStep = tutorialStep, onTutorialClose = { tutorialSeen = moves })
                }
            }
            if (raceCountdown > 0) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Text("$raceCountdown", color = Yellow, fontWeight = FontWeight.Black, fontSize = 96.sp)
            }
            AnimatedVisibility(visible = showIntro && page == Page.GAME, enter = fadeIn(tween(150)) + scaleIn(tween(250), initialScale = 0.8f), exit = fadeOut(tween(200))) {
                LevelPopup(if (daily) "DAILY" else "LEVEL $level", onDismiss = { endIntro() })
            }
            if (showComplete && finished && page == Page.GAME) GameDialog(onDismissRequest = {}, title = { Text("Level $level complete!") }, text = {
                val total = earlierMoves + moves
                val par = spec.count * cartons
                val stars = if (total <= par) 3 else if (total <= par * 2) 2 else 1
                LevelCompleteStats(moves = total, seconds = elapsed, stars = stars)
            }, confirmButton = { TextButton(onClick = { showComplete = false; nextLevel(); slideIn() }) { Text("NEXT") } }, dismissButton = { TextButton(onClick = { showComplete = false; page = Page.HOME }) { Text("EXIT") } })
            if (showPause) GameDialog(onDismissRequest = { showPause = false }, title = { Text("Game paused") }, text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (raceActive) "The race clock keeps running." else "Take a breather. Your current arrangement is safe.")
                    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        PauseToggle("Music", Icons.Default.MusicNote, music) { music = !music; prefs.putBoolean("music_on", music) }
                        PauseToggle("SFX", Icons.Default.VolumeUp, sound) { sound = !sound; prefs.putBoolean("sound", sound) }
                        PauseToggle("Haptics", Icons.Default.Vibration, haptics) { haptics = !haptics; prefs.putBoolean("haptics", haptics) }
                    }
                }
            }, confirmButton = { TextButton(onClick = { showPause = false }) { Text("RESUME") } }, dismissButton = { TextButton(onClick = { showPause = false; started = false; leaveRoom(); page = Page.HOME }) { Text("EXIT") } })
            matchResult?.let { result -> GameDialog(onDismissRequest = {}, title = { Text("Match over") }, text = { Text(result) }, confirmButton = { TextButton(onClick = { matchResult = null; leaveRoom(); page = Page.HOME }) { Text("HOME") } }) }
            if (billing.sheetOpen) CardSheet(billing)
            if (showUnlock) GameDialog(onDismissRequest = { showUnlock = false; page = Page.HOME }, title = { Text("Unlock level $level") }, text = { Text("Watch one short rewarded video to unlock this challenge. You can also subscribe to Pro to remove all ad gates.") }, confirmButton = { TextButton(onClick = {
                ads.showRewarded(context as Activity,
                    onReward = { prefs.putBoolean("gate_$level", true); showUnlock = false; startRound(unlockedByAd = true) },
                    onUnavailable = { Toast.makeText(context, "An internet connection is required for rewards. Connect and try again; if already connected, the video may still be loading.", Toast.LENGTH_LONG).show() })
            }) { Text("WATCH VIDEO") } }, dismissButton = { TextButton(onClick = { showUnlock = false; page = Page.HOME; billing.buy() }) { Text("GET PRO") } })
        }
    }
    }
}
