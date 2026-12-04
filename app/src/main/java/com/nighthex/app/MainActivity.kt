
package com.nighthex.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

private val Black = Color(0xFF171A18)
private val Green = Color(0xFF292F27)
private val Olive = Color(0xFF414A38)
private val LightGreen = Color(0xFFA4AE91)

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
                if (authState.authenticated) {
                    authState.refreshToken?.let { SessionStore.save(this@MainActivity, it) }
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
            val language = if (authState.authenticated) {
                authState.accountLanguage
            } else {
                preferredLanguage
            }

            NighthexApp(
                language = language,
                onLanguageChange = { selected ->
                    if (authState.authenticated) {
                        authViewModel.changeLanguage(selected)
                    } else {
                        preferredLanguage = selected
                        prefs.edit().putString("language", selected).apply()
                    }
                },
                isAuthenticated = authState.authenticated,
                onAuthenticated = {},
                authViewModel = authViewModel,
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
    isAuthenticated: Boolean,
    onAuthenticated: () -> Unit,
    authViewModel: AuthViewModel,
    onSignOut: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val fa = language == "fa"

    CompositionLocalProvider(
        LocalLayoutDirection provides
            if (fa) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                background = Black,
                surface = Green,
                primary = LightGreen,
                secondary = Olive
            )
        ) {
            if (!isAuthenticated) {
                AuthScreen(
                    onAuthenticated = onAuthenticated,
                    authViewModel = authViewModel,
                    language = language
                )
            } else {
                Scaffold(
                    containerColor = Black,
                    bottomBar = {
                        NavigationBar(
                            containerColor = Green,
                            contentColor = LightGreen
                        ) {
                            val items = if (fa) {
                                listOf(
                                    Triple("⌂", "خانه", 0),
                                    Triple("✉", "پیام‌ها", 1),
                                    Triple("♙", "اعضا", 2),
                                    Triple("▤", "کانال‌ها", 3),
                                    Triple("⚙", "تنظیمات", 4)
                                )
                            } else {
                                listOf(
                                    Triple("⌂", "Home", 0),
                                    Triple("✉", "Chats", 1),
                                    Triple("♙", "Members", 2),
                                    Triple("▤", "Channels", 3),
                                    Triple("⚙", "Settings", 4)
                                )
                            }

                            items.forEach { item ->
                                NavigationBarItem(
                                    selected = selectedTab == item.third,
                                    onClick = {
                                        selectedTab = item.third
                                    },
                                    icon = {
                                        Text(
                                            item.first,
                                            fontSize = 23.sp
                                        )
                                    },
                                    label = {
                                        Text(
                                            item.second,
                                            fontSize = 10.sp
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = LightGreen,
                                        selectedTextColor = LightGreen,
                                        indicatorColor = Olive,
                                        unselectedIconColor = Color.Gray,
                                        unselectedTextColor = Color.Gray
                                    )
                                )
                            }
                        }
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .background(Black)
                    ) {
                        TopHeader(fa)

                        when (selectedTab) {
                            0 -> HomeScreen(fa)
                            1 -> MessagesScreen(fa)
                            2 -> MembersScreen(fa)
                            3 -> ChannelsScreen(fa)
                            4 -> SettingsScreen(
                                language = language,
                                onLanguageChange = onLanguageChange,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TopHeader(fa: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                "NIGHTHEX",
                color = LightGreen,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            Text(
                "PRIVATE NETWORK",
                color = LightGreen.copy(alpha = 0.65f),
                fontSize = 9.sp,
                letterSpacing = 3.sp
            )
        }

        Text(
            "N",
            color = LightGreen,
            fontSize = 28.sp
        )
    }

    HorizontalDivider(
        color = Olive.copy(alpha = 0.6f)
    )
}

@Composable
fun PageTitle(title: String, subtitle: String) {
    Column(
        modifier = Modifier.padding(
            horizontal = 20.dp,
            vertical = 22.dp
        ),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            title,
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            subtitle,
            color = LightGreen,
            fontSize = 12.sp
        )
    }
}

@Composable
fun NightCard(
    title: String,
    description: String,
    symbol: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 6.dp)
            .background(Green, RoundedCornerShape(15.dp))
            .padding(17.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            symbol,
            color = LightGreen,
            fontSize = 25.sp
        )

        Spacer(Modifier.width(15.dp))

        Column {
            Text(
                title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(5.dp))
            Text(
                description,
                color = LightGreen,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun HomeScreen(fa: Boolean) {
    Column {
        PageTitle(
            if (fa) "خوش آمدی" else "WELCOME BACK",
            if (fa) "به شبکه خصوصی NIGHTHEX خوش آمدی"
            else "Welcome to your private network"
        )

        NightCard(
            if (fa) "شبکه خصوصی تو" else "Your private network",
            if (fa) "محیط اختصاصی ارتباطات تو"
            else "Your personal communication space",
            "N"
        )

        Spacer(Modifier.height(12.dp))

        NightCard(
            if (fa) "پیام‌های تو" else "Your messages",
            if (fa) "گفتگوهای خصوصی در یک مکان"
            else "Your private conversations in one place",
            "✉"
        )

        NightCard(
            if (fa) "اعضای شبکه" else "Network members",
            if (fa) "اعضای NIGHTHEX را پیدا کن"
            else "Discover NIGHTHEX members",
            "♙"
        )

        NightCard(
            if (fa) "کانال‌ها" else "Channels",
            if (fa) "دنبال کردن کانال‌های مورد علاقه"
            else "Follow your favorite channels",
            "▤"
        )

        Spacer(Modifier.weight(1f))

        Text(
            "NIGHTHEX • PRIVATE NETWORK",
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(18.dp),
            color = LightGreen.copy(alpha = 0.6f),
            fontSize = 10.sp
        )
    }
}

@Composable
fun MessagesScreen(fa: Boolean) {
    Column {
        PageTitle(
            if (fa) "پیام‌ها" else "MESSAGES",
            if (fa) "گفتگوهای خصوصی و گروهی"
            else "Private and group conversations"
        )

        NightCard(
            if (fa) "پیام خصوصی جدید" else "New private chat",
            if (fa) "شروع گفتگو با یک عضو"
            else "Start a conversation with a member",
            "✉"
        )

        NightCard(
            if (fa) "گروه‌های من" else "My groups",
            if (fa) "گفتگوهای گروهی NIGHTHEX"
            else "Your NIGHTHEX group conversations",
            "♧"
        )

        NightCard(
            if (fa) "پیام‌های ذخیره‌شده" else "Saved messages",
            if (fa) "پیام‌های مهم خودت را نگه دار"
            else "Keep your important messages",
            "☆"
        )
    }
}

@Composable
fun MembersScreen(fa: Boolean) {
    Column {
        PageTitle(
            if (fa) "اعضای NIGHTHEX" else "NETWORK MEMBERS",
            if (fa) "اعضای شبکه را کشف کن"
            else "Discover people in your network"
        )

        NightCard(
            if (fa) "جستجوی اعضا" else "Find members",
            if (fa) "پیدا کردن کاربران NIGHTHEX"
            else "Search NIGHTHEX users",
            "⌕"
        )

        NightCard(
            if (fa) "دوستان من" else "My friends",
            if (fa) "فهرست دوستان و ارتباطات"
            else "Your friends and connections",
            "♙"
        )

        NightCard(
            if (fa) "درخواست‌های عضویت" else "Requests",
            if (fa) "درخواست‌های ارتباطی"
            else "Connection requests",
            "＋"
        )
    }
}

@Composable
fun ChannelsScreen(fa: Boolean) {
    Column {
        PageTitle(
            if (fa) "کانال‌ها" else "CHANNELS",
            if (fa) "دنیای کانال‌های NIGHTHEX"
            else "Explore NIGHTHEX channels"
        )

        NightCard(
            if (fa) "کانال‌های دنبال‌شده" else "Following",
            if (fa) "کانال‌هایی که دنبال می‌کنی"
            else "Channels you follow",
            "▤"
        )

        NightCard(
            if (fa) "کشف کانال‌ها" else "Discover channels",
            if (fa) "کانال‌های جدید را پیدا کن"
            else "Find new channels",
            "⌕"
        )

        NightCard(
            if (fa) "ساخت کانال" else "Create channel",
            if (fa) "کانال اختصاصی خودت را بساز"
            else "Create your own channel",
            "＋"
        )
    }
}

@Composable
fun SettingsScreen(
    language: String,
    onLanguageChange: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val fa = language == "fa"

    Column {
        PageTitle(
            if (fa) "تنظیمات" else "SETTINGS",
            if (fa) "شخصی‌سازی NIGHTHEX"
            else "Customize your NIGHTHEX"
        )

        Text(
            if (fa) "زبان برنامه" else "APP LANGUAGE",
            modifier = Modifier.padding(
                horizontal = 22.dp,
                vertical = 12.dp
            ),
            color = LightGreen,
            fontSize = 13.sp
        )

        LanguageOption(
            "🇮🇷  فارسی",
            language == "fa"
        ) {
            onLanguageChange("fa")
        }

        LanguageOption(
            "🇬🇧  English",
            language == "en"
        ) {
            onLanguageChange("en")
        }

        Spacer(Modifier.height(18.dp))

        NightCard(
            if (fa) "حریم خصوصی" else "Privacy",
            if (fa) "تنظیمات امنیت و حریم خصوصی"
            else "Security and privacy settings",
            "♧"
        )

        NightCard(
            if (fa) "حساب کاربری" else "Account",
            if (fa) "مدیریت حساب NIGHTHEX"
            else "Manage your NIGHTHEX account",
            "♙"
        )

        NightCard(
            if (fa) "درباره NIGHTHEX" else "About NIGHTHEX",
            "VERSION 1.0",
            "N"
        )
        Button(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Olive,
                contentColor = Color.White
            )
        ) {
            Text(if (fa) "خروج از حساب" else "Sign out")
        }

    }
}

@Composable
fun LanguageOption(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 5.dp)
            .background(
                if (selected) Olive else Green,
                RoundedCornerShape(13.dp)
            )
            .clickable { onClick() }
            .padding(17.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            color = Color.White,
            fontSize = 16.sp
        )

        if (selected) {
            Text(
                "✓",
                color = LightGreen,
                fontSize = 20.sp
            )
        }
    }
}
