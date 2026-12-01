package com.shapon.calculator.calculator

import com.shapon.calculator.data.AngleUnit
import com.shapon.calculator.data.AppPreferences
import com.shapon.calculator.data.CalculatorSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CalculatorUiState(
    val expression: String = "",
    val livePreview: String = "",
    val errorMessage: String? = null,
    val justEvaluated: Boolean = false
)

class CalculatorController(
    private val preferences: AppPreferences
) {
    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    val history = preferences.history
    val settings: StateFlow<CalculatorSettings> = preferences.calculatorSettings

    fun appendDigit(digit: String) {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            val next = if (base == "0" && digit != ".") digit else base + digit
            recalculate(state.copy(expression = next, justEvaluated = false, errorMessage = null))
        }
    }

    fun appendDecimal() {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            val lastNumberSegment = base.takeLastWhile { it.isDigit() || it == '.' }
            if (lastNumberSegment.contains('.')) return@update state
            val addition = if (lastNumberSegment.isEmpty()) "0." else "."
            recalculate(state.copy(expression = base + addition, justEvaluated = false, errorMessage = null))
        }
    }

    fun appendOperator(op: String) {
        _uiState.update { state ->
            val expr = state.expression
            if (expr.isEmpty()) {
                if (op == "-") {
                    return@update recalculate(state.copy(expression = "-", justEvaluated = false, errorMessage = null))
                }
                return@update state
            }
            val last = expr.last()
            val next = if (isOperatorChar(last)) {
                if (op == "-" && (last == '×' || last == '÷' || last == '^')) {
                    expr + op
                } else {
                    expr.dropLast(1) + op
                }
            } else {
                expr + op
            }
            recalculate(state.copy(expression = next, justEvaluated = false, errorMessage = null))
        }
    }

    fun appendPercent() {
        _uiState.update { state ->
            val expr = state.expression
            if (expr.isEmpty()) return@update state
            val last = expr.last()
            if (last.isDigit() || last == ')' || last == 'π' || last == 'e') {
                recalculate(state.copy(expression = "$expr%", justEvaluated = false, errorMessage = null))
            } else {
                state
            }
        }
    }

    fun appendFunction(funcPrefix: String) {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            recalculate(state.copy(expression = base + funcPrefix, justEvaluated = false, errorMessage = null))
        }
    }

    fun appendConstant(symbol: String) {
        _uiState.update { state ->
            val base = if (state.justEvaluated) "" else state.expression
            recalculate(state.copy(expression = base + symbol, justEvaluated = false, errorMessage = null))
        }
    }

    fun appendParenthesis(paren: String) {
        _uiState.update { state ->
            val base = if (state.justEvaluated && paren == "(") "" else state.expression
            recalculate(state.copy(expression = base + paren, justEvaluated = false, errorMessage = null))
        }
    }

    fun toggleSign() {
        _uiState.update { state ->
            val expr = state.expression
            if (expr.isEmpty()) {
                return@update state.copy(expression = "-", justEvaluated = false)
            }
            // Find the trailing number/parenthesized token
            var i = expr.length - 1
            while (i >= 0 && (expr[i].isDigit() || expr[i] == '.')) {
                i--
            }
            val prefix = expr.substring(0, i + 1)
            val token = expr.substring(i + 1)
            if (token.isEmpty()) {
                val toggled = if (expr.endsWith("-")) expr.dropLast(1) else "$expr(-"
                return@update recalculate(state.copy(expression = toggled, justEvaluated = false))
            }
            val next = if (prefix.endsWith("(-")) {
                prefix.dropLast(2) + token
            } else if (prefix == "-") {
                token
            } else if (prefix.isEmpty()) {
                "-$token"
            } else {
                "$prefix(-$token)"
            }
            recalculate(state.copy(expression = next, justEvaluated = false, errorMessage = null))
        }
    }

    fun backspace() {
        _uiState.update { state ->
            if (state.expression.isEmpty()) return@update state
            val expr = state.expression
            val functions = listOf("asin(", "acos(", "atan(", "sqrt(", "sin(", "cos(", "tan(", "log(", "ln(", "√(")
            val matchedFunc = functions.firstOrNull { expr.endsWith(it) }
            val next = if (matchedFunc != null) {
                expr.dropLast(matchedFunc.length)
            } else {
                expr.dropLast(1)
            }
            recalculate(state.copy(expression = next, justEvaluated = false, errorMessage = null))
        }
    }

    fun clearAll() {
        _uiState.value = CalculatorUiState()
    }

    fun evaluateEquals(): String? {
        val current = _uiState.value
        val expr = current.expression
        if (expr.isBlank()) return null

        val cfg = preferences.calculatorSettings.value
        return when (val res = CalculatorEngine.evaluate(expr, cfg.angleUnit, cfg.decimalPrecision, true)) {
            is EvaluationResult.Success -> {
                if (expr != res.formatted) {
                    preferences.addHistoryItem(expr, res.formatted)
                }
                _uiState.value = CalculatorUiState(
                    expression = res.formatted,
                    livePreview = "",
                    errorMessage = null,
                    justEvaluated = true
                )
                res.formatted
            }
            is EvaluationResult.Error -> {
                _uiState.update { it.copy(errorMessage = res.message) }
                null
            }
        }
    }

    fun loadFromHistory(value: String) {
        _uiState.update {
            recalculate(CalculatorUiState(expression = value, justEvaluated = false))
        }
    }

    fun toggleAngleUnit() {
        preferences.updateCalculatorSettings {
            val nextUnit = if (it.angleUnit == AngleUnit.DEG) AngleUnit.RAD else AngleUnit.DEG
            it.copy(angleUnit = nextUnit)
        }
        _uiState.update { recalculate(it) }
    }

    private fun recalculate(state: CalculatorUiState): CalculatorUiState {
        if (state.expression.isBlank()) {
            return state.copy(livePreview = "", errorMessage = null)
        }
        val cfg = preferences.calculatorSettings.value
        val res = CalculatorEngine.evaluate(
            rawExpression = state.expression,
            angleUnit = cfg.angleUnit,
            precision = cfg.decimalPrecision,
            autoCloseParentheses = true
        )
        return when (res) {
            is EvaluationResult.Success -> {
                val preview = if (res.formatted == state.expression) "" else res.formatted
                state.copy(livePreview = preview, errorMessage = null)
            }
            is EvaluationResult.Error -> state.copy(livePreview = "")
        }
    }

    private fun isOperatorChar(c: Char): Boolean = c in charArrayOf('+', '-', '×', '÷', '^')
}
