package com.shapon.calculator.ui.screens

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.ShareConnectionStatus
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.DangerActionButton
import com.shapon.calculator.ui.components.PrimaryBlueButton
import com.shapon.calculator.ui.components.StatusDotLabel
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.DangerRed
import com.shapon.calculator.ui.theme.DarkSurface
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WarningAmber
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun LiveScreenViewerScreen(
    app: CalculatorApp,
    onBack: () -> Unit
) {
    val shareState by app.screenShareManager.state.collectAsState()
    var isFullscreen by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(true) }
    var selectedBitrateMbps by remember { mutableStateOf(shareState.telemetry.activeBitrateBps.coerceAtLeast(1_000_000) / 1_000_000f) }

    LaunchedEffect(shareState.telemetry.activeBitrateBps) {
        if (shareState.telemetry.activeBitrateBps > 0) {
            selectedBitrateMbps = shareState.telemetry.activeBitrateBps / 1_000_000f
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            app.screenShareManager.attachViewerSurface(null)
        }
    }

    val aspectRatio = remember(shareState.telemetry.activeWidth, shareState.telemetry.activeHeight) {
        val w = shareState.telemetry.activeWidth
        val h = shareState.telemetry.activeHeight
        if (w > 0 && h > 0) (w.toFloat() / h.toFloat()).coerceIn(0.4f, 2.5f) else 9f / 16f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        if (!isFullscreen) {
            AppTopBar(
                title = shareState.remoteSenderName ?: "Live Screen Viewer",
                subtitle = shareState.statusMessage,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { isFullscreen = true }) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Full screen", tint = WhiteText)
                    }
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (isFullscreen) {
                        showOverlay = !showOverlay
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    SurfaceView(ctx).apply {
                        holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                app.screenShareManager.attachViewerSurface(holder.surface)
                            }

                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                app.screenShareManager.attachViewerSurface(holder.surface)
                            }

                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                app.screenShareManager.attachViewerSurface(null)
                            }
                        })
                    }
                },
                modifier = if (isFullscreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .clip(RoundedCornerShape(12.dp))
                }
            )

            // Waiting / Disconnected / Error overlay
            if (shareState.status != ShareConnectionStatus.ACTIVE || shareState.telemetry.framesCount == 0L) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(DarkSurface.copy(alpha = 0.9f))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusDotLabel(
                        label = shareState.status.label,
                        dotColor = when (shareState.status) {
                            ShareConnectionStatus.ACTIVE -> SuccessGreen
                            ShareConnectionStatus.PENDING_APPROVAL, ShareConnectionStatus.CONNECTING -> WarningAmber
                            else -> DangerRed
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = shareState.errorMessage ?: shareState.statusMessage,
                        color = WhiteText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (shareState.status == ShareConnectionStatus.DISCONNECTED || shareState.status == ShareConnectionStatus.ERROR) {
                        Spacer(modifier = Modifier.height(12.dp))
                        PrimaryBlueButton(
                            text = "Reconnect",
                            onClick = { app.screenShareManager.reconnectReceiver() },
                            icon = Icons.Rounded.Refresh
                        )
                    }
                }
            }

            // Fullscreen floating controls
            androidx.compose.animation.AnimatedVisibility(
                visible = isFullscreen && showOverlay,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DarkSurface.copy(alpha = 0.85f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${shareState.telemetry.activeWidth}×${shareState.telemetry.activeHeight} • ${shareState.telemetry.activeFps} FPS • ${shareState.telemetry.latencyMs}ms",
                        color = WhiteText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(onClick = { isFullscreen = false }) {
                        Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit fullscreen", tint = WhiteText)
                    }
                }
            }
        }

        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkSurface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Res: ${shareState.telemetry.activeWidth}×${shareState.telemetry.activeHeight} • ${shareState.telemetry.activeFps} FPS",
                        color = WhiteText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "RTT: ${shareState.telemetry.latencyMs} ms",
                        color = BlueAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = "Screen + supported app audio • Stream bitrate: ${selectedBitrateMbps.toInt()} Mbps",
                    color = WhiteText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Slider(
                    value = selectedBitrateMbps.coerceIn(1f, 20f),
                    onValueChange = { selectedBitrateMbps = it },
                    onValueChangeFinished = {
                        app.screenShareManager.requestRemoteBitrate(selectedBitrateMbps.toInt() * 1_000_000)
                    },
                    valueRange = 1f..20f,
                    steps = 18
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryBlueButton(
                        text = "Reconnect",
                        onClick = { app.screenShareManager.reconnectReceiver() },
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Refresh
                    )
                    DangerActionButton(
                        text = "Disconnect",
                        onClick = {
                            app.screenShareManager.disconnectReceiver()
                            onBack()
                        },
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Close
                    )
                }
            }
        }
    }
}
