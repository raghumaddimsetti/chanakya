package ai.chanakya.astra

import java.math.RoundingMode

object Calculator {
    fun solve(input: String): String? {
        val s =
            input
                .lowercase()
                .trim()
                .removePrefix("calculate ")
                .removePrefix("లెక్క ")
                .trimEnd('?')
                .replace("divided by", "/")
                .replace("times", "*")
                .replace("plus", "+")
                .replace("minus", "-")
                .replace("into", "*")
                .replace("×", "*")
                .replace("÷", "/")
                .replace("x", "*")
        val m =
            Regex(
                    """(-?[0-9]{1,12}(?:\.[0-9]{1,6})?)\s*([-+*/]|% of)\s*(-?[0-9]{1,12}(?:\.[0-9]{1,6})?)"""
                )
                .matchEntire(s) ?: return null
        val a = m.groupValues[1].toBigDecimal()
        val b = m.groupValues[3].toBigDecimal()
        val n =
            when (m.groupValues[2]) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "% of" -> (a * b).movePointLeft(2)
                else ->
                    if (b.signum() == 0) return "Cannot divide by zero."
                    else a.divide(b, 8, RoundingMode.HALF_UP)
            }
        return n.stripTrailingZeros().toPlainString()
    }
}
