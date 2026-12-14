package ai.chanakya.astra

import java.time.ZonedDateTime

fun main(){
    val now=ZonedDateTime.parse("2026-12-31T23:15:00+05:30[Asia/Kolkata]")
    check(Life.next(0,now).year==2027)
    check(Life.next(1395,now).dayOfMonth==1)
    check(Life.next(1439,now).dayOfMonth==31)
    check(runCatching{Life.next(1440,now)}.isFailure)
    check(runCatching{Life.next(-1,now)}.isFailure)
    check(Life.actions.distinct().size==10)
    println("6 scheduling checks passed")
}
