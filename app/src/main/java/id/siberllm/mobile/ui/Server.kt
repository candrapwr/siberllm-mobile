package id.siberllm.mobile.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.siberllm.mobile.ChatViewModel
import id.siberllm.mobile.Page
import id.siberllm.mobile.server.*
import id.siberllm.mobile.data.NgrokToken
import kotlinx.coroutines.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun Server(state: ChatViewModel) {
    val service = state.service ?: return
    val status by service.state.collectAsState()
    val wifi by service.wifi.collectAsState()
    val stats by service.stats.values.collectAsState()
    var mode by remember { mutableStateOf(status.access) }
    var selecting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val token = remember { NgrokToken(context) }
    var saved by remember { mutableStateOf(token.saved) }
    var editToken by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        state.startServer(mode)
    }
    val active = status.running || status.starting
    val address = if (active) status.apiUrl else when (mode) {
        Access.WIFI -> wifi?.let { "http://${it.ip}:8080/v1" }
        Access.LOCAL -> "http://127.0.0.1:8080/v1"
        Access.NGROK -> null
    }
    val colors = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(state.model?.name ?: "Pilih model", style = MaterialTheme.typography.titleMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(when {
                        status.stopping -> "Menghentikan server…"
                        status.starting && mode == Access.NGROK -> "Menghubungkan ngrok…"
                        status.starting -> "Menyiapkan server…"
                        status.running -> "Aktif"
                        else -> "Berhenti"
                    }, style = MaterialTheme.typography.labelMedium,
                        color = if (status.running) colors.primary else colors.onSurfaceVariant)
                }
                Button(
                    onClick = {
                        if (active) service.stopServer()
                        else if (mode == Access.NGROK && !saved) editToken = true
                        else if (Build.VERSION.SDK_INT >= 33 &&
                            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) request.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else state.startServer(mode)
                    },
                    enabled = !status.stopping && (active || !state.busy && state.model != null && (mode != Access.WIFI || address != null)),
                    shape = controlShape,
                    colors = if (active) ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)
                        else ButtonDefaults.buttonColors()
                ) { Text(if (active) "Hentikan" else "Mulai") }
            }
            status.message?.let { Text(it, color = colors.error, modifier = Modifier.padding(vertical = 8.dp)) }
            if (state.model == null) TextButton({ state.navigate(Page.MODEL) }) { Text("Pilih model") }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Row(Modifier.fillMaxWidth().clickable(!active && !status.stopping) { selecting = true }.heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Mode", Modifier.weight(1f))
                Text(if (active) status.access.label else mode.label, style = MaterialTheme.typography.titleMedium)
                if (!active) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Pilih mode")
            }
            if (mode == Access.NGROK) {
                if (!active) Row(Modifier.fillMaxWidth().clickable { editToken = true }.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Authtoken", Modifier.weight(1f))
                    Text(if (saved) "Tersimpan" else "Atur token", color = colors.primary)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Atur authtoken")
                }
                Text("Alamat HTTPS dapat diakses lewat internet. Gunakan API key SiberLLM untuk klien.",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else Fact("IP Wi-Fi", wifi?.ip ?: "Belum terhubung")
            if (address != null) {
                ValueRow("Alamat API", address, status.running)
            } else if (mode == Access.WIFI) Text("Hubungkan ke Wi-Fi untuk mengaktifkan mode jaringan lokal.", color = colors.error)
            status.key?.let { ValueRow("API key", it, true, secret = true) }
            if (mode == Access.WIFI) Text("Gunakan Wi-Fi tepercaya. HTTP tidak mengenkripsi isi chat atau kunci.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("Statistik API", style = MaterialTheme.typography.titleMedium)
            Fact("Permintaan", stats.requests.toString())
            Fact("Sedang diproses", stats.active.toString())
            Fact("Gagal", stats.errors.toString())
            Fact("Kecepatan", if (stats.speed > 0) "%.1f t/detik".format(Locale.forLanguageTag("id-ID"), stats.speed) else "—")
            state.temperature?.let { Fact("Suhu baterai", "$it °C") }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("Log permintaan", style = MaterialTheme.typography.titleMedium)
            if (stats.log.isEmpty()) Text("Belum ada permintaan API.", modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        items(stats.log) { event ->
            Surface(
                Modifier.fillMaxWidth().padding(top = 6.dp), shape = controlShape, color = colors.surface,
                border = androidx.compose.foundation.BorderStroke(0.5.dp, colors.outlineVariant)
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(event.route, style = MaterialTheme.typography.titleMedium)
                        Text("${clock.format(Date(event.time))} · ${event.duration} ms",
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text(event.status.toString(), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium,
                        color = if (event.status >= 400) colors.error else colors.primary)
                }
            }
        }
    }
    if (editToken) NgrokPanel(saved) { saved = token.saved; editToken = false }
    if (selecting) Panel("Mode server", { selecting = false }) {
        Column(Modifier.selectableGroup()) {
            Access.entries.forEach { item ->
                Row(Modifier.fillMaxWidth().selectable(item == mode, role = Role.RadioButton) {
                    mode = item
                    selecting = false
                    if (item == Access.NGROK && !saved) editToken = true
                }.heightIn(min = 50.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.label, Modifier.weight(1f))
                    if (item == mode) Icon(Icons.Outlined.Check, null, tint = colors.primary)
                }
            }
        }
        Text("Jaringan lokal memakai Wi-Fi. ngrok menyediakan alamat HTTPS publik dan memerlukan authtoken.",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(6.dp))
    }
}

@Composable
private fun NgrokPanel(saved: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var value by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun update(remove: Boolean) {
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val store = NgrokToken(context)
                    if (remove) store.delete() else store.save(value.trim())
                }
                close()
            } catch (e: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }
    Panel("ngrok", close) {
        Text("Ambil authtoken dari dasbor ngrok. Token disimpan terenkripsi di perangkat.",
            style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp),
            label = { Text("Authtoken") }, singleLine = true, shape = controlShape, enabled = !busy,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        if (failed) Text("Token tidak dapat disimpan. Periksa dan coba lagi.", color = MaterialTheme.colorScheme.error)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (saved) TextButton({ update(true) }, enabled = !busy) { Text("Hapus token") }
            Spacer(Modifier.weight(1f))
            Button({ update(false) }, shape = controlShape, enabled = !busy && value.isNotBlank() && value.trim().none { it.isWhitespace() }) {
                Text("Simpan token")
            }
        }
    }
}

private val clock = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

@Composable
private fun ValueRow(label: String, value: String, canCopy: Boolean, secret: Boolean = false) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (secret) "••••••••••••" else value, style = MaterialTheme.typography.bodyMedium)
        }
        TextButton({
            val clip = ClipData.newPlainText(label, value)
            if (secret && Build.VERSION.SDK_INT >= 24) clip.description.extras = PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
        }, enabled = canCopy, shape = controlShape) { Text("Salin") }
    }
}
