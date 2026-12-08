package com.nirvor.app.games.dag

import com.nirvor.app.games.BotLevel
import com.nirvor.app.games.MatchEnd
import com.nirvor.app.islamic.bnNum
import kotlin.random.Random

/**
 * দাগ টানা (dots and boxes): 6×6 dots, 5×5 boxes. A player draws one line a turn; whoever closes
 * a box owns it and draws again. Most boxes win (25 boxes, so no draw). Pure Kotlin.
 */
object DagBoard {
    const val DOTS = 6
    const val B = DOTS - 1
    const val BOXES = B * B

    /** Horizontal lines first (row 0..5, col 0..4), then vertical lines (row 0..4, col 0..5). */
    const val H = DOTS * B
    const val LINES = H * 2

    fun h(r: Int, c: Int) = r * B + c
    fun v(r: Int, c: Int) = H + r * DOTS + c
    fun horizontal(l: Int) = l < H

    /** The two dots (row, col) a line joins. */
    fun ends(l: Int): IntArray = if (l < H) {
        val r = l / B
        val c = l % B
        intArrayOf(r, c, r, c + 1)
    } else {
        val k = l - H
        val r = k / DOTS
        val c = k % DOTS
        intArrayOf(r, c, r + 1, c)
    }

    /** Top, bottom, left, right. */
    val boxLines: Array<IntArray> = Array(BOXES) { b ->
        val r = b / B
        val c = b % B
        intArrayOf(h(r, c), h(r + 1, c), v(r, c), v(r, c + 1))
    }

    /** The one or two boxes beside a line. */
    val lineBoxes: Array<IntArray> = Array(LINES) { l -> (0 until BOXES).filter { l in boxLines[it] }.toIntArray() }
}

/** A position. Never changed in place. [owner]: 0 = open, else the player who closed it. */
class DagState(
    val lines: BooleanArray = BooleanArray(DagBoard.LINES),
    val owner: ByteArray = ByteArray(DagBoard.BOXES),
    val turn: Int = 1,
    val score1: Int = 0,
    val score2: Int = 0,
    val turns: Int = 0,
    /** Who drew each line (0 = nobody), for its colour. */
    val drawnBy: ByteArray = ByteArray(DagBoard.LINES),
) {
    fun score(p: Int) = if (p == 1) score1 else score2

    fun sides(b: Int): Int {
        var n = 0
        for (l in DagBoard.boxLines[b]) if (lines[l]) n++
        return n
    }

    fun moves(): List<Int> = (0 until DagBoard.LINES).filter { !lines[it] }

    /** Boxes this line would close. */
    fun closes(l: Int): Int = DagBoard.lineBoxes[l].count { sides(it) == 3 }

    /** Draws no third side of any box (and closes none). */
    fun safe(l: Int): Boolean = DagBoard.lineBoxes[l].all { sides(it) < 2 }

    fun play(l: Int): DagState {
        val ls = lines.copyOf()
        ls[l] = true
        val own = owner.copyOf()
        val by = drawnBy.copyOf()
        by[l] = turn.toByte()
        var got = 0
        for (b in DagBoard.lineBoxes[l]) {
            if (DagBoard.boxLines[b].all { ls[it] }) {
                own[b] = turn.toByte()
                got++
            }
        }
        return DagState(
            ls, own,
            if (got > 0) turn else 3 - turn,
            score1 + if (turn == 1) got else 0,
            score2 + if (turn == 2) got else 0,
            turns + 1,
            by,
        )
    }

    fun decode(text: String): Int? = text.toIntOrNull()?.takeIf { it in 0 until DagBoard.LINES && !lines[it] }

    fun result(): MatchEnd? {
        if (score1 + score2 < DagBoard.BOXES) {
            // more than half: the rest cannot change the winner
            val half = DagBoard.BOXES / 2
            return when {
                score1 > half -> MatchEnd(1, "অর্ধেকের বেশি ঘর (${bnNum(score1)}টা) দখল")
                score2 > half -> MatchEnd(2, "অর্ধেকের বেশি ঘর (${bnNum(score2)}টা) দখল")
                else -> null
            }
        }
        return if (score1 > score2) MatchEnd(1, "ঘর ${bnNum(score1)} : ${bnNum(score2)}") else MatchEnd(2, "ঘর ${bnNum(score2)} : ${bnNum(score1)}")
    }
}

/**
 * Easy takes boxes now and then and draws at random. Medium always takes boxes and never gives one
 * away while it can help it. Hard also fights for the long chains: near the end of the quiet lines
 * it searches for the right parity, gives away the cheapest chain, and keeps control with the
 * two-box trick (double-dealing) when that wins more.
 */
class DagBot(private val random: Random = Random.Default) {

    fun choose(s: DagState, level: BotLevel): Int? {
        val moves = s.moves()
        if (moves.isEmpty()) return null
        val taking = moves.filter { s.closes(it) > 0 }
        val safe = moves.filter { s.safe(it) }
        return when (level) {
            BotLevel.Easy -> when {
                taking.isNotEmpty() && random.nextInt(100) < 70 -> taking.random(random)
                safe.isNotEmpty() && random.nextInt(100) < 75 -> safe.random(random)
                else -> moves.random(random)
            }
            BotLevel.Medium -> when {
                taking.isNotEmpty() -> taking.random(random)
                safe.isNotEmpty() -> safe.random(random)
                else -> cheapest(s, moves)
            }
            BotLevel.Hard -> hard(s, moves, taking, safe)
        }
    }

    // ------------------------------------------------------------------ hard

    private fun hard(s: DagState, moves: List<Int>, taking: List<Int>, safe: List<Int>): Int {
        if (taking.isNotEmpty()) return capture(s, taking)
        if (safe.isNotEmpty()) return if (safe.size > SEARCH_SAFE) safe.random(random) else quiet(s, safe)
        return open(s, moves)
    }

    /** Takes a box, or gives the last two (or four of a loop) away when keeping control is worth more. */
    private fun capture(s: DagState, taking: List<Int>): Int {
        val take = taking.first()
        // what is left once everything is taken decides
        var all = s
        var n = 0
        while (true) {
            val m = all.moves().firstOrNull { all.closes(it) > 0 } ?: break
            n += all.closes(m)
            all = all.play(m)
        }
        if (all.moves().isEmpty() || all.moves().any { all.safe(it) }) return take
        val ends = (0 until DagBoard.BOXES).count { s.owner[it].toInt() == 0 && s.sides(it) == 3 }
        if (!(n == 2 && ends == 1) && !(n == 4 && ends == 2)) return take
        val after = endgame(all)
        val keep = n + after
        // the double-deal: one line that hands over exactly these boxes, after which the rival must open
        val trick = s.moves().firstOrNull { d -> s.closes(d) == 0 && given(s, d) == n && s.play(d).let { x -> x.moves().count { x.closes(it) == 2 } == n / 2 } }
            ?: return take
        val give = -n - after
        return if (give > keep) trick else take
    }

    /** No box can be taken and no line is safe: give away the cheapest part. */
    private fun open(s: DagState, moves: List<Int>): Int {
        val parts = parts(s)
        if (parts == null) return cheapest(s, moves)
        var bestPart = -1
        var bestValue = Int.MIN_VALUE
        for (i in parts.indices) {
            val rest = parts.filterIndexed { j, _ -> j != i }.map { it.size to it.loop }
            val v = openValue(parts[i].size, parts[i].loop, rest.sortedWith(compareBy({ it.first }, { it.second })))
            if (v > bestValue) {
                bestValue = v
                bestPart = i
            }
        }
        val part = parts[bestPart]
        val inside = moves.filter { l -> DagBoard.lineBoxes[l].any { it in part.boxes } }
        // a chain of two is opened in the middle, so that no two-box trick is possible
        if (!part.loop && part.size == 2) {
            inside.firstOrNull { l -> DagBoard.lineBoxes[l].size == 2 && DagBoard.lineBoxes[l].all { it in part.boxes } }?.let { return it }
        }
        return inside.minByOrNull { given(s, it) } ?: cheapest(s, moves)
    }

    /** The line after which the rival can take the fewest boxes. */
    private fun cheapest(s: DagState, moves: List<Int>): Int = moves.minBy { given(s, it) * 100 + random.nextInt(100) }

    private fun given(s: DagState, l: Int): Int {
        var x = s.play(l)
        if (x.turn == s.turn) return 0
        var n = 0
        while (true) {
            val m = x.moves().firstOrNull { x.closes(it) > 0 } ?: break
            n += x.closes(m)
            x = x.play(m)
        }
        return n
    }

    /** A few safe lines are left: search who will have to open the first long chain. */
    private fun quiet(s: DagState, safe: List<Int>): Int {
        deadline = System.nanoTime() + 900_000_000L
        var best = safe.random(random)
        var bestValue = Int.MIN_VALUE
        try {
            for (m in safe.shuffled(random)) {
                val v = -quietSearch(s.play(m), 0)
                if (v > bestValue) {
                    bestValue = v
                    best = m
                }
            }
        } catch (e: Timeout) {
            // keep what was found
        }
        return best
    }

    private var deadline = 0L
    private var nodes = 0

    private class Timeout : RuntimeException() {
        override fun fillInStackTrace(): Throwable = this
    }

    /** Value for the player to move, counting only the boxes still open. */
    private fun quietSearch(s: DagState, depth: Int): Int {
        if (++nodes and 255 == 0 && System.nanoTime() > deadline) throw Timeout()
        val safe = s.moves().filter { s.safe(it) }
        if (safe.isEmpty()) return endgame(s)
        // lines with the same effect: keep the search small
        var best = Int.MIN_VALUE
        val seen = HashSet<Long>()
        for (m in safe) {
            val after = s.play(m)
            if (!seen.add(key(after))) continue
            val v = -quietSearch(after, depth + 1)
            if (v > best) best = v
        }
        return best
    }

    private fun key(s: DagState): Long {
        var k = 0L
        for (l in 0 until DagBoard.LINES) if (s.lines[l]) k = k or (1L shl l)
        return k
    }

    // ------------------------------------------------------------------ chains and loops

    private class Part(val boxes: Set<Int>, val loop: Boolean) {
        val size get() = boxes.size
    }

    /**
     * The open boxes as chains and loops, when no line is safe and nothing can be taken. Null when
     * the shape is not only chains and loops.
     */
    private fun parts(s: DagState): List<Part>? {
        val open = (0 until DagBoard.BOXES).filter { s.owner[it].toInt() == 0 }
        val seen = HashSet<Int>()
        val out = ArrayList<Part>()
        for (start in open) {
            if (start in seen) continue
            val group = HashSet<Int>()
            val stack = ArrayDeque<Int>()
            stack.add(start)
            var ground = 0
            var branch = false
            while (stack.isNotEmpty()) {
                val b = stack.removeLast()
                if (!group.add(b)) continue
                var free = 0
                for (l in DagBoard.boxLines[b]) {
                    if (s.lines[l]) continue
                    free++
                    val other = DagBoard.lineBoxes[l].firstOrNull { it != b }
                    if (other == null) ground++ else if (s.owner[other].toInt() == 0 && other !in group) stack.add(other)
                }
                if (free != 2) branch = true
            }
            seen += group
            if (branch) return null
            out += Part(group, ground == 0)
        }
        return out
    }

    /** Net boxes for the player to move in a position where he must open a part. */
    private fun endgame(s: DagState): Int {
        val parts = parts(s) ?: return roughEndgame(s)
        return solve(parts.map { it.size to it.loop }.sortedWith(compareBy({ it.first }, { it.second })))
    }

    /** When the shape is not simple: assume the rival takes what each opening gives. */
    private fun roughEndgame(s: DagState): Int {
        val open = (0 until DagBoard.BOXES).count { s.owner[it].toInt() == 0 }
        return -open / 3
    }

    private val memo = HashMap<List<Pair<Int, Boolean>>, Int>()

    private fun solve(parts: List<Pair<Int, Boolean>>): Int {
        if (parts.isEmpty()) return 0
        memo[parts]?.let { return it }
        var best = Int.MIN_VALUE
        for (i in parts.indices) {
            if (i > 0 && parts[i] == parts[i - 1]) continue
            val rest = parts.filterIndexed { j, _ -> j != i }
            best = maxOf(best, openValue(parts[i].first, parts[i].second, rest))
        }
        memo[parts] = best
        return best
    }

    /** Value for the opener of a chain/loop of [n] boxes; the rival answers as well as he can. */
    private fun openValue(n: Int, loop: Boolean, rest: List<Pair<Int, Boolean>>): Int {
        val f = solve(rest)
        val takeAll = -(n + f)
        return when {
            loop && n >= 4 -> minOf(takeAll, -(n - 4) + 4 + f)
            !loop && n >= 3 -> minOf(takeAll, -(n - 2) + 2 + f)
            else -> takeAll
        }
    }

    private companion object {
        const val SEARCH_SAFE = 9
    }
}
