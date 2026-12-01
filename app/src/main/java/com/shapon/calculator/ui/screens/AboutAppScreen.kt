package com.shapon.calculator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.BuildConfig
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.KeyValueRow
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun AboutAppScreen(
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "About App",
            subtitle = "CALCULATOR — Local WiFi Screen Share Pro",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard {
                Text("CALCULATOR", color = WhiteText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Developer: SHAPON", color = BlueAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Package Name", BuildConfig.APPLICATION_ID)
                KeyValueRow("Version", BuildConfig.VERSION_NAME)
                KeyValueRow("Target Android", "Android 8.0+ (API 26–35)")
                KeyValueRow("UI Stack", "Kotlin + Jetpack Compose + Material 3")
            }

            SectionCard {
                Text("Explicit Consent & Privacy Policy", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• The calculator operates 100% offline with zero network dependency.\n" +
                        "• Screen sharing is clearly disclosed, PIN-protected by the app owner, and requires fresh Android MediaProjection consent before every capture session.\n" +
                        "• A persistent foreground notification with an immediate Stop button is always displayed while sharing or monitoring.\n" +
                        "• Receivers cannot view a sender's screen until the sender explicitly taps Approve.\n" +
                        "• All streaming stays strictly on your local WiFi or Mobile Hotspot network—no cloud servers or hidden telemetry.",
                    color = SecondaryText,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
