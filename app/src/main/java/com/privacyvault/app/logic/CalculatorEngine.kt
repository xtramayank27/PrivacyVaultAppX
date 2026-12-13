package com.privacyvault.app.logic

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class CalcException(message: String) : Exception(message)

/**
 * Scientific calculator engine (pure Kotlin, no Android dependencies).
 * Supports + − × ÷ ^ % ! ( ), sin cos tan asin acos atan log ln sqrt cbrt abs exp, π, e, ans,
 * DEG/RAD mode, implicit multiplication (2π, 3(4), (2)(3)) and "200 + 10%" = 220.
 */
object CalculatorEngine {

    /** Returns the formatted result, or null when the expression is invalid (UI shows "Error"). */
    fun evaluate(input: String, degrees: Boolean = true, ans: Double = 0.0): String? = try {
        format(evaluateDouble(input, degrees, ans))
    } catch (e: Exception) {
        null
    }

    fun evaluateDouble(input: String, degrees: Boolean = true, ans: Double = 0.0): Double {
        var s = input.lowercase()
            .replace('×', '*').replace('÷', '/').replace('−', '-')
            .replace("√", "sqrt").replace("π", "pi")
            .replace(" ", "").replace(",", "")
        if (s.isEmpty()) throw CalcException("empty")
        val open = s.count { it == '(' }
        val close = s.count { it == ')' }
        if (open > close) s += ")".repeat(open - close)
        val v = Parser(s, degrees, ans).parseAll()
        if (v.isNaN() || v.isInfinite()) throw CalcException("math error")
        return v
    }

    fun format(v: Double): String {
        if (v == 0.0) return "0"
        val a = abs(v)
        val bd = BigDecimal(v).round(MathContext(12)).stripTrailingZeros()
        if (a >= 1e15 || a < 1e-9) {
            val exp10 = floor(log10(a)).toInt()
            val mantissa = bd.movePointLeft(exp10).stripTrailingZeros().toPlainString()
            return "${mantissa}E$exp10"
        }
        return bd.toPlainString()
    }

    private class Parser(val s: String, val degrees: Boolean, val ans: Double) {
        var pos = 0
        private var lastFactorPercent = false
        private var lastTermPercent = false

        fun parseAll(): Double {
            val v = expr()
            if (pos != s.length) throw CalcException("unexpected '${s[pos]}'")
            return v
        }

        private fun peek(): Char? = if (pos < s.length) s[pos] else null

        private fun expr(): Double {
            var v = term()
            while (true) {
                val c = peek()
                if (c == '+' || c == '-') {
                    pos++
                    val r = term()
                    // "200 + 10%" means 200 + 10% of 200
                    val rr = if (lastTermPercent) v * r else r
                    v = if (c == '+') v + rr else v - rr
                } else break
            }
            return v
        }

        private fun term(): Double {
            var v = unary()
            var pct = lastFactorPercent
            while (true) {
                val c = peek()
                if (c == '*' || c == '/') {
                    pos++
                    val r = unary()
                    v = if (c == '*') v * r else {
                        if (r == 0.0) throw CalcException("divide by zero")
                        v / r
                    }
                    pct = false
                } else if (c != null && (c.isDigit() || c == '.' || c == '(' || c.isLetter())) {
                    v *= unary() // implicit multiplication: 2π, 3(4), (2)(3)
                    pct = false
                } else break
            }
            lastTermPercent = pct
            return v
        }

        private fun unary(): Double {
            val c = peek()
            if (c == '-') { pos++; return -unary() }
            if (c == '+') { pos++; return unary() }
            return power()
        }

        private fun power(): Double {
            val base = postfix()
            if (peek() == '^') {
                pos++
                val exponent = unary() // right-associative: 2^3^2 = 2^(3^2)
                lastFactorPercent = false
                return base.pow(exponent)
            }
            return base
        }

        private fun postfix(): Double {
            var v = primary()
            var percent = false
            while (true) {
                val c = peek()
                if (c == '!') {
                    pos++
                    v = factorial(v)
                    percent = false
                } else if (c == '%') {
                    pos++
                    v /= 100.0
                    percent = true
                } else break
            }
            lastFactorPercent = percent
            return v
        }

        private fun primary(): Double {
            val c = peek() ?: throw CalcException("unexpected end")
            if (c.isDigit() || c == '.') return number()
            if (c == '(') {
                pos++
                val v = expr()
                if (peek() != ')') throw CalcException("missing )")
                pos++
                return v
            }
            if (c.isLetter()) {
                val start = pos
                while (pos < s.length && s[pos].isLetter()) pos++
                val name = s.substring(start, pos)
                return when (name) {
                    "pi" -> PI
                    "e" -> E
                    "ans" -> ans
                    else -> function(name)
                }
            }
            throw CalcException("unexpected '$c'")
        }

        private fun number(): Double {
            val start = pos
            var dots = 0
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) {
                if (s[pos] == '.') dots++
                pos++
            }
            if (dots > 1) throw CalcException("bad number")
            // scientific notation (e.g. 1.5e-3 or a result like 1.2E30 fed back into the next calculation)
            if (pos < s.length && s[pos] == 'e') {
                var p = pos + 1
                if (p < s.length && (s[p] == '+' || s[p] == '-')) p++
                if (p < s.length && s[p].isDigit()) {
                    while (p < s.length && s[p].isDigit()) p++
                    pos = p
                }
            }
            return s.substring(start, pos).toDouble()
        }

        private fun function(name: String): Double {
            val arg = unary()
            fun rad(x: Double) = if (degrees) Math.toRadians(x) else x
            fun deg(x: Double) = if (degrees) Math.toDegrees(x) else x
            fun snap(x: Double) = if (abs(x) < 1e-12) 0.0 else x
            return when (name) {
                "sin" -> snap(sin(rad(arg)))
                "cos" -> snap(cos(rad(arg)))
                "tan" -> {
                    val r = if (degrees) arg % 180.0 else Double.NaN
                    if (degrees && abs(abs(r) - 90.0) < 1e-9) throw CalcException("tan undefined")
                    snap(tan(rad(arg)))
                }
                "asin" -> { if (arg < -1 || arg > 1) throw CalcException("domain"); snap(deg(asin(arg))) }
                "acos" -> { if (arg < -1 || arg > 1) throw CalcException("domain"); snap(deg(acos(arg))) }
                "atan" -> snap(deg(atan(arg)))
                "log" -> { if (arg <= 0) throw CalcException("domain"); log10(arg) }
                "ln" -> { if (arg <= 0) throw CalcException("domain"); ln(arg) }
                "sqrt" -> { if (arg < 0) throw CalcException("domain"); sqrt(arg) }
                "cbrt" -> cbrt(arg)
                "abs" -> abs(arg)
                "exp" -> exp(arg)
                else -> throw CalcException("unknown function $name")
            }
        }

        private fun factorial(v: Double): Double {
            if (v < 0 || v != floor(v) || v > 170) throw CalcException("factorial domain")
            var r = 1.0
            for (i in 2..v.toInt()) r *= i
            return r
        }
    }
}
