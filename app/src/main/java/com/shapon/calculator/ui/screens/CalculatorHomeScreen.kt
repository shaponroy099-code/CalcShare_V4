package com.shapon.calculator.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.ShareConnectionStatus
import com.shapon.calculator.ui.components.CalcPadButton
import com.shapon.calculator.ui.components.StatusDotLabel
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.BlueSurfaceTint
import com.shapon.calculator.ui.theme.DangerRed
import com.shapon.calculator.ui.theme.DarkSurface
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun CalculatorHomeScreen(
    app: CalculatorApp,
    onOpenHistory: () -> Unit,
    onOpenScientific: () -> Unit,
    onOpenScreenShare: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val controller = app.calculatorController
    val uiState by controller.uiState.collectAsState()
    val settings by controller.settings.collectAsState()
    val shareState by app.screenShareManager.state.collectAsState()
    val netServiceState by app.networkServiceState.collectAsState()

    val exprScroll = rememberScrollState()
    LaunchedEffect(uiState.expression) {
        exprScroll.animateScrollTo(exprScroll.maxValue)
    }

    val isSharingActive = shareState.status == ShareConnectionStatus.ACTIVE ||
        shareState.status == ShareConnectionStatus.LISTENING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Top Utility Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "CALCULATOR",
                    color = WhiteText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "by SHAPON",
                    color = SecondaryText,
                    fontSize = 11.sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TopToolIcon(
                    icon = Icons.Rounded.History,
                    contentDescription = "History",
                    onClick = onOpenHistory
                )
                TopToolIcon(
                    icon = Icons.Rounded.Functions,
                    contentDescription = "Scientific Mode",
                    onClick = onOpenScientific
                )
                TopToolIcon(
                    icon = if (isSharingActive) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                    contentDescription = "Local WiFi Screen Share",
                    tint = if (isSharingActive) BlueAccent else WhiteText,
                    containerColor = if (isSharingActive) BlueSurfaceTint else DarkSurface,
                    onClick = onOpenScreenShare
                )
                TopToolIcon(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    onClick = onOpenSettings
                )
            }
        }

        // Transparent active service disclosure bar when running
        AnimatedVisibility(visible = isSharingActive || netServiceState.isActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkSurface)
                    .clickable { onOpenScreenShare() }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isSharingActive) {
                    StatusDotLabel(
                        label = "Screen Share: ${shareState.status.label}",
                        dotColor = SuccessGreen
                    )
                } else {
                    StatusDotLabel(
                        label = "Network Service Active",
                        dotColor = BlueAccent
                    )
                }
                Text(
                    text = "Manage",
                    color = BlueAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Display Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.36f)
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.End
        ) {
            val displayText = uiState.expression.ifEmpty { "0" }
            val exprFontSize = when {
                displayText.length > 18 -> 32.sp
                displayText.length > 12 -> 42.sp
                else -> 56.sp
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(exprScroll),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = displayText,
                    color = WhiteText,
                    fontSize = exprFontSize,
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                    textAlign = TextAlign.End
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val copyTarget = uiState.livePreview.ifEmpty {
                    if (uiState.justEvaluated) uiState.expression else ""
                }
                if (uiState.errorMessage != null) {
                    Text(
                        text = uiState.errorMessage!!,
                        color = DangerRed,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    if (uiState.livePreview.isNotEmpty()) {
                        Text(
                            text = "= ${uiState.livePreview}",
                            color = SecondaryText,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }
                    if (copyTarget.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = { copyResultToClipboard(context, copyTarget) },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(DarkSurface)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy result",
                                tint = BlueAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Keypad Grid (5 rows x 4 columns)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.64f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val haptics = settings.hapticsEnabled

            // Row 1: AC, DEL, +/-, ÷
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CalcPadButton(
                    label = "AC",
                    onClick = { controller.clearAll() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = DarkSurfaceElevated,
                    contentColor = BlueAccent,
                    fontSize = 22.sp,
                    hapticsEnabled = haptics
                )
                CalcPadButton(
                    label = "DEL",
                    onClick = { controller.backspace() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = DarkSurfaceElevated,
                    contentColor = WhiteText,
                    fontSize = 20.sp,
                    hapticsEnabled = haptics
                )
                CalcPadButton(
                    label = "+/-",
                    onClick = { controller.toggleSign() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = DarkSurfaceElevated,
                    contentColor = WhiteText,
                    fontSize = 22.sp,
                    hapticsEnabled = haptics
                )
                CalcPadButton(
                    label = "÷",
                    onClick = { controller.appendOperator("÷") },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = BlueAccent,
                    contentColor = WhiteText,
                    fontSize = 30.sp,
                    hapticsEnabled = haptics
                )
            }

            // Row 2: 7, 8, 9, ×
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf("7", "8", "9").forEach { digit ->
                    CalcPadButton(
                        label = digit,
                        onClick = { controller.appendDigit(digit) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        containerColor = DarkSurface,
                        hapticsEnabled = haptics
                    )
                }
                CalcPadButton(
                    label = "×",
                    onClick = { controller.appendOperator("×") },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = BlueAccent,
                    fontSize = 30.sp,
                    hapticsEnabled = haptics
                )
            }

            // Row 3: 4, 5, 6, -
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf("4", "5", "6").forEach { digit ->
                    CalcPadButton(
                        label = digit,
                        onClick = { controller.appendDigit(digit) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        containerColor = DarkSurface,
                        hapticsEnabled = haptics
                    )
                }
                CalcPadButton(
                    label = "-",
                    onClick = { controller.appendOperator("-") },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = BlueAccent,
                    fontSize = 32.sp,
                    hapticsEnabled = haptics
                )
            }

            // Row 4: 1, 2, 3, +
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf("1", "2", "3").forEach { digit ->
                    CalcPadButton(
                        label = digit,
                        onClick = { controller.appendDigit(digit) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        containerColor = DarkSurface,
                        hapticsEnabled = haptics
                    )
                }
                CalcPadButton(
                    label = "+",
                    onClick = { controller.appendOperator("+") },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = BlueAccent,
                    fontSize = 30.sp,
                    hapticsEnabled = haptics
                )
            }

            // Row 5: %, 0, ., =
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CalcPadButton(
                    label = "%",
                    onClick = { controller.appendPercent() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = DarkSurface,
                    hapticsEnabled = haptics
                )
                CalcPadButton(
                    label = "0",
                    onClick = { controller.appendDigit("0") },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = DarkSurface,
                    hapticsEnabled = haptics
                )
                CalcPadButton(
                    label = ".",
                    onClick = { controller.appendDecimal() },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = DarkSurface,
                    hapticsEnabled = haptics
                )
                CalcPadButton(
                    label = "=",
                    onClick = {
                        val result = controller.evaluateEquals()
                        if (result != null && settings.autoCopyOnEquals) {
                            copyResultToClipboard(context, result)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = BlueAccent,
                    fontSize = 32.sp,
                    hapticsEnabled = haptics
                )
            }
        }
    }
}

@Composable
private fun TopToolIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color = WhiteText,
    containerColor: androidx.compose.ui.graphics.Color = DarkSurface,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(containerColor)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

fun copyResultToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Calculation Result", text))
    Toast.makeText(context, "Copied: $text", Toast.LENGTH_SHORT).show()
}
