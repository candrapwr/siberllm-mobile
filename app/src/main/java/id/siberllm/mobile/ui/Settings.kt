package id.siberllm.mobile.ui

import android.text.format.Formatter
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.siberllm.mobile.*
import id.siberllm.mobile.data.LocalModel
import id.siberllm.mobile.data.ModelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(0.65f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
    }
}

@Composable
fun ModelFacts(model: ModelInfo) {
    Fact("Ukuran model", bytes(model.size))
    Fact("Perkiraan kebutuhan RAM", bytes(model.need))
    Fact("Estimasi RAM untuk model", bytes(model.free))
    if (model.projectorSize > 0L) Fact("Proyektor gambar", bytes(model.projectorSize))
}

@Composable
fun Model(state: ChatViewModel, hub: HubViewModel, choose: () -> Unit, chooseProjector: () -> Unit) {
    var deleting by remember { mutableStateOf<LocalModel?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp)) {
        val progress = state.progress
        val model = state.model
        if (progress != null) {
            Text("Menyalin file", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            if (progress.total > 0) {
                LinearProgressIndicator({ (progress.done.toFloat() / progress.total).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                Text("${bytes(progress.done)} dari ${bytes(progress.total)}", Modifier.padding(top = 8.dp))
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(bytes(progress.done))
            }
        } else {
            if (model == null) Text("Pilih model untuk mulai chat.")
            else {
                Text(model.name, style = MaterialTheme.typography.titleLarge)
                Text("Dipilih", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                ModelFacts(model)
                if (model.fit == Fit.NO) Text("RAM kurang. Pilih model yang lebih kecil atau kurangi panjang konteks.", color = MaterialTheme.colorScheme.error)
                if (model.fit == Fit.TIGHT) Text("RAM hampir penuh. Tutup aplikasi lain sebelum mulai chat.")
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlatButton({ state.navigate(Page.SEARCH) }, Modifier.weight(1f), enabled = !state.busy,
                    icon = Icons.Outlined.Search) { Text("Cari model", textAlign = TextAlign.Center) }
                FlatButton(choose, Modifier.weight(1f), enabled = !state.busy, secondary = true,
                    icon = importIcon) { Text("Pilih file GGUF", textAlign = TextAlign.Center) }
            }
            TransferStatus(state, hub)
            if (model?.supportsVision == true) {
                HorizontalDivider(Modifier.padding(vertical = 14.dp))
                Text("Pengenalan gambar", style = MaterialTheme.typography.titleMedium)
                Text(if (model.projectorSize > 0L) "Aktif. Gunakan tombol + di chat untuk melampirkan gambar."
                    else "Pilih file mmproj yang cocok agar model bisa membaca gambar.",
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
                FlatButton(chooseProjector, enabled = !state.busy, secondary = true, icon = importIcon) {
                    Text(if (model.projectorSize > 0L) "Ganti proyektor" else "Pilih file mmproj")
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Model lokal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
            if (state.localModels.isEmpty()) {
                Text("Model yang diimpor atau diunduh akan muncul di sini.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.localModels.forEach { item ->
                    val active = item.id == state.activeModelId
                    DataRow(item.name, bytes(item.size) + if (active) " · Aktif" else "", modelIcon,
                        enabled = !state.busy && !active, selected = active,
                        onDelete = if (state.busy) null else ({ deleting = item })) {
                        state.selectModel(item)
                    }
                }
            }
        }
    }
    deleting?.let { item ->
        Panel("Hapus model?", { deleting = null }) {
            Text(item.name, style = MaterialTheme.typography.titleMedium)
            Text("File model akan dihapus dari penyimpanan aplikasi.",
                Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FlatButton({ deleting = null }, secondary = true) { Text("Batal") }
                FlatButton({ deleting = null; state.deleteModel(item) }, destructive = true) { Text("Hapus model") }
            }
        }
    }
}

@Composable
fun Settings(state: ChatViewModel, hub: HubViewModel) {
    var showToken by remember { mutableStateOf(false) }
    var showDevice by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showContext by remember { mutableStateOf(false) }
    var showOutput by remember { mutableStateOf(false) }
    if (showToken) TokenPanel(hub) { showToken = false }
    if (showDevice) DevicePanel(state.cores) { showDevice = false }
    if (showAbout) AboutPanel { showAbout = false }
    val themes = listOf("Ikuti sistem", "Terang", "Gelap")
    if (showContext) ContextPanel(state.contextSize, state.model?.maxContext, { showContext = false }) {
        state.configure(it, state.threads)
        showContext = false
    }
    if (showOutput) OutputTokensPanel(state.maxOutputTokens, state.contextSize, { showOutput = false }) {
        state.changeMaxOutputTokens(it)
        showOutput = false
    }
    var option by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        if (state.page == Page.SETTINGS) {
            Setting("Tampilan", themes[state.theme.ordinal]) { option = "Tampilan" }
            Setting("Hugging Face", if (hub.tokenSaved) "Token tersimpan" else "") { showToken = true }
            Setting("Info perangkat") { showDevice = true }
            Setting("Lanjutan") { state.navigate(Page.ADVANCED) }
            Setting("Tentang SiberLLM", "DataSiberLab") { showAbout = true }
        } else {
            Setting("Context window", "${state.contextSize} token", "Kapasitas total untuk pesan, riwayat, dan keluaran.") { showContext = true }
            Setting("Maks. token keluaran", state.maxOutputTokens?.let { "$it token" } ?: "Otomatis",
                "Thinking dan jawaban baru.") { showOutput = true }
            Setting("Thinking effort", state.thinkingEffort.label) { option = "Thinking effort" }
            Spacer(Modifier.height(12.dp))
            Setting("Jumlah thread", state.threads.toString()) { option = "Jumlah thread" }
            Text("Jumlah thread memengaruhi kecepatan dan suhu perangkat.", style = MaterialTheme.typography.bodyMedium)
        }
    }
    val title = option ?: return
    val values = when (title) {
        "Tampilan" -> themes
        "Thinking effort" -> ThinkingEffort.entries.map { it.label }
        else -> (1..state.cores).map { it.toString() }
    }
    val selected = when (title) {
        "Tampilan" -> state.theme.ordinal
        "Thinking effort" -> state.thinkingEffort.ordinal
        else -> state.threads - 1
    }
    Panel(title, { option = null }) {
        if (title == "Thinking effort") Text(
            "Otomatis mengikuti setelan Thinking bawaan model. Pilihan manual bergantung pada dukungan model.",
            style = MaterialTheme.typography.bodyMedium
        )
        val colors = MaterialTheme.colorScheme
        LazyColumn(Modifier.heightIn(max = 360.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items(values.size) { i ->
                val active = selected == i
                val color = if (active) colors.onPrimaryContainer else colors.onSurface
                Row(
                    Modifier.fillMaxWidth().clip(controlShape)
                        .background(if (active) colors.primaryContainer else colors.surface)
                        .selectable(selected = active, role = Role.RadioButton) {
                            when (title) {
                                "Tampilan" -> state.changeTheme(Theme.entries[i])
                                "Thinking effort" -> state.changeThinkingEffort(ThinkingEffort.entries[i])
                                else -> state.configure(state.contextSize, i + 1)
                            }
                            option = null
                        }.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(values[i], Modifier.weight(1f), color = color,
                        style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
                    if (active) Icon(Icons.Outlined.Check, null, Modifier.size(19.dp), tint = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun OutputTokensPanel(
    current: Int?, contextSize: Int, onClose: () -> Unit, onSave: (Int?) -> Unit
) {
    var input by remember { mutableStateOf(current?.toString().orEmpty()) }
    val value = input.toIntOrNull()?.takeIf { it > 0 }
    Panel("Maks. token keluaran", onClose) {
        OutlinedTextField(
            input, { input = it }, label = { Text("Jumlah token") },
            placeholder = { Text("Otomatis") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true, shape = controlShape, isError = input.isNotEmpty() && value == null,
            supportingText = {
                Text("Membatasi Thinking dan jawaban baru. Kosongkan untuk otomatis.")
            }
        )
        if (value != null && value >= contextSize) {
            Text("Context window hanya $contextSize token. Ruang untuk keluaran berkurang setelah input dihitung.",
                Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary)
        }
        FlatButton({ onSave(value) }, enabled = input.isEmpty() || value != null,
            modifier = Modifier.align(Alignment.End)) { Text("Simpan") }
    }
}

@Composable
private fun ContextPanel(current: Int, modelMaximum: Int?, onClose: () -> Unit, onSave: (Int) -> Unit) {
    var input by remember { mutableStateOf(current.toString()) }
    val value = input.toIntOrNull()?.takeIf { it in 1..(modelMaximum ?: DEFAULT_MAX_CONTEXT) }
    Panel("Context window", onClose) {
        OutlinedTextField(
            input, { input = it }, label = { Text("Jumlah token") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true, shape = controlShape, isError = input.isNotEmpty() && value == null,
            supportingText = {
                val maximumHint = modelMaximum?.let { "Model mendukung hingga $it token. " }
                    ?: "Sebelum memilih model, batas pengaturan ini $DEFAULT_MAX_CONTEXT token. "
                Text("Ini ruang total untuk input dan keluaran. ${maximumHint}Nilai lebih tinggi membutuhkan lebih banyak RAM.")
            }
        )
        FlatButton({ value?.let(onSave) }, enabled = value != null,
            modifier = Modifier.align(Alignment.End)) { Text("Simpan") }
    }
}

@Composable
private fun AboutPanel(onClose: () -> Unit) {
    val uri = LocalUriHandler.current
    Panel("Tentang SiberLLM", onClose) {
        Text("SiberLLM Mobile", style = MaterialTheme.typography.titleLarge)
        Text("DataSiberLab", style = MaterialTheme.typography.bodyMedium)
        TextButton({ uri.openUri("https://datasiber.com") }, contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text("datasiber.com")
        }
    }
}

@Composable
private fun DevicePanel(cores: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val info by produceState<DeviceInfo?>(null, context) {
        value = withContext(Dispatchers.IO) { deviceInfo(context.applicationContext) }
    }
    Panel("Info perangkat", onClose) {
        val device = info
        if (device == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Fact("Chipset", device.chip.ifBlank { "Tidak diketahui" })
                Fact("CPU logis", cores.toString())
                Fact("Arsitektur", device.abi.ifBlank { "Tidak diketahui" })
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                device.advertisedRam?.let { Fact("RAM fisik", Formatter.formatShortFileSize(context, it)) }
                Fact("RAM terbaca Android", "%.2f GiB".format(Locale.getDefault(), device.systemRam / (1L shl 30).toDouble()))
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Fact("Penyimpanan internal", Formatter.formatShortFileSize(context, device.totalStorage))
                Fact("Penyimpanan tersedia", Formatter.formatShortFileSize(context, device.freeStorage))
            }
        }
    }
}

@Composable
private fun Setting(label: String, value: String = "", description: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp, top = 5.dp, bottom = 5.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
    }
    HorizontalDivider()
}
