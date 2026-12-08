package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.games.BotLevel
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Hub
import com.nirvor.app.games.Slot
import com.nirvor.app.games.Stores
import com.nirvor.app.games.carrom.CarromArena
import com.nirvor.app.games.carrom.CarromMode
import com.nirvor.app.R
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

private enum class CarromSubPage { LuckyShot, FreeRewards, Leaderboard, LuckySpin, Tournament, PrimePass, WeeklyEvents }

/**
 * Carrom Home Screen built in Nirvor's own clean card design (ToolScaffold + ProfileHeader + HubTabs + GameCard)
 * with large, easy-to-read buttons and dedicated pages for every feature.
 */
@Composable
internal fun CarromHome(
    profile: GameProfile,
    shownName: String,
    onBack: () -> Unit,
    onOnline: (CarromMode, CarromArena?) -> Unit,
    onPlay: (CarromMode, Rival) -> Unit,
) {
    val context = LocalContext.current
    val game = profile.game
    val hub = profile.hub
    val d = profile.data
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0=হোম, 1=বন্ধু, 2=ব্যাগ, 3=ইভেন্ট, 4=শপ
    var arenaMode by remember { mutableStateOf<CarromMode?>(null) }
    var subPage by remember { mutableStateOf<CarromSubPage?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showInbox by remember { mutableStateOf(false) }
    var showPrimeVip by remember { mutableStateOf(false) }
    var promoDismissed by remember { mutableStateOf(false) }

    BackHandler(enabled = arenaMode != null || subPage != null || tab != 0) {
        when {
            arenaMode != null -> arenaMode = null
            subPage != null -> subPage = null
            else -> tab = 0
        }
    }

    arenaMode?.let { m ->
        CarromArenaScreen(profile, m, onBack = { arenaMode = null }) { arena ->
            arenaMode = null
            onOnline(m, arena)
        }
        return
    }

    when (subPage) {
        CarromSubPage.LuckyShot -> {
            CarromLuckyShotScreen(profile) { subPage = null }
            return
        }
        CarromSubPage.Tournament -> {
            CarromTournamentScreen(profile, shownName) { subPage = null }
            return
        }
        CarromSubPage.FreeRewards -> {
            ToolScaffold("🎁 ফ্রি পুরস্কার", "৭ দিনের দৈনিক পুরস্কার", { subPage = null }) {
                DailyCard(profile)
            }
            return
        }
        CarromSubPage.LuckySpin -> {
            var spinPrize by remember { mutableStateOf<com.nirvor.app.games.Prize?>(null) }
            ToolScaffold("🎡 লাকি স্পিন", "দিনে ১টা স্পিন একদম ফ্রি", { subPage = null }) {
                LuckySpin(profile) { spinPrize = it }
            }
            spinPrize?.let { PrizeDialog(listOf(it)) { spinPrize = null } }
            return
        }
        CarromSubPage.Leaderboard -> {
            LeaderboardPage(profile, shownName) { subPage = null }
            return
        }
        CarromSubPage.PrimePass -> {
            PrimePassScreen(profile) { subPage = null }
            return
        }
        CarromSubPage.WeeklyEvents -> {
            ToolScaffold("🏆 সাপ্তাহিক ইভেন্ট", "৭ দিনে নতুন ৫টি চ্যালেঞ্জ", { subPage = null }) {
                WeeklyEventsView(profile)
            }
            return
        }
        null -> Unit
    }

    val primePass = remember { com.nirvor.app.games.carrom.PrimePass.of(context) }
    val carromEvents = remember { com.nirvor.app.games.carrom.CarromEvents.of(context) }
    val gifts = (if (hub.dailyReady()) 1 else 0) + (if (hub.freeSpin()) 1 else 0) + (if (hub.freeBoxIn() == 0L) 1 else 0)
    val passReady = com.nirvor.app.games.carrom.PrimePass.TIERS.indices.count { primePass.isReady(it, false) || primePass.isReady(it, true) }
    val eventsReady = carromEvents.activeChallenges().count { carromEvents.isDone(it) && !carromEvents.isClaimed(it) }
    val mythicsReady = remember(d.shards, d.owned) {
        Stores.of(game).count { it.boxOnly && !profile.owns(it) && profile.shardCount(it.id) >= it.shardsNeed }
    }

    val adminGiftCount = (if (com.nirvor.app.games.net.AdminConfig.hasPendingGlobalGift()) 1 else 0) + (if (com.nirvor.app.games.net.AdminConfig.hasPendingDirectGift()) 1 else 0)
    val adminNoticeCount = if (com.nirvor.app.games.net.AdminConfig.noticeBanner.isNotBlank()) 1 else 0
    val inboxCount = gifts + passReady + mythicsReady + adminGiftCount + adminNoticeCount
    LaunchedEffect(Unit) { com.nirvor.app.games.net.AdManager.init(context) }

    ToolScaffold(
        game.title,
        game.sub,
        onBack,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.r), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.88f))
                        .border(1.r, C.TodayBorder, CircleShape)
                        .clickable { showInbox = true }
                        .padding(horizontal = 10.r, vertical = 6.r),
                ) {
                    RText("🔔" + if (inboxCount > 0) " ${bnNum(inboxCount)}" else "", 15, FontWeight.Bold, C.Ink)
                }
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.88f))
                        .border(1.r, C.TodayBorder, CircleShape)
                        .clickable { showSettings = true }
                        .padding(horizontal = 9.r, vertical = 6.r),
                ) {
                    RText("⚙️", 15, FontWeight.Bold, C.Ink)
                }
            }
        },
        backgroundRes = R.drawable.carrom_bg,
        headerFrost = true,
    ) {
        ProfileHeader(game, profile, shownName)

        CarromImageTabs(
            selected = tab,
            shopBadge = mythicsReady,
            onSelect = { tab = it },
        )

        when (tab) {
            0 -> {
                // ── Top Quick Actions (Each opens its own dedicated page) ──
                TopQuickRow(
                    dailyReady = hub.dailyReady(),
                    luckyReady = hub.luckyShotReady(),
                    onFreeRewards = { subPage = CarromSubPage.FreeRewards },
                    onLuckyShot = { subPage = CarromSubPage.LuckyShot },
                    onLeaderboard = { subPage = CarromSubPage.Leaderboard },
                )

                // ── Two Separate 3D Glossy Buttons: Prime Pass (30d) & Weekly Events (7d) ──
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.r)) {
                    Row(
                        Modifier
                            .weight(1f)
                            .glossy3D(18.r, Color(0xFF92400E).copy(alpha = 0.45f), 0.38f)
                            .clip(RoundedCornerShape(18.r))
                            .background(Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFD97706))))
                            .clickable { subPage = CarromSubPage.PrimePass }
                            .padding(horizontal = 10.r, vertical = 10.r),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        RText("👑", 22, FontWeight.Normal, C.Ink)
                        Spacer(Modifier.width(6.r))
                        Column {
                            RText("ক্যারাম পাস" + if (passReady > 0) " (${bnNum(passReady)})" else "", 15, FontWeight.Bold, Color(0xFF451A03))
                            RText("${bnNum(primePass.daysLeftInSeason())} দিন · ৫০ টায়ার", 11, FontWeight.SemiBold, Color(0xFF78350F))
                        }
                    }
                    Row(
                        Modifier
                            .weight(1f)
                            .glossy3D(18.r, Color(0xFF075985).copy(alpha = 0.45f), 0.34f)
                            .clip(RoundedCornerShape(18.r))
                            .background(Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF0369A1))))
                            .clickable { subPage = CarromSubPage.WeeklyEvents }
                            .padding(horizontal = 10.r, vertical = 10.r),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        RText("🏆", 22, FontWeight.Normal, Color.White)
                        Spacer(Modifier.width(6.r))
                        Column {
                            RText("সাপ্তাহিক ইভেন্ট" + if (eventsReady > 0) " (${bnNum(eventsReady)})" else "", 15, FontWeight.Bold, Color.White)
                            RText("${bnNum(carromEvents.daysLeftInWeek())} দিন · ৫ চ্যালেঞ্জ", 11, FontWeight.SemiBold, Color.White.copy(alpha = 0.9f))
                        }
                    }
                }

                // ── 6 Carrom Modes centered (62% width) + Spacious Left/Right Round Overlay Icons ──
                Box(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.align(Alignment.TopStart).padding(top = 6.r, start = 2.r),
                        verticalArrangement = Arrangement.spacedBy(14.r),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SideRoundIcon("🎡", "স্পিন", if (hub.freeSpin()) 1 else 0) { subPage = CarromSubPage.LuckySpin }
                        SideRoundIcon("🎬", "ফ্রি কয়েন", 0) {
                            com.nirvor.app.games.net.AdManager.showFreeCoinAd(
                                context = context,
                                onReward = { rewardCoins ->
                                    profile.gift(0, rewardCoins, 0)
                                    Toast.makeText(context, "🎉 ভিডিও দেখে 🪙 +${bnNum(rewardCoins)} কয়েন পেয়েছেন!", Toast.LENGTH_LONG).show()
                                },
                                onStatus = { msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }

                    Column(
                        Modifier.fillMaxWidth(0.58f).align(Alignment.TopCenter),
                        verticalArrangement = Arrangement.spacedBy(7.r),
                    ) {
                        ModeRow(CarromMode.DiscPool, Color(0xFF2563EB), Color(0xFF1D4ED8), hasQueen = false) { arenaMode = CarromMode.DiscPool }
                        ModeRow(CarromMode.Classic, Color(0xFF16A34A), Color(0xFF15803D), hasQueen = true) { arenaMode = CarromMode.Classic }
                        ModeRow(CarromMode.Freestyle, Color(0xFFF59E0B), Color(0xFFD97706), points = true) { arenaMode = CarromMode.Freestyle }
                        ModeRow(CarromMode.Champions, Color(0xFF0284C7), Color(0xFF0369A1), badge = "🏆") { subPage = CarromSubPage.Tournament }
                        ModeRow(CarromMode.Challenge, Color(0xFF4F46E5), Color(0xFF3730A3), badge = "⚡") { arenaMode = CarromMode.Challenge }
                        ModeRow(CarromMode.Offline, Color(0xFF0D9488), Color(0xFF0F766E), hasQueen = true) { onPlay(CarromMode.Offline, Rival.Local) }
                    }

                    Column(
                        Modifier.align(Alignment.TopEnd).padding(top = 6.r, end = 2.r),
                        verticalArrangement = Arrangement.spacedBy(14.r),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            Modifier.clickable { showPrimeVip = true },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.prime_pass_icon),
                                contentDescription = "প্রাইম পাস",
                                modifier = Modifier.size(62.r).bob(3f),
                                contentScale = ContentScale.Fit,
                            )
                            Spacer(Modifier.height(2.r))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFFFDE047))
                                    .border(1.r, Color(0xFF92400E), RoundedCornerShape(50))
                                    .padding(horizontal = 7.r, vertical = 1.r),
                            ) { RText("প্রাইম", 10, FontWeight.Bold, Color(0xFF451A03)) }
                        }
                        SideRoundIcon("📩", "ইনবক্স", inboxCount) { showInbox = true }
                    }
                }
            }
            1 -> FriendsTab(profile, onOnline = { onOnline(CarromMode.Classic, null) }) { onPlay(CarromMode.Classic, it) }
            2 -> GameInventory(profile)
            else -> GameStore(profile)
        }
    }

    if (showSettings) CarromSettingsDialog(profile) { showSettings = false }
    if (showInbox) CarromInboxDialog(profile, gifts, passReady, mythicsReady) { showInbox = false }
    if (showPrimeVip) {
        AlertDialog(
            onDismissRequest = { showPrimeVip = false },
            containerColor = C.Sheet,
            title = { RText("👑 প্রাইম পাস (VIP)", 22, FontWeight.Bold, C.Ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                    RText("⏳ শীঘ্রই আসছে! প্রাইম মেম্বারদের জন্য থাকছে:", 15, FontWeight.Bold, Color(0xFFB45309))
                    RText("🎁 প্রতিদিন ফ্রি +২০০ কয়েন ও +৫ জেম", 14, FontWeight.Medium, C.Ink)
                    RText("🪙 প্রতি ম্যাচে +৫০% বাড়তি কয়েন ও XP", 14, FontWeight.Medium, C.Ink)
                    RText("👑 গোল্ডেন প্রোফাইল ফ্রেম ও VIP ব্যাজ", 14, FontWeight.Medium, C.Ink)
                    RText("🎯 দিনে ২ বার ফ্রি লাকি শট ও দ্রুত বক্স", 14, FontWeight.Medium, C.Ink)
                    RText("🛒 স্টোরে সব আইটেমে স্পেশাল ডিসকাউন্ট", 14, FontWeight.Medium, C.Ink)
                }
            },
            confirmButton = { TextButton(onClick = { showPrimeVip = false }) { RText("ঠিক আছে", 17, FontWeight.Bold, TGreen) } },
        )
    }

    val promoItem = if (!promoDismissed) com.nirvor.app.games.net.AdminConfig.latestPromoItem(context) else null
    val promoEvent = if (!promoDismissed && promoItem == null) com.nirvor.app.games.net.AdminConfig.latestPromoEvent(context) else null

    if (promoItem != null) {
        val effPrice = com.nirvor.app.games.net.AdminConfig.effectivePrice(promoItem.toStoreItem())
        AlertDialog(
            onDismissRequest = {
                com.nirvor.app.games.net.AdminConfig.markPromoSeen(context, promoItem.id)
                promoDismissed = true
            },
            containerColor = C.Sheet,
            title = { RText("✨ নতুন স্টোর আইটেম!", 22, FontWeight.Bold, C.Ink) },
            text = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.r)) {
                    AdminImagePreview(promoItem.imageUrl, Modifier.size(130.r).bob(4f), ContentScale.Fit)
                    RText(promoItem.name, 20, FontWeight.Bold, C.Ink)
                    RText("🎯 Aim ${bnNum(promoItem.aim)} · 💪 Force ${bnNum(promoItem.force)} · ⏱️ Time ${bnNum(promoItem.time)}", 13, FontWeight.SemiBold, Color(0xFFB45309))
                    RText("দাম: ${if (promoItem.gems) "💎" else "🪙"} ${bnNum(effPrice)}", 18, FontWeight.Bold, TGreen)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    com.nirvor.app.games.net.AdminConfig.markPromoSeen(context, promoItem.id)
                    promoDismissed = true
                    tab = 3
                }) { RText("🛒 স্টোরে দেখুন", 17, FontWeight.Bold, TGreen) }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.nirvor.app.games.net.AdminConfig.markPromoSeen(context, promoItem.id)
                    promoDismissed = true
                }) { RText("পরে দেখব", 16, FontWeight.Medium, C.StatLabel) }
            },
        )
    } else if (promoEvent != null) {
        AlertDialog(
            onDismissRequest = {
                com.nirvor.app.games.net.AdminConfig.markPromoSeen(context, promoEvent.id)
                promoDismissed = true
            },
            containerColor = C.Sheet,
            title = { RText("⚡ নতুন ফ্ল্যাশ ইভেন্ট!", 22, FontWeight.Bold, Color(0xFF7C3AED)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                    RText(promoEvent.title, 19, FontWeight.Bold, C.Ink)
                    RText(promoEvent.desc, 15, FontWeight.Normal, C.StatLabelBn, maxLines = 3)
                    RText("🎁 পুরস্কার: 🪙 +${bnNum(promoEvent.coins)} · 💎 +${bnNum(promoEvent.gems)}", 16, FontWeight.Bold, TGreen)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    com.nirvor.app.games.net.AdminConfig.markPromoSeen(context, promoEvent.id)
                    promoDismissed = true
                    subPage = CarromSubPage.WeeklyEvents
                }) { RText("🏆 ইভেন্টে যান", 17, FontWeight.Bold, TGreen) }
            },
            dismissButton = {
                TextButton(onClick = {
                    com.nirvor.app.games.net.AdminConfig.markPromoSeen(context, promoEvent.id)
                    promoDismissed = true
                }) { RText("বন্ধ", 16, FontWeight.Medium, C.StatLabel) }
            },
        )
    }
}

@Composable
private fun CarromImageTabs(selected: Int, shopBadge: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("হোম", "বন্ধু", "ব্যাগ", "শপ")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.r)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1968f / 326f)
                .clip(RoundedCornerShape(22.r)),
        ) {
            Image(
                painter = painterResource(R.drawable.carrom_tab_bar),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
            )
            Row(Modifier.fillMaxSize().padding(horizontal = 8.r, vertical = 5.r)) {
                labels.indices.forEach { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 2.r)
                            .clip(RoundedCornerShape(16.r))
                            .then(
                                if (selected == i && i != 0) {
                                    Modifier
                                        .background(Color(0xFFF59E0B).copy(alpha = 0.16f))
                                        .border(2.5.r, Color(0xFFFACC15), RoundedCornerShape(16.r))
                                } else if (selected == 0 && i == 0) {
                                    Modifier.border(2.r, Color(0xFFFDE047).copy(alpha = 0.65f), RoundedCornerShape(16.r))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelect(i) },
                    ) {
                        if (i == 3 && shopBadge > 0) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.r)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22C55E))
                                    .padding(horizontal = 6.r, vertical = 1.r),
                            ) { RText(bnNum(shopBadge), 11, FontWeight.Bold, Color.White) }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.r)) {
            labels.forEachIndexed { i, label ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    RText(
                        label,
                        13,
                        if (selected == i) FontWeight.Bold else FontWeight.SemiBold,
                        if (selected == i) Color(0xFF5B2610) else Color(0xFF475569),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopQuickRow(dailyReady: Boolean, luckyReady: Boolean, onFreeRewards: () -> Unit, onLuckyShot: () -> Unit, onLeaderboard: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.r)) {
        QuickTile(R.drawable.quick_tile_reward, "ফ্রি পুরস্কার", if (dailyReady) "নিন!" else "চেক", if (dailyReady) 1 else 0, Modifier.weight(1f), onFreeRewards)
        QuickTile(R.drawable.quick_tile_luckyshot, "লাকি শট", if (luckyReady) "রেডি! ১ শট" else "কাল আবার", if (luckyReady) 1 else 0, Modifier.weight(1f), onLuckyShot)
        QuickTile(R.drawable.quick_tile_leaderboard, "লিডারবোর্ড", "সাপ্তাহিক", 0, Modifier.weight(1f), onLeaderboard)
    }
}

@Composable
private fun SideRoundIcon(emoji: String, label: String, badge: Int, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box {
            Box(
                Modifier
                    .size(60.r)
                    .glossy3D(30.r, Color(0xFF92400E).copy(alpha = 0.4f), 0.5f)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFEF3C7))))
                    .border(1.5.r, Color(0xFFF59E0B), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                RText(emoji, 28, FontWeight.Normal, C.Ink)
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
        Spacer(Modifier.height(2.r))
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 7.r, vertical = 2.r),
        ) {
            RText(label, 11, FontWeight.Bold, Color.White)
        }
    }
}

@Composable
private fun QuickTile(iconRes: Int, title: String, sub: String, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .glossy3D(16.r, Color(0xFF94A3B8).copy(alpha = 0.25f), 0.55f)
                .clip(RoundedCornerShape(16.r))
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF1F5F9))))
                .border(1.r, C.TodayBorder, RoundedCornerShape(16.r))
                .clickable(onClick = onClick)
                .padding(vertical = 8.r, horizontal = 4.r),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = title,
                modifier = Modifier.height(48.r).fillMaxWidth(),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.height(3.r))
            RText(title, 13, FontWeight.Bold, C.Ink, maxLines = 1)
            RText(sub, 11, FontWeight.SemiBold, Color(0xFFD97706), maxLines = 1)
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

private fun modeBannerRes(mode: CarromMode): Int = when (mode) {
    CarromMode.DiscPool -> R.drawable.mode_banner_discpool
    CarromMode.Classic -> R.drawable.mode_banner_classic
    CarromMode.Freestyle -> R.drawable.mode_banner_freestyle
    CarromMode.Champions -> R.drawable.mode_banner_champions
    CarromMode.Challenge -> R.drawable.mode_banner_challenge
    CarromMode.Offline -> R.drawable.mode_banner_offline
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
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(845f / 210f)
            .clip(RoundedCornerShape(22.r))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Image(
            painter = painterResource(modeBannerRes(mode)),
            contentDescription = mode.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        Column(Modifier.fillMaxWidth(0.62f).padding(start = 12.r, end = 4.r)) {
            RText(mode.title, 16, FontWeight.Bold, Color.White)
            RText(mode.sub, 10, FontWeight.Medium, Color.White.copy(alpha = 0.92f), maxLines = 1)
        }
    }
}

@Composable
private fun ShortcutTile(emoji: String, label: String, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .glossy3D(16.r, Color(0xFF94A3B8).copy(alpha = 0.25f), 0.45f)
                .clip(RoundedCornerShape(16.r))
                .background(Brush.verticalGradient(listOf(Color(0xFFF8FAFC), C.CalBg)))
                .border(1.r, C.TodayBorder, RoundedCornerShape(16.r))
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
private fun MiniCarromIcon(mode: CarromMode, modifier: Modifier) {
    val (frameCol, cornerCol, surfaceCol) = when (mode) {
        CarromMode.DiscPool -> Triple(Color(0xFF1E3A8A), Color(0xFF38BDF8), Color(0xFFF3D7A5))
        CarromMode.Classic -> Triple(Color(0xFF5B2610), Color(0xFFF59E0B), Color(0xFFF6DFB6))
        CarromMode.Freestyle -> Triple(Color(0xFF78350F), Color(0xFF22C55E), Color(0xFFF5DEAF))
        CarromMode.Champions -> Triple(Color(0xFF0F172A), Color(0xFFFACC15), Color(0xFFE2E8F0))
        CarromMode.Challenge -> Triple(Color(0xFF450A0A), Color(0xFFC084FC), Color(0xFFFDE6C4))
        CarromMode.Offline -> Triple(Color(0xFF134E4A), Color(0xFF2DD4BF), Color(0xFFF3E2C7))
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // 3D drop shadow + rounded wooden frame
            drawRoundRect(Color.Black.copy(alpha = 0.32f), Offset(0f, h * 0.08f), Size(w, h), CornerRadius(w * 0.22f))
            drawRoundRect(frameCol, Offset.Zero, Size(w, h * 0.94f), CornerRadius(w * 0.22f))
            // Corner bumpers
            val b = w * 0.2f
            drawRoundRect(cornerCol, Offset(w * 0.04f, h * 0.04f), Size(b, b * 0.45f), CornerRadius(b * 0.22f))
            drawRoundRect(cornerCol, Offset(w * 0.96f - b, h * 0.04f), Size(b, b * 0.45f), CornerRadius(b * 0.22f))
            drawRoundRect(cornerCol, Offset(w * 0.04f, h * 0.90f - b * 0.45f), Size(b, b * 0.45f), CornerRadius(b * 0.22f))
            drawRoundRect(cornerCol, Offset(w * 0.96f - b, h * 0.90f - b * 0.45f), Size(b, b * 0.45f), CornerRadius(b * 0.22f))
            // Playing surface
            val pad = w * 0.12f
            drawRoundRect(surfaceCol, Offset(pad, pad), Size(w - pad * 2, h * 0.94f - pad * 2), CornerRadius(w * 0.1f))
            // 4 corner pockets
            val pr = w * 0.055f
            for (px in floatArrayOf(pad + pr * 0.9f, w - pad - pr * 0.9f)) {
                for (py in floatArrayOf(pad + pr * 0.9f, h * 0.94f - pad - pr * 0.9f)) {
                    drawCircle(Color(0xFF111827), pr, Offset(px, py))
                }
            }
            // Inner baseline & center ring
            drawCircle(frameCol.copy(alpha = 0.35f), w * 0.16f, Offset(w / 2, h * 0.47f), style = Stroke(w * 0.022f))
            // 3D coins + striker
            drawCircle(Color(0xFF1F2937), w * 0.075f, Offset(w * 0.36f, h * 0.36f))
            drawCircle(Color(0xFF4B5563), w * 0.045f, Offset(w * 0.35f, h * 0.35f))
            drawCircle(Color(0xFFFEF3C7), w * 0.075f, Offset(w * 0.64f, h * 0.58f))
            drawCircle(Color(0xFFD97706), w * 0.075f, Offset(w * 0.64f, h * 0.58f), style = Stroke(w * 0.015f))
            if (mode == CarromMode.Classic) {
                drawCircle(Color(0xFFDC2626), w * 0.08f, Offset(w * 0.5f, h * 0.47f))
                drawCircle(Color(0xFFFCA5A5), w * 0.035f, Offset(w * 0.49f, h * 0.46f))
            }
            // Striker on bottom baseline
            drawCircle(Color(0xFF7C3AED), w * 0.09f, Offset(w * 0.5f, h * 0.72f))
            drawCircle(Color.White, w * 0.045f, Offset(w * 0.5f, h * 0.72f))
        }
        if (mode == CarromMode.Champions) {
            RText("🏆", 26, FontWeight.Normal, Color.White)
        } else if (mode == CarromMode.Challenge) {
            RText("⚡", 26, FontWeight.Normal, Color(0xFFFDE047))
        }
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
private fun CarromInboxDialog(profile: GameProfile, gifts: Int, passReady: Int, mythicsReady: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Sheet,
        title = { RText("🔔 নোটিফিকেশন ও গিফট", 21, FontWeight.Bold, C.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                if (com.nirvor.app.games.net.AdminConfig.noticeBanner.isNotBlank()) {
                    RText("📢 ${com.nirvor.app.games.net.AdminConfig.noticeBanner}", 16, FontWeight.SemiBold, Color(0xFF3B1D7A), maxLines = 4)
                }
                if (com.nirvor.app.games.net.AdminConfig.hasPendingDirectGift()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(Color(0xFFDCFCE7)).padding(10.r),
                        verticalArrangement = Arrangement.spacedBy(6.r),
                    ) {
                        RText("🎁 অ্যাডমিন স্পেশাল গিফট!", 16, FontWeight.Bold, Color(0xFF166534))
                        RText("🪙 +${bnNum(com.nirvor.app.games.net.AdminConfig.directGiftCoins)} · 💎 +${bnNum(com.nirvor.app.games.net.AdminConfig.directGiftGems)}", 14, FontWeight.SemiBold, Color(0xFF15803D))
                        RoundButton("🎁 গিফট নিন", TGreen, Modifier.fillMaxWidth()) {
                            if (com.nirvor.app.games.net.AdminConfig.claimDirectGift(context, profile)) {
                                Toast.makeText(context, "🎉 গিফট যোগ হয়েছে!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                if (com.nirvor.app.games.net.AdminConfig.hasPendingGlobalGift()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(Color(0xFFFEF3C7)).padding(10.r),
                        verticalArrangement = Arrangement.spacedBy(6.r),
                    ) {
                        RText("🎁 ${com.nirvor.app.games.net.AdminConfig.globalGiftTitle.ifBlank { "অ্যাডমিন গিফট" }}", 16, FontWeight.Bold, Color(0xFF92400E))
                        RText("🪙 +${bnNum(com.nirvor.app.games.net.AdminConfig.globalGiftCoins)} · 💎 +${bnNum(com.nirvor.app.games.net.AdminConfig.globalGiftGems)}", 14, FontWeight.SemiBold, Color(0xFFB45309))
                        RoundButton("🎁 গিফট নিন", TGreen, Modifier.fillMaxWidth()) {
                            if (com.nirvor.app.games.net.AdminConfig.claimGlobalGift(context, profile)) {
                                Toast.makeText(context, "🎉 গিফট যোগ হয়েছে!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                RText("🎁 দৈনিক/স্পিন/বক্স রেডি: ${bnNum(gifts)}টি", 16, FontWeight.Medium, C.Ink)
                RText("🎉 ক্যারাম পাস পুরস্কার বাকি: ${bnNum(passReady)}টি", 16, FontWeight.Medium, C.Ink)
                RText("🧩 মিথিক ক্লেইম বাকি: ${bnNum(mythicsReady)}টি", 16, FontWeight.Medium, C.Ink)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { RText("বন্ধ", 18, FontWeight.Bold, TGreen) } },
    )
}

@Composable
private fun LeaderboardPage(profile: GameProfile, shownName: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val d = profile.data
    var remote by remember { mutableStateOf<List<com.nirvor.app.games.net.Online.LeaderboardRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(profile.game) {
        remote = com.nirvor.app.games.net.Online.fetchLeaderboard(context, profile.game)
        loading = false
    }

    val rows = remember(remote, d.wins, d.rp, shownName) {
        if (remote.isNotEmpty()) {
            remote.map { Triple(it.avatar + " " + it.nick, it.rp, it.wins) }
        } else {
            listOf(
                Triple("🦁 তানভীর", 480, 42),
                Triple("😎 রাফি", 320, 31),
                Triple("🦅 নুসরাত", 250, 24),
                Triple(profile.player.avatarItem.emoji + " " + shownName, d.rp, d.wins),
                Triple("🐯 সাকিব", 160, 12),
                Triple("🙂 মিম", 120, 9),
                Triple("🐺 জয়", 95, 5),
            ).sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenByDescending { it.third })
        }
    }

    ToolScaffold("📊 সাপ্তাহিক লিডারবোর্ড", "গ্লোবাল র‍্যাংক ও স্কোর", onBack) {
        GameCard {
            RText("আপনার র‍্যাংক ও অবস্থান", 20, FontWeight.Bold, C.Ink)
            Spacer(Modifier.height(6.r))
            val rk = d.rank
            RText("${rk.emoji} ${rk.bn} · ${bnNum(d.rp)} RP · মোট জয় ${bnNum(d.wins)} · স্ট্রিক ${bnNum(d.bestStreak)}", 16, FontWeight.SemiBold, Color(rk.color), maxLines = 2)
        }
        GameCard {
            RText(if (remote.isNotEmpty()) "🌐 গ্লোবাল র‍্যাংকিং (Top ${bnNum(rows.size)})" else "🏆 র‍্যাংকিং তালিকা", 20, FontWeight.Bold, C.Ink)
            Spacer(Modifier.height(10.r))
            if (loading) {
                RText("লোড হচ্ছে…", 16, FontWeight.Medium, C.Hint)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                    rows.forEachIndexed { idx, (n, rp, w) ->
                        val me = n.endsWith(" $shownName")
                        val tier = com.nirvor.app.games.RankTier.of(rp)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.r))
                                .background(if (me) Color(0xFFFEF3C7) else C.CalBg)
                                .border(1.r, if (me) Color(0xFFF59E0B) else Color.Transparent, RoundedCornerShape(14.r))
                                .padding(horizontal = 14.r, vertical = 12.r),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RText("#${bnNum(idx + 1)}", 18, FontWeight.Bold, Color(0xFFB45309), Modifier.width(42.r))
                            Column(Modifier.weight(1f)) {
                                RText(n + if (me) " (আপনি)" else "", 17, FontWeight.SemiBold, C.Ink)
                                RText("${tier.emoji} ${tier.bn} · ${bnNum(rp)} RP", 13, FontWeight.Medium, Color(tier.color))
                            }
                            RText("${bnNum(w)} জয়", 16, FontWeight.Bold, TGreen)
                        }
                    }
                }
            }
        }
    }
}
