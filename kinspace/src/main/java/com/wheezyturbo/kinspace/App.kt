package com.wheezyturbo.kinspace

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wheezyturbo.kit.DetailHost
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.FloatingTabs
import com.wheezyturbo.kit.Frame
import com.wheezyturbo.kit.RoundIcon
import com.wheezyturbo.kit.Snack
import com.wheezyturbo.kit.Tab
import com.wheezyturbo.kit.palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Everything a screen may need, passed as one value. */
class Kin(val vault: Vault, val update: Update, val store: Store, val snack: Snack, val go: (String?) -> Unit)

private sealed interface Start {
    data object Loading : Start
    data object Broken : Start
    data object Ready : Start
}

@Composable
fun KinspaceApp() {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val snack = remember { Snack() }
    var start by remember { mutableStateOf<Start>(Start.Loading) }
    var vault by remember { mutableStateOf<Vault?>(null) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { store.load() } }
            .onSuccess { vault = it; start = Start.Ready }
            .onFailure { start = Start.Broken }
    }

    Frame(snack) {
        val v = vault
        when {
            start == Start.Loading -> Unit
            // Never fall through to a fresh vault here: saving one would replace the unreadable file.
            start == Start.Broken -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Empty(
                    Icons.Rounded.WarningAmber, "Your vault can't be opened",
                    "Nothing was changed. Restart the phone and try again. If it still fails, clear Kinspace's storage and rejoin from another family phone or a family pack.",
                )
            }
            v == null -> Welcome(store, snack) { vault = it; store.save(it) }
            else -> Main(v, { change -> vault = vault?.let(change)?.also(store::save) }, store, snack)
        }
    }
}

@Composable
private fun Main(vault: Vault, update: Update, store: Store, snack: Snack) {
    // Screens above the tabs, newest last: "person:<id>", "doc:<id>" or "family".
    var trail by rememberSaveable { mutableStateOf("") }
    val stack = trail.split("|").filter { it.isNotEmpty() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val kin = Kin(vault, update, store, snack) { to ->
        trail = (if (to == null) stack.dropLast(1) else stack + to).joinToString("|")
    }
    BackHandler(stack.isNotEmpty()) { kin.go(null) }

    DetailHost(stack.lastOrNull()) { screen ->
        val id = screen?.substringAfter(':')
        val person = vault.people.find { it.id == id }
        val doc = vault.live.find { it.id == id }
        when {
            screen == "family" -> FamilyScreen(kin)
            person != null -> PersonScreen(kin, person)
            doc != null -> DocScreen(kin, doc)
            else -> Box(Modifier.fillMaxSize()) {
                AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") {
                    when (it) {
                        0 -> HomeScreen(kin)
                        1 -> FilesScreen(kin) { adding = true }
                        else -> DatesScreen(kin)
                    }
                }
                Box(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 20.dp, bottom = 92.dp)) {
                    RoundIcon(Icons.Rounded.DocumentScanner, "Add document", Modifier.padding(0.dp), palette.hero, palette.onHero) { adding = true }
                }
                FloatingTabs(
                    listOf(Tab(Icons.Rounded.Home, "Home"), Tab(Icons.Rounded.FolderCopy, "Files"), Tab(Icons.Rounded.CalendarMonth, "Dates")),
                    tab, Modifier.align(Alignment.BottomCenter),
                ) { tab = it }
            }
        }
    }
    if (adding) AddSheet(kin, null) { adding = false }
}
