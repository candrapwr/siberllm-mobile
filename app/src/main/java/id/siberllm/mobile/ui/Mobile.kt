package id.siberllm.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.siberllm.mobile.*
import id.siberllm.mobile.data.Conversation
import id.siberllm.mobile.data.ModelInfo
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val tabs = listOf(Page.CHAT, Page.MODEL, Page.SERVER, Page.SETTINGS)
private val labels = listOf("Chat", "Model", "Server", "Pengaturan")
private val icons = listOf(chatIcon, modelIcon, serverIcon, Icons.Outlined.Settings)
private val indonesia = Locale.forLanguageTag("id-ID")

fun bytes(n: Long) = if (n >= 1L shl 30) "%.1f GB".format(indonesia, n / 1073741824.0) else "${(n + 524288) shr 20} MB"
private fun speed(value: Double) = if (value > 0) "%.1f t/detik".format(indonesia, value) else "Siap"

@Composable
fun Mobile(state: ChatViewModel, hub: HubViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) state.import(it)
    }
    val choose = { picker.launch(arrayOf("*/*")) }
    val projectorPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) state.import(it, isProjector = true)
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) state.attach(it)
    }
    val page = state.page
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var detail by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val back = when (page) {
        Page.HISTORY -> Page.CHAT
        Page.ADVANCED -> Page.SETTINGS
        Page.SEARCH -> Page.MODEL
        Page.FILES -> Page.SEARCH
        else -> null
    }
    val goBack = {
        if (page == Page.FILES) hub.back()
        back?.let(state::navigate)
        Unit
    }
    BackHandler(back != null, onBack = goBack)
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { Header(state, back, goBack) { focus.clearFocus(); detail = true } },
        bottomBar = {
            if (back == null && !keyboardOpen) Tabs(state)
        }
    ) { inset ->
        Column(Modifier.fillMaxSize().padding(inset)) {
            if (page == Page.MODEL || page == Page.SETTINGS) hub.error?.let { message ->
                Panel("Hugging Face", hub::clearError) { Text(message, Modifier.padding(6.dp)) }
            }
            state.error?.let { message ->
                Panel("Terjadi kendala", state::dismissError) {
                    Text(message, Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyLarge)
                    FlatButton(state::dismissError, Modifier.align(Alignment.End)) {
                        Text("Mengerti")
                    }
                }
            }
            when (page) {
                Page.CHAT -> Chat(state, choose, detail, { detail = false }) { imagePicker.launch(arrayOf("image/*")) }
                Page.HISTORY -> History(state)
                Page.SERVER -> Server(state)
                Page.MODEL -> Model(state, hub, choose) { projectorPicker.launch(arrayOf("*/*")) }
                Page.SETTINGS, Page.ADVANCED -> Settings(state, hub)
                Page.SEARCH, Page.FILES -> Catalog(state, hub, choose)
            }
        }
    }
}

@Composable
private fun Header(state: ChatViewModel, back: Page?, goBack: () -> Unit, openDetail: () -> Unit) {
    val model = state.model
    Column(Modifier.background(MaterialTheme.colorScheme.surface).statusBarsPadding()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp).heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (back != null) IconButton(goBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Kembali", Modifier.size(21.dp))
            }
            if (state.page == Page.CHAT) {
                IconButton({ state.navigate(Page.HISTORY) }, enabled = !state.busy) {
                    Icon(historyIcon, "Riwayat chat", Modifier.size(22.dp))
                }
            }
            if (state.page == Page.CHAT && model != null) {
                val reply by state.reply.collectAsState()
                Column(
                    Modifier.weight(1f).clickable(onClick = openDetail).padding(horizontal = 6.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(model.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Outlined.ArrowDropDown, "Detail model", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val status = if (state.loading) "Memuat…" else speed(reply.speed)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape))
                        Text(status, Modifier.padding(start = 6.dp), color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium)
                        state.temperature?.let {
                            Text("  ·  $it °C", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (state.page == Page.CHAT) {
                Text("Chat", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
            } else {
                val title = when (state.page) {
                    Page.HISTORY -> "Riwayat"
                    Page.ADVANCED -> "Lanjutan"
                    Page.SEARCH -> "Cari model"
                    Page.FILES -> "File model"
                    else -> labels[tabs.indexOf(state.page)]
                }
                Text(title, Modifier.weight(1f).padding(start = if (back == null && state.page != Page.CHAT) 10.dp else 4.dp),
                    style = MaterialTheme.typography.titleLarge)
            }
            if (state.page == Page.HISTORY || state.page == Page.CHAT && (model == null || state.messages.isNotEmpty())) {
                val enabled = !state.busy && (state.page == Page.HISTORY || state.messages.isNotEmpty() || state.draft.isNotBlank())
                IconButton({ state.select(0) }, enabled = enabled) {
                    Icon(newChatIcon, "Chat baru", Modifier.size(21.dp))
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp)
    }
}

@Composable
private fun Tabs(state: ChatViewModel) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(thickness = 0.5.dp)
            Row(Modifier.navigationBarsPadding().selectableGroup()) {
                tabs.forEachIndexed { i, tab ->
                    val selected = state.page == tab
                    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        Modifier.weight(1f).selectable(selected, !state.busy, Role.Tab) { state.navigate(tab) }
                            .heightIn(min = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.width(32.dp).height(2.dp).background(if (selected) color else Color.Transparent))
                        Column(Modifier.padding(horizontal = 2.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(icons[i], null, Modifier.size(19.dp), tint = color)
                            Text(labels[i], style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun History(state: ChatViewModel) {
    val chats by state.conversations.collectAsState(emptyList())
    var deleting by remember { mutableStateOf<Conversation?>(null) }
    val date = remember { DateFormat.getDateInstance(DateFormat.MEDIUM, indonesia) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (chats.isEmpty()) item { Text("Riwayat chat masih kosong.", Modifier.padding(top = 24.dp)) }
        items(chats, key = { it.id }) { chat ->
            DataRow(chat.title, date.format(Date(chat.updated)), historyIcon, enabled = !state.busy,
                onDelete = if (state.busy) null else ({ deleting = chat })) {
                state.select(chat.id)
            }
        }
    }
    deleting?.let { chat ->
        Panel("Hapus percakapan?", { deleting = null }) {
            Text(chat.title, style = MaterialTheme.typography.titleMedium)
            Text("Pesan dan lampiran percakapan ini akan dihapus dari perangkat.",
                Modifier.padding(top = 4.dp, bottom = 12.dp), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlatButton({ deleting = null }, secondary = true) { Text("Batal") }
                FlatButton({ deleting = null; state.deleteChat(chat.id) }, destructive = true) {
                    Text("Hapus percakapan")
                }
            }
        }
    }
}

@Composable
private fun EmptyChat(state: ChatViewModel, chooseFile: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        Modifier.fillMaxSize().background(colors.surfaceContainerLowest)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.Center
    ) {
        val viewportHeight = maxHeight
        Column(
            Modifier.widthIn(max = 384.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight).padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(132.dp).background(Brush.radialGradient(
                    listOf(colors.primary.copy(alpha = 0.17f), Color.Transparent)
                )), contentAlignment = Alignment.Center
            ) {
                Icon(modelWelcomeIcon, null, Modifier.size(87.dp), tint = colors.primary)
            }
            Text("Pilih model untuk mulai chat", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge)
            Text(
                "Cari model atau pilih file GGUF dari perangkatmu.",
                Modifier.padding(top = 6.dp, bottom = 18.dp),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            FlatButton({ state.navigate(Page.SEARCH) }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Search) {
                Text("Cari model")
            }
            Spacer(Modifier.height(8.dp))
            FlatButton(chooseFile, Modifier.fillMaxWidth(), secondary = true, icon = importIcon) {
                Text("Pilih file GGUF")
            }
            if (state.localModels.isNotEmpty()) {
                TextButton({ state.navigate(Page.MODEL) }, Modifier.padding(top = 4.dp)) {
                    Text("Lihat model lokal")
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Chat(state: ChatViewModel, choose: () -> Unit, detail: Boolean, closeDetail: () -> Unit, chooseImage: () -> Unit) {
    val model = state.model
    if (model == null) {
        if (state.busy) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        } else EmptyChat(state, choose)
        return
    }
    val reply by state.reply.collectAsState()
    val focus = LocalFocusManager.current
    if (detail) Panel(model.name, closeDetail) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
            ModelFacts(model)
            HorizontalDivider(Modifier.padding(vertical = 6.dp), thickness = 0.5.dp)
            Fact("Kecepatan", if (reply.speed > 0) speed(reply.speed) else "—")
            state.temperature?.let { Fact("Suhu baterai", "$it °C") }
            Fact("Context window", "${state.contextSize} token")
            Fact("Maks. token keluaran", state.maxOutputTokens?.let { "$it token" } ?: "Otomatis")
            Fact("Thinking effort", state.thinkingEffort.label)
            Fact("Thread", state.threads.toString())
        }
    }
    val list = rememberLazyListState()
    val promptPending = state.messages.lastOrNull()?.role == "user"
    val showReply = promptPending && state.answering
    val follow = remember { mutableStateOf(true) }
    LaunchedEffect(list.isScrollInProgress) {
        if (list.isScrollInProgress) follow.value = !list.canScrollForward
    }
    LaunchedEffect(state.messages.size, reply.text, showReply) {
        if (follow.value) {
            val last = state.messages.size - 1 + if (showReply) 1 else 0
            if (last >= 0) list.scrollToItem(last, Int.MAX_VALUE)
        }
    }
    val maxBubble = (LocalConfiguration.current.screenWidthDp.dp - 28.dp) * 0.86f
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(), state = list,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(state.messages.size + if (showReply) 1 else 0) { index ->
            val message = state.messages.getOrNull(index)
            if (message?.role == "user") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(Modifier.widthIn(max = maxBubble), horizontalAlignment = Alignment.End) {
                    message.image?.let { Photo(it, Modifier.heightIn(max = 160.dp).clip(controlShape)) }
                    Text(message.content, Modifier.widthIn(max = maxBubble)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp, 8.dp, 3.dp, 8.dp))
                    .padding(11.dp, 7.dp), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge)
                }
            } else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val text = message?.content ?: reply.text
                val reasoning = if (message == null) reply.reasoning else message.reasoning.orEmpty()
                if (reasoning.isNotBlank()) Thinking(reasoning, active = message == null && text.isBlank())
                if (text.isNotBlank()) Answer(text)
                else if (message == null && reasoning.isBlank()) {
                    Text(if (state.loading) "Memuat model…" else "Menyiapkan jawaban…")
                }
                if (message?.finishReason == "length") {
                    val budget = message.outputBudget
                    val limit = budget?.let { "%,d".format(indonesia, it.limit) + " token" } ?: "token"
                    val phase = when {
                        budget == null && text.isBlank() -> "Model mencapai batas token saat Thinking (length)."
                        budget == null -> "Model mencapai batas token saat menjawab (length)."
                        text.isBlank() -> "Thinking mencapai batas $limit."
                        else -> "Jawaban mencapai batas $limit."
                    }
                    val guidance = when {
                        budget == null -> ""
                        budget?.contextLimited == true && text.isBlank() -> "Naikkan context window atau turunkan Thinking effort."
                        budget?.contextLimited == true -> "Naikkan context window atau ringkas input."
                        text.isBlank() -> "Naikkan maks. token keluaran atau turunkan Thinking effort."
                        else -> "Minta model melanjutkan jika perlu."
                    }
                    Text(
                        "$phase $guidance".trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (text.isBlank() && message?.finishReason != null) {
                    Text("Model berhenti tanpa jawaban (finish_reason: ${message.finishReason}).",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (state.interrupted && !state.busy) {
        Text("Pemuatan model terhenti. Coba lagi atau pilih model lain.", Modifier.padding(horizontal = 14.dp))
    }
    if (promptPending && !state.busy) TextButton({ state.send(true) }, Modifier.padding(horizontal = 12.dp), shape = controlShape) {
        Text("Coba lagi")
    }
    state.photo?.let {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Photo(it.name, Modifier.size(64.dp).clip(controlShape))
            IconButton(state::removePhoto, enabled = !state.busy) { Icon(Icons.Outlined.Close, "Hapus gambar") }
        }
    }
    val colors = MaterialTheme.colorScheme
    HorizontalDivider(thickness = 0.5.dp)
    Row(
        Modifier.fillMaxWidth().background(colors.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        verticalAlignment = Alignment.Bottom
    ) {
        if (model.projectorSize > 0L) {
            IconButton(chooseImage, enabled = !state.busy) {
                Icon(Icons.Outlined.Add, "Lampirkan gambar", Modifier.size(21.dp))
            }
        }
        BasicTextField(
            value = state.draft, onValueChange = { state.draft = it },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp), maxLines = 5, enabled = !state.busy,
            decorationBox = { field ->
                Box(Modifier.padding(start = 15.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                    contentAlignment = Alignment.CenterStart) {
                    if (state.draft.isEmpty()) Text("Tulis pesan…", color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge)
                    field()
                }
            }
        )
        val enabled = state.answering || !state.busy && (state.draft.isNotBlank() || state.photo != null)
        IconButton(
            onClick = {
                if (state.answering) state.stop()
                else {
                    focus.clearFocus()
                    follow.value = true
                    state.send()
                }
            },
            enabled = enabled, modifier = Modifier.size(48.dp)
        ) {
            if (state.answering) {
                Box(Modifier.size(12.dp).background(colors.primary, RoundedCornerShape(2.dp))
                    .semantics { contentDescription = "Stop" })
            } else Icon(sendIcon, "Kirim", Modifier.size(21.dp))
        }
    }
}

@Composable
private fun Thinking(text: String, active: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(controlShape).background(colors.surfaceContainer)) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded }.heightIn(min = 44.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (active) CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            Text(
                if (active) "Thinking · sedang berpikir…" else "Thinking",
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant
            )
            Icon(
                if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                if (expanded) "Sembunyikan proses berpikir" else "Tampilkan proses berpikir",
                Modifier.size(20.dp), tint = colors.onSurfaceVariant
            )
        }
        if (expanded) SelectionContainer(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun Answer(text: String) {
    val formatted = remember(text) {
        val content = text.replace(bullet, "• ").replace(numbered, "$1 ")
        buildAnnotatedString {
            var start = 0
            for (match in boldText.findAll(content)) {
                append(content.substring(start, match.range.first))
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(match.groupValues[1]) }
                start = match.range.last + 1
            }
            append(content.substring(start))
        }
    }
    SelectionContainer { Text(formatted, style = MaterialTheme.typography.bodyLarge) }
}

private val bullet = Regex("""(?m)^\* +""")
private val numbered = Regex("""(?m)^(\d+\.) +""")
private val boldText = Regex("""\*\*([^*\n]+)\*\*""")
