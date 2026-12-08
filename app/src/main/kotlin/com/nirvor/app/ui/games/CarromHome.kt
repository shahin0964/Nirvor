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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.nirvor.app.games.Events
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.carrom.CarromMode
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.RoundButton
import com.nirvor.app.ui.tools.TGreen
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.random.Random

private val MahoganyTop = Color(0xFF4A180D)
private val MahoganyMid = Color(0xFF7B2814)
private val MahoganyBot = Color(0xFF3E130A)
private val GoldA = Color(0xFFFDE047)
private val GoldB = Color(0xFFD97706)
private val WoodBorder = Color(0xFFB45309)

/**
 * Carrom Pool-inspired home screen tailored to Nirvor's Bengali UI & card design:
 * top bar (avatar, settings, inbox, gems, coins), quick action pills (Free Rewards, Lucky Shot,
 * Leaderboards), golden Collect Rewards banner, left/right side icons, 5 Carrom play modes,
 * and a 5-tab bottom bar (Home, Friends, Bag/Equipment, Events, Shop).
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
    val hub = profile.hub
    val d = profile.data
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0=Home, 1=Friends, 2=Equipment, 3=Events, 4=Shop
    var pickMode by remember { mutableStateOf<CarromMode?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showInbox by remember { mutableStateOf(false) }
    var showLuckyShot by remember { mutableStateOf(false) }
    var showLeaderboard by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }

    BackHandler(enabled = tab != 0) { tab = 0 }

    val gifts = (if (hub.dailyReady()) 1 else 0) + (if (hub.freeSpin()) 1 else 0) + (if (hub.freeBoxIn() == 0L) 1 else 0)
    val passReady = com.nirvor.app.games.Hub.TIERS.indices.count { hub.tierReady(it, false) || hub.tierReady(it, true) }
    val mythicsReady = remember(d.shards, d.owned) {
        com.nirvor.app.games.Stores.of(profile.game).count { it.boxOnly && !profile.owns(it) && profile.shardCount(it.id) >= it.shardsNeed }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MahoganyTop, MahoganyMid, MahoganyBot)))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // ── Top Bar: Avatar+Level, Settings, Inbox, Gems, Coins ──
        CarromTopBar(
            profile = profile,
            onAvatar = { showProfile = true },
            onSettings = { showSettings = true },
            onInbox = { showInbox = true },
            onAddCurrency = { tab = 4 },
        )

        // ── Main Content Area ──
        if (tab == 0) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.r, vertical = 6.r),
                verticalArrangement = Arrangement.spacedBy(10.r),
            ) {
                // Top 3 Quick Action Cards
                TopActionRow(
                    gifts = gifts,
                    onFreeRewards = { tab = 3 },
                    onLuckyShot = { showLuckyShot = true },
                    onLeaderboard = { showLeaderboard = true },
                )

                // Golden Collect Rewards Banner
                CollectRewardsBanner(passReady) { tab = 3 }

                // Center Play Modes flanked by Left & Right side icon columns
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.r),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left Side Column
                    Column(
                        Modifier.width(56.r),
                        verticalArrangement = Arrangement.spacedBy(10.r),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SideIcon("🎁", "গিফট", gifts) { tab = 3 }
                        SideIcon("🛍️", "শপ", 0) { tab = 4 }
                        SideIcon("🏆", "ইভেন্ট", 0) { pickMode = CarromMode.Champions }
                        SideIcon("🧩", "মিথিক", mythicsReady) { tab = 2 }
                        SideIcon("🎬", "বোনাস", 0) {
                            profile.gift(15, 50, 0)
                            Toast.makeText(context, "🪙 +৫০ কয়েন বোনাস!", Toast.LENGTH_SHORT).show()
                        }
                    }

                    // Center 5 Mode Buttons
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.r),
                    ) {
                        ModeButton(CarromMode.DiscPool, Color(0xFF2563EB), Color(0xFF1D4ED8), hasQueen = false) { pickMode = CarromMode.DiscPool }
                        ModeButton(CarromMode.Classic, Color(0xFF16A34A), Color(0xFF15803D), hasQueen = true) { pickMode = CarromMode.Classic }
                        ModeButton(CarromMode.Freestyle, Color(0xFFF59E0B), Color(0xFFD97706), points = true) { pickMode = CarromMode.Freestyle }
                        ModeButton(CarromMode.Champions, Color(0xFF0284C7), Color(0xFF0369A1), badge = "🏆") { pickMode = CarromMode.Champions }
                        ModeButton(CarromMode.Challenge, Color(0xFF4F46E5), Color(0xFF3730A3), badge = "⚡") { pickMode = CarromMode.Challenge }
                    }

                    // Right Side Column
                    Column(
                        Modifier.width(56.r),
                        verticalArrangement = Arrangement.spacedBy(10.r),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SideIcon("🎡", "স্পিন", if (hub.freeSpin()) 1 else 0) { tab = 3 }
                        SideIcon("📦", "বক্স", if (hub.freeBoxIn() == 0L) 1 else 0) { tab = 3 }
                        SideIcon("💎", "অফার", 0) { tab = 4 }
                        SideIcon("👑", "VIP", 0) { tab = 3 }
                        SideIcon("👥", "বন্ধু", 0) { tab = 1 }
                        SideIcon("⭐", "অ্যালবাম", 0) { tab = 2 }
                    }
                }
            }
        } else {
            // Sub-tabs rendered inside clean Nirvor cards
            Column(
                Modifier
                    .weight(1f)
                    .background(C.Sheet)
                    .verticalScroll(rememberScrollState())
                    .padding(16.r),
                verticalArrangement = Arrangement.spacedBy(14.r),
            ) {
                when (tab) {
                    1 -> FriendsTab(profile, onOnline = { onOnline(CarromMode.Classic) }) { onPlay(CarromMode.Classic, it) }
                    2 -> GameInventory(profile)
                    3 -> {
                        RewardsTab(profile)
                        EventPass(profile, LocalDate.now().toEpochDay())
                    }
                    else -> GameStore(profile)
                }
            }
        }

        // ── Bottom 5 Navigation Tabs ──
        CarromBottomBar(
            selected = tab,
            equipBadge = mythicsReady,
            eventBadge = gifts + passReady,
            onSelect = { tab = it },
            onBackToHub = onBack,
        )
    }

    // ── Mode Launch Dialog (Bot / 2-Player / Online) ──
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
    if (showProfile) {
        AlertDialog(
            onDismissRequest = { showProfile = false },
            containerColor = C.Sheet,
            title = { RText("👤 $shownName · লেভেল ${bnNum(d.level)}", 20, FontWeight.Bold, C.Ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                    RText("জয়: ${bnNum(d.wins)} · হার: ${bnNum(d.losses)} · স্ট্রিক: ${bnNum(d.bestStreak)}", 16, FontWeight.Medium, C.Ink)
                    RText("অনলাইন জয়: ${bnNum(d.onlineWins)} · মোট স্কোর: ${bnNum(d.captured)}", 16, FontWeight.Medium, C.StatLabelBn)
                    val st = profile.equippedStats(com.nirvor.app.games.Slot.Striker)
                    RText("স্ট্রাইকার: 🎯${bnNum(st.aim)}  💪${bnNum(st.force)}  ⏱️${bnNum(st.time)}", 15, FontWeight.SemiBold, Color(0xFFB45309))
                }
            },
            confirmButton = { TextButton(onClick = { showProfile = false }) { RText("ঠিক আছে", 17, FontWeight.Bold, TGreen) } },
        )
    }
}

@Composable
private fun CarromTopBar(
    profile: GameProfile,
    onAvatar: () -> Unit,
    onSettings: () -> Unit,
    onInbox: () -> Unit,
    onAddCurrency: () -> Unit,
) {
    val d = profile.data
    val frameColors = profile.hub.frameItem.colors.map { Color(it) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.25f))
            .padding(horizontal = 12.r, vertical = 8.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.clickable(onClick = onAvatar), contentAlignment = Alignment.BottomEnd) {
            Box(
                Modifier
                    .size(44.r)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(frameColors))
                    .padding(3.r)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) { RText(profile.player.avatarItem.emoji, 24, FontWeight.Normal, C.Ink) }
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFF59E0B))
                    .padding(horizontal = 5.r, vertical = 1.r),
            ) { RText(bnNum(d.level), 10, FontWeight.Bold, Color.White) }
        }
        Spacer(Modifier.width(8.r))
        TopIconBtn("⚙️", onSettings)
        Spacer(Modifier.width(6.r))
        TopIconBtn("📩", onInbox)
        Spacer(Modifier.weight(1f))
        CurrencyPill("💎", bnNum(d.gems), Color(0xFF0284C7), onAddCurrency)
        Spacer(Modifier.width(6.r))
        CurrencyPill("🪙", bnNum(d.coins), Color(0xFFD97706), onAddCurrency)
    }
}

@Composable
private fun TopIconBtn(emoji: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.r)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.r, Color.White.copy(alpha = 0.25f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { RText(emoji, 18, FontWeight.Normal, Color.White) }
}

@Composable
private fun CurrencyPill(emoji: String, text: String, accent: Color, onAdd: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.45f))
            .border(1.r, accent.copy(alpha = 0.65f), RoundedCornerShape(50))
            .clickable(onClick = onAdd)
            .padding(start = 8.r, end = 4.r, top = 4.r, bottom = 4.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RText(emoji, 15, FontWeight.Normal, Color.White)
        Spacer(Modifier.width(4.r))
        RText(text, 14, FontWeight.Bold, Color.White)
        Spacer(Modifier.width(4.r))
        Box(
            Modifier.size(20.r).clip(CircleShape).background(Color(0xFF22C55E)),
            contentAlignment = Alignment.Center,
        ) { RText("+", 14, FontWeight.Bold, Color.White) }
    }
}

@Composable
private fun TopActionRow(gifts: Int, onFreeRewards: () -> Unit, onLuckyShot: () -> Unit, onLeaderboard: () -> Unit) {
    var secLeft by remember { mutableIntStateOf(23 * 3600 + 44 * 60) }
    LaunchedEffect(Unit) { while (secLeft > 0) { delay(1000); secLeft-- } }
    val h = secLeft / 3600
    val m = (secLeft / 60) % 60
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
        QuickCard("🪙", "ফ্রি পুরস্কার", if (gifts > 0) "নিন!" else "চেক করুন", gifts, Modifier.weight(1f), onFreeRewards)
        QuickCard("🎯", "লাকি শট", "${bnNum(h)}ঘ ${bnNum(m)}মি", 0, Modifier.weight(1f), onLuckyShot)
        QuickCard("📊", "লিডারবোর্ড", "৫দিন বাকি", 0, Modifier.weight(1f), onLeaderboard)
    }
}

@Composable
private fun QuickCard(emoji: String, title: String, sub: String, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.r))
                .background(Brush.verticalGradient(listOf(Color(0xFF8C3B20), Color(0xFF5A2110))))
                .border(1.2.r, Color(0xFFD97706).copy(alpha = 0.65f), RoundedCornerShape(14.r))
                .clickable(onClick = onClick)
                .padding(vertical = 8.r, horizontal = 6.r),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RText(emoji, 19, FontWeight.Normal, Color.White)
            RText(title, 12, FontWeight.Bold, Color.White, maxLines = 1)
            RText(sub, 11, FontWeight.Medium, Color(0xFFFDE047), maxLines = 1)
        }
        if (badge > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444))
                    .padding(horizontal = 6.r, vertical = 1.r),
            ) { RText(bnNum(badge), 10, FontWeight.Bold, Color.White) }
        }
    }
}

@Composable
private fun CollectRewardsBanner(ready: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.r))
            .background(Brush.horizontalGradient(listOf(GoldA, GoldB, GoldA)))
            .border(2.r, Color(0xFFFEF08A), RoundedCornerShape(16.r))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.r, vertical = 12.r),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        RText("🛡️", 24, FontWeight.Normal, Color.White)
        Spacer(Modifier.width(10.r))
        RText(
            if (ready > 0) "পুরস্কার নিন (${bnNum(ready)})" else "ইভেন্ট পাস ও পুরস্কার",
            19,
            FontWeight.Bold,
            Color(0xFF451A03),
        )
    }
}

@Composable
private fun SideIcon(emoji: String, label: String, badge: Int, onClick: () -> Unit) {
    Box(contentAlignment = Alignment.TopEnd) {
        Column(
            Modifier
                .size(54.r)
                .clip(RoundedCornerShape(14.r))
                .background(Color.Black.copy(alpha = 0.30f))
                .border(1.r, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.r))
                .clickable(onClick = onClick)
                .padding(4.r),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            RText(emoji, 21, FontWeight.Normal, Color.White)
            RText(label, 10, FontWeight.SemiBold, Color.White.copy(alpha = 0.9f), maxLines = 1)
        }
        if (badge > 0) {
            Box(
                Modifier.clip(CircleShape).background(Color(0xFF22C55E)).padding(horizontal = 5.r, vertical = 1.r),
            ) { RText(bnNum(badge), 10, FontWeight.Bold, Color.White) }
        }
    }
}

@Composable
private fun ModeButton(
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
            .clip(RoundedCornerShape(18.r))
            .background(Brush.horizontalGradient(listOf(a, b)))
            .border(2.r, WoodBorder.copy(alpha = 0.85f), RoundedCornerShape(18.r))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.r, vertical = 12.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            RText(mode.title, 19, FontWeight.Bold, Color.White)
            RText(mode.sub, 11, FontWeight.Medium, Color.White.copy(alpha = 0.85f), maxLines = 1)
        }
        Spacer(Modifier.width(8.r))
        if (badge != null) {
            Box(
                Modifier
                    .size(44.r)
                    .clip(RoundedCornerShape(12.r))
                    .background(Color.Black.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) { RText(badge, 24, FontWeight.Normal, Color.White) }
        } else {
            MiniCarromIcon(hasQueen, points, Modifier.size(48.r))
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
        drawCircle(Color(0xFF1F2937), w * 0.08f, Offset(w * 0.3f, h * 0.35f))
        drawCircle(Color(0xFFFDE68A), w * 0.08f, Offset(w * 0.7f, h * 0.65f))
        if (hasQueen) drawCircle(Color(0xFFDC2626), w * 0.085f, Offset(w * 0.5f, h * 0.5f))
        if (points) drawRect(Color(0xFF22C55E), Offset(w * 0.42f, h * 0.25f), Size(w * 0.16f, h * 0.16f))
    }
}

@Composable
private fun CarromBottomBar(
    selected: Int,
    equipBadge: Int,
    eventBadge: Int,
    onSelect: (Int) -> Unit,
    onBackToHub: () -> Unit,
) {
    val items = listOf(
        Triple("🏠", "হোম", 0),
        Triple("👥", "বন্ধু", 0),
        Triple("🎯", "ব্যাগ", equipBadge),
        Triple("🏆", "ইভেন্ট", eventBadge),
        Triple("🛒", "শপ", 0),
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFF2B0E07))
            .border(1.r, Color(0xFF78350F))
            .padding(vertical = 6.r, horizontal = 6.r),
        horizontalArrangement = Arrangement.spacedBy(4.r),
    ) {
        items.forEachIndexed { i, (emoji, label, badge) ->
            val on = selected == i
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.r))
                    .background(if (on) Color(0xFFF59E0B) else Color.Transparent)
                    .clickable {
                        if (i == 0 && selected == 0) onBackToHub() else onSelect(i)
                    }
                    .padding(vertical = 6.r),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RText(emoji, 18, FontWeight.Normal, Color.White)
                    RText(label, 11, FontWeight.Bold, if (on) Color(0xFF451A03) else Color.White.copy(alpha = 0.85f))
                }
                if (badge > 0) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .padding(horizontal = 5.r, vertical = 1.r),
                    ) { RText(bnNum(badge), 9, FontWeight.Bold, Color.White) }
                }
            }
        }
    }
}

@Composable
private fun FriendsTab(profile: GameProfile, onOnline: () -> Unit, onPlay: (Rival) -> Unit) {
    GameCard {
        RText("👥 বন্ধু ও অনলাইন", 21, FontWeight.Bold, C.Ink)
        RText("রুম কোড বানিয়ে বন্ধুকে দিন অথবা এক ফোনে দুজন খেলুন।", 15, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
        Spacer(Modifier.height(12.r))
        RoundButton("🌐 অনলাইন / ফ্রেন্ড কোড", TGreen, Modifier.fillMaxWidth(), onClick = onOnline)
        Spacer(Modifier.height(8.r))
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
        title = { RText("🎯 ${mode.title}", 22, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                RText(mode.sub, 15, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
                Spacer(Modifier.height(4.r))
                BotLevel.entries.forEach { lvl ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.r))
                            .background(C.CalBg)
                            .clickable { onBot(lvl) }
                            .padding(12.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RText(lvl.emoji, 22, FontWeight.Normal, C.Ink)
                        Spacer(Modifier.width(10.r))
                        RText("বট (${lvl.bn})", 17, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
                        RText("🪙 ${bnNum(lvl.coins)}", 14, FontWeight.Bold, Color(0xFFB45309))
                    }
                }
                RoundButton("🌐 অনলাইন খেলুন", TGreen, Modifier.fillMaxWidth(), onClick = onOnline)
                RoundButton("👥 এক ফোনে দুজন", Color(0xFF2563EB), Modifier.fillMaxWidth(), onClick = onLocal)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 17, FontWeight.Medium, C.StatLabel) } },
    )
}

@Composable
private fun CarromSettingsDialog(profile: GameProfile, onDismiss: () -> Unit) {
    val p = profile.player
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Sheet,
        title = { RText("⚙️ ক্যারাম সেটিংস", 20, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                SettingToggle("🔊 খেলার সাউন্ড", p.sound) { p.sound = it }
                SettingToggle("📳 ভাইব্রেশন", p.haptic) { p.haptic = it }
                SettingToggle("🧊 ২.৫D বোর্ড", p.tilt) { p.tilt = it }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { RText("ঠিক আছে", 17, FontWeight.Bold, TGreen) } },
    )
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.r))
            .background(C.CalBg)
            .clickable { onToggle(!checked) }
            .padding(horizontal = 14.r, vertical = 12.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RText(label, 17, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
        RText(if (checked) "চালু ✅" else "বন্ধ", 15, FontWeight.Bold, if (checked) TGreen else C.StatLabel)
    }
}

@Composable
private fun CarromInboxDialog(gifts: Int, passReady: Int, mythicsReady: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Sheet,
        title = { RText("📩 নোটিফিকেশন", 20, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                RText("🎁 দৈনিক/স্পিন/বক্স রেডি: ${bnNum(gifts)}টি", 16, FontWeight.Medium, C.Ink)
                RText("🎉 ইভেন্ট পাস পুরস্কার বাকি: ${bnNum(passReady)}টি", 16, FontWeight.Medium, C.Ink)
                RText("🧩 মিথিক ক্লেইম বাকি: ${bnNum(mythicsReady)}টি", 16, FontWeight.Medium, C.Ink)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 17, FontWeight.Bold, TGreen) } },
    )
}

@Composable
private fun LuckyShotDialog(profile: GameProfile, onDismiss: () -> Unit) {
    var resultMsg by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1430),
        title = { RText("🎯 লাকি শট", 22, FontWeight.Bold, Color.White) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.r)) {
                RText("বুলস-আই টার্গেটে শট মারুন — কয়েন বা জেম জিতুন!", 15, FontWeight.Normal, Color.White.copy(alpha = 0.85f), maxLines = 2, align = TextAlign.Center)
                Canvas(Modifier.size(160.r)) {
                    val c = Offset(size.width / 2, size.height / 2)
                    drawCircle(Color(0xFFEF4444), size.minDimension * 0.45f, c, style = Stroke(8f))
                    drawCircle(Color(0xFFFDE047), size.minDimension * 0.28f, c, style = Stroke(8f))
                    drawCircle(Color(0xFF22C55E), size.minDimension * 0.14f, c)
                }
                if (resultMsg.isNotEmpty()) {
                    RText(resultMsg, 18, FontWeight.Bold, Color(0xFFFDE047), align = TextAlign.Center)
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
                }) { RText("🚀 শট মারুন", 18, FontWeight.Bold, Color(0xFF4ADE80)) }
            } else {
                TextButton(onClick = onDismiss) { RText("দারুণ!", 18, FontWeight.Bold, Color(0xFF4ADE80)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 17, FontWeight.Medium, Color.White.copy(alpha = 0.7f)) } },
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
        title = { RText("📊 সাপ্তাহিক লিডারবোর্ড", 20, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                board.forEachIndexed { idx, (n, w) ->
                    val me = n == shownName
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.r))
                            .background(if (me) Color(0xFFFEF3C7) else C.CalBg)
                            .padding(horizontal = 12.r, vertical = 8.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RText("#${bnNum(idx + 1)}", 16, FontWeight.Bold, Color(0xFFB45309), Modifier.width(36.r))
                        RText(n, 16, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
                        RText("${bnNum(w)} জয়", 15, FontWeight.Bold, TGreen)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 17, FontWeight.Bold, TGreen) } },
    )
}
