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
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.siberllm.mobile.*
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
                Panel(if (page == Page.MODEL) "Model tidak bisa dipilih" else "Terjadi kendala", state::dismissError) {
                    Text(message, Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyLarge)
                    Button(state::dismissError, Modifier.align(Alignment.End), shape = controlShape) {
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
    Column(Modifier.statusBarsPadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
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
            if (state.page == Page.HISTORY || state.page == Page.CHAT && state.messages.isNotEmpty()) {
                IconButton({ state.select(0) }, enabled = !state.busy) {
                    Icon(newChatIcon, "Chat baru", Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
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
    val date = remember { DateFormat.getDateInstance(DateFormat.MEDIUM, indonesia) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (chats.isEmpty()) item { Text("Riwayat chat masih kosong.", Modifier.padding(top = 24.dp)) }
        items(chats, key = { it.id }) { chat ->
            DataRow(chat.title, date.format(Date(chat.updated)), historyIcon, enabled = !state.busy) {
                state.select(chat.id)
            }
        }
    }
}

@Composable
private fun ColumnScope.Chat(state: ChatViewModel, choose: () -> Unit, detail: Boolean, closeDetail: () -> Unit, chooseImage: () -> Unit) {
    val model = state.model
    if (model == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            if (state.busy) CircularProgressIndicator()
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Pilih model untuk mulai chat", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Button({ state.navigate(Page.SEARCH) }, shape = controlShape) { Text("Cari model") }
                TextButton(choose) { Text("Pilih file GGUF") }
            }
        }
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
            Fact("Panjang konteks", "${state.contextSize} token")
            Fact("Thread", state.threads.toString())
        }
    }
    val list = rememberLazyListState()
    val promptPending = state.messages.lastOrNull()?.role == "user"
    val showReply = state.answering || reply.text.isNotBlank()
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
        items(state.messages) { message ->
            if (message.role == "user") Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Column(Modifier.widthIn(max = maxBubble), horizontalAlignment = Alignment.End) {
                    message.image?.let { Photo(it, Modifier.heightIn(max = 160.dp).clip(controlShape)) }
                    Text(message.content, Modifier.widthIn(max = maxBubble)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp, 8.dp, 3.dp, 8.dp))
                    .padding(11.dp, 7.dp), color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.bodyLarge)
                }
            } else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Answer(message.content)
                if (message.finishReason == "length") {
                    Text(
                        "Jawaban mencapai batas token. Minta model melanjutkan jika perlu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (showReply) item {
            if (reply.text.isEmpty()) Text(if (state.loading) "Memuat model…" else "Menyiapkan jawaban…")
            else Answer(reply.text)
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
    val shape = RoundedCornerShape(10.dp)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth()
            .clip(shape).background(colors.surfaceContainer)
            .border(1.dp, if (state.draft.isNotEmpty()) colors.primary else colors.outlineVariant, shape),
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
            Box(Modifier.size(34.dp).background(if (enabled) colors.primary else colors.outlineVariant, controlShape),
                contentAlignment = Alignment.Center) {
                val tint = if (enabled) colors.onPrimary else colors.onSurfaceVariant
                if (state.answering) {
                    Box(Modifier.size(12.dp).background(tint, RoundedCornerShape(2.dp))
                        .semantics { contentDescription = "Stop" })
                } else Icon(sendIcon, "Kirim", Modifier.size(19.dp), tint = tint)
            }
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
