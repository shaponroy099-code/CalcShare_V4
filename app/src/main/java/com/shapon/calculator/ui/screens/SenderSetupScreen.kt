package com.shapon.calculator.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.NetworkAvailabilityStatus
import com.shapon.calculator.data.ShareConnectionStatus
import com.shapon.calculator.data.ShareMode
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.DangerActionButton
import com.shapon.calculator.ui.components.KeyValueRow
import com.shapon.calculator.ui.components.PrimaryBlueButton
import com.shapon.calculator.ui.components.SecondaryDarkButton
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.components.StatusDotLabel
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.BlueSurfaceTint
import com.shapon.calculator.ui.theme.DangerRed
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WarningAmber
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun SenderSetupScreen(
    app: CalculatorApp,
    onBack: () -> Unit,
    onStartScreenShare: () -> Unit,
    onStopScreenShare: () -> Unit,
    onOpenVideoQuality: () -> Unit,
    onOpenNetworkInfo: () -> Unit
) {
    val netSnap by app.networkMonitor.snapshot.collectAsState()
    val shareState by app.screenShareManager.state.collectAsState()
    val netCfg by app.preferences.networkSettings.collectAsState()
    val videoCfg by app.preferences.videoSettings.collectAsState()

    val isSharing = shareState.mode == ShareMode.SENDER &&
        (shareState.status == ShareConnectionStatus.ACTIVE || shareState.status == ShareConnectionStatus.LISTENING)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Screen Sender Mode",
            subtitle = "Share this screen over local WiFi or Hotspot",
            onBack = onBack,
            actions = {
                IconButton(onClick = { app.networkMonitor.refreshSnapshot() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh IP", tint = WhiteText)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Connection & IP Card
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sender Endpoint", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    StatusDotLabel(
                        label = shareState.status.label,
                        dotColor = when (shareState.status) {
                            ShareConnectionStatus.ACTIVE -> SuccessGreen
                            ShareConnectionStatus.LISTENING -> BlueAccent
                            ShareConnectionStatus.ERROR, ShareConnectionStatus.DISCONNECTED -> DangerRed
                            else -> SecondaryText
                        }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Network Type", netSnap.networkType.label)
                KeyValueRow("Local IP Address", netSnap.localIp, valueColor = BlueAccent)
                KeyValueRow("Connection Port", netCfg.serverPort.toString(), valueColor = BlueAccent)
                KeyValueRow("Status", shareState.statusMessage)
                if (isSharing) {
                    KeyValueRow(
                        "Live Stream",
                        "${shareState.telemetry.activeWidth}×${shareState.telemetry.activeHeight} • ${shareState.telemetry.activeFps} FPS • ${shareState.telemetry.activeBitrateBps / 1000} Kbps"
                    )
                } else {
                    KeyValueRow(
                        "Configured Quality",
                        "${videoCfg.resolution.label} • ${videoCfg.targetFps.label} • ${videoCfg.targetBitrate.label}"
                    )
                }
            }

            // Error / Disconnection warning
            AnimatedVisibility(visible = shareState.errorMessage != null) {
                SectionCard(
                    containerColor = DangerRed.copy(alpha = 0.14f),
                    borderColor = DangerRed.copy(alpha = 0.5f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = DangerRed)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = shareState.errorMessage ?: "",
                            color = WhiteText,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Hardware 60fps / adaptive notice
            val notice = shareState.telemetry.adaptiveNotice ?: shareState.capabilityReport?.noticeMessage
            AnimatedVisibility(visible = !notice.isNullOrBlank()) {
                SectionCard(
                    containerColor = WarningAmber.copy(alpha = 0.12f),
                    borderColor = WarningAmber.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = notice.orEmpty(),
                        color = WhiteText,
                        fontSize = 13.sp
                    )
                }
            }

            // Explicit MediaProjection Start / Stop
            SectionCard(containerColor = BlueSurfaceTint, borderColor = BlueAccent.copy(alpha = 0.4f)) {
                Text(
                    text = "Android Screen Capture Authorization",
                    color = WhiteText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Starting a session requests fresh Android MediaProjection permission and runs a visible foreground notification. Receivers still require your explicit approval below.",
                    color = SecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (isSharing) {
                    DangerActionButton(
                        text = "Stop Screen Sharing",
                        onClick = onStopScreenShare,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Stop
                    )
                } else {
                    PrimaryBlueButton(
                        text = "Start Screen Sharing",
                        onClick = onStartScreenShare,
                        enabled = netSnap.status == NetworkAvailabilityStatus.CONNECTED,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Cast
                    )
                    if (netSnap.status != NetworkAvailabilityStatus.CONNECTED) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Connect to WiFi or enable Android Hotspot to start sharing.",
                            color = WarningAmber,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Pending Approval Requests (Explicit Sender Approval Gate!)
            SectionCard {
                Text(
                    text = "Pending Approval Requests (${shareState.pendingApprovals.size})",
                    color = WhiteText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (shareState.pendingApprovals.isEmpty()) {
                    Text(
                        text = "No pending receiver requests. When another phone enters ${netSnap.localIp}:${netCfg.serverPort}, approve it here.",
                        color = SecondaryText,
                        fontSize = 12.sp
                    )
                } else {
                    shareState.pendingApprovals.forEach { req ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .background(DarkSurfaceElevated, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(req.deviceName, color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("IP: ${req.remoteIp}", color = SecondaryText, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { app.screenShareManager.approveClient(req.clientId) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = BlackBackground)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Approve", fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { app.screenShareManager.rejectClient(req.clientId) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = WhiteText)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reject", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Connected Receivers
            SectionCard {
                Text(
                    text = "Connected Receiver Devices (${shareState.connectedReceivers.size})",
                    color = WhiteText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (shareState.connectedReceivers.isEmpty()) {
                    Text("No receivers currently viewing.", color = SecondaryText, fontSize = 12.sp)
                } else {
                    shareState.connectedReceivers.forEach { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .background(DarkSurfaceElevated, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.deviceName, color = WhiteText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${dev.remoteIp} • ${dev.bytesSent / 1024} KB sent",
                                    color = SecondaryText,
                                    fontSize = 12.sp
                                )
                            }
                            Button(
                                onClick = { app.screenShareManager.disconnectClient(dev.clientId) },
                                colors = ButtonDefaults.buttonColors(containerColor = DangerRed, contentColor = WhiteText)
                            ) {
                                Text("Disconnect", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryDarkButton(
                    text = "Video Quality",
                    onClick = onOpenVideoQuality,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.HighQuality
                )
                SecondaryDarkButton(
                    text = "Network Info",
                    onClick = onOpenNetworkInfo,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Router
                )
            }
        }
    }
}
