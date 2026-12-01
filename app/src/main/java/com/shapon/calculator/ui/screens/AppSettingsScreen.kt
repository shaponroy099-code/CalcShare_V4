package com.shapon.calculator.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.AngleUnit
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.PrimaryBlueButton
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.components.SettingSwitchRow
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.DangerRed
import com.shapon.calculator.ui.theme.DarkOutline
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun AppSettingsScreen(
    app: CalculatorApp,
    onBack: () -> Unit,
    onOpenScreenShare: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onOpenVideoQuality: () -> Unit,
    onOpenNetworkInfo: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    val calcSettings by app.preferences.calculatorSettings.collectAsState()
    val pinConfigured by app.preferences.pinConfigured.collectAsState()

    var deviceName by remember { mutableStateOf(app.preferences.getDeviceName()) }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var pinFeedback by remember { mutableStateOf<String?>(null) }
    var pinIsError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "App Settings",
            subtitle = "CALCULATOR • by SHAPON",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Calculator Settings
            SectionCard {
                Text("Calculator Preferences", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))

                SettingSwitchRow(
                    title = "Button Haptic Feedback",
                    subtitle = "Vibrate subtly when tapping calculator keys.",
                    checked = calcSettings.hapticsEnabled,
                    onCheckedChange = { v ->
                        app.preferences.updateCalculatorSettings { it.copy(hapticsEnabled = v) }
                    }
                )

                SettingSwitchRow(
                    title = "Auto-Copy on Equals (=)",
                    subtitle = "Copy evaluated result to clipboard automatically.",
                    checked = calcSettings.autoCopyOnEquals,
                    onCheckedChange = { v ->
                        app.preferences.updateCalculatorSettings { it.copy(autoCopyOnEquals = v) }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text("Default Angle Unit", color = SecondaryText, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AngleUnit.entries.forEach { unit ->
                        SelectableOptionTile(
                            label = unit.label,
                            selected = calcSettings.angleUnit == unit,
                            onClick = { app.preferences.updateCalculatorSettings { it.copy(angleUnit = unit) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Decimal Precision", color = SecondaryText, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(6, 8, 10, 12).forEach { prec ->
                        SelectableOptionTile(
                            label = "$prec digits",
                            selected = calcSettings.decimalPrecision == prec,
                            onClick = { app.preferences.updateCalculatorSettings { it.copy(decimalPrecision = prec) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Device Identity
            SectionCard {
                Text("Device Identity (Local Network)", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    label = { Text("Device Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BlueAccent,
                        unfocusedBorderColor = DarkOutline,
                        focusedTextColor = WhiteText,
                        unfocusedTextColor = WhiteText
                    )
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryBlueButton(
                    text = "Save Device Name",
                    onClick = {
                        app.preferences.setDeviceName(deviceName)
                        Toast.makeText(context, "Device name saved", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Owner PIN Management
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LockReset, contentDescription = null, tint = BlueAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (pinConfigured) "Change Screen Share PIN" else "Set Screen Share PIN",
                        color = WhiteText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (pinConfigured) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { currentPin = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("Current PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BlueAccent,
                            unfocusedBorderColor = DarkOutline,
                            focusedTextColor = WhiteText,
                            unfocusedTextColor = WhiteText
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("New PIN (4–6 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BlueAccent,
                        unfocusedBorderColor = DarkOutline,
                        focusedTextColor = WhiteText,
                        unfocusedTextColor = WhiteText
                    )
                )
                if (pinFeedback != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = pinFeedback!!,
                        color = if (pinIsError) DangerRed else BlueAccent,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                PrimaryBlueButton(
                    text = if (pinConfigured) "Update Owner PIN" else "Save Owner PIN",
                    onClick = {
                        if (newPin.length < 4) {
                            pinIsError = true
                            pinFeedback = "New PIN must be at least 4 digits."
                            return@PrimaryBlueButton
                        }
                        if (pinConfigured && !app.preferences.verifyPin(currentPin)) {
                            pinIsError = true
                            pinFeedback = "Current PIN is incorrect."
                            return@PrimaryBlueButton
                        }
                        app.preferences.setPin(newPin)
                        currentPin = ""
                        newPin = ""
                        pinIsError = false
                        pinFeedback = "Screen Share PIN updated."
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Quick Navigation
            SectionCard {
                SettingsLinkRow(Icons.Rounded.Cast, "Screen Share Access", onOpenScreenShare)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsLinkRow(Icons.Rounded.Tune, "Network Settings", onOpenNetworkSettings)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsLinkRow(Icons.Rounded.HighQuality, "Video Quality Settings", onOpenVideoQuality)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsLinkRow(Icons.Rounded.Router, "Network Information", onOpenNetworkInfo)
                Spacer(modifier = Modifier.height(8.dp))
                SettingsLinkRow(Icons.Rounded.Info, "About CALCULATOR", onOpenAbout)
            }
        }
    }
}

@Composable
private fun SettingsLinkRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DarkSurfaceElevated)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = BlueAccent)
        Spacer(modifier = Modifier.width(12.dp))
        Text(title, color = WhiteText, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = SecondaryText)
    }
}
