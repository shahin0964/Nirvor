package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.games.BotLevel
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Hub
import com.nirvor.app.games.Slot
import com.nirvor.app.games.Stores
import com.nirvor.app.games.carrom.CarromMode
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.RoundButton
import com.nirvor.app.ui.tools.TGreen
import com.nirvor.app.ui.tools.ToolScaffold
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.random.Random

/**
 * Carrom Home Screen built in Nirvor's own clean card design (ToolScaffold + ProfileHeader + HubTabs + GameCard)
 * with large, easy-to-read buttons for all 5 Carrom modes, Lucky Shot, Leaderboard, Bonus, Settings,
 * Friends, Bag (Inventory), Events, and Shop.
 */
@Composable
internal fun CarromHome(
    profile: GameProfile,
    shownName: String,
    onBack: () -> Unit,
    onOnline: (CarromMode) -> Unit,
    onPlay: (CarromMode, Rival) -> Unit,
) {
    val context = LocalContext.current
    val game = profile.game
    val hub = profile.hub
    val d = profile.data
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0=হোম, 1=বন্ধু, 2=ব্যাগ, 3=ইভেন্ট, 4=শপ
    var pickMode by remember { mutableStateOf<CarromMode?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showInbox by remember { mutableStateOf(false) }
    var showLuckyShot by remember { mutableStateOf(false) }
    var showLeaderboard by remember { mutableStateOf(false) }

    BackHandler(enabled = tab != 0) { tab = 0 }

    val gifts = (if (hub.dailyReady()) 1 else 0) + (if (hub.freeSpin()) 1 else 0) + (if (hub.freeBoxIn() == 0L) 1 else 0)
    val passReady = Hub.TIERS.indices.count { hub.tierReady(it, false) || hub.tierReady(it, true) }
    val mythicsReady = remember(d.shards, d.owned) {
        Stores.of(game).count { it.boxOnly && !profile.owns(it) && profile.shardCount(it.id) >= it.shardsNeed }
    }

    ToolScaffold(game.title, game.sub, onBack) {
        ProfileHeader(game, profile, shownName)

        HubTabs(
            listOf(
                "🏠" to "হোম",
                "👥" to "বন্ধু",
                "🎒" to "ব্যাগ" + if (mythicsReady > 0) " ${bnNum(mythicsReady)}" else "",
                "🏆" to "ইভেন্ট" + if (gifts + passReady > 0) " ${bnNum(gifts + passReady)}" else "",
                "🛒" to "শপ",
            ),
            tab,
            Color(game.colorB),
        ) { tab = it }

        when (tab) {
            0 -> {
                // ── Top Quick Actions (Free Rewards, Lucky Shot, Leaderboard) ──
                TopQuickRow(
                    gifts = gifts,
                    onFreeRewards = { tab = 3 },
                    onLuckyShot = { showLuckyShot = true },
                    onLeaderboard = { showLeaderboard = true },
                )

                // ── Collect Rewards Banner ──
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.r))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFFDE047), Color(0xFFF59E0B))))
                        .border(1.5.r, Color(0xFFD97706), RoundedCornerShape(20.r))
                        .clickable { tab = 3 }
                        .padding(horizontal = 20.r, vertical = 16.r),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    RText("🛡️", 28, FontWeight.Normal, C.Ink)
                    Spacer(Modifier.width(12.r))
                    RText(
                        if (passReady > 0) "পুরস্কার নিন (${bnNum(passReady)}টি রেডি)" else "ইভেন্ট পাস ও ফ্রি পুরস্কার",
                        20,
                        FontWeight.Bold,
                        Color(0xFF451A03),
                    )
                }

                // ── 5 Carrom Game Modes (Large Nirvor Cards) ──
                GameCard {
                    RText("🎯 খেলার মোড বেছে নিন", 22, FontWeight.Bold, C.Ink)
                    Spacer(Modifier.height(12.r))
                    Column(verticalArrangement = Arrangement.spacedBy(12.r)) {
                        ModeRow(CarromMode.DiscPool, Color(0xFF2563EB), Color(0xFF1D4ED8), hasQueen = false) { pickMode = CarromMode.DiscPool }
                        ModeRow(CarromMode.Classic, Color(0xFF16A34A), Color(0xFF15803D), hasQueen = true) { pickMode = CarromMode.Classic }
                        ModeRow(CarromMode.Freestyle, Color(0xFFF59E0B), Color(0xFFD97706), points = true) { pickMode = CarromMode.Freestyle }
                        ModeRow(CarromMode.Champions, Color(0xFF0284C7), Color(0xFF0369A1), badge = "🏆") { pickMode = CarromMode.Champions }
                        ModeRow(CarromMode.Challenge, Color(0xFF4F46E5), Color(0xFF3730A3), badge = "⚡") { pickMode = CarromMode.Challenge }
                    }
                }

                // ── Quick Shortcuts Grid (Spin, Box, Mythic, Bonus, Settings, Inbox) ──
                GameCard {
                    RText("⚡ দ্রুত অপশন", 21, FontWeight.Bold, C.Ink)
                    Spacer(Modifier.height(12.r))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.r)) {
                        ShortcutTile("🎡", "লাকি স্পিন", if (hub.freeSpin()) 1 else 0, Modifier.weight(1f)) { tab = 3 }
                        ShortcutTile("📦", "লাকি বক্স", if (hub.freeBoxIn() == 0L) 1 else 0, Modifier.weight(1f)) { tab = 3 }
                        ShortcutTile("🧩", "মিথিক কার্ড", mythicsReady, Modifier.weight(1f)) { tab = 2 }
                    }
                    Spacer(Modifier.height(10.r))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.r)) {
                        ShortcutTile("🎬", "ফ্রি কয়েন", 0, Modifier.weight(1f)) {
                            profile.gift(15, 50, 0)
                            Toast.makeText(context, "🪙 +৫০ কয়েন বোনাস!", Toast.LENGTH_SHORT).show()
                        }
                        ShortcutTile("📩", "নোটিফিকেশন", gifts + passReady + mythicsReady, Modifier.weight(1f)) { showInbox = true }
                        ShortcutTile("⚙️", "সেটিংস", 0, Modifier.weight(1f)) { showSettings = true }
                    }
                }
            }
            1 -> FriendsTab(profile, onOnline = { onOnline(CarromMode.Classic) }) { onPlay(CarromMode.Classic, it) }
            2 -> GameInventory(profile)
            3 -> {
                RewardsTab(profile)
                EventPass(profile, LocalDate.now().toEpochDay())
            }
            else -> GameStore(profile)
        }
    }

    pickMode?.let { mode ->
        ModeLaunchDialog(
            mode = mode,
            onDismiss = { pickMode = null },
            onBot = { lvl ->
                pickMode = null
                onPlay(mode, Rival.Bot(lvl))
            },
            onLocal = {
                pickMode = null
                onPlay(mode, Rival.Local)
            },
            onOnline = {
                pickMode = null
                onOnline(mode)
            },
        )
    }

    if (showSettings) CarromSettingsDialog(profile) { showSettings = false }
    if (showInbox) CarromInboxDialog(gifts, passReady, mythicsReady) { showInbox = false }
    if (showLuckyShot) LuckyShotDialog(profile) { showLuckyShot = false }
    if (showLeaderboard) LeaderboardDialog(profile, shownName) { showLeaderboard = false }
}

@Composable
private fun TopQuickRow(gifts: Int, onFreeRewards: () -> Unit, onLuckyShot: () -> Unit, onLeaderboard: () -> Unit) {
    var secLeft by remember { mutableIntStateOf(23 * 3600 + 44 * 60) }
    LaunchedEffect(Unit) { while (secLeft > 0) { delay(1000); secLeft-- } }
    val h = secLeft / 3600
    val m = (secLeft / 60) % 60
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.r)) {
        QuickTile("🎁", "ফ্রি পুরস্কার", if (gifts > 0) "নিন!" else "চেক", gifts, Modifier.weight(1f), onFreeRewards)
        QuickTile("🎯", "লাকি শট", "${bnNum(h)}ঘ ${bnNum(m)}মি", 0, Modifier.weight(1f), onLuckyShot)
        QuickTile("📊", "লিডারবোর্ড", "৫দিন বাকি", 0, Modifier.weight(1f), onLeaderboard)
    }
}

@Composable
private fun QuickTile(emoji: String, title: String, sub: String, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.r))
                .background(Color.White)
                .border(1.r, C.TodayBorder, RoundedCornerShape(18.r))
                .clickable(onClick = onClick)
                .padding(vertical = 14.r, horizontal = 8.r),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RText(emoji, 28, FontWeight.Normal, C.Ink)
            Spacer(Modifier.height(4.r))
            RText(title, 15, FontWeight.Bold, C.Ink, maxLines = 1)
            RText(sub, 13, FontWeight.SemiBold, Color(0xFFD97706), maxLines = 1)
        }
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.r)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444))
                    .padding(horizontal = 7.r, vertical = 2.r),
            ) { RText(bnNum(badge), 12, FontWeight.Bold, Color.White) }
        }
    }
}

@Composable
private fun ModeRow(
    mode: CarromMode,
    a: Color,
    b: Color,
    hasQueen: Boolean = true,
    points: Boolean = false,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.r))
            .background(Brush.horizontalGradient(listOf(a, b)))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.r, vertical = 16.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            RText(mode.title, 22, FontWeight.Bold, Color.White)
            Spacer(Modifier.height(3.r))
            RText(mode.sub, 15, FontWeight.Medium, Color.White.copy(alpha = 0.9f), maxLines = 2)
        }
        Spacer(Modifier.width(12.r))
        if (badge != null) {
            Box(
                Modifier
                    .size(58.r)
                    .clip(RoundedCornerShape(14.r))
                    .background(Color.Black.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) { RText(badge, 30, FontWeight.Normal, Color.White) }
        } else {
            MiniCarromIcon(hasQueen, points, Modifier.size(60.r))
        }
    }
}

@Composable
private fun ShortcutTile(emoji: String, label: String, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.r))
                .background(C.CalBg)
                .clickable(onClick = onClick)
                .padding(vertical = 14.r, horizontal = 8.r),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RText(emoji, 28, FontWeight.Normal, C.Ink)
            Spacer(Modifier.height(4.r))
            RText(label, 14, FontWeight.SemiBold, C.Ink, maxLines = 1)
        }
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.r)
                    .clip(CircleShape)
                    .background(Color(0xFF22C55E))
                    .padding(horizontal = 7.r, vertical = 2.r),
            ) { RText(bnNum(badge), 11, FontWeight.Bold, Color.White) }
        }
    }
}

@Composable
private fun MiniCarromIcon(hasQueen: Boolean, points: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRoundRect(Color(0xFF78350F), Offset.Zero, Size(w, h), CornerRadius(w * 0.18f))
        drawRoundRect(Color(0xFFF3D7A5), Offset(w * 0.1f, h * 0.1f), Size(w * 0.8f, h * 0.8f), CornerRadius(w * 0.1f))
        drawCircle(Color(0xFF1F2937), w * 0.085f, Offset(w * 0.3f, h * 0.35f))
        drawCircle(Color(0xFFFDE68A), w * 0.085f, Offset(w * 0.7f, h * 0.65f))
        if (hasQueen) drawCircle(Color(0xFFDC2626), w * 0.09f, Offset(w * 0.5f, h * 0.5f))
        if (points) drawRect(Color(0xFF22C55E), Offset(w * 0.42f, h * 0.25f), Size(w * 0.16f, h * 0.16f))
    }
}

@Composable
private fun FriendsTab(profile: GameProfile, onOnline: () -> Unit, onPlay: (Rival) -> Unit) {
    GameCard {
        RText("👥 বন্ধু ও অনলাইন", 22, FontWeight.Bold, C.Ink)
        Spacer(Modifier.height(6.r))
        RText("রুম কোড বানিয়ে বন্ধুকে দিন অথবা এক ফোনে দুজন খেলুন।", 16, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
        Spacer(Modifier.height(14.r))
        RoundButton("🌐 অনলাইন / ফ্রেন্ড কোড", TGreen, Modifier.fillMaxWidth(), onClick = onOnline)
        Spacer(Modifier.height(10.r))
        RoundButton("📱 এক ফোনে দুজন", Color(profile.game.colorB), Modifier.fillMaxWidth()) { onPlay(Rival.Local) }
    }
}

@Composable
private fun ModeLaunchDialog(
    mode: CarromMode,
    onDismiss: () -> Unit,
    onBot: (BotLevel) -> Unit,
    onLocal: () -> Unit,
    onOnline: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Sheet,
        title = { RText("🎯 ${mode.title}", 23, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                RText(mode.sub, 16, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
                Spacer(Modifier.height(4.r))
                BotLevel.entries.forEach { lvl ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.r))
                            .background(C.CalBg)
                            .clickable { onBot(lvl) }
                            .padding(14.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RText(lvl.emoji, 24, FontWeight.Normal, C.Ink)
                        Spacer(Modifier.width(12.r))
                        RText("বট (${lvl.bn})", 19, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
                        RText("🪙 ${bnNum(lvl.coins)}", 16, FontWeight.Bold, Color(0xFFB45309))
                    }
                }
                RoundButton("🌐 অনলাইন খেলুন", TGreen, Modifier.fillMaxWidth(), onClick = onOnline)
                RoundButton("👥 এক ফোনে দুজন", Color(0xFF2563EB), Modifier.fillMaxWidth(), onClick = onLocal)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 18, FontWeight.Medium, C.StatLabel) } },
    )
}

@Composable
private fun CarromSettingsDialog(profile: GameProfile, onDismiss: () -> Unit) {
    val p = profile.player
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Sheet,
        title = { RText("⚙️ ক্যারাম সেটিংস", 22, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                SettingToggle("🔊 খেলার সাউন্ড", p.sound) { p.switchSound() }
                SettingToggle("🧊 ২.৫D বোর্ড", p.tilt) { p.switchTilt() }
                val st = profile.equippedStats(Slot.Striker)
                RText("স্ট্রাইকার: 🎯${bnNum(st.aim)} · 💪${bnNum(st.force)} · ⏱️${bnNum(st.time)}", 16, FontWeight.SemiBold, Color(0xFFB45309))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { RText("ঠিক আছে", 18, FontWeight.Bold, TGreen) } },
    )
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.r))
            .background(C.CalBg)
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.r, vertical = 14.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RText(label, 18, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
        RText(if (checked) "চালু ✅" else "বন্ধ", 16, FontWeight.Bold, if (checked) TGreen else C.StatLabel)
    }
}

@Composable
private fun CarromInboxDialog(gifts: Int, passReady: Int, mythicsReady: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Sheet,
        title = { RText("📩 নোটিফিকেশন", 22, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                RText("🎁 দৈনিক/স্পিন/বক্স রেডি: ${bnNum(gifts)}টি", 17, FontWeight.Medium, C.Ink)
                RText("🎉 ইভেন্ট পাস পুরস্কার বাকি: ${bnNum(passReady)}টি", 17, FontWeight.Medium, C.Ink)
                RText("🧩 মিথিক ক্লেইম বাকি: ${bnNum(mythicsReady)}টি", 17, FontWeight.Medium, C.Ink)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 18, FontWeight.Bold, TGreen) } },
    )
}

@Composable
private fun LuckyShotDialog(profile: GameProfile, onDismiss: () -> Unit) {
    var resultMsg by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1430),
        title = { RText("🎯 লাকি শট", 24, FontWeight.Bold, Color.White) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.r)) {
                RText("বুলস-আই টার্গেটে শট মারুন — কয়েন বা জেম জিতুন!", 17, FontWeight.Normal, Color.White.copy(alpha = 0.85f), maxLines = 2, align = TextAlign.Center)
                Canvas(Modifier.size(180.r)) {
                    val c = Offset(size.width / 2, size.height / 2)
                    drawCircle(Color(0xFFEF4444), size.minDimension * 0.45f, c, style = Stroke(10f))
                    drawCircle(Color(0xFFFDE047), size.minDimension * 0.28f, c, style = Stroke(10f))
                    drawCircle(Color(0xFF22C55E), size.minDimension * 0.14f, c)
                }
                if (resultMsg.isNotEmpty()) {
                    RText(resultMsg, 20, FontWeight.Bold, Color(0xFFFDE047), align = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            if (resultMsg.isEmpty()) {
                TextButton(onClick = {
                    val roll = Random.nextInt(100)
                    resultMsg = when {
                        roll < 20 -> { profile.gift(30, 0, 5); "🎯 বুলস-আই! +৫ 💎 জেম" }
                        roll < 65 -> { profile.gift(20, 150, 0); "🔥 দারুণ শট! +১৫০ 🪙 কয়েন" }
                        else -> { profile.gift(10, 60, 0); "👍 ভালো চেষ্টা! +৬০ 🪙 কয়েন" }
                    }
                }) { RText("🚀 শট মারুন", 19, FontWeight.Bold, Color(0xFF4ADE80)) }
            } else {
                TextButton(onClick = onDismiss) { RText("দারুণ!", 19, FontWeight.Bold, Color(0xFF4ADE80)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 18, FontWeight.Medium, Color.White.copy(alpha = 0.7f)) } },
    )
}

@Composable
private fun LeaderboardDialog(profile: GameProfile, shownName: String, onDismiss: () -> Unit) {
    val d = profile.data
    val board = remember(d.wins, d.captured) {
        listOf(
            "তানভীর" to 42,
            "রাফি" to 31,
            "নুসরাত" to 24,
            shownName to d.wins,
            "সাকিব" to 12,
        ).sortedByDescending { it.second }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Sheet,
        title = { RText("📊 সাপ্তাহিক লিডারবোর্ড", 22, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                board.forEachIndexed { idx, (n, w) ->
                    val me = n == shownName
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.r))
                            .background(if (me) Color(0xFFFEF3C7) else C.CalBg)
                            .padding(horizontal = 14.r, vertical = 10.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RText("#${bnNum(idx + 1)}", 18, FontWeight.Bold, Color(0xFFB45309), Modifier.width(40.r))
                        RText(n, 18, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
                        RText("${bnNum(w)} জয়", 17, FontWeight.Bold, TGreen)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 18, FontWeight.Bold, TGreen) } },
    )
}
