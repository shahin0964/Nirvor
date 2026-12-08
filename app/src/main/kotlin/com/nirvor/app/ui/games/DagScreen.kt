package com.nirvor.app.ui.games

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.nirvor.app.games.BotLevel
import com.nirvor.app.games.Counter
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.GameSound
import com.nirvor.app.games.MatchEnd
import com.nirvor.app.games.Slot
import com.nirvor.app.games.dag.DagBoard
import com.nirvor.app.games.dag.DagBot
import com.nirvor.app.games.dag.DagState
import com.nirvor.app.islamic.bnNum
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min

private class DagMatch {
    var state by mutableStateOf(DagState())
    var busy by mutableStateOf(false)
    /** The line being drawn now, and how far (0..1). */
    var drawing by mutableIntStateOf(-1)
    var progress by mutableFloatStateOf(1f)
    var last by mutableIntStateOf(-1)
    var hint by mutableIntStateOf(-1)
    var result by mutableStateOf<MatchEnd?>(null)
    var undo by mutableStateOf(listOf<DagState>())

    /** Boxes just taken, for the effect, and how far it is (0..1). */
    var fxBoxes by mutableStateOf(listOf<Int>())
    var fxT by mutableFloatStateOf(1f)
}

/** দাগ টানা: dots and boxes, against the bot, a friend on the same phone, or online. */
@Composable
fun DagScreen(profile: GameProfile, name: String, rival: Rival, onExit: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    val match = remember(round) { DagMatch() }
    val anim = remember { Animatable(0f) }
    val fxAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val sound = rememberSound(profile)
    val bot = remember { DagBot() }
    val me = rival.me
    val s = match.state
    val myTurn = match.result == null && !match.busy && rival.mine(s.turn)

    suspend fun play(m: DagMatch, line: Int) {
        m.busy = true
        m.hint = -1
        m.drawing = line
        m.progress = 0f
        anim.snapTo(0f)
        anim.animateTo(1f, tween(170)) { m.progress = value }
        val closes = m.state.closes(line)
        sound.play(if (closes > 0) GameSound.S.Pocket else GameSound.S.Tap)
        if (closes > 0) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val before = m.state
        m.state = m.state.play(line)
        if (closes > 0) {
            m.fxBoxes = (0 until DagBoard.BOXES).filter { before.owner[it].toInt() == 0 && m.state.owner[it].toInt() != 0 }
            scope.launch {
                fxAnim.snapTo(0f)
                fxAnim.animateTo(1f, tween(650)) { m.fxT = value }
            }
        }
        m.drawing = -1
        m.last = line
        m.busy = false
        if (m.result == null) m.result = m.state.result()
    }

    // keyed on the number of lines: a player who closes a box draws again
    LaunchedEffect(match, s.turns, match.result == null) {
        if (rival.mine(s.turn) || match.result != null) return@LaunchedEffect
        val from = match.state
        when (rival) {
            is Rival.Bot -> {
                match.busy = true
                delay(if (from.turns > 0 && from.turn == 3 - me && match.last >= 0 && from.drawnBy[match.last].toInt() == from.turn) 260 else 420)
                withContext(Dispatchers.Default) { bot.choose(from, rival.level) }?.let { play(match, it) } ?: run { match.busy = false }
            }
            is Rival.Online -> {
                val line = from.decode(rival.session.moves.receive())
                if (line == null) match.result = MatchEnd(me, "বিপক্ষের চাল ঠিক নেই") else play(match, line)
            }
            Rival.Local -> Unit
        }
    }

    fun tap(line: Int) {
        if (!myTurn || s.lines[line]) return
        val m = match
        m.busy = true
        if (rival is Rival.Bot) m.undo = (m.undo + s).takeLast(40)
        scope.launch {
            play(m, line)
            if (rival is Rival.Online && !rival.session.send(line.toString()) && m.result == null) m.result = MatchEnd(3 - me, "চাল পাঠানো যায়নি")
        }
    }

    val pieces = (profile.equipped(Slot.Piece)?.colors ?: listOf(0xFF2563EB, 0xFFDC2626)).map { Color(it) }
    val left = DagBoard.BOXES - s.score1 - s.score2
    MatchFrame(
        profile, rival, name, round, s.turn, s.turns, 12, match.result, s.score(me),
        if (match.result == null && myTurn && s.turns > 0 && match.last >= 0 && s.drawnBy[match.last].toInt() == s.turn) "ঘর দখল! আবার দাগ টানুন" else "বাকি ঘর ${bnNum(left)}",
        badge = { "▣ ${bnNum(s.score(it))}" },
        sound = sound,
        onForceEnd = { if (match.result == null) match.result = it },
        onAgain = { round++ },
        onExit = onExit,
        buttons = {
            if (rival is Rival.Bot) {
                val d = profile.data
                SmallButton("↩️ ফেরত (${bnNum(d.counter(Counter.UNDO))})", Color(profile.game.colorB), myTurn && match.undo.isNotEmpty() && d.counter(Counter.UNDO) > 0) {
                    if (profile.use(Counter.UNDO)) {
                        match.state = match.undo.last()
                        match.undo = match.undo.dropLast(1)
                        match.hint = -1
                        match.last = -1
                    }
                }
                SmallButton("💡 পরামর্শ (${bnNum(d.counter(Counter.HINT))})", Color(profile.game.colorB), myTurn && match.hint < 0 && d.counter(Counter.HINT) > 0) {
                    if (profile.use(Counter.HINT)) {
                        val m = match
                        m.busy = true
                        scope.launch {
                            m.hint = withContext(Dispatchers.Default) { DagBot().choose(m.state, BotLevel.Hard) } ?: -1
                            m.busy = false
                        }
                    }
                }
            }
        },
    ) { mod -> DagPaper(profile, match, pieces, mod, ::tap) }
}

private class DagGeo(size: Size) {
    val cell = min(size.width, size.height) / (DagBoard.B + 1.1f)
    private val left = (size.width - cell * DagBoard.B) / 2
    private val top = (size.height - cell * DagBoard.B) / 2
    fun dot(r: Int, c: Int) = Offset(left + c * cell, top + r * cell)
    fun ends(l: Int): Pair<Offset, Offset> = DagBoard.ends(l).let { e -> dot(e[0], e[1]) to dot(e[2], e[3]) }
    fun mid(l: Int): Offset = ends(l).let { (a, b) -> (a + b) / 2f }
    val pad = cell * 0.5f
    val frameAt = Offset(left - pad, top - pad)
    val frame = Size(cell * DagBoard.B + pad * 2, cell * DagBoard.B + pad * 2)
}

@Composable
private fun DagPaper(profile: GameProfile, match: DagMatch, pieces: List<Color>, modifier: Modifier, onTap: (Int) -> Unit) {
    val c = (profile.equipped(Slot.Board)?.colors ?: listOf(0xFFFFFDF5, 0xFF8AA4C8, 0xFF334155)).map { Color(it) }
    val tap by rememberUpdatedState(onTap)
    val tilt = profile.player.tilt
    // this game's own store looks
    val lineStyle = profile.equipped(Slot.Line)?.style ?: "pen"
    val fxItem = profile.equipped(Slot.Fx)
    val fxColors = fxItem?.colors.orEmpty().map { Color(it) }
    val time by rememberInfiniteTransition(label = "lines").animateFloat(
        0f, 600f, infiniteRepeatable(tween(600_000, easing = LinearEasing)), label = "lines",
    )
    Canvas(
        modifier.tableTilt(tilt).pointerInput(match) {
            detectTapGestures { pos ->
                val g = DagGeo(Size(size.width.toFloat(), size.height.toFloat()))
                val s = match.state
                val l = (0 until DagBoard.LINES).filter { !s.lines[it] }.minByOrNull { g.mid(it).let { m -> hypot(m.x - pos.x, m.y - pos.y) } }
                if (l != null && g.mid(l).let { hypot(it.x - pos.x, it.y - pos.y) } < g.cell * 0.48f) tap(l)
            }
        },
    ) {
        val g = DagGeo(size)
        val s = match.state
        val lift = if (tilt) g.cell * 0.07f else 0f

        // the paper on its board
        if (tilt) slabEdge(g.frameAt, g.frame, g.cell * 0.3f, c[1], g.cell * 0.2f)
        else drawRoundRect(Color.Black.copy(alpha = 0.18f), g.frameAt + Offset(0f, g.cell * 0.08f), g.frame, CornerRadius(g.cell * 0.3f))
        drawRoundRect(c[1], g.frameAt, g.frame, CornerRadius(g.cell * 0.3f))
        val e = g.cell * 0.1f
        drawRoundRect(c[0], g.frameAt + Offset(e, e), Size(g.frame.width - e * 2, g.frame.height - e * 2), CornerRadius(g.cell * 0.22f))

        // places where a line can go
        for (l in 0 until DagBoard.LINES) if (!s.lines[l]) {
            val (a, b) = g.ends(l)
            drawLine(c[2].copy(alpha = 0.1f), a, b, g.cell * 0.05f, StrokeCap.Round)
        }

        // boxes: raised tiles in the owner's colour
        for (b in 0 until DagBoard.BOXES) {
            val o = s.owner[b].toInt()
            if (o == 0) continue
            val r = b / DagBoard.B
            val col = b % DagBoard.B
            val inset = g.cell * 0.12f
            val at = g.dot(r, col) + Offset(inset, inset)
            val sz = Size(g.cell - inset * 2, g.cell - inset * 2)
            val color = pieces[o - 1]
            if (lift > 0f) drawRoundRect(darker(color, 0.4f), at, sz, CornerRadius(g.cell * 0.12f))
            val top = at - Offset(0f, lift * 1.6f)
            drawRoundRect(lerp(color, Color.White, 0.2f), top, sz, CornerRadius(g.cell * 0.12f))
            drawRoundRect(color, top + Offset(sz.width * 0.12f, sz.height * 0.12f), Size(sz.width * 0.76f, sz.height * 0.76f), CornerRadius(g.cell * 0.09f))
            drawCircle(Color.White.copy(alpha = 0.85f), g.cell * 0.09f, top + Offset(sz.width / 2, sz.height / 2))
        }

        // drawn lines: raised sticks
        for (l in 0 until DagBoard.LINES) {
            if (!s.lines[l]) continue
            val who = s.drawnBy[l].toInt().coerceAtLeast(1)
            stick(g, l, pieces[who - 1], 1f, lift, l == match.last, lineStyle, time)
        }
        if (match.drawing >= 0) stick(g, match.drawing, pieces[s.turn - 1], match.progress, lift, true, lineStyle, time)
        if (match.fxT < 1f) for (b in match.fxBoxes) {
            val center = g.dot(b / DagBoard.B, b % DagBoard.B) + Offset(g.cell / 2, g.cell / 2)
            burst(fxItem?.style ?: "none", center, g.cell * 0.45f, match.fxT, fxColors)
        }

        if (match.hint >= 0) {
            val (a, b) = g.ends(match.hint)
            drawLine(Color(0xFF8B5CF6), a, b, g.cell * 0.14f, StrokeCap.Round)
        }

        // dots: little pegs
        val dr = g.cell * 0.09f
        for (r in 0..DagBoard.B) for (col in 0..DagBoard.B) {
            val at = g.dot(r, col)
            val top = if (lift > 0f) pieceSide(at, dr, c[2], lift * 1.4f) else at
            drawCircle(c[2], dr, top)
            drawCircle(Color.White.copy(alpha = 0.35f), dr * 0.4f, top - Offset(dr * 0.3f, dr * 0.3f))
        }
    }
}

private fun DrawScope.stick(g: DagGeo, l: Int, color: Color, progress: Float, lift: Float, glow: Boolean, style: String = "pen", time: Float = 0f) {
    val (a, b0) = g.ends(l)
    val b = a + (b0 - a) * progress
    val w = g.cell * 0.11f
    if (glow) drawLine(Color(0xFFFFC93C).copy(alpha = 0.55f), a, b, w * 2.2f, StrokeCap.Round)
    if (lift > 0f) {
        drawLine(Color.Black.copy(alpha = 0.22f), a + Offset(0f, lift * 1.4f), b + Offset(0f, lift * 1.4f), w, StrokeCap.Round)
        drawLine(darker(color, 0.4f), a, b, w, StrokeCap.Round)
    }
    val up = Offset(0f, lift)
    styledLine(style, a - up, b - up, color, w, time)
}
