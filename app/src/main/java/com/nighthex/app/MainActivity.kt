package com.nighthex.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.content.Intent
import android.content.ContentValues
import android.app.DownloadManager
import android.os.Environment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.OpenableColumns
import android.provider.MediaStore
import android.media.MediaScannerConnection
import android.provider.Settings
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.UUID
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import android.util.Base64
import com.google.firebase.messaging.FirebaseMessaging
import com.google.android.gms.tasks.Tasks

private data class NightTheme(
    val background: Color,
    val surface: Color,
    val card: Color,
    val accent: Color,
    val muted: Color,
    val border: Color,
    val homeWallpaper: Int? = null,
    val chatWallpaper: Int? = null
)

private val NightThemes = mapOf(
    // Default: Persian night sky, moonlight and deep indigo.
    "default" to NightTheme(Color(0xFF050A18), Color(0xFF0A1530), Color(0xFF102044), Color(0xFF79B8FF), Color(0xFF9AAECC), Color(0xFF263D68)),
    // Hacker: Simorgh-inspired emerald, turquoise and dark teal.
    "hacker" to NightTheme(Color(0xFF03110F), Color(0xFF08201D), Color(0xFF10312B), Color(0xFF35D6B0), Color(0xFF91BFB3), Color(0xFF20564A)),
    // Tactical: Persepolis at night, midnight stone and aged bronze.
    "tactical" to NightTheme(Color(0xFF11131B), Color(0xFF1B202B), Color(0xFF282D39), Color(0xFFD0A36A), Color(0xFFB5B1A8), Color(0xFF51483D)),
    // Royal: Persian imperial black and gold, with dedicated home/chat art.
    "royal" to NightTheme(Color(0xFF100C0A), Color(0xC61D1712), Color(0xB82B2118), Color(0xFFE0B85C), Color(0xFFC2B49A), Color(0x995A4325), R.drawable.persian_royal_home, R.drawable.persian_royal_chat),
    // Infernal Dragon: obsidian, ember red and restrained molten gold.
    "infernal_dragon" to NightTheme(Color(0xFF09090B), Color(0xC9161115), Color(0xB923171B), Color(0xFFE05B4F), Color(0xFFBDA8A5), Color(0x995D292A), R.drawable.infernal_dragon_home, R.drawable.infernal_dragon_chat),
    // Moonlit Wolf: midnight navy, frost silver and ice blue.
    "moonlit_wolf" to NightTheme(Color(0xFF070D18), Color(0xC9101A2A), Color(0xB91A2940), Color(0xFFB8D8F5), Color(0xFFA6B8CC), Color(0x99506B88), R.drawable.moonlit_wolf_home, R.drawable.moonlit_wolf_chat),
    // Enchanted Forest: deep forest, muted emerald and aged gold.
    "enchanted_forest" to NightTheme(Color(0xFF07110E), Color(0xC910211B), Color(0xB91A3027), Color(0xFF8EC6A1), Color(0xFFA8BBAE), Color(0x99436B55), R.drawable.enchanted_forest_home, R.drawable.enchanted_forest_chat)
)

internal fun nighthexContentWidthLimitDp(availableWidthDp: Int): Int =
    if (availableWidthDp >= 840) 760 else availableWidthDp.coerceAtLeast(0)

private fun themeLabel(id: String, fa: Boolean): String = when (id) {
    "default" -> if (fa) "شب و ماه" else "Moonlit Persian Night"
    "hacker" -> if (fa) "سیمرغ" else "Simorgh"
    "tactical" -> if (fa) "تخت جمشید" else "Persepolis"
    "royal" -> "Persian Royal"
    "infernal_dragon" -> "Infernal Dragon"
    "moonlit_wolf" -> "Moonlit Wolf"
    "enchanted_forest" -> "Enchanted Forest"
    else -> if (fa) "شب و ماه" else "Moonlit Persian Night"
}

private fun themeMark(id: String): String = when (id) {
    "default" -> "☾"
    "hacker" -> "✦"
    "tactical" -> "♜"
    "royal" -> "♛"
    "infernal_dragon" -> "♜"
    "moonlit_wolf" -> "狼"
    "enchanted_forest" -> "❖"
    else -> "☾"
}

private fun themeDescription(id: String, fa: Boolean): String = when (id) {
    "default" -> if (fa) "آسمان لاجوردی، ماه و نور ستاره‌ها" else "Indigo sky, moonlight and stars"
    "hacker" -> if (fa) "سیمرغ، زمرد و فیروزه‌ای" else "Simorgh, emerald and turquoise"
    "tactical" -> if (fa) "شکوه سنگی تخت جمشید و برنز" else "Persepolis stone and aged bronze"
    "royal" -> if (fa) "نقوش پارسی باستان و طلای سلطنتی" else "Ancient Persian motifs and imperial gold"
    "infernal_dragon" -> if (fa) "اژدهای آتشین، سنگ ابسیدین و سرخی اخگر" else "Obsidian fortress, ember red and dark gold"
    "moonlit_wolf" -> if (fa) "گرگ نقره‌ای زیر نور ماه و یخبندان" else "Silver wolf, midnight mountains and frost"
    "enchanted_forest" -> if (fa) "جنگل اسرارآمیز، زمرد و نور کهربایی" else "Ancient forest, muted emerald and amber light"
    else -> ""
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SavedMediaStore.clearTemporaryShares(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        val prefs = getSharedPreferences("nighthex", MODE_PRIVATE)
        var appLockPasswordHash by mutableStateOf(prefs.getString("app_lock_password_hash", "").orEmpty())
        var appLockEnabled by mutableStateOf(
            prefs.getBoolean("app_lock_enabled", false) && appLockPasswordHash.isNotBlank()
        )
        var appLocked by mutableStateOf(appLockEnabled)
        val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
        val deviceId = androidId?.takeIf { it.isNotBlank() }?.let {
            UUID.nameUUIDFromBytes(("NIGHTHEX:" + it).toByteArray()).toString()
        } ?: (prefs.getString("device_id", null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString("device_id", it).apply() })
        setContent {
            val authViewModel: AuthViewModel = viewModel()
            val authState by authViewModel.state.collectAsState()
            LaunchedEffect(authState.authenticated, authState.accessBlocked) {
                if (!authState.authenticated || authState.accessBlocked) {
                    stopService(Intent(this@MainActivity, NighthexNtfyService::class.java))
                }
            }
            LaunchedEffect(Unit) {
                SessionStore.read(this@MainActivity)?.let { authViewModel.restoreSession(it, deviceId) }
            }
            val lifecycleOwner = LocalLifecycleOwner.current
            val notificationRefreshScope = rememberCoroutineScope()
            DisposableEffect(lifecycleOwner, authState.authenticated, authState.accessToken, authState.accessBlocked, deviceId) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        if (authState.authenticated) {
                            authViewModel.refreshSecurityState(deviceId)
                            val token = authState.accessToken
                            if (!authState.accessBlocked && !token.isNullOrBlank()) {
                                notificationRefreshScope.launch {
                                    val topicResult = withContext(Dispatchers.IO) {
                                        MessagingRepository.getNtfyTopic(token, deviceId)
                                    }
                                    topicResult.value?.let { topic ->
                                        SessionStore.saveNtfyTopic(this@MainActivity, topic)
                                        val serviceIntent = Intent(this@MainActivity, NighthexNtfyService::class.java)
                                            .putExtra(NighthexNtfyService.EXTRA_TOPIC, topic)
                                        runCatching {
                                            ContextCompat.startForegroundService(this@MainActivity, serviceIntent)
                                        }
                                    }
                                }
                            }
                        } else {
                            SessionStore.read(this@MainActivity)?.let {
                                authViewModel.restoreSession(it, deviceId)
                            }
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            LaunchedEffect(authState.authenticated) {
                if (authState.authenticated) {
                    authViewModel.refreshSecurityState(deviceId)
                    while (true) {
                        delay(45 * 60 * 1000L)
                        authViewModel.refreshSecurityState(deviceId)
                    }
                }
            }
            LaunchedEffect(authState.authenticated, authState.accessBlocked, authState.accessToken, deviceId) {
                val token = authState.accessToken
                if (authState.authenticated && !authState.accessBlocked && !token.isNullOrBlank()) {
                    while (true) {
                        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            val heartbeat = withContext(Dispatchers.IO) {
                                MessagingRepository.touchCurrentDevice(token, deviceId)
                            }
                            // A successful RPC returning false means this device session was
                            // revoked or removed. Network errors are transient and do not sign out.
                            if (heartbeat.isSuccess && heartbeat.value == false) {
                                SessionStore.clear(this@MainActivity)
                                authViewModel.onDeviceSessionRevoked()
                                break
                            }
                        }
                        delay(30_000L)
                    }
                }
            }
            LaunchedEffect(authState.authenticated, authState.refreshToken) {
                if (authState.authenticated) authState.refreshToken?.let {
                    SessionStore.save(this@MainActivity, it)
                }
            }
            LaunchedEffect(authState.loading, authState.authenticated, authState.message) {
                if (!authState.loading && !authState.authenticated &&
                    (authState.message.startsWith("Session expired") || authState.message.startsWith("This device is no longer authorized"))) {
                    SessionStore.clear(this@MainActivity)
                }
            }
            var preferredLanguage by remember {
                mutableStateOf(prefs.getString("language", "fa") ?: "fa")
            }
            var selectedTheme by remember {
                mutableStateOf(
                    (prefs.getString("theme", "default") ?: "default")
                        .let { if (it == "hacker" || it == "tactical") "default" else it }
                )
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
                appLockEnabled = appLockEnabled,
                appLockPasswordHash = appLockPasswordHash,
                appLocked = appLocked && authState.authenticated,
                onAppLockChange = { enabled ->
                    appLockEnabled = enabled
                    prefs.edit().putBoolean("app_lock_enabled", enabled).apply()
                    appLocked = enabled
                },
                onAppLockPasswordSet = { hash ->
                    appLockPasswordHash = hash
                    prefs.edit().putString("app_lock_password_hash", hash).apply()
                },
                onAppUnlocked = { appLocked = false },
                onAppRelock = { appLocked = true },
                onThemeChange = {
                    selectedTheme = it
                    prefs.edit().putString("theme", it).apply()
                },
                isAuthenticated = authState.authenticated,
                isAdmin = authState.isAdmin,
                accessBlocked = authState.accessBlocked,
                blockReason = authState.blockReason,
                onAuthenticated = {},
                authViewModel = authViewModel,
                deviceId = deviceId,
                accessToken = authState.accessToken.orEmpty(),
                userId = authState.userId.orEmpty(),
                onSignOut = {
                    stopService(Intent(this@MainActivity, NighthexNtfyService::class.java))
                    SessionStore.clearNtfyTopic(this@MainActivity)
                    SessionStore.clear(this@MainActivity)
                    authViewModel.signOut(deviceId)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NighthexApp(
    language: String,
    onLanguageChange: (String) -> Unit,
    selectedTheme: String,
    appLockEnabled: Boolean,
    appLockPasswordHash: String,
    appLocked: Boolean,
    onAppLockChange: (Boolean) -> Unit,
    onAppLockPasswordSet: (String) -> Unit,
    onAppUnlocked: () -> Unit,
    onAppRelock: () -> Unit,
    onThemeChange: (String) -> Unit,
    isAuthenticated: Boolean,
    isAdmin: Boolean,
    accessBlocked: Boolean,
    blockReason: String?,
    onAuthenticated: () -> Unit,
    authViewModel: AuthViewModel,
    deviceId: String,
    accessToken: String,
    userId: String,
    onSignOut: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && appLockEnabled) onAppRelock()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val fa = language == "fa"
    val palette = NightThemes[selectedTheme] ?: NightThemes.getValue("default")
    val context = LocalContext.current
    val refreshScope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var contentRefreshVersion by remember { mutableIntStateOf(0) }
    var requiredUpdate by remember { mutableStateOf<NighthexRelease?>(null) }
    var updateCheckFinished by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) { AppUpdateRepository.latestRelease() }
        val release = result.getOrNull()
        val installedVersion = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("")
        if (release != null && isNewerNighthexVersion(release.tagName, installedVersion)) {
            requiredUpdate = release
        }
        updateCheckFinished = true
    }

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
            ),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(10.dp),
                small = RoundedCornerShape(16.dp),
                medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(28.dp)
            )
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    if (!isRefreshing) {
                        isRefreshing = true
                        if (isAuthenticated) {
                            authViewModel.refreshSecurityState(deviceId)
                            contentRefreshVersion++
                        } else {
                            authViewModel.clearMessage()
                            SessionStore.read(context)?.let {
                                authViewModel.restoreSession(it, deviceId)
                            }
                        }
                        refreshScope.launch {
                            delay(1000L)
                            isRefreshing = false
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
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
                    deviceId = deviceId,
                    language = language
                )
            } else if (appLocked) {
                AppLockScreen(fa = fa, palette = palette, passwordHash = appLockPasswordHash, onUnlocked = onAppUnlocked)
            } else {
                MessagingShell(
                    fa = fa,
                    palette = palette,
                    selectedTheme = selectedTheme,
                    appLockEnabled = appLockEnabled,
                    onAppLockChange = onAppLockChange,
                    onAppLockPasswordSet = onAppLockPasswordSet,
                    onThemeChange = onThemeChange,
                    onLanguageChange = onLanguageChange,
                    onSignOut = onSignOut,
                    accessToken = accessToken,
                    userId = userId,
                    isAdmin = isAdmin,
                    deviceId = deviceId,
                    refreshSignal = contentRefreshVersion
                )
            }
            }
            if (updateCheckFinished && requiredUpdate != null) {
                val release = requiredUpdate!!
                AlertDialog(
                    onDismissRequest = {},
                    title = {
                        Text(if (fa) "به‌روزرسانی اجباری NIGHTHEX" else "NIGHTHEX update required",
                            color = palette.accent, fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Text(
                            if (fa) "نسخه فعلی برنامه قدیمی است. برای ادامه استفاده از NIGHTHEX باید نسخه ${release.tagName} را نصب کنی. اطلاعات حساب و پیام‌ها با به‌روزرسانی عادی حفظ می‌شوند."
                            else "Your app version is outdated. Install ${release.tagName} to continue using NIGHTHEX. Your account and messages are kept during a normal app update.",
                            color = Color.White
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val target = release.apkUrl ?: release.pageUrl
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(target))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
                        ) {
                            Text(if (fa) "دریافت به‌روزرسانی" else "Get update")
                        }
                    },
                    dismissButton = {},
                    containerColor = palette.surface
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
private fun RoyalThemeBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(brush = Brush.verticalGradient(listOf(Color(0xFF080604), Color(0xFF241509), Color(0xFF120B06)), startY = 0f, endY = h))
        drawRect(brush = Brush.radialGradient(listOf(Color(0x66D28B2C), Color(0x00D28B2C)), center = Offset(w * 0.78f, h * 0.46f), radius = w * 0.72f))
        val gold = Color(0x99D4A04A)
        drawCircle(Color(0x557A5425), radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.19f), style = Stroke(width = 3f))
        drawCircle(gold, radius = w * 0.29f, center = Offset(w * 0.5f, h * 0.19f), style = Stroke(width = 1.5f))
        drawCircle(Color(0x332D1A0B), radius = w * 0.245f, center = Offset(w * 0.5f, h * 0.19f))
        drawCircle(Color(0x66C18B3D), radius = w * 0.105f, center = Offset(w * 0.5f, h * 0.19f), style = Stroke(width = 2f))
        drawCircle(Color(0x77C18B3D), radius = w * 0.055f, center = Offset(w * 0.5f, h * 0.19f))
        for (i in 0 until 16) {
            val angle = Math.PI * 2.0 * i / 16.0
            val cx = w * 0.5f; val cy = h * 0.19f
            drawLine(Color(0x668F632D), Offset(cx + kotlin.math.cos(angle).toFloat() * w * 0.12f, cy + kotlin.math.sin(angle).toFloat() * w * 0.12f), Offset(cx + kotlin.math.cos(angle).toFloat() * w * 0.205f, cy + kotlin.math.sin(angle).toFloat() * w * 0.205f), 2.2f)
        }
        fun column(x: Float, top: Float, width: Float, height: Float) {
            val rect = androidx.compose.ui.geometry.Size(width, height)
            drawRect(Color(0x663B2818), Offset(x, top), rect)
            drawRect(Color(0x887C582D), Offset(x, top), rect, style = Stroke(width = 2f))
            drawRect(Color(0xAA8A632F), Offset(x - width * 0.12f, top), androidx.compose.ui.geometry.Size(width * 1.24f, height * 0.055f))
            drawRect(Color(0xAA8A632F), Offset(x - width * 0.12f, top + height * 0.92f), androidx.compose.ui.geometry.Size(width * 1.24f, height * 0.08f))
            for (j in 1..4) { val yy = top + height * j / 5f; drawLine(Color(0x557A5425), Offset(x + 2f, yy), Offset(x + width - 2f, yy), 1.2f) }
        }
        column(w * 0.035f, h * 0.38f, w * 0.12f, h * 0.43f)
        column(w * 0.84f, h * 0.31f, w * 0.12f, h * 0.50f)
        column(w * 0.22f, h * 0.60f, w * 0.08f, h * 0.22f)
        column(w * 0.70f, h * 0.57f, w * 0.08f, h * 0.25f)
        drawCircle(Color(0x44E39A35), radius = w * 0.19f, center = Offset(w * 0.78f, h * 0.55f))
        for (i in 0..12) { val y = h * (0.78f + i * 0.016f); drawLine(Color(0x338B642F), Offset(w * 0.08f, y), Offset(w * 0.94f, y), 1f + i * 0.08f) }
        drawRect(Color(0x887A5425), Offset(5f, 5f), androidx.compose.ui.geometry.Size(w - 10f, h - 10f), style = Stroke(width = 2f))
        drawRect(Color(0x447A5425), Offset(13f, 13f), androidx.compose.ui.geometry.Size(w - 26f, h - 26f), style = Stroke(width = 1f))
    }
}

@Composable
private fun MessagingShell(
    fa: Boolean,
    palette: NightTheme,
    selectedTheme: String,
    appLockEnabled: Boolean,
    onAppLockChange: (Boolean) -> Unit,
    onAppLockPasswordSet: (String) -> Unit,
    onThemeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onSignOut: () -> Unit,
    accessToken: String,
    userId: String,
    isAdmin: Boolean,
    deviceId: String,
    refreshSignal: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var appResumeCounter by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) appResumeCounter++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(accessToken, deviceId, appResumeCounter) {
        if (accessToken.isNotBlank()) {
            val notificationGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            val notificationPrefs = context.getSharedPreferences("nighthex", 0)
            val notificationMode = NotificationModePolicy.read(context)
            if (notificationMode != NotificationModePolicy.OFF && !notificationGranted &&
                !notificationPrefs.getBoolean("notification_permission_asked", false)
            ) {
                notificationPrefs.edit().putBoolean("notification_permission_asked", true).apply()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (notificationGranted && notificationMode == NotificationModePolicy.ALWAYS) {
                // Fetch the OS-managed FCM token, store it encrypted, and register it
                // against the authenticated account through the server-validated Edge Function.
                withContext(Dispatchers.IO) {
                    runCatching {
                        Tasks.await(FirebaseMessaging.getInstance().token)
                    }.getOrNull()?.let { fcmToken ->
                        SessionStore.saveFcmToken(context, fcmToken)
                        MessagingRepository.registerFcmToken(accessToken, deviceId, fcmToken)
                    }
                }
                val topicResult = withContext(Dispatchers.IO) {
                    MessagingRepository.getNtfyTopic(accessToken, deviceId)
                }
                topicResult.value?.let { topic ->
                    SessionStore.saveNtfyTopic(context, topic)
                    val serviceIntent = Intent(context, NighthexNtfyService::class.java)
                        .putExtra(NighthexNtfyService.EXTRA_TOPIC, topic)
                    ContextCompat.startForegroundService(context, serviceIntent)
                }
            }
        }
    }
    LaunchedEffect(accessToken) {
        if (accessToken.isBlank()) {
            context.stopService(Intent(context, NighthexNtfyService::class.java))
        }
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var openedEntry by remember { mutableStateOf<InboxEntry?>(null) }
    var showSavedMessages by remember { mutableStateOf(false) }
    BackHandler(enabled = openedEntry != null || showSavedMessages || selectedTab != 0) {
        when {
            openedEntry != null -> openedEntry = null
            showSavedMessages -> showSavedMessages = false
            selectedTab != 0 -> selectedTab = 0
        }
    }
    val savedMessages = remember(userId) {
        mutableStateListOf<String>().apply { addAll(SavedMessagesStore.load(context, userId)) }
    }

    Scaffold(
        containerColor = if (palette.homeWallpaper != null) Color.Transparent else palette.background,
        bottomBar = {
            if (openedEntry == null && !showSavedMessages) {
                NavigationBar(
                    containerColor = if (palette.homeWallpaper != null) palette.surface.copy(alpha = 0.82f) else palette.surface,
                    contentColor = palette.accent
                ) {
                    val items = if (fa) listOf(
                        Triple("پیام‌ها", 0, Icons.Filled.Email),
                        Triple("اعضا", 1, Icons.Filled.Person),
                        Triple("تنظیمات", 2, Icons.Filled.Settings)
                    ) else listOf(
                        Triple("Chats", 0, Icons.Filled.Email),
                        Triple("Members", 1, Icons.Filled.Person),
                        Triple("Settings", 2, Icons.Filled.Settings)
                    )
                    items.forEach { item ->
                        NavigationBarItem(
                            selected = selectedTab == item.second,
                            onClick = { selectedTab = item.second },
                            icon = { Icon(imageVector = item.third, contentDescription = item.first, modifier = Modifier.size(24.dp)) },
                            label = { Text(item.first, fontSize = 10.sp, fontWeight = if (selectedTab == item.second) FontWeight.SemiBold else FontWeight.Normal) },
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
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(padding).background(if (palette.homeWallpaper != null && selectedTab != 2) Color.Transparent else palette.background),
            contentAlignment = Alignment.TopCenter
        ) {
            if (palette.homeWallpaper != null && selectedTab != 2) {
                Image(
                    painter = painterResource(palette.homeWallpaper),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.84f }
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.24f)))
            } else if (selectedTheme == "royal" && selectedTab != 2) {
                RoyalThemeBackdrop(Modifier.fillMaxSize())
            }
            val contentWidthLimit = nighthexContentWidthLimitDp(maxWidth.value.toInt()).dp
            Column(
                modifier = Modifier.fillMaxHeight()
                    .widthIn(max = contentWidthLimit)
                    .fillMaxWidth()
                    .background(if (palette.homeWallpaper != null && selectedTab != 2) Color.Transparent else palette.background)
            ) {
            if (openedEntry == null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 17.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showSavedMessages) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = if (fa) "بازگشت" else "Back",
                            tint = palette.accent,
                            modifier = Modifier.size(25.dp)
                                .graphicsLayer { rotationY = if (fa) 180f else 0f }
                                .clickable { showSavedMessages = false }
                                .padding(end = 2.dp)
                        )
                    }
                    Text(
                        "NIGHTX",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                }
                HorizontalDivider(color = palette.border.copy(alpha = 0.72f))
            }
            when {
                showSavedMessages -> SavedMessagesScreen(
                    fa = fa,
                    palette = palette,
                    accountId = userId,
                    messages = savedMessages,
                    onMessagesChanged = { SavedMessagesStore.save(context, userId, it) }
                )
                openedEntry != null -> ConversationScreen(
                    entry = openedEntry!!,
                    fa = fa,
                    palette = palette,
                    accessToken = accessToken,
                    userId = userId,
                    isAdmin = isAdmin,
                    onSaveMessage = { message ->
                        val savedText = message.body.trim().ifBlank {
                            message.attachmentName?.let { "📎 $it" }
                                ?: if (fa) "پیام بدون متن" else "Empty message"
                        }
                        val next = savedMessages.toList() + savedText
                        val persisted = withContext(Dispatchers.IO) {
                            SavedMessagesStore.save(context, userId, next)
                        }
                        if (persisted) savedMessages.add(savedText)
                        persisted
                    },
                    onBack = { openedEntry = null }
                )
                selectedTab == 0 -> InboxScreen(
                    fa = fa,
                    palette = palette,
                    accessToken = accessToken,
                    currentUserId = userId,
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
                selectedTab == 1 -> MemberDirectoryScreen(
                    fa = fa,
                    palette = palette,
                    accessToken = accessToken
                )
                selectedTab == 2 -> SettingsScreen(
                    fa = fa,
                    palette = palette,
                    selectedTheme = selectedTheme,
                    appLockEnabled = appLockEnabled,
                    onAppLockChange = onAppLockChange,
                    onAppLockPasswordSet = onAppLockPasswordSet,
                    onThemeChange = onThemeChange,
                    onLanguageChange = onLanguageChange,
                    onSignOut = onSignOut,
                    accessToken = accessToken,
                    userId = userId,
                    isAdmin = isAdmin,
                    deviceId = deviceId
                )
            }
            }
            if (!showSavedMessages && openedEntry == null) {
                NightlyCleanupBanner(
                    fa = fa,
                    palette = palette,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp)
                )
            }
        }
    }
}

@Composable
private fun NightlyCleanupBanner(
    fa: Boolean,
    palette: NightTheme,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val remainingMillis = millisUntilTehranMidnight(nowMillis)
    if (!shouldShowTehranCleanupCountdown(nowMillis)) return

    val totalSeconds = (remainingMillis + 999L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val countdown = "%02d:%02d".format(minutes, seconds)
    val red = Color(0xFFFF4D57)

    Column(
        modifier = modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .background(palette.surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (fa) "پاک‌سازی پیام‌ها در" else "Messages clear in",
            color = red,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(3.dp))
        Text(
            countdown,
            color = red,
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(5.dp))
        Text(
            if (fa) {
                "با پایان شمارش معکوس، پیام‌ها و تصاویر امروز پاک می‌شوند. اگر چیزی لازم دارید، از آن عکس بگیرید، کپی کنید یا در دانلودها ذخیره کنید."
            } else {
                "When the countdown ends, today's messages and images will be deleted. Take a screenshot, copy, or save anything you want to keep."
            },
            color = red,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AppLockScreen(
    fa: Boolean,
    palette: NightTheme,
    passwordHash: String,
    onUnlocked: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(palette.background).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("NIGHTHEX", color = palette.accent, fontSize = 27.sp,
            fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        Spacer(Modifier.height(18.dp))
        Text(if (fa) "برنامه قفل است" else "App locked",
            color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it.take(64); error = "" },
            label = { Text(if (fa) "رمز برنامه" else "App password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        if (error.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(error, color = Color(0xFFFF7777), fontSize = 12.sp)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                if (verifyAppLockPassword(password, passwordHash)) onUnlocked()
                else error = if (fa) "رمز اشتباه است." else "Incorrect password."
            },
            enabled = password.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
        ) { Text(if (fa) "بازکردن قفل" else "Unlock") }
    }
}

private fun createAppLockPasswordHash(password: String): String = runCatching {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
    val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    spec.clearPassword()
    Base64.encodeToString(salt, Base64.NO_WRAP) + ":" +
        Base64.encodeToString(hash, Base64.NO_WRAP)
}.getOrDefault("")

private fun verifyAppLockPassword(password: String, stored: String): Boolean = runCatching {
    val parts = stored.split(":")
    if (parts.size != 2) {
        false
    } else {
        val salt = Base64.decode(parts[0], Base64.NO_WRAP)
        val expected = Base64.decode(parts[1], Base64.NO_WRAP)
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        val actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        java.security.MessageDigest.isEqual(expected, actual)
    }
}.getOrDefault(false)

@Composable
private fun ScreenTitle(title: String, subtitle: String, palette: NightTheme) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 17.dp)) {
        Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(subtitle, color = palette.muted, fontSize = 11.sp)
    }
}


@Composable
private fun LoadingStatePanel(fa: Boolean, palette: NightTheme, message: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
        Text(message, color = palette.muted, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun EmptyStatePanel(
    fa: Boolean,
    palette: NightTheme,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text("—", color = palette.accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = palette.muted, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErrorStatePanel(
    fa: Boolean,
    palette: NightTheme,
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text("!", color = Color(0xFFFF8A80), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(message, color = palette.muted, fontSize = 11.sp, textAlign = TextAlign.Center)
        TextButton(onClick = onRetry) {
            Text(if (fa) "تلاش دوباره" else "Try again", color = palette.accent)
        }
    }
}

@Composable
private fun MemberDirectoryScreen(
    fa: Boolean,
    palette: NightTheme,
    accessToken: String
) {
    var members by remember { mutableStateOf<List<MemberDirectoryItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    LaunchedEffect(accessToken, retry) {
        var firstLoad = true
        while (true) {
            if (firstLoad && members.isEmpty()) loading = true
            val result = withContext(Dispatchers.IO) {
                MessagingRepository.loadChannelMembers(accessToken)
            }
            result.value?.let { freshMembers ->
                if (freshMembers != members) members = freshMembers
                error = ""
            } ?: run {
                if (members.isEmpty()) error = result.error.orEmpty()
            }
            loading = false
            firstLoad = false
            delay(60_000L)
        }
    }

    val filtered = members.filter {
        search.isBlank() ||
            it.username.contains(search.trim().removePrefix("@"), ignoreCase = true) ||
            it.displayName.contains(search.trim(), ignoreCase = true)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(bottom = 18.dp)
    ) {
        ScreenTitle(
            if (fa) "اعضای NIGHTHEX" else "NIGHTHEX Members",
            if (fa) "فهرست اعضای کانال اصلی" else "Members of the main channel",
            palette
        )
        OutlinedTextField(
            value = search,
            onValueChange = { search = it.take(48) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            label = { Text(if (fa) "جست‌وجوی عضو" else "Search members") },
            placeholder = { Text(if (fa) "نام یا شناسه کاربری" else "Name or username") }
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (fa) "تعداد اعضا: ${members.size}" else "Members: ${members.size}",
                color = palette.muted,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (loading) "…" else if (fa) "به‌روزرسانی" else "Refresh",
                color = palette.accent,
                fontSize = 11.sp,
                modifier = Modifier.clickable { if (!loading) retry++ }.padding(8.dp)
            )
        }
        when {
            loading -> Box(
                Modifier.fillMaxWidth().padding(28.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(color = palette.accent) }
            error.isNotBlank() -> Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(error, color = palette.muted, fontSize = 11.sp, textAlign = TextAlign.Center)
                Text(
                    if (fa) "تلاش دوباره" else "Try again",
                    color = palette.accent,
                    modifier = Modifier.clickable { retry++ }.padding(12.dp)
                )
            }
            filtered.isEmpty() -> Text(
                if (members.isEmpty()) {
                    if (fa) "هنوز عضوی در کانال ثبت نشده است." else "No channel members yet."
                } else {
                    if (fa) "عضوی با این مشخصات پیدا نشد." else "No matching members found."
                },
                color = palette.muted,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                textAlign = TextAlign.Center
            )
            else -> filtered.forEach { member ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                        .background(palette.surface, RoundedCornerShape(13.dp))
                        .padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(42.dp).background(palette.card, RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null,
                            tint = palette.accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            member.displayName.ifBlank { member.username.ifBlank { "NIGHTHEX member" } },
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            if (member.username.isNotBlank()) "@${member.username}" else member.userId.take(8),
                            color = palette.muted,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                    Text(
                        try {
                            java.time.Instant.parse(member.joinedAt)
                                .atZone(java.time.ZoneId.systemDefault())
                                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd"))
                        } catch (_: Exception) { "" },
                        color = palette.muted,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun InboxScreen(
    fa: Boolean,
    palette: NightTheme,
    accessToken: String,
    currentUserId: String,
    onOpenItem: (InboxItem) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenChannel: () -> Unit
) {
    var remoteItems by remember { mutableStateOf<List<InboxItem>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    var inboxError by remember { mutableStateOf("") }
    var inboxLoading by remember { mutableStateOf(true) }
    var inboxRetry by remember { mutableIntStateOf(0) }
    var members by remember { mutableStateOf<List<MemberDirectoryItem>>(emptyList()) }
    var membersLoading by remember { mutableStateOf(true) }
    var memberChatError by remember { mutableStateOf("") }
    var openingMemberId by remember { mutableStateOf<String?>(null) }
    var groupDialogOpen by remember { mutableStateOf(false) }
    var groupTitleDraft by remember { mutableStateOf("") }
    var groupMembersDraft by remember { mutableStateOf("") }
    var groupCreating by remember { mutableStateOf(false) }
    var groupCreateError by remember { mutableStateOf("") }
    val inboxScope = rememberCoroutineScope()
    LaunchedEffect(accessToken, currentUserId) {
        var firstLoad = true
        while (true) {
            if (firstLoad && members.isEmpty()) membersLoading = true
            val directory = withContext(Dispatchers.IO) {
                MessagingRepository.loadChannelMembers(accessToken)
            }
            directory.value?.let { rows ->
                val freshMembers = rows.filterNot { it.userId == currentUserId }
                if (freshMembers != members) members = freshMembers
                memberChatError = ""
            } ?: run {
                if (members.isEmpty()) memberChatError = directory.error.orEmpty()
            }
            membersLoading = false
            firstLoad = false
            delay(60_000L)
        }
    }
    LaunchedEffect(accessToken, inboxRetry) {
        if (accessToken.isNotBlank()) {
            inboxLoading = remoteItems.isEmpty()
            while (true) {
                val result = withContext(Dispatchers.IO) { MessagingRepository.loadInbox(accessToken) }
                result.value?.let { rows ->
                    if (rows != remoteItems) remoteItems = rows
                }
                val unread = withContext(Dispatchers.IO) { MessagingRepository.loadNighthexUnreadCount(accessToken) }
                unread.value?.let { freshCount ->
                    if (freshCount != unreadCount) unreadCount = freshCount
                }
                if (result.error != null && remoteItems.isEmpty()) inboxError = result.error
                else if (result.value != null) inboxError = ""
                inboxLoading = false
                delay(60_000L)
            }
        } else {
            inboxLoading = false
            inboxError = if (fa) "نشست ورود معتبر نیست." else "The sign-in session is unavailable."
        }
    }
    val mainChannelItem = remoteItems.firstOrNull {
        it.type == "channel" && it.title.equals("NIGHTHEX", ignoreCase = true)
    }
    Column(Modifier.fillMaxSize()) {
        InboxRow(
            title = "NIGHTHEX",
            subtitle = mainChannelItem?.preview?.takeIf { it.isNotBlank() }
                ?: if (fa) "کانال اصلی اعضای برنامه" else "Main channel for members",
            activityAt = mainChannelItem?.lastActivity,
            symbol = "N",
            pinned = true,
            palette = palette,
            unreadCount = unreadCount,
            onClick = {
                inboxScope.launch(Dispatchers.IO) {
                    MessagingRepository.markNighthexRead(accessToken)
                    val unread = MessagingRepository.loadNighthexUnreadCount(accessToken)
                    unread.value?.let { unreadCount = it }
                }
                onOpenChannel()
            }
        )
        InboxRow(
            title = if (fa) "پیام‌های ذخیره‌شده" else "Saved Messages",
            subtitle = if (fa) "فضای خصوصی و شخصی تو" else "Your private personal space",
            symbol = "☆", pinned = false, palette = palette, onClick = onOpenSaved
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    groupTitleDraft = ""
                    groupMembersDraft = ""
                    groupCreateError = ""
                    groupDialogOpen = true
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
            ) {
                Text(if (fa) "＋ گروه جدید" else "＋ New group", fontSize = 12.sp)
            }
        }
        val otherItems = remoteItems
            .filterNot { it.type == "channel" && it.title.equals("NIGHTHEX", ignoreCase = true) }
            .sortedByDescending { it.lastActivity }
        // Direct conversations are already shown above; don't list the same member twice.
        val existingDirectUsernames = otherItems
            .filter { it.type == "conversation" }
            .map { it.title.trim().removePrefix("@").lowercase() }
            .toSet()
        val membersWithoutChat = members.filterNot {
            it.username.trim().removePrefix("@").lowercase() in existingDirectUsernames
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            if (inboxLoading && otherItems.isEmpty()) {
                item { LoadingStatePanel(fa, palette, if (fa) "در حال دریافت پیام‌ها…" else "Loading messages…") }
            } else if (otherItems.isEmpty() && inboxError.isNotBlank()) {
                item {
                    ErrorStatePanel(
                        fa = fa, palette = palette,
                        message = if (fa) "اتصال برقرار نشد. اینترنت را بررسی و دوباره تلاش کن." else "Could not connect. Check your internet and try again.",
                        onRetry = { inboxRetry++ }
                    )
                }
            } else if (otherItems.isEmpty()) {
                item {
                    Text(
                        if (fa) "فعلاً فقط کانال اصلی NIGHTHEX فعال است؛ پیام‌های ذخیره‌شده همیشه خصوصی می‌مانند."
                        else "Only the main NIGHTHEX channel is active right now; Saved Messages stays private.",
                        color = palette.muted,
                        fontSize = 11.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                    )
                }
            } else {
                item {
                    Text(
                        if (fa) "پیام‌های دیگر" else "Other messages",
                        color = palette.muted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp)
                    )
                }
                items(otherItems, key = { it.id }) { entry ->
                    InboxRow(
                        title = entry.title,
                        subtitle = entry.preview.ifBlank { if (fa) "بدون پیام" else "No messages yet" },
                        symbol = if (entry.type == "channel") "▤" else "●",
                        pinned = false,
                        palette = palette,
                        activityAt = entry.lastActivity,
                        onClick = { onOpenItem(entry) }
                    )
                }
            }
            if (inboxError.isNotBlank()) item {
                Text(
                    if (fa) "دریافت پیام‌ها انجام نشد؛ اتصال و مهاجرت دیتابیس را بررسی کن."
                    else "Inbox could not be loaded. Check connection and database migration.",
                    color = palette.muted,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
            if (membersLoading) {
                item {
                    Text(if (fa) "در حال دریافت فهرست اعضا…" else "Loading members…",
                        color = palette.muted, fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp))
                }
            } else if (membersWithoutChat.isEmpty()) {
                // Keep the inbox clean when there are no additional members to show.
            } else {
                items(membersWithoutChat, key = { "member-${it.userId}" }) { member ->
                    val displayName = member.displayName.ifBlank {
                        member.username.ifBlank { if (fa) "کاربر NIGHTHEX" else "NIGHTHEX member" }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                            .background(palette.surface, RoundedCornerShape(13.dp))
                            .clickable(enabled = openingMemberId == null) {
                                inboxScope.launch {
                                    openingMemberId = member.userId
                                    memberChatError = ""
                                    val created = withContext(Dispatchers.IO) {
                                        MessagingRepository.createDirectConversation(accessToken, member.username)
                                    }
                                    val conversationId = created.value
                                    if (!conversationId.isNullOrBlank()) {
                                        onOpenItem(InboxItem(
                                            type = "conversation",
                                            id = conversationId,
                                            title = displayName,
                                            preview = "",
                                            lastActivity = "",
                                            isPrivate = true
                                        ))
                                    } else {
                                        memberChatError = created.error ?: if (fa) "گفت‌وگو باز نشد." else "Could not open chat."
                                    }
                                    openingMemberId = null
                                }
                            }
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(42.dp).background(palette.card, RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Person, contentDescription = null,
                                tint = palette.accent, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(displayName, color = Color.White, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(if (member.username.isNotBlank()) "@${member.username}" else "",
                                color = palette.muted, fontSize = 10.sp, maxLines = 1)
                        }
                        if (openingMemberId == member.userId) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = palette.accent, strokeWidth = 2.dp)
                        } else {
                            Text(if (fa) "پیام" else "Chat", color = palette.accent, fontSize = 11.sp)
                        }
                    }
                }
            }
            if (memberChatError.isNotBlank()) item {
                Text(memberChatError, color = Color(0xFFFF8A80), fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
            }
        }
    }
    if (groupDialogOpen) {
        AlertDialog(
            onDismissRequest = { if (!groupCreating) groupDialogOpen = false },
            title = {
                Text(if (fa) "ساخت گروه جدید" else "Create a group",
                    color = palette.accent, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        if (fa) "نام گروه و شناسه اعضا را وارد کن. شناسه‌ها را با ویرگول یا خط جدید جدا کن."
                        else "Enter a group name and member usernames. Separate usernames with commas or new lines.",
                        color = palette.muted, fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = groupTitleDraft,
                        onValueChange = { groupTitleDraft = it.take(60) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(if (fa) "نام گروه (اختیاری)" else "Group name (optional)") },
                        enabled = !groupCreating
                    )
                    OutlinedTextField(
                        value = groupMembersDraft,
                        onValueChange = { groupMembersDraft = it.take(1200) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        label = { Text(if (fa) "شناسه اعضا، بدون @ اجباری نیست" else "Member usernames") },
                        placeholder = { Text("@alex, sara") },
                        enabled = !groupCreating
                    )
                    if (groupCreateError.isNotBlank()) {
                        Text(groupCreateError, color = Color(0xFFFF8A80), fontSize = 11.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !groupCreating && groupMembersDraft.split(Regex("[,\\s]+"))
                        .count { it.trim().removePrefix("@").isNotBlank() } in 1..50,
                    onClick = {
                        inboxScope.launch {
                            groupCreating = true
                            groupCreateError = ""
                            val usernames = groupMembersDraft.split(Regex("[,\\s]+"))
                                .map { it.trim().removePrefix("@") }
                                .filter { it.isNotBlank() }
                                .distinctBy { it.lowercase() }
                            val created = withContext(Dispatchers.IO) {
                                MessagingRepository.createGroupConversation(
                                    accessToken, groupTitleDraft, usernames
                                )
                            }
                            val conversationId = created.value
                            if (!conversationId.isNullOrBlank()) {
                                inboxRetry++
                                groupDialogOpen = false
                                onOpenItem(InboxItem(
                                    type = "conversation",
                                    id = conversationId,
                                    title = groupTitleDraft.trim().ifBlank {
                                        if (fa) "گروه جدید" else "New group"
                                    },
                                    preview = "",
                                    lastActivity = "",
                                    isPrivate = true
                                ))
                            } else {
                                groupCreateError = created.error
                                    ?: if (fa) "ساخت گروه انجام نشد." else "Could not create group."
                            }
                            groupCreating = false
                        }
                    }
                ) { Text(if (groupCreating) "…" else if (fa) "ساخت گروه" else "Create group") }
            },
            dismissButton = {
                TextButton(
                    enabled = !groupCreating,
                    onClick = { groupDialogOpen = false }
                ) { Text(if (fa) "انصراف" else "Cancel") }
            },
            containerColor = palette.surface
        )
    }
}

@Composable
private fun InboxRow(
    title: String,
    subtitle: String,
    symbol: String,
    pinned: Boolean,
    palette: NightTheme,
    unreadCount: Int = 0,
    activityAt: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp)
            .background(palette.surface.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
            .border(0.8.dp, palette.border.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).background(palette.card, RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            when (symbol) {
                "☆" -> Icon(Icons.Filled.Star, contentDescription = title, tint = palette.accent, modifier = Modifier.size(21.dp))
                "●" -> Icon(Icons.Filled.Person, contentDescription = title, tint = palette.accent, modifier = Modifier.size(21.dp))
                "▤" -> Icon(Icons.Filled.Email, contentDescription = title, tint = palette.accent, modifier = Modifier.size(21.dp))
                else -> Text(symbol, color = palette.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Text(
                subtitle,
                color = palette.muted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        val activityLabel = formatInboxTimestamp(activityAt)
        if (activityLabel.isNotBlank()) {
            Text(
                activityLabel,
                color = palette.muted,
                fontSize = 9.sp,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
        if (unreadCount > 0) {
            Box(
                modifier = Modifier.background(palette.accent, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(unreadCount.coerceAtMost(99).let { if (it == 99) "99+" else it.toString() },
                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
        }
        if (pinned) Text("⌖", color = palette.accent, fontSize = 18.sp)
    }
}

private fun formatChannelCreatedAt(value: String): String {
    if (value.isBlank()) return ""
    return try {
        val instant = java.time.Instant.parse(value)
        val formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd")
            .withZone(java.time.ZoneId.systemDefault())
        formatter.format(instant)
    } catch (_: Exception) {
        value.substringBefore('T').take(10)
    }
}

private fun formatMessageTime(value: String): String {
    if (value.isBlank()) return ""
    return try {
        val instant = java.time.Instant.parse(value)
        java.time.format.DateTimeFormatter.ofPattern("HH:mm")
            .withZone(java.time.ZoneId.systemDefault())
            .format(instant)
    } catch (_: Exception) {
        ""
    }
}

private fun formatInboxTimestamp(value: String?): String {
    if (value.isNullOrBlank()) return ""
    return try {
        val instant = java.time.Instant.parse(value)
        val zone = java.time.ZoneId.systemDefault()
        val dateTime = instant.atZone(zone)
        val today = java.time.LocalDate.now(zone)
        val pattern = if (dateTime.toLocalDate() == today) "HH:mm" else "MM/dd"
        java.time.format.DateTimeFormatter.ofPattern(pattern).format(dateTime)
    } catch (_: Exception) {
        ""
    }
}

@Composable
private fun SavedMessagesScreen(
    fa: Boolean,
    palette: NightTheme,
    accountId: String,
    messages: MutableList<String>,
    onMessagesChanged: (List<String>) -> Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var mediaStatus by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    suspend fun persist(next: List<String>): Boolean =
        withContext(Dispatchers.IO) { onMessagesChanged(next) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            scope.launch {
                busy = true
                mediaStatus = if (fa) "در حال ذخیره امن فایل..." else "Encrypting and saving attachment..."
                val imported = withContext(Dispatchers.IO) {
                    runCatching { SavedMediaStore.import(context, accountId, uri) }
                }
                val attachment = imported.getOrNull()
                if (attachment == null) {
                    mediaStatus = if (fa) "ذخیره فایل انجام نشد؛ حجم، فضای خالی و دسترسی فایل را بررسی کن." else "Could not save. Check file size, free space, and file access."
                } else {
                    val encoded = SavedMediaStore.encode(attachment)
                    val next = messages.toList() + encoded
                    if (persist(next)) {
                        messages.add(encoded)
                        mediaStatus = if (fa) "فایل رمزگذاری و ذخیره شد." else "Attachment encrypted and saved."
                    } else {
                        withContext(Dispatchers.IO) { SavedMediaStore.delete(context, accountId, attachment) }
                        mediaStatus = if (fa) "ثبت پیوست در فهرست یادداشت‌ها انجام نشد؛ دوباره تلاش کن." else "Could not save attachment entry. Please try again."
                    }
                }
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        ScreenTitle(
            if (fa) "پیام‌های ذخیره‌شده" else "Saved Messages",
            if (fa) "خصوصی و رمزگذاری‌شده روی همین دستگاه" else "Private and encrypted on this device",
            palette
        )
        Text(
            if (fa) "یادداشت‌ها و پیوست‌ها در حافظه خصوصی برنامه می‌مانند و با پاک‌سازی نیمه‌شب حذف نمی‌شوند. با حذف برنامه یا پاک‌کردن داده‌های آن، ممکن است از بین بروند."
            else "Notes and attachments stay in private app storage and are not part of midnight cleanup. Uninstalling the app or clearing its data can erase them.",
            color = palette.muted, fontSize = 10.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        if (messages.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (fa) "${messages.size} مورد ذخیره‌شده" else "${messages.size} saved items", color = palette.muted, fontSize = 11.sp)
                TextButton(onClick = { confirmClear = true }, enabled = !busy) {
                    Text(if (fa) "پاک‌کردن همه" else "Clear all", color = palette.accent, fontSize = 11.sp)
                }
            }
        }
        if (messages.isEmpty()) {
            Text(
                if (fa) "هنوز چیزی ذخیره نکرده‌ای. می‌توانی یادداشت، عکس، فیلم یا فایل صوتی اضافه کنی."
                else "Nothing saved yet. Add a note, photo, video, or audio file.",
                color = palette.muted, fontSize = 12.sp, lineHeight = 21.sp,
                modifier = Modifier.padding(8.dp)
            )
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 10.dp)
        ) {
            items(messages.size) { index ->
                val message = messages[index]
                val attachment = SavedMediaStore.decode(message)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        .background(palette.surface, RoundedCornerShape(12.dp))
                        .padding(start = 12.dp, top = 10.dp, end = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (attachment != null) {
                        if (attachment.kind == "image") {
                            SavedMediaImagePreview(
                                context = context,
                                accountId = accountId,
                                attachment = attachment,
                                fa = fa,
                                palette = palette
                            )
                        } else {
                            Box(
                                Modifier.size(72.dp).background(palette.card, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    when (attachment.kind) {
                                        "video" -> "▶"
                                        "audio" -> "♫"
                                        else -> "FILE"
                                    },
                                    color = palette.accent,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text(
                                when (attachment.kind) {
                                    "image" -> if (fa) "عکس" else "Photo"
                                    "video" -> if (fa) "ویدیو" else "Video"
                                    "audio" -> if (fa) "فایل صوتی" else "Audio"
                                    else -> if (fa) "فایل" else "File"
                                },
                                color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                attachment.displayName,
                                color = Color.White, fontSize = 12.sp, maxLines = 2
                            )
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        val opened = withContext(Dispatchers.IO) {
                                            SavedMediaStore.open(context, accountId, attachment)
                                        }
                                        if (!opened) {
                                            mediaStatus = if (fa) "فایل خراب است یا برنامه‌ای برای بازکردن این نوع فایل پیدا نشد." else "The file is damaged or no app can open this file type."
                                        }
                                        busy = false
                                    }
                                }
                            ) {
                                Text(if (fa) "بازکردن / پخش" else "Open / Play", color = palette.accent)
                            }
                        }
                    } else {
                        Text(
                            message,
                            color = Color.White, fontSize = 13.sp, lineHeight = 19.sp,
                            modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                        )
                    }
                    IconButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                val next = messages.toMutableList().apply { removeAt(index) }
                                if (persist(next)) {
                                    messages.removeAt(index)
                                    if (attachment != null) {
                                        withContext(Dispatchers.IO) {
                                            SavedMediaStore.delete(context, accountId, attachment)
                                        }
                                    }
                                } else {
                                    mediaStatus = if (fa) "حذف ذخیره نشد؛ دوباره تلاش کن." else "Delete was not saved. Please try again."
                                }
                                busy = false
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = if (fa) "حذف مورد" else "Delete item", tint = palette.muted)
                    }
                }
            }
        }
        if (busy) {
            LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                color = palette.accent,
                trackColor = palette.surface
            )
        }
        if (mediaStatus.isNotBlank()) {
            Text(mediaStatus, color = palette.muted, fontSize = 10.sp, modifier = Modifier.padding(vertical = 4.dp))
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it.take(4000) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (fa) "پیام یا یادداشت..." else "Message or note...") },
            minLines = 2,
            maxLines = 4,
            enabled = !busy
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                enabled = !busy,
                onClick = { mediaPicker.launch(arrayOf("image/*", "video/*", "audio/*", "application/*")) }
            ) { Text(if (fa) "پیوست رسانه" else "Attach media") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${draft.length}/4000", color = palette.muted, fontSize = 10.sp)
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = {
                        if (draft.isNotBlank() && !busy) {
                            scope.launch {
                                busy = true
                                val note = draft.trim()
                                val next = messages.toList() + note
                                if (persist(next)) {
                                    messages.add(note)
                                    draft = ""
                                } else {
                                    mediaStatus = if (fa) "یادداشت ذخیره نشد؛ فضای خالی گوشی را بررسی کن." else "Note could not be saved. Check device storage."
                                }
                                busy = false
                            }
                        }
                    },
                    enabled = draft.isNotBlank() && !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
                ) { Text(if (fa) "ذخیره" else "Save") }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmClear = false },
            title = { Text(if (fa) "پاک‌کردن همه یادداشت‌ها؟" else "Clear all saved items?") },
            text = { Text(if (fa) "این کار برگشت‌پذیر نیست." else "This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            if (persist(emptyList())) {
                                messages.clear()
                                withContext(Dispatchers.IO) {
                                    SavedMediaStore.clearAccount(context, accountId)
                                }
                                confirmClear = false
                            } else {
                                mediaStatus = if (fa) "پاک‌کردن ذخیره نشد؛ دوباره تلاش کن." else "Could not save the clear operation. Try again."
                            }
                            busy = false
                        }
                    }
                ) { Text(if (fa) "پاک‌کردن" else "Clear", color = palette.accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }, enabled = !busy) {
                    Text(if (fa) "انصراف" else "Cancel", color = palette.muted)
                }
            },
            containerColor = palette.surface, titleContentColor = Color.White, textContentColor = palette.muted
        )
    }
}

@Composable
private fun SavedMediaImagePreview(
    context: android.content.Context,
    accountId: String,
    attachment: SavedMediaAttachment,
    fa: Boolean,
    palette: NightTheme
) {
    var imageUri by remember(accountId, attachment.fileName) { mutableStateOf<Uri?>(null) }
    LaunchedEffect(accountId, attachment.fileName) {
        imageUri = withContext(Dispatchers.IO) {
            runCatching { SavedMediaStore.uriFor(context, accountId, attachment) }.getOrNull()
        }
    }
    if (imageUri != null) {
        AsyncImage(
            model = imageUri,
            contentDescription = if (fa) "پیش‌نمایش عکس ذخیره‌شده" else "Saved image preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(76.dp).background(palette.card, RoundedCornerShape(8.dp))
        )
    } else {
        Box(
            Modifier.size(76.dp).background(palette.card, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(if (fa) "عکس" else "Photo", color = palette.muted, fontSize = 10.sp)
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
    isAdmin: Boolean,
    onSaveMessage: suspend (ChatMessage) -> Boolean,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val rows = remember(entry.id, userId) { mutableStateListOf<ChatMessage>() }
    val messageListState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageAction by remember { mutableStateOf("menu") }
    var reportReason by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var messageReactions by remember(entry.id, userId) { mutableStateOf<Map<String, List<MessageReaction>>>(emptyMap()) }
    var editDraft by remember { mutableStateOf("") }
    var actionLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var selectedAttachment by remember { mutableStateOf<Uri?>(null) }
    var attachmentBusy by remember { mutableStateOf(false) }
    var messagesLoading by remember { mutableStateOf(true) }
    var messagesRetry by remember { mutableIntStateOf(0) }
    var senderProfiles by remember(entry.id, userId) { mutableStateOf<Map<String, ChatSenderProfile>>(emptyMap()) }
    var selectedProfileAvatar by remember { mutableStateOf<String?>(null) }
    val senderIdsKey = rows.map { it.senderId }.filter { it.isNotBlank() }.distinct().sorted().joinToString(",")
    val messageIdsKey = rows.map { it.id }.filter { it.isNotBlank() }.joinToString(",")
    var showChannelDetails by remember { mutableStateOf(false) }
    var channelDetailsLoading by remember { mutableStateOf(false) }
    var channelDetailsError by remember { mutableStateOf("") }
    var channelDetails by remember { mutableStateOf<ChannelDetails?>(null) }
    var groupManageAllowed by remember { mutableStateOf(false) }
    var groupManageDialog by remember { mutableStateOf(false) }
    var groupManageLoading by remember { mutableStateOf(false) }
    var groupManageStatus by remember { mutableStateOf("") }
    var groupMemberUsername by remember { mutableStateOf("") }
    var groupMembers by remember { mutableStateOf<List<ConversationMember>>(emptyList()) }
    var channelManageAllowed by remember { mutableStateOf(false) }
    var channelManageDialog by remember { mutableStateOf(false) }
    var channelManageLoading by remember { mutableStateOf(false) }
    var channelManageStatus by remember { mutableStateOf("") }
    var channelDeleteConfirm by remember { mutableStateOf(false) }
    var channelInviteCandidates by remember { mutableStateOf<List<MemberDirectoryItem>>(emptyList()) }
    var channelSelectedInviteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var channelOwnerMembers by remember { mutableStateOf<List<AdminChannelMember>>(emptyList()) }
    var channelSuspendTarget by remember { mutableStateOf<AdminChannelMember?>(null) }
    var channelSuspendHours by remember { mutableIntStateOf(24) }
    var channelSuspendReason by remember { mutableStateOf("Channel moderation") }
    var transferProgress by remember { mutableFloatStateOf(0f) }
    var transferMessageId by remember { mutableStateOf<String?>(null) }
    var transferKind by remember { mutableStateOf("") }
    var transferActive by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<ChatMessage?>(null) }
    var pendingGallerySave by remember { mutableStateOf<ChatMessage?>(null) }
    val downloadAction = remember { mutableStateOf<((ChatMessage) -> Unit)?>(null) }
    val gallerySaveAction = remember { mutableStateOf<((ChatMessage) -> Unit)?>(null) }
    val downloadPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = pendingDownload
        pendingDownload = null
        if (granted && target != null) downloadAction.value?.invoke(target)
        else if (!granted) status = if (fa) "اجازهٔ ذخیره فایل داده نشد." else "Storage permission was not granted."
    }
    val galleryPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val target = pendingGallerySave
        pendingGallerySave = null
        if (granted && target != null) gallerySaveAction.value?.invoke(target)
        else if (!granted) status = if (fa) "اجازهٔ ذخیره در گالری داده نشد." else "Gallery storage permission was not granted."
    }
    fun downloadAttachment(message: ChatMessage) {
        val path = message.attachmentPath ?: return
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownload = message
            downloadPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        if (transferActive) return
        scope.launch {
            transferActive = true
            transferKind = "download"
            transferMessageId = message.id
            transferProgress = 0f
            status = if (fa) "در حال آماده‌سازی دانلود..." else "Preparing download..."
            try {
                val signed = withContext(Dispatchers.IO) { MessagingRepository.createChatAttachmentSignedUrl(accessToken, path) }
                val url = signed.value ?: error(signed.error ?: "Could not create download link.")
                val rawName = message.attachmentName?.takeIf { it.isNotBlank() } ?: "NIGHTHEX_attachment"
                val safeName = rawName.substringAfterLast('/').substringAfterLast('\\')
                    .replace(Regex("[^A-Za-z0-9._ -]"), "_").take(120).ifBlank { "NIGHTHEX_attachment" }
                val request = DownloadManager.Request(Uri.parse(url)).setTitle(safeName)
                    .setDescription(if (fa) "دانلود پیوست از NIGHTHEX" else "Downloading attachment from NIGHTHEX")
                    .setMimeType(message.attachmentMime?.takeIf { it.isNotBlank() } ?: "application/octet-stream")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                val manager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
                val id = manager.enqueue(request)
                var finished = false
                while (!finished) {
                    val state = withContext(Dispatchers.IO) {
                        manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                            if (!cursor.moveToFirst()) null else Triple(
                                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            )
                        }
                    } ?: error(if (fa) "وضعیت دانلود پیدا نشد." else "Download status unavailable.")
                    if (state.second > 0L) transferProgress = (state.first.toFloat() / state.second).coerceIn(0f, 1f)
                    when (state.third) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            transferProgress = 1f
                            status = if (fa) "دانلود کامل شد؛ در پوشه Downloads ذخیره شد." else "Download complete; saved in Downloads."
                            finished = true
                        }
                        DownloadManager.STATUS_FAILED -> error(if (fa) "دانلود ناموفق بود؛ اتصال یا فضای خالی را بررسی کن." else "Download failed. Check connection and free space.")
                    }
                    if (!finished) delay(250)
                }
            } catch (e: Exception) {
                status = e.message ?: if (fa) "دانلود ناموفق بود." else "Download failed."
            } finally {
                transferActive = false
                transferKind = ""
                transferMessageId = null
            }
        }
    }
    fun saveAttachmentToGallery(message: ChatMessage) {
        val path = message.attachmentPath ?: return
        val mime = message.attachmentMime.orEmpty()
        if (!mime.startsWith("image/") && !mime.startsWith("video/")) {
            status = if (fa) "فقط عکس و ویدیو در گالری ذخیره می‌شوند." else "Only photos and videos can be saved to the gallery."
            return
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingGallerySave = message
            galleryPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        if (transferActive) return
        scope.launch {
            transferActive = true
            transferKind = "gallery"
            transferMessageId = message.id
            transferProgress = 0f
            status = if (fa) "در حال ذخیره در گالری..." else "Saving to gallery..."
            var insertedUri: Uri? = null
            var legacyFile: java.io.File? = null
            try {
                val signed = withContext(Dispatchers.IO) {
                    MessagingRepository.createChatAttachmentSignedUrl(accessToken, path)
                }
                val url = signed.value ?: error(signed.error ?: "Could not create attachment link.")
                val rawName = message.attachmentName?.takeIf { it.isNotBlank() } ?: "NIGHTHEX_media"
                val safeName = rawName.substringAfterLast('/').substringAfterLast('\\')
                    .replace(Regex("[^A-Za-z0-9._ -]"), "_").take(120).ifBlank { "NIGHTHEX_media" }
                withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val isVideo = mime.startsWith("video/")
                        val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                            put(MediaStore.MediaColumns.MIME_TYPE, mime)
                            put(MediaStore.MediaColumns.RELATIVE_PATH,
                                if (isVideo) Environment.DIRECTORY_MOVIES + "/NIGHTHEX"
                                else Environment.DIRECTORY_PICTURES + "/NIGHTHEX")
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                        val destination = resolver.insert(collection, values)
                            ?: error("Could not create gallery media entry.")
                        insertedUri = destination
                        try {
                            val connection = java.net.URL(url).openConnection()
                            connection.connectTimeout = 30000
                            connection.readTimeout = 120000
                            val http = connection as? java.net.HttpURLConnection
                            if (http != null && http.responseCode !in 200..299) {
                                error("Media download failed (${http.responseCode}).")
                            }
                            val totalBytes = connection.contentLengthLong
                            connection.getInputStream().use { input ->
                                resolver.openOutputStream(destination, "w")?.use { output ->
                                    val buffer = ByteArray(128 * 1024)
                                    var copied = 0L
                                    while (true) {
                                        val count = input.read(buffer)
                                        if (count < 0) break
                                        output.write(buffer, 0, count)
                                        copied += count
                                        if (totalBytes > 0L) {
                                            val progress = (copied.toFloat() / totalBytes).coerceIn(0f, 1f)
                                            scope.launch { transferProgress = progress }
                                        }
                                    }
                                    output.flush()
                                } ?: error("Could not open gallery output.")
                            }
                            http?.disconnect()
                            val publish = ContentValues().apply {
                                put(MediaStore.MediaColumns.IS_PENDING, 0)
                            }
                            resolver.update(destination, publish, null, null)
                        } catch (e: Exception) {
                            resolver.delete(destination, null, null)
                            throw e
                        }
                    } else {
                        val folderName = if (mime.startsWith("video/")) Environment.DIRECTORY_MOVIES
                            else Environment.DIRECTORY_PICTURES
                        val folder = java.io.File(
                            Environment.getExternalStoragePublicDirectory(folderName),
                            "NIGHTHEX"
                        )
                        if (!folder.exists() && !folder.mkdirs()) error("Could not create gallery folder.")
                        val destination = java.io.File(folder, safeName)
                        legacyFile = destination
                        val connection = java.net.URL(url).openConnection()
                        connection.connectTimeout = 30000
                        connection.readTimeout = 120000
                        val http = connection as? java.net.HttpURLConnection
                        if (http != null && http.responseCode !in 200..299) {
                            error("Media download failed (${http.responseCode}).")
                        }
                        val totalBytes = connection.contentLengthLong
                        connection.getInputStream().use { input ->
                            java.io.FileOutputStream(destination).use { output ->
                                val buffer = ByteArray(128 * 1024)
                                var copied = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    output.write(buffer, 0, count)
                                    copied += count
                                    if (totalBytes > 0L) {
                                        val progress = (copied.toFloat() / totalBytes).coerceIn(0f, 1f)
                                        scope.launch { transferProgress = progress }
                                    }
                                }
                                output.flush()
                            }
                        }
                        http?.disconnect()
                        MediaScannerConnection.scanFile(context, arrayOf(destination.absolutePath), arrayOf(mime), null)
                    }
                }
                transferProgress = 1f
                status = if (fa) "ذخیره شد؛ فایل در آلبوم NIGHTHEX گالری قرار گرفت." else "Saved to the NIGHTHEX album in your gallery."
            } catch (e: Exception) {
                insertedUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
                legacyFile?.delete()
                status = e.message ?: if (fa) "ذخیره در گالری ناموفق بود." else "Could not save to gallery."
            } finally {
                transferActive = false
                transferKind = ""
                transferMessageId = null
            }
        }
    }
    gallerySaveAction.value = ::saveAttachmentToGallery
    downloadAction.value = ::downloadAttachment
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showPollComposer by remember { mutableStateOf(false) }
    var pollQuestionDraft by remember { mutableStateOf("") }
    var pollOptionDrafts by remember { mutableStateOf(listOf("", "", "", "")) }
    var pollBusy by remember { mutableStateOf(false) }
    var pollVotes by remember(entry.id, userId) { mutableStateOf<Map<String, PollVoteSummary>>(emptyMap()) }
    var showCameraOptions by remember { mutableStateOf(false) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureFile by remember { mutableStateOf<java.io.File?>(null) }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) selectedAttachment = uri
    }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) selectedAttachment = uri
    }
    val photoCapture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && pendingCaptureUri != null) {
            selectedAttachment = pendingCaptureUri
        } else {
            pendingCaptureFile?.delete()
        }
        pendingCaptureUri = null
        pendingCaptureFile = null
    }
    val videoCapture = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { success ->
        if (success && pendingCaptureUri != null) {
            selectedAttachment = pendingCaptureUri
        } else {
            pendingCaptureFile?.delete()
        }
        pendingCaptureUri = null
        pendingCaptureFile = null
    }
    fun prepareCameraCapture(extension: String): Uri {
        val directory = java.io.File(context.cacheDir, "chat-capture")
        if (!directory.exists() && !directory.mkdirs()) error("Could not prepare camera storage.")
        val file = java.io.File(directory, "nighthex_${System.currentTimeMillis()}.$extension")
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.files", file
        )
        pendingCaptureFile = file
        pendingCaptureUri = uri
        return uri
    }
    LaunchedEffect(entry.id, accessToken, userId) {
        groupManageAllowed = false
        channelManageAllowed = false
        if (entry.type == "channel") {
            val ownerMembers = withContext(Dispatchers.IO) {
                MessagingRepository.loadOwnedChannelMembers(accessToken, entry.id)
            }
            channelManageAllowed = ownerMembers.isSuccess
            channelOwnerMembers = ownerMembers.value.orEmpty()
        }
        if (entry.type == "conversation") {
            val info = withContext(Dispatchers.IO) {
                MessagingRepository.loadConversationInfo(accessToken, entry.id)
            }
            groupManageAllowed = info.value?.let {
                it.kind == "group" && it.createdBy == userId
            } == true
        }
    }
    LaunchedEffect(entry.id, accessToken, userId, messagesRetry) {
        if (accessToken.isNotBlank()) {
            messagesLoading = rows.isEmpty()
            val loadLatest: suspend () -> RepositoryResult<List<ChatMessage>> = {
                withContext(Dispatchers.IO) {
                    when (entry.type) {
                        "main" -> MessagingRepository.loadMainChannelPosts(accessToken)
                        "channel" -> MessagingRepository.loadChannelPosts(accessToken, entry.id)
                        else -> MessagingRepository.loadConversationMessages(accessToken, entry.id)
                    }
                }
            }
            val result = loadLatest()
            result.value?.let { rows.clear(); rows.addAll(it) }
            status = result.error.orEmpty()
            messagesLoading = false

            val realtimeTable = if (entry.type == "conversation") "messages" else "channel_posts"
            val realtimeColumn = if (entry.type == "conversation") "conversation_id" else "channel_id"
            val subscription = RealtimeMessageSubscription(
                accessToken = accessToken,
                table = realtimeTable,
                filterColumn = realtimeColumn,
                filterValue = entry.id
            ) {
                scope.launch {
                    val refreshed = loadLatest()
                    refreshed.value?.let { rows.clear(); rows.addAll(it) }
                    if (refreshed.error != null) status = refreshed.error
                }
            }
            subscription.start()
            try {
                while (true) {
                    when (entry.type) {
                        "main" -> withContext(Dispatchers.IO) {
                            MessagingRepository.markNighthexRead(accessToken)
                        }
                        "channel" -> Unit
                        else -> withContext(Dispatchers.IO) {
                            MessagingRepository.markConversationRead(accessToken, entry.id)
                        }
                    }
                    // Recovery refresh every 30 seconds; normal message updates arrive over Realtime.
                    delay(60_000L)
                    val refreshed = loadLatest()
                    refreshed.value?.let { rows.clear(); rows.addAll(it) }
                    if (refreshed.error != null) status = refreshed.error
                }
            } finally {
                subscription.close()
            }
        } else {
            messagesLoading = false
            status = if (fa) "نشست ورود معتبر نیست." else "The sign-in session is unavailable."
        }
    }
    LaunchedEffect(rows.size) {
        if (rows.isNotEmpty()) {
            delay(80)
            val lastItemIndex = (messageListState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            messageListState.animateScrollToItem(lastItemIndex)
        }
    }
    LaunchedEffect(accessToken, senderIdsKey) {
        if (accessToken.isNotBlank() && senderIdsKey.isNotBlank()) {
            val result = withContext(Dispatchers.IO) {
                MessagingRepository.loadMessageSenderProfiles(accessToken, senderIdsKey.split(","))
            }
            result.value?.let { senderProfiles = it }
        }
    }
    val pollIdsKey = rows.filter { MessagingRepository.parsePollBody(it.body) != null }
        .map { it.id }.sorted().joinToString(",")
    LaunchedEffect(accessToken, entry.type, pollIdsKey) {
        if (accessToken.isNotBlank() && pollIdsKey.isNotBlank()) {
            while (true) {
                val result = withContext(Dispatchers.IO) {
                    MessagingRepository.loadPollVotes(accessToken, entry.type, pollIdsKey.split(","), userId)
                }
                result.value?.let { pollVotes = it }
                delay(7000)
            }
        } else pollVotes = emptyMap()
    }
    LaunchedEffect(accessToken, entry.type, messageIdsKey) {
        if (accessToken.isNotBlank() && messageIdsKey.isNotBlank()) {
            val result = withContext(Dispatchers.IO) {
                MessagingRepository.loadMessageReactions(accessToken, entry.type, messageIdsKey.split(","), userId)
            }
            result.value?.let { messageReactions = it }
        } else messageReactions = emptyMap()
    }
    Box(Modifier.fillMaxSize()) {
        palette.chatWallpaper?.let { wallpaper ->
            Image(
                painter = painterResource(wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.84f }
            )
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)))
        }
        Column(Modifier.fillMaxSize().padding(14.dp)) {
        ScreenTitle(entry.title, if (entry.type == "main") { if (fa) "اتاق مشترک اعضا" else "Shared member room" } else { if (fa) "گفت‌وگوی مستقل" else "Conversation" }, palette)
        if (groupManageAllowed) {
            TextButton(
                enabled = !groupManageLoading,
                onClick = {
                    scope.launch {
                        groupManageLoading = true
                        groupManageStatus = ""
                        val result = withContext(Dispatchers.IO) {
                            MessagingRepository.loadConversationMembers(accessToken, entry.id)
                        }
                        groupMembers = result.value.orEmpty()
                        groupManageStatus = result.error.orEmpty()
                        groupManageDialog = true
                        groupManageLoading = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (fa) "⚙ مدیریت اعضای گروه" else "⚙ Manage group members",
                    color = palette.accent, fontSize = 12.sp)
            }
        }
        if (channelManageAllowed) {
            TextButton(enabled = !channelManageLoading, onClick = {
                scope.launch {
                    channelManageLoading = true
                    channelManageStatus = ""
                    val candidates = withContext(Dispatchers.IO) {
                        MessagingRepository.loadChannelInviteCandidates(accessToken, entry.id)
                    }
                    channelInviteCandidates = candidates.value.orEmpty()
                    channelManageStatus = candidates.error.orEmpty()
                    val members = withContext(Dispatchers.IO) {
                        MessagingRepository.loadOwnedChannelMembers(accessToken, entry.id)
                    }
                    channelOwnerMembers = members.value.orEmpty()
                    channelManageDialog = true
                    channelManageLoading = false
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Text(if (fa) "⚙ مدیریت کانال" else "⚙ Manage channel", color = palette.accent, fontSize = 12.sp)
            }
        }
        if (entry.type == "main") {
            TextButton(
                onClick = {
                    showChannelDetails = !showChannelDetails
                    if (showChannelDetails && channelDetails == null && !channelDetailsLoading) {
                        scope.launch {
                            channelDetailsLoading = true
                            channelDetailsError = ""
                            val result = withContext(Dispatchers.IO) {
                                MessagingRepository.loadMainChannelDetails(accessToken)
                            }
                            channelDetails = result.value
                            channelDetailsError = result.error.orEmpty()
                            channelDetailsLoading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (fa) "ⓘ  اطلاعات کانال" else "ⓘ  Channel information",
                    color = palette.accent, fontSize = 12.sp)
            }
            if (showChannelDetails) {
                Column(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp)
                        .background(palette.surface, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (channelDetailsLoading) {
                        LoadingStatePanel(fa, palette, if (fa) "در حال دریافت اطلاعات کانال…" else "Loading channel details…")
                    } else if (channelDetailsError.isNotBlank()) {
                        Text(channelDetailsError, color = palette.muted, fontSize = 11.sp)
                        Text(
                            if (fa) "تلاش دوباره" else "Try again",
                            color = palette.accent,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    channelDetailsLoading = true
                                    channelDetailsError = ""
                                    val result = withContext(Dispatchers.IO) {
                                        MessagingRepository.loadMainChannelDetails(accessToken)
                                    }
                                    channelDetails = result.value
                                    channelDetailsError = result.error.orEmpty()
                                    channelDetailsLoading = false
                                }
                            }.padding(vertical = 5.dp)
                        )
                    } else {
                        val details = channelDetails
                        if (details != null) {
                            Text(details.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                details.description.ifBlank { if (fa) "بدون توضیحات" else "No description" },
                                color = palette.muted, fontSize = 12.sp, lineHeight = 18.sp
                            )
                            Text(
                                if (details.isPrivate) {
                                    if (fa) "خصوصی · فقط اعضای مجاز" else "Private · invited members only"
                                } else {
                                    if (fa) "عمومی" else "Public"
                                },
                                color = palette.accent, fontSize = 11.sp
                            )
                            Text(
                                if (fa) "تعداد اعضا: ${details.memberCount}" else "Members: ${details.memberCount}",
                                color = Color.White, fontSize = 11.sp
                            )
                            if (details.ownerDisplayName.isNotBlank()) {
                                Text(
                                    (if (fa) "مدیر کانال: " else "Channel owner: ") +
                                        details.ownerDisplayName +
                                        details.ownerUsername.takeIf { it.isNotBlank() }?.let { " (@$it)" }.orEmpty(),
                                    color = palette.muted, fontSize = 11.sp
                                )
                            }
                            val createdLabel = formatChannelCreatedAt(details.createdAt)
                            if (createdLabel.isNotBlank()) {
                                Text(
                                    (if (fa) "تاریخ ایجاد: " else "Created: ") + createdLabel,
                                    color = palette.muted, fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
        LazyColumn(state = messageListState, modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messagesLoading && rows.isEmpty()) {
                item { LoadingStatePanel(fa, palette, if (fa) "در حال دریافت گفتگو…" else "Loading conversation…") }
            } else if (rows.isEmpty() && status.isNotBlank()) {
                item {
                    ErrorStatePanel(
                        fa = fa, palette = palette,
                        message = if (fa) "گفتگو بارگذاری نشد. اتصال اینترنت را بررسی کن." else "The conversation could not be loaded. Check your connection.",
                        onRetry = { messagesRetry++ }
                    )
                }
            } else if (rows.isEmpty()) {
                item {
                    EmptyStatePanel(
                        fa = fa, palette = palette,
                        title = if (fa) "هنوز پیامی نیست" else "No messages yet",
                        subtitle = if (fa) "اولین پیام این گفتگو را بفرست." else "Send the first message in this conversation."
                    )
                }
            }
            items(rows, key = { it.id }) { message ->
                val isOwnMessage = message.senderId == userId
                val senderProfile = senderProfiles[message.senderId]
                val senderLabel = senderProfile?.displayName?.takeIf { it.isNotBlank() }
                    ?: senderProfile?.username?.takeIf { it.isNotBlank() }?.let { "@$it" }
                    ?: if (fa) "کاربر" else "Member"
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (isOwnMessage) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.Bottom
                ) {
                if (!isOwnMessage) {
                    val avatarUrl = senderProfile?.avatarUrl
                    Box(
                        Modifier.padding(end = 8.dp, bottom = 2.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(palette.card)
                            .then(
                                if (!avatarUrl.isNullOrBlank()) Modifier.clickable {
                                    selectedProfileAvatar = avatarUrl
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(avatarUrl)
                                    .addHeader("apikey", SupabaseConfig.PUBLISHABLE_KEY)
                                    .addHeader("Authorization", "Bearer $accessToken")
                                    .crossfade(true)
                                    .build(),
                                contentDescription = if (fa) "عکس پروفایل $senderLabel" else "$senderLabel profile picture",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                senderLabel.trim().firstOrNull()?.uppercase() ?: "N",
                                color = palette.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth(0.82f)
                        .background(
                            if (isOwnMessage) palette.accent.copy(alpha = 0.28f)
                            else palette.surface.copy(alpha = 0.74f),
                            RoundedCornerShape(16.dp)
                        )
                        .border(0.8.dp, palette.border.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                        .clickable {
                            selectedMessage = message
                            selectedMessageAction = "menu"
                            editDraft = message.body
                        }.padding(13.dp)
                ) {
                    if (!isOwnMessage) {
                        Text(
                            senderLabel,
                            color = palette.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    message.replyToMessageId?.let { replyId ->
                        rows.firstOrNull { it.id == replyId }?.let { replied ->
                            Column(
                                Modifier.fillMaxWidth().padding(bottom = 7.dp)
                                    .background(Color(0x33000000), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    if (replied.senderId == userId) (if (fa) "پاسخ به پیام خودت" else "Reply to your message")
                                    else (if (fa) "پاسخ به پیام" else "Reply to message"),
                                    color = palette.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    replied.body.ifBlank { replied.attachmentName ?: if (fa) "پیوست" else "Attachment" },
                                    color = Color.White, fontSize = 10.sp, maxLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    val poll = remember(message.id, message.body) {
                        MessagingRepository.parsePollBody(message.body)
                    }
                    if (poll != null) {
                        val summary = pollVotes[message.id] ?: PollVoteSummary(emptyMap(), null)
                        var showPollStatus by remember(message.id) { mutableStateOf(false) }
                        val totalVotes = summary.counts.values.sum()
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 5.dp)
                                .background(Color(0x22000000), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(if (fa) "نظرسنجی" else "Poll",
                                color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(poll.question, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            poll.options.forEachIndexed { optionIndex, option ->
                                val count = summary.counts[optionIndex] ?: 0
                                val selected = summary.myOption == optionIndex
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                pollBusy = true
                                                val result = withContext(Dispatchers.IO) {
                                                    MessagingRepository.voteOnPoll(
                                                        accessToken, entry.type, message.id, userId, optionIndex
                                                    )
                                                }
                                                if (result.isSuccess) {
                                                    val refreshed = withContext(Dispatchers.IO) {
                                                        MessagingRepository.loadPollVotes(
                                                            accessToken, entry.type, listOf(message.id), userId
                                                        )
                                                    }
                                                    refreshed.value?.let { pollVotes = pollVotes + it }
                                                    status = ""
                                                } else status = result.error.orEmpty()
                                                pollBusy = false
                                            }
                                        },
                                        enabled = !pollBusy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(option, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                                        if (selected) Text("✓ ", color = palette.accent)
                                        Text(count.toString(), color = palette.muted)
                                    }
                                    if (totalVotes > 0) {
                                        LinearProgressIndicator(
                                            progress = { count.toFloat() / totalVotes.toFloat() },
                                            modifier = Modifier.fillMaxWidth().height(3.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                if (fa) "$totalVotes رأی" else "$totalVotes votes",
                                color = palette.muted, fontSize = 10.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showPollStatus = true }) {
                                    Text(if (fa) "مشاهده وضعیت" else "View status")
                                }
                                if (summary.myOption != null) {
                                    TextButton(
                                        enabled = !pollBusy,
                                        onClick = {
                                            scope.launch {
                                                pollBusy = true
                                                val removed = withContext(Dispatchers.IO) {
                                                    MessagingRepository.removePollVote(
                                                        accessToken, entry.type, message.id, userId
                                                    )
                                                }
                                                if (removed.isSuccess) {
                                                    val refreshed = withContext(Dispatchers.IO) {
                                                        MessagingRepository.loadPollVotes(
                                                            accessToken, entry.type, listOf(message.id), userId
                                                        )
                                                    }
                                                    refreshed.value?.let { pollVotes = pollVotes + it }
                                                    status = ""
                                                } else status = removed.error.orEmpty()
                                                pollBusy = false
                                            }
                                        }
                                    ) {
                                        Text(if (fa) "پس گرفتن رأی" else "Withdraw vote")
                                    }
                                }
                            }
                            if (showPollStatus) {
                                AlertDialog(
                                    onDismissRequest = { showPollStatus = false },
                                    title = { Text(if (fa) "وضعیت نظرسنجی" else "Poll status") },
                                    text = {
                                        Column(
                                            modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            poll.options.forEachIndexed { optionIndex, option ->
                                                Text(
                                                    "$option (${summary.counts[optionIndex] ?: 0})",
                                                    color = palette.accent,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                val voters = summary.voters[optionIndex].orEmpty()
                                                if (voters.isEmpty()) {
                                                    Text(if (fa) "هنوز رأیی ثبت نشده" else "No votes yet",
                                                        color = palette.muted, fontSize = 12.sp)
                                                } else {
                                                    voters.forEach { voter ->
                                                        Text(
                                                            if (voter.username.isBlank()) voter.displayName
                                                            else "${voter.displayName}  @${voter.username}",
                                                            color = Color.White, fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = { showPollStatus = false }) {
                                            Text(if (fa) "بستن" else "Close")
                                        }
                                    }
                                )
                            }
                        }
                    } else if (message.body.isNotBlank() && !message.body.startsWith("NIGHTHEX_STICKER:")) {
                        Text(message.body, color = Color.White, fontSize = 13.sp)
                    }
                    val attachmentPath = message.attachmentPath
                    if (!attachmentPath.isNullOrBlank()) {
                        val mime = message.attachmentMime.orEmpty()
                        if (mime.startsWith("image/")) {
                            var imageLoadState by remember(message.id, attachmentPath, accessToken) {
                                mutableIntStateOf(0)
                            }
                            var signedImageUrl by remember(message.id, attachmentPath, accessToken) {
                                mutableStateOf<String?>(null)
                            }
                            val imageSource = signedImageUrl
                                ?: MessagingRepository.authenticatedAttachmentUrl(attachmentPath)
                            val imageRequest = ImageRequest.Builder(context)
                                .data(imageSource)
                                .apply {
                                    if (signedImageUrl == null) {
                                        addHeader("apikey", SupabaseConfig.PUBLISHABLE_KEY)
                                        addHeader("Authorization", "Bearer $accessToken")
                                    }
                                }
                                .diskCachePolicy(CachePolicy.DISABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .crossfade(true)
                                .build()
                            Box(
                                Modifier.fillMaxWidth().padding(top = 8.dp)
                                    .heightIn(min = 72.dp, max = 300.dp)
                            ) {
                                AsyncImage(
                                    model = imageRequest,
                                    contentDescription = message.attachmentName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth(),
                                    onSuccess = { imageLoadState = 2 },
                                    onError = {
                                        if (imageLoadState == 0) {
                                            imageLoadState = 1
                                            scope.launch {
                                                val signed = withContext(Dispatchers.IO) {
                                                    MessagingRepository.createChatAttachmentSignedUrl(
                                                        accessToken, attachmentPath
                                                    )
                                                }
                                                if (signed.value != null) {
                                                    signedImageUrl = signed.value
                                                } else {
                                                    imageLoadState = 3
                                                }
                                            }
                                        } else {
                                            imageLoadState = 3
                                        }
                                    }
                                )
                                if (imageLoadState == 1 || imageLoadState == 0) {
                                    LinearProgressIndicator(
                                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                    )
                                } else if (imageLoadState == 3) {
                                    Column(
                                        Modifier.align(Alignment.Center)
                                            .background(palette.card, RoundedCornerShape(10.dp))
                                            .padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            if (fa) "نمایش عکس ناموفق بود" else "Image could not be loaded",
                                            color = palette.muted, fontSize = 11.sp
                                        )
                                        TextButton(onClick = {
                                            imageLoadState = 0
                                            signedImageUrl = null
                                        }) {
                                            Text(if (fa) "تلاش دوباره" else "Retry", color = palette.accent)
                                        }
                                    }
                                }
                                if (transferActive && transferMessageId == message.id && transferKind in setOf("download", "gallery")) {
                                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xCC050912)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                                        LinearProgressIndicator(progress = { transferProgress }, modifier = Modifier.fillMaxWidth().height(3.dp))
                                        Text("${(transferProgress * 100).toInt()}%", color = Color.White, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))
                                    }
                                }
                            }
                        } else if (mime.startsWith("video/")) {
                            val videoSourceKey = "$attachmentPath|$accessToken"
                            val videoUrl = MessagingRepository.authenticatedAttachmentUrl(attachmentPath)
                            val videoHeaders = mapOf(
                                "apikey" to SupabaseConfig.PUBLISHABLE_KEY,
                                "Authorization" to "Bearer $accessToken"
                            )
                            var videoAspectRatio by remember(videoSourceKey) { mutableStateOf(16f / 9f) }
                            Box(
                                Modifier.fillMaxWidth()
                                    .heightIn(max = 300.dp)
                                    .aspectRatio(videoAspectRatio, matchHeightConstraintsFirst = true)
                                    .padding(top = 8.dp)
                            ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { viewContext ->
                                    VideoView(viewContext).apply {
                                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                        val controller = MediaController(viewContext)
                                        controller.setAnchorView(this)
                                        setMediaController(controller)
                                        tag = videoSourceKey
                                        setVideoURI(Uri.parse(videoUrl), videoHeaders)
                                        setOnPreparedListener { player ->
                                            if (player.videoWidth > 0 && player.videoHeight > 0) {
                                                videoAspectRatio = player.videoWidth.toFloat() / player.videoHeight.toFloat()
                                            }
                                            player.start()
                                        }
                                    }
                                },
                                update = { videoView ->
                                    if (videoView.tag != videoSourceKey) {
                                        videoView.stopPlayback()
                                        videoView.tag = videoSourceKey
                                        videoView.setVideoURI(Uri.parse(videoUrl), videoHeaders)
                                        videoView.setOnPreparedListener { player ->
                                            if (player.videoWidth > 0 && player.videoHeight > 0) {
                                                videoAspectRatio = player.videoWidth.toFloat() / player.videoHeight.toFloat()
                                            }
                                            player.start()
                                        }
                                    }
                                }
                            )
                            if (transferActive && transferMessageId == message.id && transferKind == "download") {
                                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xCC050912)).padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    LinearProgressIndicator(progress = { transferProgress }, modifier = Modifier.fillMaxWidth().height(3.dp))
                                    Text("${(transferProgress * 100).toInt()}%", color = Color.White, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))
                                }
                            }
                            }
                        } else {
                            TextButton(onClick = {
                                scope.launch {
                                    val signed = withContext(Dispatchers.IO) {
                                        MessagingRepository.createChatAttachmentSignedUrl(accessToken, attachmentPath)
                                    }
                                    signed.value?.let { url ->
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(Uri.parse(url), mime.ifBlank { "*/*" })
                                            })
                                        }.onFailure { status = if (fa) "برنامه‌ای برای بازکردن این فایل پیدا نشد." else "No app can open this file." }
                                    } ?: run { status = signed.error.orEmpty() }
                                }
                            }) {
                                Text("↗  ${message.attachmentName ?: if (fa) "پیوست" else "Attachment"}",
                                    color = palette.accent, maxLines = 2)
                            }
                        }
                        if (mime.startsWith("image/") || mime.startsWith("video/")) {
                            TextButton(
                                enabled = !transferActive,
                                onClick = { saveAttachmentToGallery(message) }
                            ) {
                                Text(if (fa) "▣ ذخیره در گالری" else "▣ Save to gallery",
                                    color = palette.accent, fontSize = 11.sp)
                            }
                        }
                        TextButton(
                            enabled = !transferActive,
                            onClick = { downloadAttachment(message) }
                        ) {
                            Text(if (fa) "⬇ دانلود در پوشه Downloads" else "⬇ Download to Downloads",
                                color = palette.accent, fontSize = 11.sp)
                        }
                    }
                    val sentTime = formatMessageTime(message.createdAt)
                    if (sentTime.isNotBlank()) {
                        Text(
                            sentTime,
                            color = Color(0xFFB7C7DA),
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.End).padding(top = 6.dp)
                        )
                    }
                    val reactions = messageReactions[message.id].orEmpty()
                    if (reactions.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.End) {
                            reactions.forEach { reaction ->
                                Text(
                                    "${reaction.emoji} ${reaction.count}",
                                    color = if (reaction.reactedByMe) palette.accent else Color(0xFFD7DFEA),
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(start = 7.dp)
                                )
                            }
                        }
                    }
                }
                }
            }
        }
        if (status.isNotBlank() && rows.isNotEmpty()) {
            Text(
                if (fa) "اتصال موقتاً مشکل دارد؛ پیام‌های قبلی نگه داشته شده‌اند. تلاش دوباره خودکار انجام می‌شود."
                else "Connection issue. Existing messages are kept; retrying automatically.",
                color = Color(0xFFFFB36B), fontSize = 10.sp
            )
        }
        if (replyTarget != null) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    .background(palette.surface, RoundedCornerShape(9.dp)).padding(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (fa) "پاسخ به پیام" else "Replying to message",
                        color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        replyTarget!!.body.ifBlank { replyTarget!!.attachmentName ?: if (fa) "پیوست" else "Attachment" },
                        color = Color.White, fontSize = 11.sp, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = { replyTarget = null }) {
                    Text(if (fa) "لغو" else "Cancel", color = palette.muted, fontSize = 10.sp)
                }
            }
        }
        if (selectedAttachment != null) {
            Text(if (fa) "پیوست انتخاب شده؛ با ارسال بارگذاری می‌شود." else "Attachment selected; it will upload when sent.",
                color = palette.accent, fontSize = 11.sp)
        }
        if (attachmentBusy && transferKind == "upload") {
            LinearProgressIndicator(progress = { transferProgress }, modifier = Modifier.fillMaxWidth().height(3.dp))
            Text("${(transferProgress * 100).toInt()}%", color = palette.muted, fontSize = 9.sp, modifier = Modifier.align(Alignment.End))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                enabled = !attachmentBusy,
                onClick = { showAttachmentMenu = true }
            ) {
                Text("＋", color = palette.accent, fontSize = 23.sp)
            }
            TextButton(
                enabled = !attachmentBusy,
                onClick = { showPollComposer = true }
            ) {
                Text("▤", color = palette.accent, fontSize = 21.sp)
            }
            OutlinedTextField(value = draft, onValueChange = { draft = it.take(4000) },
                modifier = Modifier.weight(1f), singleLine = true,
                placeholder = { Text(if (fa) "پیام بنویس..." else "Write a message...") })
            Spacer(Modifier.width(7.dp))
            Button(enabled = !attachmentBusy, onClick = {
                val text = draft.trim()
                val uri = selectedAttachment
                if (text.isNotEmpty() || uri != null) scope.launch {
                    attachmentBusy = true
                    try {
                    val details = if (uri != null) withContext(Dispatchers.IO) {
                        runCatching {
                            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME),
                                null, null, null)?.use { cursor ->
                                if (cursor.moveToFirst()) cursor.getString(0) else "attachment.bin"
                            } ?: "attachment.bin"
                            val length = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                            Triple(mime, name, length)
                        }
                    } else null
                    transferActive = uri != null
                    transferKind = "upload"
                    transferProgress = 0f
                    var attachmentMime = details?.getOrNull()?.first
                    var attachmentName = details?.getOrNull()?.second
                    val uploaded = if (uri != null && details?.isSuccess == true) withContext(Dispatchers.IO) {
                        val (originalMime, originalName, originalLength) = details.getOrThrow()
                        val prepared = MediaUploadOptimizer.prepare(
                            context, uri, originalMime, originalName, originalLength
                        )
                        val uploadMime = prepared.mimeType
                        val uploadName = prepared.fileName
                        val uploadLength = prepared.length
                        attachmentMime = uploadMime
                        attachmentName = uploadName
                        if (!ChatAttachmentPolicy.isWithinLimit(uploadLength)) {
                            prepared.file?.delete()
                            error(if (fa) "حجم فایل نباید بیشتر از ۵۰ مگابایت باشد." else "Attachments cannot exceed 50 MB.")
                        }
                        val input = prepared.file?.inputStream()
                            ?: context.contentResolver.openInputStream(uri)
                            ?: error("فایل قابل خواندن نیست.")
                        try {
                            MessagingRepository.uploadChatAttachment(
                                accessToken, userId, input, uploadLength, uploadMime, uploadName
                            ) { sentBytes, totalBytes ->
                                if (totalBytes > 0L) {
                                    val progress = (sentBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                                    scope.launch { transferProgress = progress }
                                }
                            }
                        } finally {
                            prepared.file?.delete()
                        }
                    } else null
                    transferActive = false
                    transferKind = ""
                    val sent = if (uri != null && uploaded?.isSuccess != true) {
                        RepositoryResult<Boolean>(error = uploaded?.error ?: details?.exceptionOrNull()?.message ?: "Upload failed.")
                    } else withContext(Dispatchers.IO) {
                        val path = uploaded?.value
                        val mime = attachmentMime
                        val name = attachmentName
                        when (entry.type) {
                            "main" -> MessagingRepository.sendMainChannelPost(accessToken, userId, text, path, mime, name, replyTarget?.id)
                            "channel" -> MessagingRepository.sendChannelPost(accessToken, entry.id, userId, text, path, mime, name, replyTarget?.id)
                            else -> MessagingRepository.sendConversationMessage(accessToken, entry.id, userId, text, path, mime, name, replyTarget?.id)
                        }
                    }
                    if (!sent.isSuccess && uploaded?.value != null) {
                        withContext(Dispatchers.IO) {
                            MessagingRepository.deleteChatAttachment(accessToken, userId, uploaded.value!!)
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
                        draft = ""; selectedAttachment = null; replyTarget = null; status = ""
                    } else status = sent.error.orEmpty()
                    } catch (e: Exception) {
                        status = e.message ?: if (fa) "ارسال پیوست ناموفق بود." else "Attachment send failed."
                    } finally {
                        if (transferKind == "upload") {
                            transferActive = false
                            transferKind = ""
                        }
                        attachmentBusy = false
                    }
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)) {
                Text(if (attachmentBusy) "…" else if (fa) "ارسال" else "Send")
            }
        }
    }
    if (showPollComposer) {
        val validOptions = pollOptionDrafts.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        AlertDialog(
            onDismissRequest = { if (!pollBusy) showPollComposer = false },
            title = { Text(if (fa) "نظرسنجی جدید" else "New poll", color = Color.White) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pollQuestionDraft,
                        onValueChange = { pollQuestionDraft = it.take(180) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (fa) "سؤال نظرسنجی" else "Poll question") },
                        singleLine = false
                    )
                    pollOptionDrafts.forEachIndexed { index, option ->
                        OutlinedTextField(
                            value = option,
                            onValueChange = { value ->
                                pollOptionDrafts = pollOptionDrafts.toMutableList().also {
                                    it[index] = value.take(80)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (fa) "گزینه ${index + 1}" else "Option ${index + 1}") },
                            singleLine = true
                        )
                    }
                    Text(
                        if (fa) "حداقل دو گزینه لازم است. هر نفر یک رأی دارد و می‌تواند رأی خود را تغییر دهد."
                        else "At least two options. Each person has one vote and can change it.",
                        color = palette.muted, fontSize = 10.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !pollBusy && pollQuestionDraft.isNotBlank() && validOptions.size >= 2,
                    onClick = {
                        val body = MessagingRepository.createPollBody(pollQuestionDraft, validOptions)
                        scope.launch {
                            pollBusy = true
                            val sent = withContext(Dispatchers.IO) {
                                when (entry.type) {
                                    "main" -> MessagingRepository.sendMainChannelPost(
                                        accessToken, userId, body, replyToMessageId = replyTarget?.id
                                    )
                                    "channel" -> MessagingRepository.sendChannelPost(
                                        accessToken, entry.id, userId, body, replyToMessageId = replyTarget?.id
                                    )
                                    else -> MessagingRepository.sendConversationMessage(
                                        accessToken, entry.id, userId, body, replyToMessageId = replyTarget?.id
                                    )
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
                                pollQuestionDraft = ""
                                pollOptionDrafts = listOf("", "", "", "")
                                replyTarget = null
                                showPollComposer = false
                                status = ""
                            } else status = sent.error.orEmpty()
                            pollBusy = false
                        }
                    }
                ) { Text(if (pollBusy) "…" else if (fa) "ساخت نظرسنجی" else "Create poll") }
            },
            dismissButton = {
                TextButton(enabled = !pollBusy, onClick = { showPollComposer = false }) {
                    Text(if (fa) "انصراف" else "Cancel", color = palette.muted)
                }
            },
            containerColor = palette.surface
        )
    }
    if (showAttachmentMenu) {
        AlertDialog(
            onDismissRequest = { showAttachmentMenu = false },
            title = { Text(if (fa) "افزودن پیوست" else "Add attachment", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showAttachmentMenu = false
                            showCameraOptions = true
                        }
                    ) {
                        Text(if (fa) "📷  دوربین؛ گرفتن عکس یا فیلم" else "📷  Camera; take a photo or video",
                            color = palette.accent)
                    }
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showAttachmentMenu = false
                            galleryPicker.launch(
                                androidx.activity.result.PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                )
                            )
                        }
                    ) {
                        Text(if (fa) "🖼  انتخاب از گالری" else "🖼  Choose from gallery",
                            color = palette.accent)
                    }
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showAttachmentMenu = false
                            attachmentPicker.launch(arrayOf("*/*"))
                        }
                    ) {
                        Text(if (fa) "📁  فایل‌های گوشی" else "📁  Browse phone files",
                            color = palette.accent)
                    }
                }
            },
            confirmButton = {},
            containerColor = palette.surface
        )
    }
    if (showCameraOptions) {
        AlertDialog(
            onDismissRequest = { showCameraOptions = false },
            title = { Text(if (fa) "دوربین" else "Camera", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showCameraOptions = false
                            runCatching { photoCapture.launch(prepareCameraCapture("jpg")) }
                                .onFailure { status = if (fa) "بازکردن دوربین ممکن نشد." else "Could not open camera." }
                        }
                    ) { Text(if (fa) "📸  گرفتن عکس" else "📸  Take photo", color = palette.accent) }
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showCameraOptions = false
                            runCatching { videoCapture.launch(prepareCameraCapture("mp4")) }
                                .onFailure { status = if (fa) "بازکردن دوربین ممکن نشد." else "Could not open camera." }
                        }
                    ) { Text(if (fa) "🎥  ضبط ویدئو" else "🎥  Record video", color = palette.accent) }
                }
            },
            confirmButton = {},
            containerColor = palette.surface
        )
    }
    selectedProfileAvatar?.let { avatarUrl ->
        Dialog(onDismissRequest = { selectedProfileAvatar = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
                shape = RoundedCornerShape(22.dp),
                color = palette.surface
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(avatarUrl)
                            .addHeader("apikey", SupabaseConfig.PUBLISHABLE_KEY)
                            .addHeader("Authorization", "Bearer $accessToken")
                            .crossfade(true)
                            .build(),
                        contentDescription = if (fa) "تصویر پروفایل" else "Profile picture",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 440.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Fit
                    )
                    TextButton(onClick = { selectedProfileAvatar = null }) {
                        Text(if (fa) "بستن" else "Close", color = palette.accent)
                    }
                }
            }
        }
    }
    val clipboardManager = LocalClipboardManager.current
    selectedMessage?.let { message ->
        val canEdit = message.senderId == userId && MessagingRepository.parsePollBody(message.body) == null
        val canDelete = canEdit || (isAdmin && message.senderId != userId)
        AlertDialog(
            modifier = Modifier.widthIn(max = 280.dp),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 0.dp,
            onDismissRequest = { if (!actionLoading) selectedMessage = null },
            title = null,
            containerColor = Color.Transparent,
            text = {
                if (selectedMessageAction == "react") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("👍", "❤️", "😂", "😮", "😢", "🔥", "👏", "🎉").chunked(4).forEach { group ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                group.forEach { emoji ->
                                    TextButton(
                                        enabled = !actionLoading,
                                        onClick = {
                                            actionLoading = true
                                            scope.launch {
                                                val changed = withContext(Dispatchers.IO) {
                                                    MessagingRepository.toggleMessageReaction(accessToken, entry.type, message.id, userId, emoji)
                                                }
                                                if (changed.isSuccess) {
                                                    val refreshed = withContext(Dispatchers.IO) {
                                                        MessagingRepository.loadMessageReactions(accessToken, entry.type, rows.map { it.id }, userId)
                                                    }
                                                    refreshed.value?.let { messageReactions = it }
                                                    selectedMessage = null
                                                    status = ""
                                                } else status = changed.error.orEmpty()
                                                actionLoading = false
                                            }
                                        }
                                    ) { Text(emoji, fontSize = 21.sp) }
                                }
                            }
                        }
                    }
                } else if (selectedMessageAction == "edit") {
                    OutlinedTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it.take(4000) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (fa) "متن پیام" else "Message text") }
                    )
                } else if (selectedMessageAction == "report") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (fa) "متن پیام و مشخصات فرستنده همراه با دلیل گزارش برای مدیر ارسال می‌شود."
                            else "The message, sender details, and your reason will be sent to the admin.",
                            color = palette.muted, fontSize = 11.sp
                        )
                        OutlinedTextField(
                            value = reportReason,
                            onValueChange = { reportReason = it.take(500) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (fa) "دلیل گزارش (اجباری)" else "Report reason (required)") },
                            minLines = 3,
                            maxLines = 5
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Row(
                            Modifier.fillMaxWidth()
                                .offset(y = (-10).dp)
                                .background(Color(0xD92A2930), RoundedCornerShape(24.dp))
                                .border(1.dp, palette.accent.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("❤️", "👍", "👎", "🔥", "🥰", "👏", "😁").forEach { emoji ->
                                Text(
                                    emoji,
                                    modifier = Modifier.clickable(enabled = !actionLoading) {
                                        actionLoading = true
                                        scope.launch {
                                            val changed = withContext(Dispatchers.IO) {
                                                MessagingRepository.toggleMessageReaction(accessToken, entry.type, message.id, userId, emoji)
                                            }
                                            if (changed.isSuccess) {
                                                val refreshed = withContext(Dispatchers.IO) {
                                                    MessagingRepository.loadMessageReactions(accessToken, entry.type, rows.map { it.id }, userId)
                                                }
                                                refreshed.value?.let { messageReactions = it }
                                                selectedMessage = null
                                                status = ""
                                            } else status = changed.error.orEmpty()
                                            actionLoading = false
                                        }
                                    }.padding(horizontal = 1.dp),
                                    fontSize = 19.sp
                                )
                            }
                        }
                        HorizontalDivider(color = palette.border.copy(alpha = 0.6f))
                        TextButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(message.body))
                                selectedMessage = null
                                status = if (fa) "متن پیام کپی شد." else "Message copied."
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("▢   " + (if (fa) "کپی" else "Copy"), color = Color.White, fontSize = 13.sp) }
                        TextButton(
                            enabled = !actionLoading,
                            onClick = {
                                actionLoading = true
                                scope.launch {
                                    val saved = onSaveMessage(message)
                                    if (saved) {
                                        selectedMessage = null
                                        status = if (fa) "پیام در پیام‌های ذخیره‌شده قرار گرفت." else "Message saved to Saved Messages."
                                    } else {
                                        status = if (fa) "ذخیره پیام انجام نشد؛ فضای دستگاه را بررسی کن." else "Could not save the message. Check device storage."
                                    }
                                    actionLoading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("⇥   " + (if (fa) "ذخیره در پیام‌های ذخیره‌شده" else "Save to Saved Messages"), color = palette.accent, fontSize = 13.sp) }
                        if (canDelete) {
                            TextButton(
                                enabled = !actionLoading,
                                onClick = {
                                    actionLoading = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            MessagingRepository.deleteMessage(accessToken, entry.type, message.id, userId)
                                        }
                                        if (result.isSuccess) {
                                            rows.removeAll { it.id == message.id }
                                            selectedMessage = null
                                            status = ""
                                        } else status = result.error.orEmpty()
                                        actionLoading = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("⌫   " + (if (fa) "حذف پیام" else "Delete message"), color = Color(0xFFFF7777), fontSize = 13.sp) }
                        }
                        if (!canEdit) {
                            TextButton(
                                onClick = { reportReason = ""; selectedMessageAction = "report" },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (fa) "گزارش پیام" else "Report message", color = Color(0xFFFF7777)) }
                        }
                        if (canEdit) {
                            TextButton(
                                onClick = { selectedMessageAction = "edit"; editDraft = message.body },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (fa) "ویرایش پیام" else "Edit message", color = Color.White) }
                        }
                        TextButton(
                            onClick = {
                                replyTarget = message
                                selectedMessage = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (fa) "پاسخ به پیام" else "Reply to message", color = Color.White) }
                        TextButton(
                            onClick = { selectedMessageAction = "react" },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (fa) "واکنش با ایموجی" else "React with emoji", color = Color.White) }
                    }
                }
            },
            confirmButton = {
                if (selectedMessageAction == "report") {
                    TextButton(
                        enabled = !actionLoading && reportReason.trim().length >= 3,
                        onClick = {
                            actionLoading = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    if (entry.type == "main" || entry.type == "channel") {
                                        MessagingRepository.reportChannelPost(accessToken, message.id, reportReason)
                                    } else {
                                        MessagingRepository.reportDirectMessage(accessToken, entry.id, message.id, reportReason)
                                    }
                                }
                                if (result.isSuccess) {
                                    selectedMessage = null
                                    selectedMessageAction = "menu"
                                    reportReason = ""
                                    status = if (fa) "گزارش برای مدیر ارسال شد." else "Report sent to the administrator."
                                } else status = result.error.orEmpty()
                                actionLoading = false
                            }
                        }
                    ) { Text(if (actionLoading) "…" else if (fa) "ارسال گزارش" else "Submit report", color = Color(0xFFFF7777)) }
                } else if (selectedMessageAction == "edit") {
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
                                    selectedMessageAction = "menu"
                                    status = ""
                                } else status = result.error.orEmpty()
                                actionLoading = false
                            }
                        }
                    ) { Text(if (actionLoading) "…" else if (fa) "ذخیره" else "Save") }
                }
            },
            dismissButton = {
                if (selectedMessageAction == "edit" || selectedMessageAction == "report") {
                    TextButton(onClick = { selectedMessageAction = "menu"; reportReason = "" }, enabled = !actionLoading) {
                        Text(if (fa) "بازگشت" else "Back")
                    }
                }
            }
        )
    }
    if (channelManageDialog) {
        AlertDialog(
            onDismissRequest = { if (!channelManageLoading) channelManageDialog = false },
            title = { Text(if (fa) "مدیریت کانال" else "Channel management", color = palette.accent) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(if (fa) "افزودن اعضا" else "Add members", color = Color.White, fontWeight = FontWeight.SemiBold)
                    channelInviteCandidates.forEach { person ->
                        Row(Modifier.fillMaxWidth().clickable {
                            channelSelectedInviteIds = if (person.userId in channelSelectedInviteIds) channelSelectedInviteIds - person.userId else channelSelectedInviteIds + person.userId
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = person.userId in channelSelectedInviteIds, onCheckedChange = { checked ->
                                channelSelectedInviteIds = if (checked) channelSelectedInviteIds + person.userId else channelSelectedInviteIds - person.userId
                            })
                            Text(person.displayName.ifBlank { if (fa) "کاربر NIGHTHEX" else "NIGHTHEX member" }, color = Color.White, fontSize = 12.sp)
                        }
                    }
                    Button(enabled = !channelManageLoading && channelSelectedInviteIds.isNotEmpty(), onClick = {
                        scope.launch {
                            channelManageLoading = true
                            val chosen = channelInviteCandidates.filter { it.userId in channelSelectedInviteIds }
                            var count = 0
                            chosen.forEach { person ->
                                val result = withContext(Dispatchers.IO) {
                                    MessagingRepository.inviteToChannel(accessToken, entry.id, person.username)
                                }
                                if (result.isSuccess) count++
                            }
                            channelManageStatus = if (fa) count.toString() + " عضو اضافه شد." else count.toString() + " members added."
                            channelSelectedInviteIds = emptySet()
                            channelInviteCandidates = withContext(Dispatchers.IO) {
                                MessagingRepository.loadChannelInviteCandidates(accessToken, entry.id)
                            }.value.orEmpty()
                            channelOwnerMembers = withContext(Dispatchers.IO) {
                                MessagingRepository.loadOwnedChannelMembers(accessToken, entry.id)
                            }.value.orEmpty()
                            channelManageLoading = false
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (fa) "افزودن انتخاب‌شده‌ها" else "Add selected")
                    }
                    Divider(color = palette.border)
                    Text(if (fa) "اعضای کانال" else "Channel members", color = Color.White, fontWeight = FontWeight.SemiBold)
                    channelOwnerMembers.forEach { member ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(member.displayName.ifBlank { if (fa) "کاربر NIGHTHEX" else "NIGHTHEX member" }, color = Color.White, fontSize = 12.sp)
                                if (member.isSuspended) Text(if (fa) "تعلیق فعال" else "Suspended", color = Color(0xFFFF9999), fontSize = 9.sp)
                            }
                            TextButton(enabled = !channelManageLoading, onClick = {
                                scope.launch {
                                    channelManageLoading = true
                                    if (member.isSuspended) {
                                        val restored = withContext(Dispatchers.IO) {
                                            MessagingRepository.ownerUnsuspendChannelMember(accessToken, entry.id, member.userId)
                                        }
                                        channelManageStatus = restored.error.orEmpty().ifBlank { if (fa) "تعلیق لغو شد." else "Suspension lifted." }
                                    } else channelSuspendTarget = member
                                    channelOwnerMembers = withContext(Dispatchers.IO) {
                                        MessagingRepository.loadOwnedChannelMembers(accessToken, entry.id)
                                    }.value.orEmpty()
                                    channelManageLoading = false
                                }
                            }) {
                                Text(if (member.isSuspended) { if (fa) "لغو تعلیق" else "Unsuspend" } else { if (fa) "تعلیق" else "Suspend" },
                                    color = Color(0xFFFFA0A0), fontSize = 10.sp)
                            }
                            TextButton(enabled = !channelManageLoading, onClick = {
                                scope.launch {
                                    channelManageLoading = true
                                    val removed = withContext(Dispatchers.IO) {
                                        MessagingRepository.ownerRemoveChannelMember(accessToken, entry.id, member.userId)
                                    }
                                    channelManageStatus = removed.error.orEmpty().ifBlank { if (fa) "عضو اخراج شد." else "Member removed." }
                                    channelOwnerMembers = withContext(Dispatchers.IO) {
                                        MessagingRepository.loadOwnedChannelMembers(accessToken, entry.id)
                                    }.value.orEmpty()
                                    channelManageLoading = false
                                }
                            }) { Text(if (fa) "اخراج" else "Remove", color = Color(0xFFFF7777), fontSize = 10.sp) }
                        }
                    }
                    OutlinedButton(onClick = { channelDeleteConfirm = true }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF7777))) {
                        Text(if (fa) "حذف کانال" else "Delete channel")
                    }
                    if (channelManageStatus.isNotBlank()) Text(channelManageStatus, color = palette.muted, fontSize = 10.sp)
                    if (channelManageLoading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.accent)
                }
            },
            confirmButton = { TextButton(onClick = { channelManageDialog = false }, enabled = !channelManageLoading) { Text(if (fa) "بستن" else "Close") } },
            containerColor = palette.surface
        )
    }
    if (channelDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { channelDeleteConfirm = false },
            title = { Text(if (fa) "حذف کانال؟" else "Delete channel?") },
            text = { Text(if (fa) "پیام‌ها و عضویت‌های این کانال نیز حذف می‌شوند و این کار قابل بازگشت نیست." else "This permanently deletes this channel, its messages and memberships.") },
            confirmButton = { TextButton(onClick = {
                scope.launch {
                    channelManageLoading = true
                    val result = withContext(Dispatchers.IO) { MessagingRepository.deleteOwnedChannel(accessToken, entry.id) }
                    channelManageStatus = result.error.orEmpty().ifBlank { if (fa) "کانال حذف شد." else "Channel deleted." }
                    channelManageLoading = false
                    channelDeleteConfirm = false
                    if (result.isSuccess) onBack()
                }
            }, enabled = !channelManageLoading) { Text(if (fa) "حذف نهایی" else "Delete", color = Color(0xFFFF7777)) } },
            dismissButton = { TextButton(onClick = { channelDeleteConfirm = false }) { Text(if (fa) "انصراف" else "Cancel") } },
            containerColor = palette.surface
        )
    }
    if (channelSuspendTarget != null) {
        AlertDialog(
            onDismissRequest = { channelSuspendTarget = null },
            title = { Text(if (fa) "تعلیق عضو" else "Suspend member") },
            text = {
                Column {
                    Text(channelSuspendTarget?.displayName.orEmpty(), color = palette.muted)
                    listOf(1, 6, 24, 72, 168).forEach { hours ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = channelSuspendHours == hours, onClick = { channelSuspendHours = hours })
                            Text(when (hours) { 1 -> if (fa) "۱ ساعت" else "1 hour"; 6 -> if (fa) "۶ ساعت" else "6 hours"; 24 -> if (fa) "۲۴ ساعت" else "24 hours"; 72 -> if (fa) "۳ روز" else "3 days"; else -> if (fa) "۷ روز" else "7 days" }, color = Color.White, fontSize = 12.sp)
                        }
                    }
                    OutlinedTextField(value = channelSuspendReason, onValueChange = { channelSuspendReason = it.take(500) }, label = { Text(if (fa) "دلیل" else "Reason") })
                }
            },
            confirmButton = { TextButton(enabled = channelSuspendReason.trim().length >= 3, onClick = {
                val target = channelSuspendTarget ?: return@TextButton
                scope.launch {
                    channelManageLoading = true
                    val result = withContext(Dispatchers.IO) {
                        MessagingRepository.ownerSuspendChannelMember(accessToken, entry.id, target.userId, channelSuspendHours, channelSuspendReason)
                    }
                    channelManageStatus = result.error.orEmpty().ifBlank { if (fa) "عضو تعلیق شد." else "Member suspended." }
                    channelOwnerMembers = withContext(Dispatchers.IO) {
                        MessagingRepository.loadOwnedChannelMembers(accessToken, entry.id)
                    }.value.orEmpty()
                    channelManageLoading = false
                    channelSuspendTarget = null
                }
            }) { Text(if (fa) "تأیید" else "Confirm") } },
            dismissButton = { TextButton(onClick = { channelSuspendTarget = null }) { Text(if (fa) "انصراف" else "Cancel") } },
            containerColor = palette.surface
        )
    }
    if (groupManageDialog) {
        AlertDialog(
            onDismissRequest = { if (!groupManageLoading) groupManageDialog = false },
            title = {
                Text(if (fa) "مدیریت اعضای گروه" else "Manage group members",
                    color = palette.accent, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (fa) "فقط سازنده گروه می‌تواند اعضا را اضافه یا حذف کند."
                        else "Only the group creator can add or remove members.",
                        color = palette.muted, fontSize = 10.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = groupMemberUsername,
                            onValueChange = { groupMemberUsername = it.filter { ch ->
                                ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_'
                            }.take(24).lowercase() },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text(if (fa) "شناسه عضو جدید" else "New member username") },
                            enabled = !groupManageLoading
                        )
                        Spacer(Modifier.width(6.dp))
                        TextButton(
                            enabled = !groupManageLoading && groupMemberUsername.length in 3..24,
                            onClick = {
                                scope.launch {
                                    groupManageLoading = true
                                    val added = withContext(Dispatchers.IO) {
                                        MessagingRepository.addConversationMember(
                                            accessToken, entry.id, groupMemberUsername
                                        )
                                    }
                                    if (added.isSuccess) {
                                        groupMemberUsername = ""
                                        val refreshed = withContext(Dispatchers.IO) {
                                            MessagingRepository.loadConversationMembers(accessToken, entry.id)
                                        }
                                        groupMembers = refreshed.value.orEmpty()
                                        groupManageStatus = if (fa) "عضو به گروه اضافه شد." else "Member added to group."
                                    } else {
                                        groupManageStatus = added.error.orEmpty()
                                    }
                                    groupManageLoading = false
                                }
                            }
                        ) { Text(if (groupManageLoading) "…" else if (fa) "افزودن" else "Add") }
                    }
                    Divider(color = palette.border)
                    groupMembers.forEach { member ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(member.displayName.ifBlank { member.username },
                                    color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("@${member.username} · ${member.role}",
                                    color = palette.muted, fontSize = 10.sp)
                            }
                            if (member.role != "owner") {
                                TextButton(
                                    enabled = !groupManageLoading,
                                    onClick = {
                                        scope.launch {
                                            groupManageLoading = true
                                            val removed = withContext(Dispatchers.IO) {
                                                MessagingRepository.removeConversationMember(
                                                    accessToken, entry.id, member.userId
                                                )
                                            }
                                            if (removed.isSuccess) {
                                                groupMembers = groupMembers.filterNot { it.userId == member.userId }
                                                groupManageStatus = if (fa) "عضو از گروه حذف شد." else "Member removed from group."
                                            } else {
                                                groupManageStatus = removed.error.orEmpty()
                                            }
                                            groupManageLoading = false
                                        }
                                    }
                                ) { Text(if (fa) "حذف" else "Remove", color = Color(0xFFFF7777), fontSize = 10.sp) }
                            }
                        }
                    }
                    if (groupManageStatus.isNotBlank()) {
                        Text(groupManageStatus, color = palette.muted, fontSize = 10.sp)
                    }
                    if (groupManageLoading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = palette.accent)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { groupManageDialog = false }, enabled = !groupManageLoading) {
                    Text(if (fa) "بستن" else "Close")
                }
            },
            containerColor = palette.surface
        )
    }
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
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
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
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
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
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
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
    var channelsLoading by remember { mutableStateOf(true) }
    var channelsError by remember { mutableStateOf("") }
    var channelsRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(accessToken, channelsRetry) {
        channelsLoading = joinedChannels.isEmpty()
        val result = withContext(Dispatchers.IO) { MessagingRepository.loadInbox(accessToken) }
        result.value?.filter { it.type == "channel" && !it.title.equals("NIGHTHEX", ignoreCase = true) }?.let {
            joinedChannels.clear()
            joinedChannels.addAll(it)
        }
        channelsError = result.error.orEmpty()
        channelsLoading = false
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
            if (channelsLoading && joinedChannels.isEmpty()) {
                item { LoadingStatePanel(fa, palette, if (fa) "در حال دریافت کانال‌ها…" else "Loading channels…") }
            } else if (channelsError.isNotBlank() && joinedChannels.isEmpty()) {
                item {
                    ErrorStatePanel(
                        fa = fa, palette = palette,
                        message = if (fa) "کانال‌ها دریافت نشدند. اتصال اینترنت را بررسی کن." else "Channels could not be loaded. Check your connection.",
                        onRetry = { channelsRetry++ }
                    )
                }
            } else if (joinedChannels.isEmpty()) {
                item {
                    EmptyStatePanel(
                        fa = fa, palette = palette,
                        title = if (fa) "کانال دیگری نداری" else "No other channels",
                        subtitle = if (fa) "کانال اصلی NIGHTHEX همیشه در دسترس است." else "The main NIGHTHEX channel is always available."
                    )
                }
            }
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
    appLockEnabled: Boolean,
    onAppLockChange: (Boolean) -> Unit,
    onAppLockPasswordSet: (String) -> Unit,
    onThemeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onSignOut: () -> Unit,
    accessToken: String,
    userId: String,
    isAdmin: Boolean,
    deviceId: String
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var createdChannelId by remember { mutableStateOf("") }
    var themeExpanded by remember { mutableStateOf(false) }
    var appIconExpanded by remember { mutableStateOf(false) }
    var selectedAppIcon by remember {
        mutableStateOf(context.getSharedPreferences("nighthex", 0).getString("app_icon", "royal") ?: "royal")
    }
    var channelExpanded by remember { mutableStateOf(false) }
    var inviteExpanded by remember { mutableStateOf(false) }
    var channelName by remember { mutableStateOf("") }
    var channelDescription by remember { mutableStateOf("") }
    var inviteAddress by remember { mutableStateOf("") }
    var inviteCandidates by remember { mutableStateOf<List<MemberDirectoryItem>>(emptyList()) }
    var selectedInviteIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var inviteCandidatesLoading by remember { mutableStateOf(false) }
    var ownerChannelMembers by remember { mutableStateOf<List<AdminChannelMember>>(emptyList()) }
    var ownerChannelLoading by remember { mutableStateOf(false) }
    var ownerChannelStatus by remember { mutableStateOf("") }
    var selectedOwnerMember by remember { mutableStateOf<AdminChannelMember?>(null) }
    var ownerSuspendHours by remember { mutableIntStateOf(24) }
    var ownerSuspendReason by remember { mutableStateOf("Channel moderation") }
    var deleteChannelConfirm by remember { mutableStateOf(false) }
    var draftStatus by remember { mutableStateOf("") }
    var channelSaving by remember { mutableStateOf(false) }
    var inviteSaving by remember { mutableStateOf(false) }
    var privacyExpanded by remember { mutableStateOf(false) }
    var lockDialogOpen by remember { mutableStateOf(false) }
    var lockPassword by remember { mutableStateOf("") }
    var lockPasswordConfirm by remember { mutableStateOf("") }
    var lockSetupError by remember { mutableStateOf("") }
    var cloudExpanded by remember { mutableStateOf(false) }
    var cloudLoading by remember { mutableStateOf(false) }
    var cloudStatus by remember { mutableStateOf("") }
    var cloudFiles by remember { mutableStateOf<List<CloudFile>>(emptyList()) }
    var cloudQuota by remember { mutableStateOf<CloudQuota?>(null) }
    var profileLoading by remember { mutableStateOf(true) }
    var profileSaving by remember { mutableStateOf(false) }
    var profileStatus by remember { mutableStateOf("") }
    var profileExpanded by remember { mutableStateOf(false) }
    var profileBio by remember { mutableStateOf("") }
    var profileAvatarUrl by remember { mutableStateOf("") }
    var profileAvatarPreviewOpen by remember { mutableStateOf(false) }
    var avatarUploading by remember { mutableStateOf(false) }
    var accountActivity by remember { mutableStateOf<AccountActivity?>(null) }
    var accountActivityError by remember { mutableStateOf("") }
    var accountActivityExpanded by remember { mutableStateOf(false) }
    var selectedAdminMember by remember { mutableStateOf<AdminMember?>(null) }
    var selectedAdminDetail by remember { mutableStateOf<AdminMemberDetail?>(null) }
    var selectedAdminChannels by remember { mutableStateOf<List<AdminMemberChannel>>(emptyList()) }
    var adminDetailLoading by remember { mutableStateOf(false) }
    var moderationUsername by remember { mutableStateOf("") }
    var moderationReason by remember { mutableStateOf("") }
    var moderationStatus by remember { mutableStateOf("") }
    var moderationLoading by remember { mutableStateOf(false) }
    var managementExpanded by remember { mutableStateOf(false) }
    var adminMembers by remember { mutableStateOf<List<AdminMember>>(emptyList()) }
    var adminMembersLoading by remember { mutableStateOf(false) }
    var adminMemberSearch by remember { mutableStateOf("") }
    var reportsExpanded by remember { mutableStateOf(false) }
    var messageReports by remember { mutableStateOf<List<MessageReport>>(emptyList()) }
    var reportsLoading by remember { mutableStateOf(false) }
    var selectedReportForSuspension by remember { mutableStateOf<MessageReport?>(null) }
    var suspensionReason by remember { mutableStateOf("") }
    var activeChannelSuspensions by remember { mutableStateOf<List<ChannelSuspension>>(emptyList()) }
    var suspensionHours by remember { mutableIntStateOf(24) }
    var profileUsername by remember { mutableStateOf("") }
    var profileDisplayName by remember { mutableStateOf("") }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !avatarUploading) {
            scope.launch {
                avatarUploading = true
                profileStatus = if (fa) "در حال بارگذاری تصویر پروفایل..." else "Uploading profile picture..."
                val result = withContext(Dispatchers.IO) {
                    AvatarStorageRepository.uploadAvatar(context, uri, accessToken, userId)
                }
                if (result.isSuccess) {
                    profileAvatarUrl = result.value.orEmpty()
                    profileStatus = if (fa) "تصویر پروفایل ذخیره شد." else "Profile picture saved."
                } else {
                    profileStatus = result.error ?: if (fa) "ذخیره تصویر ناموفق بود." else "Could not save profile picture."
                }
                avatarUploading = false
            }
        }
    }
    var devicesExpanded by remember { mutableStateOf(false) }
    var deviceSessions by remember { mutableStateOf<List<DeviceSession>>(emptyList()) }
    var devicesLoading by remember { mutableStateOf(false) }
    var deviceStatus by remember { mutableStateOf("") }
    var revokeTarget by remember { mutableStateOf<DeviceSession?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf("") }
    LaunchedEffect(managementExpanded, accessToken) {
        if (managementExpanded) {
            suspend fun refreshModerationData() {
                if (adminMembers.isEmpty()) adminMembersLoading = true
                if (messageReports.isEmpty()) reportsLoading = true
                val result = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMembers(accessToken) }
                result.value?.let { fresh -> if (fresh != adminMembers) adminMembers = fresh }
                val reports = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                reports.value?.let { fresh -> if (fresh != messageReports) messageReports = fresh }
                val mainId = withContext(Dispatchers.IO) { MessagingRepository.mainChannelId(accessToken) }.value
                if (mainId != null) {
                    val suspensions = withContext(Dispatchers.IO) {
                        MessagingRepository.loadChannelSuspensions(accessToken, mainId)
                    }
                    suspensions.value?.let { fresh ->
                        if (fresh != activeChannelSuspensions) activeChannelSuspensions = fresh
                    }
                }
                moderationStatus = result.error ?: reports.error.orEmpty()
                adminMembersLoading = false
                reportsLoading = false
            }
            refreshModerationData()
            while (true) {
                delay(60_000L)
                refreshModerationData()
            }
        }
    }
    LaunchedEffect(accountActivityExpanded, accessToken) {
        if (accountActivityExpanded && accountActivity == null) {
            val activity = withContext(Dispatchers.IO) {
                MessagingRepository.loadMyAccountActivity(accessToken)
            }
            accountActivity = activity.value
            accountActivityError = activity.error.orEmpty()
        }
    }
    LaunchedEffect(userId) {
        // Load the profile once per account. Access-token rotation must not
        // reset the editable fields while the user is viewing or editing them.
        val profile = withContext(Dispatchers.IO) {
            UserProfileRepository.getProfile(userId, accessToken)
        }
        profileUsername = profile?.username.orEmpty()
        profileDisplayName = profile?.displayName.orEmpty()
        profileBio = profile?.bio.orEmpty()
        profileAvatarUrl = profile?.avatarUrl.orEmpty()
        profileLoading = false
    }
    LaunchedEffect(selectedAdminMember?.userId, accessToken) {
        val target = selectedAdminMember ?: return@LaunchedEffect
        adminDetailLoading = true
        val detail = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMemberDetail(accessToken, target.userId) }
        val channels = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMemberChannels(accessToken, target.userId) }
        selectedAdminDetail = detail.value
        selectedAdminChannels = channels.value.orEmpty()
        if (detail.error != null) moderationStatus = detail.error
        else if (channels.error != null) moderationStatus = channels.error
        adminDetailLoading = false
    }

    var pendingDownloadName by remember { mutableStateOf("") }
    var pendingCloudUploadUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCloudUploadName by remember { mutableStateOf("") }
    var showReplaceCloudFileDialog by remember { mutableStateOf(false) }

    suspend fun uploadCloudFile(uri: Uri, replaceExisting: Boolean) {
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
            else CloudStorageRepository.uploadFile(
                accessToken, userId, fileName, mime, input, fileSize, replaceExisting
            )
        }
        cloudStatus = if (uploaded.isSuccess) {
            if (replaceExisting) {
                if (fa) "فایل قبلی با نسخه جدید جایگزین شد." else "File replaced successfully."
            } else {
                if (fa) "فایل با موفقیت بارگذاری شد." else "File uploaded successfully."
            }
        } else uploaded.error.orEmpty()
        val refreshed = withContext(Dispatchers.IO) {
            CloudStorageRepository.listFiles(accessToken, userId)
        }
        val quota = withContext(Dispatchers.IO) {
            CloudStorageRepository.getQuota(accessToken)
        }
        cloudFiles = refreshed.value.orEmpty()
        cloudQuota = quota.value
        cloudLoading = false
    }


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
            val selectedName = withContext(Dispatchers.IO) {
                context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "upload_${System.currentTimeMillis()}.bin"
            }
            // Refresh before deciding whether this is a new upload or a replacement.
            val latestFiles = withContext(Dispatchers.IO) {
                CloudStorageRepository.listFiles(accessToken, userId)
            }
            if (latestFiles.value == null) {
                cloudStatus = latestFiles.error ?: if (fa) "فهرست فایل‌ها دریافت نشد؛ بارگذاری لغو شد." else "Could not verify existing files; upload cancelled."
            } else {
                cloudFiles = latestFiles.value.orEmpty()
                if (latestFiles.value.any { it.name == selectedName }) {
                    pendingCloudUploadUri = uri
                    pendingCloudUploadName = selectedName
                    showReplaceCloudFileDialog = true
                } else {
                    uploadCloudFile(uri, false)
                }
            }
        }
    }

    if (showReplaceCloudFileDialog && pendingCloudUploadUri != null) {
        AlertDialog(
            onDismissRequest = {
                showReplaceCloudFileDialog = false
                pendingCloudUploadUri = null
                pendingCloudUploadName = ""
            },
            title = { Text(if (fa) "جایگزینی فایل؟" else "Replace existing file?") },
            text = {
                Text(
                    if (fa) "فایلی با نام «$pendingCloudUploadName» وجود دارد. نسخه قبلی با فایل جدید جایگزین شود؟"
                    else "A file named “$pendingCloudUploadName” already exists. Replace it with the selected file?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingCloudUploadUri
                    showReplaceCloudFileDialog = false
                    pendingCloudUploadUri = null
                    pendingCloudUploadName = ""
                    if (uri != null) scope.launch { uploadCloudFile(uri, true) }
                }) { Text(if (fa) "جایگزین کن" else "Replace") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showReplaceCloudFileDialog = false
                    pendingCloudUploadUri = null
                    pendingCloudUploadName = ""
                    cloudStatus = if (fa) "جایگزینی لغو شد." else "Replacement cancelled."
                }) { Text(if (fa) "انصراف" else "Cancel") }
            }
        )
    }

    selectedAdminMember?.let { member ->
        AlertDialog(
            onDismissRequest = { if (!adminDetailLoading && !moderationLoading) selectedAdminMember = null },
            title = { Text(member.displayName.ifBlank { member.username }, color = palette.accent) },
            text = {
                Column(Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("@${member.username}", color = palette.muted, fontSize = 11.sp)
                    if (adminDetailLoading) CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(22.dp))
                    selectedAdminDetail?.let { d ->
                        Text((if (fa) "تاریخ ساخت: " else "Created: ") + d.accountCreatedAt.take(16), color = Color.White, fontSize = 11.sp)
                        Text((if (fa) "آخرین فعالیت: " else "Last activity: ") + (d.lastActivityAt?.take(16) ?: "—"), color = Color.White, fontSize = 11.sp)
                        Text((if (fa) "نشست‌های فعال: " else "Active sessions: ") + d.activeSessions, color = Color.White, fontSize = 11.sp)
                        Text((if (fa) "پیام‌ها: " else "Messages: ") + d.messagesSent + " • " + (if (fa) "کانال‌ها: " else "Channels: ") + d.channelsJoined, color = Color.White, fontSize = 11.sp)
                    }
                    Text(if (fa) "مدت تعلیق به ساعت (۱ تا ۸۷۶۰)" else "Suspension duration in hours (1–8760)", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    OutlinedTextField(
                        value = suspensionHours.toString(),
                        onValueChange = { value -> value.toIntOrNull()?.takeIf { it in 1..8760 }?.let { suspensionHours = it } },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        label = { Text(if (fa) "تعداد ساعت" else "Hours") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf(1, 6, 12, 24, 72, 168).forEach { h ->
                            TextButton(onClick = { suspensionHours = h }) { Text(if (h < 72) "${h}h" else "${h/24}d", color = if (suspensionHours == h) palette.accent else palette.muted, fontSize = 9.sp) }
                        }
                    }
                    Text(if (fa) "کانال‌های عضو" else "Channels", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    if (selectedAdminChannels.isEmpty() && !adminDetailLoading) Text(if (fa) "عضو هیچ کانالی نیست." else "No channel memberships.", color = palette.muted, fontSize = 10.sp)
                    selectedAdminChannels.forEach { ch ->
                        Column(Modifier.fillMaxWidth().background(palette.card, RoundedCornerShape(8.dp)).padding(8.dp)) {
                            Text(ch.channelName + if (ch.isMember) "" else if (fa) " • عضو نیست" else " • not a member", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            if (ch.isSuspended) Text((if (fa) "تعلیق تا: " else "Suspended until: ") + (ch.suspensionExpiresAt?.take(16) ?: ""), color = Color(0xFFFF9999), fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(enabled = !moderationLoading && (ch.isMember || ch.isSuspended), onClick = { scope.launch {
                                    moderationLoading = true
                                    val result = withContext(Dispatchers.IO) {
                                        if (ch.isSuspended) MessagingRepository.unsuspendChannelMember(accessToken, ch.channelId, member.username)
                                        else MessagingRepository.suspendChannelMember(accessToken, ch.channelId, member.username, suspensionHours, moderationReason.ifBlank { "Admin moderation" })
                                    }
                                    moderationStatus = result.error.orEmpty().ifBlank { if (fa) "تعلیق به‌روزرسانی شد." else "Suspension updated." }
                                    val latest = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMemberChannels(accessToken, member.userId) }
                                    selectedAdminChannels = latest.value.orEmpty()
                                    moderationLoading = false
                                } }) { Text(if (ch.isSuspended) { if (fa) "لغو تعلیق" else "Unsuspend" } else { if (fa) "تعلیق" else "Suspend" }, fontSize = 9.sp) }
                                TextButton(enabled = !moderationLoading, onClick = { scope.launch {
                                    moderationLoading = true
                                    val result = withContext(Dispatchers.IO) {
                                        if (ch.isMember) MessagingRepository.adminRemoveMemberFromChannel(accessToken, ch.channelId, member.userId)
                                        else MessagingRepository.adminRestoreMemberToChannel(accessToken, ch.channelId, member.userId)
                                    }
                                    moderationStatus = result.error.orEmpty().ifBlank { if (ch.isMember) "Member removed." else "Member restored." }
                                    val latest = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMemberChannels(accessToken, member.userId) }
                                    selectedAdminChannels = latest.value.orEmpty()
                                    moderationLoading = false
                                } }) { Text(if (ch.isMember) { if (fa) "اخراج از کانال" else "Remove" } else { if (fa) "بازگردانی به کانال" else "Restore" }, color = Color(0xFFFFA0A0), fontSize = 9.sp) }
                            }
                        }
                    }
                    Button(enabled = !moderationLoading, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = if (member.isBlocked) palette.accent else Color(0xFF9B3038)),
                        onClick = { scope.launch {
                            moderationLoading = true
                            val result = withContext(Dispatchers.IO) { MessagingRepository.setMemberBlocked(accessToken, member.username, !member.isBlocked, moderationReason) }
                            moderationStatus = result.error.orEmpty().ifBlank { if (member.isBlocked) "App access restored." else "App access blocked." }
                            val latest = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMembers(accessToken) }
                            adminMembers = latest.value.orEmpty()
                            selectedAdminMember = latest.value?.firstOrNull { it.userId == member.userId }
                            val detail = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMemberDetail(accessToken, member.userId) }
                            selectedAdminDetail = detail.value
                            moderationLoading = false
                        } }) { Text(if (member.isBlocked) { if (fa) "بازگرداندن دسترسی برنامه" else "Restore app access" } else { if (fa) "قفل‌کردن کل برنامه" else "Block app access" }) }
                }
            },
            confirmButton = { TextButton(onClick = { selectedAdminMember = null }) { Text(if (fa) "بستن" else "Close") } }
        )
    }

    selectedReportForSuspension?.let { report ->
        AlertDialog(
            onDismissRequest = { if (!moderationLoading) selectedReportForSuspension = null },
            title = { Text(if (fa) "تعلیق عضو از کانال" else "Suspend channel member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (fa) "عضو @${report.reportedUsername} فقط از کانال ${report.channelName} تعلیق می‌شود؛ حساب کلی او مسدود نخواهد شد."
                        else "@${report.reportedUsername} will be suspended from ${report.channelName} only; their whole account will remain active.",
                        color = palette.muted, fontSize = 11.sp)
                    OutlinedTextField(value = suspensionReason, onValueChange = { suspensionReason = it.take(500) },
                        modifier = Modifier.fillMaxWidth(), label = { Text(if (fa) "دلیل تعلیق" else "Suspension reason") },
                        minLines = 2, maxLines = 4)
                    Text(if (fa) "مدت تعلیق را انتخاب کن:" else "Choose suspension duration:",
                        color = Color.White, fontSize = 11.sp)
                    listOf(1, 6, 12, 24, 72, 168).forEach { hours ->
                        OutlinedButton(
                            enabled = !moderationLoading && suspensionReason.trim().length >= 3,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { scope.launch {
                                moderationLoading = true
                                val result = withContext(Dispatchers.IO) {
                                    MessagingRepository.suspendChannelMember(
                                        accessToken, report.channelId, report.reportedUsername, hours, suspensionReason)
                                }
                                if (result.isSuccess) {
                                    withContext(Dispatchers.IO) {
                                        MessagingRepository.setMessageReportStatus(accessToken, report.reportId, "action_taken")
                                    }
                                    val latest = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                                    messageReports = latest.value.orEmpty()
                                    moderationStatus = if (fa) "عضو به مدت $hours ساعت از کانال تعلیق شد." else "Member suspended for $hours hours."
                                    selectedReportForSuspension = null
                                } else moderationStatus = result.error.orEmpty()
                                moderationLoading = false
                            } }
                        ) {
                            Text(when (hours) {
                                1 -> if (fa) "۱ ساعت" else "1 hour"
                                6 -> if (fa) "۶ ساعت" else "6 hours"
                                12 -> if (fa) "۱۲ ساعت" else "12 hours"
                                24 -> if (fa) "۲۴ ساعت" else "24 hours"
                                72 -> if (fa) "۳ روز" else "3 days"
                                else -> if (fa) "۷ روز" else "7 days"
                            }, color = palette.accent)
                        }
                    }
                    if (moderationLoading) CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(20.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedReportForSuspension = null }, enabled = !moderationLoading) {
                    Text(if (fa) "انصراف" else "Cancel")
                }
            }
        )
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
            if (fa) "پروفایل شخصی" else "Personal profile",
            if (fa) "نمایش و ویرایش نام، شناسه و درباره من" else "View and edit your name, username and bio",
            "👤", palette
        ) {
            profileExpanded = !profileExpanded
            profileStatus = ""
        }
        if (profileExpanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(58.dp).then(
                            if (profileAvatarUrl.isNotBlank()) Modifier.clickable { profileAvatarPreviewOpen = true }
                            else Modifier
                        ),
                        shape = CircleShape,
                        color = palette.card
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (profileAvatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(profileAvatarUrl)
                                        .addHeader("apikey", SupabaseConfig.PUBLISHABLE_KEY)
                                        .addHeader("Authorization", "Bearer $accessToken")
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = if (fa) "تصویر پروفایل" else "Profile picture",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    profileDisplayName.trim().firstOrNull()?.uppercase()
                                        ?: profileUsername.firstOrNull()?.uppercase() ?: "N",
                                    color = palette.accent,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            profileDisplayName.ifBlank { if (fa) "بدون نام نمایشی" else "No display name" },
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            profileUsername.takeIf { it.isNotBlank() }?.let { "@$it" }
                                ?: if (fa) "شناسه تنظیم نشده" else "Username not set",
                            color = palette.accent,
                            fontSize = 12.sp
                        )
                    }
                }
                TextButton(
                    onClick = { avatarPicker.launch(arrayOf("image/jpeg", "image/png", "image/webp")) },
                    enabled = !profileLoading && !profileSaving && !avatarUploading,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Text(
                        if (avatarUploading) {
                            if (fa) "در حال ذخیره..." else "Saving..."
                        } else if (fa) {
                            if (profileAvatarUrl.isBlank()) "انتخاب تصویر پروفایل" else "تغییر تصویر پروفایل"
                        } else {
                            if (profileAvatarUrl.isBlank()) "Choose profile picture" else "Change profile picture"
                        },
                        color = palette.accent
                    )
                }
                Text(
                    if (fa) "فرمت‌های JPG، PNG و WEBP؛ حداکثر ۳ مگابایت." else "JPG, PNG or WEBP; maximum 3 MB.",
                    color = palette.muted,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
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
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = profileBio,
                    onValueChange = { profileBio = it.take(160) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (fa) "درباره من (حداکثر ۱۶۰ نویسه)" else "About me (up to 160 characters)") },
                    minLines = 2,
                    maxLines = 3,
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
                            UserProfileRepository.updateProfile(userId, accessToken, profileUsername, profileDisplayName, profileBio)
                        }
                        profileStatus = if (saved) {
                            if (fa) "پروفایل ذخیره شد." else "Profile saved."
                        } else {
                            if (fa) "ذخیره ناموفق بود؛ شناسه باید ۳ تا ۲۴ نویسه و یکتا باشد."
                            else "Could not save. Username must be 3–24 characters and unique."
                        }
                        if (saved) {
                            profileUsername = UserProfileRepository.normalizeUsername(profileUsername).orEmpty()
                            profileDisplayName = profileDisplayName.trim()
                            profileBio = profileBio.trim()
                        }
                        profileSaving = false
                    } },
                    enabled = !profileLoading && !profileSaving &&
                        profileDisplayName.isNotBlank() && profileUsername.length in 3..24,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
                ) { Text(if (profileLoading || profileSaving) "…" else if (fa) "ذخیره پروفایل" else "Save profile") }
                if (profileStatus.isNotBlank()) {
                    Text(profileStatus, color = palette.muted, fontSize = 10.sp)
                }
            }
        }
        if (profileAvatarPreviewOpen && profileAvatarUrl.isNotBlank()) {
            Dialog(onDismissRequest = { profileAvatarPreviewOpen = false }) {
                Surface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = palette.surface
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(profileAvatarUrl)
                                .addHeader("apikey", SupabaseConfig.PUBLISHABLE_KEY)
                                .addHeader("Authorization", "Bearer $accessToken")
                                .crossfade(true)
                                .build(),
                            contentDescription = if (fa) "تصویر پروفایل" else "Profile picture",
                            modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 440.dp)
                                .clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Fit
                        )
                        TextButton(onClick = { profileAvatarPreviewOpen = false }) {
                            Text(if (fa) "بستن" else "Close", color = palette.accent)
                        }
                    }
                }
            }
        }

        SettingsRow(
            if (fa) "آمار فعالیت حساب" else "Account activity",
            if (fa) "تاریخ ساخت، آخرین فعالیت و نشست‌های فعال" else "Creation date, last activity and active sessions",
            "◷", palette
        ) { accountActivityExpanded = !accountActivityExpanded }
        if (accountActivityExpanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp)
                .background(palette.surface, RoundedCornerShape(12.dp)).padding(13.dp)) {
            val stats = accountActivity
            if (stats == null) {
                Text(accountActivityError.ifBlank { if (fa) "در حال دریافت آمار…" else "Loading account activity…" }, color = palette.muted, fontSize = 11.sp)
            } else {
                val fmt: (String?) -> String = { value -> value?.take(16)?.replace("T", " ") ?: if (fa) "نامشخص" else "Unknown" }
                listOf(
                    (if (fa) "تاریخ ساخت حساب" else "Account created") to fmt(stats.accountCreatedAt),
                    (if (fa) "آخرین فعالیت" else "Last activity") to fmt(stats.lastActivityAt),
                    (if (fa) "نشست‌های فعال" else "Active sessions") to stats.activeSessions.toString(),
                    (if (fa) "پیام‌های ارسال‌شده" else "Messages sent") to stats.messagesSent.toString(),
                    (if (fa) "عضویت در کانال‌ها" else "Channel memberships") to stats.channelsJoined.toString()
                ).forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, color = palette.muted, fontSize = 11.sp)
                        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            }
        }

        if (isAdmin) {
            SettingsRow(
                if (fa) "مدیریت" else "Administration",
                if (fa) "مرکز فرماندهی اعضا و دسترسی‌ها" else "Member command center and access controls",
                "⌘", palette
            ) {
                managementExpanded = !managementExpanded
                if (managementExpanded) scope.launch {
                    adminMembersLoading = true
                    reportsLoading = true
                    val result = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMembers(accessToken) }
                    adminMembers = result.value.orEmpty()
                    val reports = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                    messageReports = reports.value.orEmpty()
                    moderationStatus = result.error ?: reports.error.orEmpty()
                    adminMembersLoading = false
                    reportsLoading = false
                }
            }
            if (managementExpanded) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(palette.surface, RoundedCornerShape(14.dp)).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (fa) "مرکز فرماندهی NIGHTHEX" else "NIGHTHEX Command Center",
                            color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                            modifier = Modifier.weight(1f))
                        Text(if (fa) "اعضا: ${adminMembers.size}" else "Members: ${adminMembers.size}",
                            color = palette.muted, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (fa) "این بخش فقط برای حساب مدیریتی تأییدشده باز است. با مسدودسازی کامل، ورود بعدی عضو با پیام بسته‌شدن برنامه متوقف می‌شود."
                        else "Only the approved administrator account can access this area. Blocking app access stops the member's next sign-in and displays the administrator notice.",
                        color = palette.muted, fontSize = 10.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = moderationReason,
                        onValueChange = { moderationReason = it.take(240) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (fa) "دلیل اقدام مدیریتی (اختیاری)" else "Reason for admin action (optional)") },
                        maxLines = 2)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (fa) "فهرست اعضا" else "Member directory", color = Color.White,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(if (adminMembersLoading) "…" else "↻", color = palette.accent,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    adminMembersLoading = true
                                    val result = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMembers(accessToken) }
                                    adminMembers = result.value.orEmpty()
                                    moderationStatus = result.error.orEmpty()
                                    adminMembersLoading = false
                                }
                            }.padding(8.dp), fontSize = 20.sp)
                    }
                    OutlinedTextField(
                        value = adminMemberSearch,
                        onValueChange = { adminMemberSearch = it.take(80) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(if (fa) "جست‌وجوی نام یا نام کاربری عضو" else "Search member name or username") },
                        leadingIcon = { Text("⌕", color = palette.muted) }
                    )
                    if (adminMembersLoading) CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(22.dp))
                    if (adminMembers.isEmpty() && !adminMembersLoading) {
                        Text(moderationStatus.ifBlank {
                            if (fa) "هنوز عضو دیگری ثبت نشده است." else "No other members have registered yet."
                        }, color = palette.muted, fontSize = 11.sp)
                    }
                    Text(if (fa) "مدت تعلیق" else "Suspension duration",
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(1, 6, 12, 24, 72, 168).forEach { hours ->
                            TextButton(
                                onClick = { suspensionHours = hours },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = if (suspensionHours == hours) palette.accent else palette.muted
                                )
                            ) { Text(when (hours) { 1 -> "1h"; 6 -> "6h"; 12 -> "12h"; 24 -> "24h"; 72 -> "3d"; else -> "7d" }, fontSize = 10.sp) }
                        }
                    }
                    val filteredAdminMembers = adminMembers.filter { member ->
                        adminMemberSearch.isBlank() || member.username.contains(adminMemberSearch.trim(), ignoreCase = true) || member.displayName.contains(adminMemberSearch.trim(), ignoreCase = true)
                    }
                    if (filteredAdminMembers.isEmpty() && adminMemberSearch.isNotBlank()) {
                        Text(if (fa) "عضوی با این نام پیدا نشد." else "No members match this search.", color = palette.muted, fontSize = 11.sp)
                    }
                    filteredAdminMembers.forEach { member ->
                        Spacer(Modifier.height(9.dp))
                        Column(Modifier.fillMaxWidth().background(palette.card, RoundedCornerShape(10.dp)).padding(10.dp)) {
                            Text(member.displayName.ifBlank { member.username.ifBlank { "NIGHTHEX member" } },
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                modifier = Modifier.clickable { selectedAdminMember = member })
                            Text("@${member.username}", color = palette.muted, fontSize = 10.sp)
                            Spacer(Modifier.height(5.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(8.dp).background(
                                        if (member.isOnline) Color(0xFF35D07F) else palette.muted,
                                        RoundedCornerShape(50)
                                    )
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (member.isOnline) { if (fa) "آنلاین" else "Online" }
                                    else { if (fa) "آفلاین" else "Offline" },
                                    color = if (member.isOnline) Color(0xFF35D07F) else palette.muted,
                                    fontSize = 10.sp
                                )
                            }
                            Text(
                                member.lastSeenAt?.takeIf { it.isNotBlank() }?.let {
                                    (if (fa) "آخرین فعالیت: " else "Last active: ") + it.replace("T", " ").take(16)
                                } ?: if (fa) "آخرین فعالیت ثبت نشده" else "Last activity unavailable",
                                color = palette.muted,
                                fontSize = 9.sp
                            )
                            Text(
                                if (member.isBlocked) {
                                    if (fa) "دسترسی برنامه مسدود" else "App access blocked"
                                } else if (member.isRemovedFromChannel) {
                                    if (fa) "اخراج از کانال" else "Removed from channel"
                                } else if (fa) "فعال" else "Active",
                                color = if (member.isBlocked || member.isRemovedFromChannel) Color(0xFFFF737B) else palette.accent,
                                fontSize = 10.sp)
                            if (!member.blockReason.isNullOrBlank()) Text(member.blockReason, color = palette.muted, fontSize = 10.sp)
                            val activeSuspension = activeChannelSuspensions.firstOrNull { it.username.equals(member.username, ignoreCase = true) }
                            if (activeSuspension != null) {
                                Text((if (fa) "تعلیق تا: " else "Suspended until: ") + activeSuspension.expiresAt,
                                    color = Color(0xFFFF7777), fontSize = 10.sp)
                                Text(activeSuspension.reason, color = palette.muted, fontSize = 10.sp)
                                TextButton(enabled = !moderationLoading, onClick = { scope.launch {
                                    moderationLoading = true
                                    val mainId = withContext(Dispatchers.IO) { MessagingRepository.mainChannelId(accessToken) }.value
                                    val result = if (mainId == null) RepositoryResult<Boolean>(error = "Main channel unavailable.")
                                        else withContext(Dispatchers.IO) {
                                            MessagingRepository.unsuspendChannelMember(accessToken, mainId, member.username)
                                        }
                                    moderationStatus = result.error.orEmpty()
                                    if (mainId != null) {
                                        val refreshed = withContext(Dispatchers.IO) {
                                            MessagingRepository.loadChannelSuspensions(accessToken, mainId)
                                        }
                                        activeChannelSuspensions = refreshed.value.orEmpty()
                                    }
                                    moderationLoading = false
                                } }) { Text(if (fa) "لغو تعلیق" else "Lift suspension", color = Color(0xFFFFA0A0)) }
                            } else if (!member.isRemovedFromChannel) {
                                TextButton(
                                    enabled = !moderationLoading && moderationReason.trim().length >= 3,
                                    onClick = { scope.launch {
                                        moderationLoading = true
                                        val mainId = withContext(Dispatchers.IO) { MessagingRepository.mainChannelId(accessToken) }.value
                                        val result = if (mainId == null) RepositoryResult<String>(error = "Main channel unavailable.")
                                            else withContext(Dispatchers.IO) {
                                                MessagingRepository.suspendChannelMember(
                                                    accessToken, mainId, member.username, suspensionHours, moderationReason
                                                )
                                            }
                                        moderationStatus = result.error.orEmpty() ?: if (fa) "تعلیق موقت اعمال شد." else "Temporary suspension applied."
                                        if (mainId != null) {
                                            val refreshed = withContext(Dispatchers.IO) {
                                                MessagingRepository.loadChannelSuspensions(accessToken, mainId)
                                            }
                                            activeChannelSuspensions = refreshed.value.orEmpty()
                                        }
                                        moderationLoading = false
                                    } }
                                ) { Text(if (fa) "تعلیق ${suspensionHours} ساعت" else "Suspend ${suspensionHours}h", color = Color(0xFFFFA0A0)) }
                            }
                            Spacer(Modifier.height(7.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Button(enabled = !moderationLoading, modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
                                    onClick = { scope.launch {
                                        moderationLoading = true
                                        val result = withContext(Dispatchers.IO) {
                                            MessagingRepository.setMemberBlocked(accessToken, member.username, !member.isBlocked, moderationReason)
                                        }
                                        moderationStatus = if (result.isSuccess) {
                                            if (fa) { if (member.isBlocked) "دسترسی عضو باز شد." else "دسترسی برنامه عضو بسته شد." }
                                            else { if (member.isBlocked) "Member access restored." else "Member app access blocked." }
                                        } else result.error.orEmpty()
                                        val refreshed = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMembers(accessToken) }
                                        adminMembers = refreshed.value.orEmpty()
                                        moderationLoading = false
                                    } }) {
                                    Text(if (member.isBlocked) {
                                        if (fa) "رفع مسدودی" else "Unblock app"
                                    } else {
                                        if (fa) "بستن برنامه" else "Block app"
                                    }, fontSize = 10.sp)
                                }
                                OutlinedButton(enabled = !moderationLoading && !member.isRemovedFromChannel,
                                    modifier = Modifier.weight(1f),
                                    onClick = { scope.launch {
                                        moderationLoading = true
                                        val kicked = withContext(Dispatchers.IO) {
                                            UserProfileRepository.adminKickMember(accessToken, member.username, moderationReason)
                                        }
                                        moderationStatus = if (kicked) {
                                            if (fa) "عضو از کانال NIGHTHEX اخراج شد." else "Member removed from NIGHTHEX."
                                        } else if (fa) "اخراج انجام نشد." else "Could not remove member."
                                        val refreshed = withContext(Dispatchers.IO) { MessagingRepository.loadAdminMembers(accessToken) }
                                        adminMembers = refreshed.value.orEmpty()
                                        moderationLoading = false
                                    } }) {
                                    Text(if (member.isRemovedFromChannel) {
                                        if (fa) "اخراج‌شده" else "Removed"
                                    } else {
                                        if (fa) "اخراج از کانال" else "Remove from channel"
                                    }, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (fa) "گزارش‌های پیام‌ها" else "Message reports",
                            color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(if (reportsLoading) "…" else "↻", color = palette.accent, fontSize = 20.sp,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    reportsLoading = true
                                    val loaded = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                                    messageReports = loaded.value.orEmpty()
                                    if (loaded.error != null) moderationStatus = loaded.error
                                    reportsLoading = false
                                }
                            }.padding(8.dp))
                    }
                    TextButton(onClick = { reportsExpanded = !reportsExpanded }) {
                        Text(
                            if (reportsExpanded) { if (fa) "بستن گزارش‌ها" else "Hide reports" }
                            else if (fa) "نمایش گزارش‌ها (${messageReports.count { it.status == "pending" }})"
                            else "Show reports (${messageReports.count { it.status == "pending" }})",
                            color = palette.accent
                        )
                    }
                    if (reportsExpanded) {
                        if (reportsLoading) CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(22.dp))
                        else if (messageReports.isEmpty()) Text(
                            if (fa) "گزارشی ثبت نشده است." else "No message reports.",
                            color = palette.muted, fontSize = 11.sp
                        )
                        messageReports.forEach { report ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                .background(palette.card, RoundedCornerShape(10.dp)).padding(10.dp)) {
                                Text("${report.reportedDisplayName.ifBlank { report.reportedUsername }}  @${report.reportedUsername}",
                                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(
                                    if (fa) "گزارش‌دهنده: ${report.reporterDisplayName} (@${report.reporterUsername})"
                                    else "Reported by: ${report.reporterDisplayName} (@${report.reporterUsername})",
                                    color = palette.accent, fontSize = 10.sp)
                                Text(
                                    if (fa) "کانال: ${report.channelName} • وضعیت: ${report.status}"
                                    else "Channel: ${report.channelName} • Status: ${report.status}",
                                    color = palette.muted, fontSize = 10.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(if (fa) "متن پیام:" else "Message:", color = palette.muted, fontSize = 10.sp)
                                Text(report.messageText.ifBlank { if (fa) "پیام بدون متن" else "Empty message" },
                                    color = Color.White, fontSize = 11.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(if (fa) "دلیل گزارش:" else "Report reason:", color = palette.muted, fontSize = 10.sp)
                                Text(report.reason, color = Color(0xFFFFB86B), fontSize = 11.sp)
                                if (report.status == "pending") {
                                    Spacer(Modifier.height(7.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            modifier = Modifier.weight(1f),
                                            enabled = !moderationLoading && report.channelId.isNotBlank() && report.reportedUsername.isNotBlank(),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9B3038)),
                                            onClick = { selectedReportForSuspension = report; suspensionReason = report.reason }
                                        ) { Text(if (fa) "تعلیق عضو" else "Suspend", fontSize = 10.sp) }
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f), enabled = !moderationLoading,
                                            onClick = { scope.launch {
                                                moderationLoading = true
                                                val changed = withContext(Dispatchers.IO) {
                                                    MessagingRepository.setMessageReportStatus(accessToken, report.reportId, "reviewed")
                                                }
                                                val latest = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                                                messageReports = latest.value.orEmpty()
                                                moderationStatus = changed.error ?: latest.error.orEmpty()
                                                moderationLoading = false
                                            } }
                                        ) { Text(if (fa) "بررسی شد" else "Reviewed", fontSize = 10.sp) }
                                        OutlinedButton(
                                            enabled = !moderationLoading,
                                            onClick = { scope.launch {
                                                moderationLoading = true
                                                val changed = withContext(Dispatchers.IO) {
                                                    MessagingRepository.setMessageReportStatus(accessToken, report.reportId, "dismissed")
                                                }
                                                val latest = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                                                messageReports = latest.value.orEmpty()
                                                moderationStatus = changed.error ?: latest.error.orEmpty()
                                                moderationLoading = false
                                            } }
                                        ) { Text(if (fa) "رد" else "Dismiss", fontSize = 10.sp) }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (fa) "گزارش‌های پیام" else "Message reports",
                            color = palette.accent, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(if (reportsLoading) "…" else "↻", color = palette.accent,
                            modifier = Modifier.clickable { scope.launch {
                                reportsLoading = true
                                val result = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                                messageReports = result.value.orEmpty()
                                moderationStatus = result.error.orEmpty()
                                reportsLoading = false
                            } }.padding(6.dp), fontSize = 18.sp)
                    }
                    if (reportsLoading) CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(20.dp))
                    if (messageReports.isEmpty() && !reportsLoading) {
                        Text(if (fa) "گزارشی ثبت نشده است." else "No reports submitted.",
                            color = palette.muted, fontSize = 10.sp)
                    }
                    messageReports.forEach { report ->
                        Column(Modifier.fillMaxWidth().padding(top = 7.dp)
                            .background(palette.card, RoundedCornerShape(10.dp)).padding(10.dp)) {
                            Text((if (fa) "گزارش‌دهنده: " else "Reporter: ") +
                                (report.reporterDisplayName.ifBlank { report.reporterUsername }) +
                                " (@${report.reporterUsername})",
                                color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text((if (fa) "گزارش‌شده: " else "Reported: ") +
                                (report.reportedDisplayName.ifBlank { report.reportedUsername }) +
                                " (@${report.reportedUsername})",
                                color = Color(0xFFFFA0A0), fontSize = 10.sp)
                            Text(
                                if (report.channelId == "null") {
                                    if (fa) "گفتگوی خصوصی" else "Private conversation"
                                } else (if (fa) "کانال: " else "Channel: ") + report.channelName,
                                color = palette.muted, fontSize = 10.sp
                            )
                            Text((if (fa) "متن پیام: " else "Message: ") + report.messageText,
                                color = Color.White, fontSize = 11.sp)
                            Text((if (fa) "دلیل گزارش: " else "Report reason: ") + report.reason,
                                color = Color(0xFFFFC27A), fontSize = 11.sp)
                            Text((if (fa) "وضعیت: " else "Status: ") + report.status,
                                color = palette.muted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("reviewed", "dismissed", "action_taken").forEach { nextStatus ->
                                    TextButton(enabled = !moderationLoading, onClick = { scope.launch {
                                        moderationLoading = true
                                        val result = withContext(Dispatchers.IO) {
                                            MessagingRepository.setMessageReportStatus(accessToken, report.reportId, nextStatus)
                                        }
                                        moderationStatus = result.error.orEmpty()
                                        val refreshed = withContext(Dispatchers.IO) {
                                            MessagingRepository.loadMessageReports(accessToken)
                                        }
                                        messageReports = refreshed.value.orEmpty()
                                        moderationLoading = false
                                    } }) {
                                        Text(when (nextStatus) {
                                            "reviewed" -> if (fa) "بررسی شد" else "Reviewed"
                                            "dismissed" -> if (fa) "رد" else "Dismiss"
                                            else -> if (fa) "اقدام شد" else "Action taken"
                                        }, fontSize = 9.sp)
                                    }
                                }
                                if (report.channelId != "null") {
                                    TextButton(enabled = !moderationLoading, onClick = {
                                        selectedReportForSuspension = report
                                        suspensionReason = report.reason
                                    }) { Text(if (fa) "تعلیق کاربر" else "Suspend", fontSize = 9.sp) }
                                } else {
                                    TextButton(enabled = !moderationLoading, onClick = { scope.launch {
                                        moderationLoading = true
                                        val result = withContext(Dispatchers.IO) {
                                            MessagingRepository.setMemberBlocked(
                                                accessToken, report.reportedUsername, true, report.reason
                                            )
                                        }
                                        moderationStatus = result.error.orEmpty()
                                        val members = withContext(Dispatchers.IO) {
                                            MessagingRepository.loadAdminMembers(accessToken)
                                        }
                                        adminMembers = members.value.orEmpty()
                                        moderationLoading = false
                                    } }) { Text(if (fa) "مسدودسازی برنامه" else "Block app", fontSize = 9.sp) }
                                }
                            }
                        }
                    }
                    if (moderationStatus.isNotBlank() && adminMembers.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(moderationStatus, color = palette.muted, fontSize = 10.sp)
                    }
                }
            }
        }

        selectedReportForSuspension?.let { report ->
            AlertDialog(
                onDismissRequest = { if (!moderationLoading) selectedReportForSuspension = null },
                title = { Text(if (fa) "تعلیق کاربر گزارش‌شده" else "Suspend reported member") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            (if (fa) "کاربر: " else "Member: ") + report.reportedDisplayName +
                                " (@${report.reportedUsername})",
                            color = Color.White
                        )
                        Text(if (fa) "مدت: ${suspensionHours} ساعت" else "Duration: ${suspensionHours} hours",
                            color = palette.accent)
                        OutlinedTextField(
                            value = suspensionReason,
                            onValueChange = { suspensionReason = it.take(500) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (fa) "دلیل تعلیق" else "Suspension reason") },
                            minLines = 2,
                            maxLines = 4
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !moderationLoading && suspensionReason.trim().length >= 3,
                        onClick = { scope.launch {
                            moderationLoading = true
                            val targetChannelId = report.channelId
                            val result = withContext(Dispatchers.IO) {
                                MessagingRepository.suspendChannelMember(
                                    accessToken, targetChannelId, report.reportedUsername, suspensionHours, suspensionReason
                                )
                            }
                            if (result.isSuccess) {
                                withContext(Dispatchers.IO) {
                                    MessagingRepository.setMessageReportStatus(accessToken, report.reportId, "action_taken")
                                }
                                val refreshed = withContext(Dispatchers.IO) {
                                    MessagingRepository.loadChannelSuspensions(accessToken, targetChannelId)
                                }
                                val mainChannelId = withContext(Dispatchers.IO) {
                                    MessagingRepository.mainChannelId(accessToken)
                                }.value
                                if (targetChannelId == mainChannelId) {
                                    activeChannelSuspensions = refreshed.value.orEmpty()
                                }
                                val reports = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                                messageReports = reports.value.orEmpty()
                                moderationStatus = if (fa) "گزارش بررسی و کاربر تعلیق شد." else "Report reviewed and member suspended."
                                selectedReportForSuspension = null
                            } else moderationStatus = result.error.orEmpty()
                            moderationLoading = false
                        } }
                    ) { Text(if (moderationLoading) "…" else if (fa) "تأیید تعلیق" else "Confirm suspension") }
                },
                dismissButton = {
                    TextButton(onClick = { selectedReportForSuspension = null }, enabled = !moderationLoading) {
                        Text(if (fa) "انصراف" else "Cancel")
                    }
                },
                containerColor = palette.surface
            )
        }

        selectedReportForSuspension?.let { report ->
            AlertDialog(
                onDismissRequest = { if (!moderationLoading) selectedReportForSuspension = null },
                title = { Text(if (fa) "تعلیق کاربر گزارش‌شده" else "Suspend reported member") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            (if (fa) "کاربر: " else "Member: ") + report.reportedDisplayName +
                                " (@${report.reportedUsername})",
                            color = Color.White
                        )
                        Text(if (fa) "مدت: ${suspensionHours} ساعت" else "Duration: ${suspensionHours} hours",
                            color = palette.accent)
                        OutlinedTextField(
                            value = suspensionReason,
                            onValueChange = { suspensionReason = it.take(500) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(if (fa) "دلیل تعلیق" else "Suspension reason") },
                            minLines = 2,
                            maxLines = 4
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !moderationLoading && suspensionReason.trim().length >= 3,
                        onClick = { scope.launch {
                            moderationLoading = true
                            val mainId = withContext(Dispatchers.IO) { MessagingRepository.mainChannelId(accessToken) }.value
                            val result = if (mainId == null) RepositoryResult<String>(error = "Main channel unavailable.")
                                else withContext(Dispatchers.IO) {
                                    MessagingRepository.suspendChannelMember(
                                        accessToken, mainId, report.reportedUsername, suspensionHours, suspensionReason
                                    )
                                }
                            if (result.isSuccess) {
                                withContext(Dispatchers.IO) {
                                    MessagingRepository.setMessageReportStatus(accessToken, report.reportId, "action_taken")
                                }
                                if (mainId != null) {
                                    val refreshed = withContext(Dispatchers.IO) {
                                        MessagingRepository.loadChannelSuspensions(accessToken, mainId)
                                    }
                                    activeChannelSuspensions = refreshed.value.orEmpty()
                                }
                                val reports = withContext(Dispatchers.IO) { MessagingRepository.loadMessageReports(accessToken) }
                                messageReports = reports.value.orEmpty()
                                moderationStatus = if (fa) "گزارش بررسی و کاربر تعلیق شد." else "Report reviewed and member suspended."
                                selectedReportForSuspension = null
                            } else moderationStatus = result.error.orEmpty()
                            moderationLoading = false
                        } }
                    ) { Text(if (moderationLoading) "…" else if (fa) "تأیید تعلیق" else "Confirm suspension") }
                },
                dismissButton = {
                    TextButton(onClick = { selectedReportForSuspension = null }, enabled = !moderationLoading) {
                        Text(if (fa) "انصراف" else "Cancel")
                    }
                },
                containerColor = palette.surface
            )
        }

        SettingsRow(
            if (fa) "کانال جدید" else "New channel",
            if (fa) "ساخت کانال خصوصی و دعوت اعضا" else "Create a private channel and invite members",
            "＋", palette
        ) { channelExpanded = !channelExpanded }
        if (channelExpanded) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp)
                    .background(palette.surface, RoundedCornerShape(13.dp)).padding(13.dp)
            ) {
                Text(
                    if (fa) "ساخت کانال خصوصی" else "Create a private channel",
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = channelName,
                    onValueChange = { channelName = it.take(48) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(if (fa) "نام کانال (۲ تا ۴۸ نویسه)" else "Channel name (2–48 characters)") },
                    enabled = !channelSaving
                )
                Spacer(Modifier.height(7.dp))
                OutlinedTextField(
                    value = channelDescription,
                    onValueChange = { channelDescription = it.take(240) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (fa) "توضیحات (اختیاری)" else "Description (optional)") },
                    maxLines = 3,
                    enabled = !channelSaving
                )
                Spacer(Modifier.height(9.dp))
                Button(
                    onClick = {
                        scope.launch {
                            channelSaving = true
                            draftStatus = ""
                            val created = withContext(Dispatchers.IO) {
                                MessagingRepository.createChannel(
                                    accessToken, userId, channelName, channelDescription, true
                                )
                            }
                            if (created.value != null) {
                                createdChannelId = created.value
                                draftStatus = if (fa) "کانال ساخته شد. اعضا را از فهرست انتخاب کن."
                                    else "Channel created. Select members from the list."
                                channelName = ""
                                channelDescription = ""
                                inviteCandidatesLoading = true
                                ownerChannelLoading = true
                                scope.launch {
                                    val candidates = withContext(Dispatchers.IO) {
                                        MessagingRepository.loadChannelInviteCandidates(accessToken, created.value)
                                    }
                                    inviteCandidates = candidates.value.orEmpty()
                                    if (candidates.error != null) draftStatus = candidates.error
                                    inviteCandidatesLoading = false
                                    val members = withContext(Dispatchers.IO) {
                                        MessagingRepository.loadOwnedChannelMembers(accessToken, created.value)
                                    }
                                    ownerChannelMembers = members.value.orEmpty()
                                    ownerChannelStatus = members.error.orEmpty()
                                    ownerChannelLoading = false
                                }
                            } else {
                                draftStatus = created.error ?: if (fa) "ساخت کانال ناموفق بود." else "Could not create channel."
                            }
                            channelSaving = false
                        }
                    },
                    enabled = !channelSaving && channelName.trim().length in 2..48,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
                ) { Text(if (channelSaving) "…" else if (fa) "ساخت کانال" else "Create channel") }

                if (createdChannelId.isNotBlank()) {
                    Divider(color = palette.border.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 10.dp))
                    Text(if (fa) "افزودن اعضا" else "Add members", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (fa) "فقط نام نمایشی اعضا نمایش داده می‌شود." else "Only member display names are shown.", color = palette.muted, fontSize = 10.sp)
                    if (inviteCandidatesLoading) {
                        LoadingStatePanel(fa, palette, if (fa) "در حال دریافت فهرست اعضا…" else "Loading member list…")
                    } else if (inviteCandidates.isEmpty()) {
                        Text(if (fa) "عضو دیگری برای افزودن پیدا نشد." else "No other members are available to add.", color = palette.muted, fontSize = 11.sp)
                    } else {
                        inviteCandidates.forEach { candidate ->
                            Row(Modifier.fillMaxWidth().clickable {
                                selectedInviteIds = if (candidate.userId in selectedInviteIds) selectedInviteIds - candidate.userId else selectedInviteIds + candidate.userId
                            }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = candidate.userId in selectedInviteIds, onCheckedChange = { checked ->
                                    selectedInviteIds = if (checked) selectedInviteIds + candidate.userId else selectedInviteIds - candidate.userId
                                }, colors = CheckboxDefaults.colors(checkedColor = palette.accent))
                                Text(candidate.displayName.ifBlank { if (fa) "کاربر NIGHTHEX" else "NIGHTHEX member" }, color = Color.White, fontSize = 12.sp)
                            }
                        }
                        Button(enabled = !inviteSaving && selectedInviteIds.isNotEmpty(), modifier = Modifier.fillMaxWidth(), onClick = {
                            scope.launch {
                                inviteSaving = true
                                val selected = inviteCandidates.filter { it.userId in selectedInviteIds }
                                var added = 0
                                var failed = 0
                                selected.forEach { person ->
                                    val result = withContext(Dispatchers.IO) {
                                        MessagingRepository.inviteToChannel(accessToken, createdChannelId, person.username)
                                    }
                                    if (result.isSuccess) added++ else failed++
                                }
                                draftStatus = if (fa) added.toString() + " عضو اضافه شد" + if (failed > 0) "؛ " + failed + " مورد ناموفق بود." else "." else added.toString() + " members added" + if (failed > 0) "; " + failed + " failed." else "."
                                selectedInviteIds = emptySet()
                                val refreshed = withContext(Dispatchers.IO) { MessagingRepository.loadChannelInviteCandidates(accessToken, createdChannelId) }
                                inviteCandidates = refreshed.value.orEmpty()
                                val members = withContext(Dispatchers.IO) { MessagingRepository.loadOwnedChannelMembers(accessToken, createdChannelId) }
                                ownerChannelMembers = members.value.orEmpty()
                                inviteSaving = false
                            }
                        }, colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f))) {
                            Text(if (inviteSaving) "…" else if (fa) "افزودن اعضای انتخاب‌شده (" + selectedInviteIds.size + ")" else "Add selected (" + selectedInviteIds.size + ")")
                        }
                    }

                    Divider(color = palette.border.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 10.dp))
                    Text(if (fa) "مدیریت اعضای کانال" else "Channel member management", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (ownerChannelLoading) LoadingStatePanel(fa, palette, if (fa) "در حال دریافت اعضا…" else "Loading members…")
                    else if (ownerChannelMembers.isEmpty()) Text(if (fa) "هنوز عضوی در کانال نیست." else "No members in this channel yet.", color = palette.muted, fontSize = 11.sp)
                    else ownerChannelMembers.forEach { member ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(member.displayName.ifBlank { if (fa) "کاربر NIGHTHEX" else "NIGHTHEX member" }, color = Color.White, fontSize = 12.sp)
                                if (member.isSuspended) Text(if (fa) "تعلیق فعال" else "Suspended", color = Color(0xFFFFA0A0), fontSize = 9.sp)
                            }
                            TextButton(enabled = !ownerChannelLoading && !member.isSuspended, onClick = { selectedOwnerMember = member }) {
                                Text(if (fa) "تعلیق" else "Suspend", color = Color(0xFFFFA0A0), fontSize = 10.sp)
                            }
                            TextButton(enabled = !ownerChannelLoading, onClick = {
                                scope.launch {
                                    ownerChannelLoading = true
                                    val removed = withContext(Dispatchers.IO) { MessagingRepository.ownerRemoveChannelMember(accessToken, createdChannelId, member.userId) }
                                    ownerChannelStatus = removed.error.orEmpty().ifBlank { if (fa) "عضو از کانال اخراج شد." else "Member removed from channel." }
                                    val refreshed = withContext(Dispatchers.IO) { MessagingRepository.loadOwnedChannelMembers(accessToken, createdChannelId) }
                                    ownerChannelMembers = refreshed.value.orEmpty()
                                    ownerChannelLoading = false
                                }
                            }) { Text(if (fa) "اخراج" else "Remove", color = Color(0xFFFF7777), fontSize = 10.sp) }
                        }
                    }
                    if (ownerChannelStatus.isNotBlank()) Text(ownerChannelStatus, color = palette.muted, fontSize = 10.sp)
                    OutlinedButton(onClick = { deleteChannelConfirm = true }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF7777))) {
                        Text(if (fa) "حذف کانال" else "Delete channel")
                    }
                    if (selectedOwnerMember != null) {
                        AlertDialog(onDismissRequest = { selectedOwnerMember = null },
                            title = { Text(if (fa) "تعلیق عضو" else "Suspend member") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(selectedOwnerMember?.displayName.orEmpty(), color = palette.muted)
                                    Text(if (fa) "مدت تعلیق" else "Suspension duration", color = Color.White)
                                    listOf(1, 6, 24, 72, 168).forEach { hours ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(selected = ownerSuspendHours == hours, onClick = { ownerSuspendHours = hours })
                                            Text(when (hours) { 1 -> if (fa) "۱ ساعت" else "1 hour"; 6 -> if (fa) "۶ ساعت" else "6 hours"; 24 -> if (fa) "۲۴ ساعت" else "24 hours"; 72 -> if (fa) "۳ روز" else "3 days"; else -> if (fa) "۷ روز" else "7 days" }, color = Color.White, fontSize = 12.sp)
                                        }
                                    }
                                    OutlinedTextField(value = ownerSuspendReason, onValueChange = { ownerSuspendReason = it.take(500) },
                                        label = { Text(if (fa) "دلیل تعلیق" else "Reason") })
                                }
                            },
                            confirmButton = { TextButton(enabled = ownerSuspendReason.trim().length >= 3, onClick = {
                                val target = selectedOwnerMember ?: return@TextButton
                                scope.launch {
                                    ownerChannelLoading = true
                                    val result = withContext(Dispatchers.IO) { MessagingRepository.ownerSuspendChannelMember(accessToken, createdChannelId, target.userId, ownerSuspendHours, ownerSuspendReason) }
                                    ownerChannelStatus = result.error.orEmpty().ifBlank { if (fa) "عضو تعلیق شد." else "Member suspended." }
                                    val refreshed = withContext(Dispatchers.IO) { MessagingRepository.loadOwnedChannelMembers(accessToken, createdChannelId) }
                                    ownerChannelMembers = refreshed.value.orEmpty()
                                    ownerChannelLoading = false
                                    selectedOwnerMember = null
                                }
                            }) { Text(if (fa) "تأیید" else "Confirm") } },
                            dismissButton = { TextButton(onClick = { selectedOwnerMember = null }) { Text(if (fa) "انصراف" else "Cancel") } },
                            containerColor = palette.surface)
                    }
                    if (deleteChannelConfirm) {
                        AlertDialog(onDismissRequest = { deleteChannelConfirm = false },
                            title = { Text(if (fa) "حذف کانال؟" else "Delete channel?") },
                            text = { Text(if (fa) "این کار پیام‌ها و عضویت‌های همین کانال را نیز حذف می‌کند و قابل بازگشت نیست." else "This permanently deletes this channel, its messages and memberships.") },
                            confirmButton = { TextButton(onClick = {
                                scope.launch {
                                    channelSaving = true
                                    val deleted = withContext(Dispatchers.IO) { MessagingRepository.deleteOwnedChannel(accessToken, createdChannelId) }
                                    draftStatus = deleted.error.orEmpty().ifBlank { if (fa) "کانال حذف شد." else "Channel deleted." }
                                    if (deleted.isSuccess) {
                                        createdChannelId = ""
                                        inviteCandidates = emptyList()
                                        ownerChannelMembers = emptyList()
                                    }
                                    channelSaving = false
                                    deleteChannelConfirm = false
                                }
                            }) { Text(if (fa) "حذف نهایی" else "Delete", color = Color(0xFFFF7777)) } },
                            dismissButton = { TextButton(onClick = { deleteChannelConfirm = false }) { Text(if (fa) "انصراف" else "Cancel") } },
                            containerColor = palette.surface)
                    }
                }
                if (draftStatus.isNotBlank()) {
                    Spacer(Modifier.height(7.dp))
                    Text(draftStatus, color = palette.muted, fontSize = 10.sp)
                }
            }
        }

        val notificationMode = remember {
            mutableStateOf(NotificationModePolicy.read(context))
        }
        SettingsRow(
            if (fa) "تنظیمات اعلان‌ها" else "Notification settings",
            when (notificationMode.value) {
                NotificationModePolicy.OFF -> if (fa) "خاموش" else "Off"
                NotificationModePolicy.FOREGROUND_ONLY -> if (fa) "فقط هنگام باز بودن برنامه" else "Foreground only"
                else -> if (fa) "همیشه (پس‌زمینه و برنامه باز)" else "Always (background and foreground)"
            },
            "🔔", palette
        ) {
            val nextMode = when (notificationMode.value) {
                NotificationModePolicy.ALWAYS -> NotificationModePolicy.FOREGROUND_ONLY
                NotificationModePolicy.FOREGROUND_ONLY -> NotificationModePolicy.OFF
                else -> NotificationModePolicy.ALWAYS
            }
            notificationMode.value = nextMode
            NotificationModePolicy.write(context, nextMode)
            if (nextMode != NotificationModePolicy.ALWAYS) {
                context.stopService(Intent(context, NighthexNtfyService::class.java))
            } else if (accessToken.isNotBlank()) {
                scope.launch {
                    val notificationGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    if (notificationGranted) {
                        withContext(Dispatchers.IO) {
                            runCatching { Tasks.await(FirebaseMessaging.getInstance().token) }
                                .getOrNull()?.let { fcmToken ->
                                    SessionStore.saveFcmToken(context, fcmToken)
                                    MessagingRepository.registerFcmToken(accessToken, deviceId, fcmToken)
                                }
                        }
                    }
                    val topic = withContext(Dispatchers.IO) {
                        MessagingRepository.getNtfyTopic(accessToken, deviceId)
                    }.value
                    if (topic != null) {
                        SessionStore.saveNtfyTopic(context, topic)
                        ContextCompat.startForegroundService(
                            context,
                            Intent(context, NighthexNtfyService::class.java)
                                .putExtra(NighthexNtfyService.EXTRA_TOPIC, topic)
                        )
                    }
                }
            }
        }

        SettingsRow(
            if (fa) "قفل برنامه" else "App lock",
            if (appLockEnabled) {
                if (fa) "فعال — قفل با رمز انتخابی" else "On — custom password"
            } else {
                if (fa) "غیرفعال؛ برای فعال‌سازی بزن" else "Off — tap to enable"
            },
            "🔒", palette
        ) {
            if (appLockEnabled) {
                onAppLockChange(false)
            } else {
                lockPassword = ""
                lockPasswordConfirm = ""
                lockSetupError = ""
                lockDialogOpen = true
            }
        }
        if (lockDialogOpen) {
            AlertDialog(
                onDismissRequest = { lockDialogOpen = false },
                title = { Text(if (fa) "انتخاب رمز قفل برنامه" else "Choose an app-lock password") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(if (fa) "یک رمز حداقل ۶ رقمی انتخاب کن و دوباره واردش کن. اثر انگشت لازم نیست."
                            else "Choose a password of at least 6 characters and enter it again. No fingerprint is needed.",
                            color = palette.muted, fontSize = 12.sp)
                        OutlinedTextField(
                            value = lockPassword,
                            onValueChange = { lockPassword = it.take(64) },
                            label = { Text(if (fa) "رمز دلخواه" else "Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )
                        OutlinedTextField(
                            value = lockPasswordConfirm,
                            onValueChange = { lockPasswordConfirm = it.take(64) },
                            label = { Text(if (fa) "تکرار رمز" else "Confirm password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )
                        if (lockSetupError.isNotBlank()) Text(lockSetupError, color = Color(0xFFFF7777), fontSize = 11.sp)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        when {
                            lockPassword.length < 6 -> lockSetupError = if (fa) "رمز باید حداقل ۶ نویسه باشد." else "Password must be at least 6 characters."
                            lockPassword != lockPasswordConfirm -> lockSetupError = if (fa) "دو رمز یکسان نیستند." else "Passwords do not match."
                            else -> {
                                val hash = createAppLockPasswordHash(lockPassword)
                                if (hash.isBlank()) {
                                    lockSetupError = if (fa) "ذخیره رمز انجام نشد؛ دوباره تلاش کن." else "Could not save password. Try again."
                                } else {
                                    onAppLockPasswordSet(hash)
                                    onAppLockChange(true)
                                    lockDialogOpen = false
                                }
                            }
                        }
                    }) { Text(if (fa) "فعال‌کردن قفل" else "Enable lock") }
                },
                dismissButton = {
                    TextButton(onClick = { lockDialogOpen = false }) { Text(if (fa) "انصراف" else "Cancel") }
                }
            )
        }

        SettingsRow(
            if (fa) "دستگاه‌های متصل" else "Trusted devices",
            if (fa) "مدیریت نشست‌های همه دستگاه‌ها" else "Manage sessions across all devices",
            "▣", palette
        ) {
            devicesExpanded = !devicesExpanded
            if (devicesExpanded) scope.launch {
                devicesLoading = true
                val result = withContext(Dispatchers.IO) { MessagingRepository.loadMyDeviceSessions(accessToken) }
                deviceSessions = result.value.orEmpty()
                deviceStatus = result.error.orEmpty()
                devicesLoading = false
            }
        }
        if (devicesExpanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)
                .background(palette.surface, RoundedCornerShape(12.dp)).padding(12.dp)) {
                Text(if (fa) "می‌توانی حساب را روی هر تعداد دستگاه وارد کنی؛ دستگاه‌های غیرفعال پس از ۳۰ روز پاک می‌شوند." else "Sign in on as many devices as you need. Inactive device sessions are cleaned up after 30 days.",
                    color = palette.muted, fontSize = 10.sp)
                if (devicesLoading) CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(22.dp))
                deviceSessions.forEach { device ->
                    val current = device.deviceId == deviceId
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (current) {
                                if (fa) "این دستگاه" else "This device"
                            } else {
                                (if (fa) "دستگاه دیگر · " else "Other device · ") + device.deviceId.takeLast(8)
                            }, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text((if (fa) "آخرین فعالیت: " else "Last active: ") + device.lastSeenAt.replace("T", " ").take(16),
                                color = palette.muted, fontSize = 9.sp)
                        }
                        if (!current) TextButton(onClick = { revokeTarget = device }) {
                            Text(if (fa) "لغو دسترسی" else "Revoke", color = Color(0xFFFF737B), fontSize = 10.sp)
                        } else Text(if (fa) "فعال" else "Active", color = palette.accent, fontSize = 10.sp)
                    }
                    Divider(color = palette.border.copy(alpha = 0.35f))
                }
                if (deviceSessions.isEmpty() && !devicesLoading) {
                    Text(deviceStatus.ifBlank { if (fa) "نشستی ثبت نشده است." else "No registered devices." },
                        color = palette.muted, fontSize = 10.sp)
                }
                if (deviceStatus.isNotBlank() && deviceSessions.isNotEmpty()) {
                    Text(deviceStatus, color = Color(0xFFFF737B), fontSize = 10.sp)
                }
                Text(if (fa) "لغو دستگاه دیگر در تمدید بعدی نشست آن دستگاه اعمال می‌شود؛ ممکن است توکن فعلی تا پایان اعتبارش کار کند."
                    else "Revocation blocks the device at its next session refresh; its current access token may remain valid until it expires.",
                    color = palette.muted, fontSize = 9.sp)
            }
        }
        if (revokeTarget != null) {
            AlertDialog(
                onDismissRequest = { revokeTarget = null },
                title = { Text(if (fa) "لغو دسترسی دستگاه؟" else "Revoke this device?") },
                text = { Text(if (fa) "این دستگاه از نشست‌های مجاز حذف می‌شود و برای ورود دوباره باید با رمز حساب وارد شود."
                    else "This device will be removed from trusted sessions and must sign in again with the account password.") },
                confirmButton = {
                    TextButton(onClick = {
                        val target = revokeTarget
                        revokeTarget = null
                        if (target != null) scope.launch {
                            devicesLoading = true
                            val result = withContext(Dispatchers.IO) {
                                MessagingRepository.revokeMyDeviceSession(accessToken, target.deviceId)
                            }
                            deviceStatus = if (result.value == true) {
                                if (fa) "دسترسی دستگاه لغو شد." else "Device access revoked."
                            } else result.error ?: if (fa) "لغو دسترسی انجام نشد." else "Could not revoke device."
                            val refreshed = withContext(Dispatchers.IO) {
                                MessagingRepository.loadMyDeviceSessions(accessToken)
                            }
                            deviceSessions = refreshed.value.orEmpty()
                            devicesLoading = false
                        }
                    }) { Text(if (fa) "لغو دسترسی" else "Revoke") }
                },
                dismissButton = { TextButton(onClick = { revokeTarget = null }) { Text(if (fa) "انصراف" else "Cancel") } }
            )
        }

        SettingsRow(
            if (fa) "به‌روزرسانی NIGHTHEX" else "NIGHTHEX updates",
            if (updateStatus.isBlank()) {
                if (fa) "بررسی نسخه جدید" else "Check for a new version"
            } else updateStatus,
            "↻", palette
        ) {
            if (!updateChecking) scope.launch {
                updateChecking = true
                updateStatus = if (fa) "در حال بررسی نسخه..." else "Checking for updates..."
                val result = withContext(Dispatchers.IO) { AppUpdateRepository.latestRelease() }
                val release = result.getOrNull()
                if (release == null) {
                    updateStatus = if (fa) "بررسی نسخه ناموفق بود؛ اتصال اینترنت را بررسی کن." else "Update check failed. Check your internet connection."
                } else {
                    val currentVersion = runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
                    }.getOrDefault("")
                    val newer = isNewerNighthexVersion(release.tagName, currentVersion)
                    updateStatus = if (newer) {
                        if (fa) "نسخه جدید ${release.tagName} موجود است." else "New version ${release.tagName} is available."
                    } else {
                        if (fa) "برنامه به‌روز است؛ نسخه ${currentVersion}" else "App is up to date; version ${currentVersion}"
                    }
                    if (newer) {
                        val targetUrl = release.apkUrl ?: release.pageUrl
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.onFailure {
                            updateStatus = if (fa) "لینک انتشار باز نشد." else "Could not open release page."
                        }
                    }
                }
                updateChecking = false
            }
        }
        if (updateStatus.isNotBlank()) {
            Text(
                if (fa) "نصب به‌روزرسانی با تأیید خود اندروید انجام می‌شود. نسخه جدید باید با همان کلید امضای نسخه نصب‌شده امضا شده باشد."
                else "Android will ask you to confirm installation. The new APK must use the same signing key as the installed app.",
                color = palette.muted, fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 3.dp)
            )
        }

        SettingsRow(
            if (fa) "آیکون برنامه" else "App icon",
            if (fa) (if (selectedAppIcon == "royal") "سلطنتی طلایی" else "شیر سلطنتی")
            else (if (selectedAppIcon == "royal") "Royal gold crest" else "Royal lion crest"),
            "♛", palette
        ) { appIconExpanded = !appIconExpanded }
        if (appIconExpanded) {
            listOf(
                Triple("royal", R.drawable.ic_launcher_royal, if (fa) "نشان سلطنتی" else "Royal crest"),
                Triple("lion", R.drawable.ic_launcher_lion, if (fa) "شیر و تاج" else "Lion and crown")
            ).forEach { (id, iconRes, label) ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp)
                        .background(
                            if (selectedAppIcon == id) palette.card.copy(alpha = 0.9f) else palette.surface.copy(alpha = 0.76f),
                            RoundedCornerShape(16.dp)
                        )
                        .border(0.8.dp, palette.border.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                        .clickable {
                            val pm = context.packageManager
                            val royalComponent = android.content.ComponentName(context, "com.nighthex.app.MainActivityRoyalIcon")
                            val lionComponent = android.content.ComponentName(context, "com.nighthex.app.MainActivityLionIcon")
                            runCatching {
                                pm.setComponentEnabledSetting(
                                    royalComponent,
                                    if (id == "royal") PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                    PackageManager.DONT_KILL_APP
                                )
                                pm.setComponentEnabledSetting(
                                    lionComponent,
                                    if (id == "lion") PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                    PackageManager.DONT_KILL_APP
                                )
                                selectedAppIcon = id
                                context.getSharedPreferences("nighthex", 0).edit().putString("app_icon", id).apply()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = label,
                        modifier = Modifier.size(58.dp).clip(RoundedCornerShape(14.dp))
                    )
                    Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (selectedAppIcon == id) Text("✓", color = palette.accent, fontSize = 18.sp)
                }
            }
            Text(
                if (fa) "برای نمایش آیکون جدید ممکن است لانچر گوشی چند لحظه زمان نیاز داشته باشد."
                else "Your launcher may take a moment to refresh the new icon.",
                color = palette.muted, fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 3.dp)
            )
        }

        SettingsRow(
            if (fa) "تم‌ها" else "Themes",
            if (themeExpanded) {
                if (fa) "یک ظاهر را انتخاب کن" else "Choose an appearance"
            } else {
                themeLabel(selectedTheme, fa)
            },
            "◐", palette
        ) { themeExpanded = !themeExpanded }
        if (themeExpanded) {
            listOf("default", "royal", "infernal_dragon", "moonlit_wolf", "enchanted_forest").forEach { id ->
                val theme = NightThemes.getValue(id)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp)
                        .background(
                            if (selectedTheme == id) theme.card.copy(alpha = 0.88f) else theme.surface.copy(alpha = 0.76f),
                            RoundedCornerShape(16.dp)
                        )
                        .border(0.8.dp, theme.border.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                        .clickable { onThemeChange(id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier.size(42.dp)
                            .background(theme.background, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(themeMark(id), color = theme.accent, fontSize = 23.sp)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(themeLabel(id, fa), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(themeDescription(id, fa), color = theme.muted, fontSize = 10.sp)
                    }
                    if (selectedTheme == id) Text("✓", color = theme.accent, fontSize = 18.sp)
                }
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
                val quota = withContext(Dispatchers.IO) {
                    CloudStorageRepository.getQuota(accessToken)
                }
                cloudFiles = result.value.orEmpty()
                cloudQuota = quota.value
                cloudStatus = result.error ?: quota.error.orEmpty()
                cloudLoading = false
            }
        }
        if (cloudExpanded) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                val quota = cloudQuota
                if (quota != null) {
                    val allocated = quota.activeCapacityBytes.coerceAtLeast(0L)
                    val used = quota.usedBytes.coerceAtLeast(0L)
                    val remaining = CloudQuotaDisplayPolicy.remainingBytes(used, allocated)
                    val progress = CloudQuotaDisplayPolicy.usageFraction(used, allocated)
                    val usedLabel = CloudQuotaDisplayPolicy.formatBytes(used)
                    val allocatedLabel = CloudQuotaDisplayPolicy.formatBytes(allocated)
                    val remainingLabel = CloudQuotaDisplayPolicy.formatBytes(remaining)
                    Text(
                        if (fa) "ظرفیت واقعی کل فضای ابری (مشترک): $allocatedLabel"
                        else "Actual shared cloud capacity: $allocatedLabel",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (fa) "مصرف کل: $usedLabel از $allocatedLabel (${CloudQuotaDisplayPolicy.usagePercent(used, allocated)}٪)"
                        else "Total used: $usedLabel of $allocatedLabel (${CloudQuotaDisplayPolicy.usagePercent(used, allocated)}%)",
                        color = palette.muted,
                        fontSize = 11.sp
                    )
                    LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                    Text(
                        if (fa) "فضای واقعی باقی‌مانده: $remainingLabel"
                        else "Actual space remaining: $remainingLabel",
                        color = palette.accent,
                        fontSize = 11.sp
                    )
                } else if (!cloudLoading) {
                    Text(
                        if (fa) "اطلاعات سهمیه پس از راه‌اندازی نهایی فضای ابری نمایش داده می‌شود."
                        else "Quota details will appear after final cloud-storage setup.",
                        color = palette.muted,
                        fontSize = 10.sp
                    )
                }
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
                                    val quota = withContext(Dispatchers.IO) {
                                        CloudStorageRepository.getQuota(accessToken)
                                    }
                                    cloudFiles = refreshed.value.orEmpty()
                                    cloudQuota = quota.value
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
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent.copy(alpha = 0.86f)),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
                    enabled = !cloudLoading
                ) { Text(if (fa) "بارگذاری فایل" else "Upload file") }
                OutlinedButton(
                    onClick = { scope.launch {
                        cloudLoading = true
                        val result = withContext(Dispatchers.IO) {
                            CloudStorageRepository.listFiles(accessToken, userId)
                        }
                        val quota = withContext(Dispatchers.IO) {
                            CloudStorageRepository.getQuota(accessToken)
                        }
                        cloudFiles = result.value.orEmpty()
                        cloudQuota = quota.value
                        cloudStatus = result.error ?: quota.error.orEmpty()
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
            if (fa) "دسترسی‌ها و نحوه نگهداری داده‌ها" else "Access and data handling",
            "◇", palette
        ) { privacyExpanded = !privacyExpanded }
        if (privacyExpanded) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)
                    .background(palette.surface, RoundedCornerShape(13.dp)).padding(13.dp)
            ) {
                Text(
                    if (fa) "اطلاعات حریم خصوصی NIGHTHEX" else "NIGHTHEX privacy information",
                    color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(9.dp))
                val privacyItems = if (fa) listOf(
                    "پروفایل: اطلاعات نمایشی حساب برای کاربران فعال قابل مشاهده است.",
                    "نشست‌ها: تعداد دستگاه‌های متصل محدود نیست؛ از بخش دستگاه‌های متصل می‌توان دسترسی هر دستگاه را لغو کرد. نشست‌های غیرفعال پس از ۳۰ روز پاک می‌شوند.",
                    "قفل برنامه: قفل محلی با سازوکار امنیتی خود گوشی کار می‌کند و جایگزین رمز حساب نیست.",
                    "اعلان‌ها: اعلان عمومی ارسال می‌شود و متن پیام در اعلان قرار نمی‌گیرد.",
                    "پاک‌سازی: پیام‌های روزانه طبق زمان‌بندی نیمه‌شب تهران پاک می‌شوند؛ این زمان‌بندی به معنی حذف فوری فایل‌های فضای ابری نیست.",
                    "تصویر صفحه: برنامه عمداً اسکرین‌شات پیام‌ها را مسدود نمی‌کند.",
                    "حذف حساب: گزینه حذف کامل حساب و همه داده‌ها هنوز در برنامه ارائه نشده است."
                ) else listOf(
                    "Profile: account display information is visible to active users.",
                    "Sessions: there is no device-count limit; revoke any device from Trusted devices. Inactive sessions are cleaned up after 30 days.",
                    "App lock: the local lock uses the device's security mechanism and does not replace your account password.",
                    "Notifications: generic alerts are sent without message text.",
                    "Cleanup: daily messages are purged according to Tehran midnight scheduling; this does not mean cloud files are immediately deleted.",
                    "Screenshots: the app intentionally does not block screenshots of messages.",
                    "Account deletion: full account and data deletion is not yet available in the app."
                )
                privacyItems.forEach { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        Text("•", color = palette.accent, fontSize = 13.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(item, color = palette.muted, fontSize = 10.sp, lineHeight = 16.sp)
                    }
                }
            }
        }
        Button(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = palette.card)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Filled.ExitToApp, contentDescription = if (fa) "خروج از حساب" else "Sign out",
                    tint = Color.White, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(9.dp))
                Text(if (fa) "خروج از حساب" else "Sign out", color = Color.White,
                    fontWeight = FontWeight.SemiBold)
            }
        }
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
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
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
        Icon(
            imageVector = Icons.Filled.ArrowBack,
            contentDescription = null,
            tint = palette.muted,
            modifier = Modifier.size(20.dp).graphicsLayer {
                rotationY = if (isRtl) 0f else 180f
            }
        )
    }
}
