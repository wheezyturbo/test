package com.wheezyturbo.easy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.wheezyturbo.kit.DetailHost
import com.wheezyturbo.kit.Frame
import com.wheezyturbo.kit.JsonFile
import com.wheezyturbo.kit.KitTheme
import com.wheezyturbo.kit.Palette
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.edgeToEdge

private val Light = Palette(
    bg = Color(0xFFFFFBEB), surface = Color.White, raised = Color(0xFFF7F0D8),
    ink = Color(0xFF17150E), muted = Color(0xFF565040), line = Color(0xFFE4DCC0),
    hero = Color(0xFF17150E), onHero = Color.White, accent = Color(0xFFFFC928), onAccent = Color(0xFF17150E),
    good = Color(0xFF0A7038), bad = Color(0xFFB3201A),
)
private val Dark = Palette(
    bg = Color(0xFF12110D), surface = Color(0xFF24221B), raised = Color(0xFF353228),
    ink = Color(0xFFFFFBEB), muted = Color(0xFFD0C8B0), line = Color(0xFF45412F),
    hero = Color(0xFFFFFBEB), onHero = Color(0xFF17150E), accent = Color(0xFFFFC928), onAccent = Color(0xFF17150E),
    good = Color(0xFF0E8544), bad = Color(0xFFC93A32),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        setContent {
            KitTheme(Light, Dark, R.font.face) {
                val context = LocalContext.current
                val file = remember { JsonFile(context, "home") }
                var home by remember {
                    mutableStateOf(runCatching { file.read()?.let(Home::fromJson) }.getOrNull() ?: Home())
                }
                val update: Update = { change -> home = change(home); file.write(home.toJson()) }
                val snack = remember { Snack() }
                // One of: null (home), "setup", "magnifier", or "call:<id>".
                var screen by rememberSaveable { mutableStateOf<String?>(null) }
                val back = { screen = null }
                BackHandler(screen != null) { back() }

                Frame(snack) {
                    DetailHost(screen) { s ->
                        val person = home.people.find { "call:${it.id}" == s }
                        when {
                            s == "setup" -> SetupScreen(home, update, snack, back)
                            s == "magnifier" -> Magnifier(back)
                            person != null -> CallScreen(person, back)
                            else -> HomeScreen(home) { screen = it }
                        }
                    }
                }
            }
        }
    }
}
