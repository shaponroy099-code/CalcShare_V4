package com.shapon.calculator.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.TargetBitrate
import com.shapon.calculator.data.TargetFps
import com.shapon.calculator.data.VideoResolution
import com.shapon.calculator.streaming.EncoderCapabilityChecker
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.KeyValueRow
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.components.SettingSwitchRow
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.BlueSurfaceTint
import com.shapon.calculator.ui.theme.DarkOutline
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WarningAmber
import com.shapon.calculator.ui.theme.WhiteText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoQualitySettingsScreen(
    app: CalculatorApp,
    onBack: () -> Unit
) {
    val videoCfg by app.preferences.videoSettings.collectAsState()
    val capabilityReport = remember(videoCfg.resolution, videoCfg.targetFps) {
        EncoderCapabilityChecker.evaluateCapability(videoCfg.resolution, videoCfg.targetFps)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Video Quality Settings",
            subtitle = "Default: 720p • 30 FPS • Max: 1080p • 60 FPS",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hardware Encoder Capability Check Card
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (capabilityReport.isFallbackApplied) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (capabilityReport.isFallbackApplied) WarningAmber else SuccessGreen
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Device Encoder Capabilities", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                KeyValueRow("AVC Encoder", capabilityReport.encoderName)
                KeyValueRow(
                    "Acceleration",
                    if (capabilityReport.isHardwareAccelerated) "Hardware Accelerated" else "Software Fallback",
                    valueColor = if (capabilityReport.isHardwareAccelerated) SuccessGreen else WarningAmber
                )
                KeyValueRow(
                    "Max Supported at ${videoCfg.resolution.label}",
                    "${capabilityReport.maxSupportedFpsForResolution} FPS"
                )
                KeyValueRow(
                    "Effective Stream FPS",
                    "${capabilityReport.effectiveFps} FPS",
                    valueColor = BlueAccent
                )
            }

            AnimatedVisibility(visible = !capabilityReport.noticeMessage.isNullOrBlank()) {
                SectionCard(
                    containerColor = WarningAmber.copy(alpha = 0.14f),
                    borderColor = WarningAmber.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = capabilityReport.noticeMessage.orEmpty(),
                        color = WhiteText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            // Resolution Selection
            SectionCard {
                Text("Resolution", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    VideoResolution.entries.forEach { res ->
                        SelectableOptionTile(
                            label = res.label,
                            subLabel = "${res.width}×${res.height}",
                            selected = videoCfg.resolution == res,
                            onClick = {
                                app.preferences.updateVideoSettings { it.copy(resolution = res) }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // FPS Selection
            SectionCard {
                Text("Frame Rate (FPS)", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Supports 10–60 FPS. Automatically falls back if hardware cannot sustain 60 FPS.",
                    color = SecondaryText,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TargetFps.entries.forEach { fps ->
                        SelectableOptionTile(
                            label = "${fps.fps} FPS",
                            subLabel = if (fps == TargetFps.FPS_30) "Default" else if (fps == TargetFps.FPS_60) "Max" else null,
                            selected = videoCfg.targetFps == fps,
                            onClick = {
                                app.preferences.updateVideoSettings { it.copy(targetFps = fps) }
                            }
                        )
                    }
                }
            }

            // Bitrate Selection
            SectionCard {
                Text("Target Bitrate", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TargetBitrate.entries.forEach { bit ->
                        SelectableOptionTile(
                            label = bit.label,
                            selected = videoCfg.targetBitrate == bit,
                            onClick = {
                                app.preferences.updateVideoSettings { it.copy(targetBitrate = bit) }
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SettingSwitchRow(
                    title = "Adaptive Bitrate Control",
                    subtitle = "Automatically lower bitrate if WiFi bandwidth drops, then recover when clear.",
                    checked = videoCfg.adaptiveBitrate,
                    onCheckedChange = { enabled ->
                        app.preferences.updateVideoSettings { it.copy(adaptiveBitrate = enabled) }
                    }
                )
            }
        }
    }
}

@Composable
fun SelectableOptionTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subLabel: String? = null
) {
    val bg = if (selected) BlueSurfaceTint else DarkSurfaceElevated
    val border = if (selected) BlueAccent else DarkOutline
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = if (selected) WhiteText else SecondaryText,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    color = if (selected) BlueAccent else SecondaryText,
                    fontSize = 10.sp
                )
            }
        }
    }
}
