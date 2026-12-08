package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.nirvor.app.games.GameId
import com.nirvor.app.games.Stores
import com.nirvor.app.games.carrom.CarromArenas
import com.nirvor.app.games.net.AdminConfig
import com.nirvor.app.games.net.Online
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.RoundButton
import com.nirvor.app.ui.tools.TGreen
import com.nirvor.app.ui.tools.ToolScaffold
import kotlinx.coroutines.launch

@Composable
internal fun AdminPanelScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (!AdminConfig.isAdmin) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var tab by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { AdminConfig.sync(context) }

    ToolScaffold("🛡️ অ্যাডমিন প্যানেল", AdminConfig.ADMIN_EMAIL, onBack) {
        HubTabs(
            listOf("📢" to "নোটিশ", "🏟️" to "এরিনা", "🛒" to "স্টোর", "🎟️" to "কোড", "🚫" to "প্লেয়ার"),
            tab,
            Color(0xFF4F46E5),
        ) { tab = it }

        when (tab) {
            0 -> AdminNoticeEventsTab(busy, { busy = it })
            1 -> AdminArenasTab(busy, { busy = it })
            2 -> AdminStoreTab(busy, { busy = it })
            3 -> AdminRedeemTab(busy, { busy = it })
            else -> AdminModerationTab(busy, { busy = it })
        }
    }
}

@Composable
private fun AdminNoticeEventsTab(busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notice by remember(AdminConfig.noticeBanner) { mutableStateOf(AdminConfig.noticeBanner) }
    var maint by remember(AdminConfig.maintenanceMode) { mutableStateOf(AdminConfig.maintenanceMode) }
    var maintMsg by remember(AdminConfig.maintenanceMsg) { mutableStateOf(AdminConfig.maintenanceMsg) }
    var discount by remember(AdminConfig.storeDiscountPct) { mutableStateOf(AdminConfig.storeDiscountPct.toString()) }
    var coinX2 by remember(AdminConfig.coinMultiplier) { mutableStateOf(AdminConfig.coinMultiplier >= 2) }
    var xpX2 by remember(AdminConfig.xpMultiplier) { mutableStateOf(AdminConfig.xpMultiplier >= 2) }
    var boxHrs by remember(AdminConfig.freeBoxHours) { mutableStateOf(AdminConfig.freeBoxHours.toString()) }
    var minVer by remember(AdminConfig.minVersionCode) { mutableStateOf(AdminConfig.minVersionCode.toString()) }
    var updMsg by remember(AdminConfig.updateMsg) { mutableStateOf(AdminConfig.updateMsg) }
    var updUrl by remember(AdminConfig.updateUrl) { mutableStateOf(AdminConfig.updateUrl) }

    var giftTitle by remember { mutableStateOf(AdminConfig.globalGiftTitle.ifBlank { "অ্যাডমিন উপহার!" }) }
    var giftCoins by remember { mutableStateOf("500") }
    var giftGems by remember { mutableStateOf("10") }

    GameCard {
        RText("📢 নোটিশ, ইভেন্ট ও মেইনটেন্যান্স", 20, FontWeight.Bold, C.Ink)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(notice, { notice = it }, Modifier.fillMaxWidth(), label = { RText("লাইভ নোটিশ ব্যানার (ফাঁকা = বন্ধ)", 13, FontWeight.Normal, C.StatLabel) })
        Spacer(Modifier.height(8.r))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RText("🔧 মেইনটেন্যান্স মোড", 16, FontWeight.SemiBold, C.Ink)
            Switch(maint, { maint = it })
        }
        if (maint) {
            OutlinedTextField(maintMsg, { maintMsg = it }, Modifier.fillMaxWidth(), label = { RText("মেইনটেন্যান্স মেসেজ", 13, FontWeight.Normal, C.StatLabel) })
            Spacer(Modifier.height(8.r))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RText("🪙 2x কয়েন ইভেন্ট", 16, FontWeight.SemiBold, C.Ink)
            Switch(coinX2, { coinX2 = it })
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            RText("⭐ 2x XP ইভেন্ট", 16, FontWeight.SemiBold, C.Ink)
            Switch(xpX2, { xpX2 = it })
        }
        Spacer(Modifier.height(8.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            OutlinedTextField(
                discount,
                { discount = it.filter(Char::isDigit).take(2) },
                Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { RText("স্টোর ছাড় (%)", 13, FontWeight.Normal, C.StatLabel) },
            )
            OutlinedTextField(
                boxHrs,
                { boxHrs = it.filter(Char::isDigit).take(2) },
                Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { RText("ফ্রি বক্স (ঘণ্টা)", 13, FontWeight.Normal, C.StatLabel) },
            )
        }
        Spacer(Modifier.height(10.r))
        RText("📲 অ্যাপ আপডেট নোটিশ", 17, FontWeight.Bold, C.Ink)
        Spacer(Modifier.height(6.r))
        OutlinedTextField(
            minVer,
            { minVer = it.filter(Char::isDigit).take(5) },
            Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            label = { RText("মিনিমাম ভার্সন কোড (০ = বন্ধ)", 13, FontWeight.Normal, C.StatLabel) },
        )
        Spacer(Modifier.height(6.r))
        OutlinedTextField(updMsg, { updMsg = it }, Modifier.fillMaxWidth(), label = { RText("আপডেট মেসেজ", 13, FontWeight.Normal, C.StatLabel) })
        Spacer(Modifier.height(6.r))
        OutlinedTextField(updUrl, { updUrl = it }, Modifier.fillMaxWidth(), singleLine = true, label = { RText("ডাউনলোড লিংক", 13, FontWeight.Normal, C.StatLabel) })
        Spacer(Modifier.height(12.r))
        RoundButton(if (busy) "সেভ হচ্ছে…" else "💾 সেভ ও লাইভ করুন", TGreen, Modifier.fillMaxWidth(), !busy) {
            scope.launch {
                setBusy(true)
                try {
                    AdminConfig.pushConfig(
                        context = context,
                        notice = notice.trim(),
                        maint = maint,
                        maintMsg = maintMsg.trim(),
                        discount = discount.toIntOrNull() ?: 0,
                        coinX = if (coinX2) 2 else 1,
                        xpX = if (xpX2) 2 else 1,
                        boxHrs = (boxHrs.toIntOrNull() ?: 6).coerceIn(1, 24),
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

    GameCard {
        RText("🎁 সব প্লেয়ারকে গিফট পাঠান", 20, FontWeight.Bold, C.Ink)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(giftTitle, { giftTitle = it }, Modifier.fillMaxWidth(), label = { RText("গিফটের শিরোনাম", 13, FontWeight.Normal, C.StatLabel) })
        Spacer(Modifier.height(6.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            OutlinedTextField(
                giftCoins,
                { giftCoins = it.filter(Char::isDigit).take(7) },
                Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { RText("🪙 কয়েন", 13, FontWeight.Normal, C.StatLabel) },
            )
            OutlinedTextField(
                giftGems,
                { giftGems = it.filter(Char::isDigit).take(5) },
                Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { RText("💎 জেম", 13, FontWeight.Normal, C.StatLabel) },
            )
        }
        Spacer(Modifier.height(10.r))
        RoundButton("🎁 গিফট ড্রপ পাঠান", Color(0xFFD97706), Modifier.fillMaxWidth(), !busy) {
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
                    Toast.makeText(context, "✅ সব প্লেয়ারের জন্য গিফট পাঠানো হয়েছে!", Toast.LENGTH_SHORT).show()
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

    GameCard {
        RText("🏟️ ১৫টি এরিনা কন্ট্রোল", 20, FontWeight.Bold, C.Ink)
        RText("যেকোনো এরিনার এন্ট্রি, প্রাইজ বা চালু/বন্ধ বদলে সেভ করুন।", 14, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(10.r))
        RoundButton(if (busy) "সেভ হচ্ছে…" else "💾 এরিনা সেভ করুন", TGreen, Modifier.fillMaxWidth(), !busy) {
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
                        .background(C.CalBg)
                        .border(1.r, C.TodayBorder, RoundedCornerShape(14.r))
                        .padding(10.r),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        RText("${bnNum(idx + 1)}. ${a.emoji} ${a.name} (Lv ${bnNum(a.unlockLevel)})", 15, FontWeight.Bold, C.Ink)
                        Switch(enabled, { on -> disabled = if (on) disabled - a.id else disabled + a.id })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
                        OutlinedTextField(
                            cur.first,
                            { v -> edits = edits + (a.id to (v.filter(Char::isDigit).take(7) to cur.second)) },
                            Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            label = { RText("এন্ট্রি", 12, FontWeight.Normal, C.StatLabel) },
                        )
                        OutlinedTextField(
                            cur.second,
                            { v -> edits = edits + (a.id to (cur.first to v.filter(Char::isDigit).take(7))) },
                            Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            label = { RText("প্রাইজ", 12, FontWeight.Normal, C.StatLabel) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStoreTab(busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = remember { Stores.of(GameId.Carrom).filter { !it.boxOnly && it.price > 0 } }
    var prices by remember(AdminConfig.storePriceOverrides) {
        mutableStateOf(items.associate { it.id to (AdminConfig.storePriceOverrides[it.id] ?: it.price).toString() })
    }
    var disabled by remember(AdminConfig.disabledStoreItems) { mutableStateOf(AdminConfig.disabledStoreItems) }

    GameCard {
        RText("🛒 স্টোর আইটেম ও দাম", 20, FontWeight.Bold, C.Ink)
        Spacer(Modifier.height(8.r))
        RoundButton(if (busy) "সেভ হচ্ছে…" else "💾 স্টোর সেভ করুন", TGreen, Modifier.fillMaxWidth(), !busy) {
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
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.r))
                        .background(C.CalBg)
                        .padding(10.r),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        RText(item.name, 15, FontWeight.Bold, C.Ink)
                        RText(if (item.gems) "💎 জেম আইটেম" else "🪙 কয়েন আইটেম", 12, FontWeight.Normal, C.StatLabel)
                    }
                    OutlinedTextField(
                        prices[item.id] ?: item.price.toString(),
                        { v -> prices = prices + (item.id to v.filter(Char::isDigit).take(6)) },
                        Modifier.width(96.r),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.width(6.r))
                    Switch(enabled, { on -> disabled = if (on) disabled - item.id else disabled + item.id })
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

    GameCard {
        RText("🎟️ নতুন রিডিম কোড তৈরি", 20, FontWeight.Bold, C.Ink)
        Spacer(Modifier.height(8.r))
        OutlinedTextField(code, { code = it.uppercase().take(16) }, Modifier.fillMaxWidth(), singleLine = true, label = { RText("কোড (যেমন EID2026)", 13, FontWeight.Normal, C.StatLabel) })
        Spacer(Modifier.height(6.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            OutlinedTextField(coins, { coins = it.filter(Char::isDigit).take(6) }, Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { RText("কয়েন", 12, FontWeight.Normal, C.StatLabel) })
            OutlinedTextField(gems, { gems = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { RText("জেম", 12, FontWeight.Normal, C.StatLabel) })
            OutlinedTextField(maxUses, { maxUses = it.filter(Char::isDigit).take(5) }, Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), label = { RText("সীমা", 12, FontWeight.Normal, C.StatLabel) })
        }
        Spacer(Modifier.height(8.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.r)) {
            listOf("none" to "পাস নেই", "premium" to "👑 ক্যারাম পাস", "plus" to "🚀 প্লাস পাস").forEach { (k, label) ->
                SmallButton(label, if (passType == k) Color(0xFFB45309) else C.Hint, true) { passType = k }
            }
        }
        Spacer(Modifier.height(10.r))
        RoundButton("➕ কোড তৈরি করুন", TGreen, Modifier.fillMaxWidth(), !busy && code.length >= 3) {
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

    GameCard {
        RText("📋 চালু থাকা কোড (${bnNum(list.size)})", 18, FontWeight.Bold, C.Ink)
        Spacer(Modifier.height(8.r))
        if (list.isEmpty()) {
            RText("কোনো কোড নেই", 14, FontWeight.Normal, C.StatLabel)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                list.forEach { entry ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(C.CalBg).padding(10.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            RText(entry.code, 16, FontWeight.Bold, C.Ink)
                            val passStr = if (entry.pass == "plus") " · 🚀 প্লাস" else if (entry.pass == "premium") " · 👑 পাস" else ""
                            RText("🪙 ${bnNum(entry.coins)} · 💎 ${bnNum(entry.gems)}$passStr · ${bnNum(entry.usedCount)}/${bnNum(entry.maxUses)}", 12, FontWeight.Normal, C.StatLabel)
                        }
                        SmallButton("মুছুন", C.Danger, !busy) {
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
private fun AdminModerationTab(busy: Boolean, setBusy: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<Online.LeaderboardRow>>(emptyList()) }
    var banned by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun reload() {
        scope.launch {
            rows = Online.fetchLeaderboard(context, GameId.Carrom)
            banned = AdminConfig.listBanned(context)
        }
    }
    LaunchedEffect(Unit) { reload() }

    GameCard {
        RText("🚫 লিডারবোর্ড ও চিটার কন্ট্রোল", 20, FontWeight.Bold, C.Ink)
        RText("টপ প্লেয়ারদের ব্যান বা স্কোর রিসেট করতে পারবেন।", 14, FontWeight.Normal, C.StatLabelBn)
        Spacer(Modifier.height(8.r))
        if (rows.isEmpty()) {
            RText("লিডারবোর্ডে কোনো ডেটা নেই", 14, FontWeight.Normal, C.StatLabel)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.r)) {
                rows.forEach { r ->
                    val isBan = r.uid in banned
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(C.CalBg).padding(10.r),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            RText("${r.avatar} ${r.nick}${if (isBan) " 🚫" else ""}", 15, FontWeight.Bold, C.Ink)
                            RText("RP ${bnNum(r.rp)} · জয় ${bnNum(r.wins)} · Lv ${bnNum(r.level)}", 12, FontWeight.Normal, C.StatLabel)
                        }
                        SmallButton("👑 পাস", Color(0xFFB45309), !busy) {
                            scope.launch {
                                setBusy(true)
                                runCatching {
                                    AdminConfig.grantPrimePassToUser(context, r.uid, "premium")
                                    Toast.makeText(context, "✅ ${r.nick}-কে ক্যারাম পাস দেওয়া হয়েছে!", Toast.LENGTH_SHORT).show()
                                }
                                setBusy(false)
                            }
                        }
                        Spacer(Modifier.width(6.r))
                        SmallButton(if (isBan) "আনব্যান" else "ব্যান", if (isBan) TGreen else C.Danger, !busy) {
                            scope.launch {
                                setBusy(true)
                                runCatching {
                                    AdminConfig.setBanned(context, r.uid, !isBan)
                                    if (!isBan) AdminConfig.removeLeaderboardEntry(context, GameId.Carrom, r.uid)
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
