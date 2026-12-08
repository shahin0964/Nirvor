package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.nirvor.app.games.PlayerProfile
import com.nirvor.app.games.net.AuthException
import com.nirvor.app.games.net.Online
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.RoundButton
import com.nirvor.app.ui.tools.TGreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

private fun validEmail(s: String) = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(s.trim())

/**
 * Login / sign-up card for the Game Hub. Logged in: the email and a log-out button. Used in the
 * Game Hub profile tab and before online play.
 */
@Composable
internal fun AccountPanel(player: PlayerProfile, color: Color, subtitle: String = "অনলাইনে খেলতে অ্যাকাউন্ট লাগবে") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Online.load(context)
    if (!Online.available) {
        GameCard { RText("এই বিল্ডে অনলাইন অ্যাকাউন্ট নেই (google-services.json ছাড়া বানানো)", 18, FontWeight.Medium, C.Ink, maxLines = 3) }
        return
    }
    if (Online.signedIn) {
        GameCard {
            RText("👤 আপনার অ্যাকাউন্ট", 21, FontWeight.Bold, C.Ink)
            Spacer(Modifier.height(6.r))
            RText(Online.email, 18, FontWeight.Medium, C.StatLabel)
            RText("এই অ্যাকাউন্ট পুরো অ্যাপের। গেমের ডাকনাম আর অ্যাভাটার অন্য ফোনে লগইন করলেও পাবেন।", 15, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
            Spacer(Modifier.height(12.r))
            SmallButton("লগআউট", C.Danger) { Online.logOut(context) }
        }
        return
    }

    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 login, 1 sign up
    var mail by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var nick by rememberSaveable { mutableStateOf(player.nick) }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun go(block: suspend () -> Unit) {
        if (busy) return
        error = ""
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AuthException) {
                error = e.bn
            } catch (e: IOException) {
                error = "ইন্টারনেট সংযোগে সমস্যা, আবার চেষ্টা করুন"
            } catch (e: Exception) {
                error = "একটি সমস্যা হয়েছে, আবার চেষ্টা করুন"
            } finally {
                busy = false
            }
        }
    }

    GameCard {
        RText("🔐 লগইন / সাইন আপ", 21, FontWeight.Bold, C.Ink)
        RText(subtitle, 15, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
        Spacer(Modifier.height(12.r))
        GameTabs(listOf("লগইন", "সাইন আপ"), mode, color) {
            mode = it
            error = ""
        }
        Spacer(Modifier.height(12.r))
        if (mode == 1) {
            RText("ডাকনাম (অন্যরা দেখবে)", 16, FontWeight.Medium, C.StatLabel)
            OutlinedTextField(nick, { nick = it.take(18) }, Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(8.r))
        }
        RText("ইমেইল", 16, FontWeight.Medium, C.StatLabel)
        OutlinedTextField(
            mail, { mail = it.trim().take(80) }, Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        Spacer(Modifier.height(8.r))
        RText("পাসওয়ার্ড", 16, FontWeight.Medium, C.StatLabel)
        OutlinedTextField(
            pass, { pass = it.take(64) }, Modifier.fillMaxWidth(), singleLine = true,
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { RText(if (show) "🙈" else "👁", 20, FontWeight.Normal, C.Ink, Modifier.clickable { show = !show }) },
        )
        if (mode == 1) {
            Spacer(Modifier.height(8.r))
            RText("পাসওয়ার্ড আবার", 16, FontWeight.Medium, C.StatLabel)
            OutlinedTextField(
                pass2, { pass2 = it.take(64) }, Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
        }
        if (error.isNotEmpty()) {
            Spacer(Modifier.height(10.r))
            RText("⚠️ $error", 17, FontWeight.SemiBold, C.Danger, maxLines = 3)
        }
        Spacer(Modifier.height(14.r))
        if (busy) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(color = color) }
        } else if (mode == 0) {
            RoundButton("লগইন", TGreen, Modifier.fillMaxWidth()) {
                when {
                    !validEmail(mail) -> error = "ইমেইল ঠিক নেই"
                    pass.isEmpty() -> error = "পাসওয়ার্ড দিন"
                    else -> go { Online.logIn(context, mail.trim(), pass, player) }
                }
            }
            Spacer(Modifier.height(8.r))
            SmallButton("পাসওয়ার্ড ভুলে গেছেন?", color) {
                if (!validEmail(mail)) error = "আগে ইমেইল লিখুন"
                else go {
                    Online.resetPassword(mail.trim())
                    Toast.makeText(context, "পাসওয়ার্ড বদলানোর লিংক ইমেইলে পাঠানো হয়েছে", Toast.LENGTH_LONG).show()
                }
            }
        } else {
            RoundButton("অ্যাকাউন্ট খুলুন", TGreen, Modifier.fillMaxWidth()) {
                when {
                    PlayerProfile.cleanNick(nick).isEmpty() -> error = "ডাকনাম দিন"
                    !validEmail(mail) -> error = "ইমেইল ঠিক নেই"
                    pass.length < 6 -> error = "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের দিন"
                    pass != pass2 -> error = "দুই পাসওয়ার্ড মেলেনি"
                    else -> go {
                        player.rename(nick)
                        Online.signUp(context, mail.trim(), pass, player)
                    }
                }
            }
        }
    }
}
