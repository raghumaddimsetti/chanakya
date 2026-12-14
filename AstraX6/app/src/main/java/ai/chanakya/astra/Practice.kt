package ai.chanakya.astra

import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

data class Spend(val day: LocalDate, val category: String, val paise: Long)

object Ledger {
    val categories = listOf("Food", "Travel", "Study", "Bills", "Shopping", "Other")

    fun parse(value: String): Long? {
        val s = value.trim()
        if (!Regex("""[0-9]{1,8}(\.[0-9]{1,2})?""").matches(s)) return null
        return s.toBigDecimal().movePointRight(2).longValueExact().takeIf { it > 0 }
    }

    fun money(value: Long) = "₹" + java.math.BigDecimal.valueOf(value, 2).toPlainString()

    fun totals(items: List<Spend>, month: YearMonth) =
        items
            .filter { YearMonth.from(it.day) == month }
            .groupBy { it.category }
            .mapValues { (_, rows) -> rows.sumOf { it.paise } }
}

data class Question(
    val text: String,
    val answer: Int,
    val explanation: String,
    val choices: List<Int>,
)

object Practice {
    fun question(id: Int): Question {
        require(id in 0..10003)
        val n = id / 4
        val a = n + 3
        val b = n % 7 + 2
        val p = (n % 5 + 1) * 5
        val (text, result, why) =
            when (id % 4) {
                0 ->
                    Triple(
                        "What is $p% of ${a*20}?",
                        p * a / 5,
                        "Multiply ${a*20} by $p and divide by 100.",
                    )
                1 ->
                    Triple(
                        "Split ${a*(b+3)} in the ratio $b : 3. What is the first share?",
                        a * b,
                        "Each part is ${a*(b+3)} ÷ ${b+3} = $a. Take $b parts.",
                    )
                2 ->
                    Triple(
                        "Find the mean of $a, ${a+b} and ${a+2*b}.",
                        a + b,
                        "The three numbers are equally spaced, so the middle value is the mean.",
                    )
                else ->
                    Triple(
                        "A bus covers ${a*5*b} km in $b hours. Average speed in km/h?",
                        a * 5,
                        "Divide distance by time. ${a*5*b} ÷ $b = ${a*5}.",
                    )
            }
        return Question(
            text,
            result,
            why,
            listOf(result + 1, result + b, result + 2 * b, result - 1, result - 2, result - 3)
                .shuffled(Random(id))
                .filter { it > 0 }
                .take(3)
                .plus(result)
                .shuffled(Random(id + 500)),
        )
    }

    fun revise(missed: Set<Int>, id: Int, correct: Boolean) =
        if (correct) missed - id else missed + id
}
