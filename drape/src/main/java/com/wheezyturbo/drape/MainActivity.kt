package com.wheezyturbo.drape

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
    bg = Color(0xFFF4F1F5), surface = Color.White, raised = Color(0xFFF1EDF2),
    ink = Color(0xFF17131C), muted = Color(0xFF675F70), line = Color(0xFFE2DBE5),
    hero = Color(0xFF17131C), onHero = Color.White, accent = Color(0xFFFFB3D1), onAccent = Color(0xFF3F0A22),
    good = Color(0xFF16714A), bad = Color(0xFFB72B3E),
)
private val Dark = Palette(
    bg = Color(0xFF121014), surface = Color(0xFF1F1B23), raised = Color(0xFF2E2834),
    ink = Color(0xFFF7F2F9), muted = Color(0xFFADA3B5), line = Color(0xFF39323F),
    hero = Color(0xFFF7F2F9), onHero = Color(0xFF17131C), accent = Color(0xFFFFB3D1), onAccent = Color(0xFF3F0A22),
    good = Color(0xFF74DCA9), bad = Color(0xFFFF919E),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        setContent {
            KitTheme(Light, Dark, R.font.face) {
                val context = LocalContext.current
                val file = remember { JsonFile(context, "closet") }
                var closet by remember {
                    mutableStateOf(runCatching { file.read()?.let(Closet::fromJson) }.getOrNull() ?: Closet())
                }
                val update: Update = { change -> closet = change(closet); file.write(closet.toJson()) }
                val snack = remember { Snack() }
                // One of: null (looks), "profile", "saved", or "web:<search words>".
                var screen by rememberSaveable { mutableStateOf<String?>(null) }
                var from by rememberSaveable { mutableStateOf<String?>(null) }
                val back = { screen = if (screen?.startsWith("web:") == true) from else null }
                val search: (String) -> Unit = { from = screen; screen = "web:$it" }
                var occasion by rememberSaveable { mutableStateOf(Occasion.EVERYDAY) }
                var weather by rememberSaveable { mutableStateOf(Weather.MILD) }
                var seed by rememberSaveable { mutableIntStateOf(1) }
                BackHandler(screen != null) { back() }

                Frame(snack) {
                    if (!closet.ready) {
                        ProfileScreen(closet, null) { p, b -> update { it.copy(ready = true, profile = p, budget = b) } }
                    } else {
                        DetailHost(screen) { s ->
                            when {
                                s == null -> LooksScreen(
                                    closet, occasion, weather, seed,
                                    onOccasion = { occasion = it }, onWeather = { weather = it }, onShuffle = { seed++ },
                                    update, search, go = { screen = it },
                                )
                                s == "profile" -> ProfileScreen(closet, back) { p, b ->
                                    update { it.copy(profile = p, budget = b) }
                                    back()
                                }
                                s == "saved" -> SavedScreen(closet, update, snack, search, back)
                                else -> WebScreen(s.removePrefix("web:"), back)
                            }
                        }
                    }
                }
            }
        }
    }
}
