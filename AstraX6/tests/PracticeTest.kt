package ai.chanakya.astra

import java.time.LocalDate
import java.time.YearMonth

fun main() {
    val bank = (0..10003).map(Practice::question)
    check(bank.map { it.text }.distinct().size == 10004)
    bank.forEachIndexed { id, q ->
        check(q.choices.toSet().size == 4 && q.choices.size == 4)
        check(q.answer in q.choices && q.choices.all { it > 0 })
        val v = Regex("[0-9]+").findAll(q.text).map { it.value.toInt() }.toList()
        val expected = when (id % 4) {
            0 -> v[0] * v[1] / 100
            1 -> v[0] * v[1] / (v[1] + v[2])
            2 -> v.sum() / 3
            else -> v[0] / v[1]
        }
        check(expected == q.answer)
    }
    val wrong = Practice.revise(setOf(4), 8, false)
    check(wrong == setOf(4, 8) && Practice.revise(wrong, 8, true) == setOf(4))
    check(Ledger.parse("450.05") == 45005L)
    check(Ledger.money(45005) == "₹450.05")
    listOf("0", "-1", "2.001", "1e3", "", "999999999").forEach { check(Ledger.parse(it) == null) }
    val day = LocalDate.of(2026, 1, 1)
    val rows = listOf(Spend(day, "Food", 5), Spend(day, "Food", 25),
        Spend(day, "Study", 100), Spend(day.minusDays(1), "Food", 200))
    check(Ledger.totals(rows, YearMonth.from(day)) == mapOf("Food" to 30L, "Study" to 100L))
    println("10004 practice questions, revision, amount and month checks passed")
}
