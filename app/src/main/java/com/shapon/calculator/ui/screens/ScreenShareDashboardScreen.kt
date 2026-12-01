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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Phonelink
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.NetworkAvailabilityStatus
import com.shapon.calculator.data.ShareConnectionStatus
import com.shapon.calculator.data.ShareMode
import com.shapon.calculator.service.NetworkWaitingService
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
import com.shapon.calculator.ui.theme.DarkSurface
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WarningAmber
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun ScreenShareDashboardScreen(
    app: CalculatorApp,
    onBack: () -> Unit,
    onOpenSenderSetup: () -> Unit,
    onOpenReceiverSetup: () -> Unit,
    onOpenLiveViewer: () -> Unit,
    onOpenVideoQuality: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onOpenNetworkInfo: () -> Unit,
    onStartNetworkService: () -> Unit,
    onStopNetworkService: () -> Unit,
    onStopScreenShare: () -> Unit
) {
    val netSnap by app.networkMonitor.snapshot.collectAsState()
    val netSvcState by app.networkServiceState.collectAsState()
    val shareState by app.screenShareManager.state.collectAsState()
    val videoCfg by app.preferences.videoSettings.collectAsState()
    val netCfg by app.preferences.networkSettings.collectAsState()

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Screen Share & Network",
            subtitle = "Local WiFi / Hotspot Pro Dashboard",
            onBack = onBack,
            actions = {
                IconButton(onClick = { app.networkMonitor.refreshSnapshot() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Network", tint = WhiteText)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Notice if Android previously stopped the Network Waiting service
            AnimatedVisibility(visible = netSvcState.wasTerminatedBySystem) {
                SectionCard(
                    containerColor = WarningAmber.copy(alpha = 0.14f),
                    borderColor = WarningAmber.copy(alpha = 0.5f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarningAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Network Service Stopped by Android",
                            color = WhiteText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Dismiss",
                            color = BlueAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { app.dismissTerminatedBanner() }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Android terminated the background Network Waiting service due to battery or memory limits. Start it again manually if needed.",
                        color = SecondaryText,
                        fontSize = 12.sp
                    )
                }
            }

            // Network Dashboard Card (Requirement F)
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Network Dashboard",
                        color = WhiteText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    StatusDotLabel(
                        label = if (netSvcState.isActive) "Service Active" else "Service Stopped",
                        dotColor = if (netSvcState.isActive) SuccessGreen else SecondaryText
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                KeyValueRow(
                    label = "Network Service",
                    value = if (netSvcState.isActive) "Active" else "Stopped",
                    valueColor = if (netSvcState.isActive) SuccessGreen else SecondaryText
                )
                KeyValueRow(
                    label = "Network",
                    value = netSnap.status.label,
                    valueColor = if (netSnap.status == NetworkAvailabilityStatus.CONNECTED) SuccessGreen else WarningAmber
                )
                KeyValueRow(label = "Network Type", value = netSnap.networkType.label)
                KeyValueRow(label = "Local IP Address", value = netSnap.localIp, valueColor = BlueAccent)
                KeyValueRow(label = "Port", value = netCfg.serverPort.toString())
                KeyValueRow(
                    label = "Connected Devices",
                    value = when (shareState.mode) {
                        ShareMode.SENDER -> "${shareState.connectedReceivers.size} receiver(s)"
                        ShareMode.RECEIVER -> if (shareState.status == ShareConnectionStatus.ACTIVE) "1 sender" else "0"
                        ShareMode.NONE -> "0"
                    }
                )
                KeyValueRow(
                    label = "Active Screen Share",
                    value = "${shareState.mode.name} • ${shareState.status.label}",
                    valueColor = if (shareState.status == ShareConnectionStatus.ACTIVE) SuccessGreen else WhiteText
                )
                val activeFpsVal = if (shareState.telemetry.activeFps > 0) {
                    "${shareState.telemetry.activeFps} FPS"
                } else {
                    "${videoCfg.targetFps.fps} FPS (target)"
                }
                val activeResVal = if (shareState.telemetry.activeWidth > 0) {
                    "${shareState.telemetry.activeWidth}×${shareState.telemetry.activeHeight}"
                } else {
                    videoCfg.resolution.label
                }
                KeyValueRow(label = "Current FPS", value = activeFpsVal)
                KeyValueRow(label = "Current Resolution", value = activeResVal)
                KeyValueRow(
                    label = "Service Remaining Time",
                    value = when {
                        !netSvcState.isActive -> "Stopped"
                        netSvcState.isUnlimited -> "Unlimited"
                        else -> NetworkWaitingService.formatDuration(netSvcState.remainingMillis)
                    },
                    valueColor = if (netSvcState.isActive) BlueAccent else SecondaryText
                )

                Spacer(modifier = Modifier.height(12.dp))
                if (netSvcState.isActive) {
                    DangerActionButton(
                        text = "Stop Network Waiting Service",
                        onClick = onStopNetworkService,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Stop
                    )
                } else {
                    PrimaryBlueButton(
                        text = "Start Network Waiting Service",
                        onClick = onStartNetworkService,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.PlayArrow
                    )
                }
            }

            // Active Screen Share quick controls
            if (shareState.mode == ShareMode.SENDER && shareState.status != ShareConnectionStatus.IDLE) {
                SectionCard(containerColor = BlueSurfaceTint, borderColor = BlueAccent.copy(alpha = 0.5f)) {
                    Text("Screen Sharing Active (Sender)", color = WhiteText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(shareState.statusMessage, color = SecondaryText, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryDarkButton(
                            text = "Manage Sender",
                            onClick = onOpenSenderSetup,
                            modifier = Modifier.weight(1f)
                        )
                        DangerActionButton(
                            text = "Stop Sharing",
                            onClick = onStopScreenShare,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else if (shareState.mode == ShareMode.RECEIVER && shareState.status == ShareConnectionStatus.ACTIVE) {
                SectionCard(containerColor = BlueSurfaceTint, borderColor = BlueAccent.copy(alpha = 0.5f)) {
                    Text("Viewing Remote Screen", color = WhiteText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(shareState.statusMessage, color = SecondaryText, fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    PrimaryBlueButton(
                        text = "Open Live Viewer",
                        onClick = onOpenLiveViewer,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Mode Selection
            Text(
                text = "SELECT DEVICE ROLE",
                color = SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RoleCard(
                    title = "Screen Sender",
                    description = "Share this phone's screen after MediaProjection consent",
                    icon = Icons.Rounded.Cast,
                    onClick = onOpenSenderSetup,
                    modifier = Modifier.weight(1f)
                )
                RoleCard(
                    title = "Screen Receiver",
                    description = "Connect via local IP & Port to view another phone",
                    icon = Icons.Rounded.Phonelink,
                    onClick = onOpenReceiverSetup,
                    modifier = Modifier.weight(1f)
                )
            }

            // Configuration Navigation
            Text(
                text = "CONFIGURATION & DIAGNOSTICS",
                color = SecondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )

            SectionCard {
                DashboardNavRow(
                    icon = Icons.Rounded.HighQuality,
                    title = "Video Quality Settings",
                    subtitle = "${videoCfg.resolution.label} • ${videoCfg.targetFps.label} • ${videoCfg.targetBitrate.label}",
                    onClick = onOpenVideoQuality
                )
                Spacer(modifier = Modifier.height(8.dp))
                DashboardNavRow(
                    icon = Icons.Rounded.Tune,
                    title = "Network Settings",
                    subtitle = "Timer: ${netCfg.durationOption.label} • Port ${netCfg.serverPort}",
                    onClick = onOpenNetworkSettings
                )
                Spacer(modifier = Modifier.height(8.dp))
                DashboardNavRow(
                    icon = Icons.Rounded.Router,
                    title = "Network Information",
                    subtitle = "${netSnap.networkType.label} • ${netSnap.localIp}",
                    onClick = onOpenNetworkInfo
                )
            }
        }
    }
}

@Composable
private fun RoleCard(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(
        modifier = modifier.clickable { onClick() },
        containerColor = DarkSurface
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = BlueAccent,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = WhiteText,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = description,
            color = SecondaryText,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun DashboardNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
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
        Icon(imageVector = icon, contentDescription = null, tint = BlueAccent, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = SecondaryText, fontSize = 12.sp)
        }
        Icon(imageVector = Icons.Rounded.ChevronRight, contentDescription = null, tint = SecondaryText)
    }
}
