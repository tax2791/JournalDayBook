package database

fun evaluateMathExpression(expression: String): Double? {
    return try {
        val exprBeforeEquals = if (expression.contains("=")) expression.substringBefore("=") else expression
        val cleaned = exprBeforeEquals
            .replace(" ", "")
            .replace("×", "*")
            .replace("÷", "/")
            .trim()
        if (cleaned.isBlank()) return null

        val result = object : Any() {
            var pos = -1
            var ch = 0
            var lastFactorIsPercent = false
            var lastFactorAllowsDigitMul = false
            var lastTermIsDirectPercent = false

            fun nextChar() {
                ch = if (++pos < cleaned.length) cleaned[pos].code else -1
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
                if (pos < cleaned.length) throw RuntimeException("Unexpected: " + ch.toChar())
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                var lhsWasDirectPercent = lastTermIsDirectPercent
                while (true) {
                    when {
                        eat('+'.code) -> {
                            val rhs = parseTerm()
                            x = if (lastTermIsDirectPercent && !lhsWasDirectPercent) x + (x * rhs) else x + rhs
                            lhsWasDirectPercent = false
                        }
                        eat('-'.code) -> {
                            val rhs = parseTerm()
                            x = if (lastTermIsDirectPercent && !lhsWasDirectPercent) x - (x * rhs) else x - rhs
                            lhsWasDirectPercent = false
                        }
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                var isDirectPercent = lastFactorIsPercent
                while (true) {
                    when {
                        eat('*'.code) -> {
                            x *= parseFactor()
                            isDirectPercent = false
                        }
                        eat('/'.code) -> {
                            val divisor = parseFactor()
                            if (divisor == 0.0) throw ArithmeticException("Division by zero")
                            x /= divisor
                            isDirectPercent = false
                        }
                        ch == '('.code || ch == '√'.code ||
                            (lastFactorAllowsDigitMul && (ch in '0'.code..'9'.code || ch == '.'.code)) -> {
                            x *= parseFactor()
                            isDirectPercent = false
                        }
                        else -> {
                            lastTermIsDirectPercent = isDirectPercent
                            return x
                        }
                    }
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) {
                    val v = -parseFactor()
                    lastFactorIsPercent = false
                    return v
                }
                if (eat('√'.code)) {
                    val inner = parseFactor()
                    if (inner < 0) throw RuntimeException("Negative sqrt")
                    lastFactorIsPercent = false
                    return kotlin.math.sqrt(inner)
                }

                var x: Double
                var allowsDigitMul = false
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    if (!eat(')'.code)) throw RuntimeException("Missing ')'")
                    allowsDigitMul = true
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    x = cleaned.substring(startPos, pos).toDouble()
                } else {
                    throw RuntimeException("Unexpected: " + ch.toChar())
                }

                var isPercent = false
                while (true) {
                    when {
                        eat('²'.code) -> {
                            x *= x
                            allowsDigitMul = true
                            isPercent = false
                        }
                        eat('%'.code) -> {
                            x /= 100.0
                            allowsDigitMul = true
                            isPercent = true
                        }
                        eat('^'.code) -> {
                            x = Math.pow(x, parseFactor())
                            allowsDigitMul = lastFactorAllowsDigitMul
                            isPercent = false
                        }
                        else -> break
                    }
                }

                lastFactorIsPercent = isPercent
                lastFactorAllowsDigitMul = allowsDigitMul
                return x
            }
        }.parse()
        if (result.isFinite()) result else null
    } catch (_: Exception) {
        null
    }
}
