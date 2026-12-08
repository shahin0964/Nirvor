package com.nirvor.app.ui.games

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.nirvor.app.games.GameId
import com.nirvor.app.games.Rarity
import com.nirvor.app.games.Slot
import com.nirvor.app.games.Stores
import com.nirvor.app.games.carrom.CarromArenas
import com.nirvor.app.games.net.AdminConfig
import com.nirvor.app.games.net.CustomFlashEvent
import com.nirvor.app.games.net.CustomStoreItem
import com.nirvor.app.games.net.Online
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import kotlinx.coroutines.launch

private val AdmBg = Color(0xFF0B1120)
private val AdmCard = Color(0xFF1E293B)
private val AdmCardAlt = Color(0xFF0F172A)
private val AdmBorder = Color(0xFF334155)
private val AdmGold = Color(0xFFFACC15)
private val AdmIndigo = Color(0xFF6366F1)
private val AdmGreen = Color(0xFF10B981)
private val AdmRed = Color(0xFFEF4444)
private val AdmMuted = Color(0xFF94A3B8)

@Composable
internal fun AdminImagePreview(url: String, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    val context = LocalContext.current
    var bmp by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isNotBlank()) bmp = AdminConfig.loadBitmap(context, url)
    }
    bmp?.let {
        Image(it.asImageBitmap(), null, modifier, contentScale = contentScale)
    }
}

@Composable
internal fun AdminPanelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    if (!AdminConfig.isAdmin) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var tab by remember { mutableIntStateOf(0) }
    var selectedGame by remember { mutableStateOf(GameId.Carrom) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { AdminConfig.sync(context) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF090D16), AdmBg, Color(0xFF111827))))
            .navigationBarsPadding(),
    ) {
        // Premium Command Header (with statusBarsPadding so it never overlaps phone clock/icons)
        Row(
            Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(Color(0xFF1E1B4B), Color(0xFF0F172A))))
                .statusBarsPadding()
                .padding(horizontal = 16.r, vertical = 12.r),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.r)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(1.r, Color.White.copy(alpha = 0.2f), CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { RText("‹", 24, FontWeight.Bold, Color.White) }
            Spacer(Modifier.width(12.r))
            Column(Modifier.weight(1f)) {
                RText("🛡️ NIRVOR COMMAND CENTER", 17, FontWeight.Bold, AdmGold)
                RText(AdminConfig.ADMIN_EMAIL, 12, FontWeight.Medium, AdmMuted)
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (AdminConfig.maintenanceMode) AdmRed.copy(alpha = 0.2f) else AdmGreen.copy(alpha = 0.2f))
                    .border(1.r, if (AdminConfig.maintenanceMode) AdmRed else AdmGreen, RoundedCornerShape(50))
                    .padding(horizontal = 10.r, vertical = 4.r),
            ) {
                RText(if (AdminConfig.maintenanceMode) "🔧 অফলাইন" else "🟢 লাইভ", 11, FontWeight.Bold, Color.White)
            }
        }

        // KPI Pill Strip
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.r, vertical = 10.r),
            horizontalArrangement = Arrangement.spacedBy(8.r),
        ) {
            KpiPill("ছাড়", "${bnNum(AdminConfig.storeDiscountPct)}%", AdmGold, Modifier.weight(1f))
            KpiPill("কয়েন/XP", "${bnNum(AdminConfig.coinMultiplier)}x / ${bnNum(AdminConfig.xpMultiplier)}x", AdmGreen, Modifier.weight(1f))
            KpiPill("কাস্টম", "${bnNum(AdminConfig.customStoreItems.size)} স্কিন", Color(0xFF38BDF8), Modifier.weight(1f))
            KpiPill("ইভেন্ট", "${bnNum(AdminConfig.customFlashEvents.count { it.active })} চালু", Color(0xFFC084FC), Modifier.weight(1f))
        }

        // Per-Game Selector Strip (separate admin panel controls for every game)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.r, vertical = 2.r),
            horizontalArrangement = Arrangement.spacedBy(8.r),
        ) {
            GameId.entries.forEach { g ->
                val activeG = selectedGame == g
                val isOff = g.name in AdminConfig.disabledGames
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (activeG) AdmGold else AdmCard)
                        .border(1.r, if (isOff) AdmRed else if (activeG) AdmGold else AdmBorder, RoundedCornerShape(50))
                        .clickable { selectedGame = g }
                        .padding(horizontal = 12.r, vertical = 6.r),
                ) {
                    RText("${g.emoji} ${g.title}${if (isOff) " 🔧" else ""}", 12, FontWeight.Bold, if (activeG) Color(0xFF0F172A) else Color.White)
                }
            }
        }

        // Sleek Scrollable Tabs
        val tabs = listOf("📊 ড্যাশবোর্ড", "🏟️ এরিনা", "🛒 স্টোর", "🏆 ফ্ল্যাশ ইভেন্ট", "🎟️ কোড", "🛡️ প্লেয়ার")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.r, vertical = 4.r),
            horizontalArrangement = Arrangement.spacedBy(8.r),
        ) {
            tabs.forEachIndexed { idx, label ->
                val on = tab == idx
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.r))
                        .background(if (on) Brush.horizontalGradient(listOf(AdmIndigo, Color(0xFF4F46E5))) else Brush.horizontalGradient(listOf(AdmCard, AdmCard)))
                        .border(1.r, if (on) AdmGold.copy(alpha = 0.7f) else AdmBorder, RoundedCornerShape(14.r))
                        .clickable { tab = idx }
                        .padding(horizontal = 14.r, vertical = 9.r),
                ) {
                    RText(label, 13, if (on) FontWeight.Bold else FontWeight.Medium, if (on) Color.White else AdmMuted)
                }
            }
        }

        Spacer(Modifier.height(6.r))
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.r, vertical = 8.r),
            verticalArrangement = Arrangement.spacedBy(14.r),
        ) {
            when (tab) {
                0 -> AdminNoticeEventsTab(selectedGame, busy) { busy = it }
                1 -> AdminArenasTab(busy) { busy = it }
                2 -> AdminStoreTab(selectedGame, busy) { busy = it }
                3 -> AdminFlashEventsTab(busy) { busy = it }
                4 -> AdminRedeemTab(busy) { busy = it }
                else -> AdminModerationTab(selectedGame, busy) { busy = it }
            }
            Spacer(Modifier.height(20.r))
        }
    }
}

@Composable
private fun KpiPill(title: String, value: String, accent: Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.r))
            .background(AdmCard)
            .border(1.r, AdmBorder, RoundedCornerShape(14.r))
            .padding(vertical = 8.r, horizontal = 6.r),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RText(title, 10, FontWeight.Medium, AdmMuted)
        RText(value, 13, FontWeight.Bold, accent, maxLines = 1)
    }
}

@Composable
private fun AdminCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.r))
            .background(AdmCard)
            .border(1.r, AdmBorder, RoundedCornerShape(20.r))
            .padding(16.r),
        content = content,
    )
}

@Composable
private fun AdminField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    number: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = singleLine,
        textStyle = LocalTextStyle.current.copy(color = Color.White),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        label = { RText(label, 12, FontWeight.Medium, AdmMuted) },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AdmGold,
            unfocusedBorderColor = AdmBorder,
            focusedContainerColor = AdmCardAlt,
            unfocusedContainerColor = AdmCardAlt,
            cursorColor = AdmGold,
        ),
        shape = RoundedCornerShape(12.r),
    )
}

@Composable
private fun AdminButton(text: String, bg: Color, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(14.r))
            .background(if (enabled) bg else AdmBorder)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.r, vertical = 12.r),
        contentAlignment = Alignment.Center,
    ) {
        RText(text, 14, FontWeight.Bold, if (enabled) Color.White else AdmMuted)
    }
}

@Composable
private fun AdminSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        RText(label, 14, FontWeight.SemiBold, Color.White)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = AdmGold, checkedTrackColor = AdmIndigo, uncheckedTrackColor = AdmCardAlt),
        )
    }
}

@Composable
private fun AdminNoticeEventsTab(selectedGame: GameId, busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notice by remember(AdminConfig.noticeBanner) { mutableStateOf(AdminConfig.noticeBanner) }
    var maint by remember(AdminConfig.maintenanceMode) { mutableStateOf(AdminConfig.maintenanceMode) }
    var gameMaint by remember(selectedGame, AdminConfig.disabledGames) { mutableStateOf(selectedGame.name in AdminConfig.disabledGames) }
    var maintMsg by remember(AdminConfig.maintenanceMsg) { mutableStateOf(AdminConfig.maintenanceMsg) }
    var discount by remember(AdminConfig.storeDiscountPct) { mutableStateOf(AdminConfig.storeDiscountPct.toString()) }
    var coinX2 by remember(AdminConfig.coinMultiplier) { mutableStateOf(AdminConfig.coinMultiplier >= 2) }
    var xpX2 by remember(AdminConfig.xpMultiplier) { mutableStateOf(AdminConfig.xpMultiplier >= 2) }
    var boxHrs by remember(AdminConfig.freeBoxHours) { mutableStateOf(AdminConfig.freeBoxHours.toString()) }
    var spinX by remember(AdminConfig.spinMultiplier) { mutableStateOf(AdminConfig.spinMultiplier.toString()) }
    var adsOn by remember(AdminConfig.adsEnabled) { mutableStateOf(AdminConfig.adsEnabled) }
    var adTest by remember(AdminConfig.adTestMode) { mutableStateOf(AdminConfig.adTestMode) }
    var adCoins by remember(AdminConfig.adRewardCoins) { mutableStateOf(AdminConfig.adRewardCoins.toString()) }
    var pTitle by remember(AdminConfig.posterTitle) { mutableStateOf(AdminConfig.posterTitle) }
    var pUrl by remember(AdminConfig.posterUrl) { mutableStateOf(AdminConfig.posterUrl) }
    var minVer by remember(AdminConfig.minVersionCode) { mutableStateOf(AdminConfig.minVersionCode.toString()) }
    var updMsg by remember(AdminConfig.updateMsg) { mutableStateOf(AdminConfig.updateMsg) }
    var updUrl by remember(AdminConfig.updateUrl) { mutableStateOf(AdminConfig.updateUrl) }

    var giftTitle by remember { mutableStateOf(AdminConfig.globalGiftTitle.ifBlank { "অ্যাডমিন উপহার!" }) }
    var giftCoins by remember { mutableStateOf("500") }
    var giftGems by remember { mutableStateOf("10") }

    AdminCard {
        RText("📢 লাইভ কন্ট্রোল ও বোনাস", 17, FontWeight.Bold, AdmGold)
        Spacer(Modifier.height(10.r))
        AdminField(notice, { notice = it }, "লাইভ নোটিশ ব্যানার (ফাঁকা = বন্ধ)", Modifier.fillMaxWidth(), singleLine = false)
        Spacer(Modifier.height(8.r))
        AdminSwitchRow("🔧 পুরো অ্যাপ মেইনটেন্যান্স মোড", maint) { maint = it }
        AdminSwitchRow("🔒 শুধু ${selectedGame.title} মেইনটেন্যান্স", gameMaint) { gameMaint = it }
        if (maint || gameMaint) {
            AdminField(maintMsg, { maintMsg = it }, "মেইনটেন্যান্স মেসেজ", Modifier.fillMaxWidth(), singleLine = false)
            Spacer(Modifier.height(6.r))
        }
        AdminSwitchRow("🪙 2x কয়েন ইভেন্ট", coinX2) { coinX2 = it }
        AdminSwitchRow("⭐ 2x XP ইভেন্ট", xpX2) { xpX2 = it }
        AdminSwitchRow("🎬 AdMob ফ্রি কয়েন অ্যাড চালু", adsOn) { adsOn = it }
        if (adsOn) {
            AdminSwitchRow("🧪 AdMob টেস্ট অ্যাড মোড", adTest) { adTest = it }
            AdminField(adCoins, { adCoins = it.filter(Char::isDigit).take(4) }, "প্রতি ভিডিও অ্যাডে কয়েন", Modifier.fillMaxWidth(), number = true)
            Spacer(Modifier.height(6.r))
        }
        Spacer(Modifier.height(8.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            AdminField(discount, { discount = it.filter(Char::isDigit).take(2) }, "স্টোর ছাড় (%)", Modifier.weight(1f), number = true)
            AdminField(boxHrs, { boxHrs = it.filter(Char::isDigit).take(2) }, "বক্স সময় (ঘণ্টা)", Modifier.weight(1f), number = true)
            AdminField(spinX, { spinX = it.filter(Char::isDigit).take(1) }, "স্পিন গুণ (1-3)", Modifier.weight(1f), number = true)
        }
        Spacer(Modifier.height(10.r))
        RText("🖼️ হোম অফার পোস্টার ব্যানার", 15, FontWeight.Bold, Color(0xFF38BDF8))
        Spacer(Modifier.height(6.r))
        AdminField(pTitle, { pTitle = it }, "পোস্টার শিরোনাম", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        AdminField(pUrl, { pUrl = it }, "পোস্টার ইমেজ URL (ফাঁকা = বন্ধ)", Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.r))
        RText("📲 অ্যাপ আপডেট নোটিশ", 15, FontWeight.Bold, Color(0xFFA78BFA))
        Spacer(Modifier.height(6.r))
        AdminField(minVer, { minVer = it.filter(Char::isDigit).take(5) }, "মিনিমাম ভার্সন কোড (০ = বন্ধ)", Modifier.fillMaxWidth(), number = true)
        Spacer(Modifier.height(6.r))
        AdminField(updMsg, { updMsg = it }, "আপডেট মেসেজ", Modifier.fillMaxWidth(), singleLine = false)
        Spacer(Modifier.height(6.r))
        AdminField(updUrl, { updUrl = it }, "ডাউনলোড লিংক", Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.r))
        AdminButton(if (busy) "সেভ হচ্ছে…" else "💾 সব সেভ ও লাইভ করুন", AdmGreen, Modifier.fillMaxWidth(), !busy) {
            scope.launch {
                setBusy(true)
                try {
                    val newOffGames = if (gameMaint) AdminConfig.disabledGames + selectedGame.name else AdminConfig.disabledGames - selectedGame.name
                    AdminConfig.pushConfig(
                        context = context,
                        notice = notice.trim(),
                        maint = maint,
                        maintMsg = maintMsg.trim(),
                        offGames = newOffGames,
                        discount = discount.toIntOrNull() ?: 0,
                        coinX = if (coinX2) 2 else 1,
                        xpX = if (xpX2) 2 else 1,
                        boxHrs = (boxHrs.toIntOrNull() ?: 6).coerceIn(1, 24),
                        spinX = (spinX.toIntOrNull() ?: 1).coerceIn(1, 3),
                        adsOn = adsOn,
                        adTest = adTest,
                        adCoins = (adCoins.toIntOrNull() ?: 100).coerceIn(10, 5_000),
                        pTitle = pTitle.trim(),
                        pUrl = pUrl.trim(),
                        minVer = minVer.toIntOrNull() ?: 0,
                        updMsg = updMsg.trim(),
                        updUrl = updUrl.trim(),
                    )
                    Toast.makeText(context, "✅ লাইভ আপডেট হয়ে গেছে!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "⚠️ ${e.message ?: "ব্যর্থ"}", Toast.LENGTH_SHORT).show()
                } finally {
                    setBusy(false)
                }
            }
        }
    }

    AdminCard {
        RText("🎁 সবার জন্য গিফট ড্রপ (ইনবক্সে জমা হবে)", 17, FontWeight.Bold, AdmGold)
        Spacer(Modifier.height(8.r))
        AdminField(giftTitle, { giftTitle = it }, "গিফটের শিরোনাম", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            AdminField(giftCoins, { giftCoins = it.filter(Char::isDigit).take(7) }, "🪙 কয়েন", Modifier.weight(1f), number = true)
            AdminField(giftGems, { giftGems = it.filter(Char::isDigit).take(5) }, "💎 জেম", Modifier.weight(1f), number = true)
        }
        Spacer(Modifier.height(10.r))
        AdminButton("🎁 গিফট ড্রপ পাঠান", Color(0xFFD97706), Modifier.fillMaxWidth(), !busy) {
            scope.launch {
                setBusy(true)
                try {
                    AdminConfig.pushConfig(
                        context = context,
                        giftId = "gift_${System.currentTimeMillis()}",
                        giftTitle = giftTitle.trim().ifBlank { "অ্যাডমিন উপহার" },
                        giftCoins = giftCoins.toIntOrNull() ?: 0,
                        giftGems = giftGems.toIntOrNull() ?: 0,
                    )
                    Toast.makeText(context, "✅ সব প্লেয়ারের ইনবক্সে গিফট পাঠানো হয়েছে!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "⚠️ ${e.message ?: "ব্যর্থ"}", Toast.LENGTH_SHORT).show()
                } finally {
                    setBusy(false)
                }
            }
        }
    }
}

@Composable
private fun AdminArenasTab(busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var edits by remember(AdminConfig.arenaOverrides) {
        mutableStateOf(
            CarromArenas.all.associate { a ->
                val eff = AdminConfig.effectiveArena(a)
                a.id to (eff.entry.toString() to eff.prize.toString())
            }
        )
    }
    var disabled by remember(AdminConfig.disabledArenas) { mutableStateOf(AdminConfig.disabledArenas) }

    AdminCard {
        RText("🏟️ ১৫টি এরিনা কন্ট্রোল", 17, FontWeight.Bold, AdmGold)
        RText("এন্ট্রি, প্রাইজ বা চালু/বন্ধ বদলে সেভ করুন।", 12, FontWeight.Normal, AdmMuted)
        Spacer(Modifier.height(10.r))
        AdminButton(if (busy) "সেভ হচ্ছে…" else "💾 এরিনা সেভ করুন", AdmGreen, Modifier.fillMaxWidth(), !busy) {
            scope.launch {
                setBusy(true)
                try {
                    val map = edits.mapValues { (id, ep) ->
                        val def = CarromArenas.all.first { it.id == id }
                        (ep.first.toIntOrNull() ?: def.entry) to (ep.second.toIntOrNull() ?: def.prize)
                    }
                    AdminConfig.pushConfig(context = context, arenas = map, offArenas = disabled)
                    Toast.makeText(context, "✅ এরিনা আপডেট হয়েছে!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "⚠️ ${e.message ?: "ব্যর্থ"}", Toast.LENGTH_SHORT).show()
                } finally {
                    setBusy(false)
                }
            }
        }
        Spacer(Modifier.height(10.r))
        Column(verticalArrangement = Arrangement.spacedBy(10.r)) {
            CarromArenas.all.forEachIndexed { idx, a ->
                val cur = edits[a.id] ?: (a.entry.toString() to a.prize.toString())
                val enabled = a.id !in disabled
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.r))
                        .background(AdmCardAlt)
                        .border(1.r, Color(a.colorA).copy(alpha = 0.45f), RoundedCornerShape(14.r))
                        .padding(10.r),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        RText("${bnNum(idx + 1)}. ${a.emoji} ${a.name} (Lv ${bnNum(a.unlockLevel)})", 14, FontWeight.Bold, Color.White)
                        Switch(
                            enabled,
                            { on -> disabled = if (on) disabled - a.id else disabled + a.id },
                            colors = SwitchDefaults.colors(checkedThumbColor = AdmGold, checkedTrackColor = AdmIndigo),
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
                        AdminField(cur.first, { v -> edits = edits + (a.id to (v.filter(Char::isDigit).take(7) to cur.second)) }, "এন্ট্রি", Modifier.weight(1f), number = true)
                        AdminField(cur.second, { v -> edits = edits + (a.id to (cur.first to v.filter(Char::isDigit).take(7))) }, "প্রাইজ", Modifier.weight(1f), number = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStoreTab(selectedGame: GameId, busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = remember(selectedGame) { Stores.of(selectedGame).filter { !it.boxOnly && it.price > 0 } }
    var prices by remember(selectedGame, AdminConfig.storePriceOverrides) {
        mutableStateOf(items.associate { it.id to (AdminConfig.storePriceOverrides[it.id] ?: it.price).toString() })
    }
    var disabled by remember(AdminConfig.disabledStoreItems) { mutableStateOf(AdminConfig.disabledStoreItems) }

    // New Custom Live Animated Striker / Skin form
    var cName by remember { mutableStateOf("") }
    var cUrl by remember { mutableStateOf("") }
    var cPrice by remember { mutableStateOf("1000") }
    var cGems by remember { mutableStateOf(false) }
    var cSlot by remember(selectedGame) { mutableStateOf(Slot.entries.firstOrNull { s -> items.any { it.slot == s } } ?: Slot.Striker) }
    var cAim by remember { mutableStateOf("7") }
    var cForce by remember { mutableStateOf("7") }
    var cTime by remember { mutableStateOf("6") }

    AdminCard {
        RText("🎨 ${selectedGame.emoji} ${selectedGame.title} — কাস্টম স্কিন যোগ", 16, FontWeight.Bold, AdmGold)
        RText("২৫৬×২৫৬ বা ৫১২×৫১২ স্বচ্ছ PNG/GIF লিংক দিন (APK আপডেট ছাড়াই স্টোরে যাবে)", 12, FontWeight.Normal, AdmMuted, maxLines = 2)
        Spacer(Modifier.height(8.r))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.r)) {
            Slot.entries.filter { s -> items.any { it.slot == s } }.forEach { s ->
                AdminButton(s.titleIn(selectedGame), if (cSlot == s) AdmIndigo else AdmCardAlt, Modifier) { cSlot = s }
            }
        }
        Spacer(Modifier.height(8.r))
        AdminField(cName, { cName = it }, "আইটেমের নাম (যেমন ফায়ার ড্রাগন)", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        AdminField(cUrl, { cUrl = it }, "ইমেজ / GIF URL (https://...)", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            AdminField(cPrice, { cPrice = it.filter(Char::isDigit).take(6) }, "দাম", Modifier.weight(1f), number = true)
            AdminField(cAim, { cAim = it.filter(Char::isDigit).take(2) }, "Aim", Modifier.weight(0.6f), number = true)
            AdminField(cForce, { cForce = it.filter(Char::isDigit).take(2) }, "Force", Modifier.weight(0.6f), number = true)
            AdminField(cTime, { cTime = it.filter(Char::isDigit).take(2) }, "Time", Modifier.weight(0.6f), number = true)
        }
        AdminSwitchRow("💎 জেম দিয়ে বিক্রি হবে?", cGems) { cGems = it }
        Spacer(Modifier.height(8.r))
        AdminButton("➕ লাইভ স্টোরে যোগ করুন", AdmIndigo, Modifier.fillMaxWidth(), !busy && cName.isNotBlank() && cUrl.startsWith("http")) {
            scope.launch {
                setBusy(true)
                try {
                    val newItem = CustomStoreItem(
                        id = "custom_${System.currentTimeMillis()}",
                        game = selectedGame.name,
                        slot = cSlot,
                        name = cName.trim(),
                        imageUrl = cUrl.trim(),
                        price = (cPrice.toIntOrNull() ?: 500).coerceAtLeast(10),
                        gems = cGems,
                        aim = (cAim.toIntOrNull() ?: 6).coerceIn(1, 10),
                        force = (cForce.toIntOrNull() ?: 6).coerceIn(1, 10),
                        time = (cTime.toIntOrNull() ?: 5).coerceIn(1, 10),
                        rarity = Rarity.Mythic,
                    )
                    AdminConfig.pushConfig(context = context, cItems = AdminConfig.customStoreItems + newItem)
                    cName = ""
                    cUrl = ""
                    Toast.makeText(context, "✅ কাস্টম আইটেম স্টোরে লাইভ হয়েছে!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "⚠️ ${e.message ?: "ব্যর্থ"}", Toast.LENGTH_SHORT).show()
                } finally {
                    setBusy(false)
                }
            }
        }
        if (AdminConfig.customStoreItems.isNotEmpty()) {
            Spacer(Modifier.height(10.r))
            RText("✨ লাইভ কাস্টম আইটেম (${bnNum(AdminConfig.customStoreItems.size)})", 14, FontWeight.Bold, Color(0xFF38BDF8))
            Spacer(Modifier.height(6.r))
            Column(verticalArrangement = Arrangement.spacedBy(6.r)) {
                AdminConfig.customStoreItems.forEach { ci ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.r)).background(AdmCardAlt).padding(8.r), verticalAlignment = Alignment.CenterVertically) {
                        AdminImagePreview(ci.imageUrl, Modifier.size(36.r).clip(CircleShape))
                        Spacer(Modifier.width(8.r))
                        Column(Modifier.weight(1f)) {
                            RText(ci.name, 14, FontWeight.Bold, Color.White)
                            RText("${ci.slot.titleIn(GameId.Carrom)} · ${if (ci.gems) "💎" else "🪙"}${bnNum(ci.price)}", 11, FontWeight.Normal, AdmMuted)
                        }
                        AdminButton("মুছুন", AdmRed, enabled = !busy) {
                            scope.launch {
                                setBusy(true)
                                runCatching { AdminConfig.pushConfig(context = context, cItems = AdminConfig.customStoreItems.filterNot { it.id == ci.id }) }
                                setBusy(false)
                            }
                        }
                    }
                }
            }
        }
    }

    AdminCard {
        RText("🛒 ডিফল্ট স্টোর দাম ও স্ট্যাটাস", 17, FontWeight.Bold, AdmGold)
        Spacer(Modifier.height(8.r))
        AdminButton(if (busy) "সেভ হচ্ছে…" else "💾 স্টোর সেভ করুন", AdmGreen, Modifier.fillMaxWidth(), !busy) {
            scope.launch {
                setBusy(true)
                try {
                    val map = prices.mapNotNull { (id, v) -> v.toIntOrNull()?.let { id to it } }.toMap()
                    AdminConfig.pushConfig(context = context, storePrices = map, offStore = disabled)
                    Toast.makeText(context, "✅ স্টোর আপডেট হয়েছে!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "⚠️ ${e.message ?: "ব্যর্থ"}", Toast.LENGTH_SHORT).show()
                } finally {
                    setBusy(false)
                }
            }
        }
        Spacer(Modifier.height(10.r))
        Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
            items.forEach { item ->
                val enabled = item.id !in disabled
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(AdmCardAlt).padding(10.r),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        RText(item.name, 14, FontWeight.Bold, Color.White)
                        RText(if (item.gems) "💎 জেম" else "🪙 কয়েন", 11, FontWeight.Normal, AdmMuted)
                    }
                    AdminField(
                        prices[item.id] ?: item.price.toString(),
                        { v -> prices = prices + (item.id to v.filter(Char::isDigit).take(6)) },
                        "দাম",
                        Modifier.width(120.r),
                        number = true,
                    )
                    Spacer(Modifier.width(6.r))
                    Switch(
                        enabled,
                        { on -> disabled = if (on) disabled - item.id else disabled + item.id },
                        colors = SwitchDefaults.colors(checkedThumbColor = AdmGold, checkedTrackColor = AdmIndigo),
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminFlashEventsTab(busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("5") }
    var coins by remember { mutableStateOf("1000") }
    var gems by remember { mutableStateOf("15") }

    AdminCard {
        RText("🏆 নতুন ফ্ল্যাশ ইভেন্ট তৈরি", 17, FontWeight.Bold, AdmGold)
        Spacer(Modifier.height(8.r))
        AdminField(title, { title = it }, "ইভেন্টের নাম (যেমন: ঈদ স্পেশাল)", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        AdminField(desc, { desc = it }, "বিবরণ (যেমন: যেকোনো ৫টি ম্যাচ খেলুন)", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            AdminField(target, { target = it.filter(Char::isDigit).take(3) }, "টার্গেট ম্যাচ", Modifier.weight(1f), number = true)
            AdminField(coins, { coins = it.filter(Char::isDigit).take(6) }, "কয়েন", Modifier.weight(1f), number = true)
            AdminField(gems, { gems = it.filter(Char::isDigit).take(4) }, "জেম", Modifier.weight(1f), number = true)
        }
        Spacer(Modifier.height(10.r))
        AdminButton("➕ ফ্ল্যাশ ইভেন্ট চালু করুন", AdmIndigo, Modifier.fillMaxWidth(), !busy && title.isNotBlank()) {
            scope.launch {
                setBusy(true)
                try {
                    val ev = CustomFlashEvent(
                        id = "fe_${System.currentTimeMillis()}",
                        title = title.trim(),
                        desc = desc.trim().ifBlank { "ম্যাচ খেলে পুরস্কার জিতুন" },
                        target = (target.toIntOrNull() ?: 3).coerceAtLeast(1),
                        coins = coins.toIntOrNull() ?: 300,
                        gems = gems.toIntOrNull() ?: 5,
                        active = true,
                    )
                    AdminConfig.pushConfig(context = context, fEvents = AdminConfig.customFlashEvents + ev)
                    title = ""
                    desc = ""
                    Toast.makeText(context, "✅ ফ্ল্যাশ ইভেন্ট লাইভ হয়েছে!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "⚠️ ${e.message ?: "ব্যর্থ"}", Toast.LENGTH_SHORT).show()
                } finally {
                    setBusy(false)
                }
            }
        }
    }

    AdminCard {
        RText("📋 চালু থাকা ফ্ল্যাশ ইভেন্ট (${bnNum(AdminConfig.customFlashEvents.size)})", 16, FontWeight.Bold, Color.White)
        Spacer(Modifier.height(8.r))
        if (AdminConfig.customFlashEvents.isEmpty()) {
            RText("কোনো কাস্টম ফ্ল্যাশ ইভেন্ট নেই", 13, FontWeight.Normal, AdmMuted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                AdminConfig.customFlashEvents.forEach { ev ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.r)).background(AdmCardAlt).padding(10.r), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            RText(ev.title, 14, FontWeight.Bold, Color.White)
                            RText("টার্গেট ${bnNum(ev.target)} · 🪙${bnNum(ev.coins)} 💎${bnNum(ev.gems)}", 12, FontWeight.Normal, AdmMuted)
                        }
                        AdminButton("মুছুন", AdmRed, enabled = !busy) {
                            scope.launch {
                                setBusy(true)
                                runCatching { AdminConfig.pushConfig(context = context, fEvents = AdminConfig.customFlashEvents.filterNot { it.id == ev.id }) }
                                setBusy(false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRedeemTab(busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var coins by remember { mutableStateOf("500") }
    var gems by remember { mutableStateOf("10") }
    var maxUses by remember { mutableStateOf("50") }
    var passType by remember { mutableStateOf("none") }
    var list by remember { mutableStateOf<List<AdminConfig.RedeemCodeEntry>>(emptyList()) }

    fun reload() {
        scope.launch { list = runCatching { AdminConfig.listRedeemCodes(context) }.getOrDefault(emptyList()) }
    }
    LaunchedEffect(Unit) { reload() }

    AdminCard {
        RText("🎟️ নতুন রিডিম কোড তৈরি", 17, FontWeight.Bold, AdmGold)
        Spacer(Modifier.height(8.r))
        AdminField(code, { code = it.uppercase().take(16) }, "কোড (যেমন EID2026)", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            AdminField(coins, { coins = it.filter(Char::isDigit).take(6) }, "কয়েন", Modifier.weight(1f), number = true)
            AdminField(gems, { gems = it.filter(Char::isDigit).take(4) }, "জেম", Modifier.weight(1f), number = true)
            AdminField(maxUses, { maxUses = it.filter(Char::isDigit).take(5) }, "সীমা", Modifier.weight(1f), number = true)
        }
        Spacer(Modifier.height(8.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.r)) {
            listOf("none" to "পাস নেই", "premium" to "👑 ক্যারাম পাস", "plus" to "🚀 প্লাস পাস").forEach { (k, label) ->
                AdminButton(label, if (passType == k) Color(0xFFB45309) else AdmCardAlt, Modifier.weight(1f)) { passType = k }
            }
        }
        Spacer(Modifier.height(10.r))
        AdminButton("➕ কোড তৈরি করুন", AdmGreen, Modifier.fillMaxWidth(), !busy && code.length >= 3) {
            scope.launch {
                setBusy(true)
                try {
                    AdminConfig.createRedeemCode(context, code, coins.toIntOrNull() ?: 0, gems.toIntOrNull() ?: 0, maxUses.toIntOrNull() ?: 50, passType)
                    code = ""
                    reload()
                    Toast.makeText(context, "✅ কোড তৈরি হয়েছে!", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(context, "⚠️ ${e.message ?: "ব্যর্থ"}", Toast.LENGTH_SHORT).show()
                } finally {
                    setBusy(false)
                }
            }
        }
    }

    AdminCard {
        RText("📋 চালু থাকা কোড (${bnNum(list.size)})", 16, FontWeight.Bold, Color.White)
        Spacer(Modifier.height(8.r))
        if (list.isEmpty()) {
            RText("কোনো কোড নেই", 13, FontWeight.Normal, AdmMuted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                list.forEach { entry ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(AdmCardAlt).padding(10.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            RText(entry.code, 15, FontWeight.Bold, AdmGold)
                            val passStr = if (entry.pass == "plus") " · 🚀 প্লাস" else if (entry.pass == "premium") " · 👑 পাস" else ""
                            RText("🪙 ${bnNum(entry.coins)} · 💎 ${bnNum(entry.gems)}$passStr · ${bnNum(entry.usedCount)}/${bnNum(entry.maxUses)}", 12, FontWeight.Normal, AdmMuted)
                        }
                        AdminButton("মুছুন", AdmRed, enabled = !busy) {
                            scope.launch {
                                AdminConfig.deleteRedeemCode(context, entry.code)
                                reload()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminModerationTab(selectedGame: GameId, busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember(selectedGame) { mutableStateOf<List<Online.LeaderboardRow>>(emptyList()) }
    var banned by remember { mutableStateOf<Set<String>>(emptySet()) }
    var directUid by remember { mutableStateOf("") }
    var giftCoins by remember { mutableStateOf("500") }
    var giftGems by remember { mutableStateOf("10") }

    fun reload() {
        scope.launch {
            rows = Online.fetchLeaderboard(context, selectedGame)
            banned = AdminConfig.listBanned(context)
        }
    }
    LaunchedEffect(selectedGame) { reload() }

    AdminCard {
        RText("🔍 সরাসরি UID দিয়ে অ্যাকশন", 17, FontWeight.Bold, AdmGold)
        Spacer(Modifier.height(6.r))
        AdminField(directUid, { directUid = it.trim() }, "প্লেয়ারের UID লিখুন", Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            AdminField(giftCoins, { giftCoins = it.filter(Char::isDigit).take(7) }, "কয়েন", Modifier.weight(1f), number = true)
            AdminField(giftGems, { giftGems = it.filter(Char::isDigit).take(5) }, "জেম", Modifier.weight(1f), number = true)
        }
        Spacer(Modifier.height(8.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            AdminButton("🎁 গিফট পাঠান", AdmGreen, Modifier.weight(1f), !busy && directUid.isNotBlank()) {
                scope.launch {
                    setBusy(true)
                    runCatching {
                        AdminConfig.sendDirectGiftToUser(context, directUid, giftCoins.toIntOrNull() ?: 0, giftGems.toIntOrNull() ?: 0)
                        Toast.makeText(context, "✅ ডিরেক্ট গিফট পাঠানো হয়েছে!", Toast.LENGTH_SHORT).show()
                    }
                    setBusy(false)
                }
            }
            AdminButton("👑 পাস", Color(0xFFB45309), Modifier.weight(0.7f), !busy && directUid.isNotBlank()) {
                scope.launch {
                    setBusy(true)
                    runCatching {
                        AdminConfig.grantPrimePassToUser(context, directUid, "premium")
                        Toast.makeText(context, "✅ ক্যারাম পাস দেওয়া হয়েছে!", Toast.LENGTH_SHORT).show()
                    }
                    setBusy(false)
                }
            }
            AdminButton("🚫 ব্যান", AdmRed, Modifier.weight(0.7f), !busy && directUid.isNotBlank()) {
                scope.launch {
                    setBusy(true)
                    runCatching {
                        AdminConfig.setBanned(context, directUid, true)
                        reload()
                        Toast.makeText(context, "🚫 ব্যান করা হয়েছে", Toast.LENGTH_SHORT).show()
                    }
                    setBusy(false)
                }
            }
        }
    }

    AdminCard {
        RText("🏆 লিডারবোর্ড ও চিটার কন্ট্রোল", 17, FontWeight.Bold, Color.White)
        Spacer(Modifier.height(8.r))
        if (rows.isEmpty()) {
            RText("লিডারবোর্ডে কোনো ডেটা নেই", 13, FontWeight.Normal, AdmMuted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                rows.forEach { r ->
                    val isBan = r.uid in banned
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(AdmCardAlt).padding(10.r)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                RText("${r.avatar} ${r.nick}${if (isBan) " 🚫" else ""}", 15, FontWeight.Bold, Color.White)
                                RText("RP ${bnNum(r.rp)} · জয় ${bnNum(r.wins)} · Lv ${bnNum(r.level)}", 12, FontWeight.Normal, AdmMuted)
                            }
                            AdminButton("👑 পাস", Color(0xFFB45309), enabled = !busy) {
                                scope.launch {
                                    setBusy(true)
                                    runCatching {
                                        AdminConfig.grantPrimePassToUser(context, r.uid, "premium")
                                        Toast.makeText(context, "✅ ${r.nick}-কে পাস দেওয়া হয়েছে!", Toast.LENGTH_SHORT).show()
                                    }
                                    setBusy(false)
                                }
                            }
                            Spacer(Modifier.width(6.r))
                            AdminButton(if (isBan) "আনব্যান" else "ব্যান", if (isBan) AdmGreen else AdmRed, enabled = !busy) {
                                scope.launch {
                                    setBusy(true)
                                    runCatching {
                                        AdminConfig.setBanned(context, r.uid, !isBan)
                                        if (!isBan) AdminConfig.removeLeaderboardEntry(context, selectedGame, r.uid)
                                        reload()
                                    }
                                    setBusy(false)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
