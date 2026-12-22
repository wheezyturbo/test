package com.wheezyturbo.kit

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.util.AtomicFile
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.Executors

fun newId(): String = UUID.randomUUID().toString()

fun ComponentActivity.edgeToEdge() = enableEdgeToEdge()

/** Starts an activity, or says so when no app on the phone can handle it. */
fun Context.open(intent: Intent) {
    runCatching { startActivity(intent) }.onFailure {
        Toast.makeText(this, "No app on this phone can do that", Toast.LENGTH_SHORT).show()
    }
}

fun Context.dial(number: String) = open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))

/**
 * A single JSON file in the app's private storage. Writes are atomic and run in order on
 * a background thread. An unreadable file is kept beside the original, never overwritten.
 */
class JsonFile(context: Context, private val name: String) {
    private val file = File(context.filesDir, "$name.json")
    private val atomic = AtomicFile(file)

    fun read(): JSONObject? {
        if (!file.exists()) return null
        return runCatching { JSONObject(atomic.readFully().decodeToString()) }.getOrElse {
            file.copyTo(File(file.parentFile, "$name.unreadable-${System.currentTimeMillis()}.json"))
            null
        }
    }

    fun write(json: JSONObject) {
        val bytes = json.toString().encodeToByteArray()
        io.execute {
            val out = atomic.startWrite()
            try {
                out.write(bytes)
                atomic.finishWrite(out)
            } catch (e: java.io.IOException) {
                atomic.failWrite(out)
            }
        }
    }

    private companion object {
        val io = Executors.newSingleThreadExecutor()
    }
}

fun <R> JSONArray?.mapObjects(f: (JSONObject) -> R): List<R> =
    if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }

fun <E> List<E>.toJsonArray(f: (E) -> JSONObject) = JSONArray().also { a -> forEach { a.put(f(it)) } }

/** Save and restore buttons that go through the system file picker. */
@Composable
fun BackupRow(app: String, export: () -> JSONObject, restore: (JSONObject) -> Unit, say: (String) -> Unit) {
    val context = LocalContext.current
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                val json = export().put("app", app).toString(1)
                context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.encodeToByteArray()) }
            }.onSuccess { say("Backup saved") }.onFailure { say("The backup could not be saved") }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
                val json = JSONObject(text)
                require(json.optString("app") == app)
                restore(json)
            }.onSuccess { say("Backup restored") }.onFailure { say("That file is not a $app backup") }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Pill("Back up", Modifier.weight(1f), Icons.Rounded.Upload, palette.raised, palette.ink) {
            save.launch("${app.lowercase()}-backup-${LocalDate.now()}.json")
        }
        Pill("Restore", Modifier.weight(1f), Icons.Rounded.Download, palette.raised, palette.ink) {
            load.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
        }
    }
}

/** Opens the system contact picker. Needs no contacts permission. */
@Composable
fun rememberContactPicker(onPick: (name: String, phone: String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            val columns = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            runCatching {
                context.contentResolver.query(uri, columns, null, null, null)?.use {
                    if (it.moveToFirst()) onPick(it.getString(0).orEmpty(), it.getString(1).orEmpty())
                }
            }
        }
    }
    return {
        runCatching {
            launcher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
        }.onFailure { Toast.makeText(context, "No contacts app found", Toast.LENGTH_SHORT).show() }
    }
}
