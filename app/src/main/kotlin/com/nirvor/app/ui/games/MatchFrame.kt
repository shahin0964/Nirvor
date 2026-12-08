package com.nirvor.app.ui.games

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.R
import com.nirvor.app.games.BotLevel
import com.nirvor.app.games.GameId
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.GameSound
import com.nirvor.app.games.MatchEnd
import com.nirvor.app.games.Outcome
import com.nirvor.app.games.Reward
import com.nirvor.app.games.Slot
import com.nirvor.app.games.net.Online
import com.nirvor.app.games.net.Session
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.PageHeader
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.TGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Who the match is against. */
sealed interface Rival {
    /** The player number of the person holding the phone (two players share it when [Local]). */
    val me: Int

    data object Local : Rival {
        override val me = 1
    }

    /** [nick]: a bot that took an online seat because no person was found; shown with its name and 🤖. */
    class Bot(val level: BotLevel, override val me: Int = 1, val nick: String? = null, val avatar: String = "🤖") : Rival

    class Online(val session: Session) : Rival {
        override val me get() = session.me
    }
}

/** True when the person holding the phone moves for player [turn]. */
internal fun Rival.mine(turn: Int) = this is Rival.Local || turn == me

/** Sounds for as long as a match is on screen. */
@Composable
internal fun rememberSound(profile: GameProfile): GameSound {
    val context = LocalContext.current
    val sound = remember { GameSound(context.applicationContext, profile.player) }
    DisposableEffect(sound) { onDispose { sound.release() } }
    return sound
}

private const val TURN_SECONDS = 90

/** What every match has around its board: player bars, leaving, online clock, result and reward. */
@Composable
internal fun MatchFrame(
    profile: GameProfile,
    rival: Rival,
    name: String,
    round: Int,
    turn: Int,
    turns: Int,
    /** Fewer turns than this give no reward. */
    minTurns: Int,
    result: MatchEnd?,
    /** Points of the person holding the phone, for statistics and events. */
    score: Int,
    note: String,
    badge: (Int) -> String,
    sound: GameSound,
    arenaEntry: Int = 0,
    arenaPrize: Int = 0,
    onForceEnd: (MatchEnd) -> Unit,
    onAgain: () -> Unit,
    onExit: () -> Unit,
    buttons: @Composable RowScope.() -> Unit = {},
    board: @Composable (Modifier) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val me = rival.me
    var leaving by remember(round) { mutableStateOf(false) }
    var reward by remember(round) { mutableStateOf<Reward?>(null) }
    var refundClaimed by remember(round) { mutableStateOf(false) }
    LaunchedEffect(Unit) { com.nirvor.app.games.net.AdManager.init(context) }
    var showChat by remember { mutableStateOf(false) }
    var myBubble by remember { mutableStateOf("") }
    var oppBubble by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }
    val turnSeconds = remember(profile.game, profile.data.itemStats, profile.data.equipped) {
        when (profile.game) {
            GameId.Carrom -> 25 + profile.equippedStats(Slot.Striker).time * 5
            GameId.KolomFight -> 25 + profile.equippedStats(Slot.Pen).time * 5
            else -> TURN_SECONDS
        }
    }
    var clock by remember { mutableIntStateOf(turnSeconds) }
    val bot = (rival as? Rival.Bot)?.level
    val session = (rival as? Rival.Online)?.session
    val counted = rival !is Rival.Local

    fun leave() {
        if (result == null && counted && (session != null || turns >= 2)) profile.finish(Outcome.Loss, bot, score, true)
        onExit()
    }
    BackHandler { if (result != null || (turns < 2 && session == null)) leave() else leaving = true }

    if (session != null) {
        val early by session.end.collectAsState()
        SideEffect {
            session.rivalTurn = result == null && turn != me
            if (result != null) session.finish()
        }
        DisposableEffect(session) { onDispose { session.close() } }
        LaunchedEffect(early) {
            val e = early ?: return@LaunchedEffect
            if (result == null) {
                val won = e.winner == me
                val why = when (e.why) {
                    "resign" -> if (won) "বিপক্ষ খেলা ছেড়ে দিয়েছে" else "আপনি খেলা ছেড়েছেন"
                    "timeout" -> if (won) "বিপক্ষের সময় শেষ" else "আপনার সময় শেষ"
                    else -> if (won) "বিপক্ষের সংযোগ নেই" else "আপনার সংযোগ ছিল না"
                }
                onForceEnd(MatchEnd(e.winner, why))
            }
        }
        LaunchedEffect(turn, turns, result == null) {
            clock = turnSeconds
            while (result == null && clock > 0) {
                delay(1000)
                clock--
            }
        }
    }

    LaunchedEffect(myBubble) {
        if (myBubble.isNotEmpty()) {
            delay(3200)
            myBubble = ""
        }
    }
    LaunchedEffect(oppBubble) {
        if (oppBubble.isNotEmpty()) {
            delay(3200)
            oppBubble = ""
        }
    }
    if (session != null) {
        val incomingChat by session.rivalChat.collectAsState()
        LaunchedEffect(incomingChat) {
            incomingChat?.first?.let { oppBubble = it }
        }
    }

    fun sendQuick(msg: String) {
        val clean = com.nirvor.app.games.net.AntiCheat.cleanChat(msg)
        if (clean.isEmpty() || !com.nirvor.app.games.net.AntiCheat.canSendChat()) return
        myBubble = clean
        showChat = false
        chatInput = ""
        if (session != null) {
            scope.launch { session.sendChat(clean) }
        } else if (bot != null) {
            scope.launch {
                delay(900)
                if (oppBubble.isEmpty()) oppBubble = listOf("😎", "👏", "🔥", "দারুণ!", "ভালো শট!").random()
            }
        }
    }

    LaunchedEffect(round, result) {
        val r = result ?: return@LaunchedEffect
        if (!counted) {
            sound.play(GameSound.S.Win)
        } else if (reward == null) {
            val outcome = if (r.winner == 0) Outcome.Draw else if (r.winner == me) Outcome.Win else Outcome.Loss
            sound.play(if (outcome == Outcome.Loss) GameSound.S.Lose else GameSound.S.Win)
            reward = profile.finish(outcome, bot, score, turns < minTurns, arenaPrize)
            launch { Online.pushScore(context, profile) }
        }
    }

    fun seat(p: Int): Pair<String, String> = when {
        p == me -> profile.player.avatarItem.emoji to if (counted) name else "খেলোয়াড় ১"
        bot != null -> (rival as Rival.Bot).let { b -> if (b.nick != null) b.avatar to "${b.nick} 🤖" else "🤖" to "বট" }
        session != null -> session.rival.avatar.ifBlank { "🙂" } to session.rival.name.ifBlank { "খেলোয়াড়" }
        else -> "🧑" to "খেলোয়াড় ২"
    }

    @Composable
    fun bar(p: Int) {
        val (emoji, label) = seat(p)
        val active = result == null && turn == p
        val steady = session?.steady?.collectAsState()?.value ?: true
        val bubble = if (p == me) myBubble else oppBubble
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.r))
                    .background(if (active) TGreen.copy(alpha = 0.16f) else Color.White)
                    .padding(horizontal = 18.r, vertical = 11.r),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RText(emoji, 30, FontWeight.Normal, C.Ink)
                Spacer(Modifier.width(12.r))
                Column(Modifier.weight(1f)) {
                    RText(label, 20, FontWeight.SemiBold, C.Ink)
                    if (p == me) {
                        val rk = profile.data.rank
                        RText("${rk.emoji} ${rk.bn} · ${bnNum(profile.data.rp)} RP", 12, FontWeight.SemiBold, Color(rk.color))
                    }
                }
                val extra = when {
                    !active -> ""
                    session != null && !steady -> "📶 সংযোগ…"
                    session != null -> "⏱ ${bnNum(clock)}"
                    bot != null && p != me -> "ভাবছে…"
                    else -> "চাল দিন"
                }
                if (extra.isNotEmpty()) {
                    RText(extra, 16, FontWeight.Medium, if (session != null && clock < 15) C.Danger else C.Hint, Modifier.padding(end = 14.r))
                }
                RText(badge(p), 20, FontWeight.Bold, C.Ink)
            }
            if (bubble.isNotEmpty()) {
                Box(
                    Modifier
                        .padding(top = 4.r, start = 16.r)
                        .clip(RoundedCornerShape(14.r))
                        .background(Color(0xFF1E1B4B))
                        .padding(horizontal = 12.r, vertical = 6.r),
                ) {
                    RText("💬 $bubble", 15, FontWeight.SemiBold, Color.White)
                }
            }
        }
    }

    val hasCarromBg = profile.game == GameId.Carrom
    Box(Modifier.fillMaxSize().background(C.Sheet)) {
        if (hasCarromBg) {
            Image(
                painter = painterResource(R.drawable.carrom_bg),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.fillMaxSize()) {
            val sub = if ((rival as? Rival.Bot)?.nick != null) "অনলাইন · বট খেলোয়াড়" else if (bot != null) "বট · ${bot.bn}" else if (session != null) "অনলাইন ম্যাচ" else "দুজনের খেলা"
            Box(if (hasCarromBg) Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.84f)) else Modifier.fillMaxWidth()) {
                PageHeader(profile.game.title, sub, onBack = { if (result != null || (turns < 2 && session == null)) leave() else leaving = true })
            }
            Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 18.r, vertical = 6.r)) {
                bar(3 - me)
                board(Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.r))
                Box(Modifier.fillMaxWidth().height(34.r), contentAlignment = Alignment.Center) {
                    if (note.isNotEmpty() && hasCarromBg) {
                        Box(Modifier.clip(RoundedCornerShape(10.r)).background(Color.White.copy(alpha = 0.88f)).padding(horizontal = 12.r, vertical = 3.r)) {
                            RText(note, 18, FontWeight.SemiBold, CoinInk, align = TextAlign.Center)
                        }
                    } else {
                        RText(note, 18, FontWeight.SemiBold, CoinInk, align = TextAlign.Center)
                    }
                }
                bar(me)
                Spacer(Modifier.height(10.r))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.r, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    buttons()
                    SmallButton("💬", Color(profile.game.colorB)) { showChat = !showChat }
                    SmallButton(if (profile.player.sound) "🔊" else "🔇", Color(profile.game.colorB)) { profile.player.switchSound() }
                    SmallButton(if (profile.player.tilt) "🧊" else "⬜", Color(profile.game.colorB)) { profile.player.switchTilt() }
                }
            if (showChat) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.r)
                        .clip(RoundedCornerShape(16.r))
                        .background(Color.White)
                        .border(1.r, C.TodayBorder, RoundedCornerShape(16.r))
                        .padding(10.r),
                    verticalArrangement = Arrangement.spacedBy(8.r),
                ) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.r)) {
                        listOf("😎", "🔥", "👏", "😂", "😮", "👍", "দারুণ শট!", "শুভকামনা!", "ভালো খেলেছ").forEach { item ->
                            RText(
                                item,
                                16,
                                FontWeight.SemiBold,
                                C.Ink,
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(C.CalBg)
                                    .clickable { sendQuick(item) }
                                    .padding(horizontal = 12.r, vertical = 6.r),
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.r)) {
                        OutlinedTextField(chatInput, { chatInput = it.take(60) }, Modifier.weight(1f), singleLine = true, placeholder = { RText("ছোট মেসেজ লিখুন…", 14, FontWeight.Normal, C.Hint) })
                        SmallButton("পাঠান", TGreen, chatInput.isNotBlank()) { sendQuick(chatInput) }
                    }
                }
            }
            Spacer(Modifier.height(6.r))
        }
        }
    }

    if (leaving && result == null) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            containerColor = Color.White,
            title = { RText("খেলা ছেড়ে দেবেন?", 24, FontWeight.Bold, C.Ink) },
            text = { RText(if (counted) "এই ম্যাচ হার হিসেবে গোনা হবে।" else "এই ম্যাচ সেভ থাকবে না।", 18, FontWeight.Normal, C.StatLabel, maxLines = 2) },
            confirmButton = {
                TextButton(onClick = {
                    leaving = false
                    leave()
                }) { RText("ছেড়ে দিন", 19, FontWeight.SemiBold, C.Danger) }
            },
            dismissButton = { TextButton(onClick = { leaving = false }) { RText("খেলব", 19, FontWeight.SemiBold, TGreen) } },
        )
    }

    result?.let { end ->
        val won = end.winner == me || !counted
        if (won) VictoryConfettiOverlay()
        val title = when {
            end.winner == 0 -> "🤝 ড্র"
            !counted -> "🏆 খেলোয়াড় ${bnNum(end.winner)} জিতেছে"
            end.winner == me -> "🏆 আপনি জিতেছেন!"
            else -> "😔 আপনি হেরেছেন"
        }
        AlertDialog(
            onDismissRequest = { },
            containerColor = Color.White,
            title = { RText(title, 27, FontWeight.Bold, C.Ink) },
            text = {
                Column {
                    RText(end.reason, 18, FontWeight.Normal, C.StatLabel, maxLines = 3, lineHeight = 26)
                    reward?.let { w ->
                        Spacer(Modifier.height(14.r))
                        RText(
                            "⭐ +${bnNum(w.xp)}  🪙 +${bnNum(w.coins)}" + if (w.gems > 0) "  💎 +${bnNum(w.gems)}" else "",
                            21, FontWeight.Bold, TGreen,
                        )
                        if (w.featured) RText("🎉 আজকের খেলা: দ্বিগুণ কয়েন", 17, FontWeight.Medium, CoinInk, Modifier.padding(top = 8.r))
                        if (w.firstWin) RText("🌞 দিনের প্রথম জয়ের বোনাসসহ", 17, FontWeight.Medium, GemInk, Modifier.padding(top = 8.r))
                        if (w.levelUps > 0) RText("⭐ লেভেল ${bnNum(profile.data.level)} হয়েছে!", 20, FontWeight.Bold, CoinInk, Modifier.padding(top = 8.r))
                        if (w.xp == 0) RText("ম্যাচ খুব ছোট ছিল, তাই পুরস্কার নেই", 16, FontWeight.Normal, C.Hint, Modifier.padding(top = 8.r))
                    }
                    val lostWithEntry = counted && end.winner != me && end.winner != 0 && arenaEntry > 0
                    if (lostWithEntry && !refundClaimed && com.nirvor.app.games.net.AdminConfig.adsEnabled) {
                        val half = (arenaEntry / 2).coerceAtLeast(10)
                        Spacer(Modifier.height(14.r))
                        com.nirvor.app.ui.tools.RoundButton(
                            "🎬 অ্যাড দেখে ৫০% ফেরত (+🪙${bnNum(half)})",
                            Color(0xFFD97706),
                            Modifier.fillMaxWidth(),
                        ) {
                            com.nirvor.app.games.net.AdManager.showRewardedAd(
                                context = context,
                                rewardCoins = half,
                                onReward = { got ->
                                    refundClaimed = true
                                    profile.gift(0, got, 0)
                                    android.widget.Toast.makeText(context, "🎉 ৫০% (🪙 +${bnNum(got)}) কয়েন ফেরত পেয়েছেন!", android.widget.Toast.LENGTH_LONG).show()
                                },
                                onStatus = { msg ->
                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    } else if (refundClaimed) {
                        Spacer(Modifier.height(10.r))
                        RText("✅ ৫০% কয়েন ফেরত নেওয়া হয়েছে!", 15, FontWeight.Bold, TGreen)
                    }
                }
            },
            confirmButton = {
                if (session == null) TextButton(onClick = {
                    com.nirvor.app.games.net.AdManager.maybeShowMatchEndAd(context, skip = refundClaimed) { onAgain() }
                }) { RText("আবার খেলুন", 19, FontWeight.SemiBold, TGreen) }
                else TextButton(onClick = {
                    com.nirvor.app.games.net.AdManager.maybeShowMatchEndAd(context, skip = refundClaimed) { onExit() }
                }) { RText("ঠিক আছে", 19, FontWeight.SemiBold, TGreen) }
            },
            dismissButton = {
                if (session == null) TextButton(onClick = {
                    com.nirvor.app.games.net.AdManager.maybeShowMatchEndAd(context, skip = refundClaimed) { onExit() }
                }) { RText("বের হন", 19, FontWeight.Medium, C.Hint) }
            },
        )
    }
}

@Composable
private fun VictoryConfettiOverlay() {
    val t by rememberInfiniteTransition(label = "victory").animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "confetti",
    )
    val pieces = remember {
        val r = Random(99)
        val palette = listOf(Color(0xFFFDE047), Color(0xFF4ADE80), Color(0xFF38BDF8), Color(0xFFF43F5E), Color(0xFFA855F7))
        List(44) { Triple(r.nextFloat(), r.nextFloat(), palette[it % palette.size]) to (0.6f + r.nextFloat() * 0.9f) }
    }
    Canvas(Modifier.fillMaxSize()) {
        pieces.forEach { (base, speed) ->
            val x = base.first * size.width
            val y = ((base.second + t * speed) % 1f) * size.height
            drawRect(base.third, Offset(x, y), Size(14f, 22f))
        }
    }
}
