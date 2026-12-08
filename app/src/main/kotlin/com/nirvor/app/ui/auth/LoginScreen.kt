package com.nirvor.app.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.R
import com.nirvor.app.games.PlayerProfile
import com.nirvor.app.games.net.Online
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.games.AccountPanel
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C

private val Green = Color(0xFF0BA765)

/**
 * The app's login: shown after the splash until the person logs in, signs up, or chooses guest
 * mode. A guest can use the whole app; only online games ask for a login (and More → Profile has
 * the login too). In a build without google-services.json there is no login at all.
 */
@Composable
fun AuthGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    remember { Online.load(context) }
    if (!Online.available || Online.signedIn || Online.guest) content() else LoginScreen()
}

@Composable
private fun LoginScreen() {
    val context = LocalContext.current
    val player = remember { PlayerProfile.of(context) }
    Column(
        Modifier.fillMaxSize().background(C.Sheet).verticalScroll(rememberScrollState()).imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Green, Color(0xFF065F46))))
                .statusBarsPadding()
                .padding(top = 50.r, bottom = 70.r),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.ic_nirvor_logo), null, Modifier.size(110.r).clip(RoundedCornerShape(30.r)))
            Spacer(Modifier.height(14.r))
            RText("নির্ভর", 40, FontWeight.Bold, Color.White)
            RText("লগইন করুন বা নতুন অ্যাকাউন্ট খুলুন", 17, FontWeight.Medium, Color.White.copy(alpha = 0.85f))
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.r).padding(top = 0.r),
            verticalArrangement = Arrangement.spacedBy(16.r),
        ) {
            Spacer(Modifier.height(2.r))
            AccountPanel(player, Green, "এক অ্যাকাউন্টে পুরো অ্যাপ, অনলাইন খেলাও")
        }
        Spacer(Modifier.height(22.r))
        RText(
            "👤 অতিথি হিসেবে চালান",
            19,
            FontWeight.SemiBold,
            C.StatLabel,
            Modifier.clip(RoundedCornerShape(50))
                .border(1.5.r, C.Hint, RoundedCornerShape(50))
                .clickable { Online.continueAsGuest(context) }
                .padding(horizontal = 30.r, vertical = 14.r),
        )
        Spacer(Modifier.height(10.r))
        RText(
            "অতিথি হিসেবে সব চলবে, শুধু অনলাইন খেলায় লগইন লাগবে। পরে More → Profile থেকে লগইন করা যাবে।",
            15, FontWeight.Normal, C.Hint, Modifier.padding(horizontal = 30.r), maxLines = 3, align = TextAlign.Center,
        )
        Spacer(Modifier.height(30.r))
        Box(Modifier.navigationBarsPadding())
    }
}
