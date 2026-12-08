package com.nirvor.app.ui.games

import android.widget.Toast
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.nirvor.app.R
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.carrom.CarromArena
import com.nirvor.app.games.carrom.CarromArenas
import com.nirvor.app.games.carrom.CarromMode
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.ToolScaffold

@Composable
internal fun CarromArenaScreen(
    profile: GameProfile,
    mode: CarromMode,
    onBack: () -> Unit,
    onSelect: (CarromArena) -> Unit,
) {
    val context = LocalContext.current
    val d = profile.data
    val level = d.level
    val coins = d.coins

    ToolScaffold(
        title = "🏟️ ${mode.title} এরিনা",
        subtitle = "লেভেল আপ হলেই নতুন এরিনা আনলক হবে",
        onBack = onBack,
        backgroundRes = R.drawable.carrom_bg,
        headerFrost = true,
    ) {
        // Player level + coin summary banner
        Row(
            Modifier
                .fillMaxWidth()
                .glossy3D(18.r, Color(0xFF92400E).copy(alpha = 0.45f), 0.35f)
                .clip(RoundedCornerShape(18.r))
                .background(Brush.horizontalGradient(listOf(Color(0xFF92400E), Color(0xFFD97706))))
                .padding(horizontal = 16.r, vertical = 12.r),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            RText("⭐ লেভেল ${bnNum(level)}", 16, FontWeight.Bold, Color.White)
            RText("🪙 ${bnNum(coins)} কয়েন", 16, FontWeight.Bold, Color(0xFFFEF08A))
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.r)) {
            CarromArenas.all
                .filter { it.id !in com.nirvor.app.games.net.AdminConfig.disabledArenas }
                .map { com.nirvor.app.games.net.AdminConfig.effectiveArena(it) }
                .forEachIndexed { idx, arena ->
                val unlocked = level >= arena.unlockLevel
                val canAfford = coins >= arena.entry
                ArenaCard(
                    index = idx + 1,
                    arena = arena,
                    unlocked = unlocked,
                    canAfford = canAfford,
                    onClick = {
                        when {
                            !unlocked -> Toast.makeText(
                                context,
                                "🔒 লেভেল ${bnNum(arena.unlockLevel)}-এ আনলক হবে (এখন লেভেল ${bnNum(level)})",
                                Toast.LENGTH_SHORT,
                            ).show()
                            !canAfford -> Toast.makeText(
                                context,
                                "🪙 এই এরিনায় খেলতে ${bnNum(arena.entry)} কয়েন লাগবে",
                                Toast.LENGTH_SHORT,
                            ).show()
                            else -> onSelect(arena)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ArenaCard(
    index: Int,
    arena: CarromArena,
    unlocked: Boolean,
    canAfford: Boolean,
    onClick: () -> Unit,
) {
    val bgBrush = if (unlocked) {
        Brush.horizontalGradient(listOf(Color(arena.colorA), Color(arena.colorB)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF475569), Color(0xFF334155)))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (unlocked) 1f else 0.78f)
            .glossy3D(20.r, Color(arena.colorB).copy(alpha = 0.45f), 0.28f)
            .clip(RoundedCornerShape(20.r))
            .background(bgBrush)
            .border(
                1.5.r,
                if (unlocked && canAfford) Color(0xFFFDE047).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.22f),
                RoundedCornerShape(20.r),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.r, vertical = 14.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(54.r)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f))
                .border(1.r, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            RText(if (unlocked) arena.emoji else "🔒", 26, FontWeight.Normal, Color.White)
        }
        Spacer(Modifier.width(12.r))
        Column(Modifier.weight(1f)) {
            RText("${bnNum(index)}. ${arena.name}", 18, FontWeight.Bold, Color.White)
            Spacer(Modifier.height(2.r))
            RText(
                "🏆 জিতলে: 🪙 ${bnNum(arena.prize)}",
                14,
                FontWeight.SemiBold,
                Color(0xFFFEF08A),
            )
            Spacer(Modifier.height(2.r))
            val statusText = when {
                !unlocked -> "🔒 লেভেল ${bnNum(arena.unlockLevel)}-এ খুলবে"
                arena.entry == 0 -> "✨ ফ্রি এন্ট্রি"
                else -> "🎟️ এন্ট্রি: 🪙 ${bnNum(arena.entry)}"
            }
            RText(statusText, 12, FontWeight.Medium, Color.White.copy(alpha = 0.9f))
        }
        Spacer(Modifier.width(8.r))
        val btnBg = when {
            !unlocked -> Color(0xFF1E293B)
            canAfford -> Color(0xFF22C55E)
            else -> Color(0xFFDC2626)
        }
        val btnLabel = when {
            !unlocked -> "লক"
            canAfford -> "খেলুন"
            else -> "কয়েন কম"
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(14.r))
                .background(btnBg)
                .border(1.r, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.r))
                .padding(horizontal = 12.r, vertical = 8.r),
        ) {
            RText(btnLabel, 13, FontWeight.Bold, Color.White)
        }
    }
}
