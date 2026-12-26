package dev.somaflo.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.somaflo.app.organizer.OrganizerItem
import dev.somaflo.app.research.CloudProvider
import dev.somaflo.app.research.ResearchClient
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val Ink = Color(0xFF111016)
private val Panel = Color(0xFF1C1A24)
private val SoftPanel = Color(0xFF25222F)
private val Lavender = Color(0xFFC4A7FF)
private val Muted = Color(0xFFB5B0C2)
private val Mint = Color(0xFF91D9C3)

private enum class AppPage(val label: String) {
    ASSISTANT("Assistant"),
    PLANNER("Planner"),
    SETTINGS("Settings")
}

private data class ChatLine(val fromUser: Boolean, val text: String)

@Composable
fun SomaFloApp(
    modelStatus: String,
    selectedProvider: CloudProvider,
    keyIsSaved: (String) -> Boolean,
    items: (String) -> List<OrganizerItem>,
    onImportModel: () -> Unit,
    onSend: (String, Boolean, (String) -> Unit) -> Unit,
    onSelectProvider: (CloudProvider) -> Unit,
    onSaveKey: (String, String) -> Unit,
    onRemoveKey: (String) -> Unit,
    onAddItem: (String, String, Long?) -> Long,
    onSetDone: (OrganizerItem, Boolean) -> Unit,
    onDeleteItem: (OrganizerItem) -> Unit
) {
    var page by remember { mutableStateOf(AppPage.ASSISTANT) }
    var listRefresh by remember { mutableIntStateOf(0) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lavender,
            onPrimary = Ink,
            secondary = Mint,
            background = Ink,
            surface = Panel,
            onSurface = Color(0xFFF5F1FF),
            onBackground = Color(0xFFF5F1FF),
            outline = Color(0xFF514D5E)
        )
    ) {
        Scaffold(containerColor = Ink) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
            ) {
                AppHeader()
                Spacer(Modifier.height(16.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (page) {
                        AppPage.ASSISTANT -> AssistantScreen(modelStatus, onImportModel, onSend)
                        AppPage.PLANNER -> PlannerScreen(
                            tasks = remember(listRefresh) { items("task") },
                            notes = remember(listRefresh) { items("note") },
                            onRefresh = { listRefresh++ },
                            onAddItem = onAddItem,
                            onSetDone = onSetDone,
                            onDeleteItem = onDeleteItem
                        )
                        AppPage.SETTINGS -> SettingsScreen(
                            selectedProvider = selectedProvider,
                            keyIsSaved = keyIsSaved,
                            onSelectProvider = onSelectProvider,
                            onSaveKey = onSaveKey,
                            onRemoveKey = onRemoveKey
                        )
                    }
                }
                NavigationBar(page = page, onSelect = { page = it })
            }
        }
    }
}

@Composable
private fun AppHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(Lavender, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("S", color = Ink, fontWeight = FontWeight.Bold, fontSize = 23.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text("Soma'flo", fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
            Text("Your private, everyday companion", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun NavigationBar(page: AppPage, onSelect: (AppPage) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 12.dp)
            .background(Panel, RoundedCornerShape(18.dp))
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppPage.entries.forEach { item ->
            val selected = item == page
            Surface(
                onClick = { onSelect(item) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) SoftPanel else Color.Transparent
            ) {
                Text(
                    item.label,
                    modifier = Modifier.padding(vertical = 13.dp),
                    color = if (selected) Lavender else Muted,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AssistantScreen(
    modelStatus: String,
    onImportModel: () -> Unit,
    onSend: (String, Boolean, (String) -> Unit) -> Unit
) {
    val messages = remember {
        mutableStateListOf(
            ChatLine(false, "Hello! I'm Soma'flo. Load a compatible local model for private offline chat, or turn on live research when you need current information.")
        )
    }
    var draft by remember { mutableStateOf("") }
    var onlineResearch by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Panel),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("OFFLINE MODE", color = Mint, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                Spacer(Modifier.height(4.dp))
                Text(modelStatus, color = Muted, fontSize = 13.sp)
                if (!modelStatus.startsWith("Offline model ready")) {
                    TextButton(onClick = onImportModel) {
                        Text("Import a .litertlm model")
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Live research", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    if (onlineResearch) "Search and AI providers will receive this question"
                    else "Off — questions stay on this device",
                    color = Muted,
                    fontSize = 11.sp
                )
            }
            Switch(checked = onlineResearch, onCheckedChange = { onlineResearch = it })
        }

        val scrollState = rememberScrollState()
        LaunchedEffect(messages.size) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Panel, RoundedCornerShape(20.dp))
                .padding(12.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            messages.forEach { message ->
                ChatBubble(message)
            }
            if (waiting) Text("Soma'flo is thinking…", color = Muted, fontSize = 13.sp)
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Ask, plan, or think out loud…") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(16.dp)
        )
        Button(
            onClick = {
                val prompt = draft.trim()
                if (prompt.isNotEmpty() && !waiting) {
                    messages += ChatLine(true, prompt)
                    draft = ""
                    waiting = true
                    onSend(prompt, onlineResearch) { answer ->
                        messages += ChatLine(false, answer)
                        waiting = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            enabled = draft.isNotBlank() && !waiting,
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (onlineResearch) "Research online" else "Send privately")
        }
    }
}

@Composable
private fun ChatBubble(message: ChatLine) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.88f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (message.fromUser) Color(0xFF393147) else SoftPanel
            )
        ) {
            Text(
                message.text,
                modifier = Modifier.padding(12.dp),
                color = Color(0xFFF4F0FC),
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun PlannerScreen(
    tasks: List<OrganizerItem>,
    notes: List<OrganizerItem>,
    onRefresh: () -> Unit,
    onAddItem: (String, String, Long?) -> Long,
    onSetDone: (OrganizerItem, Boolean) -> Unit,
    onDeleteItem: (OrganizerItem) -> Unit
) {
    var showTasks by remember { mutableStateOf(true) }
    var draft by remember { mutableStateOf("") }
    var reminderAt by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val currentKind = if (showTasks) "task" else "note"
    val currentItems = if (showTasks) tasks else notes
    val context = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        Text("Your day, in one place", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        Text("Everything here is saved locally on this device.", color = Muted, fontSize = 12.sp)
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterPill("Tasks", showTasks) { showTasks = true; error = null }
            FilterPill("Notes", !showTasks) { showTasks = false; error = null }
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (showTasks) "What needs doing?" else "Capture a thought…") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(16.dp)
        )
        if (showTasks) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    reminderAt?.let {
                        "Reminder: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))}"
                    } ?: "Add an optional notification",
                    modifier = Modifier.weight(1f),
                    color = Muted,
                    fontSize = 12.sp
                )
                TextButton(onClick = {
                    val now = Calendar.getInstance()
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            val selected = Calendar.getInstance().apply {
                                set(year, month, day)
                            }
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    selected.set(Calendar.HOUR_OF_DAY, hour)
                                    selected.set(Calendar.MINUTE, minute)
                                    selected.set(Calendar.SECOND, 0)
                                    selected.set(Calendar.MILLISECOND, 0)
                                    reminderAt = selected.timeInMillis
                                },
                                now.get(Calendar.HOUR_OF_DAY),
                                now.get(Calendar.MINUTE),
                                false
                            ).show()
                        },
                        now.get(Calendar.YEAR),
                        now.get(Calendar.MONTH),
                        now.get(Calendar.DAY_OF_MONTH)
                    ).show()
                }) {
                    Text(if (reminderAt == null) "Set time" else "Change")
                }
                if (reminderAt != null) {
                    TextButton(onClick = { reminderAt = null }) { Text("Clear") }
                }
            }
        }
        error?.let {
            Text(it, color = Color(0xFFFF9A9A), fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
        }
        Button(
            onClick = {
                try {
                    onAddItem(currentKind, draft, if (showTasks) reminderAt else null)
                    draft = ""
                    reminderAt = null
                    error = null
                    onRefresh()
                } catch (exception: Exception) {
                    error = exception.message ?: "Couldn't save this item."
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = draft.isNotBlank(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (showTasks) "Add task" else "Save note")
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (currentItems.isEmpty()) {
                item {
                    Text(
                        if (showTasks) "No tasks yet. Add something you want to remember." else "Your notes will appear here.",
                        color = Muted,
                        modifier = Modifier.padding(vertical = 18.dp),
                        fontSize = 13.sp
                    )
                }
            }
            items(currentItems, key = { it.id }) { item ->
                OrganizerCard(
                    item = item,
                    isTask = showTasks,
                    onDone = { done -> onSetDone(item, done); onRefresh() },
                    onDelete = { onDeleteItem(item); onRefresh() }
                )
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) Lavender else Panel
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            color = if (selected) Ink else Muted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun OrganizerCard(
    item: OrganizerItem,
    isTask: Boolean,
    onDone: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Panel),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isTask) {
                Checkbox(checked = item.done, onCheckedChange = onDone)
                Spacer(Modifier.width(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    item.text,
                    color = if (item.done) Muted else Color(0xFFF4F0FC),
                    fontSize = 14.sp
                )
                item.reminderAt?.let {
                    Text(
                        "Reminder · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it))}",
                        color = Mint,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            TextButton(onClick = onDelete) { Text("Delete", color = Muted) }
        }
    }
}

@Composable
private fun SettingsScreen(
    selectedProvider: CloudProvider,
    keyIsSaved: (String) -> Boolean,
    onSelectProvider: (CloudProvider) -> Unit,
    onSaveKey: (String, String) -> Unit,
    onRemoveKey: (String) -> Unit
) {
    var refresh by remember { mutableIntStateOf(0) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Private by default", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Offline chat never sends your prompt to a cloud provider. Live research is only used when you switch it on in chat.",
                color = Muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("AI provider for research", fontWeight = FontWeight.SemiBold)
                    Text("Used to summarize search results.", color = Muted, fontSize = 12.sp)
                    CloudProvider.entries.forEach { provider ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = provider == selectedProvider,
                                onClick = { onSelectProvider(provider) }
                            )
                            Text(provider.label, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        item {
            ApiKeyCard(
                title = "Tavily web search",
                description = "Required for finding current web sources.",
                keyName = ResearchClient.TAVILY_KEY,
                isSaved = keyIsSaved(ResearchClient.TAVILY_KEY),
                refreshKey = refresh,
                onSave = onSaveKey,
                onRemove = onRemoveKey,
                onRefresh = { refresh++ }
            )
        }
        items(CloudProvider.entries, key = { it.key }) { provider ->
            ApiKeyCard(
                title = "${provider.label} API",
                description = "Used only when live research is enabled and this provider is selected.",
                keyName = provider.key,
                isSaved = keyIsSaved(provider.key),
                refreshKey = refresh,
                onSave = onSaveKey,
                onRemove = onRemoveKey,
                onRefresh = { refresh++ }
            )
        }
        item {
            Text(
                "Keys are encrypted with Android Keystore on this device. Research sends your question to Tavily and, if selected, the chosen AI provider. Provider terms and usage charges apply.",
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
    }
}

@Composable
private fun ApiKeyCard(
    title: String,
    description: String,
    keyName: String,
    isSaved: Boolean,
    refreshKey: Int,
    onSave: (String, String) -> Unit,
    onRemove: (String) -> Unit,
    onRefresh: () -> Unit
) {
    var secret by remember(keyName) { mutableStateOf("") }
    var error by remember(keyName) { mutableStateOf<String?>(null) }
    val saved = remember(keyName, refreshKey) { mutableStateOf(isSaved) }

    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(description, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = secret,
                onValueChange = { secret = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (saved.value) "Key saved securely" else "Paste API key") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                if (saved.value) {
                    TextButton(onClick = {
                        onRemove(keyName)
                        saved.value = false
                        secret = ""
                        error = null
                        onRefresh()
                    }) {
                        Text("Remove")
                    }
                }
                Button(
                    onClick = {
                        try {
                            require(secret.isNotBlank()) { "Enter an API key first." }
                            onSave(keyName, secret.trim())
                            saved.value = true
                            secret = ""
                            error = null
                            onRefresh()
                        } catch (exception: Exception) {
                            error = exception.message ?: "Could not save this key."
                        }
                    },
                    enabled = secret.isNotBlank()
                ) {
                    Text("Save key")
                }
            }
            error?.let { Text(it, color = Color(0xFFFF9A9A), fontSize = 12.sp) }
        }
    }
}

