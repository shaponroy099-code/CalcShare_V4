package com.shapon.calculator

import com.shapon.calculator.calculator.CalculatorEngine
import com.shapon.calculator.calculator.EvaluationResult
import com.shapon.calculator.data.AngleUnit

/**
 * Pure Kotlin unit verification helpers for CalculatorEngine.
 */
object CalculatorEngineVerification {
    fun verifySampleCases(): Boolean {
        val add = CalculatorEngine.evaluate("0.1+0.2") as? EvaluationResult.Success
        val pct = CalculatorEngine.evaluate("200×15%") as? EvaluationResult.Success
        val trig = CalculatorEngine.evaluate("sin(30)+cos(60)", AngleUnit.DEG) as? EvaluationResult.Success
        val divZero = CalculatorEngine.evaluate("10÷0")
        return add?.formatted == "0.3" &&
            pct?.formatted == "30" &&
            trig?.formatted == "1" &&
            divZero is EvaluationResult.Error
    }
}
