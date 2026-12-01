package com.shapon.calculator.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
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
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.CalcPadButton
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.BlueSurfaceTint
import com.shapon.calculator.ui.theme.DangerRed
import com.shapon.calculator.ui.theme.DarkSurface
import com.shapon.calculator.ui.theme.DarkSurfaceElevated
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.WhiteText

@Composable
fun ScientificCalculatorScreen(
    app: CalculatorApp,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val controller = app.calculatorController
    val uiState by controller.uiState.collectAsState()
    val settings by controller.settings.collectAsState()
    val exprScroll = rememberScrollState()

    LaunchedEffect(uiState.expression) {
        exprScroll.animateScrollTo(exprScroll.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Scientific Mode",
            subtitle = "Angle unit: ${settings.angleUnit.label}",
            onBack = onBack,
            actions = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(BlueSurfaceTint)
                        .clickable { controller.toggleAngleUnit() }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = settings.angleUnit.label,
                        color = BlueAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(DarkSurface)
                ) {
                    Icon(Icons.Rounded.History, contentDescription = "History", tint = WhiteText, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(DarkSurface)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = WhiteText, modifier = Modifier.size(18.dp))
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // Display
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.24f),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                val expr = uiState.expression.ifEmpty { "0" }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(exprScroll),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = expr,
                        color = WhiteText,
                        fontSize = if (expr.length > 16) 28.sp else 40.sp,
                        fontWeight = FontWeight.Light,
                        maxLines = 1,
                        textAlign = TextAlign.End
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.errorMessage != null) {
                        Text(uiState.errorMessage!!, color = DangerRed, fontSize = 16.sp)
                    } else if (uiState.livePreview.isNotEmpty()) {
                        Text("= ${uiState.livePreview}", color = SecondaryText, fontSize = 20.sp)
                        IconButton(
                            onClick = { copyResultToClipboard(context, uiState.livePreview) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = BlueAccent, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // Scientific + Standard Keypad (8 rows)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.76f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val h = settings.hapticsEnabled

                // Sci Row 1: sin, cos, tan, ln, log
                SciRow(
                    items = listOf(
                        "sin" to { controller.appendFunction("sin(") },
                        "cos" to { controller.appendFunction("cos(") },
                        "tan" to { controller.appendFunction("tan(") },
                        "ln" to { controller.appendFunction("ln(") },
                        "log" to { controller.appendFunction("log(") }
                    ),
                    modifier = Modifier.weight(0.85f),
                    haptics = h
                )

                // Sci Row 2: asin, acos, atan, √, x²
                SciRow(
                    items = listOf(
                        "asin" to { controller.appendFunction("asin(") },
                        "acos" to { controller.appendFunction("acos(") },
                        "atan" to { controller.appendFunction("atan(") },
                        "√" to { controller.appendFunction("√(") },
                        "x²" to { controller.appendOperator("^2") }
                    ),
                    modifier = Modifier.weight(0.85f),
                    haptics = h
                )

                // Sci Row 3: (, ), xʸ, π, e
                SciRow(
                    items = listOf(
                        "(" to { controller.appendParenthesis("(") },
                        ")" to { controller.appendParenthesis(")") },
                        "xʸ" to { controller.appendOperator("^") },
                        "π" to { controller.appendConstant("π") },
                        "e" to { controller.appendConstant("e") }
                    ),
                    modifier = Modifier.weight(0.85f),
                    haptics = h
                )

                // Standard Row 1: AC, DEL, !, +/-, ÷
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalcPadButton("AC", { controller.clearAll() }, Modifier.weight(1f).fillMaxHeight(), DarkSurfaceElevated, BlueAccent, 18.sp, 18.dp, h)
                    CalcPadButton("DEL", { controller.backspace() }, Modifier.weight(1f).fillMaxHeight(), DarkSurfaceElevated, WhiteText, 17.sp, 18.dp, h)
                    CalcPadButton("!", { controller.appendConstant("!") }, Modifier.weight(1f).fillMaxHeight(), DarkSurfaceElevated, WhiteText, 20.sp, 18.dp, h)
                    CalcPadButton("+/-", { controller.toggleSign() }, Modifier.weight(1f).fillMaxHeight(), DarkSurfaceElevated, WhiteText, 18.sp, 18.dp, h)
                    CalcPadButton("÷", { controller.appendOperator("÷") }, Modifier.weight(1f).fillMaxHeight(), BlueAccent, WhiteText, 24.sp, 18.dp, h)
                }

                // Standard Row 2: 7, 8, 9, %, ×
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalcPadButton("7", { controller.appendDigit("7") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("8", { controller.appendDigit("8") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("9", { controller.appendDigit("9") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("%", { controller.appendPercent() }, Modifier.weight(1f).fillMaxHeight(), DarkSurfaceElevated, WhiteText, 20.sp, 18.dp, h)
                    CalcPadButton("×", { controller.appendOperator("×") }, Modifier.weight(1f).fillMaxHeight(), BlueAccent, WhiteText, 24.sp, 18.dp, h)
                }

                // Standard Row 3: 4, 5, 6, -, +
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalcPadButton("4", { controller.appendDigit("4") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("5", { controller.appendDigit("5") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("6", { controller.appendDigit("6") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("-", { controller.appendOperator("-") }, Modifier.weight(1f).fillMaxHeight(), BlueAccent, WhiteText, 26.sp, 18.dp, h)
                    CalcPadButton("+", { controller.appendOperator("+") }, Modifier.weight(1f).fillMaxHeight(), BlueAccent, WhiteText, 24.sp, 18.dp, h)
                }

                // Standard Row 4: 1, 2, 3, 0, ., =
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalcPadButton("1", { controller.appendDigit("1") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("2", { controller.appendDigit("2") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("3", { controller.appendDigit("3") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton("0", { controller.appendDigit("0") }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                    CalcPadButton(".", { controller.appendDecimal() }, Modifier.weight(1f).fillMaxHeight(), DarkSurface, WhiteText, 22.sp, 18.dp, h)
                }

                // Equals Full Row
                CalcPadButton(
                    label = "=",
                    onClick = {
                        val res = controller.evaluateEquals()
                        if (res != null && settings.autoCopyOnEquals) {
                            copyResultToClipboard(context, res)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.9f),
                    containerColor = BlueAccent,
                    contentColor = WhiteText,
                    fontSize = 28.sp,
                    cornerRadius = 18.dp,
                    hapticsEnabled = h
                )
            }
        }
    }
}

@Composable
private fun SciRow(
    items: List<Pair<String, () -> Unit>>,
    modifier: Modifier,
    haptics: Boolean
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (label, action) ->
            CalcPadButton(
                label = label,
                onClick = action,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                containerColor = DarkSurfaceElevated,
                contentColor = WhiteText,
                fontSize = 15.sp,
                cornerRadius = 14.dp,
                hapticsEnabled = haptics
            )
        }
    }
}
