package com.shapon.calculator.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.CalcPadButton
import com.shapon.calculator.ui.components.PrimaryBlueButton
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.BlueSurfaceTint
import com.shapon.calculator.ui.theme.DangerRed
import com.shapon.calculator.ui.theme.DarkOutline
import com.shapon.calculator.ui.theme.DarkSurface
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun ScreenShareAccessScreen(
    app: CalculatorApp,
    onBack: () -> Unit,
    onUnlocked: () -> Unit
) {
    val pinConfigured by app.preferences.pinConfigured.collectAsState()
    var enteredPin by remember { mutableStateOf("") }
    var firstSetupPin by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val titleText = when {
        !pinConfigured && firstSetupPin == null -> "Create Screen Share PIN"
        !pinConfigured && firstSetupPin != null -> "Confirm Your PIN"
        else -> "Enter Screen Share PIN"
    }

    val subtitleText = when {
        !pinConfigured && firstSetupPin == null -> "Set a 4–6 digit PIN to protect Local Screen Share access."
        !pinConfigured && firstSetupPin != null -> "Re-enter the same PIN to save it securely."
        else -> "Owner PIN verification required for Local WiFi Screen Share."
    }

    fun submitDigit(d: String) {
        if (enteredPin.length >= 6) return
        errorText = null
        val candidate = enteredPin + d
        enteredPin = candidate

        // Auto-submit a valid saved PIN as soon as its final digit is entered.
        // If the PIN is 4 or 5 digits and does not match, keep accepting digits
        // so a 5/6-digit PIN can still be entered without a premature failure.
        if (pinConfigured && candidate.length in 4..6 && app.preferences.verifyPin(candidate)) {
            enteredPin = ""
            onUnlocked()
            return
        }

        // During PIN confirmation, auto-finish as soon as the exact saved-length
        // confirmation matches the first entry.
        if (!pinConfigured && firstSetupPin != null && candidate == firstSetupPin) {
            app.preferences.setPin(candidate)
            enteredPin = ""
            firstSetupPin = null
            onUnlocked()
            return
        }

        if (pinConfigured && candidate.length == 6) {
            errorText = "Incorrect PIN. Access denied."
            enteredPin = ""
        }
    }

    fun submitAction() {
        if (enteredPin.length < 4) {
            errorText = "PIN must be at least 4 digits."
            return
        }
        if (!pinConfigured) {
            if (firstSetupPin == null) {
                firstSetupPin = enteredPin
                enteredPin = ""
            } else if (firstSetupPin == enteredPin) {
                app.preferences.setPin(enteredPin)
                enteredPin = ""
                firstSetupPin = null
                onUnlocked()
            } else {
                errorText = "PINs did not match. Please try again."
                firstSetupPin = null
                enteredPin = ""
            }
        } else {
            if (app.preferences.verifyPin(enteredPin)) {
                enteredPin = ""
                onUnlocked()
            } else {
                errorText = "Incorrect PIN. Access denied."
                enteredPin = ""
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Screen Share Access",
            subtitle = "Local WiFi Screen Share Pro",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Clear, honest disclosure banner
            SectionCard(containerColor = BlueSurfaceTint, borderColor = BlueAccent.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = BlueAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Transparent Screen Sharing Disclosure",
                        color = WhiteText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "This section enables local WiFi / Hotspot screen sharing between two authorized devices. Every capture session requires Android MediaProjection consent, shows a persistent notification, and requires explicit Sender approval.",
                    color = SecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }

            // PIN Dots & Prompt
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(DarkSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = BlueAccent)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = titleText,
                    color = WhiteText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitleText,
                    color = SecondaryText,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (i in 0 until 6) {
                        val filled = i < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(if (filled) BlueAccent else DarkSurfaceElevated)
                                .border(
                                    1.dp,
                                    if (filled) BlueAccent else DarkOutline,
                                    CircleShape
                                )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (errorText != null) {
                    Text(text = errorText!!, color = DangerRed, fontSize = 13.sp)
                } else {
                    Text(text = "${enteredPin.length}/6 digits", color = SecondaryText, fontSize = 12.sp)
                }
            }

            // Numeric PIN Keypad
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { digit ->
                            CalcPadButton(
                                label = digit,
                                onClick = { submitDigit(digit) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp),
                                containerColor = DarkSurface,
                                fontSize = 22.sp,
                                cornerRadius = 18.dp
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CalcPadButton(
                        label = "CLR",
                        onClick = {
                            enteredPin = ""
                            errorText = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        containerColor = DarkSurfaceElevated,
                        contentColor = SecondaryText,
                        fontSize = 15.sp,
                        cornerRadius = 18.dp
                    )
                    CalcPadButton(
                        label = "0",
                        onClick = { submitDigit("0") },
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        containerColor = DarkSurface,
                        fontSize = 22.sp,
                        cornerRadius = 18.dp
                    )
                    CalcPadButton(
                        label = "DEL",
                        onClick = {
                            if (enteredPin.isNotEmpty()) {
                                enteredPin = enteredPin.dropLast(1)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                        containerColor = DarkSurfaceElevated,
                        contentColor = WhiteText,
                        fontSize = 15.sp,
                        cornerRadius = 18.dp
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                PrimaryBlueButton(
                    text = if (!pinConfigured && firstSetupPin == null) "Continue" else if (!pinConfigured) "Save PIN & Enter" else "Unlock Screen Share",
                    onClick = { submitAction() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enteredPin.length >= 4
                )
            }
        }
    }
}
