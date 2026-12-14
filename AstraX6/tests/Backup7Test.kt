package ai.chanakya.astra
fun main(){
val text="తెలుగు • notes"
fun pass()="example test passphrase".toCharArray()
val a=Backup7.seal(text,pass())
check(a!=Backup7.seal(text,pass()))
check(Backup7.open(a,pass())==text)
check(runCatching{Backup7.open(a,"wrong password".toCharArray())}.isFailure)
check(runCatching{Backup7.open((if(a.first()=='A')"B" else "A")+a.drop(1),pass())}.isFailure)
check(Backup7.origin("https://sample.example/")=="https://sample.example")
check(runCatching{Backup7.origin("http://sample.example")}.isFailure)
check(runCatching{Backup7.origin("https://user@sample.example")}.isFailure)
println("7 backup checks passed")
}
