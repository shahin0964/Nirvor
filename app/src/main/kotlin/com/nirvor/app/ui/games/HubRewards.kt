package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.R
import com.nirvor.app.games.BoxKind
import com.nirvor.app.games.Economy
import com.nirvor.app.games.Events
import com.nirvor.app.games.Hub
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Prize
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.TGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private val SpinColors = listOf(0xFFFFC93C, 0xFF7C3AED, 0xFF22C55E, 0xFFF97316, 0xFF0EA5E9, 0xFFE11D48, 0xFF14B8A6, 0xFFB8860B).map { Color(it) }

/** Daily reward, lucky spin and lucky boxes. */
@Composable
internal fun RewardsTab(profile: GameProfile) {
    var shown by remember { mutableStateOf<List<Prize>?>(null) }
    DailyCard(profile)
    LuckySpin(profile) { shown = listOf(it) }
    LuckyBoxes(profile) { shown = it }
    MythicBoxProgress(profile)
    shown?.let { PrizeDialog(it) { shown = null } }
}

@Composable
internal fun DailyCard(profile: GameProfile) {
    val context = LocalContext.current
    val hub = profile.hub
    val ready = hub.dailyReady()
    val next = hub.dailyNumber()
    // which of the 7 days is today (or the next one)
    val todayIn = (next - 1) % 7
    GameCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RText("📅 দৈনিক পুরস্কার", 21, FontWeight.Bold, C.Ink, Modifier.weight(1f))
            if (hub.vip) RText("👑 VIP ×২", 16, FontWeight.SemiBold, CoinInk)
        }
        RText("প্রতিদিন নিন, ৭ দিনে বড় পুরস্কার। একদিন বাদ গেলে আবার দিন ১।", 15, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
        Spacer(Modifier.height(12.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.r)) {
            for (i in 0 until 7) {
                val (c, g) = Economy.daily(i + 1)
                val done = if (ready) i < todayIn else i <= ((hub.dailyStreak - 1).coerceAtLeast(0) % 7)
                val now = i == todayIn && ready
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.r))
                        .background(if (now) Color(0xFFFFF1CC) else if (done) TGreen.copy(alpha = 0.12f) else C.CalBg)
                        .border(if (now) 2.r else 0.r, if (now) Color(0xFFFFB020) else Color.Transparent, RoundedCornerShape(14.r))
                        .padding(vertical = 8.r),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RText("দিন ${bnNum(i + 1)}", 12, FontWeight.Medium, C.StatLabel)
                    RText(if (done) "✅" else if (g > 0) "💎" else "🪙", 20, FontWeight.Normal, C.Ink)
                    RText(if (g > 0) bnNum(g) else bnNum(c), 12, FontWeight.SemiBold, C.Ink)
                }
            }
        }
        Spacer(Modifier.height(12.r))
        SmallButton(if (ready) "🎁 আজকেরটা নিন" else "✔ কাল আবার আসুন", TGreen, ready) {
            hub.takeDaily()?.let { (c, g) ->
                Toast.makeText(context, "🪙 +${bnNum(c)}" + if (g > 0) "  💎 +${bnNum(g)}" else "", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

@Composable
internal fun LuckySpin(profile: GameProfile, onPrize: (Prize) -> Unit) {
    val context = LocalContext.current
    val hub = profile.hub
    val scope = rememberCoroutineScope()
    val turn = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    val n = Hub.SPIN.size
    val step = 360f / n
    GameCard {
        RText("🎡 লাকি স্পিন", 21, FontWeight.Bold, C.Ink)
        RText(if (hub.freeSpin()) "আজকের ফ্রি স্পিন বাকি আছে!" else "আবার ঘোরাতে 💎 ${bnNum(Hub.SPIN_GEMS)} · কাল আবার ফ্রি", 15, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(12.r))
        Box(Modifier.fillMaxWidth(0.86f).aspectRatio(1f).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                // 2.5D: the wheel's rim and shadow
                drawCircle(Color.Black.copy(alpha = 0.18f), r * 0.98f, c + Offset(0f, r * 0.06f))
                drawCircle(Color(0xFF5B2EBF), r, c)
                rotate(turn.value, c) {
                    for (i in 0 until n) {
                        drawArc(SpinColors[i % SpinColors.size], -90f + i * step, step, true, c - Offset(r * 0.9f, r * 0.9f), Size(r * 1.8f, r * 1.8f))
                        drawArc(Color.White.copy(alpha = 0.18f), -90f + i * step, step * 0.5f, true, c - Offset(r * 0.9f, r * 0.9f), Size(r * 1.8f, r * 1.8f))
                    }
                    for (i in 0 until n) {
                        val a = Math.toRadians((-90f + (i + 0.5f) * step).toDouble())
                        val at = c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.62f)
                        val prize = Hub.SPIN[i].first
                        val e = measurer.measure(prize.emoji, TextStyle(fontSize = (r * 0.13f).toSp()))
                        drawText(e, topLeft = at - Offset(e.size.width / 2f, e.size.height * 0.85f))
                        val t = measurer.measure(prize.label, TextStyle(fontSize = (r * 0.065f).toSp(), color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
                        drawText(t, topLeft = at + Offset(-t.size.width / 2f, e.size.height * 0.2f))
                    }
                }
                // rim lights
                for (i in 0 until n * 2) {
                    val a = Math.toRadians(i * 180.0 / n)
                    drawCircle(if (i % 2 == 0) Color(0xFFFFE27A) else Color.White, r * 0.025f, c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.95f))
                }
                drawCircle(Color.White, r * 0.15f, c)
                drawCircle(Color(0xFF5B2EBF), r * 0.15f, c, style = Stroke(r * 0.03f))
                // the pointer at the top
                val p = Path().apply {
                    moveTo(c.x - r * 0.08f, c.y - r * 1.0f)
                    lineTo(c.x + r * 0.08f, c.y - r * 1.0f)
                    lineTo(c.x, c.y - r * 0.8f)
                    close()
                }
                drawPath(p, Color(0xFFE11D48))
            }
            RText("🎯", 26, FontWeight.Normal, C.Ink)
        }
        Spacer(Modifier.height(12.r))
        val free = hub.freeSpin()
        SmallButton(
            if (spinning) "ঘুরছে…" else if (free) "🎡 ফ্রি স্পিন" else "🎡 স্পিন (💎 ${bnNum(Hub.SPIN_GEMS)})",
            Color(0xFF5B2EBF),
            !spinning && (free || hub.gems >= Hub.SPIN_GEMS),
        ) {
            val i = hub.spin()
            if (i < 0) {
                Toast.makeText(context, "জেম কম আছে", Toast.LENGTH_SHORT).show()
                return@SmallButton
            }
            spinning = true
            scope.launch {
                val center = (i + 0.5f) * step
                val base = turn.value
                val inTurn = ((-center - base) % 360f + 360f) % 360f
                turn.animateTo(base + 360f * 6 + inTurn, tween(3600, easing = FastOutSlowInEasing))
                spinning = false
                onPrize(Hub.SPIN[i].first)
            }
        }
    }
}

@Composable
internal fun LuckyBoxes(profile: GameProfile, onOpen: (List<Prize>) -> Unit) {
    val context = LocalContext.current
    val hub = profile.hub
    var wait by remember { mutableLongStateOf(hub.freeBoxIn()) }
    LaunchedEffect(hub.boxAt) {
        while (true) {
            wait = hub.freeBoxIn()
            delay(1000)
        }
    }
    GameCard {
        RText("📦 লাকি বক্স", 21, FontWeight.Bold, C.Ink)
        RText("কয়েন, জেম, XP, পাওয়ার, এই খেলার স্টোরের জিনিস, এমনকি VIP!", 15, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(12.r))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.r)).background(Brush.horizontalGradient(listOf(Color(0xFFFFF1CC), Color(0xFFFFE0A3)))).padding(14.r),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RText("🎁", 34, FontWeight.Normal, C.Ink, if (wait == 0L) Modifier.bob(6f) else Modifier)
            Spacer(Modifier.width(12.r))
            Column(Modifier.weight(1f)) {
                RText("ফ্রি বক্স (প্রতি ৬ ঘণ্টা)", 18, FontWeight.SemiBold, C.Ink)
                RText(if (wait == 0L) "এখন খোলা যাবে!" else "বাকি ${clock(wait)}", 15, FontWeight.Medium, CoinInk)
            }
            SmallButton("খুলুন", TGreen, wait == 0L) { hub.open(BoxKind.Bronze, free = true)?.let(onOpen) }
        }
        Spacer(Modifier.height(10.r))
        val pulseAnim = rememberInfiniteTransition(label = "lucky_box_pulse")
        val pulse by pulseAnim.animateFloat(
            initialValue = 1f,
            targetValue = 1.045f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "lucky_scale",
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            BoxKind.entries.forEachIndexed { idx, kind ->
                val imgRes = when (kind) {
                    BoxKind.Bronze -> R.drawable.lucky_box_bronze
                    BoxKind.Silver -> R.drawable.lucky_box_silver
                    BoxKind.Gold -> R.drawable.lucky_box_gold
                }
                val boxScale = if (idx == 1) 2.045f - pulse else pulse
                val can = if (kind.gems) hub.gems >= kind.price else hub.coins >= kind.price
                Box(
                    Modifier
                        .weight(1f)
                        .height(178.r)
                        .clip(RoundedCornerShape(18.r))
                        .shine(if (kind == BoxKind.Gold) 0.55f else 0.35f)
                        .then(if (kind.gems) Modifier.glowBorder(if (kind == BoxKind.Gold) GoldGlow else Rainbow, 18.r) else Modifier)
                        .clickable {
                            hub.open(kind, free = false)?.let(onOpen) ?: Toast.makeText(context, "যথেষ্ট নেই", Toast.LENGTH_SHORT).show()
                        },
                ) {
                    Image(
                        painter = painterResource(imgRes),
                        contentDescription = kind.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .bob(if (kind == BoxKind.Gold) 4f else 2.5f)
                            .graphicsLayer(scaleX = boxScale, scaleY = boxScale),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                            .padding(top = 18.r, bottom = 8.r, start = 6.r, end = 6.r),
                    ) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            RText(kind.title, 13, FontWeight.Bold, Color.White)
                            RText("${bnNum(kind.rolls)}টা পুরস্কার", 11, FontWeight.Medium, Color.White.copy(alpha = 0.88f))
                            Spacer(Modifier.height(5.r))
                            SmallButton((if (kind.gems) "💎" else "🪙") + bnNum(kind.price), if (kind.gems) GemInk else CoinInk, can) {
                                hub.open(kind, free = false)?.let(onOpen) ?: Toast.makeText(context, "যথেষ্ট নেই", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun clock(ms: Long): String {
    val s = ms / 1000
    return "${bnNum((s / 3600).toInt())}:${bnNum(((s / 60) % 60).toInt()).padStart(2, '০')}:${bnNum((s % 60).toInt()).padStart(2, '০')}"
}

@Composable
internal fun MythicBoxProgress(profile: GameProfile) {
    val context = LocalContext.current
    val game = profile.game
    val d = profile.data
    val mythics = remember(game, d.owned) {
        com.nirvor.app.games.Stores.of(game).filter { it.boxOnly && !profile.owns(it) }
    }
    if (mythics.isEmpty()) return
    var preview by remember { mutableStateOf<com.nirvor.app.games.StoreItem?>(null) }
    GameCard {
        RText("🧩 মিথিক সংগ্রহ (লাকি বক্স)", 20, FontWeight.Bold, C.Ink)
        RText("বক্স খুলে পয়েন্ট জমান। চাপলে বড় করে প্রিভিউ দেখতে পারবেন!", 14, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
        Spacer(Modifier.height(10.r))
        mythics.forEach { item ->
            val have = profile.shardCount(item.id)
            val ready = have >= item.shardsNeed
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.r)
                    .clip(RoundedCornerShape(14.r))
                    .background(if (ready) Color(0xFFFFFBEB) else C.CalBg)
                    .border(1.r, if (ready) Color(0xFFF59E0B) else Color.Transparent, RoundedCornerShape(14.r))
                    .clickable { preview = item }
                    .padding(10.r),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(46.r).clip(RoundedCornerShape(10.r)).background(Color(0xFF1E1B4B)),
                    contentAlignment = Alignment.Center,
                ) { SkinPreview(item, game, Modifier.size(46.r)) }
                Spacer(Modifier.width(10.r))
                Column(Modifier.weight(1f)) {
                    RText(item.name, 16, FontWeight.Bold, C.Ink)
                    RText("🧩 ${bnNum(have)} / ${bnNum(item.shardsNeed)} পয়েন্ট · 👁️ প্রিভিউ", 13, FontWeight.SemiBold, if (ready) Color(0xFFB45309) else C.StatLabelBn)
                }
                if (ready) {
                    SmallButton("✨ ক্লেইম", Color(0xFFD97706), true) {
                        if (profile.claimShard(item)) {
                            Toast.makeText(context, "🎉 ${item.name} ইনভেন্টরিতে যোগ হয়েছে!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }
    preview?.let { item ->
        AlertDialog(
            onDismissRequest = { preview = null },
            containerColor = Color(0xFF1B1430),
            title = { RText(item.name, 24, FontWeight.Bold, Color.White) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(240.r)
                            .clip(RoundedCornerShape(22.r))
                            .background(Brush.verticalGradient(listOf(Color(item.rarity.a).copy(alpha = 0.55f), Color(item.rarity.b)))),
                        contentAlignment = Alignment.Center,
                    ) { SkinPreview(item, game, Modifier.fillMaxWidth().height(240.r)) }
                    Spacer(Modifier.height(10.r))
                    RText(
                        "📦 শুধু লাকি বক্স · 🧩 ${bnNum(profile.shardCount(item.id))} / ${bnNum(item.shardsNeed)} পয়েন্ট",
                        15,
                        FontWeight.Bold,
                        Color(0xFFFDE047),
                        align = TextAlign.Center,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { preview = null }) { RText("বন্ধ", 18, FontWeight.Bold, Color.White) }
            },
        )
    }
}

@Composable
internal fun PrizeDialog(prizes: List<Prize>, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = Color.White,
        title = { RText("🎉 আপনি পেয়েছেন!", 26, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                prizes.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.r)).background(Color(0xFFFFF7E0)).shine(0.5f).glowBorder(GoldGlow, 16.r).padding(12.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RText(p.emoji, 34, FontWeight.Normal, C.Ink, Modifier.bob(6f))
                        Spacer(Modifier.width(12.r))
                        RText(p.label, 20, FontWeight.SemiBold, C.Ink, maxLines = 2)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { RText("দারুণ!", 19, FontWeight.SemiBold, TGreen) } },
    )
}

// ---------------------------------------------------------------- weekly event pass

/** This week's event: points from every match, a free row and a premium row of rewards. */
@Composable
internal fun EventPass(profile: GameProfile, day: Long) {
    val context = LocalContext.current
    val hub = profile.hub
    var shown by remember { mutableStateOf<Prize?>(null) }
    var buying by remember { mutableIntStateOf(0) }
    val game = profile.game
    val left = (Events.weekEnd(day) - day + 1).toInt()
    val tiers = Hub.TIERS
    val next = tiers.firstOrNull { it.points > hub.passPoints }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.r)).background(Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFF7C3AED)))).shine(0.22f, 3400).padding(20.r)) {
        RText("🎉 ${game.emoji} ${game.title}: এই সপ্তাহের ইভেন্ট", 16, FontWeight.Medium, Color.White.copy(alpha = 0.85f))
        RText(Events.gameEventName(game, day), 28, FontWeight.Bold, Color.White)
        Spacer(Modifier.height(4.r))
        RText("শুধু এই খেলার ম্যাচে পয়েন্ট · বাকি ${bnNum(left)} দিন", 16, FontWeight.Medium, Color.White.copy(alpha = 0.9f), maxLines = 2)
        Spacer(Modifier.height(12.r))
        Row(Modifier.fillMaxWidth()) {
            RText("🏅 ${bnNum(hub.passPoints)} পয়েন্ট", 18, FontWeight.Bold, Color.White, Modifier.weight(1f))
            RText(if (next != null) "পরের ধাপ ${bnNum(next.points)}" else "সব ধাপ শেষ!", 15, FontWeight.Medium, Color.White.copy(alpha = 0.85f))
        }
        Spacer(Modifier.height(8.r))
        Box(Modifier.fillMaxWidth().height(12.r).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.25f))) {
            Box(Modifier.fillMaxWidth((hub.passPoints.toFloat() / tiers.last().points).coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Color(0xFFFFD54A)))
        }
        Spacer(Modifier.height(10.r))
        RText("জয় ৩০ · ড্র ১৮ · হার ১০ পয়েন্ট (বট বা অনলাইন)। প্রতি শনিবার নতুন ইভেন্ট ও নতুন পুরস্কার।", 14, FontWeight.Normal, Color.White.copy(alpha = 0.85f), maxLines = 2)
        Spacer(Modifier.height(12.r))
        if (hub.passPremium) GlassPill("👑 প্রিমিয়াম পাস চালু")
        else SmallButton("👑 প্রিমিয়াম পাস · 💎 ${bnNum(Hub.PASS_GEMS)}", Color(0xFF2A1466)) { buying = 1 }
    }
    GameCard {
        Row {
            RText("ধাপ", 15, FontWeight.SemiBold, C.Hint, Modifier.width(70.r))
            RText("ফ্রি", 15, FontWeight.SemiBold, C.Hint, Modifier.weight(1f))
            RText("👑 প্রিমিয়াম", 15, FontWeight.SemiBold, GemInk, Modifier.weight(1f))
        }
        tiers.forEachIndexed { i, t ->
            Spacer(Modifier.height(8.r))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(70.r)) {
                    RText(if (hub.passPoints >= t.points) "✅" else "🔒", 18, FontWeight.Normal, C.Ink)
                    RText(bnNum(t.points), 14, FontWeight.Bold, C.StatLabel)
                }
                PassCell(t.free, hub.tierTaken(i, false), hub.tierReady(i, false), false, Modifier.weight(1f)) { shown = hub.takeTier(i, false) }
                Spacer(Modifier.width(8.r))
                PassCell(t.premium, hub.tierTaken(i, true), hub.tierReady(i, true), !hub.passPremium, Modifier.weight(1f)) { shown = hub.takeTier(i, true) }
            }
        }
    }
    shown?.let { PrizeDialog(listOf(it)) { shown = null } }
    if (buying == 1) {
        AlertDialog(
            onDismissRequest = { buying = 0 },
            containerColor = Color.White,
            title = { RText("👑 প্রিমিয়াম পাস", 24, FontWeight.Bold, C.Ink) },
            text = { RText("এই সপ্তাহের সব প্রিমিয়াম পুরস্কার (VIP, লেজেন্ডারি স্টোর জিনিস, ৪০ জেম…) খুলে যাবে। দাম 💎 ${bnNum(Hub.PASS_GEMS)}।", 18, FontWeight.Normal, C.StatLabel, maxLines = 5, lineHeight = 27) },
            confirmButton = {
                TextButton(onClick = {
                    buying = 0
                    if (!hub.buyPremiumPass()) Toast.makeText(context, "জেম কম আছে", Toast.LENGTH_SHORT).show()
                }) { RText("কিনুন", 19, FontWeight.SemiBold, TGreen) }
            },
            dismissButton = { TextButton(onClick = { buying = 0 }) { RText("না", 19, FontWeight.Medium, C.Hint) } },
        )
    }
}

@Composable
private fun PassCell(p: Prize, taken: Boolean, ready: Boolean, locked: Boolean, modifier: Modifier, onTake: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(14.r))
            .background(if (ready) Color(0xFFFFF1CC) else C.CalBg)
            .padding(horizontal = 10.r, vertical = 8.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RText(p.emoji, 22, FontWeight.Normal, C.Ink)
        Spacer(Modifier.width(6.r))
        RText(p.label, 13, FontWeight.Medium, C.Ink, Modifier.weight(1f), maxLines = 2)
        when {
            taken -> RText("✔", 18, FontWeight.Bold, TGreen)
            locked -> RText("🔒", 16, FontWeight.Normal, C.Hint)
            ready -> RText("নিন", 15, FontWeight.Bold, Color.White, Modifier.clip(RoundedCornerShape(50)).background(TGreen).clickable(onClick = onTake).padding(horizontal = 10.r, vertical = 5.r))
        }
    }
}
