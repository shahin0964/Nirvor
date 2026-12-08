package com.nirvor.app.ui.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.nirvor.app.games.Counter
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.GameSound
import com.nirvor.app.games.MatchEnd
import com.nirvor.app.games.Slot
import com.nirvor.app.games.carrom.Carrom
import com.nirvor.app.games.carrom.CarromBot
import com.nirvor.app.games.carrom.CarromEvents
import com.nirvor.app.games.carrom.CarromMode
import com.nirvor.app.games.carrom.CarromState
import com.nirvor.app.games.carrom.Physics
import com.nirvor.app.games.carrom.PrimePass
import com.nirvor.app.games.carrom.Run
import com.nirvor.app.games.carrom.Shot
import com.nirvor.app.games.carrom.Sound
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.r
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A coin falling into a pocket: which, where, and at which frame. */
private class Drop(val disc: Int, val x: Float, val y: Float, val frame: Int)

private class CarromMatch(mode: CarromMode) {
    var state by mutableStateOf(CarromState.initial(mode = mode))
    var striker by mutableFloatStateOf((Carrom.SIZE / 2).toFloat())

    /** The pull, in board units (from where the finger went down). */
    var pull by mutableStateOf<Offset?>(null)
    var run by mutableStateOf<Run?>(null)
    var frame by mutableFloatStateOf(0f)
    var drops = listOf<Drop>()
    var busy by mutableStateOf(false)
    var result by mutableStateOf<MatchEnd?>(null)
    var longAim by mutableStateOf(false)
}

private const val FULL_PULL = 250f

/** Pull → velocity direction and speed; null when too short. */
internal fun aimOf(pull: Offset?, forceStat: Int = 5): Triple<Double, Double, Double>? {
    val p = pull ?: return null
    val len = hypot(p.x, p.y)
    if (len < 14f) return null
    val power = (len / FULL_PULL).coerceAtMost(1f).toDouble()
    val maxSpd = Carrom.MAX_SPEED * (0.52 + forceStat.coerceIn(1, 10) * 0.048)
    return Triple(-p.x / len.toDouble(), -p.y / len.toDouble(), 160 + power * (maxSpd - 160))
}

@Composable
fun CarromScreen(
    profile: GameProfile,
    name: String,
    rival: Rival,
    mode: CarromMode = CarromMode.Classic,
    arenaId: String? = null,
    arenaEntry: Int = 0,
    arenaPrize: Int = 0,
    onResult: ((Boolean) -> Unit)? = null,
    onExit: () -> Unit,
) {
    var round by remember { mutableIntStateOf(0) }
    val match = remember(round, mode) { CarromMatch(mode) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val sound = rememberSound(profile)
    val events = remember { CarromEvents.of(context) }
    val primePass = remember { PrimePass.of(context) }
    val bot = remember { CarromBot() }
    val me = rival.me
    val s = match.state
    val myTurn = match.result == null && !match.busy && rival.mine(s.turn)
    var hadFoul by remember(round) { mutableStateOf(false) }

    /** Plays the shot on screen, then applies the rules. */
    suspend fun shoot(m: CarromMatch, shot: Shot) {
        m.busy = true
        m.pull = null
        val before = m.state
        val run = withContext(Dispatchers.Default) { Physics.run(before.table, before.turn, shot, true) }
        m.drops = (0 until 20).mapNotNull { d ->
            val f = run.frames.indexOfFirst { it[d * 2].isNaN() }
            if (f > 0) Drop(d, run.frames[f - 1][d * 2], run.frames[f - 1][d * 2 + 1], f) else null
        }
        m.frame = 0f
        m.run = run
        sound.play(GameSound.S.Slide, 0.6f)
        var next = 0
        val start = withFrameNanos { it }
        val last = run.frames.size - 1
        val tail = if ((profile.equipped(Slot.Pocket)?.style ?: "none") != "none") POCKET_FX.toInt() else 14
        val stop = last + if (m.drops.any { it.frame > last - tail }) tail else 2
        while (m.frame < stop) {
            m.frame = withFrameNanos { (it - start) / 1e9f * 60f }
            while (next < run.sounds.size && run.sounds[next].frame <= m.frame) {
                val h = run.sounds[next++]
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
        m.striker = (Carrom.SIZE / 2).toFloat()
        m.state = before.after(run)
        m.run = null
        m.busy = false
        if (before.turn == me && rival !is Rival.Local) {
            if (run.foul) hadFoul = true
            val whites = run.pocketed.count { Carrom.owner(it) == 1 }
            val blacks = run.pocketed.count { Carrom.owner(it) == 2 }
            val queen = Carrom.QUEEN in run.pocketed
            val spd = hypot(shot.vx.toDouble(), shot.vy.toDouble())
            events.recordShot(run.pocketed.size, whites, blacks, queen, run.foul, spd >= Carrom.MAX_SPEED * 0.72, primePass)
        }
        if (m.result == null) {
            m.result = m.state.end
            m.result?.let { end ->
                if (rival !is Rival.Local) {
                    val won = end.winner == me
                    events.recordMatch(won, hadFoul, m.state.cover == me, mode, primePass, arenaId)
                    com.nirvor.app.games.net.AdminConfig.recordFlashMatch(context)
                    primePass.addSeasonPoints(if (won) 35 else 15)
                }
            }
        }
    }

    // keyed by the number of shots: the same player may shoot several times
    LaunchedEffect(match, s.shots, match.result == null) {
        if (rival.mine(s.turn) || match.result != null) return@LaunchedEffect
        when (rival) {
            is Rival.Bot -> {
                match.busy = true
                val shot = withContext(Dispatchers.Default) { bot.choose(s, rival.level) }
                // the striker slides to its place, as a person would do it
                val from = match.striker
                for (i in 1..18) {
                    withFrameNanos { }
                    match.striker = from + (shot.x.toFloat() - from) * i / 18f
                }
                delay(450)
                shoot(match, shot)
            }
            is Rival.Online -> {
                val shot = Shot.decode(rival.session.moves.receive())
                if (shot == null || !s.table.free(shot.x, Carrom.baseY(s.turn), Carrom.STRIKER)) match.result = MatchEnd(me, "বিপক্ষের চাল ঠিক নেই")
                else {
                    match.striker = shot.x.toFloat()
                    match.busy = true
                    delay(500)
                    shoot(match, shot)
                }
            }
            Rival.Local -> Unit
        }
    }

    val fits = s.table.free(match.striker.toDouble(), Carrom.baseY(s.turn), Carrom.STRIKER)
    val strikerStats = profile.equippedStats(Slot.Striker)

    fun release() {
        val aim = aimOf(match.pull, strikerStats.force)
        match.pull = null
        if (!myTurn || aim == null || !fits) return
        val shot = Shot.of(match.striker.toDouble(), aim.first, aim.second, aim.third)
        val m = match
        m.busy = true
        scope.launch {
            if (rival is Rival.Online) launch {
                if (!rival.session.send(shot.encode()) && m.result == null) m.result = MatchEnd(3 - me, "শট পাঠানো যায়নি")
            }
            shoot(m, shot)
        }
    }

    val note = when {
        match.run != null -> ""
        myTurn && !fits -> "এখানে গুটি আছে, স্ট্রাইকার সরান"
        s.note.isNotEmpty() -> s.note
        myTurn -> "বোর্ডে আঙুল পেছনে টেনে ছাড়ুন"
        else -> ""
    }
    MatchFrame(
        profile, rival, name, round, s.turn, s.shots, 6, match.result,
        if (mode == CarromMode.Freestyle) (if (me == 1) s.p1Pts else s.p2Pts) else s.pocketed(me),
        note,
        badge = { p ->
            if (mode == CarromMode.Freestyle) {
                "🏆 ${bnNum(if (p == 1) s.p1Pts else s.p2Pts)}/১০০"
            } else {
                (if (s.cover == p) "👑 " else if (s.pending == p) "❗ " else "") + (if (p == 1) "⚪ " else "⚫ ") + "${bnNum(s.pocketed(p))}/৯"
            }
        },
        sound = sound,
        arenaEntry = arenaEntry,
        arenaPrize = arenaPrize,
        onForceEnd = { if (match.result == null) match.result = it },
        onAgain = { round++ },
        onExit = {
            onResult?.invoke(match.result?.winner == me)
            onExit()
        },
        buttons = {
            if (rival is Rival.Bot) {
                val n = profile.data.counter(Counter.AIM)
                SmallButton(if (match.longAim) "🎯 চালু" else "🎯 লম্বা এইম (${bnNum(n)})", Color(profile.game.colorB), !match.longAim && n > 0) {
                    if (profile.use(Counter.AIM)) match.longAim = true
                }
            }
        },
    ) { mod ->
        val flip = me == 2
        val oppTurn = match.result == null && !rival.mine(s.turn)
        val oppShown = if (oppTurn) {
            if (flip) match.striker else Carrom.BASE_MIN + Carrom.BASE_MAX - match.striker
        } else {
            (Carrom.SIZE / 2).toFloat()
        }
        val myShown = if (myTurn) {
            if (flip) Carrom.BASE_MIN + Carrom.BASE_MAX - match.striker else match.striker
        } else {
            (Carrom.SIZE / 2).toFloat()
        }
        val tableColors = (profile.equipped(Slot.TableBg)?.colors ?: listOf(0xFFF6F7FB, 0xFFE5E7EB)).map { Color(it) }
        val tableStyle = profile.equipped(Slot.TableBg)?.style ?: "solid"
        Column(
            mod
                .then(
                    if (tableStyle != "solid") {
                        Modifier
                            .clip(RoundedCornerShape(22.r))
                            .background(Brush.verticalGradient(listOf(tableColors.getOrElse(0) { Color.LightGray }, tableColors.getOrElse(1) { Color.DarkGray })))
                            .padding(vertical = 4.r)
                    } else Modifier
                )
        ) {
            // Top slider for opponent (2)
            CarromStrikerSlider(
                profile = profile,
                value = oppShown.coerceIn(Carrom.BASE_MIN.toFloat(), Carrom.BASE_MAX.toFloat()),
                enabled = oppTurn,
                interactive = false,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.r, vertical = 4.r),
            ) {}
            CarromBoard(profile, match, mode, flip, myTurn, fits, Modifier.fillMaxWidth().weight(1f)) { release() }
            // Bottom slider for player (1)
            CarromStrikerSlider(
                profile = profile,
                value = myShown.coerceIn(Carrom.BASE_MIN.toFloat(), Carrom.BASE_MAX.toFloat()),
                enabled = myTurn,
                interactive = myTurn,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.r, vertical = 4.r),
            ) { v ->
                if (myTurn) match.striker = if (flip) Carrom.BASE_MIN + Carrom.BASE_MAX - v else v
            }
        }
    }
}

private const val FRAME = 44f

/** Frames a pocket effect lasts. */
private const val POCKET_FX = 30f

internal class CarromGeo(size: Size, val flip: Boolean) {
    val side = min(size.width, size.height)
    val k = side / (Carrom.SIZE.toFloat() + FRAME * 2)
    val left = (size.width - side) / 2
    val top = (size.height - side) / 2
    fun at(x: Float, y: Float): Offset {
        val s = Carrom.SIZE.toFloat()
        return Offset(left + (FRAME + if (flip) s - x else x) * k, top + (FRAME + if (flip) s - y else y) * k)
    }

    fun at(x: Double, y: Double) = at(x.toFloat(), y.toFloat())
}

private fun modePalette(mode: CarromMode, equipped: List<Color>): Pair<List<Color>, Color> = when (mode) {
    CarromMode.DiscPool -> listOf(Color(0xFFEBD2AD), Color(0xFF1E3A8A), Color(0xFF1E293B)) to Color(0xFF38BDF8)
    CarromMode.Classic -> equipped to Color(0xFFF59E0B)
    CarromMode.Freestyle -> listOf(Color(0xFFF3DDB3), Color(0xFF78350F), Color(0xFF451A03)) to Color(0xFF22C55E)
    CarromMode.Champions -> listOf(Color(0xFFE2E8F0), Color(0xFF0F172A), Color(0xFF334155)) to Color(0xFFFACC15)
    CarromMode.Challenge -> listOf(Color(0xFFFDE6C4), Color(0xFF7F1D1D), Color(0xFF450A0A)) to Color(0xFFC084FC)
    CarromMode.Offline -> equipped to Color(0xFF14B8A6)
}

@Composable
internal fun CarromStrikerSlider(
    profile: GameProfile,
    value: Float,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    interactive: Boolean = enabled,
    onValueChange: (Float) -> Unit,
) {
    val strike = (profile.equipped(Slot.Striker)?.colors ?: listOf(0xFFFFF7E6, 0xFFC0392B)).map { Color(it) }
    val strikerStyle = profile.equipped(Slot.Striker)?.style ?: "classic"
    val minV = Carrom.BASE_MIN.toFloat()
    val maxV = Carrom.BASE_MAX.toFloat()
    val can by rememberUpdatedState(interactive)
    val onChange by rememberUpdatedState(onValueChange)

    fun mapX(x: Float, width: Float): Float {
        val pad = width * 0.09f
        val usable = (width - pad * 2).coerceAtLeast(1f)
        val frac = ((x - pad) / usable).coerceIn(0f, 1f)
        return minV + frac * (maxV - minV)
    }

    Box(modifier.height(58.r)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { pos -> if (can) onChange(mapX(pos.x, size.width.toFloat())) }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        if (can) {
                            change.consume()
                            onChange(mapX(change.position.x, size.width.toFloat()))
                        }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val trackH = h * 0.68f
            val top = (h - trackH) / 2f
            // Outer dark leather/mahogany rim
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFF5C2312), Color(0xFF2B0E07))),
                Offset(0f, top),
                Size(w, trackH),
                CornerRadius(trackH / 2f),
            )
            // Inner warm wooden track
            val pad = h * 0.1f
            val innerH = trackH - pad * 2
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFFDFA572), Color(0xFFC5824D), Color(0xFFA96534))),
                Offset(pad, top + pad),
                Size(w - pad * 2, innerH),
                CornerRadius(innerH / 2f),
            )
            // Subtle wood-grain horizontal lines
            for (i in 1..3) {
                val gy = top + pad + innerH * i / 4f
                drawLine(Color(0xFF78350F).copy(alpha = 0.16f), Offset(pad * 2, gy), Offset(w - pad * 2, gy), 1.5f)
            }
            drawRoundRect(
                Color(0xFF3E160B).copy(alpha = 0.55f),
                Offset(pad, top + pad),
                Size(w - pad * 2, innerH),
                CornerRadius(innerH / 2f),
                style = Stroke(2.2f),
            )
            // Striker thumb
            val usable = (w - w * 0.18f).coerceAtLeast(1f)
            val frac = ((value - minV) / (maxV - minV)).coerceIn(0f, 1f)
            val cx = w * 0.09f + frac * usable
            val cy = h / 2f
            val r = h * 0.44f
            drawCircle(Color.Black.copy(alpha = if (enabled) 0.4f else 0.2f), r, Offset(cx + 2f, cy + 4f))
            strikerFace(strikerStyle, Offset(cx, cy), r, strike, 0f)
            if (!enabled) drawCircle(Color.Black.copy(alpha = 0.35f), r, Offset(cx, cy))
        }
    }
}

@Composable
private fun CarromBoard(profile: GameProfile, match: CarromMatch, mode: CarromMode, flip: Boolean, myTurn: Boolean, fits: Boolean, modifier: Modifier, onRelease: () -> Unit) {
    val equippedBoard = (profile.equipped(Slot.Board)?.colors ?: listOf(0xFFF0D2A0, 0xFF5B3216, 0xFF3A2413)).map { Color(it) }
    val (board, accent) = remember(mode, equippedBoard) { modePalette(mode, equippedBoard) }
    val coins = (profile.equipped(Slot.Piece)?.colors ?: listOf(0xFFF3E3C3, 0xFF2B2622)).map { Color(it) }
    val strike = (profile.equipped(Slot.Striker)?.colors ?: listOf(0xFFFFF7E6, 0xFFC0392B)).map { Color(it) }
    val release by rememberUpdatedState(onRelease)
    val can by rememberUpdatedState(myTurn)
    val tilt = profile.player.tilt
    val lift = if (tilt) 0.24f else 0f
    // this game's own store looks
    val strikerStyle = profile.equipped(Slot.Striker)?.style ?: "classic"
    val coinStyle = profile.equipped(Slot.Piece)?.style ?: "rings"
    val trailItem = profile.equipped(Slot.Trail)
    val trailColors = trailItem?.colors.orEmpty().map { Color(it) }
    val pocketItem = profile.equipped(Slot.Pocket)
    val pocketColors = pocketItem?.colors.orEmpty().map { Color(it) }
    val aimColors = (profile.equipped(Slot.Aim)?.colors ?: listOf(0xFF22C55E, 0xFFEF4444)).map { Color(it) }
    val aimStyle = profile.equipped(Slot.Aim)?.style ?: "classic"
    Canvas(
        modifier.tableTilt(tilt).pointerInput(match) {
            detectDragGestures(
                onDragStart = { if (can) match.pull = Offset.Zero },
                onDragEnd = { release() },
                onDragCancel = { match.pull = null },
            ) { change, drag ->
                change.consume()
                val g = CarromGeo(Size(size.width.toFloat(), size.height.toFloat()), flip)
                match.pull?.let { match.pull = it + drag / (if (flip) -g.k else g.k) }
            }
        },
    ) {
        val g = CarromGeo(size, flip)
        if (tilt) slabEdge(Offset(g.left, g.top), Size(g.side, g.side), 46 * g.k, board[1], 30 * g.k)
        drawBoard(g, board, accent)
        val s = match.state
        val run = match.run
        if (run == null) {
            for (i in 0 until Carrom.COINS) if (s.table.on[i]) coin(g, g.at(s.table.x[i], s.table.y[i]), i, coins, 1f, lift, coinStyle)
            if (match.result == null) {
                val at = g.at(match.striker.toDouble(), Carrom.baseY(s.turn))
                val st = profile.equippedStats(Slot.Striker)
                aimOf(match.pull, st.force)?.takeIf { fits }?.let { guide(g, match, it, st.aim, aimColors, aimStyle) }
                striker(g, at, strike, if (fits) 1f else 0.5f, lift, strikerStyle)
                if (!fits) drawCircle(Color.Red, Carrom.STRIKER.toFloat() * g.k, at, style = Stroke(3f * g.k))
            }
        } else {
            val f = match.frame
            val a = run.frames[f.toInt().coerceIn(0, run.frames.size - 1)]
            val b = run.frames[(f.toInt() + 1).coerceIn(0, run.frames.size - 1)]
            val t = f - f.toInt()
            // the trail behind the moving striker: where it was in the last frames
            val trailStyle = trailItem?.style ?: "none"
            if (trailStyle != "none") {
                val fi = f.toInt()
                val pts = ((fi - 12).coerceAtLeast(0)..fi.coerceAtMost(run.frames.size - 1)).mapNotNull { k ->
                    val fr = run.frames[k]
                    val x = fr[Carrom.STRIKER_AT * 2]
                    if (x.isNaN()) null else g.at(x, fr[Carrom.STRIKER_AT * 2 + 1])
                }
                trail(trailStyle, pts, Carrom.STRIKER.toFloat() * g.k, trailColors, f / 60f)
            }
            val pocketStyle = pocketItem?.style ?: "none"
            for (d in match.drops) {
                val age = f - d.frame
                if (age < 0 || age > POCKET_FX) continue
                val px = if (d.x < Carrom.SIZE / 2) Carrom.POCKET else Carrom.SIZE - Carrom.POCKET
                val py = if (d.y < Carrom.SIZE / 2) Carrom.POCKET else Carrom.SIZE - Carrom.POCKET
                // the pocket effect when a puck (not the striker) falls in
                if (d.disc != Carrom.STRIKER_AT) burst(pocketStyle, g.at(px.toFloat(), py.toFloat()), 34 * g.k, age / POCKET_FX, pocketColors)
                if (age > 14) continue
                val q = age / 14f
                val at = g.at(d.x + (px.toFloat() - d.x) * q, d.y + (py.toFloat() - d.y) * q)
                if (d.disc == Carrom.STRIKER_AT) striker(g, at, strike, 1 - q, style = strikerStyle) else coin(g, at, d.disc, coins, 1 - q, style = coinStyle)
            }
            for (i in 0 until 20) {
                val x = a[i * 2]
                if (x.isNaN()) continue
                val y = a[i * 2 + 1]
                val nx = if (b[i * 2].isNaN()) x else x + (b[i * 2] - x) * t
                val ny = if (b[i * 2].isNaN()) y else y + (b[i * 2 + 1] - y) * t
                if (i == Carrom.STRIKER_AT) striker(g, g.at(nx, ny), strike, 1f, lift, strikerStyle, f * 9f) else coin(g, g.at(nx, ny), i, coins, 1f, lift, coinStyle)
            }
        }
    }
}

internal fun DrawScope.drawBoard(g: CarromGeo, c: List<Color>, accent: Color = Color(0xFFF59E0B)) {
    val k = g.k
    val s = Carrom.SIZE.toFloat()
    val o = Offset(g.left, g.top)
    // frame with smooth rounded 4 corners & curved corner bumpers
    val frameCorner = 68 * k
    val framePath = Path().apply {
        addRoundRect(RoundRect(o.x, o.y, o.x + g.side, o.y + g.side, CornerRadius(frameCorner)))
    }
    clipPath(framePath) {
        drawRect(
            Brush.linearGradient(listOf(lerp(c[1], Color.White, 0.22f), c[1], lerp(c[1], Color.Black, 0.35f)), o, o + Offset(g.side, g.side)),
            o,
            Size(g.side, g.side),
        )
        val cornerR = 86 * k
        for (cx in floatArrayOf(o.x, o.x + g.side)) {
            for (cy in floatArrayOf(o.y, o.y + g.side)) {
                drawCircle(
                    Brush.radialGradient(listOf(lerp(accent, Color.White, 0.25f), accent, lerp(accent, Color.Black, 0.2f)), Offset(cx, cy), cornerR),
                    cornerR,
                    Offset(cx, cy),
                )
            }
        }
    }
    drawRoundRect(Color.Black.copy(alpha = 0.35f), o + Offset(3 * k, 3 * k), Size(g.side - 6 * k, g.side - 6 * k), CornerRadius(frameCorner - 3 * k), style = Stroke(2.5f * k))
    // surface
    val p = o + Offset(FRAME * k, FRAME * k)
    drawRect(Brush.radialGradient(listOf(lerp(c[0], Color.White, 0.28f), c[0], lerp(c[0], Color.Black, 0.1f)), p + Offset(s / 2 * k, s / 2 * k), s * 0.78f * k), p, Size(s * k, s * k))
    // subtle horizontal wood-grain lines
    for (i in 1..28) {
        val gy = p.y + s * k * i / 29f
        drawLine(c[1].copy(alpha = 0.055f), Offset(p.x, gy), Offset(p.x + s * k, gy), 1.4f * k)
    }
    // the frame's shadow on the surface
    for (i in 0..5) drawRect(Color.Black.copy(alpha = 0.05f), p, Size(s * k, s * k), style = Stroke((4 + i * 5) * k))
    val line = c[2]
    // base lines on four sides
    val lo = Carrom.BASE_MIN.toFloat()
    val hi = Carrom.BASE_MAX.toFloat()
    val mid = Carrom.BASE_FROM_EDGE.toFloat()
    for (e in floatArrayOf(mid - 16, mid + 16)) for (far in booleanArrayOf(false, true)) {
        val v = if (far) s - e else e
        drawLine(line, g.at(lo, v), g.at(hi, v), 2.2f * k)
        drawLine(line, g.at(v, lo), g.at(v, hi), 2.2f * k)
    }
    val red = accent
    for (far in booleanArrayOf(false, true)) for (end in floatArrayOf(lo, hi)) {
        val v = if (far) s - mid else mid
        for (at in listOf(g.at(end, v), g.at(v, end))) {
            drawCircle(line, 16 * k, at, style = Stroke(2.2f * k))
            drawCircle(red, 12.5f * k, at)
        }
    }
    // arrows towards the pockets
    for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
        fun q(d: Float) = g.at(s / 2 + sx * d, s / 2 + sy * d)
        drawLine(line, q(150f), q(292f), 2f * k)
        val tip = q(292f)
        val dir = (q(292f) - q(150f)).let { it / hypot(it.x, it.y) }
        val n = Offset(-dir.y, dir.x)
        drawLine(line, tip, tip - dir * (15 * k) + n * (8 * k), 2f * k)
        drawLine(line, tip, tip - dir * (15 * k) - n * (8 * k), 2f * k)
        drawCircle(line, 22 * k, q(150f), style = Stroke(1.6f * k))
    }
    // centre
    val m = g.at(s / 2, s / 2)
    drawCircle(line, 102 * k, m, style = Stroke(2.4f * k))
    drawCircle(line, 95 * k, m, style = Stroke(1.2f * k))
    drawCircle(red.copy(alpha = 0.85f), 19 * k, m)
    for (i in 0 until 8) {
        val a = i * Math.PI / 4
        drawLine(red.copy(alpha = 0.7f), m + Offset(cos(a).toFloat(), sin(a).toFloat()) * (23 * k), m + Offset(cos(a).toFloat(), sin(a).toFloat()) * (90 * k), 2.4f * k)
    }
    // pockets
    val pr = Carrom.POCKET.toFloat()
    for (x in floatArrayOf(pr, s - pr)) for (y in floatArrayOf(pr, s - pr)) {
        val at = g.at(x, y)
        drawCircle(lerp(c[1], Color.Black, 0.3f), (pr + 3f) * k, at)
        drawCircle(Brush.radialGradient(listOf(Color.Black, Color(0xFF1A1411)), at, pr * k), pr * k, at)
        drawCircle(Color.White.copy(alpha = 0.16f), (pr + 1f) * k, at, style = Stroke(1.5f * k))
    }
}

internal fun DrawScope.coin(g: CarromGeo, base: Offset, i: Int, colors: List<Color>, scale: Float, lift: Float = 0f, style: String = "rings") {
    val c = if (i == Carrom.QUEEN) Color(0xFFD3193B) else if (i < 9) colors[0] else colors[1]
    val r = Carrom.COIN.toFloat() * g.k * scale
    if (r <= 0) return
    val at = if (lift > 0f) pieceSide(base, r, c, r * lift) else base
    if (lift <= 0f) drawCircle(Color.Black.copy(alpha = 0.3f), r, at + Offset(r * 0.12f, r * 0.2f))
    // the queen keeps the classic look so it is always easy to see
    puckFace(if (i == Carrom.QUEEN) "rings" else style, at, r, c, i == Carrom.QUEEN)
}

internal fun DrawScope.striker(g: CarromGeo, base: Offset, c: List<Color>, scale: Float, lift: Float = 0f, style: String = "classic", spin: Float = 0f) {
    val r = Carrom.STRIKER.toFloat() * g.k * scale
    if (r <= 0) return
    val at = if (lift > 0f) pieceSide(base, r, c[0], r * lift) else base
    if (lift <= 0f) drawCircle(Color.Black.copy(alpha = 0.34f), r, at + Offset(r * 0.12f, r * 0.2f))
    strikerFace(style, at, r, c, spin)
}

/** The aim line: length scales with striker's Aim level (short at Lv 1, full board at Lv 10). */
private fun DrawScope.guide(
    g: CarromGeo,
    match: CarromMatch,
    aim: Triple<Double, Double, Double>,
    aimStat: Int = 1,
    aimColors: List<Color> = listOf(Color(0xFF22C55E), Color(0xFFEF4444)),
    aimStyle: String = "classic",
) {
    val (dx, dy, speed) = aim
    val t = match.state.table
    val x = match.striker.toDouble()
    val y = Carrom.baseY(match.state.turn)
    val r = Carrom.STRIKER
    val maxAimDist = if (match.longAim) 950.0 else 125.0 + (aimStat.coerceIn(1, 10) - 1) * 70.0
    var best = 2000.0
    if (dx > 0) best = min(best, (Carrom.SIZE - r - x) / dx) else if (dx < 0) best = min(best, (r - x) / dx)
    if (dy > 0) best = min(best, (Carrom.SIZE - r - y) / dy) else if (dy < 0) best = min(best, (r - y) / dy)
    var hit = -1
    for (i in 0 until Carrom.COINS) {
        if (!t.on[i]) continue
        val cx = t.x[i] - x
        val cy = t.y[i] - y
        val along = cx * dx + cy * dy
        if (along <= 0) continue
        val off2 = cx * cx + cy * cy - along * along
        val rr = r + Carrom.COIN
        if (off2 >= rr * rr) continue
        val d = along - sqrt(rr * rr - off2)
        if (d < best) {
            best = d
            hit = i
        }
    }
    val reached = best <= maxAimDist
    val drawDist = min(best, maxAimDist)
    val from = g.at(x, y)
    val to = g.at(x + dx * drawDist, y + dy * drawDist)
    val power = ((speed - 160) / (Carrom.MAX_SPEED - 160)).toFloat().coerceIn(0f, 1f)
    val color = lerp(aimColors.getOrElse(0) { Color(0xFF22C55E) }, aimColors.getOrElse(1) { Color(0xFFEF4444) }, power)
    val tipAlpha = if (reached) 0.85f else 0.05f
    val lineBrush = Brush.linearGradient(
        listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.7f), color.copy(alpha = tipAlpha)),
        start = from,
        end = to,
    )
    // Soft outer glow + crisp realistic dotted/laser aim line
    val dash = if (aimStyle == "laser") null else PathEffect.dashPathEffect(floatArrayOf(10 * g.k, 11 * g.k))
    drawLine(color.copy(alpha = if (aimStyle == "neon" || aimStyle == "laser") 0.3f else 0.16f), from, to, (if (aimStyle == "neon") 13f else 10f) * g.k, cap = StrokeCap.Round)
    drawLine(
        brush = lineBrush,
        start = from,
        end = to,
        strokeWidth = 4.2f * g.k,
        cap = StrokeCap.Round,
        pathEffect = dash,
    )
    if (reached) {
        drawCircle(color.copy(alpha = 0.25f), r.toFloat() * g.k, to)
        drawCircle(Color.White.copy(alpha = 0.9f), r.toFloat() * g.k, to, style = Stroke(2.4f * g.k))
        if (hit >= 0) {
            val nx = t.x[hit] - (x + dx * best)
            val ny = t.y[hit] - (y + dy * best)
            val n = hypot(nx, ny).coerceAtLeast(1.0)
            val len = if (match.longAim) 330.0 else 45.0 + aimStat.coerceIn(1, 10) * 18.0
            val pts = reflectedGuidePoints(t.x[hit], t.y[hit], nx / n, ny / n, len, Carrom.COIN)
            for (k in 0 until pts.lastIndex) {
                val p0 = g.at(pts[k].first, pts[k].second)
                val p1 = g.at(pts[k + 1].first, pts[k + 1].second)
                val a0 = (0.95f - k * 0.3f).coerceAtLeast(0.25f)
                val a1 = (0.20f - k * 0.08f).coerceAtLeast(0.08f)
                drawLine(
                    Brush.linearGradient(listOf(Color.White.copy(alpha = a0), Color.White.copy(alpha = a1)), p0, p1),
                    p0,
                    p1,
                    3.5f * g.k,
                    cap = StrokeCap.Round,
                )
            }
        } else if (maxAimDist > best + 8.0) {
            // Striker hits board wall with remaining aim range: reflect inside board like Carrom Pool
            val wx = x + dx * best
            val wy = y + dy * best
            val rdx = if (wx <= r + 0.5 || wx >= Carrom.SIZE - r - 0.5) -dx else dx
            val rdy = if (wy <= r + 0.5 || wy >= Carrom.SIZE - r - 0.5) -dy else dy
            val bouncePts = reflectedGuidePoints(wx, wy, rdx, rdy, (maxAimDist - best).coerceAtMost(260.0), r)
            for (k in 0 until bouncePts.lastIndex) {
                val p0 = g.at(bouncePts[k].first, bouncePts[k].second)
                val p1 = g.at(bouncePts[k + 1].first, bouncePts[k + 1].second)
                drawLine(
                    color.copy(alpha = (0.72f - k * 0.25f).coerceAtLeast(0.2f)),
                    p0,
                    p1,
                    3.6f * g.k,
                    cap = StrokeCap.Round,
                    pathEffect = dash,
                )
            }
        }
    }
    // Realistic pull-back power bow behind the striker
    val back = g.at(x - dx * (30 + 68 * power), y - dy * (30 + 68 * power))
    drawCircle(color.copy(alpha = 0.24f), (r.toFloat() + 18f * power) * g.k, from, style = Stroke(3.5f * g.k))
    drawLine(color.copy(alpha = 0.85f), from, back, 8 * g.k, cap = StrokeCap.Round)
    drawCircle(Color.White, 10 * g.k, back)
    drawCircle(color, 7.5f * g.k, back)
}

/** Traces a guide segment of [maxDist] inside the board walls, reflecting off cushions like Carrom Pool. */
private fun reflectedGuidePoints(
    startX: Double,
    startY: Double,
    dirX: Double,
    dirY: Double,
    maxDist: Double,
    radius: Double,
): List<Pair<Double, Double>> {
    val minB = radius
    val maxB = Carrom.SIZE - radius
    var cx = startX.coerceIn(minB, maxB)
    var cy = startY.coerceIn(minB, maxB)
    var vx = dirX
    var vy = dirY
    var rem = maxDist
    val pts = mutableListOf(cx to cy)
    repeat(3) {
        if (rem <= 0.5) return pts
        val tx = when {
            vx > 1e-6 -> (maxB - cx) / vx
            vx < -1e-6 -> (minB - cx) / vx
            else -> Double.POSITIVE_INFINITY
        }.coerceAtLeast(0.0)
        val ty = when {
            vy > 1e-6 -> (maxB - cy) / vy
            vy < -1e-6 -> (minB - cy) / vy
            else -> Double.POSITIVE_INFINITY
        }.coerceAtLeast(0.0)
        val step = min(rem, min(tx, ty))
        cx = (cx + vx * step).coerceIn(minB, maxB)
        cy = (cy + vy * step).coerceIn(minB, maxB)
        pts.add(cx to cy)
        rem -= step
        if (rem <= 0.5) return pts
        if (tx <= ty + 1e-4) vx = -vx
        if (ty <= tx + 1e-4) vy = -vy
    }
    return pts
}
