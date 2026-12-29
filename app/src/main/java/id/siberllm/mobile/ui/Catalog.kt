package id.siberllm.mobile.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    LaunchedEffect(hub.files) { state.indexLocalMatches(hub.files.orEmpty()) }
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        if (repo == null) {
            CatalogSearch(hub.query, { hub.query = it }, search) { hub.query = ""; hub.search() }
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
                        if (results == null) item {
                            Text("Coba “Gemma 3 1B”", Modifier.padding(start = 12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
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
                            val stored = state.localModels.any { it.matches(file) }
                            val likelyStored = state.localModels.any { it.hasSameNameAndSize(file) }
                            DataRow(
                                file.name, if (stored) bytes(file.size) else "${bytes(file.size)} · ${fitLabel(file, hub)}",
                                fileIcon, subtitleColor = if (stored || canFit(file, hub)) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.error, status = when {
                                    stored -> "Sudah tersimpan"
                                    likelyStored -> "Nama dan ukuran cocok dengan model lokal"
                                    else -> null
                                }
                            ) { selection = file }
                        }
                    }
                }
            }
        }
    }
    if (token) TokenPanel(hub) { token = false }
    selection?.let { file ->
        val stored = state.localModels.any { it.matches(file) }
        Panel(if (stored) "Model tersimpan" else "Unduh model", { selection = null }) {
            Text(file.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
            Fact("Ukuran", bytes(file.size))
            if (stored) {
                Text("File ini tersedia di Model lokal.", Modifier.padding(top = 4.dp))
                FlatButton({
                    selection = null
                    hub.back()
                    state.navigate(Page.MODEL)
                }, Modifier.align(Alignment.End), secondary = true, icon = modelIcon) { Text("Buka Model lokal") }
                return@Panel
            }
            Fact("Ruang kosong", bytes(hub.space))
            Fact("RAM", fitLabel(file, hub))
            val reason = when {
                current != null && current?.state != Download.SAVED -> "Selesaikan atau batalkan unduhan sebelumnya dari tab Model."
                !file.verified -> "Checksum SHA-256 tidak tersedia untuk file ini."
                file.size <= 0 || file.size >= hub.space -> "Ruang penyimpanan kurang."
                !canFit(file, hub) -> "Pilih model yang lebih kecil."
                repo?.gated == true && !hub.tokenSaved -> "Simpan token Hugging Face untuk mengakses model ini."
                else -> null
            }
            if (reason != null) Text(reason, Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.error)
            FlatButton({
                hub.start(file)
                selection = null
                hub.back()
                state.navigate(Page.MODEL)
            }, enabled = reason == null, modifier = Modifier.align(Alignment.End), icon = downloadIcon) {
                Text("Unduh ${bytes(file.size)}")
            }
        }
    }
}

@Composable
private fun CatalogSearch(query: String, onChange: (String) -> Unit, onSearch: () -> Unit, onClear: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.padding(top = 12.dp, bottom = 2.dp).fillMaxWidth().clip(shape)
            .background(colors.surface).border(1.dp, if (focused) colors.primary else colors.outlineVariant, shape)
            .padding(start = 12.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, null, Modifier.size(19.dp), tint = colors.onSurfaceVariant)
        BasicTextField(
            query, onChange, singleLine = true, cursorBrush = SolidColor(colors.primary),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            modifier = Modifier.weight(1f).onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = "Nama model di Hugging Face" },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onSearch() }),
            decorationBox = { input ->
                Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 9.dp), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Cari di Hugging Face", color = colors.onSurfaceVariant,
                        maxLines = 1, style = MaterialTheme.typography.bodyLarge)
                    input()
                }
            }
        )
        if (query.isNotEmpty()) IconButton(onClear, Modifier.size(40.dp)) {
            Icon(Icons.Outlined.Close, "Hapus pencarian", Modifier.size(17.dp), tint = colors.onSurfaceVariant)
        }
        FlatButton(onSearch, enabled = query.isNotBlank()) { Text("Cari") }
    }
}

@Composable
private fun RepositoryHeader(repo: Repository, freeRam: Long, requestAccess: () -> Unit, manageToken: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(), shape = controlShape, color = colors.surfaceContainer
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
    if (item.state == Download.SAVED) {
        if (state.localModels.any { it.id == item.workId }) {
            val colors = MaterialTheme.colorScheme
            Surface(
                Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp), shape = controlShape,
                color = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer
            ) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                    Text("Unduhan berhasil. File tersedia di Model lokal.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        return
    }
    var cancel by remember(item.workId) { mutableStateOf(false) }
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    Text("Unduhan", style = MaterialTheme.typography.titleMedium)
    Text(item.file.name, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
    val label = when (item.state) {
        Download.PAUSED -> "Dijeda"
        Download.VERIFYING -> "Memeriksa file…"
        Download.READY -> item.error ?: "Menyimpan model…"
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
            Download.READY -> if (item.error != null) TextButton({ hub.finish(item) }) { Text("Coba simpan lagi") }
        }
        Spacer(Modifier.weight(1f))
        if (item.state != Download.READY || item.error != null) {
            TextButton({ cancel = true }, enabled = !state.busy) { Text("Batalkan") }
        }
    }
    if (cancel) Panel("Hapus unduhan?", { cancel = false }) {
        Text(item.file.name, Modifier.padding(vertical = 8.dp))
        FlatButton({ hub.cancel(item); cancel = false }, destructive = true, modifier = Modifier.align(Alignment.End)) {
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
            FlatButton({ hub.changeToken(value, close) }, enabled = value.startsWith("hf_") && value.length > 3 && value.none { it.isWhitespace() }) {
                Text("Simpan token")
            }
        }
    }
}
