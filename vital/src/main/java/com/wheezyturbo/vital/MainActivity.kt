package com.wheezyturbo.vital

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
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
    bg = Color(0xFFFBF1F0), surface = Color.White, raised = Color(0xFFF9EFEE),
    ink = Color(0xFF260B0F), muted = Color(0xFF7A565A), line = Color(0xFFF0DEDD),
    hero = Color(0xFFC4122F), onHero = Color.White, accent = Color(0xFFFFD3D0), onAccent = Color(0xFF7E0A1D),
    good = Color(0xFF16714A), bad = Color(0xFFB3122B),
)
private val Dark = Palette(
    bg = Color(0xFF160B0C), surface = Color(0xFF251416), raised = Color(0xFF362023),
    ink = Color(0xFFFFECEB), muted = Color(0xFFC29FA1), line = Color(0xFF3D2528),
    hero = Color(0xFFC91C38), onHero = Color.White, accent = Color(0xFFFFC2BE), onAccent = Color(0xFF6B0719),
    good = Color(0xFF7ADDAE), bad = Color(0xFFFF8B95),
)

@Composable
fun VitalTheme(content: @Composable () -> Unit) = KitTheme(Light, Dark, R.font.face, content)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        setContent {
            VitalTheme {
                val context = LocalContext.current
                val file = remember { JsonFile(context, "card") }
                var card by remember { mutableStateOf(loadCard(context)) }
                val snack = remember { Snack() }
                val update: Update = { change ->
                    card = change(card)
                    file.write(card.toJson())
                    syncLockScreen(context, card)
                }
                var viewing by rememberSaveable { mutableStateOf<String?>(null) }
                BackHandler(viewing != null) { viewing = null }

                Frame(snack) {
                    DetailHost(viewing) { id ->
                        val doc = card.documents.find { it.id == id }
                        if (doc == null) {
                            CardScreen(card, update, snack) { viewing = it }
                        } else {
                            Viewer(
                                doc,
                                onBack = { viewing = null },
                                onRename = { title ->
                                    update { c -> c.copy(documents = c.documents.map { if (it.id == doc.id) it.copy(title = title) else it }) }
                                },
                                onDelete = {
                                    viewing = null
                                    update { c -> c.copy(documents = c.documents.filter { it.id != doc.id }) }
                                    documentFile(context, doc.id).delete()
                                    snack.show("${doc.title} deleted")
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
