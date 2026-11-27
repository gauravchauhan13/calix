package com.example.inputmonitor.ui.lock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class CalculatorTest {
    private fun keys(vararg values: String): CalculatorState =
        values.fold(CalculatorState()) { state, key -> state.press(key) }

    @Test fun arithmeticUsesPrecedenceAndDecimalPrecision() {
        assertEquals("14", CalculatorMath.evaluate("2+3*4"))
        assertEquals("5", CalculatorMath.evaluate("20/2/2"))
        assertEquals("0.3", CalculatorMath.evaluate("0.1+0.2"))
        assertEquals("-6", CalculatorMath.evaluate("2*-3"))
        assertEquals("5", CalculatorMath.evaluate("2--3"))
    }

    @Test fun percentagesWorkForStandaloneMultiplicationAndRelativeChanges() {
        assertEquals("0.5", CalculatorMath.evaluate("50%"))
        assertEquals("20", CalculatorMath.evaluate("200*10%"))
        assertEquals("220", CalculatorMath.evaluate("200+10%"))
        assertEquals("180", CalculatorMath.evaluate("200-10%"))
    }

    @Test fun signAndDecimalKeysEditTheCurrentOperand() {
        assertEquals("-1.5", keys("2", "+", "3", "±", ".", "5", "=").answer)
        assertEquals("0.5", keys(".", "5", "=").answer)
        assertEquals("-0.5", keys("±", ".", "5", "=").answer)
        assertEquals("1.2", keys("1", ".", ".", "2", "=").answer)
    }

    @Test fun operatorsCanBeReplacedAndResultsCanBeUsedOrCleared() {
        val result = keys("2", "+", "×", "3", "=")
        assertEquals("6", result.answer)
        assertEquals("7", result.press("+").press("1").press("=").answer)
        assertEquals("9", result.press("9").expression)
        assertEquals(CalculatorState(), result.press("AC"))
    }

    @Test fun divisionByZeroAndIncompleteExpressionsRecover() {
        val failure = keys("1", "÷", "0", "=")
        assertEquals("Cannot divide by zero", failure.error)
        assertEquals("2", failure.press("2").press("=").answer)
        assertNotNull(keys("1", "+", "=").error)
    }

    @Test fun deleteWorksForAnOperandAndACompletedAnswer() {
        assertEquals("12", keys("1", "2", "3", "⌫").expression)
        assertEquals("1", keys("1", "2", "=", "⌫").expression)
        assertEquals("0", keys("⌫").display)
    }

    @Test fun pinDigitsAreOrdinaryCalculatorInput() {
        assertEquals("123456", keys("1", "2", "3", "4", "5", "6", "=").answer)
    }

    // ── Double zero ("00") ────────────────────────────────────────────────────

    @Test fun doubleZeroAppendsTwoZerosAndRespectsLeadingZero() {
        assertEquals("100", keys("1", "00").expression)
        assertEquals("500", keys("5", "00").expression)
        assertEquals("12+300", keys("1", "2", "+", "3", "00").expression)
        assertEquals("312", keys("1", "2", "+", "3", "00", "=").answer)
        assertEquals("0", keys("00").expression)
        assertEquals("0", keys("0", "00").expression)
    }

    // ── Basic scientific operations ───────────────────────────────────────────

    @Test fun trigFunctionsWorkInDegreeModeWithCleanOutput() {
        assertEquals("0.5", keys("sin", "3", "0", ")", "=").answer)
        assertEquals("0.5", keys("cos", "6", "0", ")", "=").answer)
        assertEquals("1", keys("tan", "4", "5", ")", "=").answer)
    }

    @Test fun trigFunctionsWorkInRadianModeWithCleanOutput() {
        assertEquals("1", keys("rad", "sin", "π", "÷", "2", ")", "=").answer)
        assertEquals("-1", keys("rad", "cos", "π", ")", "=").answer)
    }

    @Test fun logarithmsSquareRootPowerAndFactorialWork() {
        assertEquals("2", keys("log", "1", "0", "0", ")", "=").answer)
        assertEquals("1", keys("ln", "e", ")", "=").answer)
        assertEquals("12", keys("√", "1", "4", "4", ")", "=").answer)
        assertEquals("256", keys("2", "^", "8", "=").answer)
        assertEquals("120", keys("5", "!", "=").answer)
        assertEquals("1", keys("0", "!", "=").answer)
    }

    @Test fun parenthesesAndNestedExpressionsEvaluateCorrectly() {
        assertEquals("20", keys("(", "2", "+", "3", ")", "×", "4", "=").answer)
        assertEquals("14", keys("2", "×", "(", "3", "+", "4", ")", "=").answer)
        assertEquals("14", keys("(", "2", "+", "(", "3", "×", "4", ")", ")", "=").answer)
    }

    @Test fun constantsPiAndEEvaluateWithinTolerance() {
        val piVal = keys("π", "=").answer!!.toDouble()
        val eVal = keys("e", "=").answer!!.toDouble()
        assertTrue(abs(piVal - PI) < 1e-10)
        assertTrue(abs(eVal - kotlin.math.E) < 1e-10)
    }

    // ── Inverse trigonometry ──────────────────────────────────────────────────

    @Test fun inverseTrigWorksInDegreeAndRadianModes() {
        assertEquals("30", keys("inv", "sin", "0", ".", "5", ")", "=").answer)
        assertEquals("60", keys("inv", "cos", "0", ".", "5", ")", "=").answer)
        assertEquals("45", keys("inv", "tan", "1", ")", "=").answer)

        val radAsin = keys("rad", "inv", "sin", "1", ")", "=").answer!!.toDouble()
        assertTrue(abs(radAsin - PI / 2.0) < 1e-10)
    }

    // ── Scientific error handling ─────────────────────────────────────────────

    @Test fun scientificDomainAndSyntaxErrorsDoNotCrash() {
        assertNotNull(keys("√", "−", "1", ")", "=").error)
        assertNotNull(keys("ln", "0", ")", "=").error)
        assertNotNull(keys("ln", "−", "1", ")", "=").error)
        assertNotNull(keys("log", "0", ")", "=").error)
        assertNotNull(keys("(", "−", "1", ")", "!", "=").error)
        assertNotNull(keys("3", ".", "5", "!", "=").error)
        assertNotNull(keys("2", "1", "!", "=").error)
        assertNotNull(keys("tan", "9", "0", ")", "=").error)
        assertNotNull(keys("(", "2", "+", "3", "=").error)
        assertNotNull(CalculatorMath.evaluateOrNullForTest("2+3)"))
        assertNotNull(keys("(", ")", "=").error)
    }

    @Test fun angleAndInverseModesSurviveAllClear() {
        val state = keys("rad", "inv", "sin", "0", ".", "5", ")", "AC")
        assertEquals(AngleMode.RAD, state.angleMode)
        assertTrue(state.inverseMode)
        assertEquals("", state.expression)
    }

    private fun CalculatorMath.evaluateOrNullForTest(expr: String): String? =
        try {
            evaluate(expr)
            null
        } catch (e: IllegalArgumentException) {
            e.message ?: "error"
        }
}
