package com.shapon.calculator.calculator

import com.shapon.calculator.data.AngleUnit
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

sealed interface EvaluationResult {
    data class Success(val formatted: String, val numericValue: Double) : EvaluationResult
    data class Error(val message: String) : EvaluationResult
}

object CalculatorEngine {

    fun evaluate(
        rawExpression: String,
        angleUnit: AngleUnit = AngleUnit.DEG,
        precision: Int = 10,
        autoCloseParentheses: Boolean = true
    ): EvaluationResult {
        val cleaned = rawExpression.trim()
        if (cleaned.isEmpty()) return EvaluationResult.Error("Empty")

        val normalized = normalizeExpression(cleaned, autoCloseParentheses)
        return try {
            val parser = Parser(normalized, angleUnit)
            val value = parser.parseExpression()
            if (parser.hasRemaining()) {
                return EvaluationResult.Error("Syntax Error")
            }
            if (value.isNaN() || value.isInfinite()) {
                return EvaluationResult.Error("Math Error")
            }
            EvaluationResult.Success(
                formatted = formatNumber(value, precision),
                numericValue = value
            )
        } catch (e: ArithmeticException) {
            EvaluationResult.Error(e.message ?: "Math Error")
        } catch (_: Exception) {
            EvaluationResult.Error("Syntax Error")
        }
    }

    private fun normalizeExpression(input: String, autoCloseParentheses: Boolean): String {
        var expr = input
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("√(", "sqrt(")
            .replace("√", "sqrt")
            .replace(" ", "")

        if (autoCloseParentheses) {
            val openCount = expr.count { it == '(' }
            val closeCount = expr.count { it == ')' }
            if (openCount > closeCount) {
                expr += ")".repeat(openCount - closeCount)
            }
        }
        return expr
    }

    fun formatNumber(value: Double, precision: Int = 10): String {
        if (value == 0.0 || value == -0.0) return "0"
        if (value.isNaN() || value.isInfinite()) return "Error"

        val absVal = kotlin.math.abs(value)
        if (absVal >= 1e12 || (absVal > 0 && absVal < 1e-8)) {
            val bd = BigDecimal.valueOf(value).round(MathContext(precision.coerceIn(4, 12), RoundingMode.HALF_UP))
            return bd.toString().replace("E+", "E")
        }

        val bd = BigDecimal.valueOf(value)
            .round(MathContext(precision.coerceIn(4, 12), RoundingMode.HALF_UP))
            .stripTrailingZeros()
        return bd.toPlainString()
    }

    private class Parser(
        private val input: String,
        private val angleUnit: AngleUnit
    ) {
        private var pos = 0

        fun hasRemaining(): Boolean = pos < input.length

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        private fun consume(): Char = input[pos++]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> {
                        consume()
                        val right = parseTerm()
                        left += right
                    }
                    '-' -> {
                        consume()
                        val right = parseTerm()
                        left -= right
                    }
                    else -> return left
                }
            }
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (true) {
                when (peek()) {
                    '*' -> {
                        consume()
                        left *= parsePower()
                    }
                    '/' -> {
                        consume()
                        val denom = parsePower()
                        if (denom == 0.0) throw ArithmeticException("Cannot divide by 0")
                        left /= denom
                    }
                    '(', 'π', 'e' -> {
                        // Implicit multiplication: 2(3), 2π, (2)(3)
                        left *= parsePower()
                    }
                    else -> {
                        val c = peek()
                        if (c != null && c.isLetter()) {
                            left *= parsePower()
                        } else {
                            return left
                        }
                    }
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            if (peek() == '^') {
                consume()
                val exponent = parsePower()
                return base.pow(exponent)
            }
            return base
        }

        private fun parseUnary(): Double {
            return when (peek()) {
                '+' -> {
                    consume()
                    parseUnary()
                }
                '-' -> {
                    consume()
                    -parseUnary()
                }
                else -> parsePostfix()
            }
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (true) {
                when (peek()) {
                    '%' -> {
                        consume()
                        value /= 100.0
                    }
                    '!' -> {
                        consume()
                        value = factorial(value)
                    }
                    else -> return value
                }
            }
        }

        private fun parsePrimary(): Double {
            val ch = peek() ?: throw IllegalArgumentException("Unexpected end")

            if (ch == '(') {
                consume()
                val inner = parseExpression()
                if (peek() != ')') throw IllegalArgumentException("Missing ')'")
                consume()
                return inner
            }

            if (ch == 'π') {
                consume()
                return PI
            }

            if (ch.isDigit() || ch == '.') {
                return parseNumber()
            }

            if (ch.isLetter()) {
                val start = pos
                while (peek()?.isLetter() == true) {
                    consume()
                }
                val ident = input.substring(start, pos)
                if (ident == "e") {
                    return Math.E
                }
                if (ident == "E") {
                    throw IllegalArgumentException("Unexpected E")
                }
                val arg = if (peek() == '(') {
                    consume()
                    val v = parseExpression()
                    if (peek() != ')') throw IllegalArgumentException("Missing ')'")
                    consume()
                    v
                } else {
                    parseUnary()
                }
                return evalFunction(ident, arg)
            }

            throw IllegalArgumentException("Unexpected character: $ch")
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (true) {
                val c = peek() ?: break
                if (c.isDigit()) {
                    consume()
                } else if (c == '.' && !hasDot) {
                    hasDot = true
                    consume()
                } else if ((c == 'E' || c == 'e') && pos > start && peekNextIsExponent()) {
                    consume()
                    if (peek() == '+' || peek() == '-') consume()
                } else {
                    break
                }
            }
            val token = input.substring(start, pos)
            return token.toDouble()
        }

        private fun peekNextIsExponent(): Boolean {
            if (pos + 1 >= input.length) return false
            val next = input[pos + 1]
            return next.isDigit() || next == '+' || next == '-'
        }

        private fun evalFunction(name: String, arg: Double): Double {
            val rad = if (angleUnit == AngleUnit.DEG) Math.toRadians(arg) else arg
            return when (name) {
                "sin" -> {
                    val res = sin(rad)
                    if (kotlin.math.abs(res) < 1e-12) 0.0 else res
                }
                "cos" -> {
                    val res = cos(rad)
                    if (kotlin.math.abs(res) < 1e-12) 0.0 else res
                }
                "tan" -> {
                    val c = cos(rad)
                    if (kotlin.math.abs(c) < 1e-12) throw ArithmeticException("Undefined")
                    tan(rad)
                }
                "asin" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Domain Error")
                    val r = asin(arg)
                    if (angleUnit == AngleUnit.DEG) Math.toDegrees(r) else r
                }
                "acos" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Domain Error")
                    val r = acos(arg)
                    if (angleUnit == AngleUnit.DEG) Math.toDegrees(r) else r
                }
                "atan" -> {
                    val r = atan(arg)
                    if (angleUnit == AngleUnit.DEG) Math.toDegrees(r) else r
                }
                "ln" -> {
                    if (arg <= 0.0) throw ArithmeticException("Domain Error")
                    ln(arg)
                }
                "log" -> {
                    if (arg <= 0.0) throw ArithmeticException("Domain Error")
                    log10(arg)
                }
                "sqrt" -> {
                    if (arg < 0.0) throw ArithmeticException("Domain Error")
                    sqrt(arg)
                }
                "exp" -> exp(arg)
                else -> throw IllegalArgumentException("Unknown function: $name")
            }
        }

        private fun factorial(v: Double): Double {
            if (v < 0.0 || v != kotlin.math.floor(v) || v > 170.0) {
                throw ArithmeticException("Domain Error")
            }
            var acc = 1.0
            for (i in 2..v.toInt()) {
                acc *= i
            }
            return acc
        }
    }
}
