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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Black = Color(0xFF171A18)
private val Green = Color(0xFF292F27)
private val Olive = Color(0xFF414A38)
private val LightGreen = Color(0xFFA4AE91)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("nighthex", MODE_PRIVATE)

        setContent {
            var language by remember {
                mutableStateOf(prefs.getString("language", "fa") ?: "fa")
            }

            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Black,
                    surface = Green,
                    primary = LightGreen
                )
            ) {
                NighthexScreen(
                    language = language,
                    onLanguageChange = {
                        language = it
                        prefs.edit().putString("language", it).apply()
                    }
                )
            }
        }
    }
}

@Composable
fun NighthexScreen(
    language: String,
    onLanguageChange: (String) -> Unit
) {
    val fa = language == "fa"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Black)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            "NIGHTHEX",
            color = LightGreen,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black
        )

        Text(
            "PRIVATE NETWORK",
            color = LightGreen,
            fontSize = 11.sp,
            letterSpacing = 3.sp
        )

        HorizontalDivider(color = Olive)

        Text(
            if (fa) "خوش آمدی" else "WELCOME",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            if (fa) "شبکه خصوصی NIGHTHEX" else "NIGHTHEX PRIVATE NETWORK",
            color = LightGreen
        )

        Spacer(Modifier.height(10.dp))

        Text(
            if (fa) "تنظیمات زبان" else "LANGUAGE SETTINGS",
            color = LightGreen,
            fontSize = 14.sp
        )

        LanguageButton(
            "🇮🇷  فارسی",
            language == "fa"
        ) { onLanguageChange("fa") }

        LanguageButton(
            "🇬🇧  English",
            language == "en"
        ) { onLanguageChange("en") }

        Spacer(Modifier.weight(1f))

        Text(
            "NIGHTHEX • VERSION 1.0",
            color = LightGreen,
            fontSize = 11.sp
        )
    }
}

@Composable
fun LanguageButton(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        color = if (selected) Olive else Green,
        shape = RoundedCornerShape(14.dp),
        border = if (selected)
            androidx.compose.foundation.BorderStroke(1.dp, LightGreen)
        else null
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = Color.White,
                fontSize = 17.sp
            )

            if (selected) {
                Text("✓", color = LightGreen)
            }
        }
    }
}
