package com.nighthex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

private data class NightTheme(
    val background: Color,
    val surface: Color,
    val card: Color,
    val accent: Color,
    val muted: Color,
    val border: Color
)

private val NightThemes = mapOf(
    "default" to NightTheme(Color(0xFF050912), Color(0xFF0A1424), Color(0xFF0E1C31), Color(0xFF248CFF), Color(0xFF879BB7), Color(0xFF1B3150)),
    "hacker" to NightTheme(Color(0xFF050806), Color(0xFF0B140E), Color(0xFF102219), Color(0xFF29C76F), Color(0xFF91A99A), Color(0xFF1B3A27)),
    "tactical" to NightTheme(Color(0xFF10130F), Color(0xFF191F18), Color(0xFF242E20), Color(0xFFB2C66B), Color(0xFFA0A98F), Color(0xFF3A4930)),
    "royal" to NightTheme(Color(0xFF100F12), Color(0xFF1A181D), Color(0xFF29252C), Color(0xFFC5A45C), Color(0xFFA99EAA), Color(0xFF403743))
)

private fun themeLabel(id: String, fa: Boolean): String = when (id) {
    "hacker" -> if (fa) "هکری" else "Hacker"
    "tactical" -> if (fa) "تاکتیکال" else "Tactical"
    "royal" -> if (fa) "سلطنتی" else "Royal"
    else -> if (fa) "پیش‌فرض" else "Default"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("nighthex", MODE_PRIVATE)
        setContent {
            val authViewModel: AuthViewModel = viewModel()
            val authState by authViewModel.state.collectAsState()
            LaunchedEffect(Unit) {
                SessionStore.read(this@MainActivity)?.let(authViewModel::restoreSession)
            }
            LaunchedEffect(authState.authenticated, authState.refreshToken) {
                if (authState.authenticated) authState.refreshToken?.let {
                    SessionStore.save(this@MainActivity, it)
                }
            }
            LaunchedEffect(authState.loading, authState.authenticated, authState.message) {
                if (!authState.loading && !authState.authenticated &&
                    authState.message.startsWith("Session expired")) {
                    SessionStore.clear(this@MainActivity)
                }
            }
            var preferredLanguage by remember {
                mutableStateOf(prefs.getString("language", "fa") ?: "fa")
            }
            var selectedTheme by remember {
                mutableStateOf(prefs.getString("theme", "default") ?: "default")
            }
            val language = if (authState.authenticated) authState.accountLanguage else preferredLanguage
            NighthexApp(
                language = language,
                onLanguageChange = { selected ->
                    if (authState.authenticated) authViewModel.changeLanguage(selected)
                    else {
                        preferredLanguage = selected
                        prefs.edit().putString("language", selected).apply()
                    }
                },
                selectedTheme = selectedTheme,
                onThemeChange = {
                    selectedTheme = it
                    prefs.edit().putString("theme", it).apply()
                },
                isAuthenticated = authState.authenticated,
                accessBlocked = authState.accessBlocked,
                blockReason = authState.blockReason,
                onAuthenticated = {},
                authViewModel = authViewModel,
                accessToken = authState.accessToken.orEmpty(),
                userId = authState.userId.orEmpty(),
                onSignOut = {
                    SessionStore.clear(this@MainActivity)
                    authViewModel.signOut()
                }
            )
        }
    }
}

@Composable
fun NighthexApp(
    language: String,
    onLanguageChange: (String) -> Unit,
    selectedTheme: String,
    onThemeChange: (String) -> Unit,
    isAuthenticated: Boolean,
    accessBlocked: Boolean,
    blockReason: String?,
    onAuthenticated: () -> Unit,
    authViewModel: AuthViewModel,
    accessToken: String,
    userId: String,
    onSignOut: () -> Unit
) {
    val fa = language == "fa"
    val palette = NightThemes[selectedTheme] ?: NightThemes.getValue("default")
    CompositionLocalProvider(
        LocalLayoutDirection provides if (fa) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                background = palette.background,
                surface = palette.surface,
                primary = palette.accent,
                secondary = palette.card,
                onBackground = Color.White,
                onSurface = Color.White
            )
        ) {
            if (accessBlocked) {
                Column(
                    modifier = Modifier.fillMaxSize().background(palette.background)
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("NIGHTHEX", color = palette.accent, fontSize = 26.sp,
                        fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Spacer(Modifier.height(20.dp))
                    Text(
                        if (fa) "دسترسی به برنامه توسط مدیر بسته شده است"
                        else "Access to this app has been disabled by the administrator",
                        color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    if (!blockReason.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(blockReason, color = palette.muted, fontSize = 13.sp)
                    }
                }
            } else if (!isAuthenticated) {
                AuthScreen(
                    onAuthenticated = onAuthenticated,
                    authViewModel = authViewModel,
                    language = language
                )
            } else {
                MessagingShell(
                    fa = fa,
                    palette = palette,
                    selectedTheme = selectedTheme,
                    onThemeChange = onThemeChange,
                    onLanguageChange = onLanguageChange,
                    onSignOut = onSignOut,
                    accessToken = accessToken,
                    userId = userId
                )
            }
        }
    }
}

private data class InboxEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val symbol: String,
    val isSaved: Boolean = false,
    val updatedAt: Long,
    val type: String = "conversation"
)

@Composable
private fun MessagingShell(
    fa: Boolean,
    palette: NightTheme,
    selectedTheme: String,
    onThemeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onSignOut: () -> Unit,
    accessToken: String,
    userId: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var openedEntry by remember { mutableStateOf<InboxEntry?>(null) }
    var showSavedMessages by remember { mutableStateOf(false) }
    val savedMessages = remember { mutableStateListOf<String>().apply { addAll(SavedMessagesStore.load(context)) } }

    Scaffold(
        containerColor = palette.background,
        bottomBar = {
            if (openedEntry == null && !showSavedMessages) {
                NavigationBar(
                    containerColor = palette.surface,
                    contentColor = palette.accent
                ) {
                    val items = if (fa) listOf(
                        Triple("✉", "پیام‌ها", 0),
                        Triple("👤", "مخاطبین", 1),
                        Triple("▤", "کانال‌ها", 2),
                        Triple("⚙", "تنظیمات", 3)
                    ) else listOf(
                        Triple("✉", "Chats", 0),
                        Triple("👤", "Contacts", 1),
                        Triple("▤", "Channels", 2),
                        Triple("⚙", "Settings", 3)
                    )
                    items.forEach { item ->
                        NavigationBarItem(
                            selected = selectedTab == item.third,
                            onClick = { selectedTab = item.third },
                            icon = { Text(item.first, fontSize = 22.sp) },
                            label = { Text(item.second, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = palette.accent,
                                selectedTextColor = palette.accent,
                                indicatorColor = palette.card,
                                unselectedIconColor = palette.muted,
                                unselectedTextColor = palette.muted
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).background(palette.background)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 17.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (openedEntry != null || showSavedMessages) {
                    Text(
                        "‹",
                        modifier = Modifier.clickable {
                            openedEntry = null
                            showSavedMessages = false
                        }.padding(end = 14.dp),
                        color = palette.accent,
                        fontSize = 26.sp
                    )
                }
                Text(
                    "NIGHTHEX",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
            }
            HorizontalDivider(color = palette.border)
            when {
                showSavedMessages -> SavedMessagesScreen(
                    fa = fa,
                    palette = palette,
                    messages = savedMessages,
                    onMessagesChanged = { SavedMessagesStore.save(context, it) }
                )
                openedEntry != null -> ConversationScreen(
                    entry = openedEntry!!,
                    fa = fa,
                    palette = palette,
                    accessToken = accessToken,
                    userId = userId,
                    onBack = { openedEntry = null }
                )
                selectedTab == 0 -> InboxScreen(
                    fa = fa,
                    palette = palette,
                    accessToken = accessToken,
                    onOpenItem = { item ->
                        openedEntry = InboxEntry(item.id, item.title, item.preview,
                            if (item.type == "channel") "▤" else "●",
                            updatedAt = 0L, type = item.type)
                    },
                    onOpenSaved = { showSavedMessages = true },
                    onOpenChannel = {
                        openedEntry = InboxEntry(
                            "nighthex", "NIGHTHEX",
                            if (fa) "کانال اصلی اعضای برنامه" else "Main member channel",
                            "N", updatedAt = 2L, type = "main"
                        )
                    }
                )
                selectedTab == 1 -> ContactsScreen(
                    fa = fa,
                    palette = palette,
                    accessToken = accessToken,
                    userId = userId,
                    onConversationCreated = { id, username ->
                        openedEntry = InboxEntry(id, username,
                            if (fa) "گفت‌وگوی خصوصی" else "Private conversation",
                            "●", updatedAt = 0L, type = "conversation")
                    }
                )
                selectedTab == 2 -> ChannelsScreen(
                    fa = fa,
                    palette = palette,
                    accessToken = accessToken,
                    onOpenChannel = { item ->
                        openedEntry = InboxEntry(item.id, item.title, item.preview,
                            "▤", updatedAt = 0L, type = "channel")
                    },
                    onOpenMain = {
                        openedEntry = InboxEntry(
                            "nighthex", "NIGHTHEX",
                            if (fa) "کانال اصلی اعضای برنامه" else "Main member channel",
                            "N", updatedAt = 2L, type = "main"
                        )
                    }
                )
                else -> SettingsScreen(
                    fa = fa,
                    palette = palette,
                    selectedTheme = selectedTheme,
                    onThemeChange = onThemeChange,
                    onLanguageChange = onLanguageChange,
                    onSignOut = onSignOut,
                    accessToken = accessToken,
                    userId = userId
                )
            }
        }
    }
}

@Composable
private fun ScreenTitle(title: String, subtitle: String, palette: NightTheme) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 17.dp)) {
        Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(subtitle, color = palette.muted, fontSize = 11.sp)
    }
}

@Composable
private fun InboxScreen(
    fa: Boolean,
    palette: NightTheme,
    accessToken: String,
    onOpenItem: (InboxItem) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenChannel: () -> Unit
) {
    val remoteItems = remember { mutableStateListOf<InboxItem>() }
    var inboxError by remember { mutableStateOf("") }
    LaunchedEffect(accessToken) {
        if (accessToken.isNotBlank()) {
            while (true) {
                val result = withContext(Dispatchers.IO) { MessagingRepository.loadInbox(accessToken) }
                result.value?.let { rows -> remoteItems.clear(); remoteItems.addAll(rows) }
                inboxError = result.error.orEmpty()
                delay(20000)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle(
            if (fa) "پیام‌ها" else "Messages",
            if (fa) "گفت‌وگوها و کانال‌های تو در یک فهرست" else "Your chats and channels in one list",
            palette
        )
        InboxRow(
            title = "NIGHTHEX",
            subtitle = if (fa) "کانال اصلی اعضای برنامه" else "Main channel for members",
            symbol = "N",
            pinned = true,
            palette = palette,
            onClick = onOpenChannel
        )
        InboxRow(
            title = if (fa) "پیام‌های ذخیره‌شده" else "Saved Messages",
            subtitle = if (fa) "فضای خصوصی و شخصی تو" else "Your private personal space",
            symbol = "☆", pinned = false, palette = palette, onClick = onOpenSaved
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                Text(
                    if (fa) "همه پیام‌ها" else "All messages",
                    color = palette.muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp)
                )
            }
            items(remoteItems.filterNot { it.type == "channel" && it.title.equals("NIGHTHEX", ignoreCase = true) }.sortedByDescending { it.lastActivity }, key = { it.id }) { entry ->
                InboxRow(
                    title = entry.title,
                    subtitle = entry.preview.ifBlank { if (fa) "بدون پیام" else "No messages yet" },
                    symbol = if (entry.type == "channel") "▤" else "●",
                    pinned = false,
                    palette = palette,
                    onClick = { onOpenItem(entry) }
                )
            }
            if (inboxError.isNotBlank()) item {
                Text(
                    if (fa) "دریافت پیام‌ها انجام نشد؛ اتصال و مهاجرت دیتابیس را بررسی کن." else "Inbox could not be loaded. Check connection and database migration.",
                    color = palette.muted, fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
            item {
                Text(
                    if (fa) "پیام‌های خصوصی و کانال‌هایی که به آن‌ها می‌پیوندی، با جدیدترین پیام در بالای فهرست نمایش داده می‌شوند."
                    else "Private chats and joined channels will appear here, ordered by the newest activity.",
                    color = palette.muted,
                    fontSize = 11.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                )
            }
        }
    }
}

@Composable
private fun InboxRow(
    title: String,
    subtitle: String,
    symbol: String,
    pinned: Boolean,
    palette: NightTheme,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp)
            .background(palette.surface, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).background(palette.card, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(symbol, color = palette.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Text(subtitle, color = palette.muted, fontSize = 10.sp)
        }
        if (pinned) Text("⌖", color = palette.accent, fontSize = 18.sp)
    }
}

@Composable
private fun SavedMessagesScreen(
    fa: Boolean,
    palette: NightTheme,
    messages: MutableList<String>,
    onMessagesChanged: (List<String>) -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        ScreenTitle(
            if (fa) "پیام‌های ذخیره‌شده" else "Saved Messages",
            if (fa) "فقط برای خودت؛ فضای خصوصی شخصی" else "Private space for your own messages",
            palette
        )
        if (messages.isEmpty()) {
            Text(
                if (fa) "هنوز پیامی ذخیره نکرده‌ای. می‌توانی یادداشت‌ها و پیام‌های مهمت را اینجا نگه داری."
                else "Nothing saved yet. Keep your notes and important messages here.",
                color = palette.muted,
                fontSize = 12.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(8.dp)
            )
        }
        LazyColumn(Modifier.weight(1f), reverseLayout = false) {
            items(messages.toList()) { message ->
                Text(
                    message,
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        .background(palette.surface, RoundedCornerShape(12.dp)).padding(14.dp)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(if (fa) "پیام یا یادداشت..." else "Message or note...") },
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (draft.isNotBlank()) {
                        messages.add(draft.trim())
                        onMessagesChanged(messages.toList())
                        draft = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) { Text(if (fa) "ذخیره" else "Save") }
        }
    }
}

@Composable
private fun ConversationScreen(
    entry: InboxEntry,
    fa: Boolean,
    palette: NightTheme,
    accessToken: String,
    userId: String,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val rows = remember(entry.id) { mutableStateListOf<ChatMessage>() }
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var actionLoading by remember { mutableStateOf(false) }
    LaunchedEffect(entry.id, accessToken) {
        if (accessToken.isNotBlank()) {
            val result = withContext(Dispatchers.IO) {
                when (entry.type) {
                    "main" -> MessagingRepository.loadMainChannelPosts(accessToken)
                    "channel" -> MessagingRepository.loadChannelPosts(accessToken, entry.id)
                    else -> MessagingRepository.loadConversationMessages(accessToken, entry.id)
                }
            }
            result.value?.let { rows.clear(); rows.addAll(it) }
            status = result.error.orEmpty()
            while (true) {
                delay(7000)
                val refreshed = withContext(Dispatchers.IO) {
                    when (entry.type) {
                        "main" -> MessagingRepository.loadMainChannelPosts(accessToken)
                        "channel" -> MessagingRepository.loadChannelPosts(accessToken, entry.id)
                        else -> MessagingRepository.loadConversationMessages(accessToken, entry.id)
                    }
                }
                refreshed.value?.let { rows.clear(); rows.addAll(it) }
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        ScreenTitle(entry.title, if (fa) "گفت‌وگوی مستقل" else "Conversation", palette)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(rows, key = { it.id }) { message ->
                Text(message.body, color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .clickable(enabled = message.senderId == userId) {
                            selectedMessage = message
                            editDraft = message.body
                        }.padding(13.dp))
            }
        }
        if (status.isNotBlank()) Text(
            if (fa) "پیام‌ها بارگذاری نشدند؛ بررسی کن مهاجرت ۰۰۰۲ و ۰۰۰۴ اجرا شده باشد." else "Messages could not load; confirm migrations 0002 and 0004 are applied.",
            color = palette.muted, fontSize = 10.sp
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it.take(4000) },
                modifier = Modifier.weight(1f), singleLine = true,
                placeholder = { Text(if (fa) "پیام بنویس..." else "Write a message...") })
            Spacer(Modifier.width(7.dp))
            Button(onClick = {
                val text = draft.trim()
                if (text.isNotEmpty()) scope.launch {
                    val sent = withContext(Dispatchers.IO) {
                        when (entry.type) {
                            "main" -> MessagingRepository.sendMainChannelPost(accessToken, userId, text)
                            "channel" -> MessagingRepository.sendChannelPost(accessToken, entry.id, userId, text)
                            else -> MessagingRepository.sendConversationMessage(accessToken, entry.id, userId, text)
                        }
                    }
                    if (sent.isSuccess) {
                        val refreshed = withContext(Dispatchers.IO) {
                            when (entry.type) {
                                "main" -> MessagingRepository.loadMainChannelPosts(accessToken)
                                "channel" -> MessagingRepository.loadChannelPosts(accessToken, entry.id)
                                else -> MessagingRepository.loadConversationMessages(accessToken, entry.id)
                            }
                        }
                        refreshed.value?.let { rows.clear(); rows.addAll(it) }
                        draft = ""; status = ""
                    } else status = sent.error.orEmpty()
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = palette.accent)) {
                Text(if (fa) "ارسال" else "Send")
            }
        }
    }
    selectedMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { if (!actionLoading) selectedMessage = null },
            title = { Text(if (fa) "مدیریت پیام خودت" else "Manage your message") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it.take(4000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (fa) "ویرایش پیام" else "Edit message") }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !actionLoading && editDraft.trim().isNotEmpty(),
                    onClick = {
                        actionLoading = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                MessagingRepository.editMessage(accessToken, entry.type, message.id, editDraft)
                            }
                            if (result.isSuccess) {
                                val refreshed = withContext(Dispatchers.IO) {
                                    when (entry.type) {
                                        "main" -> MessagingRepository.loadMainChannelPosts(accessToken)
                                        "channel" -> MessagingRepository.loadChannelPosts(accessToken, entry.id)
                                        else -> MessagingRepository.loadConversationMessages(accessToken, entry.id)
                                    }
                                }
                                refreshed.value?.let { rows.clear(); rows.addAll(it) }
                                selectedMessage = null
                                status = ""
                            } else status = result.error.orEmpty()
                            actionLoading = false
                        }
                    }
                ) { Text(if (actionLoading) "…" else if (fa) "ذخیره" else "Save") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        enabled = !actionLoading,
                        onClick = {
                            actionLoading = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    MessagingRepository.deleteMessage(accessToken, entry.type, message.id)
                                }
                                if (result.isSuccess) {
                                    rows.removeAll { it.id == message.id }
                                    selectedMessage = null
                                    status = ""
                                } else status = result.error.orEmpty()
                                actionLoading = false
                            }
                        }
                    ) { Text(if (fa) "حذف" else "Delete", color = Color(0xFFFF7777)) }
                    TextButton(onClick = { selectedMessage = null }, enabled = !actionLoading) {
                        Text(if (fa) "لغو" else "Cancel")
                    }
                }
            }
        )
    }
}

@Composable
private fun ContactsScreen(
    fa: Boolean,
    palette: NightTheme,
    accessToken: String,
    userId: String,
    onConversationCreated: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var ownUsername by remember { mutableStateOf("") }
    var groupTitle by remember { mutableStateOf("") }
    var groupMembers by remember { mutableStateOf("") }
    var groupLoading by remember { mutableStateOf(false) }
    LaunchedEffect(userId, accessToken) {
        val profile = withContext(Dispatchers.IO) { UserProfileRepository.getProfile(userId, accessToken) }
        ownUsername = profile?.username ?: "member_" + userId.replace("-", "").take(10)
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        ScreenTitle(
            if (fa) "مخاطبین" else "Contacts",
            if (fa) "جست‌وجوی اعضای NIGHTHEX با شناسه کاربری" else "Find NIGHTHEX members by username",
            palette
        )
        Text(
            if (fa) "شناسه کاربری تو: $ownUsername" else "Your username: $ownUsername",
            color = palette.accent, fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 10.dp)
        )
        OutlinedTextField(
            value = username,
            onValueChange = { username = it.filter { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' }.take(24).lowercase() },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(if (fa) "شناسه کاربری فرد" else "Member username") }
        )
        Spacer(Modifier.height(10.dp))
        Button(
            enabled = !loading && username.isNotBlank(),
            onClick = {
                loading = true
                status = ""
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        MessagingRepository.createDirectConversation(accessToken, userId, username)
                    }
                    loading = false
                    if (result.isSuccess) {
                        onConversationCreated(result.value!!, username.trim())
                    } else status = result.error.orEmpty()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
        ) {
            Text(if (loading) "…" else if (fa) "شروع گفت‌وگوی خصوصی" else "Start private chat")
        }
        if (status.isNotBlank()) {
            Text(status, color = palette.muted, fontSize = 11.sp,
                modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(22.dp))
        ScreenTitle(
            if (fa) "گروه جدید" else "New group",
            if (fa) "با شناسه کاربری اعضا یک گفت‌وگوی گروهی بساز" else "Start a group conversation with member usernames",
            palette
        )
        OutlinedTextField(
            value = groupTitle,
            onValueChange = { groupTitle = it.take(60) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(if (fa) "نام گروه" else "Group name") }
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = groupMembers,
            onValueChange = { groupMembers = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            label = { Text(if (fa) "شناسه اعضا با ویرگول جدا شود" else "Member usernames, separated by commas") }
        )
        Spacer(Modifier.height(8.dp))
        Button(
            enabled = !groupLoading && groupMembers.isNotBlank(),
            onClick = {
                groupLoading = true
                status = ""
                scope.launch {
                    val members = groupMembers.split(',', '\n', ';').map { it.trim() }.filter { it.isNotBlank() }
                    val result = withContext(Dispatchers.IO) {
                        MessagingRepository.createGroupConversation(accessToken, groupTitle, members)
                    }
                    groupLoading = false
                    if (result.isSuccess) {
                        onConversationCreated(result.value!!, groupTitle.ifBlank { if (fa) "گروه جدید" else "New group" })
                    } else status = result.error.orEmpty()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
        ) { Text(if (groupLoading) "…" else if (fa) "ساخت گروه" else "Create group") }
        Text(
            if (fa) "برای شروع گفت‌وگو، فرد باید قبلاً در NIGHTHEX ثبت‌نام کرده باشد و شناسه کاربری او را داشته باشی."
            else "The person must already have a NIGHTHEX account. Use their exact username.",
            color = palette.muted, fontSize = 10.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 15.dp)
        )
    }
}

@Composable
private fun ChannelsScreen(
    fa: Boolean,
    palette: NightTheme,
    accessToken: String,
    onOpenChannel: (InboxItem) -> Unit,
    onOpenMain: () -> Unit
) {
    val joinedChannels = remember { mutableStateListOf<InboxItem>() }
    LaunchedEffect(accessToken) {
        if (accessToken.isNotBlank()) {
            val result = withContext(Dispatchers.IO) { MessagingRepository.loadInbox(accessToken) }
            result.value?.filter { it.type == "channel" && !it.title.equals("NIGHTHEX", ignoreCase = true) }?.let {
                joinedChannels.clear()
                joinedChannels.addAll(it)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTitle(
            if (fa) "کانال‌ها" else "Channels",
            if (fa) "کانال اصلی و کانال‌های عضوشده" else "Main and joined channels",
            palette
        )
        InboxRow(
            title = "NIGHTHEX",
            subtitle = if (fa) "کانال اصلی اعضای برنامه" else "Main member channel",
            symbol = "N",
            pinned = true,
            palette = palette,
            onClick = onOpenMain
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(joinedChannels, key = { it.id }) { channel ->
                InboxRow(
                    title = channel.title,
                    subtitle = channel.preview,
                    symbol = "▤",
                    pinned = false,
                    palette = palette,
                    onClick = { onOpenChannel(channel) }
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    fa: Boolean,
    palette: NightTheme,
    selectedTheme: String,
    onThemeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onSignOut: () -> Unit,
    accessToken: String,
    userId: String
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var createdChannelId by remember { mutableStateOf("") }
    var themeExpanded by remember { mutableStateOf(false) }
    var channelExpanded by remember { mutableStateOf(false) }
    var inviteExpanded by remember { mutableStateOf(false) }
    var channelName by remember { mutableStateOf("") }
    var inviteAddress by remember { mutableStateOf("") }
    var draftStatus by remember { mutableStateOf("") }
    var cloudExpanded by remember { mutableStateOf(false) }
    var cloudLoading by remember { mutableStateOf(false) }
    var cloudStatus by remember { mutableStateOf("") }
    var cloudFiles by remember { mutableStateOf<List<CloudFile>>(emptyList()) }
    var profileLoading by remember { mutableStateOf(true) }
    var profileSaving by remember { mutableStateOf(false) }
    var profileStatus by remember { mutableStateOf("") }
    var profileUsername by remember { mutableStateOf("") }
    var profileDisplayName by remember { mutableStateOf("") }
    LaunchedEffect(accessToken, userId) {
        profileLoading = true
        val profile = withContext(Dispatchers.IO) {
            UserProfileRepository.getProfile(userId, accessToken)
        }
        profileUsername = profile?.username.orEmpty()
        profileDisplayName = profile?.displayName.orEmpty()
        profileLoading = false
    }
    var pendingDownloadName by remember { mutableStateOf("") }
    val cloudSavePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && pendingDownloadName.isNotBlank()) scope.launch {
            cloudLoading = true
            val result = withContext(Dispatchers.IO) {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: return@withContext CloudStorageResult<Boolean>(error = "Could not open destination.")
                output.use {
                    CloudStorageRepository.downloadFile(accessToken, userId, pendingDownloadName, it)
                }
            }
            cloudStatus = if (result.isSuccess) {
                if (fa) "فایل دریافت شد." else "File downloaded."
            } else result.error ?: if (fa) "ذخیره فایل ناموفق بود." else "Could not save file."
            cloudLoading = false
        }
    }
    val cloudFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            cloudLoading = true
            cloudStatus = ""
            val uploaded = withContext(Dispatchers.IO) {
                val metadata = context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) to
                        (if (cursor.isNull(1)) null else cursor.getLong(1)) else null
                }
                val fileName = metadata?.first ?: "upload_${System.currentTimeMillis()}.bin"
                val fileSize = metadata?.second
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val input = context.contentResolver.openInputStream(uri)
                if (input == null) CloudStorageResult<Boolean>(error = "Could not read the selected file.")
                else CloudStorageRepository.uploadFile(accessToken, userId, fileName, mime, input, fileSize)
            }
            cloudStatus = if (uploaded.isSuccess) {
                if (fa) "فایل با موفقیت بارگذاری شد." else "File uploaded successfully."
            } else uploaded.error.orEmpty()
            val refreshed = withContext(Dispatchers.IO) {
                CloudStorageRepository.listFiles(accessToken, userId)
            }
            cloudFiles = refreshed.value.orEmpty()
            cloudLoading = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 20.dp)
    ) {
        ScreenTitle(
            if (fa) "تنظیمات" else "Settings",
            if (fa) "شخصی‌سازی و مدیریت حساب" else "Personalization and account",
            palette
        )
        SettingsRow(
            if (fa) "حساب کاربری" else "Account profile",
            if (fa) "نام نمایشی و شناسه کاربری" else "Display name and username",
            "👤", palette
        ) { profileStatus = "" }
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
            OutlinedTextField(
                value = profileDisplayName,
                onValueChange = { profileDisplayName = it.take(48) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (fa) "نام نمایشی" else "Display name") },
                singleLine = true,
                enabled = !profileLoading && !profileSaving
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = profileUsername,
                onValueChange = { profileUsername = it.filter { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' }.take(24).lowercase() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (fa) "شناسه کاربری (۳ تا ۲۴ حرف)" else "Username (3–24 characters)") },
                singleLine = true,
                enabled = !profileLoading && !profileSaving
            )
            Text(
                if (fa) "شناسه فقط شامل حروف انگلیسی، عدد و زیرخط باشد."
                else "Use only English letters, numbers, and underscores.",
                color = palette.muted,
                fontSize = 10.sp
            )
            Button(
                onClick = { scope.launch {
                    profileSaving = true
                    val saved = withContext(Dispatchers.IO) {
                        UserProfileRepository.updateProfile(userId, accessToken, profileUsername, profileDisplayName)
                    }
                    profileStatus = if (saved) {
                        if (fa) "اطلاعات حساب ذخیره شد." else "Profile saved."
                    } else {
                        if (fa) "ذخیره ناموفق بود؛ شناسه را بررسی کن یا تکراری نبودنش را مطمئن شو."
                        else "Could not save. Check the username and make sure it is available."
                    }
                    profileSaving = false
                } },
                enabled = !profileLoading && !profileSaving,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) { Text(if (profileSaving) "…" else if (fa) "ذخیره حساب" else "Save profile") }
            if (profileStatus.isNotBlank()) Text(profileStatus, color = palette.muted, fontSize = 10.sp)
        }

        SettingsRow(
            if (fa) "تم‌ها" else "Themes",
            themeLabel(selectedTheme, fa),
            "◐", palette
        ) { themeExpanded = !themeExpanded }
        if (themeExpanded) {
            listOf("default", "hacker", "tactical", "royal").forEach { id ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
                        .background(if (selectedTheme == id) palette.card else palette.surface, RoundedCornerShape(10.dp))
                        .clickable { onThemeChange(id) }.padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(themeLabel(id, fa), color = Color.White, modifier = Modifier.weight(1f), fontSize = 12.sp)
                    if (selectedTheme == id) Text("✓", color = palette.accent)
                }
            }
        }

        SettingsRow(
            if (fa) "کانال جدید" else "New channel",
            if (fa) "ساخت کانال و دعوت اعضا" else "Create a channel and invite members",
            "＋", palette
        ) { channelExpanded = !channelExpanded }
        if (channelExpanded) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 5.dp)) {
                OutlinedTextField(
                    value = channelName,
                    onValueChange = { channelName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (fa) "نام کانال" else "Channel name") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = inviteAddress,
                    onValueChange = { inviteAddress = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (fa) "شناسه کاربری عضو برای دعوت (اختیاری)" else "Member username (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (fa) "کانال به‌صورت خصوصی ساخته می‌شود؛ دعوت اعضا با شناسه کاربری انجام می‌شود."
                    else "The channel is created privately; invite members by username.",
                    color = palette.muted,
                    fontSize = 10.sp,
                    lineHeight = 18.sp
                )
                Button(
                    onClick = { scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            MessagingRepository.createChannel(accessToken, userId, channelName, "", true)
                        }
                        createdChannelId = result.value.orEmpty()
                        draftStatus = if (result.isSuccess) {
                            if (inviteAddress.isNotBlank()) {
                                val invited = withContext(Dispatchers.IO) {
                                    MessagingRepository.inviteToChannel(accessToken, createdChannelId, inviteAddress)
                                }
                                if (invited.isSuccess) {
                                    if (fa) "کانال ساخته شد و عضو دعوت شد." else "Channel created and member invited."
                                } else {
                                    if (fa) "کانال ساخته شد؛ دعوت ناموفق بود: ${invited.error.orEmpty()}"
                                    else "Channel created; invitation failed: ${invited.error.orEmpty()}"
                                }
                            } else {
                                if (fa) "کانال ساخته شد. برای دعوت، شناسه کاربری عضو را وارد کن." else "Channel created. Enter a member username to invite."
                            }
                        } else result.error.orEmpty()
                    } },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) { Text(if (fa) "ساخت کانال" else "Create channel") }
                if (draftStatus.isNotBlank()) Text(draftStatus, color = palette.muted, fontSize = 10.sp)
            }
        }

        SettingsRow(
            if (fa) "دعوت عضو" else "Invite a member",
            if (fa) "دعوت به کانال ساخته‌شده" else "Invite to your created channel",
            "♙", palette
        ) { inviteExpanded = !inviteExpanded }
        if (inviteExpanded) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 5.dp)) {
                var member by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = member,
                    onValueChange = { member = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (fa) "شناسه کاربری فرد" else "Person's username") },
                    singleLine = true
                )
                Text(
                    if (fa) "فقط مالک کانال می‌تواند عضو جدید اضافه کند."
                    else "Only the channel owner can add a new member.",
                    color = palette.muted,
                    fontSize = 10.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                OutlinedButton(onClick = { scope.launch {
                    if (createdChannelId.isBlank()) {
                        draftStatus = if (fa) "اول کانال را بساز." else "Create a channel first."
                    } else {
                        val result = withContext(Dispatchers.IO) {
                            MessagingRepository.inviteToChannel(accessToken, createdChannelId, member)
                        }
                        draftStatus = if (result.isSuccess) {
                            if (fa) "عضو به کانال اضافه شد." else "Member added to channel."
                        } else result.error.orEmpty()
                    }
                } }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (fa) "دعوت به کانال" else "Invite to channel")
                }
                if (draftStatus.isNotBlank()) Text(draftStatus, color = palette.muted, fontSize = 10.sp)
            }
        }

        SettingsRow(
            if (fa) "فضای ابری" else "Cloud storage",
            if (fa) "فایل‌های خصوصی حساب تو" else "Your private account files",
            "☁", palette
        ) {
            cloudExpanded = !cloudExpanded
            if (cloudExpanded) scope.launch {
                cloudLoading = true
                val result = withContext(Dispatchers.IO) {
                    CloudStorageRepository.listFiles(accessToken, userId)
                }
                cloudFiles = result.value.orEmpty()
                cloudStatus = result.error.orEmpty()
                cloudLoading = false
            }
        }
        if (cloudExpanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                val usedBytes = cloudFiles.sumOf { it.sizeBytes }
                Text(
                    if (fa) "مصرف فعلی: ${usedBytes / 1024} کیلوبایت"
                    else "Current usage: ${usedBytes / 1024} KB",
                    color = palette.muted,
                    fontSize = 11.sp
                )
                Text(
                    if (fa) "سقف رایگان پس از تأیید محدودیت‌های طرح سرویس اعلام می‌شود."
                    else "The free quota will be shown after the provider's plan limits are verified.",
                    color = palette.muted,
                    fontSize = 10.sp
                )
                Text(
                    if (fa) "برنامه سقف حجمی برای فایل تعیین نمی‌کند؛ محدودیت سرویس ابری ممکن است اعمال شود."
                    else "The app sets no file-size cap; cloud provider limits may still apply.",
                    color = palette.muted,
                    fontSize = 10.sp
                )
                if (cloudLoading) {
                    CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(22.dp))
                }
                if (cloudStatus.isNotBlank()) Text(cloudStatus, color = palette.muted, fontSize = 10.sp)
                if (cloudFiles.isEmpty() && !cloudLoading && cloudStatus.isBlank()) {
                    Text(if (fa) "هنوز فایلی در فضای ابری نیست." else "No files in cloud storage yet.", color = palette.muted, fontSize = 11.sp)
                }
                cloudFiles.forEach { file ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(file.name, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text("${file.sizeBytes / 1024} KB", color = palette.muted, fontSize = 10.sp)
                        Text(
                            "↓",
                            color = palette.accent,
                            modifier = Modifier.clickable {
                                pendingDownloadName = file.name
                                cloudSavePicker.launch(file.name)
                            }.padding(horizontal = 10.dp),
                            fontSize = 18.sp
                        )
                        Text(
                            "×",
                            color = palette.muted,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    cloudLoading = true
                                    val deleted = withContext(Dispatchers.IO) {
                                        CloudStorageRepository.deleteFile(accessToken, userId, file.name)
                                    }
                                    cloudStatus = if (deleted.isSuccess) {
                                        if (fa) "فایل حذف شد." else "File deleted."
                                    } else deleted.error.orEmpty()
                                    val refreshed = withContext(Dispatchers.IO) {
                                        CloudStorageRepository.listFiles(accessToken, userId)
                                    }
                                    cloudFiles = refreshed.value.orEmpty()
                                    cloudLoading = false
                                }
                            }.padding(horizontal = 8.dp),
                            fontSize = 18.sp
                        )
                    }
                }
                Button(
                    onClick = { cloudFilePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    enabled = !cloudLoading
                ) { Text(if (fa) "بارگذاری فایل" else "Upload file") }
                OutlinedButton(
                    onClick = { scope.launch {
                        cloudLoading = true
                        val result = withContext(Dispatchers.IO) {
                            CloudStorageRepository.listFiles(accessToken, userId)
                        }
                        cloudFiles = result.value.orEmpty()
                        cloudStatus = result.error.orEmpty()
                        cloudLoading = false
                    } },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (fa) "به‌روزرسانی فهرست" else "Refresh file list") }
            }
        }

        SettingsRow(
            if (fa) "زبان برنامه" else "App language",
            if (fa) "فارسی" else "English",
            "文", palette
        ) { onLanguageChange(if (fa) "en" else "fa") }
        SettingsRow(
            if (fa) "حریم خصوصی" else "Privacy",
            if (fa) "تنظیمات امنیت و حریم خصوصی" else "Security and privacy",
            "◇", palette
        ) { }
        Button(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.card)
        ) { Text(if (fa) "خروج از حساب" else "Sign out", color = Color.White) }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String,
    symbol: String,
    palette: NightTheme,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
            .background(palette.surface, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).background(palette.card, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) { Text(symbol, color = palette.accent, fontSize = 19.sp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = palette.muted, fontSize = 10.sp)
        }
        Text("‹", color = palette.muted, fontSize = 20.sp)
    }
}
