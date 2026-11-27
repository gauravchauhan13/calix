package com.example.inputmonitor.ui.lock

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

internal enum class AngleMode {
    DEG, RAD
}

internal data class CalculatorState(
    val expression: String = "",
    val answer: String? = null,
    val error: String? = null,
    val angleMode: AngleMode = AngleMode.DEG,
    val inverseMode: Boolean = false
) {
    val display: String
        get() = (error ?: answer ?: expression.ifEmpty { "0" })
            .replace('*', '×')
            .replace('/', '÷')
            .replace('-', '−')

    fun press(key: String): CalculatorState {
        when (key) {
            "AC" -> return CalculatorState(angleMode = angleMode, inverseMode = inverseMode)
            "deg", "DEG" -> return copy(angleMode = AngleMode.DEG)
            "rad", "RAD" -> return copy(angleMode = AngleMode.RAD)
            "inv" -> return copy(inverseMode = !inverseMode)
            "=" -> {
                if (answer != null) return this
                return try {
                    val result = CalculatorMath.evaluate(expression.ifEmpty { "0" }, angleMode)
                    copy(answer = result, error = null)
                } catch (failure: IllegalArgumentException) {
                    copy(error = failure.message ?: "Check the calculation")
                } catch (_: ArithmeticException) {
                    copy(error = "Cannot calculate this result")
                }
            }
        }

        val source = answer ?: expression
        val updated = when {
            key == "⌫" -> deleteLastToken(source)
            key == "±" -> toggleSign(source)
            key in listOf("+", "−", "×", "÷", "^") -> {
                if (key == "−" && (source.isEmpty() || source.endsWith('('))) {
                    "$source-"
                } else {
                    val operator = when (key) {
                        "−" -> "-"
                        "×" -> "*"
                        "÷" -> "/"
                        "^" -> "^"
                        else -> "+"
                    }
                    val base = source.trimEnd('+', '-', '*', '/', '^')
                    if (base.isEmpty() || base.endsWith('(')) return this
                    base + operator
                }
            }
            key == "%" -> {
                val last = source.lastOrNull()
                if (last != null && (last.isDigit() || last == '.' || last == ')' || last == 'π' || last == 'e' || last == '!')) {
                    source + "%"
                } else {
                    return this
                }
            }
            key == "!" -> {
                val last = source.lastOrNull()
                if (last != null && (last.isDigit() || last == ')' || last == 'π' || last == 'e')) {
                    source + "!"
                } else {
                    return this
                }
            }
            key == "(" -> {
                val base = if (answer != null || error != null) "" else expression
                base + "("
            }
            key == ")" -> {
                if (answer != null || error != null) return this
                val openCount = expression.count { it == '(' }
                val closeCount = expression.count { it == ')' }
                val last = expression.lastOrNull()
                if (openCount > closeCount && last != null && last !in "+-*/^(") {
                    expression + ")"
                } else {
                    return this
                }
            }
            key in listOf("sin", "cos", "tan", "sin⁻¹", "cos⁻¹", "tan⁻¹", "log", "ln", "√") -> {
                val fnName = when (key) {
                    "sin" -> if (inverseMode) "asin(" else "sin("
                    "cos" -> if (inverseMode) "acos(" else "cos("
                    "tan" -> if (inverseMode) "atan(" else "tan("
                    "sin⁻¹" -> "asin("
                    "cos⁻¹" -> "acos("
                    "tan⁻¹" -> "atan("
                    "√" -> "sqrt("
                    else -> "$key("
                }
                val base = if (answer != null || error != null) "" else expression
                base + fnName
            }
            key == "π" || key == "e" -> {
                val base = if (answer != null || error != null) "" else expression
                base + key
            }
            key == "00" -> {
                val withFirst = pressDigit("0", answer, expression, error)
                return pressDigit("0", withFirst.answer, withFirst.expression, withFirst.error)
            }
            key == "." || (key.length == 1 && key[0].isDigit()) -> {
                return pressDigit(key, answer, expression, error)
            }
            else -> return this
        }

        return if (updated.length <= 128) {
            CalculatorState(
                expression = updated,
                angleMode = angleMode,
                inverseMode = inverseMode
            )
        } else {
            copy(error = "Calculation is too long")
        }
    }

    private fun pressDigit(key: String, ans: String?, expr: String, err: String?): CalculatorState {
        var input = if (ans != null || err != null) "" else expr
        if (input.endsWith('%') || input.endsWith('!')) return this
        val start = operandStart(input)
        val operand = input.substring(start)
        if (key == ".") {
            if (operand.contains('.')) return this
            input += if (operand.isEmpty() || operand == "-") "0." else "."
        } else {
            if (operand == "0" || operand == "-0") input = input.dropLast(1)
            input += key
        }
        return if (input.length <= 128) {
            CalculatorState(
                expression = input,
                angleMode = angleMode,
                inverseMode = inverseMode
            )
        } else {
            copy(error = "Calculation is too long")
        }
    }

    private fun deleteLastToken(source: String): String {
        val prefixes = listOf("asin(", "acos(", "atan(", "sqrt(", "sin(", "cos(", "tan(", "log(", "ln(")
        for (prefix in prefixes) {
            if (source.endsWith(prefix)) {
                return source.dropLast(prefix.length)
            }
        }
        return source.dropLast(1)
    }

    private fun toggleSign(source: String): String {
        val start = operandStart(source)
        val operand = source.substring(start)
        return if (operand.startsWith('-')) {
            source.removeRange(start, start + 1)
        } else {
            source.substring(0, start) + "-" + operand
        }
    }

    private fun operandStart(value: String): Int {
        for (index in value.indices.reversed()) {
            val ch = value[index]
            if (ch in "+*/^(" || (ch == '-' && index > 0 && value[index - 1] !in "+-*/^(")) {
                return index + 1
            }
        }
        return 0
    }
}

/**
 * Expression evaluator supporting BigDecimal arithmetic (+, -, *, /, %),
 * parentheses, implicit multiplication, exponentiation (^), factorial (!),
 * constants (π, e), and trigonometric/logarithmic/root functions (DEG/RAD).
 */
internal object CalculatorMath {
    private val precision = MathContext(16, RoundingMode.HALF_UP)
    private val sciFormatPrecision = MathContext(12, RoundingMode.HALF_UP)

    fun evaluate(expression: String, angleMode: AngleMode = AngleMode.DEG): String {
        val value = Parser(expression, angleMode).evaluate()
        val formatted = formatValue(value)
        require(formatted.length <= 128) { "Result is too large" }
        return formatted
    }

    private fun formatValue(value: CalcValue): String {
        if (value.bd != null) {
            val stripped = value.bd.stripTrailingZeros()
            return if (stripped.compareTo(BigDecimal.ZERO) == 0) "0" else stripped.toPlainString()
        }
        val d = value.dbl
        require(!d.isNaN() && !d.isInfinite()) { "Cannot calculate this result" }
        if (abs(d) < 1e-12) return "0"
        val rounded = BigDecimal(d, sciFormatPrecision).stripTrailingZeros()
        return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else rounded.toPlainString()
    }

    private data class CalcValue(
        val bd: BigDecimal?,
        val dbl: Double,
        val percent: Boolean = false
    ) {
        fun asDouble(): Double = bd?.toDouble() ?: dbl
    }

    private class Parser(
        private val input: String,
        private val angleMode: AngleMode
    ) {
        private var pos = 0

        fun evaluate(): CalcValue {
            require(input.isNotEmpty()) { "Enter a number to finish the calculation" }
            val result = parseAddSub()
            if (pos < input.length) {
                val ch = input[pos]
                if (ch == ')') throw IllegalArgumentException("Check parentheses")
                throw IllegalArgumentException("Check the calculation")
            }
            return result
        }

        private fun parseAddSub(): CalcValue {
            var left = parseMulDiv()
            while (pos < input.length && (input[pos] == '+' || input[pos] == '-')) {
                val op = input[pos++]
                val right = parseMulDiv()
                left = applyAddSub(left, right, op)
            }
            return left
        }

        private fun applyAddSub(left: CalcValue, right: CalcValue, op: Char): CalcValue {
            return if (left.bd != null && right.bd != null) {
                val amount = if (right.percent) left.bd.multiply(right.bd, precision) else right.bd
                val res = if (op == '+') left.bd.add(amount, precision) else left.bd.subtract(amount, precision)
                CalcValue(res, res.toDouble())
            } else {
                val l = left.asDouble()
                val r = right.asDouble()
                val amount = if (right.percent) l * r else r
                val res = if (op == '+') l + amount else l - amount
                CalcValue(null, res)
            }
        }

        private fun parseMulDiv(): CalcValue {
            var left = parsePower()
            while (pos < input.length) {
                val ch = input[pos]
                if (ch == '*' || ch == '/') {
                    pos++
                    val right = parsePower()
                    left = applyMulDiv(left, right, ch)
                } else if (startsImplicitFactor()) {
                    val right = parsePower()
                    left = applyMulDiv(left, right, '*')
                } else {
                    break
                }
            }
            return left
        }

        private fun startsImplicitFactor(): Boolean {
            if (pos >= input.length) return false
            val ch = input[pos]
            return ch == '(' || ch == 'π' || ch == 'e' || ch.isLetter()
        }

        private fun applyMulDiv(left: CalcValue, right: CalcValue, op: Char): CalcValue {
            if (op == '/') {
                if (right.bd != null) {
                    require(right.bd.signum() != 0) { "Cannot divide by zero" }
                } else {
                    require(abs(right.dbl) > 0.0) { "Cannot divide by zero" }
                }
            }
            return if (left.bd != null && right.bd != null) {
                val res = if (op == '*') left.bd.multiply(right.bd, precision)
                else left.bd.divide(right.bd, precision)
                CalcValue(res, res.toDouble())
            } else {
                val res = if (op == '*') left.asDouble() * right.asDouble()
                else left.asDouble() / right.asDouble()
                CalcValue(null, res)
            }
        }

        private fun parsePower(): CalcValue {
            val base = parseUnary()
            if (pos < input.length && input[pos] == '^') {
                pos++
                val exp = parsePower()
                val result = base.asDouble().pow(exp.asDouble())
                require(!result.isNaN() && !result.isInfinite()) { "Cannot calculate this result" }
                return CalcValue(null, result)
            }
            return base
        }

        private fun parseUnary(): CalcValue {
            if (pos < input.length && input[pos] == '-') {
                pos++
                val v = parseUnary()
                return if (v.bd != null) {
                    val neg = v.bd.negate()
                    CalcValue(neg, neg.toDouble(), v.percent)
                } else {
                    CalcValue(null, -v.dbl, v.percent)
                }
            }
            return parsePostfix()
        }

        private fun parsePostfix(): CalcValue {
            var value = parsePrimary()
            while (pos < input.length && (input[pos] == '%' || input[pos] == '!')) {
                val op = input[pos++]
                value = if (op == '%') {
                    if (value.bd != null) {
                        val res = value.bd.divide(BigDecimal(100), precision)
                        CalcValue(res, res.toDouble(), percent = true)
                    } else {
                        CalcValue(null, value.dbl / 100.0, percent = true)
                    }
                } else {
                    val fact = computeFactorial(value)
                    CalcValue(BigDecimal.valueOf(fact), fact.toDouble())
                }
            }
            return value
        }

        private fun computeFactorial(value: CalcValue): Long {
            val n: Long = if (value.bd != null) {
                val stripped = value.bd.stripTrailingZeros()
                require(stripped.scale() <= 0) { "Factorial requires a whole number" }
                try {
                    stripped.longValueExact()
                } catch (_: ArithmeticException) {
                    throw IllegalArgumentException("Factorial input is out of range")
                }
            } else {
                val d = value.dbl
                require(!d.isNaN() && !d.isInfinite() && d == kotlin.math.floor(d)) {
                    "Factorial requires a whole number"
                }
                require(d >= 0 && d <= 20) { "Factorial input is out of range" }
                d.toLong()
            }
            require(n in 0..20) { "Factorial input is out of range" }
            var acc = 1L
            for (i in 2..n) acc *= i
            return acc
        }

        private fun parsePrimary(): CalcValue {
            require(pos < input.length) { "Enter a number to finish the calculation" }
            val ch = input[pos]
            if (ch == '(') {
                pos++
                require(pos < input.length && input[pos] != ')') { "Check parentheses" }
                val inner = parseAddSub()
                require(pos < input.length && input[pos] == ')') { "Check parentheses" }
                pos++
                return CalcValue(inner.bd, inner.dbl)
            }
            if (ch == 'π') {
                pos++
                return CalcValue(null, PI)
            }
            if (ch == 'e') {
                pos++
                return CalcValue(null, E)
            }
            if (ch.isLetter()) {
                return parseFunction()
            }
            val start = pos
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
            val bd = input.substring(start, pos).toBigDecimalOrNull()
                ?: throw IllegalArgumentException("Enter a number to finish the calculation")
            return CalcValue(bd, bd.toDouble())
        }

        private fun parseFunction(): CalcValue {
            val start = pos
            while (pos < input.length && input[pos].isLetter()) pos++
            val name = input.substring(start, pos)
            require(pos < input.length && input[pos] == '(') { "Check the calculation" }
            pos++
            require(pos < input.length && input[pos] != ')') { "Check parentheses" }
            val arg = parseAddSub().asDouble()
            require(pos < input.length && input[pos] == ')') { "Check parentheses" }
            pos++

            val res = when (name) {
                "sin" -> sin(toRadiansIfDeg(arg))
                "cos" -> cos(toRadiansIfDeg(arg))
                "tan" -> {
                    val rad = toRadiansIfDeg(arg)
                    require(abs(cos(rad)) > 1e-12) { "Undefined" }
                    tan(rad)
                }
                "asin" -> {
                    require(arg in -1.0..1.0) { "Invalid input" }
                    fromRadiansIfDeg(asin(arg))
                }
                "acos" -> {
                    require(arg in -1.0..1.0) { "Invalid input" }
                    fromRadiansIfDeg(acos(arg))
                }
                "atan" -> fromRadiansIfDeg(atan(arg))
                "log" -> {
                    require(arg > 0.0) { "Invalid input" }
                    log10(arg)
                }
                "ln" -> {
                    require(arg > 0.0) { "Invalid input" }
                    ln(arg)
                }
                "sqrt" -> {
                    require(arg >= 0.0) { "Invalid input" }
                    sqrt(arg)
                }
                else -> throw IllegalArgumentException("Unknown function: $name")
            }
            require(!res.isNaN() && !res.isInfinite()) { "Cannot calculate this result" }
            return CalcValue(null, res)
        }

        private fun toRadiansIfDeg(value: Double): Double =
            if (angleMode == AngleMode.DEG) Math.toRadians(value) else value

        private fun fromRadiansIfDeg(radians: Double): Double =
            if (angleMode == AngleMode.DEG) Math.toDegrees(radians) else radians
    }
}
