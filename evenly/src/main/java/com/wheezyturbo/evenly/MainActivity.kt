package com.wheezyturbo.evenly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.wheezyturbo.kit.FloatingTabs
import com.wheezyturbo.kit.Frame
import com.wheezyturbo.kit.JsonFile
import com.wheezyturbo.kit.KitTheme
import com.wheezyturbo.kit.Money
import com.wheezyturbo.kit.Palette
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.Tab
import com.wheezyturbo.kit.edgeToEdge

private val Light = Palette(
    bg = Color(0xFFEDF1FC), surface = Color.White, raised = Color(0xFFEEF1FA),
    ink = Color(0xFF0D1433), muted = Color(0xFF59628A), line = Color(0xFFDBE1F3),
    hero = Color(0xFF1F34D6), onHero = Color.White, accent = Color(0xFFFFD84D), onAccent = Color(0xFF2B2200),
    good = Color(0xFF0B7A55), bad = Color(0xFFC8321F),
)
private val Dark = Palette(
    bg = Color(0xFF0A0E1C), surface = Color(0xFF151B31), raised = Color(0xFF212A48),
    ink = Color(0xFFEAEEFF), muted = Color(0xFF97A2CB), line = Color(0xFF26304F),
    hero = Color(0xFF3D55F5), onHero = Color.White, accent = Color(0xFFFFD84D), onAccent = Color(0xFF2B2200),
    good = Color(0xFF66DDB0), bad = Color(0xFFFF8F7D),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        setContent {
            KitTheme(Light, Dark, R.font.face) {
                val context = LocalContext.current
                val file = remember { JsonFile(context, "budget") }
                var budget by remember {
                    mutableStateOf(
                        runCatching { file.read()?.let { Budget.fromJson(it, Money.defaultSymbol) } }.getOrNull()
                            ?: Budget(symbol = Money.defaultSymbol),
                    )
                }
                val snack = remember { Snack() }
                val update: Update = { change -> budget = change(budget); file.write(budget.toJson()) }
                var tab by rememberSaveable { mutableIntStateOf(0) }

                Frame(snack) {
                    if (!budget.ready) {
                        Setup(budget, first = true, snack = snack, update = update) {}
                    } else {
                        Box(Modifier.fillMaxSize()) {
                            AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") {
                                when (it) {
                                    0 -> WeekScreen(budget, update, snack)
                                    1 -> MovesScreen(budget, update, snack)
                                    else -> BillsScreen(budget, update, snack)
                                }
                            }
                            FloatingTabs(
                                listOf(
                                    Tab(Icons.Rounded.WaterDrop, "Week"),
                                    Tab(Icons.Rounded.SwapVert, "Activity"),
                                    Tab(Icons.AutoMirrored.Rounded.ReceiptLong, "Bills"),
                                ),
                                tab,
                                Modifier.align(Alignment.BottomCenter),
                            ) { tab = it }
                        }
                    }
                }
            }
        }
    }
}
