package com.nirvor.app.ui.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.GameSound
import com.nirvor.app.games.Slot
import com.nirvor.app.games.Stores
import com.nirvor.app.games.carrom.Carrom
import com.nirvor.app.games.carrom.Physics
import com.nirvor.app.games.carrom.Run
import com.nirvor.app.games.carrom.Shot
import com.nirvor.app.games.carrom.Sound
import com.nirvor.app.games.carrom.Table
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.RoundButton
import com.nirvor.app.ui.tools.TGreen
import com.nirvor.app.ui.tools.ToolScaffold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

private const val R_BULL = 34.0
private const val R_MID = 60.0
private const val R_OUTER = 88.0

/**
 * Real Carrom-board Lucky Shot: 1 shot, 1 chance per day.
 * Knock the red target coin so it stops inside the bullseye rings on the Carrom board.
 */
@Composable
internal fun CarromLuckyShotScreen(profile: GameProfile, onBack: () -> Unit) {
    val hub = profile.hub
    val readyAtOpen = remember { hub.luckyShotReady() }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val sound = rememberSound(profile)

    // Target bullseye & initial red coin coordinates (in 740x740 Carrom board space)
    val setup = remember {
        val r = Random(System.currentTimeMillis())
        val tx = r.nextInt(210, 530).toDouble()
        val ty = r.nextInt(165, 275).toDouble()
        val cx = r.nextInt(230, 510).toDouble()
        val cy = r.nextInt(345, 445).toDouble()
        val t = Table(DoubleArray(20), DoubleArray(20), BooleanArray(20)).apply {
            x[Carrom.QUEEN] = cx
            y[Carrom.QUEEN] = cy
            on[Carrom.QUEEN] = true
        }
        Triple(t, tx, ty)
    }
    var table by remember { mutableStateOf(setup.first) }
    val targetX = setup.second
    val targetY = setup.third

    var strikerX by remember { mutableFloatStateOf((Carrom.SIZE / 2).toFloat()) }
    var pull by remember { mutableStateOf<Offset?>(null) }
    var run by remember { mutableStateOf<Run?>(null) }
    var frame by remember { mutableFloatStateOf(0f) }
    var shotUsed by remember { mutableStateOf(!readyAtOpen) }
    var busy by remember { mutableStateOf(false) }
    var resultTitle by remember { mutableStateOf("") }
    var resultSub by remember { mutableStateOf("") }

    val canShoot = !shotUsed && !busy
    val fits = table.free(strikerX.toDouble(), Carrom.baseY(1), Carrom.STRIKER)
    val strikerStats = profile.equippedStats(Slot.Striker)

    fun shoot() {
        val aim = aimOf(pull, strikerStats.force)
        pull = null
        if (!canShoot || aim == null || !fits) return
        shotUsed = true
        hub.useLuckyShot()
        busy = true
        val shot = Shot.of(strikerX.toDouble(), aim.first, aim.second, aim.third)
        scope.launch {
            val r = withContext(Dispatchers.Default) { Physics.run(table, 1, shot, true) }
            frame = 0f
            run = r
            sound.play(GameSound.S.Slide, 0.6f)
            var next = 0
            val start = withFrameNanos { it }
            val stop = (r.frames.size - 1) + 4
            while (frame < stop) {
                frame = withFrameNanos { (it - start) / 1e9f * 60f }
                while (next < r.sounds.size && r.sounds[next].frame <= frame) {
                    val h = r.sounds[next++]
                    sound.play(
                        when (h.sound) {
                            Sound.Hit -> GameSound.S.Hit
                            Sound.Wall -> GameSound.S.Wall
                            Sound.Pocket -> GameSound.S.Pocket
                        },
                        h.power,
                    )
                    if (h.sound == Sound.Pocket) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
            table = r.end
            run = null
            busy = false

            if (r.foul || !r.end.on[Carrom.QUEEN]) {
                sound.play(GameSound.S.Lose)
                resultTitle = "😢 মিস হয়েছে!"
                resultSub = if (r.foul) "স্ট্রাইকার পকেটে পড়েছে। আজকের সুযোগ শেষ, কাল আবার চেষ্টা করুন।" else "গুটি পকেটে পড়ে গেছে (বৃত্তের ভেতরে থামাতে হতো)।"
            } else {
                val dist = hypot(r.end.x[Carrom.QUEEN] - targetX, r.end.y[Carrom.QUEEN] - targetY)
                when {
                    dist <= R_BULL -> {
                        sound.play(GameSound.S.Win)
                        profile.gift(50, 0, 10)
                        val mythic = Stores.of(profile.game).filter { it.boxOnly && !profile.owns(it) }.randomOrNull()
                        val extra = if (mythic != null) {
                            val total = profile.addShard(mythic.id, 1)
                            " + 🧩 ${mythic.name} +১ পয়েন্ট ($total/${mythic.shardsNeed})"
                        } else ""
                        resultTitle = "🎯 বুলস-আই!"
                        resultSub = "দারুণ শট! +১০ 💎 জেম ও +৫০ XP$extra"
                    }
                    dist <= R_MID -> {
                        sound.play(GameSound.S.Win)
                        profile.gift(30, 300, 0)
                        resultTitle = "🔥 অসাধারণ শট!"
                        resultSub = "মাঝের বৃত্তে থেমেছে! +৩০০ 🪙 কয়েন ও +৩০ XP"
                    }
                    dist <= R_OUTER -> {
                        sound.play(GameSound.S.Win)
                        profile.gift(15, 150, 0)
                        resultTitle = "👍 ভালো শট!"
                        resultSub = "বাইরের বৃত্তে থেমেছে! +১৫০ 🪙 কয়েন ও +১৫ XP"
                    }
                    else -> {
                        sound.play(GameSound.S.Lose)
                        resultTitle = "😢 মিস!"
                        resultSub = "গুটি বৃত্তের বাইরে থেমেছে। আজকের ১টা সুযোগ শেষ, কাল আবার খেলুন।"
                    }
                }
            }
        }
    }

    ToolScaffold("🎯 লাকি শট", "দিনে ১টা শট · ১টাই সুযোগ!", onBack) {
        if (!readyAtOpen && resultTitle.isEmpty() && !busy) {
            GameCard {
                RText("⏳ আজকের লাকি শট শেষ!", 22, FontWeight.Bold, C.Ink)
                Spacer(Modifier.height(6.r))
                RText("প্রতিদিন একবারই ১টি শট খেলার সুযোগ থাকে। কাল আবার এসে খেলুন!", 16, FontWeight.Normal, C.StatLabelBn, maxLines = 3)
                Spacer(Modifier.height(14.r))
                RoundButton("ফিরে যান", Color(profile.game.colorB), Modifier.fillMaxWidth(), onClick = onBack)
            }
            return@ToolScaffold
        }

        // Reward Legend
        GameCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                RText("🟢 কেন্দ্র: 💎১০ + 🧩১", 14, FontWeight.Bold, Color(0xFF15803D))
                RText("🟡 মাঝ: 🪙৩০০", 14, FontWeight.Bold, Color(0xFFB45309))
                RText("🔴 বাইরে: 🪙১৫০", 14, FontWeight.Bold, Color(0xFFB91C1C))
            }
        }

        // Real Carrom Board with Bullseye Target
        val board = (profile.equipped(Slot.Board)?.colors ?: listOf(0xFFF0D2A0, 0xFF5B3216, 0xFF3A2413)).map { Color(it) }
        val coins = (profile.equipped(Slot.Piece)?.colors ?: listOf(0xFFF3E3C3, 0xFF2B2622)).map { Color(it) }
        val strike = (profile.equipped(Slot.Striker)?.colors ?: listOf(0xFFFFF7E6, 0xFFC0392B)).map { Color(it) }
        val strikerStyle = profile.equipped(Slot.Striker)?.style ?: "classic"
        val tilt = profile.player.tilt
        val lift = if (tilt) 0.24f else 0f
        val canState by rememberUpdatedState(canShoot)
        val shootState by rememberUpdatedState(::shoot)

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.r))
                .background(Color(0xFF2B0E07))
                .padding(10.r),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(340.r)
                        .tableTilt(tilt)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { if (canState) pull = Offset.Zero },
                                onDragEnd = { shootState() },
                                onDragCancel = { pull = null },
                            ) { change, drag ->
                                change.consume()
                                val g = CarromGeo(Size(size.width.toFloat(), size.height.toFloat()), false)
                                pull?.let { pull = it + drag / g.k }
                            }
                        },
                ) {
                    val g = CarromGeo(size, false)
                    drawBoard(g, board, Color(0xFFF59E0B))
                    // Draw Bullseye Target Zones on board
                    val tc = g.at(targetX, targetY)
                    drawCircle(Color(0xFFEF4444).copy(alpha = 0.28f), R_OUTER.toFloat() * g.k, tc)
                    drawCircle(Color(0xFFEF4444), R_OUTER.toFloat() * g.k, tc, style = Stroke(2.5f * g.k))
                    drawCircle(Color(0xFFF59E0B).copy(alpha = 0.35f), R_MID.toFloat() * g.k, tc)
                    drawCircle(Color(0xFFF59E0B), R_MID.toFloat() * g.k, tc, style = Stroke(2.5f * g.k))
                    drawCircle(Color(0xFF22C55E).copy(alpha = 0.50f), R_BULL.toFloat() * g.k, tc)
                    drawCircle(Color(0xFF16A34A), R_BULL.toFloat() * g.k, tc, style = Stroke(2.8f * g.k))

                    val curRun = run
                    if (curRun == null) {
                        if (table.on[Carrom.QUEEN]) coin(g, g.at(table.x[Carrom.QUEEN], table.y[Carrom.QUEEN]), Carrom.QUEEN, coins, 1f, lift)
                        if (canShoot) {
                            val at = g.at(strikerX.toDouble(), Carrom.baseY(1))
                            aimOf(pull, strikerStats.force)?.takeIf { fits }?.let { (dx, dy, speed) ->
                                val x = strikerX.toDouble()
                                val y = Carrom.baseY(1)
                                val r = Carrom.STRIKER
                                var best = 2000.0
                                if (dx > 0) best = min(best, (Carrom.SIZE - r - x) / dx) else if (dx < 0) best = min(best, (r - x) / dx)
                                if (dy > 0) best = min(best, (Carrom.SIZE - r - y) / dy) else if (dy < 0) best = min(best, (r - y) / dy)
                                val cx = table.x[Carrom.QUEEN] - x
                                val cy = table.y[Carrom.QUEEN] - y
                                val along = cx * dx + cy * dy
                                var hit = false
                                if (along > 0) {
                                    val off2 = cx * cx + cy * cy - along * along
                                    val rr = r + Carrom.COIN
                                    if (off2 < rr * rr) {
                                        val d = along - sqrt(rr * rr - off2)
                                        if (d < best) { best = d; hit = true }
                                    }
                                }
                                val from = g.at(x, y)
                                val to = g.at(x + dx * best, y + dy * best)
                                val pwr = ((speed - 160) / (Carrom.MAX_SPEED - 160)).toFloat().coerceIn(0f, 1f)
                                val col = lerp(Color(0xFF22C55E), Color(0xFFEF4444), pwr)
                                drawLine(col, from, to, 4 * g.k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(16 * g.k, 9 * g.k)))
                                drawCircle(Color.White.copy(alpha = 0.85f), r.toFloat() * g.k, to, style = Stroke(2.5f * g.k))
                                if (hit) {
                                    val nx = table.x[Carrom.QUEEN] - (x + dx * best)
                                    val ny = table.y[Carrom.QUEEN] - (y + dy * best)
                                    val n = hypot(nx, ny).coerceAtLeast(1.0)
                                    val aimLen = 55.0 * (0.45 + strikerStats.aim.coerceIn(1, 10) * 0.14)
                                    drawLine(Color.White, g.at(table.x[Carrom.QUEEN], table.y[Carrom.QUEEN]), g.at(table.x[Carrom.QUEEN] + nx / n * aimLen, table.y[Carrom.QUEEN] + ny / n * aimLen), 3.5f * g.k)
                                }
                                val back = g.at(x - dx * (30 + 70 * pwr), y - dy * (30 + 70 * pwr))
                                drawLine(col.copy(alpha = 0.8f), from, back, 9 * g.k)
                                drawCircle(col, 9 * g.k, back)
                            }
                            striker(g, at, strike, if (fits) 1f else 0.5f, lift, strikerStyle)
                        }
                    } else {
                        val f = frame
                        val a = curRun.frames[f.toInt().coerceIn(0, curRun.frames.size - 1)]
                        val b = curRun.frames[(f.toInt() + 1).coerceIn(0, curRun.frames.size - 1)]
                        val t = f - f.toInt()
                        for (i in intArrayOf(Carrom.QUEEN, Carrom.STRIKER_AT)) {
                            val x = a[i * 2]
                            if (x.isNaN()) continue
                            val y = a[i * 2 + 1]
                            val nx = if (b[i * 2].isNaN()) x else x + (b[i * 2] - x) * t
                            val ny = if (b[i * 2].isNaN()) y else y + (b[i * 2 + 1] - y) * t
                            if (i == Carrom.STRIKER_AT) striker(g, g.at(nx, ny), strike, 1f, lift, strikerStyle, f * 9f)
                            else coin(g, g.at(nx, ny), i, coins, 1f, lift)
                        }
                    }
                }

                Spacer(Modifier.height(6.r))
                CarromStrikerSlider(
                    profile = profile,
                    value = strikerX.coerceIn(Carrom.BASE_MIN.toFloat(), Carrom.BASE_MAX.toFloat()),
                    enabled = canShoot,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.r),
                ) { v -> if (canShoot) strikerX = v }
            }
        }

        RText(
            if (canShoot) "স্ট্রাইকার বসিয়ে লাল গুটিকে মেরে সবুজ/হলুদ/লাল বৃত্তে থামান (১টাই সুযোগ!)" else "শট সম্পন্ন হয়েছে",
            15,
            FontWeight.Medium,
            C.StatLabelBn,
            maxLines = 2,
            align = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (resultTitle.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { resultTitle = ""; onBack() },
            containerColor = C.Sheet,
            title = { RText(resultTitle, 23, FontWeight.Bold, C.Ink) },
            text = { RText(resultSub, 17, FontWeight.Medium, C.StatLabelBn, maxLines = 4) },
            confirmButton = {
                TextButton(onClick = { resultTitle = ""; onBack() }) {
                    RText("ঠিক আছে", 18, FontWeight.Bold, TGreen)
                }
            },
        )
    }
}
