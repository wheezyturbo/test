package com.wheezyturbo.tally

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
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.Palette
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.edgeToEdge

private val Light = Palette(
    bg = Color(0xFFEDF3EE), surface = Color.White, raised = Color(0xFFEFF4F0),
    ink = Color(0xFF10201A), muted = Color(0xFF5A6B62), line = Color(0xFFDCE5DE),
    hero = Color(0xFF0F3D2E), onHero = Color.White, accent = Color(0xFFC8F169), onAccent = Color(0xFF17290B),
    good = Color(0xFF0B7A4B), bad = Color(0xFFC2410C),
)
private val Dark = Palette(
    bg = Color(0xFF0A120E), surface = Color(0xFF142019), raised = Color(0xFF1F2E25),
    ink = Color(0xFFEAF3ED), muted = Color(0xFF93A79B), line = Color(0xFF24352B),
    hero = Color(0xFF17523E), onHero = Color.White, accent = Color(0xFFC8F169), onAccent = Color(0xFF17290B),
    good = Color(0xFF6FE0A8), bad = Color(0xFFFF9A66),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        setContent {
            KitTheme(Light, Dark, R.font.face) {
                val context = LocalContext.current
                val file = remember { JsonFile(context, "book") }
                var book by remember {
                    mutableStateOf(
                        runCatching { file.read()?.let { Book.fromJson(it, Money.defaultSymbol) } }.getOrNull()
                            ?: Book(symbol = Money.defaultSymbol),
                    )
                }
                val snack = remember { Snack() }
                val update: Update = { change -> book = change(book); file.write(book.toJson()) }
                var open by rememberSaveable { mutableStateOf<String?>(null) }
                BackHandler(open != null) { open = null }

                Frame(snack) {
                    DetailHost(open) { id ->
                        val person = book.people.find { it.id == id }
                        if (person == null) {
                            Home(book, update, snack) { open = it }
                        } else {
                            Account(book, person, update, snack) { open = null }
                        }
                    }
                }
            }
        }
    }
}
