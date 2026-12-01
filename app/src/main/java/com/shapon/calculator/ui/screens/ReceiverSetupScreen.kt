package com.shapon.calculator.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.ShareConnectionStatus
import com.shapon.calculator.data.ShareMode
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.DangerActionButton
import com.shapon.calculator.ui.components.PrimaryBlueButton
import com.shapon.calculator.ui.components.SecondaryDarkButton
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.components.StatusDotLabel
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.DangerRed
import com.shapon.calculator.ui.theme.DarkOutline
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WarningAmber
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun ReceiverSetupScreen(
    app: CalculatorApp,
    onBack: () -> Unit,
    onOpenLiveViewer: () -> Unit
) {
    val shareState by app.screenShareManager.state.collectAsState()
    val discovered by app.screenShareManager.nsdManager.discoveredDevices.collectAsState()
    val isDiscovering by app.screenShareManager.nsdManager.isDiscovering.collectAsState()
    val pairedDevices by app.preferences.pairedDevices.collectAsState()

    var ipText by remember { mutableStateOf(app.preferences.getLastReceiverIp()) }
    var portText by remember { mutableStateOf(app.preferences.getLastReceiverPort().toString()) }

    DisposableEffect(Unit) {
        app.screenShareManager.nsdManager.startDiscovery()
        onDispose {
            app.screenShareManager.nsdManager.stopDiscovery()
        }
    }

    LaunchedEffect(shareState.mode, shareState.status) {
        if (shareState.mode == ShareMode.RECEIVER && shareState.status == ShareConnectionStatus.ACTIVE) {
            onOpenLiveViewer()
        }
    }

    val isConnectedOrConnecting = shareState.mode == ShareMode.RECEIVER && (
        shareState.status == ShareConnectionStatus.CONNECTING ||
            shareState.status == ShareConnectionStatus.PENDING_APPROVAL ||
            shareState.status == ShareConnectionStatus.ACTIVE
        )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Screen Receiver Mode",
            subtitle = "Connect to another phone on same WiFi/Hotspot",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Connection Status & Error
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Connection Status", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    StatusDotLabel(
                        label = shareState.status.label,
                        dotColor = when (shareState.status) {
                            ShareConnectionStatus.ACTIVE -> SuccessGreen
                            ShareConnectionStatus.PENDING_APPROVAL, ShareConnectionStatus.CONNECTING -> WarningAmber
                            ShareConnectionStatus.ERROR, ShareConnectionStatus.DISCONNECTED -> DangerRed
                            else -> SecondaryText
                        }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = shareState.statusMessage, color = SecondaryText, fontSize = 13.sp)
            }

            AnimatedVisibility(visible = shareState.errorMessage != null) {
                SectionCard(
                    containerColor = DangerRed.copy(alpha = 0.14f),
                    borderColor = DangerRed.copy(alpha = 0.5f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = DangerRed)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(shareState.errorMessage.orEmpty(), color = WhiteText, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Manual IP & Port Entry
            SectionCard {
                Text("Manual IP & Port Entry", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = ipText,
                    onValueChange = { ipText = it.trim() },
                    label = { Text("Sender IP Address (e.g. 192.168.1.25)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BlueAccent,
                        unfocusedBorderColor = DarkOutline,
                        focusedTextColor = WhiteText,
                        unfocusedTextColor = WhiteText,
                        focusedLabelColor = BlueAccent,
                        unfocusedLabelColor = SecondaryText
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Port (Default 8989)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BlueAccent,
                        unfocusedBorderColor = DarkOutline,
                        focusedTextColor = WhiteText,
                        unfocusedTextColor = WhiteText,
                        focusedLabelColor = BlueAccent,
                        unfocusedLabelColor = SecondaryText
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryBlueButton(
                        text = "Connect",
                        onClick = {
                            val p = portText.toIntOrNull()?.coerceIn(1024, 65535) ?: 8989
                            app.screenShareManager.connectToSender(ipText, p)
                        },
                        enabled = ipText.isNotBlank() && !isConnectedOrConnecting,
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.CastConnected
                    )
                    DangerActionButton(
                        text = "Disconnect",
                        onClick = { app.screenShareManager.disconnectReceiver() },
                        enabled = isConnectedOrConnecting,
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Close
                    )
                }

                if (shareState.mode == ShareMode.RECEIVER && shareState.status == ShareConnectionStatus.ACTIVE) {
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryBlueButton(
                        text = "Open Live Screen Viewer",
                        onClick = onOpenLiveViewer,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Fullscreen
                    )
                }
            }

            // Local NSD Discovery
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Devices, contentDescription = null, tint = BlueAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Local Network Discovery", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    SecondaryDarkButton(
                        text = if (isDiscovering) "Scanning..." else "Scan",
                        onClick = {
                            if (isDiscovering) app.screenShareManager.nsdManager.stopDiscovery()
                            else app.screenShareManager.nsdManager.startDiscovery()
                        },
                        icon = Icons.Rounded.Search
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (discovered.isEmpty()) {
                    Text(
                        text = "No active senders discovered via mDNS yet. You can still enter the Sender's IP and Port manually above.",
                        color = SecondaryText,
                        fontSize = 12.sp
                    )
                } else {
                    discovered.forEach { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(DarkSurfaceElevated)
                                .clickable {
                                    ipText = dev.hostIp
                                    portText = dev.port.toString()
                                    app.screenShareManager.connectToSender(dev.hostIp, dev.port)
                                }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(dev.serviceName, color = WhiteText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("${dev.hostIp}:${dev.port}", color = BlueAccent, fontSize = 12.sp)
                            }
                            Text("Connect", color = BlueAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Previously Paired Devices
            if (pairedDevices.isNotEmpty()) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = BlueAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Previously Paired Devices", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    pairedDevices.forEach { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(DarkSurfaceElevated)
                                .clickable {
                                    ipText = dev.ipAddress
                                    portText = dev.port.toString()
                                    app.screenShareManager.connectToSender(dev.ipAddress, dev.port)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.deviceName, color = WhiteText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text("${dev.ipAddress}:${dev.port}", color = SecondaryText, fontSize = 12.sp)
                            }
                            Text("Reconnect", color = BlueAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            IconButton(
                                onClick = { app.preferences.removePairedDevice(dev.ipAddress, dev.port) }
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = SecondaryText)
                            }
                        }
                    }
                }
            }
        }
    }
}
