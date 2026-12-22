package com.wheezyturbo.recall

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
    bg = Color(0xFFF5F3F0), surface = Color.White, raised = Color(0xFFF2EFEB),
    ink = Color(0xFF1D1923), muted = Color(0xFF645D6C), line = Color(0xFFE3DED8),
    hero = Color(0xFF1D1923), onHero = Color.White, accent = Color(0xFFFF7A4F), onAccent = Color(0xFF2E0E02),
    good = Color(0xFF14774B), bad = Color(0xFFC0322B),
)
private val Dark = Palette(
    bg = Color(0xFF131116), surface = Color(0xFF201D25), raised = Color(0xFF2E2A35),
    ink = Color(0xFFF5F1F8), muted = Color(0xFFA9A1B3), line = Color(0xFF38333F),
    hero = Color(0xFFF5F1F8), onHero = Color(0xFF1D1923), accent = Color(0xFFFF7A4F), onAccent = Color(0xFF2E0E02),
    good = Color(0xFF74DCA9), bad = Color(0xFFFF9188),
)

/** Deck cover colours, each with a readable ink. */
val DeckColors = listOf(
    Color(0xFFFF7A4F) to Color(0xFF2E0E02),
    Color(0xFF7FB2FF) to Color(0xFF04204A),
    Color(0xFFFFD056) to Color(0xFF332400),
    Color(0xFF8ADBA8) to Color(0xFF06301A),
    Color(0xFFF59BC8) to Color(0xFF43082A),
    Color(0xFFB9A4FF) to Color(0xFF1E0D55),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        setContent {
            KitTheme(Light, Dark, R.font.face) {
                val context = LocalContext.current
                val file = remember { JsonFile(context, "library") }
                var library by remember {
                    mutableStateOf(runCatching { file.read()?.let(Library::fromJson) }.getOrNull() ?: Library())
                }
                val update: Update = { change -> library = change(library); file.write(library.toJson()) }
                val snack = remember { Snack() }
                // One of: null (home), "deck:<id>" or "study:<id>".
                var screen by rememberSaveable { mutableStateOf<String?>(null) }
                fun up() {
                    screen = screen?.takeIf { it.startsWith("study:") }?.replace("study:", "deck:")
                }
                BackHandler(screen != null) { up() }

                Frame(snack) {
                    DetailHost(screen) { s ->
                        val deck = library.decks.find { it.id == s?.substringAfter(':') }
                        when {
                            deck == null -> HomeScreen(library, update, snack) { screen = "deck:$it" }
                            s!!.startsWith("study:") -> StudyScreen(deck, update) { up() }
                            else -> DeckScreen(deck, update, snack, onStudy = { screen = "study:${deck.id}" }) { screen = null }
                        }
                    }
                }
            }
        }
    }
}
