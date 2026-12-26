package com.matchbottles.game

import android.content.Context
import android.app.Activity
import android.widget.Toast
import android.os.Bundle
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow

private val Ink = Color(0xFF101E29)
private val Panel = Color(0xFF1D303D)
private val Panel2 = Color(0xFF263D4A)
private val Cream = Color(0xFFF5F0E7)
private val Orange = Color(0xFFFFA342)
private val Green = Color(0xFF32C786)
private val Red = Color(0xFFEF6964)
private val Yellow = Color(0xFFFFD43B)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Google's engine usually sounds most natural. Android falls back to the phone's default without it.
        tts = TextToSpeech(this, { status -> if (status == TextToSpeech.SUCCESS) chooseVoice() }, "com.google.android.tts")
        setContent { MatchBottlesApp(onSpeak = { speak(it) }) }
    }
    /** Picks the best installed offline voice for the game's English lines. */
    private fun chooseVoice() {
        val engine = tts ?: return
        val locale = Locale.getDefault().takeIf { it.language == "en" } ?: Locale.US
        engine.language = locale
        runCatching {
            engine.voices
                .filter { it.locale.language == "en" && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
                .maxWithOrNull(compareBy({ it.locale.country == locale.country }, { it.quality }, { -it.latency }))
                ?.let { engine.voice = it }
        }
        engine.setSpeechRate(0.98f)
        engine.setPitch(1.06f)
    }
    private fun speak(message: String) { tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "crate_${System.nanoTime()}") }
    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}

private enum class Page { SPLASH, HOME, LEVELS, SETTINGS, HOWTO, GAME }
internal enum class Difficulty(val label: String, val bottles: Int, val baseSeconds: Int, val hint: String) {
    EASY("Easy", 4, 100, "Right and wrong slots are highlighted"),
    MEDIUM("Medium", 6, 100, "Only right slots are highlighted"),
    HARD("Hard", 8, 90, "No highlights, just the match count")
}
private const val MAX_LEVEL = 1000
private data class LevelSpec(val count: Int, val seconds: Int, val carton: String, val backdrop: Color)
private fun levelSpec(level: Int, difficulty: Difficulty): LevelSpec {
    // One extra bottle every 10 levels, at most two extra.
    val extra = ((level - 1) / 10).coerceAtMost(2)
    val count = difficulty.bottles + extra
    // After the bottle count tops out, the clock gets 5s tighter every 100 levels.
    val squeeze = ((level - 1) / 100) * 5
    return LevelSpec(count, difficulty.baseSeconds + extra * 15 - squeeze, listOf("CARDBOARD CRATE", "JUICE CARTON", "BOTTLE CASE", "PARTITIONED BOX")[(level - 1) % 4], listOf(Color(0xFFE9E1D4), Color(0xFFDCE9E5), Color(0xFFE8DFED), Color(0xFFE8E8D8))[(level - 1) % 4])
}
private data class Score(val solved: Boolean, val correct: Int, val moves: Int, val time: Int)
private fun winner(a: Score, b: Score): String {
    val order = compareBy<Score>({ it.solved }, { it.correct }, { -it.moves }, { -it.time })
    val result = order.compare(a, b)
    return if (result > 0) "Player 1 wins!" else if (result < 0) "Player 2 wins!" else "It's a tie!"
}
private fun shuffledStart(target: List<Int>): List<Int> =
    target.shuffled(Random(System.nanoTime())).let { if (it == target) it.reversed() else it }

@Composable
private fun MatchBottlesApp(onSpeak: (String) -> Unit) {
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
    var bestMoves by remember { mutableIntStateOf(prefs.getInt("best_moves", 0)) }
    var voice by remember { mutableStateOf(prefs.getBoolean("voice", true)) }
    var music by remember { mutableStateOf(prefs.getBoolean("music", true)) }
    BackgroundMusic(context as ComponentActivity, music)
    var sound by remember { mutableStateOf(prefs.getBoolean("sound", true)) }
    var haptics by remember { mutableStateOf(prefs.getBoolean("haptics", true)) }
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
    var started by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    var elapsed by remember { mutableIntStateOf(0) }
    var moves by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var feedback by remember { mutableStateOf("Ready when you are") }
    var suggestionUsed by remember { mutableStateOf(false) }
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
    val cartons = if (multiplayer) 1 else cartonsFor(level)
    val challenges = if (multiplayer) emptySet() else challengesFor(level)
    val frozenSlot = if (moves < FROZEN_SWAPS) arrangement.indexOf(frozenId) else -1
    val spec = levelSpec(if (multiplayer) 1 else level, difficulty)
    val limit = if (Challenge.MOVE_LIMIT in challenges) moveLimit(spec.count) else 0
    val correct = arrangement.indices.count { arrangement[it] == target.getOrNull(it) }
    val haptic = LocalHapticFeedback.current

    fun say(message: String) { if (voice) onSpeak(message) }
    val sounds = remember { SoundManager(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { sounds.release() } }
    fun play(sfx: Sfx, rate: Float = 1f) { if (sound) sounds.play(sfx, rate) }
    fun tick() = play(Sfx.PICKUP)
    fun vibrate() { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    // Deals the current carton: a new hidden order, bottles and tricks.
    fun loadCarton() {
        moves = 0; selected = -1; suggestionUsed = false; frozenId = -1; hidden = emptySet(); sneakyPair = null
        val count = levelSpec(if (multiplayer) 1 else level, difficulty).count
        // Each multiplayer turn gets its own puzzle, so watching player 1 gives nothing away.
        target = (0 until count).toList().shuffled(if (multiplayer) Random(System.nanoTime()) else Random(level * 104729 + carton))
        palette = pickPalette(bottleType, count)
        arrangement = shuffledStart(target)
        val active = if (multiplayer) emptySet() else challengesFor(level)
        // Freeze a misplaced bottle, so it can't be a free answer.
        if (Challenge.FROZEN in active) frozenId = arrangement.filterIndexed { i, id -> id != target[i] }.random()
        if (Challenge.MYSTERY in active) hidden = arrangement.shuffled().take(2).toSet()
    }
    fun startRound(unlockedByAd: Boolean = false) {
        started = false; finished = false; timedOut = false; showPause = false
        advancing = false; showIntro = false; scope.launch { slide.snapTo(0f) }
        elapsed = 0; moves = 0; selected = -1; suggestionUsed = false
        target = emptyList(); arrangement = emptyList(); frozenId = -1; hidden = emptySet()
        page = Page.GAME
        if (!multiplayer && !unlockedByAd && level >= 10 && (level - 10) % 3 == 0 && !pro && !prefs.getBoolean("gate_$level", false)) { showUnlock = true; return }
        carton = 0; earlierMoves = 0; cracked = emptyList()
        loadCarton()
        started = true; feedback = "Find the hidden arrangement"
        if (multiplayer) { say("Ready? Go!"); tick() } else showIntro = true
    }
    fun endIntro() {
        if (!showIntro) return
        showIntro = false; say("Ready? Go!"); tick()
    }
    fun startMatch() { player = 1; firstScore = null; matchResult = null; showHandoff = false; startRound() }
    fun endTurn(score: Score) {
        if (!multiplayer) return
        val first = firstScore
        if (player == 1) { firstScore = score; showHandoff = true }
        else if (first != null) matchResult = winner(first, score) + "\n\nPlayer 1: ${first.correct} matched, ${first.moves} moves, ${first.time}s\nPlayer 2: ${score.correct} matched, ${score.moves} moves, ${score.time}s"
    }

    // Counts down only while the app is in front, so a full-screen ad can't hide the popup.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(showIntro, focused, showPause) {
        if (showIntro && focused && !showPause) { delay(1500); endIntro() }
    }
    LaunchedEffect(started, showPause, showIntro, advancing, elapsed) {
        if (started && !showPause && !showIntro && !advancing) {
            delay(1000); elapsed++
            if (timerEnabled && elapsed >= spec.seconds * cartons) {
                started = false; timedOut = true; selected = -1
                feedback = "Time is up"; say("Oh no, time's up!")
                endTurn(Score(false, correct, moves, elapsed))
            }
        }
    }
    // Slides the new round in. Launched on the outer scope so a state change can't cancel it midway.
    fun slideIn() { scope.launch { slide.snapTo(1f); slide.animateTo(0f, tween(320, easing = FastOutSlowInEasing)) } }
    fun adDue() = !pro && level >= 3 && level % 3 == 0
    fun nextLevel() {
        if (adDue()) ads.showInterstitial(context as Activity)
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
        if (finished && page == Page.GAME && !multiplayer) { delay(1200); showComplete = true }
    }
    BackHandler(page != Page.HOME && page != Page.SPLASH) {
        if (page == Page.GAME && started) showPause = true else if (page == Page.HOWTO) page = Page.SETTINGS else page = Page.HOME
    }

    fun swap(from: Int, to: Int) {
        if (!started || advancing || from !in arrangement.indices || to !in arrangement.indices) return
        if (from == frozenSlot || to == frozenSlot) { selected = -1; feedback = "That bottle is still frozen"; play(Sfx.ICE); return }
            val list = arrangement.toMutableList()
            list[from] = arrangement[to]; list[to] = arrangement[from]
            arrangement = list.toList(); selected = -1; moves++
            var shifted = false
            if (Challenge.SNEAKY in challenges && moves % SNEAKY_EVERY == 0 && list != target) {
                val wrong = list.indices.filter { list[it] != target[it] && !(moves < FROZEN_SWAPS && list[it] == frozenId) }.shuffled()
                // Never let the trick finish the puzzle or place a bottle for the player.
                val pair = wrong.flatMap { a -> wrong.map { b -> a to b } }.firstOrNull { (a, b) -> a != b && list[b] != target[a] && list[a] != target[b] }
                if (pair != null) {
                    val (a, b) = pair
                    val held = list[a]; list[a] = list[b]; list[b] = held
                    arrangement = list.toList(); shifted = true
                    sneakyPair = a to b; sneakyTick++
                }
            }
            val now = list.indices.count { list[it] == target[it] }
            // The chime climbs as more bottles land in the right place.
            if (now > correct) play(Sfx.MATCH, 0.9f + 0.5f * now / list.size) else play(Sfx.PLACE, if (now < correct) 0.75f else 1f)
            if (now == list.size) play(Sfx.WIN)
            vibrate()
            if (now == list.size && carton + 1 < cartons) {
                advancing = true
                feedback = "Carton ${carton + 1} of $cartons cracked!"; say("Great job, you cracked it! On to the next one.")
            } else if (now == list.size) {
                started = false; finished = true; feedback = "Perfect arrangement!"
                say("Yes! You got every one. Brilliant!")
                if (!multiplayer) {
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
                started = false; timedOut = true; feedback = "Out of moves"; say("Oh, you're out of moves.")
            } else {
                feedback = if (shifted) "Sneaky! Two bottles traded places · $now correct" else "$now correct · ${list.size - now} to fix"
            }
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

    MaterialTheme(colorScheme = darkColorScheme(primary = Orange, background = Ink, surface = Panel, onSurface = Color.White)) {
        Box(Modifier.fillMaxSize().background(Ink)) {
            AnimatedContent(targetState = page, label = "page", transitionSpec = { val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1; (slideInHorizontally(tween(320)) { direction * it / 4 } + fadeIn(tween(320))) togetherWith (slideOutHorizontally(tween(220)) { -direction * it / 6 } + fadeOut(tween(180))) }) { screen ->
                when (screen) {
                    Page.SPLASH -> SplashScreen { page = Page.HOME }
                    Page.HOME -> HomeScreen(unlocked, bestMoves, pro, difficulty, bottleType, multiplayer,
                        onDifficulty = { difficulty = it; prefs.putInt("difficulty", it.ordinal) },
                        onBottles = { bottleType = it; prefs.putInt("bottles", it.ordinal) },
                        onMultiplayer = { multiplayer = it; prefs.putBoolean("multiplayer", it) },
                        onStart = { level = unlocked; startMatch() }, onLevels = { page = Page.LEVELS }, onSettings = { page = Page.SETTINGS })
                    Page.LEVELS -> LevelsScreen(unlocked, completed, stars = { prefs.getInt("stars_$it", 0) }, onBack = { page = Page.HOME }, onSelect = { level = it; multiplayer = false; startMatch() })
                    Page.SETTINGS -> SettingsScreen(music, onMusic = { music = it; prefs.putBoolean("music", it) }, voice = voice, sound = sound, haptics = haptics, timer = timerEnabled, pro = pro, onBack = { page = Page.HOME }, onVoice = { voice = it; prefs.putBoolean("voice", it) }, onSound = { sound = it; prefs.putBoolean("sound", it) }, onHaptics = { haptics = it; prefs.putBoolean("haptics", it) }, onTimer = { timerEnabled = it; prefs.putBoolean("timer", it) }, onPro = { billing.buy() }, onRestore = { billing.restore(announce = true) },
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
                        onHowTo = { page = Page.HOWTO })
                    Page.HOWTO -> HowToScreen { page = Page.SETTINGS }
                    Page.GAME -> GameScreen(if (multiplayer) "PLAYER $player" else "LEVEL $level", spec, bottleType, difficulty, multiplayer, arrangement, target, selected, started, finished, timedOut,
                        if (timerEnabled) (spec.seconds * cartons - elapsed).coerceAtLeast(0) else elapsed, if (timerEnabled) (spec.seconds * cartons - elapsed).toFloat() / (spec.seconds * cartons) else -1f, moves, correct, feedback,
                        onBack = { if (started) showPause = true else page = Page.HOME },
                        onPick = { pick(it) }, onSwap = { from, to -> swap(from, to) }, haptics = haptics, challenges = challenges, frozenSlot = frozenSlot, hidden = hidden, limit = limit, palette = palette, carton = carton, cartons = cartons, advancing = advancing, cracked = cracked, slide = { slide.value }, sneaky = sneakyPair, sneakyTick = sneakyTick,
                        onSuggest = { if (!suggestionUsed) { arrangement = target.shuffled(Random(level * 4411L + 17)).let { if (it == target) it.reversed() else it }; suggestionUsed = true; selected = -1; feedback = "Starting order ready. Solution still hidden" } else feedback = "Suggestion already used this round" },
                        onReset = { startRound(unlockedByAd = true) },
                        onPause = { showPause = true },
                        onNext = { nextLevel() },
                        onHome = { page = Page.HOME })
                }
            }
            AnimatedVisibility(visible = showIntro && page == Page.GAME, enter = fadeIn(tween(150)) + scaleIn(tween(250), initialScale = 0.8f), exit = fadeOut(tween(200))) {
                LevelPopup(level, onDismiss = { endIntro() })
            }
            if (showComplete && finished && page == Page.GAME) GameDialog(onDismissRequest = {}, title = { Text("Level $level complete!") }, text = {
                val total = earlierMoves + moves
                val par = spec.count * cartons
                val stars = if (total <= par) 3 else if (total <= par * 2) 2 else 1
                LevelCompleteStats(moves = total, seconds = elapsed, stars = stars)
            }, confirmButton = { TextButton(onClick = { showComplete = false; nextLevel(); slideIn() }) { Text("NEXT") } }, dismissButton = { TextButton(onClick = { showComplete = false; page = Page.HOME }) { Text("EXIT") } })
            if (showPause) GameDialog(onDismissRequest = { showPause = false }, title = { Text("Game paused") }, text = { Text("Take a breather. Your current arrangement is safe.") }, confirmButton = { TextButton(onClick = { showPause = false }) { Text("RESUME") } }, dismissButton = { TextButton(onClick = { showPause = false; started = false; page = Page.HOME }) { Text("EXIT") } })
            if (showHandoff) GameDialog(onDismissRequest = {}, title = { Text("Pass the phone") }, text = { Text("Player 1 is done. Player 2, tap when you're ready.") }, confirmButton = { TextButton(onClick = { showHandoff = false; player = 2; startRound() }) { Text("I'M READY") } })
            matchResult?.let { result -> GameDialog(onDismissRequest = {}, title = { Text("Match over") }, text = { Text(result) }, confirmButton = { TextButton(onClick = { startMatch() }) { Text("REMATCH") } }, dismissButton = { TextButton(onClick = { matchResult = null; page = Page.HOME }) { Text("HOME") } }) }
            if (billing.sheetOpen) CardSheet(billing)
            if (showUnlock) GameDialog(onDismissRequest = { showUnlock = false; page = Page.HOME }, title = { Text("Unlock level $level") }, text = { Text("Watch one short rewarded video to unlock this challenge. You can also subscribe to Pro to remove all ad gates.") }, confirmButton = { TextButton(onClick = {
                ads.showRewarded(context as Activity,
                    onReward = { prefs.putBoolean("gate_$level", true); showUnlock = false; startRound(unlockedByAd = true) },
                    onUnavailable = { Toast.makeText(context, "Rewarded video is loading. Please try again shortly.", Toast.LENGTH_LONG).show() })
            }) { Text("WATCH VIDEO") } }, dismissButton = { TextButton(onClick = { showUnlock = false; page = Page.HOME; billing.buy() }) { Text("GET PRO") } })
        }
    }
}

@Composable private fun LevelPopup(level: Int, onDismiss: () -> Unit) {
    // Covers the board so nothing can be moved before play begins. Tap to skip.
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.Center) {
        val shape = RoundedCornerShape(24.dp)
        Text("LEVEL $level", color = Orange, fontWeight = FontWeight.Black, fontSize = 36.sp, letterSpacing = 2.sp, modifier = Modifier.clip(shape).background(Panel).border(3.dp, Orange, shape).padding(horizontal = 40.dp, vertical = 28.dp))
    }
}

/** Moves and time count up together, then each star pops in on its own. */
@Composable private fun LevelCompleteStats(moves: Int, seconds: Int, stars: Int) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val shownMoves by animateIntAsState(if (started) moves else 0, tween(900, easing = FastOutSlowInEasing), label = "moves")
    val shownSeconds by animateIntAsState(if (started) seconds else 0, tween(900, easing = FastOutSlowInEasing), label = "seconds")
    var earned by remember { mutableIntStateOf(0) }
    LaunchedEffect(stars) {
        delay(950)
        repeat(stars) { index ->
            earned = index + 1
            delay(420)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { index -> CompleteStar(on = index < earned, large = index == 1) }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            GameStat("MOVES", shownMoves.toString())
            GameStat("TIME", "%02d:%02d".format(shownSeconds / 60, shownSeconds % 60))
        }
    }
}

@Composable private fun CompleteStar(on: Boolean, large: Boolean) {
    val scale by animateFloatAsState(if (on) 1f else 0.6f, spring(dampingRatio = 0.4f, stiffness = 380f), label = "star")
    Text(
        "★",
        color = if (on) Yellow else Color.White.copy(alpha = 0.18f),
        fontSize = if (large) 52.sp else 40.sp,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
    )
}

@Composable private fun SplashScreen(onDone: () -> Unit) {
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

@Composable private fun ScreenFrame(title: String, onBack: (() -> Unit)? = null, scene: Int? = null, content: @Composable ColumnScope.() -> Unit) {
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

@Composable private fun SectionTitle(text: String) { Text(text, color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)) }
@Composable private fun Note(text: String) { Text(text, color = Color.LightGray, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)) }
@Composable private fun HowToScreen(onBack: () -> Unit) {
    ScreenFrame("HOW TO PLAY", onBack) {
        listOf("Tap one bottle, then another, to swap them.", "Match the hidden order to open the carton.", "Easy shows right and wrong slots. Medium shows right slots only. Hard shows just the match count.", "Multiplayer: two players take turns. Solving wins, then most matched, fewest moves and fastest time.", "From level 21, a level has several cartons to crack in a row, sharing one timer.", "From level 11, single player adds tricks: frozen bottles, move limits, mystery bottles and sneaky swaps. Later levels combine them.").forEach {
            Text(it, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(vertical = 10.dp))
        }
    }
}

@Composable private fun LevelsScreen(unlocked: Int, completed: Set<Int>, stars: (Int) -> Int, onBack: () -> Unit, onSelect: (Int) -> Unit) {
    ScreenFrame("LEVELS", onBack) {
        Text("Tap any level to play it. Yellow edge: completed. Green edge: not completed. The pulsing level is next.", color = Color.LightGray, fontSize = 12.sp)
        LazyVerticalGrid(state = rememberLazyGridState(((unlocked - 1) / 10) * 11), columns = GridCells.Fixed(4), modifier = Modifier.fillMaxSize().padding(top = 14.dp), contentPadding = PaddingValues(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val names = listOf("Sunset Pier", "Retro Diner", "Night Market", "Ice Vault")
            (1..MAX_LEVEL).chunked(10).forEachIndexed { chapter, levels ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    // Every trick that appears anywhere in this chapter, shown as its badge icon.
                    val tricks = levels.flatMap { challengesFor(it) }.distinct().sortedBy { it.ordinal }
                    Column(Modifier.padding(top = 8.dp)) {
                        Text("Chapter ${chapter + 1}: ${names[chapter % names.size]}  ·  ${levels.count { it in completed }}/${levels.size}", color = Orange, fontWeight = FontWeight.Black, fontSize = 15.sp)
                        if (tricks.isNotEmpty()) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            tricks.forEach { trick ->
                                Text(trick.title.substringBefore(' '), fontSize = 14.sp, modifier = Modifier.clip(CircleShape).background(Color(0xCC0B2347)).border(1.dp, Orange, CircleShape).padding(horizontal = 7.dp, vertical = 3.dp))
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
                        if (earned > 0) Text("★".repeat(earned) + "☆".repeat(3 - earned), color = Yellow, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable private fun pulseScale(): Float =
    rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, 1.08f, infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulseScale"
    ).value

@Composable private fun SettingsScreen(music: Boolean, onMusic: (Boolean) -> Unit, voice: Boolean, sound: Boolean, haptics: Boolean, timer: Boolean, pro: Boolean, onBack: () -> Unit, onVoice: (Boolean) -> Unit, onSound: (Boolean) -> Unit, onHaptics: (Boolean) -> Unit, onTimer: (Boolean) -> Unit, onPro: () -> Unit, onRestore: () -> Unit, account: String?, signingIn: Boolean, onSignIn: () -> Unit, onSignOut: () -> Unit, onHowTo: () -> Unit) {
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
        SettingSwitch("Voice commentary", "Spoken hints and celebrations", voice, onVoice)
        SettingSwitch("Sound effects", "Tap and success feedback", sound, onSound)
        SettingSwitch("Haptic feedback", "Small vibration on actions", haptics, onHaptics)
        Spacer(Modifier.height(18.dp)); Text("MATCH BOTTLES PRO", color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) { Text(if (pro) "You're on Pro" else "$3 / month", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black); Text("Remove ads and ad-based level gates. Billed monthly by card through Flutterwave.", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)); Button(onClick = onPro, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Orange)) { Text(if (pro) "MANAGE SUBSCRIPTION" else "GET PRO · $3 / MONTH", color = Ink, fontWeight = FontWeight.Bold) }
                TextButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) { Text("RESTORE PURCHASES", color = Color.White) } }
        }
        OutlinedButton(onClick = onHowTo, modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) { Text("HOW TO PLAY") }
        Spacer(Modifier.height(18.dp)); Text("ABOUT", color = Orange, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        Text("Match Bottles · Version 1.0 · A Wyte Games title", color = Color.LightGray, fontSize = 12.sp)
      }
    }
}
@Composable private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) { Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Color.LightGray, fontSize = 11.sp) }; Switch(checked, onCheckedChange = onChange) } }

@Composable private fun GameScreen(title: String, spec: LevelSpec, type: BottleType, difficulty: Difficulty, multiplayer: Boolean, arrangement: List<Int>, target: List<Int>, selected: Int, started: Boolean, finished: Boolean, timedOut: Boolean, time: Int, timeLeft: Float, moves: Int, correct: Int, feedback: String, onBack: () -> Unit, onPick: (Int) -> Unit, onSwap: (Int, Int) -> Unit, haptics: Boolean, challenges: Set<Challenge>, frozenSlot: Int, hidden: Set<Int>, limit: Int, palette: List<Int>, carton: Int, cartons: Int, advancing: Boolean, cracked: List<List<Int>>, slide: () -> Float, sneaky: Pair<Int, Int>?, sneakyTick: Int, onSuggest: () -> Unit, onReset: () -> Unit, onPause: () -> Unit, onNext: () -> Unit, onHome: () -> Unit) {
    // Which cracked carton is being looked at; -1 is the one in play.
    var viewing by remember(carton, cracked.size) { mutableIntStateOf(-1) }
    val shown = if (viewing in cracked.indices) viewing else carton
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
    ScreenFrame(title, onBack, scene = title.removePrefix("LEVEL ").toIntOrNull() ?: 1) {
      // Nothing scrolls: the carton takes whatever height the HUD, badges and buttons leave.
      BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val slidePx = with(density) { maxWidth.toPx() }
        Column(Modifier.fillMaxSize().offset { IntOffset((slide() * slidePx).roundToInt(), 0) }) {
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GameStat("TIME", "%02d:%02d".format(time / 60, time % 60))
            GameStat("MATCHED", "$correct/${spec.count}")
            if (limit > 0) GameStat("LEFT", (limit - moves).toString()) else GameStat("MOVES", moves.toString())
            IconButton(onClick = onPause, enabled = started, modifier = Modifier.size(46.dp).clip(CircleShape).background(Orange)) { Icon(Icons.Default.Pause, "Pause", tint = Ink, modifier = Modifier.size(28.dp)) }
          }
          if (timeLeft >= 0f) { Spacer(Modifier.height(8.dp)); TimeBar(timeLeft) }
          if (cartons > 1) { Spacer(Modifier.height(8.dp)); CartonProgress(if (finished) cartons else carton, cartons) }
          if (challenges.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            challenges.forEach {
                val label = when (it) {
                    Challenge.SNEAKY -> "🌀 Swap in ${SNEAKY_EVERY - moves % SNEAKY_EVERY}"
                    Challenge.FROZEN -> if (moves < FROZEN_SWAPS) "🧊 ${FROZEN_SWAPS - moves}" else "🧊 Thawed"
                    Challenge.MOVE_LIMIT -> "🎯 ${limit - moves}"
                    else -> it.title
                }
                TrickPill(label, "${it.title}: ${it.rule}")
            }
          }
          if (cracked.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewing = shown - 1 }, enabled = shown > 0 && !advancing) { Icon(Icons.Default.ArrowBack, "Previous carton", tint = if (shown > 0 && !advancing) Orange else Color.Gray) }
            Text("CARTON ${shown + 1} OF $cartons", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
            IconButton(onClick = { viewing = if (shown + 1 < carton) shown + 1 else -1 }, enabled = shown < carton) { Icon(Icons.Default.ArrowForward, "Next carton", tint = if (shown < carton) Orange else Color.Gray) }
          }
          if (title == "LEVEL 1" && moves == 0 && !finished) Note("Tap two bottles to swap them")
          AnimatedContent(targetState = shown, label = "carton", modifier = Modifier.weight(1f).fillMaxWidth(), transitionSpec = { val direction = if (targetState > initialState) 1 else -1; slideInHorizontally(tween(260)) { direction * it } togetherWith slideOutHorizontally(tween(260)) { -direction * it } }) { index ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
              if (index < carton && index in cracked.indices) {
                BottleGrid(cracked[index], -1, false, false, borderFor = { Color.Transparent }, onPick = {}, onSwap = { _, _ -> }) { Bottle(it, type) }
              } else {
                key(carton) {
                  Box(Modifier.shake(timedOut)) {
                    BottleGrid(arrangement, selected, started && !advancing, haptics,
                        borderFor = { index ->
                            val right = arrangement.getOrNull(index) == target.getOrNull(index)
                            when {
                                selected == index -> Orange
                                started && right && difficulty != Difficulty.HARD -> Green
                                started && !right && difficulty == Difficulty.EASY -> Red
                                else -> Color.Transparent
                            }
                        },
                        onPick = onPick, onSwap = onSwap, frozenSlot = if (started) frozenSlot else -1,
                        rattle = started && correct >= arrangement.size - 2, open = finished, swaps = moves,
                        swirl = sneaky, swirlTick = sneakyTick) {
                            if (it in hidden && !finished) Text("❓", fontSize = 29.sp) else Bottle(palette[it], type)
                        }
                  }
                }
              }
            }
          }
          Text(if (finished) "✨ CARTON OPENED ✨" else feedback, color = if (finished) Green else Color.LightGray, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
          if (!multiplayer) {
            if (finished) {
                GameButton("NEXT LEVEL  →", onNext, Modifier.fillMaxWidth(), color = Green)
                TextButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) { Text("BACK TO HOME", color = Color.White) }
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GameButton(if (timedOut) "TRY AGAIN" else "RESET", onReset, Modifier.weight(1f), color = Cream, enabled = (started && shown == carton) || timedOut)
                GameButton("SUGGEST", onSuggest, Modifier.weight(1.3f), enabled = started && !advancing && shown == carton && Challenge.FROZEN !in challenges)
            }
          }
        }
      }
    }
    if (finished) Confetti(Modifier.fillMaxSize())
    }
}
@Composable private fun GameStat(label: String, value: String) { Column(Modifier.widthIn(min = 82.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(.07f)).border(1.dp, Color.White.copy(.12f), RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(label, color = Color.LightGray, fontSize = 8.sp, fontWeight = FontWeight.Bold); Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black) } }
