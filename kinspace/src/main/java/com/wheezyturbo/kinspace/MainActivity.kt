package com.wheezyturbo.kinspace

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.wheezyturbo.kit.Empty
import com.wheezyturbo.kit.KitTheme
import com.wheezyturbo.kit.Palette
import com.wheezyturbo.kit.Pill
import com.wheezyturbo.kit.edgeToEdge
import com.wheezyturbo.kit.palette
import java.io.File

private val Light = Palette(
    bg = Color(0xFFEAF2F3), surface = Color.White, raised = Color(0xFFEDF4F5),
    ink = Color(0xFF0B2328), muted = Color(0xFF50686D), line = Color(0xFFD5E3E5),
    hero = Color(0xFF0F4550), onHero = Color.White, accent = Color(0xFFFFBE85), onAccent = Color(0xFF3A1C02),
    good = Color(0xFF0D7257), bad = Color(0xFFBC3A22),
)
private val Dark = Palette(
    bg = Color(0xFF091416), surface = Color(0xFF122225), raised = Color(0xFF1D3135),
    ink = Color(0xFFE9F4F5), muted = Color(0xFF94AEB3), line = Color(0xFF24393D),
    hero = Color(0xFF17606E), onHero = Color.White, accent = Color(0xFFFFBE85), onAccent = Color(0xFF3A1C02),
    good = Color(0xFF6EDCB4), bad = Color(0xFFFF9A82),
)

/** Colours for people: a soft fill with a readable ink. */
val PersonColors = listOf(
    Color(0xFFFFBE85) to Color(0xFF3A1C02),
    Color(0xFF9FD8E3) to Color(0xFF06333C),
    Color(0xFFF3A9B8) to Color(0xFF470A1B),
    Color(0xFFB9DDA0) to Color(0xFF1B3808),
    Color(0xFFCDB9F2) to Color(0xFF2B1259),
    Color(0xFFF5DB7D) to Color(0xFF3B2C00),
)

@Composable
fun KinTheme(content: @Composable () -> Unit) = KitTheme(Light, Dark, R.font.face, content)

/** App lock: whether it is on, and how long the app has been out of sight. */
object Lock {
    private const val GRACE = 60_000L
    var open by mutableStateOf(false)
    private var left = 0L

    fun isOn(context: Context) = context.getSharedPreferences("lock", 0).getBoolean("on", false)
    fun set(context: Context, on: Boolean) = context.getSharedPreferences("lock", 0).edit().putBoolean("on", on).apply()
    fun leave() { left = SystemClock.elapsedRealtime() }
    fun needed(context: Context) = isOn(context) && (!open || (left > 0 && SystemClock.elapsedRealtime() - left > GRACE))
    fun passed() { open = true; left = 0 }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        if (!Lock.isOn(this)) Lock.passed()
        // Copies made for sharing are only needed until the other app has read them.
        if (savedInstanceState == null) File(cacheDir, "shared").deleteRecursively()
        scheduleReminders(this)
        setContent { KinTheme { if (Lock.open) KinspaceApp() else Box(Modifier.fillMaxSize().background(palette.bg)) } }
    }

    override fun onStart() {
        super.onStart()
        if (Lock.isOn(this)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Lock.needed(this)) startActivity(Intent(this, LockGate::class.java))
    }

    override fun onStop() {
        super.onStop()
        if (Lock.open) Lock.leave()
    }
}

/** Covers the app until the phone's own fingerprint, face or PIN check passes. */
class LockGate : ComponentActivity() {
    private val check = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) {
            Lock.passed()
            finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun ask() {
        val intent = getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent("Unlock Kinspace", null)
        // Null means the screen lock was removed from the phone, so there is nothing left to check.
        if (intent == null) { Lock.set(this, false); Lock.passed(); finish() } else check.launch(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdge()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { moveTaskToBack(true) }
        })
        setContent {
            KinTheme {
                Box(Modifier.fillMaxSize().background(palette.bg), contentAlignment = Alignment.Center) {
                    Empty(Icons.Rounded.Lock, "Kinspace is locked", "Use your fingerprint, face or phone PIN.") { Pill("Unlock") { ask() } }
                }
            }
        }
        if (savedInstanceState == null) ask()
    }
}
