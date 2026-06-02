package com.example.util

import kotlin.math.pow
import java.text.DecimalFormat

object MathEvaluator {
    private val decimalFormat = DecimalFormat("#.#######")

    fun evaluate(expression: String): String? {
        val clean = expression.replace(" ", "").replace(",", ".")
        
        // Match only strings containing operators and digits to avoid interpreting normal text search as math
        val isMathPattern = clean.any { it in "+-*/^%" } && clean.any { it.isDigit() }
        if (!isMathPattern) return null

        // Make sure it doesn't contain letters other than supported scientific ones (like e, pi, x)
        if (!clean.all { it.isDigit() || it in "+-*/^().%e" }) return null

        // Format to handle constant 'e' or basic science values
        var parsedExpression = clean.replace("e", Math.E.toString())

        return try {
            val result = Parser(parsedExpression).parse()
            if (result.isInfinite() || result.isNaN()) null else decimalFormat.format(result)
        } catch (e: Exception) {
            null
        }
    }

    private class Parser(val str: String) {
        var pos = -1
        var ch = 0

        fun nextChar() {
            ch = if (++pos < str.length) str[pos].code else -1
        }

        fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < str.length) throw RuntimeException("Unexpected: " + ch.toChar())
            return x
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                if (eat('+'.code)) x += parseTerm()
                else if (eat('-'.code)) x -= parseTerm()
                else return x
            }
        }

        fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                if (eat('*'.code)) x *= parseFactor()
                else if (eat('/'.code)) {
                    val divisor = parseFactor()
                    if (divisor == 0.0) throw ArithmeticException("Division by zero")
                    x /= divisor
                } else if (eat('%'.code)) {
                    // Simple mod or percent conversion. Let's do simple percent of next, or modulo:
                    val next = parseFactor()
                    x %= next
                } else return x
            }
        }

        fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = this.pos
            if (eat('('.code)) {
                x = parseExpression()
                eat(')'.code)
            } else if ((ch >= '0'.code && ch <= '9'.code) || ch == '.'.code) {
                while ((ch >= '0'.code && ch <= '9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, this.pos).toDouble()
            } else {
                throw RuntimeException("Unexpected: " + ch.toChar())
            }

            if (eat('^'.code)) x = x.pow(parseFactor())

            return x
        }
    }
}
