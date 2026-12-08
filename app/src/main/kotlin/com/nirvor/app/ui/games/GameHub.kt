package com.nirvor.app.ui.games

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.nirvor.app.games.Economy
import com.nirvor.app.games.Hub
import com.nirvor.app.games.net.AdminConfig
import com.nirvor.app.games.net.Online
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.nirvor.app.games.EventLog
import com.nirvor.app.games.Events
import com.nirvor.app.games.GameId
import com.nirvor.app.games.Mission
import com.nirvor.app.games.PlayerProfile
import com.nirvor.app.games.Stores
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.StatLine
import com.nirvor.app.ui.tools.TGreen
import java.time.LocalDate
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.ProfileData
import com.nirvor.app.games.Slot
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.R
import com.nirvor.app.ui.r
import com.nirvor.app.ui.tools.ToolScaffold

internal val CoinInk = Color(0xFF8A5A00)
internal val GemInk = Color(0xFF6D28D9)

internal fun gameBrush(game: GameId) = Brush.linearGradient(listOf(Color(game.colorA), Color(game.colorB)))

/** More → Game Hub: the shared player (name, avatar, account), the games and the missions. Every game keeps its own level, coins, gems, store and rewards. */
@Composable
fun GameHubScreen(name: String, onBack: () -> Unit, onOpen: (GameId) -> Unit) {
    val context = LocalContext.current
    val player = remember { PlayerProfile.of(context) }
    val profiles = remember { GameId.entries.associateWith { GameProfile.of(context, it) } }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAdmin by remember { mutableStateOf(false) }
    var showHubInbox by remember { mutableStateOf(false) }
    val day = LocalDate.now().toEpochDay()
    val waiting = player.events.waiting(day)
    androidx.compose.runtime.LaunchedEffect(Online.signedIn) { AdminConfig.sync(context) }

    if (showAdmin && AdminConfig.isAdmin) {
        BackHandler { showAdmin = false }
        AdminPanelScreen { showAdmin = false }
        return
    }

    val hubInboxCount = (if (AdminConfig.hasPendingGlobalGift()) 1 else 0) + (if (AdminConfig.noticeBanner.isNotBlank()) 1 else 0)

    BackHandler(enabled = tab != 0) { tab = 0 }
    ToolScaffold(
        "Game Hub",
        "দেশি খেলা, অফলাইন ও অনলাইন",
        onBack,
        actions = {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.88f))
                    .border(1.r, C.TodayBorder, CircleShape)
                    .clickable { showHubInbox = true }
                    .padding(horizontal = 10.r, vertical = 6.r),
            ) {
                RText("🔔" + if (hubInboxCount > 0) " ${bnNum(hubInboxCount)}" else "", 15, FontWeight.Bold, C.Ink)
            }
        },
        backgroundRes = R.drawable.game_hub_bg,
    ) {
        if (AdminConfig.isAdmin) {
            RoundButton("🛡️ অ্যাডমিন প্যানেল (${AdminConfig.ADMIN_EMAIL})", Color(0xFF4F46E5), Modifier.fillMaxWidth()) {
                showAdmin = true
            }
        }
        if (AdminConfig.noticeBanner.isNotBlank()) {
            GameCard {
                RText("📢 ঘোষণা", 16, FontWeight.Bold, HubInk)
                Spacer(Modifier.height(4.r))
                RText(AdminConfig.noticeBanner, 15, FontWeight.Medium, C.Ink, maxLines = 4)
            }
        }
        if (AdminConfig.hasPendingGlobalGift()) {
            GameCard {
                RText("🎁 ${AdminConfig.globalGiftTitle.ifBlank { "অ্যাডমিন উপহার!" }}", 18, FontWeight.Bold, C.Ink)
                RText("🪙 +${bnNum(AdminConfig.globalGiftCoins)} · 💎 +${bnNum(AdminConfig.globalGiftGems)}", 15, FontWeight.SemiBold, CoinInk)
                Spacer(Modifier.height(8.r))
                RoundButton("🎁 পুরস্কার নিন", TGreen, Modifier.fillMaxWidth()) {
                    val target = profiles[GameId.Carrom] ?: profiles.values.first()
                    if (AdminConfig.claimGlobalGift(context, target)) {
                        Toast.makeText(context, "🎉 উপহার আপনার অ্যাকাউন্টে যোগ হয়েছে!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        if (AdminConfig.minVersionCode > com.nirvor.app.BuildConfig.VERSION_CODE) {
            GameCard {
                RText("📲 নতুন আপডেট এসেছে!", 18, FontWeight.Bold, C.Ink)
                if (AdminConfig.updateMsg.isNotBlank()) {
                    RText(AdminConfig.updateMsg, 14, FontWeight.Normal, C.StatLabelBn, maxLines = 3)
                }
                if (AdminConfig.updateUrl.isNotBlank()) {
                    Spacer(Modifier.height(8.r))
                    RoundButton("⬇️ আপডেট ডাউনলোড", Color(0xFF2563EB), Modifier.fillMaxWidth()) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AdminConfig.updateUrl))) }
                    }
                }
            }
        }
        HubHeader(player, profiles, name)
        HubTabs(
            listOf("🎮" to "গেম", "🎯" to "মিশন" + if (waiting > 0) " ${bnNum(waiting)}" else "", "👤" to "আমি"),
            tab,
            HubInk,
        ) { tab = it }
        when (tab) {
            0 -> GameId.entries.forEach { game -> HubCard(game, profiles.getValue(game), Events.featured(day) == game) { onOpen(game) } }
            1 -> EventsTab(player, profiles, day)
            else -> SharedProfileTab(player, profiles, name)
        }
    }

    if (showHubInbox) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showHubInbox = false },
            containerColor = C.Sheet,
            title = { RText("🔔 নোটিফিকেশন ও গিফট", 21, FontWeight.Bold, C.Ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
                    if (AdminConfig.noticeBanner.isBlank() && !AdminConfig.hasPendingGlobalGift()) {
                        RText("নতুন কোনো নোটিফিকেশন বা গিফট নেই।", 15, FontWeight.Normal, C.StatLabelBn)
                    }
                    if (AdminConfig.noticeBanner.isNotBlank()) {
                        RText("📢 ${AdminConfig.noticeBanner}", 16, FontWeight.SemiBold, HubInk, maxLines = 4)
                    }
                    if (AdminConfig.hasPendingGlobalGift()) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(Color(0xFFFEF3C7)).padding(10.r),
                            verticalArrangement = Arrangement.spacedBy(6.r),
                        ) {
                            RText("🎁 ${AdminConfig.globalGiftTitle.ifBlank { "অ্যাডমিন উপহার!" }}", 16, FontWeight.Bold, Color(0xFF92400E))
                            RText("🪙 +${bnNum(AdminConfig.globalGiftCoins)} · 💎 +${bnNum(AdminConfig.globalGiftGems)}", 14, FontWeight.SemiBold, CoinInk)
                            RoundButton("🎁 গিফট নিন", TGreen, Modifier.fillMaxWidth()) {
                                val target = profiles[GameId.Carrom] ?: profiles.values.first()
                                if (AdminConfig.claimGlobalGift(context, target)) {
                                    Toast.makeText(context, "🎉 গিফট যোগ হয়েছে!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showHubInbox = false }) { RText("বন্ধ", 17, FontWeight.Bold, TGreen) }
            },
        )
    }
}

internal val HubInk = Color(0xFF3B1D7A)
private val hubBrush = Brush.linearGradient(listOf(Color(0xFF5B2EBF), Color(0xFF2A1466)))

/** Avatar in a frame. With a game's [hub]: that game's frame, and a crown while its VIP is on. */
@Composable
internal fun FramedAvatar(player: PlayerProfile, size: Int, hub: Hub? = null) {
    val frame = hub?.frameItem ?: Hub.FRAMES.first()
    val f = frame.colors.map { Color(it) }
    val premium = frame.gems
    Box(Modifier.size(size.r), contentAlignment = Alignment.Center) {
        // premium frames turn slowly
        Box(Modifier.matchParentSize().spin(premium).clip(CircleShape).background(Brush.sweepGradient(if (f.size > 1) f + f.first() else listOf(f[0], f[0]))))
        Box(
            Modifier.matchParentSize().padding((size * 0.07f).r).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center,
        ) { RText(player.avatarItem.emoji, (size * 0.5f), FontWeight.Normal, C.Ink, if (premium) Modifier.bob(3f) else Modifier) }
        if (hub?.vip == true) RText("👑", (size * 0.3f), FontWeight.Normal, C.Ink, Modifier.align(Alignment.TopCenter).offset(y = (-size * 0.16f).r))
    }
}

@Composable
private fun HubHeader(player: PlayerProfile, profiles: Map<GameId, GameProfile>, name: String) {
    val all = profiles.values.map { it.data }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.r)).background(hubBrush).padding(20.r)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FramedAvatar(player, 88)
            Spacer(Modifier.width(16.r))
            Column(Modifier.weight(1f)) {
                RText(player.nick.ifBlank { name }.ifBlank { "খেলোয়াড়" }, 25, FontWeight.Bold, Color.White)
                Spacer(Modifier.height(4.r))
                RText(if (Online.signedIn) "🟢 ${Online.email}" else "👤 অতিথি · অনলাইনে লগইন লাগবে", 15, FontWeight.Medium, Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(8.r))
                Row(horizontalArrangement = Arrangement.spacedBy(8.r)) {
                    GlassPill("🏆 ${bnNum(all.sumOf { it.wins })} জয়")
                    GlassPill("🎮 ${bnNum(all.sumOf { it.played })} ম্যাচ")
                }
            }
        }
    }
}

/** Tabs with an emoji above a short word, so many fit a phone. */
@Composable
internal fun HubTabs(tabs: List<Pair<String, String>>, selected: Int, color: Color, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.r)).background(Color.White).padding(5.r),
        horizontalArrangement = Arrangement.spacedBy(4.r),
    ) {
        tabs.forEachIndexed { i, (emoji, label) ->
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.r))
                    .background(if (selected == i) color else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 9.r),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RText(emoji, 22, FontWeight.Normal, C.Ink)
                RText(label, 14, FontWeight.SemiBold, if (selected == i) Color.White else C.StatLabel)
            }
        }
    }
}

@Composable
private fun HubCard(game: GameId, profile: GameProfile, featured: Boolean, onOpen: () -> Unit) {
    val d = profile.data
    val hub = profile.hub
    val gifts = (if (hub.dailyReady()) 1 else 0) + (if (hub.freeSpin()) 1 else 0) + (if (hub.freeBoxIn() == 0L) 1 else 0)
    Column(
        Modifier
            .fillMaxWidth()
            .glossy3D(22.r, Color(game.colorB).copy(alpha = 0.55f), 0.28f)
            .clip(RoundedCornerShape(22.r))
            .background(gameBrush(game))
            .clickable(onClick = onOpen)
            .padding(18.r),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(72.r).clip(RoundedCornerShape(20.r)).background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) { RText(game.emoji, 36, FontWeight.Normal, Color.White, Modifier.bob(3f)) }
            Spacer(Modifier.width(14.r))
            Column(Modifier.weight(1f)) {
                RText(game.title, 24, FontWeight.Bold, Color.White)
                Spacer(Modifier.height(2.r))
                RText(game.sub, 15, FontWeight.Medium, Color.White.copy(alpha = 0.85f))
            }
            if (gifts > 0) GlassPill("🎁 ${bnNum(gifts)}")
        }
        Spacer(Modifier.height(12.r))
        Row(horizontalArrangement = Arrangement.spacedBy(8.r)) {
            GlassPill("⭐ ${bnNum(d.level)}")
            GlassPill("🪙 ${bnNum(d.coins)}")
            GlassPill("💎 ${bnNum(d.gems)}")
            if (hub.vip) GlassPill("👑") else if (featured) GlassPill("🪙×২")
        }
    }
}

@Composable
private fun EventsTab(player: PlayerProfile, profiles: Map<GameId, GameProfile>, day: Long) {
    val log = player.events
    val game = Events.featured(day)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.r)).background(gameBrush(game)).padding(22.r)) {
        RText("☀️ আজকের ইভেন্ট: ${Events.dailyName(day)}", 24, FontWeight.Bold, Color.White)
        Spacer(Modifier.height(6.r))
        RText("আজকের খেলা ${game.emoji} ${game.title}: দ্বিগুণ কয়েন", 18, FontWeight.Medium, Color.White.copy(alpha = 0.9f))
    }
    Events.daily(day).forEach { MissionCard(it, log, profiles.getValue(it.game)) }

    val week = Events.weekGame(day)
    val left = Events.weekEnd(day) - day + 1
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.r)).background(gameBrush(week)).padding(22.r)) {
        RText("🏆 সাপ্তাহিক: ${Events.weeklyName(day)}", 24, FontWeight.Bold, Color.White)
        Spacer(Modifier.height(6.r))
        RText("বাকি ${bnNum(left.toInt())} দিন · চারটা পূরণ করলে ${week.title}-এর সিন্দুক", 17, FontWeight.Medium, Color.White.copy(alpha = 0.9f), maxLines = 2)
    }
    Events.weekly(day).forEach { MissionCard(it, log, profiles.getValue(it.game)) }
    GameCard {
        var redeemText by remember { mutableStateOf("") }
        var redeeming by remember { mutableStateOf(false) }
        RText("🎟️ রিডিম কোড", 21, FontWeight.Bold, C.Ink)
        RText("অ্যাডমিনের দেওয়া গিফট কোড বসিয়ে কয়েন ও জেম নিন", 14, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(redeemText, { redeemText = it.uppercase().take(16) }, Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.r))
        SmallButton(if (redeeming) "যাচাই হচ্ছে…" else "রিডিম করুন", TGreen, !redeeming && redeemText.trim().length >= 3) {
            scope.launch {
                redeeming = true
                val res = runCatching {
                    val target = profiles[GameId.Carrom] ?: profiles.values.first()
                    AdminConfig.redeemCode(context, target, redeemText)
                }.getOrElse { "⚠️ সমস্যা হয়েছে" }
                Toast.makeText(context, res, Toast.LENGTH_LONG).show()
                if (res.startsWith("🎉")) redeemText = ""
                redeeming = false
            }
        }
    }
    GameCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RText("🎁", 36, FontWeight.Normal, C.Ink)
            Spacer(Modifier.width(14.r))
            Column(Modifier.weight(1f)) {
                RText("সাপ্তাহিক সিন্দুক", 20, FontWeight.SemiBold, C.Ink)
                RText("🪙 ${bnNum(Events.CHEST_COINS)}  💎 ${bnNum(Events.CHEST_GEMS)}", 17, FontWeight.Medium, C.StatLabel)
            }
            val taken = log.taken(Events.chestId(day))
            SmallButton(if (taken) "✔" else "নিন", TGreen, log.chestReady(day)) { log.takeChest(profiles.getValue(week)) }
        }
    }
}

@Composable
private fun MissionCard(m: Mission, log: EventLog, profile: GameProfile) {
    val now = log.of(m)
    GameCard {
        var redeemText by remember { mutableStateOf("") }
        var redeeming by remember { mutableStateOf(false) }
        RText("🎟️ রিডিম কোড", 21, FontWeight.Bold, C.Ink)
        RText("অ্যাডমিনের দেওয়া গিফট কোড বসিয়ে কয়েন ও জেম নিন", 14, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(redeemText, { redeemText = it.uppercase().take(16) }, Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.r))
        SmallButton(if (redeeming) "যাচাই হচ্ছে…" else "রিডিম করুন", TGreen, !redeeming && redeemText.trim().length >= 3) {
            scope.launch {
                redeeming = true
                val res = runCatching {
                    val target = profiles[GameId.Carrom] ?: profiles.values.first()
                    AdminConfig.redeemCode(context, target, redeemText)
                }.getOrElse { "⚠️ সমস্যা হয়েছে" }
                Toast.makeText(context, res, Toast.LENGTH_LONG).show()
                if (res.startsWith("🎉")) redeemText = ""
                redeeming = false
            }
        }
    }
    GameCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RText(m.game.emoji, 32, FontWeight.Normal, C.Ink)
            Spacer(Modifier.width(14.r))
            Column(Modifier.weight(1f)) {
                RText(m.title, 19, FontWeight.SemiBold, C.Ink, maxLines = 2)
                RText("${m.game.title} · ⭐${bnNum(m.xp)} 🪙${bnNum(m.coins)} 💎${bnNum(m.gems)}", 15, FontWeight.Medium, C.StatLabelBn)
            }
            SmallButton(if (log.taken(m.id)) "✔" else if (log.canTake(m)) "নিন" else "${bnNum(now)}/${bnNum(m.target)}", TGreen, log.canTake(m)) { log.take(m, profile) }
        }
        Spacer(Modifier.height(10.r))
        Box(Modifier.fillMaxWidth().height(9.r).clip(RoundedCornerShape(50)).background(C.CalBg)) {
            Box(Modifier.fillMaxWidth(now.toFloat() / m.target).fillMaxHeight().clip(RoundedCornerShape(50)).background(TGreen))
        }
    }
}

@Composable
private fun SharedProfileTab(player: PlayerProfile, profiles: Map<GameId, GameProfile>, name: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AccountPanel(player, HubInk, "এক অ্যাকাউন্টে পুরো অ্যাপ, অনলাইন খেলাও")
    var nick by remember { mutableStateOf(player.nick.ifBlank { name }) }
    val all = profiles.values.map { it.data }
    GameCard {
        var redeemText by remember { mutableStateOf("") }
        var redeeming by remember { mutableStateOf(false) }
        RText("🎟️ রিডিম কোড", 21, FontWeight.Bold, C.Ink)
        RText("অ্যাডমিনের দেওয়া গিফট কোড বসিয়ে কয়েন ও জেম নিন", 14, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(redeemText, { redeemText = it.uppercase().take(16) }, Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.r))
        SmallButton(if (redeeming) "যাচাই হচ্ছে…" else "রিডিম করুন", TGreen, !redeeming && redeemText.trim().length >= 3) {
            scope.launch {
                redeeming = true
                val res = runCatching {
                    val target = profiles[GameId.Carrom] ?: profiles.values.first()
                    AdminConfig.redeemCode(context, target, redeemText)
                }.getOrElse { "⚠️ সমস্যা হয়েছে" }
                Toast.makeText(context, res, Toast.LENGTH_LONG).show()
                if (res.startsWith("🎉")) redeemText = ""
                redeeming = false
            }
        }
    }
    GameCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FramedAvatar(player, 84)
            Spacer(Modifier.width(16.r))
            Column {
                RText(player.nick.ifBlank { name }.ifBlank { "খেলোয়াড়" }, 25, FontWeight.Bold, C.Ink)
                RText("মোট লেভেল ${bnNum(all.sumOf { it.level })} · জয় ${bnNum(all.sumOf { it.wins })} / ${bnNum(all.sumOf { it.played })}", 17, FontWeight.Medium, C.StatLabelBn)
            }
        }
        Spacer(Modifier.height(16.r))
        RText("ডাকনাম (অনলাইনে অন্যরা দেখবে)", 17, FontWeight.Medium, C.StatLabel)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(nick, { nick = it.take(18) }, Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.r))
        SmallButton("সেভ", TGreen, PlayerProfile.cleanNick(nick).let { it.isNotEmpty() && it != player.nick }) {
            player.rename(nick)
            scope.launch { Online.saveProfile(context, player) }
        }
    }
    GameCard {
        RText("অ্যাভাটার", 21, FontWeight.Bold, C.Ink)
        RText("নতুন অ্যাভাটার যেকোনো গেমের স্টোরে পাবেন", 15, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(10.r))
        Stores.avatars.filter { player.ownsAvatar(it.id) }.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.r)) {
                row.forEach { a ->
                    Box(
                        Modifier.size(84.r).clip(CircleShape)
                            .background(if (player.avatarItem.id == a.id) TGreen.copy(alpha = 0.2f) else C.CalBg)
                            .clickable {
                                player.adopt(emptyList(), a.id)
                                scope.launch { Online.saveProfile(context, player) }
                            },
                        contentAlignment = Alignment.Center,
                    ) { RText(a.emoji, 40, FontWeight.Normal, C.Ink) }
                }
            }
        }
    }
    profiles.forEach { (game, p) ->
        val d = p.data
        GameCard {
            RText("${game.emoji} ${game.title}", 21, FontWeight.Bold, C.Ink)
            StatLine("লেভেল / XP", "${bnNum(d.level)} / ${bnNum(d.xp)}")
            StatLine("🪙 কয়েন / 💎 জেম", "${bnNum(d.coins)} / ${bnNum(d.gems)}")
            StatLine("জয় / হার / ড্র", "${bnNum(d.wins)} / ${bnNum(d.losses)} / ${bnNum(d.draws)}")
        }
    }
    GameCard {
        var redeemText by remember { mutableStateOf("") }
        var redeeming by remember { mutableStateOf(false) }
        RText("🎟️ রিডিম কোড", 21, FontWeight.Bold, C.Ink)
        RText("অ্যাডমিনের দেওয়া গিফট কোড বসিয়ে কয়েন ও জেম নিন", 14, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(redeemText, { redeemText = it.uppercase().take(16) }, Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.r))
        SmallButton(if (redeeming) "যাচাই হচ্ছে…" else "রিডিম করুন", TGreen, !redeeming && redeemText.trim().length >= 3) {
            scope.launch {
                redeeming = true
                val res = runCatching {
                    val target = profiles[GameId.Carrom] ?: profiles.values.first()
                    AdminConfig.redeemCode(context, target, redeemText)
                }.getOrElse { "⚠️ সমস্যা হয়েছে" }
                Toast.makeText(context, res, Toast.LENGTH_LONG).show()
                if (res.startsWith("🎉")) redeemText = ""
                redeeming = false
            }
        }
    }
    GameCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RText("🔊 গেমের শব্দ", 20, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
            SmallButton(if (player.sound) "চালু" else "বন্ধ", if (player.sound) TGreen else C.Hint) { player.switchSound() }
        }
    }
    GameCard {
        var redeemText by remember { mutableStateOf("") }
        var redeeming by remember { mutableStateOf(false) }
        RText("🎟️ রিডিম কোড", 21, FontWeight.Bold, C.Ink)
        RText("অ্যাডমিনের দেওয়া গিফট কোড বসিয়ে কয়েন ও জেম নিন", 14, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(redeemText, { redeemText = it.uppercase().take(16) }, Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.r))
        SmallButton(if (redeeming) "যাচাই হচ্ছে…" else "রিডিম করুন", TGreen, !redeeming && redeemText.trim().length >= 3) {
            scope.launch {
                redeeming = true
                val res = runCatching {
                    val target = profiles[GameId.Carrom] ?: profiles.values.first()
                    AdminConfig.redeemCode(context, target, redeemText)
                }.getOrElse { "⚠️ সমস্যা হয়েছে" }
                Toast.makeText(context, res, Toast.LENGTH_LONG).show()
                if (res.startsWith("🎉")) redeemText = ""
                redeeming = false
            }
        }
    }
    GameCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                RText("🧊 ২.৫D বোর্ড", 20, FontWeight.SemiBold, C.Ink)
                RText("বোর্ড একটু হেলানো, গুটি উঁচু দেখায়", 15, FontWeight.Normal, C.StatLabelBn)
            }
            SmallButton(if (player.tilt) "চালু" else "বন্ধ", if (player.tilt) TGreen else C.Hint) { player.switchTilt() }
        }
    }
}

@Composable
internal fun GlassPill(text: String, modifier: Modifier = Modifier) {
    RText(
        text,
        17,
        FontWeight.SemiBold,
        Color.White,
        modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.2f)).padding(horizontal = 15.r, vertical = 7.r),
    )
}

/** Avatar, name, level bar, coins and gems of one game. */
@Composable
internal fun ProfileHeader(game: GameId, profile: GameProfile, name: String) {
    val d = profile.data
    val context = LocalContext.current
    val hasPrime = game == GameId.Carrom && com.nirvor.app.games.carrom.PrimePass.of(context).hasPrime
    Column(
        Modifier
            .fillMaxWidth()
            .glossy3D(24.r, Color(game.colorB).copy(alpha = 0.55f), 0.28f)
            .clip(RoundedCornerShape(24.r))
            .background(gameBrush(game))
            .padding(18.r),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FramedAvatar(profile.player, 82, profile.hub)
            Spacer(Modifier.width(16.r))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.r)) {
                    RText(name.ifBlank { "খেলোয়াড়" }, 24, FontWeight.Bold, Color.White)
                    if (hasPrime) GlassPill("👑 Prime")
                }
                Spacer(Modifier.height(6.r))
                Row(horizontalArrangement = Arrangement.spacedBy(8.r)) {
                    GlassPill("🪙 ${bnNum(d.coins)}")
                    GlassPill("💎 ${bnNum(d.gems)}")
                    GlassPill("${d.rank.emoji} ${d.rank.bn}")
                }
            }
        }
        Spacer(Modifier.height(12.r))
        XpBar(d)
    }
}

@Composable
internal fun XpBar(d: ProfileData) {
    Row(Modifier.fillMaxWidth()) {
        RText("⭐ লেভেল ${bnNum(d.level)}", 17, FontWeight.SemiBold, Color.White, Modifier.weight(1f))
        RText("${bnNum(d.xpIn)} / ${bnNum(d.xpNeed)} XP", 16, FontWeight.Medium, Color.White.copy(alpha = 0.85f))
    }
    Spacer(Modifier.height(8.r))
    Box(Modifier.fillMaxWidth().height(14.r).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.22f))) {
        Box(
            Modifier
                .fillMaxWidth((d.xpIn.toFloat() / d.xpNeed).coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(Color(0xFFFFD54A)),
        )
    }
}
