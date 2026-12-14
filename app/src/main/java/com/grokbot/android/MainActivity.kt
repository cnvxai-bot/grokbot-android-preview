package com.grokbot.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Ink = Color(0xFF171717)
private val Sidebar = Color(0xFF1D1D1D)
private val Raised = Color(0xFF242424)
private val Hover = Color(0xFF303030)
private val Line = Color(0xFF353535)
private val PrimaryText = Color(0xFFE9E9E9)
private val SecondaryText = Color(0xFF999999)
private val Accent = Color(0xFFD8D8D8)
private val AgentNames = listOf("Grok Bot", "Code", "Research", "Writer")

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Ink,
    background = Ink,
    onBackground = PrimaryText,
    surface = Raised,
    onSurface = PrimaryText,
    surfaceVariant = Hover,
    onSurfaceVariant = SecondaryText,
    outline = Line
)

private val AppTypography = androidx.compose.material3.Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 25.sp, lineHeight = 31.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

data class Message(val fromUser: Boolean, val text: String)
data class Chat(
    val id: String,
    val title: String,
    val agent: String,
    val messages: List<Message> = emptyList(),
    val hidden: Boolean = false,
    val pinned: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(23, 23, 23)
        window.navigationBarColor = android.graphics.Color.rgb(23, 23, 23)
        setContent {
            MaterialTheme(colorScheme = DarkColors, typography = AppTypography) {
                Surface(Modifier.fillMaxSize(), color = Ink) { GrokBotApp() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GrokBotApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("grok-bot", 0) }
    var chats by remember { mutableStateOf(loadChats(prefs)) }
    var agentNames by remember { mutableStateOf(loadAgentNames(prefs)) }
    var agentDescriptions by remember { mutableStateOf(loadAgentDescriptions(prefs, agentNames.size)) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var sidebarExpanded by rememberSaveable { mutableStateOf(true) }
    var computerOpen by rememberSaveable { mutableStateOf(false) }
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var accountMenu by remember { mutableStateOf(false) }
    var accountName by rememberSaveable { mutableStateOf(prefs.getString("accountName", "Guest") ?: "Guest") }
    val width = LocalConfiguration.current.screenWidthDp
    val wide = width >= 760
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val currentChat = chats.firstOrNull { it.id == selectedId && !it.hidden }

    fun persistChats(next: List<Chat>) {
        chats = next
        prefs.edit().putString("chats", encodeChats(next)).apply()
    }

    fun createChat(agent: String = agentNames.first()) {
        val chat = Chat(UUID.randomUUID().toString(), "New chat", agent)
        persistChats(listOf(chat) + chats)
        selectedId = chat.id
        if (!wide) scope.launch { drawerState.close() }
    }

    fun selectChat(chat: Chat) {
        selectedId = chat.id
        if (!wide) scope.launch { drawerState.close() }
    }

    val sidebar: @Composable (Boolean) -> Unit = { expanded ->
        SidebarContent(
            expanded = expanded,
            chats = chats,
            selectedId = selectedId,
            agentNames = agentNames,
            query = query,
            onQuery = { query = it },
            onNewChat = { createChat() },
            onSelectChat = { selectChat(it) },
            onSelectAgent = { createChat(it) },
            onOpenOverlay = { overlay = it },
            accountName = accountName,
            onAccount = { accountMenu = true }
        )
    }

    if (wide) {
        Row(Modifier.fillMaxSize().background(Ink)) {
            sidebar(sidebarExpanded)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                ChatWorkspace(
                    chat = currentChat,
                    agentNames = agentNames,
                    onToggleSidebar = { sidebarExpanded = !sidebarExpanded },
                    onNewChat = { createChat() },
                    onOpenOverlay = { overlay = it },
                    onToggleComputer = { computerOpen = !computerOpen },
                    computerOpen = computerOpen,
                    onSend = { text ->
                        val target = currentChat ?: Chat(UUID.randomUUID().toString(), "New chat", agentNames.first())
                        selectedId = target.id
                        sendMessage(target, text, chats, ::persistChats)
                    },
                    onAgentChange = { agent ->
                        if (currentChat == null) createChat(agent)
                        else persistChats(chats.map { if (it.id == currentChat.id) it.copy(agent = agent) else it })
                    }
                )
            }
            if (computerOpen) ComputerPanel(onClose = { computerOpen = false }, modifier = Modifier.width(310.dp).fillMaxHeight())
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = { ModalDrawerSheet(drawerContainerColor = Sidebar) { sidebar(true) } },
            gesturesEnabled = true
        ) {
            ChatWorkspace(
                chat = currentChat,
                agentNames = agentNames,
                onToggleSidebar = { scope.launch { drawerState.open() } },
                onNewChat = { createChat() },
                onOpenOverlay = { overlay = it },
                onToggleComputer = { computerOpen = !computerOpen },
                computerOpen = computerOpen,
                onSend = { text ->
                    val target = currentChat ?: Chat(UUID.randomUUID().toString(), "New chat", agentNames.first())
                    selectedId = target.id
                    sendMessage(target, text, chats, ::persistChats)
                },
                onAgentChange = { agent ->
                    if (currentChat == null) createChat(agent)
                    else persistChats(chats.map { if (it.id == currentChat.id) it.copy(agent = agent) else it })
                }
            )
            if (computerOpen) ComputerDialog(onClose = { computerOpen = false })
        }
    }

    if (accountMenu) {
        AccountMenu(
            accountName = accountName,
            onDismiss = { accountMenu = false },
            onChoose = { action ->
                accountMenu = false
                when (action) {
                    "Settings" -> overlay = "Settings"
                    "Hidden chats" -> overlay = "Hidden chats"
                    "About" -> overlay = "About Grok Bot"
                    "Help Center" -> overlay = "Help Center"
                    "Send Feedback" -> overlay = "Send Feedback"
                    else -> overlay = action
                }
            }
        )
    }
    if (overlay != null) {
        AppOverlay(
            title = overlay!!,
            chats = chats,
            agentNames = agentNames,
            agentDescriptions = agentDescriptions,
            accountName = accountName,
            onDismiss = { overlay = null },
            onSaveAgents = { updated, descriptions ->
                val previousAgents = agentNames
                agentNames = updated.map { it.trim() }
                agentDescriptions = descriptions.map { it.trim() }
                prefs.edit()
                    .putString("agents", JSONArray(agentNames).toString())
                    .putString("agentDescriptions", JSONArray(agentDescriptions).toString())
                    .apply()
                chats = chats.map { chat ->
                    val previousIndex = previousAgents.indexOf(chat.agent)
                    if (previousIndex >= 0) chat.copy(agent = agentNames.getOrElse(previousIndex) { chat.agent }) else chat
                }
                prefs.edit().putString("chats", encodeChats(chats)).apply()
            },
            onSaveAccountName = { updated ->
                accountName = updated.trim()
                prefs.edit().putString("accountName", accountName).apply()
            },
            onUnhide = { id -> persistChats(chats.map { if (it.id == id) it.copy(hidden = false) else it }) },
            onHideChat = {
                currentChat?.let { current -> persistChats(chats.map { if (it.id == current.id) it.copy(hidden = true) else it }) }
                selectedId = null
                overlay = null
            },
            onUpdate = { overlay = "You're up to date" }
        )
    }
}

@Composable
private fun SidebarContent(
    expanded: Boolean,
    chats: List<Chat>,
    selectedId: String?,
    agentNames: List<String>,
    query: String,
    onQuery: (String) -> Unit,
    onNewChat: () -> Unit,
    onSelectChat: (Chat) -> Unit,
    onSelectAgent: (String) -> Unit,
    onOpenOverlay: (String) -> Unit,
    accountName: String,
    onAccount: () -> Unit
) {
    val visibleChats = chats.filter { !it.hidden && (query.isBlank() || it.title.contains(query, true) || it.agent.contains(query, true)) }
    Column(
        Modifier.width(if (expanded) 264.dp else 72.dp).fillMaxHeight().background(Sidebar)
            .padding(horizontal = if (expanded) 12.dp else 8.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            if (expanded) Text("GROK BOT", color = SecondaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            if (expanded) {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onNewChat).padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = PrimaryText, modifier = Modifier.size(18.dp))
                    Text("New chat", Modifier.padding(start = 7.dp), color = PrimaryText, fontSize = 13.sp)
                }
            } else {
                IconButton(onClick = onNewChat) { Icon(Icons.Default.Add, contentDescription = "New chat", tint = PrimaryText) }
            }
        }
        if (expanded) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
                placeholder = { Text("Search chats", color = SecondaryText, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = SecondaryText, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(9.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Line, unfocusedBorderColor = Line,
                    focusedContainerColor = Raised, unfocusedContainerColor = Raised,
                    cursorColor = PrimaryText, focusedTextColor = PrimaryText, unfocusedTextColor = PrimaryText
                )
            )
            Text("PINNED", Modifier.padding(start = 9.dp, top = 7.dp, bottom = 4.dp), color = SecondaryText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            agentNames.forEachIndexed { index, name ->
                SidebarRow(label = name, glyph = if (index == 0) "✳" else name.take(1), selected = false, expanded = true, onClick = { onSelectAgent(name) })
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("CHATS", Modifier.weight(1f).padding(start = 9.dp), color = SecondaryText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                IconButton(onClick = { onOpenOverlay("Hidden chats") }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.VisibilityOff, "Hidden chats", tint = SecondaryText, modifier = Modifier.size(15.dp))
                }
            }
        }
        if (!expanded) {
            agentNames.forEachIndexed { index, name ->
                SidebarRow(label = name, glyph = if (index == 0) "✳" else name.take(1), selected = false, expanded = false, onClick = { onSelectAgent(name) })
            }
            visibleChats.forEach { chat ->
                SidebarRow(label = chat.title, glyph = "·", selected = selectedId == chat.id, expanded = false, onClick = { onSelectChat(chat) })
            }
            IconButton(onClick = { onOpenOverlay("Hidden chats") }) { Icon(Icons.Default.VisibilityOff, "Hidden chats", tint = SecondaryText) }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(visibleChats, key = { it.id }) { chat ->
                    SidebarRow(
                        label = chat.title,
                        glyph = if (chat.pinned) "⌖" else "·",
                        selected = selectedId == chat.id,
                        expanded = true,
                        onClick = { onSelectChat(chat) },
                    )
                }
                if (visibleChats.isEmpty()) item {
                    Text(if (query.isBlank()) "Your conversations will appear here" else "No matching chats",
                        Modifier.padding(12.dp), color = SecondaryText, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.weight(if (expanded) 0f else 1f))
        if (expanded) {
            SidebarRow(label = "Plugins", glyph = "⌘", selected = false, expanded = true, onClick = { onOpenOverlay("Plugins") })
            SidebarRow(label = "Computer · Ready", glyph = "▣", selected = false, expanded = true, onClick = { onOpenOverlay("Computer status") })
            SidebarRow(label = accountName, glyph = accountName.take(1).uppercase(), selected = false, expanded = true, onClick = onAccount)
        } else {
            IconButton(onClick = { onOpenOverlay("Plugins") }) { Text("⌘", color = SecondaryText) }
            IconButton(onClick = onAccount) { Icon(Icons.Default.Person, "Account", tint = SecondaryText) }
        }
    }
}

@Composable
private fun SidebarRow(
    label: String,
    glyph: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .background(if (selected) Hover else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 9.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(glyph, color = if (selected) PrimaryText else SecondaryText, fontSize = 15.sp, modifier = Modifier.width(23.dp))
        if (expanded) Text(label, color = if (selected) PrimaryText else PrimaryText.copy(alpha = .85f), fontSize = 13.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ChatWorkspace(
    chat: Chat?,
    agentNames: List<String>,
    onToggleSidebar: () -> Unit,
    onNewChat: () -> Unit,
    onOpenOverlay: (String) -> Unit,
    onToggleComputer: () -> Unit,
    computerOpen: Boolean,
    onSend: (String) -> Unit,
    onAgentChange: (String) -> Unit
) {
    var draft by rememberSaveable(chat?.id) { mutableStateOf("") }
    var attachments by rememberSaveable(chat?.id) { mutableStateOf(listOf<String>()) }
    var modelMenu by remember { mutableStateOf(false) }
    var agentMenu by remember { mutableStateOf(false) }
    var attachmentMenu by remember { mutableStateOf(false) }
    var selectedModel by rememberSaveable { mutableStateOf("Auto") }
    val scroll = rememberScrollState()
    Scaffold(containerColor = Ink, topBar = {
        Row(
            Modifier.fillMaxWidth().height(58.dp).background(Ink).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleSidebar) { Icon(Icons.Default.Menu, "Open sidebar", tint = PrimaryText) }
            Column(Modifier.weight(1f)) {
                Text(chat?.agent ?: "Grok Bot", color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Ready", color = SecondaryText, fontSize = 11.sp)
            }
            IconButton(onClick = onNewChat) { Icon(Icons.Default.Add, "New chat", tint = SecondaryText) }
            IconButton(onClick = { onOpenOverlay("Settings") }) { Icon(Icons.Default.Tune, "Settings", tint = SecondaryText, modifier = Modifier.size(19.dp)) }
            Box {
                IconButton(onClick = { onOpenOverlay("Chat actions") }) { Icon(Icons.Default.MoreVert, "Chat actions", tint = SecondaryText) }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (chat == null || chat.messages.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("✳", color = PrimaryText, fontSize = 30.sp)
                    Spacer(Modifier.height(17.dp))
                    Text("What can I help with?", color = PrimaryText, fontSize = 25.sp, fontWeight = FontWeight.Medium)
                    Text("Ask anything, or choose a place to start.", Modifier.padding(top = 8.dp), color = SecondaryText, fontSize = 14.sp)
                    Spacer(Modifier.height(26.dp))
                    Column(Modifier.widthIn(max = 510.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Explain a complex idea simply", "Help me plan my week", "Write something creative").forEach { prompt ->
                            Surface(
                                Modifier.fillMaxWidth().clickable { onSend(prompt) },
                                shape = RoundedCornerShape(12.dp), color = Raised, border = androidx.compose.foundation.BorderStroke(1.dp, Line)
                            ) {
                                Row(Modifier.padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(prompt, Modifier.weight(1f), color = PrimaryText, fontSize = 13.sp)
                                    Icon(Icons.Default.ChevronRight, null, tint = SecondaryText, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(top = 18.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(chat.messages) { message ->
                        if (message.fromUser) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Surface(color = Raised, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
                                    Text(message.text, Modifier.widthIn(max = 540.dp).padding(horizontal = 16.dp, vertical = 12.dp), color = PrimaryText, fontSize = 14.sp)
                                }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                                Text("✳", Modifier.padding(end = 11.dp, top = 1.dp), color = PrimaryText, fontSize = 18.sp)
                                Text(message.text, Modifier.widthIn(max = 620.dp).padding(top = 3.dp), color = PrimaryText, fontSize = 14.sp, lineHeight = 22.sp)
                            }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Raised,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line)
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        if (attachments.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 7.dp)) {
                                attachments.forEach { name ->
                                    Surface(color = Hover, shape = RoundedCornerShape(7.dp)) {
                                        Row(Modifier.padding(start = 8.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(name, color = SecondaryText, fontSize = 11.sp)
                                            IconButton(onClick = { attachments = attachments - name }, modifier = Modifier.size(25.dp)) {
                                                Icon(Icons.Default.Close, "Remove $name", tint = SecondaryText, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 45.dp, max = 140.dp),
                            placeholder = { Text("Message Grok Bot", color = SecondaryText, fontSize = 14.sp) },
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                cursorColor = PrimaryText, focusedTextColor = PrimaryText, unfocusedTextColor = PrimaryText
                            )
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                IconButton(onClick = { attachmentMenu = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.AttachFile, "Add attachment", tint = SecondaryText, modifier = Modifier.size(19.dp))
                                }
                                DropdownMenu(expanded = attachmentMenu, onDismissRequest = { attachmentMenu = false }) {
                                    listOf("Add a file", "Add an image").forEach { choice ->
                                        DropdownMenuItem(text = { Text(choice) }, onClick = {
                                            attachments = attachments + if (choice.contains("image")) "image.png" else "document.pdf"
                                            attachmentMenu = false
                                        })
                                    }
                                }
                            }
                            Box {
                                TextButton(onClick = { modelMenu = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text(selectedModel, color = SecondaryText, fontSize = 12.sp)
                                    Icon(Icons.Default.ExpandMore, null, tint = SecondaryText, modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                                    listOf("Auto", "Grok 3", "Grok 3 Mini").forEach { model ->
                                        DropdownMenuItem(text = { Text(model) }, onClick = { selectedModel = model; modelMenu = false })
                                    }
                                }
                            }
                            IconButton(onClick = onToggleComputer, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Computer, "Computer controls", tint = if (computerOpen) PrimaryText else SecondaryText, modifier = Modifier.size(17.dp))
                            }
                            Box {
                                TextButton(onClick = { agentMenu = true }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                                    Text(chat?.agent ?: "Grok Bot", color = SecondaryText, fontSize = 12.sp, maxLines = 1)
                                    Icon(Icons.Default.ExpandMore, null, tint = SecondaryText, modifier = Modifier.size(16.dp))
                                }
                                DropdownMenu(expanded = agentMenu, onDismissRequest = { agentMenu = false }) {
                                    agentNames.forEach { agent ->
                                        DropdownMenuItem(text = { Text(agent) }, onClick = {
                                            onAgentChange(agent)
                                            agentMenu = false
                                        })
                                    }
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    val value = buildString {
                                        append(draft.trim())
                                        if (attachments.isNotEmpty()) {
                                            if (isNotEmpty()) append("\n\n")
                                            append("Attachments: ")
                                            append(attachments.joinToString())
                                        }
                                    }
                                    if (value.isNotBlank()) {
                                        onSend(value)
                                        draft = ""
                                        attachments = emptyList()
                                    }
                                },
                                enabled = draft.isNotBlank() || attachments.isNotEmpty(),
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(if (draft.isNotBlank() || attachments.isNotEmpty()) PrimaryText else Hover)
                            ) {
                                Icon(Icons.Default.Send, "Send message", tint = if (draft.isNotBlank() || attachments.isNotEmpty()) Ink else SecondaryText, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Text("Grok Bot can make mistakes. Check important information.", Modifier.padding(top = 8.dp), color = SecondaryText, fontSize = 10.sp)
            }
        }
    }
}

private fun sendMessage(target: Chat, text: String, chats: List<Chat>, persist: (List<Chat>) -> Unit) {
    val title = if (target.messages.isEmpty() || target.title == "New chat") text.take(38) else target.title
    val response = "I’m here to help. This is a local preview, so no message was sent to an external service."
    val updated = target.copy(title = title, messages = target.messages + listOf(Message(true, text), Message(false, response)))
    persist(listOf(updated) + chats.filterNot { it.id == updated.id })
}

@Composable
private fun AccountMenu(accountName: String, onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(14.dp), color = Raised, border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.widthIn(min = 250.dp).padding(10.dp)) {
                Text(accountName, Modifier.padding(horizontal = 10.dp, vertical = 8.dp), color = PrimaryText, fontWeight = FontWeight.SemiBold)
                Divider(color = Line)
                listOf("Edit profile", "Settings", "Plugins", "Hidden chats", "Help Center", "Send Feedback", "About Grok Bot", "Sign in", "Sign out").forEach { item ->
                    Text(item, Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onChoose(item) }.padding(horizontal = 10.dp, vertical = 11.dp), color = PrimaryText, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun AppOverlay(
    title: String,
    chats: List<Chat>,
    agentNames: List<String>,
    agentDescriptions: List<String>,
    accountName: String,
    onDismiss: () -> Unit,
    onSaveAgents: (List<String>, List<String>) -> Unit,
    onSaveAccountName: (String) -> Unit,
    onUnhide: (String) -> Unit,
    onHideChat: () -> Unit,
    onUpdate: () -> Unit
) {
    var section by remember(title) { mutableStateOf(if (title == "Settings") "General" else title) }
    var editedAgents by remember(title) { mutableStateOf(agentNames) }
    var editedDescriptions by remember(title) { mutableStateOf(agentDescriptions) }
    var editedAccountName by remember(title) { mutableStateOf(accountName) }
    var enabledPlugins by remember(title) { mutableStateOf(setOf<String>()) }
    val hiddenChats = chats.filter { it.hidden }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(.94f).widthIn(max = 560.dp).heightIn(min = 220.dp, max = 690.dp),
            shape = RoundedCornerShape(18.dp), color = Sidebar, border = androidx.compose.foundation.BorderStroke(1.dp, Line)
        ) {
            Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), color = PrimaryText, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close", tint = SecondaryText) }
                }
                Spacer(Modifier.height(8.dp))
                when {
                    title == "Settings" -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("General", "Agents", "Updates").forEach { tab ->
                                TextButton(onClick = { section = tab }) {
                                    Text(tab, color = if (section == tab) PrimaryText else SecondaryText)
                                }
                            }
                        }
                        Divider(color = Line)
                        when (section) {
                            "Agents" -> {
                                Text("Agent details", Modifier.padding(top = 12.dp, bottom = 8.dp), color = SecondaryText, fontSize = 13.sp)
                                editedAgents.forEachIndexed { index, name ->
                                    var value by remember(name) { mutableStateOf(name) }
                                    var description by remember(index) { mutableStateOf(editedDescriptions.getOrElse(index) { "" }) }
                                    OutlinedTextField(
                                        value = value, onValueChange = { value = it; editedAgents = editedAgents.toMutableList().also { list -> list[index] = it } },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), label = { Text("Agent name") }, singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = description,
                                        onValueChange = {
                                            description = it
                                            editedDescriptions = editedDescriptions.toMutableList().also { list ->
                                                while (list.size <= index) list.add("")
                                                list[index] = it
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                        label = { Text("Description") },
                                        minLines = 2,
                                        maxLines = 3
                                    )
                                }
                                Button(
                                    onClick = { onSaveAgents(editedAgents, editedDescriptions); onDismiss() },
                                    enabled = editedAgents.all { it.isNotBlank() },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryText, contentColor = Ink)
                                ) { Text("Save changes") }
                            }
                            "Updates" -> {
                                SettingsRow("Grok Bot 0.18.0", "You're on the latest version")
                                Button(onClick = onUpdate, colors = ButtonDefaults.buttonColors(containerColor = PrimaryText, contentColor = Ink)) { Text("Check for updates") }
                            }
                            else -> {
                                SettingsRow("Appearance", "Dark")
                                SettingsRow("Language", "System default")
                                SettingsRow("Keyboard shortcuts", "View available shortcuts")
                                SettingsRow("Privacy", "Local mock data stays on this device")
                            }
                        }
                    }
                    title == "Plugins" -> {
                        Text("Extend your agents with tools and integrations.", color = SecondaryText, fontSize = 13.sp)
                        listOf("Browser", "GitHub", "Local files").forEach { plugin ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(plugin, color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text("Preview mode · No external connection", color = SecondaryText, fontSize = 11.sp)
                                }
                                TextButton(onClick = {
                                    enabledPlugins = if (plugin in enabledPlugins) enabledPlugins - plugin else enabledPlugins + plugin
                                }) { Text(if (plugin in enabledPlugins) "Enabled" else "Enable") }
                            }
                            Divider(color = Line)
                        }
                    }
                    title == "Hidden chats" -> {
                        if (hiddenChats.isEmpty()) Text("Chats you hide will appear here.", Modifier.padding(vertical = 20.dp), color = SecondaryText)
                        hiddenChats.forEach { chat ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(chat.title, Modifier.weight(1f), color = PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                TextButton(onClick = { onUnhide(chat.id) }) { Text("Unhide") }
                            }
                        }
                    }
                    title == "Computer status" -> {
                        SettingsRow("Computer", "Ready")
                        SettingsRow("Connection", "Local preview")
                        SettingsRow("Available actions", "Screenshots · Input · Browser")
                    }
                    title == "Chat actions" -> {
                        SettingsRow("Conversation", "Hide this conversation from the sidebar")
                        TextButton(onClick = onHideChat) { Text("Hide chat", color = PrimaryText) }
                        TextButton(onClick = onDismiss) { Text("Done") }
                    }
                    title == "About Grok Bot" -> {
                        Text("Version 0.18.0 · Android preview", color = SecondaryText)
                        Text("A self-contained interface recreation. Chat replies and integrations are simulated locally.", Modifier.padding(top = 12.dp), color = PrimaryText, fontSize = 14.sp)
                    }
                    title == "Edit profile" -> {
                        Text("Account name", Modifier.padding(bottom = 8.dp), color = SecondaryText, fontSize = 13.sp)
                        OutlinedTextField(
                            value = editedAccountName,
                            onValueChange = { editedAccountName = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Name") }
                        )
                        Button(
                            onClick = { onSaveAccountName(editedAccountName); onDismiss() },
                            enabled = editedAccountName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryText, contentColor = Ink)
                        ) { Text("Save") }
                    }
                    title == "Help Center" || title == "Send Feedback" || title == "Sign in" || title == "Sign out" -> {
                        Text(when (title) {
                            "Help Center" -> "Help resources are not connected in this local preview."
                            "Send Feedback" -> "Thanks for helping improve Grok Bot."
                            else -> "Account actions are simulated in this local preview."
                        }, color = SecondaryText)
                        TextButton(onClick = onDismiss) { Text("Done") }
                    }
                    title == "You're up to date" -> Text("Grok Bot 0.18.0 is the latest version.", color = SecondaryText)
                    else -> Text("This panel is available in the local preview.", color = SecondaryText)
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(label, color = PrimaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(value, Modifier.padding(top = 4.dp), color = SecondaryText, fontSize = 12.sp)
        Divider(Modifier.padding(top = 12.dp), color = Line)
    }
}

@Composable
private fun ComputerPanel(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier, color = Sidebar, border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
        Column(Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Computer", Modifier.weight(1f), color = PrimaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Close computer panel", tint = SecondaryText) }
            }
            Spacer(Modifier.height(16.dp))
            Surface(color = Raised, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(170.dp)) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.Computer, null, tint = SecondaryText, modifier = Modifier.size(30.dp))
                    Text("Computer is ready", Modifier.padding(top = 10.dp), color = PrimaryText, fontSize = 13.sp)
                }
            }
            SettingsRow("Status", "Connected · Local preview")
            SettingsRow("Session", "No active task")
        }
    }
}

@Composable
private fun ComputerDialog(onClose: () -> Unit) {
    AppOverlay(
        title = "Computer status",
        chats = emptyList(),
        agentNames = AgentNames,
        agentDescriptions = defaultAgentDescriptions(),
        accountName = "Guest",
        onDismiss = onClose,
        onSaveAgents = { _, _ -> },
        onSaveAccountName = {},
        onUnhide = {},
        onHideChat = {},
        onUpdate = {}
    )
}

private fun loadChats(prefs: android.content.SharedPreferences): List<Chat> {
    val encoded = prefs.getString("chats", null) ?: return listOf(
        Chat("sample-1", "Ideas for a weekend trip", "Grok Bot", listOf(
            Message(true, "Help me plan a relaxed weekend trip."),
            Message(false, "Absolutely. Tell me your starting point, how far you’d like to travel, and whether you prefer nature, food, or a mix of both.")
        ), pinned = true),
        Chat("sample-2", "Kotlin Compose notes", "Code", listOf(
            Message(true, "What makes Jetpack Compose declarative?"),
            Message(false, "Compose describes UI as a function of state. When state changes, the affected parts of the UI are recomposed.")
        ))
    ).also { prefs.edit().putString("chats", encodeChats(it)).apply() }
    return runCatching {
        val array = JSONArray(encoded)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val messagesJson = item.optJSONArray("messages") ?: JSONArray()
            val messages = (0 until messagesJson.length()).map { i ->
                val message = messagesJson.getJSONObject(i)
                Message(message.optBoolean("user"), message.optString("text"))
            }
            Chat(
                id = item.getString("id"),
                title = item.optString("title", "New chat"),
                agent = item.optString("agent", "Grok Bot"),
                messages = messages,
                hidden = item.optBoolean("hidden"),
                pinned = item.optBoolean("pinned")
            )
        }
    }.getOrElse { emptyList() }
}

private fun encodeChats(chats: List<Chat>): String = JSONArray().apply {
    chats.forEach { chat ->
        put(JSONObject().apply {
            put("id", chat.id)
            put("title", chat.title)
            put("agent", chat.agent)
            put("hidden", chat.hidden)
            put("pinned", chat.pinned)
            put("messages", JSONArray().apply {
                chat.messages.forEach { message ->
                    put(JSONObject().put("user", message.fromUser).put("text", message.text))
                }
            })
        })
    }
}.toString()

private fun loadAgentNames(prefs: android.content.SharedPreferences): List<String> {
    val stored = prefs.getString("agents", null) ?: return AgentNames
    return runCatching {
        val values = JSONArray(stored)
        (0 until values.length()).map { values.getString(it) }.ifEmpty { AgentNames }
    }.getOrElse { AgentNames }
}

private fun defaultAgentDescriptions(): List<String> = listOf(
    "Your general-purpose assistant",
    "A focused coding assistant",
    "A research and analysis assistant",
    "A writing and editing assistant"
)

private fun loadAgentDescriptions(prefs: android.content.SharedPreferences, count: Int): List<String> {
    val stored = prefs.getString("agentDescriptions", null) ?: return defaultAgentDescriptions().take(count)
    return runCatching {
        val values = JSONArray(stored)
        (0 until count).map { index ->
            if (index < values.length()) values.optString(index) else defaultAgentDescriptions().getOrElse(index) { "" }
        }
    }.getOrElse { defaultAgentDescriptions().take(count) }
}
