package id.siberllm.mobile.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import id.siberllm.mobile.*
import id.siberllm.mobile.data.*

@Composable
fun Catalog(state: ChatViewModel, hub: HubViewModel, choose: () -> Unit) {
    val repo = hub.repository
    val current by hub.transfer.collectAsState(null)
    var selection by remember { mutableStateOf<HubFile?>(null) }
    var token by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val search = { focus.clearFocus(); hub.search() }
    val searchList = rememberLazyListState()
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        if (repo == null) {
            OutlinedTextField(
                value = hub.query, onValueChange = { hub.query = it },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                shape = controlShape, singleLine = true, placeholder = { Text("Cari di Hugging Face") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (hub.query.isNotEmpty()) IconButton({ hub.query = ""; hub.search() }) {
                        Icon(Icons.Outlined.Close, "Hapus pencarian")
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() })
            )
            if (hub.query.isNotBlank()) Button(search, shape = controlShape) { Text("Cari") }
        }
        key(repo?.id) {
            LazyColumn(Modifier.weight(1f), state = if (repo == null) searchList else rememberLazyListState(),
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (repo != null) item {
                    RepositoryHeader(repo, hub.freeRam, requestAccess = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://huggingface.co/${repo.id}")))
                    }, manageToken = { token = true })
                }
                when {
                    hub.loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp)) }
                    hub.error != null -> item {
                        Text(hub.error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 6.dp))
                        TextButton({ if (repo == null) search() else hub.open(repo) }) { Text("Coba lagi") }
                        TextButton(choose) { Text("Pilih file GGUF") }
                    }
                    repo == null -> {
                        val results = hub.results
                        if (results == null) item { Text("Cari nama model, misalnya Gemma 3 1B.") }
                        if (results?.isEmpty() == true) item { Text("Model tidak ditemukan. Coba nama lain.") }
                        items(results.orEmpty(), key = { it.id }) { result ->
                            DataRow(result.id.substringAfter('/'),
                                result.id.substringBefore('/') + if (result.gated) " · Akses terbatas" else "", modelIcon) {
                                hub.open(result)
                                state.navigate(Page.FILES)
                            }
                        }
                    }
                    else -> {
                        val files = hub.files.orEmpty()
                        item {
                            Text("File GGUF (${files.size})", Modifier.padding(top = 6.dp, bottom = 2.dp),
                                style = MaterialTheme.typography.titleMedium)
                        }
                        if (files.isEmpty()) item { Text("Tidak ada file GGUF tunggal yang bisa diunduh.") }
                        items(files, key = { it.path }) { file ->
                            DataRow(file.name, "${bytes(file.size)} · ${fitLabel(file, hub)}", fileIcon,
                                subtitleColor = if (canFit(file, hub)) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.error) { selection = file }
                        }
                    }
                }
            }
        }
    }
    if (token) TokenPanel(hub) { token = false }
    selection?.let { file ->
        Panel("Unduh model", { selection = null }) {
            Text(file.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
            Fact("Ukuran", bytes(file.size))
            Fact("Ruang kosong", bytes(hub.space))
            Fact("RAM", fitLabel(file, hub))
            val reason = when {
                current != null -> "Selesaikan atau batalkan unduhan sebelumnya dari tab Model."
                !file.verified -> "Checksum SHA-256 tidak tersedia untuk file ini."
                file.size <= 0 || file.size >= hub.space -> "Ruang penyimpanan kurang."
                !canFit(file, hub) -> "Pilih model yang lebih kecil."
                repo?.gated == true && !hub.tokenSaved -> "Simpan token Hugging Face untuk mengakses model ini."
                else -> null
            }
            if (reason != null) Text(reason, Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error)
            Button({
                hub.start(file)
                selection = null
                hub.back()
                state.navigate(Page.MODEL)
            }, enabled = reason == null, shape = controlShape, modifier = Modifier.align(Alignment.End)) {
                Text("Unduh ${bytes(file.size)}")
            }
        }
    }
}

@Composable
private fun RepositoryHeader(repo: Repository, freeRam: Long, requestAccess: () -> Unit, manageToken: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(), shape = controlShape, color = colors.surfaceContainer,
        border = BorderStroke(0.5.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(repo.id.substringBefore('/'), style = MaterialTheme.typography.labelMedium, color = colors.primary)
            Text(repo.id.substringAfter('/'), style = MaterialTheme.typography.headlineSmall)
            HorizontalDivider(thickness = 0.5.dp)
            Text("Estimasi RAM untuk model · ${bytes(freeRam)}",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            if (repo.gated) {
                TextButton(requestAccess) { Text("Minta akses di Hugging Face") }
                TextButton(manageToken) { Text("Token Hugging Face") }
            }
        }
    }
}

private fun canFit(file: HubFile, hub: HubViewModel) = file.size + 300L * 1024 * 1024 <= hub.freeRam
private fun fitLabel(file: HubFile, hub: HubViewModel) = if (canFit(file, hub)) "Kemungkinan muat" else "RAM kurang"

@Composable
fun TransferStatus(state: ChatViewModel, hub: HubViewModel) {
    val current by hub.transfer.collectAsState(null)
    val item = current ?: return
    var cancel by remember { mutableStateOf(false) }
    HorizontalDivider(Modifier.padding(vertical = 14.dp))
    Text("Unduhan", style = MaterialTheme.typography.titleMedium)
    Text(item.file.name, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
    val label = when (item.state) {
        Download.PAUSED -> "Dijeda"
        Download.VERIFYING -> "Memeriksa file…"
        Download.READY -> "File terverifikasi"
        Download.FAILED -> item.error.orEmpty()
        else -> "Mengunduh"
    }
    Text("$label · ${bytes(item.received)} dari ${bytes(item.file.size)}", style = MaterialTheme.typography.bodyMedium)
    LinearProgressIndicator({ (item.received.toFloat() / item.file.size).coerceIn(0f, 1f) },
        Modifier.fillMaxWidth().padding(vertical = 10.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        when (item.state) {
            Download.ACTIVE -> TextButton({ hub.pause(item) }) { Text("Jeda") }
            Download.PAUSED, Download.FAILED -> TextButton({ hub.start(item.file) }) {
                Text(if (item.state == Download.FAILED && item.received == 0L) "Unduh ulang" else "Lanjutkan")
            }
            Download.READY -> Button({ state.activate(item) }, enabled = !state.busy, shape = controlShape) { Text("Gunakan model") }
        }
        Spacer(Modifier.weight(1f))
        TextButton({ cancel = true }, enabled = !state.busy) { Text(if (item.state == Download.READY) "Hapus" else "Batalkan") }
    }
    if (cancel) Panel("Hapus unduhan?", { cancel = false }) {
        Text(item.file.name, Modifier.padding(vertical = 8.dp))
        Button({ hub.cancel(item); cancel = false }, shape = controlShape, modifier = Modifier.align(Alignment.End)) {
            Text("Hapus unduhan")
        }
    }
}

@Composable
fun TokenPanel(hub: HubViewModel, close: () -> Unit) {
    var value by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    Panel("Hugging Face", close) {
        if (hub.tokenSaved) Text("Token tersimpan. Masukkan token baru untuk menggantinya.")
        OutlinedTextField(
            value = value, onValueChange = { value = it.trim() }, label = { Text("Token akses") },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), singleLine = true, shape = controlShape,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = { TextButton({ visible = !visible }) { Text(if (visible) "Sembunyikan" else "Tampilkan") } }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (hub.tokenSaved) TextButton({ hub.changeToken(null, close) }) { Text("Hapus token") }
            Spacer(Modifier.weight(1f))
            Button({ hub.changeToken(value, close) }, enabled = value.startsWith("hf_") && value.length > 3 && value.none { it.isWhitespace() },
                shape = controlShape) { Text("Simpan token") }
        }
    }
}
