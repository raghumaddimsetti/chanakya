package ai.chanakya.astra

import kotlin.math.*

fun main() {
    val segment = PersonalWake.Segmenter()
    repeat(50) { check(segment.feed(ShortArray(320)) == null) }
    fun tone(hz: Int) = PersonalWake.feature(ShortArray(320) {
        (10000 * sin(2 * PI * hz * it / 16000)).toInt().toShort()
    })
    val phrase = List(32) { tone(480 + 28 * it) }
    val templates = PersonalWake.decode(PersonalWake.encode(List(3) { phrase }))
    val limit = PersonalWake.threshold(templates)
    check(PersonalWake.matches(phrase, templates, limit))
    check(!PersonalWake.matches(List(32) { tone(3500) }, templates, limit))
    check(!PersonalWake.matches(phrase.take(8), templates, limit))
    check(Commands.activation("చాణక్యా సమయం ఎంత") == "సమయం ఎంత")
    check(Offline.time("ఇప్పుడు టైం ఎంత"))
    println("Wake checks passed")
}
